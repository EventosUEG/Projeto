package br.ueg.eventos.aplicacao.casodeuso;

import br.ueg.eventos.aplicacao.erro.ConflitoDeDados;
import br.ueg.eventos.aplicacao.erro.RecursoNaoEncontrado;
import br.ueg.eventos.aplicacao.porta.AtividadeRepository;
import br.ueg.eventos.aplicacao.porta.EventoRepository;
import br.ueg.eventos.aplicacao.porta.HistoricoDeFrequenciaRepository;
import br.ueg.eventos.aplicacao.porta.InscricaoRepository;
import br.ueg.eventos.aplicacao.porta.Relogio;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.evento.Evento;
import br.ueg.eventos.dominio.frequencia.ChaveDeFrequencia;
import br.ueg.eventos.dominio.frequencia.HistoricoDeFrequencia;
import br.ueg.eventos.dominio.inscricao.ControleDeVagas;
import br.ueg.eventos.dominio.inscricao.IdInscricao;
import br.ueg.eventos.dominio.inscricao.Inscricao;
import br.ueg.eventos.dominio.inscricao.PoliticaDeInscricao;
import br.ueg.eventos.dominio.inscricao.PrazoDeCancelamento;
import br.ueg.eventos.dominio.programacao.AgendaPessoal;
import br.ueg.eventos.dominio.programacao.Atividade;
import br.ueg.eventos.dominio.programacao.PoliticaDeConflito;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * RF-12 a RF-16 e RF-19 — inscrever, escolher atividades, respeitar vagas, cancelar.
 *
 * <h2>É aqui que as decisões E-02 e E-03 se encontram</h2>
 *
 * <p><b>E-02.</b> A agenda pessoal deriva exclusivamente das inscrições confirmadas — o
 * participante não acrescenta itens à mão. Isso só atende RF-16, que fala em "selecionar
 * atividades de interesse", porque a escolha acontece <b>no ato da inscrição</b>: é o parâmetro
 * {@code atividadeId} deste caso de uso.</p>
 *
 * <p><b>E-03.</b> O conflito de horário impede a inscrição, e não apenas a montagem da agenda.
 * Cumprir isso sem acoplar os pacotes do domínio é exatamente o trabalho desta classe: ela
 * carrega as atividades em que a pessoa já está inscrita, carrega a pretendida e aplica a mesma
 * {@code PoliticaDeConflito} que a programação usa. Os pacotes {@code inscricao} e
 * {@code programacao} continuam sem se conhecer — quem cruza a fronteira é a camada de
 * aplicação, que é o lugar certo para orquestração.</p>
 *
 * <h2>A ordem das verificações não é arbitrária</h2>
 *
 * <p>Primeiro o evento existe e está aberto; depois a repetição (RN-05, RN-06); depois o
 * conflito (RN-07); só então a vaga é reservada. Reservar antes e desfazer depois deixaria
 * rastro se algo falhasse no meio — e {@code ControleDeVagas} é justamente o objeto que não
 * pode ficar inconsistente.</p>
 *
 * <h2>O histórico de frequência nasce junto</h2>
 *
 * <p>Ao confirmar inscrição em atividade, um {@code HistoricoDeFrequencia} vazio é criado. Sem
 * ele, o relatório de RF-23 não conseguiria distinguir "inscrito que não compareceu" de "não
 * inscrito" — e a primeira é justamente a informação que o organizador quer.</p>
 */
public final class RealizarInscricao {

    private final InscricaoRepository inscricoes;
    private final EventoRepository eventos;
    private final AtividadeRepository atividades;
    private final HistoricoDeFrequenciaRepository frequencias;
    private final Relogio relogio;

    public RealizarInscricao(
            InscricaoRepository inscricoes,
            EventoRepository eventos,
            AtividadeRepository atividades,
            HistoricoDeFrequenciaRepository frequencias,
            Relogio relogio) {
        this.inscricoes = inscricoes;
        this.eventos = eventos;
        this.atividades = atividades;
        this.frequencias = frequencias;
        this.relogio = relogio;
    }

