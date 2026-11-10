package br.ueg.eventos.aplicacao.casodeuso;

import br.ueg.eventos.aplicacao.erro.RecursoNaoEncontrado;
import br.ueg.eventos.aplicacao.porta.EventoRepository;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.evento.AntecedenciaDeCancelamento;
import br.ueg.eventos.dominio.evento.Evento;
import br.ueg.eventos.dominio.inscricao.PoliticaDeInscricao;
import br.ueg.eventos.dominio.evento.TituloDoEvento;
import br.ueg.eventos.dominio.evento.ModalidadeDoEvento;
import br.ueg.eventos.dominio.evento.LocalDoEvento;
import br.ueg.eventos.dominio.evento.DescricaoDoEvento;
import br.ueg.eventos.dominio.evento.OperadorDoEvento;
import br.ueg.eventos.dominio.evento.PeriodoDoEvento;
import br.ueg.eventos.dominio.usuario.OperacaoProtegida;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

/**
 * RF-04 — <i>criar, editar, consultar e encerrar eventos</i>. RF-06 — os eventos do organizador.
 *
 * <h2>Autorização em dois níveis, e por que os dois</h2>
 *
 * <p>A {@link SessaoDeUsuario} responde se o <b>perfil</b> permite gerenciar evento (RNF-06); o
 * agregado {@code Evento} responde se <b>aquele</b> organizador é o dono (RF-04). São perguntas
 * diferentes: um organizador qualquer pode criar eventos, mas não pode publicar o evento de
 * outro. Se só a primeira existisse, qualquer organizador encerraria o evento alheio.</p>
 *
 * <p>Este caso de uso não reimplementa a segunda: ele chama {@code evento.publicar(operador)} e
 * deixa o agregado recusar. É a diferença entre orquestrar e decidir.</p>
 */
public final class GerenciarEvento {

    private final EventoRepository eventos;

    public GerenciarEvento(EventoRepository eventos) {
        this.eventos = eventos;
    }

    /** RF-04: criar. O evento nasce em RASCUNHO, porque é o construtor do domínio que decide. */
    /**
     * Dados de um evento — RF-04.
     *
     * <p>Um record em vez de seis parâmetros soltos: com seis, trocar título por descrição na
     * chamada compila e passa em qualquer teste que não compare os dois textos.</p>
     *
     * @param local pode ser {@code null} quando a modalidade não exige
     */
    public record DadosDoEvento(
            String titulo,
            String descricao,
            ZonedDateTime inicio,
            ZonedDateTime fim,
            ModalidadeDoEvento modalidade,
            String local,
            PoliticaDeInscricao politicaDeInscricao,
            Integer antecedenciaDeCancelamentoEmHoras) {}

    public IdEvento criar(SessaoDeUsuario sessao, DadosDoEvento dados) {
        sessao.exigirPermissao(OperacaoProtegida.GERENCIAR_EVENTO);

        IdEvento id = new IdEvento(UUID.randomUUID());
        eventos.guardar(new Evento(
                id,
                sessao.usuarioId(),
                new TituloDoEvento(dados.titulo()),
                new DescricaoDoEvento(dados.descricao()),
                new PeriodoDoEvento(dados.inicio(), dados.fim()),
                dados.modalidade(),
                localDe(dados.local())));

        // RF-04 "regras gerais": aplicadas depois de criar, porque o construtor ja garante o
        // padrao -- e um pedido que nao as informe continua criando um evento valido.
        aplicarRegras(sessao, id, dados);
        return id;
    }

    /**
     * RF-04 — editar.
     *
     * <h2>Por que uma chamada só, e não duas rotas</h2>
     *
     * <p>Quem edita preenche um formulário inteiro e salva uma vez. O caso de uso recebe tudo e
     * pede ao agregado as duas mudanças; é o <b>agregado</b> quem sabe que texto se corrige
     * depois de publicado e que data não. Separar em duas operações aqui obrigaria a interface a
     * conhecer essa regra para escolher qual chamar — e a regra sairia do domínio pela porta dos
     * fundos.</p>
     *
     * <p>A ordem importa: a apresentação primeiro. Assim, num evento publicado, corrigir o
     * título funciona e a tentativa de mudar a data é recusada logo depois — a pessoa recebe o
     * erro certo, e não um "não pode editar" que esconderia o que de fato mudou.</p>
     */
    public void editar(SessaoDeUsuario sessao, IdEvento eventoId, DadosDoEvento dados) {
        sessao.exigirPermissao(OperacaoProtegida.GERENCIAR_EVENTO);

        Evento evento = carregar(eventoId);
        evento.corrigirApresentacao(
                operador(sessao),
                new TituloDoEvento(dados.titulo()),
                new DescricaoDoEvento(dados.descricao()));

        if (evento.situacao().aceitaMudarRealizacao()) {
            evento.mudarRealizacao(
                    operador(sessao),
                    new PeriodoDoEvento(dados.inicio(), dados.fim()),
                    dados.modalidade(),
                    localDe(dados.local()));
            evento.definirRegrasGerais(
                    operador(sessao), politicaDe(dados), antecedenciaDe(dados));
        }
        eventos.guardar(evento);
    }

    private void aplicarRegras(SessaoDeUsuario sessao, IdEvento id, DadosDoEvento dados) {
        Evento evento = carregar(id);
        evento.definirRegrasGerais(operador(sessao), politicaDe(dados), antecedenciaDe(dados));
        eventos.guardar(evento);
    }

