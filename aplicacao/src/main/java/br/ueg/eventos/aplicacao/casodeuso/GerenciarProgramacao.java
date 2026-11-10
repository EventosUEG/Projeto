package br.ueg.eventos.aplicacao.casodeuso;

import br.ueg.eventos.aplicacao.erro.AcessoNegado;
import br.ueg.eventos.aplicacao.erro.RecursoNaoEncontrado;
import br.ueg.eventos.aplicacao.porta.AtividadeRepository;
import br.ueg.eventos.aplicacao.porta.EventoRepository;
import br.ueg.eventos.aplicacao.porta.UsuarioRepository;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.evento.Evento;
import br.ueg.eventos.dominio.frequencia.CriterioDePresenca;
import br.ueg.eventos.dominio.programacao.Atividade;
import br.ueg.eventos.dominio.programacao.Categoria;
import br.ueg.eventos.dominio.programacao.FiltroDeProgramacao;
import br.ueg.eventos.dominio.programacao.HorarioDaAtividade;
import br.ueg.eventos.dominio.programacao.Local;
import br.ueg.eventos.dominio.programacao.PapelNaAtividade;
import br.ueg.eventos.dominio.programacao.PoliticaDeConflito;
import br.ueg.eventos.dominio.programacao.Programacao;
import br.ueg.eventos.dominio.programacao.TipoDeAtividade;
import br.ueg.eventos.dominio.programacao.Trilha;
import br.ueg.eventos.dominio.programacao.VinculoDePessoa;
import br.ueg.eventos.dominio.usuario.OperacaoProtegida;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.stream.Collectors;
import java.util.Optional;
import java.util.Map;
import br.ueg.eventos.dominio.usuario.Usuario;
import java.util.UUID;

/**
 * RF-05 a RF-09 e RF-11 — cadastrar, classificar, vincular pessoas e consultar a programação.
 *
 * <h2>O filtro não é reimplementado aqui</h2>
 *
 * <p>RF-09 pede "ao menos três filtros combináveis". Seria tentador traduzi-los para
 * {@code WHERE} no adaptador JDBC, por desempenho. Não é o que acontece: o caso de uso carrega
 * as atividades do evento e entrega a {@code Programacao}, que aplica
 * {@code FiltroDeProgramacao} — o mesmo objeto que o domínio já testa.</p>
 *
 * <p>O motivo é que a combinação de filtros <b>é</b> a regra, e regra duplicada em SQL diverge.
 * O custo é aceitável dentro dos números de RNF-10: a consulta é por evento, e um evento tem
 * dezenas de atividades, não milhões. Se um dia não for aceitável, a decisão será medida e
 * registrada — não presumida agora.</p>
 *
 * <h2>Quem mexe na programação de um evento</h2>
 *
 * <p>{@code Atividade} não guarda o organizador — ela pertence a um evento, e o evento é que
 * tem dono. Por isso a verificação passa por carregar o evento: é ele quem sabe responder.</p>
 *
 * <p>Passam dois: o <b>organizador dono</b> e, desde 14/09/2026, quem tem acesso administrativo,
 * como <b>plano de contingência</b> (RN-18). <b>Ler</b> e <b>alterar</b> têm guardas distintas —
 * consultar a grade alheia exige {@code CONSULTAR_TODOS_OS_EVENTOS}; alterá-la exige
 * {@code ALTERAR_QUALQUER_EVENTO}.</p>
 */
public final class GerenciarProgramacao {

    private final AtividadeRepository atividades;
    private final EventoRepository eventos;
    private final UsuarioRepository usuarios;

    public GerenciarProgramacao(
            AtividadeRepository atividades, EventoRepository eventos, UsuarioRepository usuarios) {
        this.atividades = atividades;
        this.eventos = eventos;
        this.usuarios = usuarios;
    }

    /**
     * RF-11 — o nome de cada pessoa vinculada às atividades informadas.
     *
     * <h2>Por que o nome não vive no vínculo</h2>
     *
     * <p>{@code VinculoDePessoa} guarda {@code IdUsuario} e papel, e só. Guardar o nome ali
     * criaria uma cópia que envelhece: a pessoa troca o nome (RF-03) e a programação continua
     * anunciando o antigo. A identidade é estável; o nome não é.</p>
     *
     * <p>Juntar os dois é <b>orquestração</b>, e por isso acontece aqui, e não no adaptador de
     * persistência nem na borda HTTP. O agregado {@code Atividade} continua sem conhecer
     * {@code Usuario}.</p>
     *
     * <p>Uma pessoa que não esteja mais no repositório simplesmente não aparece no mapa; a
     * borda decide o que mostrar. Inventar "(desconhecido)" aqui seria a camada de aplicação
     * escolhendo texto de tela.</p>
     */
    public Map<IdUsuario, String> nomesDasPessoas(List<Atividade> daProgramacao) {
        return daProgramacao.stream()
                .flatMap(atividade -> atividade.vinculos().stream())
                .map(VinculoDePessoa::pessoaId)
                .distinct()
                .map(usuarios::buscarPorId)
                .flatMap(Optional::stream)
                .collect(Collectors.toMap(Usuario::id, usuario -> usuario.nome().valor(), (um, outro) -> um));
    }