    /**
     * Inscreve e confirma.
     *
     * <p>A capacidade não é parâmetro: ela vem de {@code atividade.limiteDeVagas()}, que RF-13
     * torna configurável. Recebê-la de fora permitiria a cada chamador informar um limite
     * diferente, e duas telas confirmariam números incompatíveis de inscritos.</p>
     *
     * @param atividadeId a atividade escolhida (RF-16), ou {@code null} para inscrição só no evento
     */
    public IdInscricao executar(SessaoDeUsuario sessao, IdEvento eventoId, IdAtividade atividadeId) {

        Evento evento = eventos.buscarPorId(eventoId)
                .orElseThrow(() -> new RecursoNaoEncontrado("Evento não encontrado: " + eventoId.valor() + "."));

        if (!evento.estaVisivelPublicamente()) {
            throw new RecursoNaoEncontrado("Evento não encontrado: " + eventoId.valor() + ".");
        }

        exigirSemRepeticao(sessao, eventoId, atividadeId);

        if (atividadeId != null) {
            exigirSemConflito(sessao, eventoId, atividadeId);
        }

        Inscricao inscricao = new Inscricao(
                new IdInscricao(UUID.randomUUID()),
                sessao.usuarioId(),
                eventoId,
                atividadeId,
                politicaDe(evento, atividadeId),
                relogio.agora());

        // RF-14: a vaga so e consumida na confirmacao, e quem conta e o ControleDeVagas.
        inscricao.confirmar(vagasDe(atividadeId));
        inscricoes.guardar(inscricao);

        if (atividadeId != null) {
            abrirHistoricoDeFrequencia(sessao, atividadeId);
        }
        return inscricao.id();
    }

    /**
     * RF-15 — cancelar dentro do prazo e liberar a vaga.
     *
     * <h2>Quem decide o prazo</h2>
     *
     * <p>O servidor, sempre. Até a tarefa de integração das telas, este método recebia o
     * {@code prazoLimite} como parâmetro, e a borda HTTP o lia do corpo do pedido. O efeito era
     * que <b>o cancelamento não tinha prazo nenhum</b>: bastava o cliente enviar uma data
     * distante para cancelar uma inscrição de um evento já encerrado, e enviar uma data passada
     * para recusar um cancelamento legítimo. RF-15 diz "conforme prazo"; com o prazo vindo de
     * fora, quem o definia era quem estava sendo verificado.</p>
     *
     * <p>O limite passou a ser o <b>início do evento</b> — um fato que o próprio {@code Evento}
     * já carrega, sem coluna nova e sem configuração. Depois que a programação começa, a vaga
     * devolvida não tem mais a quem servir, que é a razão de existir o prazo.</p>
     */
    public void cancelar(SessaoDeUsuario sessao, IdInscricao inscricaoId) {
        Inscricao inscricao = inscricoes.buscarPorId(inscricaoId)
                .orElseThrow(() ->
                        new RecursoNaoEncontrado("Inscrição não encontrada: " + inscricaoId.valor() + "."));

        // 404 e nao 403: responder "proibido" confirmaria que a inscricao existe.
        if (!inscricao.participanteId().equals(sessao.usuarioId())) {
            throw new RecursoNaoEncontrado("Inscrição não encontrada: " + inscricaoId.valor() + ".");
        }

        ControleDeVagas vagas = vagasDe(inscricao.atividadeId().orElse(null));
        inscricao.cancelar(relogio.agora(), prazoDoEvento(inscricao.eventoId()), vagas);
        inscricoes.guardar(inscricao);
    }

    /**
     * O prazo de RF-15 — quem o calcula é o próprio evento.
     *
     * <p>Ele tem as duas metades: o início e a antecedência configurada pelo organizador. Fazer
     * a conta aqui obrigaria o caso de uso a conhecer a fórmula, e o dia em que a regra mudasse
     * — de horas antes para dias, por exemplo — a mudança seria aqui, longe de onde a regra
     * mora.</p>
     */
    private PrazoDeCancelamento prazoDoEvento(IdEvento eventoId) {
        Evento evento = eventos.buscarPorId(eventoId)
                .orElseThrow(() ->
                        new RecursoNaoEncontrado("Evento não encontrado: " + eventoId.valor() + "."));

        return new PrazoDeCancelamento(evento.prazoDeCancelamento());
    }