    /** Ausente significa "mantém o padrão", e não "sem política". */
    private static PoliticaDeInscricao politicaDe(DadosDoEvento dados) {
        return dados.politicaDeInscricao() == null
                ? PoliticaDeInscricao.EVENTO_COM_ESCOLHA_DE_ATIVIDADES
                : dados.politicaDeInscricao();
    }

    private static AntecedenciaDeCancelamento antecedenciaDe(DadosDoEvento dados) {
        return dados.antecedenciaDeCancelamentoEmHoras() == null
                ? AntecedenciaDeCancelamento.PADRAO
                : new AntecedenciaDeCancelamento(dados.antecedenciaDeCancelamentoEmHoras());
    }

    /** Texto em branco é local <b>não informado</b>, e não local vazio. */
    private static LocalDoEvento localDe(String informado) {
        return informado == null || informado.isBlank() ? null : new LocalDoEvento(informado);
    }

    /** RF-04: publicar. Quem recusa organizador alheio é o agregado. */
    public void publicar(SessaoDeUsuario sessao, IdEvento eventoId) {
        sessao.exigirPermissao(OperacaoProtegida.GERENCIAR_EVENTO);

        Evento evento = carregar(eventoId);
        evento.publicar(operador(sessao));
        eventos.guardar(evento);
    }

    /**
     * RF-04: encerrar.
     *
     * <p>Exige {@code ENCERRAR_EVENTO}, que é operação distinta de {@code GERENCIAR_EVENTO} no
     * enum do domínio. Poderiam ser a mesma; não são, porque encerrar é irreversível e o
     * projeto quis poder separar quem faz uma coisa de quem faz a outra sem mexer em código.</p>
     */
    public void encerrar(SessaoDeUsuario sessao, IdEvento eventoId) {
        sessao.exigirPermissao(OperacaoProtegida.ENCERRAR_EVENTO);

        Evento evento = carregar(eventoId);
        evento.encerrar(operador(sessao));
        eventos.guardar(evento);
    }

    /**
     * RF-06: os eventos sob responsabilidade de quem está operando.
     *
     * <h2>Quem decide é a permissão, não o identificador</h2>
     *
     * <p>A versão anterior exigia {@code GERENCIAR_EVENTO} e depois filtrava por dono. Para o
     * administrador — que tem a permissão e não é dono de evento nenhum — isso devolvia lista
     * vazia, contra a seção 3 do protocolo: <i>"pode consultar dados de todos os eventos"</i>.
     * A permissão dizia que ele podia, e o filtro seguinte garantia que não havia nada.</p>
     *
     * <p>Repare que a pergunta não é "é administrador?": é "pode consultar todos?". Quem
     * responde é {@code Usuario.podeExecutar}, no domínio — se um quarto perfil aparecer com
     * essa atribuição, ele passa por aqui sem que esta linha mude.</p>
     */
    public List<Evento> meusEventos(SessaoDeUsuario sessao) {
        sessao.exigirPermissao(OperacaoProtegida.GERENCIAR_EVENTO);

        return sessao.pode(OperacaoProtegida.CONSULTAR_TODOS_OS_EVENTOS)
                ? eventos.listarTodos()
                : eventos.listarDoOrganizador(sessao.usuarioId());
    }

    /**
     * RF-10: o catálogo público.
     *
     * <p>Não recebe sessão: é o único caminho de leitura aberto a quem não está autenticado, e
     * essa ausência de parâmetro é a documentação disso. O filtro vem de
     * {@code SituacaoDoEvento.visivelPublicamente()}, no domínio.</p>
     */
    public List<Evento> catalogoPublico() {
        return eventos.listarVisiveisPublicamente();
    }

    /** RF-04: consultar. Também público — um evento visível é visível para qualquer pessoa. */
    public Evento consultarPublico(IdEvento eventoId) {
        Evento evento = carregar(eventoId);
        if (!evento.estaVisivelPublicamente()) {
            throw new RecursoNaoEncontrado("Evento não encontrado: " + eventoId.valor() + ".");
        }
        return evento;
    }

    /**
     * Traduz a permissão de quem está operando em <b>alcance</b> sobre o evento — RN-18.
     *
     * <p>É aqui, e só aqui, que o perfil vira alcance. O agregado {@code Evento} recebe a decisão
     * pronta e continua sem importar {@code usuario}; quem pergunta a
     * {@code Usuario.podeExecutar} é esta camada, que é a que pode.</p>
     *
     * <p>Repare que a pergunta não é "é administrador?": é "pode alterar qualquer evento?". Um
     * quarto perfil com essa atribuição passa por aqui sem que esta linha mude.</p>
     */
    private static OperadorDoEvento operador(SessaoDeUsuario sessao) {
        return sessao.pode(OperacaoProtegida.ALTERAR_QUALQUER_EVENTO)
                ? OperadorDoEvento.administrativo(sessao.usuarioId())
                : OperadorDoEvento.dono(sessao.usuarioId());
    }

    private Evento carregar(IdEvento eventoId) {
        if (eventoId == null) {
            throw new ValorInvalido("A operação exige o identificador do evento.");
        }
        return eventos.buscarPorId(eventoId)
                .orElseThrow(() -> new RecursoNaoEncontrado("Evento não encontrado: " + eventoId.valor() + "."));
    }
}