    /** Dados de uma atividade nova — RF-05, RF-06, RF-07. */
    public record NovaAtividade(
            IdEvento eventoId,
            String titulo,
            String tipo,
            ZonedDateTime inicio,
            ZonedDateTime fim,
            String local,
            String trilha,
            String categoria) {}

    /** RF-05 a RF-07: cadastrar. O conflito de horário é detectado por {@code Programacao}. */
    public IdAtividade cadastrar(SessaoDeUsuario sessao, NovaAtividade nova) {
        exigirAlcanceDeEscritaNoEvento(sessao, nova.eventoId());

        IdAtividade id = new IdAtividade(UUID.randomUUID());
        Atividade atividade = new Atividade(
                id,
                nova.eventoId(),
                nova.titulo(),
                new TipoDeAtividade(nova.tipo()),
                new HorarioDaAtividade(nova.inicio(), nova.fim()),
                new Local(nova.local()),
                new Trilha(nova.trilha()),
                nova.categoria() == null || nova.categoria().isBlank() ? null : new Categoria(nova.categoria()));

        // RF-07: a programacao recusa atividade que conflite com outra ja cadastrada.
        // Quem decide o que e conflito e `Atividade.conflitaCom`, no dominio.
        programacaoParaCadastro(nova.eventoId()).adicionar(atividade);

        atividades.guardar(atividade);
        return id;
    }

    /**
     * RF-19: escolher o critério de presença da atividade.
     *
     * <p>É operação separada do cadastro de propósito. A atividade nasce com um critério padrão,
     * e trocá-lo é uma decisão do organizador que pode acontecer depois — inclusive já com
     * marcações registradas, porque trocar a regra não reescreve marcação nenhuma (RN-12).</p>
     */
    public void definirCriterioDePresenca(
            SessaoDeUsuario sessao, IdAtividade atividadeId, CriterioDePresenca criterio) {
        Atividade atividade = carregar(atividadeId);
        exigirAlcanceDeEscritaNoEvento(sessao, atividade.eventoId());

        atividade.definirCriterioDePresenca(criterio);
        atividades.guardar(atividade);
    }

    /**
     * RF-13: define a capacidade da atividade.
     *
     * <p>Reduzir o limite abaixo do que já está confirmado <b>não</b> cancela ninguém: as
     * inscrições existentes permanecem, e o controle simplesmente não aceita novas. Cancelar
     * automaticamente seria o sistema desfazer, sozinho, algo que uma pessoa fez — decisão que
     * nenhum requisito autoriza.</p>
     */
    public void definirLimiteDeVagas(SessaoDeUsuario sessao, IdAtividade atividadeId, Integer limite) {
        Atividade atividade = carregar(atividadeId);
        exigirAlcanceDeEscritaNoEvento(sessao, atividade.eventoId());

        atividade.definirLimiteDeVagas(limite);
        atividades.guardar(atividade);
    }

    /** RF-08: vincular pessoa com papel. O vínculo repetido é recusado pelo agregado. */
    public void vincular(SessaoDeUsuario sessao, IdAtividade atividadeId, IdUsuario pessoaId, PapelNaAtividade papel) {
        Atividade atividade = carregar(atividadeId);
        exigirAlcanceDeEscritaNoEvento(sessao, atividade.eventoId());

        atividade.vincular(new VinculoDePessoa(pessoaId, papel));
        atividades.guardar(atividade);
    }

    /**
     * RF-09 e RF-11: consultar a programação, com filtros combináveis.
     *
     * <p>Pública: não recebe sessão. O que ela exige é que o evento esteja visível — senão a
     * programação de um rascunho vazaria para quem não é o organizador.</p>
     */
    public List<Atividade> consultarPublica(IdEvento eventoId, FiltroDeProgramacao filtro) {
        Evento evento = eventos.buscarPorId(eventoId)
                .orElseThrow(() -> new RecursoNaoEncontrado("Evento não encontrado: " + eventoId.valor() + "."));

        if (!evento.estaVisivelPublicamente()) {
            throw new RecursoNaoEncontrado("Evento não encontrado: " + eventoId.valor() + ".");
        }
        return programacaoParaConsulta(eventoId).consultar(filtro);
    }

    /**
     * A programação do organizador, inclusive de evento em rascunho.
     *
     * <p>Esta é <b>consulta</b>, e por isso usa {@link #exigirAcessoDeLeituraAoEvento} em vez de
     * {@code exigirAlcanceDeEscritaNoEvento}: o administrador consulta a grade de qualquer evento (seção 3),
     * sem que isso lhe dê o direito de alterá-la. Sem esta distinção, a
     * administradora via a lista de eventos e levava 403 ao abrir qualquer um deles.</p>
     */
    public List<Atividade> consultarComoOrganizador(
            SessaoDeUsuario sessao, IdEvento eventoId, FiltroDeProgramacao filtro) {
        exigirAcessoDeLeituraAoEvento(sessao, eventoId);
        return programacaoParaConsulta(eventoId).consultar(filtro);
    }