    /**
     * RF-17 e RN-08 — a agenda pessoal, em ordem cronológica.
     *
     * <p>Ela é <b>derivada</b>, nunca armazenada: as inscrições confirmadas dizem quais
     * atividades entram, e {@code Programacao} ordena. Guardar a agenda criaria uma segunda
     * fonte de verdade que envelheceria a cada cancelamento.</p>
     */
    public List<Atividade> agendaPessoal(SessaoDeUsuario sessao, IdEvento eventoId) {
        List<IdAtividade> escolhidas = new ArrayList<>();
        inscricoes.listarConfirmadasDoParticipante(sessao.usuarioId(), eventoId)
                .forEach(inscricao -> inscricao.atividadeId().ifPresent(escolhidas::add));

        return atividades.listarPorIds(escolhidas).stream()
                .sorted((uma, outra) -> uma.horario().inicio().compareTo(outra.horario().inicio()))
                .toList();
    }

    /**
     * RF-15 — as inscrições confirmadas deste participante neste evento.
     *
     * <h2>Por que ela existe, se já existe a agenda</h2>
     *
     * <p>A agenda devolve {@code Atividade}: é o que a tela precisa para <b>mostrar</b> o dia.
     * Cancelar precisa de outra coisa — do {@code IdInscricao}, que a atividade não carrega.
     * Sem esta consulta, uma tela só conseguiria cancelar a inscrição que ela mesma acabou de
     * criar, e perderia essa possibilidade ao recarregar a página. RF-15 ficaria implementado
     * no servidor e inalcançável na interface.</p>
     *
     * <p>Devolve só as confirmadas, que são exatamente as canceláveis: oferecer o botão sobre
     * uma inscrição já cancelada seria oferecer uma ação que o domínio vai recusar.</p>
     */
    public List<Inscricao> minhasInscricoes(SessaoDeUsuario sessao, IdEvento eventoId) {
        return inscricoes.listarConfirmadasDoParticipante(sessao.usuarioId(), eventoId);
    }

    // ------------------------------------------------------------------ apoio

    private void exigirSemRepeticao(SessaoDeUsuario sessao, IdEvento eventoId, IdAtividade atividadeId) {
        if (atividadeId == null) {
            if (inscricoes.existeConfirmadaNoEvento(sessao.usuarioId(), eventoId)) {
                throw new ConflitoDeDados("Você já está inscrito neste evento.");
            }
        } else if (inscricoes.existeConfirmadaNaAtividade(sessao.usuarioId(), atividadeId)) {
            throw new ConflitoDeDados("Você já está inscrito nesta atividade.");
        }
    }

    /**
     * Decisão E-03: o conflito de horário impede a inscrição.
     *
     * <h2>Qual "conflito", e por que a distinção importa</h2>
     *
     * <p>O sistema tem duas noções de conflito, e trocá-las foi um defeito real deste método:</p>
     *
     * <ul>
     *   <li><b>Programação</b> (RF-07): duas atividades disputam o <i>mesmo local</i> em
     *       horários sobrepostos. Em locais diferentes coexistem — RN-03 permite simultâneas.
     *       Quem responde é {@code Atividade.conflitaCom}, que compara local.</li>
     *   <li><b>Agenda de uma pessoa</b> (RF-18): os <i>horários</i> se sobrepõem, <b>local
     *       irrelevante</b>. Ninguém assiste a duas palestras ao mesmo tempo em salas
     *       diferentes. Quem responde é {@code AgendaPessoal}, que não olha o local.</li>
     * </ul>
     *
     * <p>A primeira versão aplicava o critério da <i>programação</i> à agenda, filtrando por
     * {@code conflitaCom}. O efeito era que a verificação <b>nunca disparava</b>: um par no
     * mesmo local e horário sequer consegue ser cadastrado, e um par em salas diferentes passava
     * batido. A decisão E-03 existia no documento e não no código — e o teste que a cobria
     * afirmava o comportamento errado, porque foi escrito olhando a implementação.</p>
     *
     * <p>Agora quem decide é {@code AgendaPessoal}, montada com a mesma
     * {@code PoliticaDeConflito.BLOQUEAR}. RN-07 exige política única, e ela continua sendo uma
     * só — o que muda entre os dois casos é o <b>conjunto de candidatas</b> que cada contexto
     * apresenta, e isso é decisão do contexto, não da política.</p>
     */
    private void exigirSemConflito(SessaoDeUsuario sessao, IdEvento eventoId, IdAtividade atividadeId) {
        Atividade pretendida = atividades.buscarPorId(atividadeId)
                .orElseThrow(() ->
                        new RecursoNaoEncontrado("Atividade não encontrada: " + atividadeId.valor() + "."));

        AgendaPessoal agenda = new AgendaPessoal(PoliticaDeConflito.BLOQUEAR);
        agendaPessoalInterna(sessao, eventoId).forEach(agenda::adicionar);

        // Lanca ConflitoDeHorario, do dominio, quando houver sobreposicao de horario.
        agenda.adicionar(pretendida);
    }