    /**
     * A programação para <b>cadastrar</b>: usa {@code BLOQUEAR}, então a atividade nova é
     * recusada se conflitar com outra no mesmo local e horário (RF-07, RN-07).
     */
    private Programacao programacaoParaCadastro(IdEvento eventoId) {
        return carregar(eventoId, PoliticaDeConflito.BLOQUEAR);
    }

    /**
     * A programação para <b>consultar</b>: usa {@code ALERTAR}.
     *
     * <h2>Por que ler e cadastrar usam políticas diferentes</h2>
     *
     * <p>Este método já esteve errado, e o defeito só apareceu ao rodar a aplicação contra o
     * banco de demonstração: com {@code BLOQUEAR}, <b>consultar</b> a programação de um evento
     * que já tivesse um par conflitante lançava exceção, e a listagem pública devolvia 400.</p>
     *
     * <p>A causa é conceitual. {@code BLOQUEAR} responde "esta atividade <i>pode entrar</i>?", que
     * é a pergunta do cadastro. Na leitura as atividades <b>já estão lá</b> — são fato, não
     * proposta —, e revalidá-las é reexecutar uma decisão do passado contra a regra de hoje.
     * Basta um dado migrado, ou uma regra que mudou depois, para a tela inteira parar de abrir.</p>
     *
     * <p>{@code ALERTAR} devolve os conflitos em vez de lançar, que é exatamente o que uma
     * leitura deve fazer com um estado inesperado: mostrá-lo.</p>
     */
    private Programacao programacaoParaConsulta(IdEvento eventoId) {
        return carregar(eventoId, PoliticaDeConflito.ALERTAR);
    }

    private Programacao carregar(IdEvento eventoId, PoliticaDeConflito politica) {
        Programacao programacao = new Programacao(politica);
        atividades.listarDoEvento(eventoId).forEach(programacao::adicionar);
        return programacao;
    }

    private Atividade carregar(IdAtividade atividadeId) {
        return atividades.buscarPorId(atividadeId)
                .orElseThrow(() ->
                        new RecursoNaoEncontrado("Atividade não encontrada: " + atividadeId.valor() + "."));
    }

    /**
     * Alterar a programação — RN-18: <i>"somente <b>administrador ou</b> organizador autorizado
     * altera dados operacionais do evento"</i>.
     *
     * <p>As duas metades da regra, e a segunda chegou depois. O organizador dono sempre passou; o
     * administrador passa desde 14/09 como <b>plano de contingência</b>, para quando o organizador
     * não está disponível. Publicar o evento sem poder acertar a grade seria meia contingência —
     * por isso a mesma permissão vale aqui e em {@code GerenciarEvento}.</p>
     *
     * <p>Continua distinto de {@link #exigirAcessoDeLeituraAoEvento}: <b>ler</b> a programação
     * alheia exige {@code CONSULTAR_TODOS_OS_EVENTOS}; <b>alterá-la</b> exige
     * {@code ALTERAR_QUALQUER_EVENTO}. Enxergar e poder mexer são coisas diferentes, e mantê-las
     * separadas permite conceder uma sem a outra sem tocar em código.</p>
     */
    private void exigirAlcanceDeEscritaNoEvento(SessaoDeUsuario sessao, IdEvento eventoId) {
        Evento evento = carregarEvento(sessao, eventoId);

        if (!ehDono(sessao, evento)
                && !sessao.pode(OperacaoProtegida.ALTERAR_QUALQUER_EVENTO)) {
            throw new AcessoNegado(
                    "A programação deste evento só pode ser alterada pelo organizador dele "
                            + "ou por quem tem acesso administrativo.");
        }
    }

    /**
     * Consultar a programação: o organizador do evento <b>ou</b> quem consulta todos.
     *
     * <p>A separação entre este método e {@link #exigirAlcanceDeEscritaNoEvento} é a distinção
     * que as decisões <b>E-23</b> e <b>E-26</b> obrigaram a fazer: <i>ler</i> e <i>alterar</i>
     * deixaram de ter a mesma guarda. O
     * administrador consulta qualquer evento porque a seção 3 lhe dá isso nominalmente; alterar
     * continua com o dono, e quem recusa é o mesmo código de antes.</p>
     */
    private void exigirAcessoDeLeituraAoEvento(SessaoDeUsuario sessao, IdEvento eventoId) {
        Evento evento = carregarEvento(sessao, eventoId);

        if (!ehDono(sessao, evento)
                && !sessao.pode(OperacaoProtegida.CONSULTAR_TODOS_OS_EVENTOS)) {
            throw new AcessoNegado("A programação deste evento é do organizador dele.");
        }
    }

    private Evento carregarEvento(SessaoDeUsuario sessao, IdEvento eventoId) {
        sessao.exigirPermissao(OperacaoProtegida.GERENCIAR_EVENTO);

        return eventos.buscarPorId(eventoId)
                .orElseThrow(() -> new RecursoNaoEncontrado("Evento não encontrado: " + eventoId.valor() + "."));
    }

    private static boolean ehDono(SessaoDeUsuario sessao, Evento evento) {
        return evento.organizadorId().equals(sessao.usuarioId());
    }
}