    private List<Atividade> agendaPessoalInterna(SessaoDeUsuario sessao, IdEvento eventoId) {
        List<IdAtividade> escolhidas = new ArrayList<>();
        inscricoes.listarConfirmadasDoParticipante(sessao.usuarioId(), eventoId)
                .forEach(inscricao -> inscricao.atividadeId().ifPresent(escolhidas::add));
        return atividades.listarPorIds(escolhidas);
    }

    /**
     * Reconstrói o controle de vagas da atividade a partir do que já está confirmado.
     *
     * <p>É reconstruído a cada operação em vez de mantido em memória de propósito: a API pode
     * ter mais de uma instância, e um contador em memória divergiria. As inscrições confirmadas
     * no banco são a fonte de verdade, e {@code reservar} é idempotente por
     * {@code IdInscricao} — por isso reprocessar não consome vaga duas vezes (RNF-11).</p>
     */
    private ControleDeVagas vagasDe(IdAtividade atividadeId) {
        if (atividadeId == null) {
            return ControleDeVagas.ilimitado();
        }
        ControleDeVagas vagas = atividades.buscarPorId(atividadeId)
                .orElseThrow(() ->
                        new RecursoNaoEncontrado("Atividade não encontrada: " + atividadeId.valor() + "."))
                .controleDeVagas();

        inscricoes.listarConfirmadasDaAtividade(atividadeId)
                .forEach(confirmada -> vagas.reservar(confirmada.id()));

        return vagas;
    }

    /**
     * RF-13 — a política é do <b>evento</b>, e o organizador a define.
     *
     * <h2>O que isto substituiu</h2>
     *
     * <p>Antes, a política era deduzida do que o participante fazia: escolheu atividade, virou
     * {@code EVENTO_COM_ESCOLHA_DE_ATIVIDADES}; não escolheu, virou {@code SOMENTE_EVENTO}. Ou
     * seja, quem decidia a regra era quem estava sujeito a ela — e o organizador, que o critério
     * de RF-13 nomeia como quem define, não definia nada.</p>
     *
     * <p>O sintoma que denunciava isso: {@code POR_ATIVIDADE} existia no enum, tinha
     * comportamento próprio e seis testes, e <b>nenhum caminho do sistema a produzia</b>.</p>
     *
     * <p>{@code validarAlvo} é quem recusa a combinação errada, e é polimórfico: cada política
     * sabe o que exige. Um {@code if} aqui precisaria ser reencontrado a cada política nova.</p>
     */
    private static PoliticaDeInscricao politicaDe(Evento evento, IdAtividade atividadeId) {
        PoliticaDeInscricao politica = evento.politicaDeInscricao();
        politica.validarAlvo(atividadeId);
        return politica;
    }

    private void abrirHistoricoDeFrequencia(SessaoDeUsuario sessao, IdAtividade atividadeId) {
        ChaveDeFrequencia chave = new ChaveDeFrequencia(sessao.usuarioId(), atividadeId);
        if (!frequencias.existePorId(chave)) {
            frequencias.guardar(new HistoricoDeFrequencia(chave));
        }
    }

    /** Consulta simples usada pela API para montar a tela de confirmação. */
    public Optional<Inscricao> consultar(SessaoDeUsuario sessao, IdInscricao inscricaoId) {
        return inscricoes.buscarPorId(inscricaoId)
                .filter(inscricao -> inscricao.participanteId().equals(sessao.usuarioId()));
    }
}
