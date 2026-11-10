package br.ueg.eventos.aplicacao.casodeuso;

import br.ueg.eventos.aplicacao.erro.AcessoNegado;
import br.ueg.eventos.aplicacao.erro.RecursoNaoEncontrado;
import br.ueg.eventos.aplicacao.porta.AtividadeRepository;
import br.ueg.eventos.aplicacao.porta.EventoRepository;
import br.ueg.eventos.aplicacao.porta.GeradorDeToken;
import br.ueg.eventos.aplicacao.porta.HistoricoDeFrequenciaRepository;
import br.ueg.eventos.aplicacao.porta.InscricaoRepository;
import br.ueg.eventos.aplicacao.porta.Relogio;
import br.ueg.eventos.aplicacao.porta.UsuarioRepository;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.frequencia.AutorizacaoDeFrequencia;
import br.ueg.eventos.dominio.frequencia.ChaveDeFrequencia;
import br.ueg.eventos.dominio.frequencia.HistoricoDeFrequencia;
import br.ueg.eventos.dominio.frequencia.PoliticaDeFrequencia;
import br.ueg.eventos.dominio.frequencia.RegistroDeFrequencia;
import br.ueg.eventos.dominio.frequencia.SituacaoDePresenca;
import br.ueg.eventos.dominio.frequencia.TipoDeMarcacao;
import br.ueg.eventos.dominio.frequencia.TokenDeFrequencia;
import br.ueg.eventos.dominio.frequencia.TokenNaoReconhecido;
import br.ueg.eventos.aplicacao.porta.TokenDeFrequenciaRepository;
import br.ueg.eventos.dominio.programacao.Atividade;
import br.ueg.eventos.dominio.usuario.OperacaoProtegida;
import java.time.Duration;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * RF-19 a RF-23 — token, leitura por QR Code, correção manual e situação de presença.
 *
 * <h2>O token é gerado pela porta, não aqui</h2>
 *
 * <p>RN-10 exige que o QR Code não carregue dado pessoal e não seja adivinhável. Este caso de
 * uso pede o valor a {@link GeradorDeToken} e o embrulha em {@code TokenDeFrequencia}, que
 * verifica o formato. A validade sai do {@link Relogio} — nunca de {@code Instant.now()}, para
 * que o teste de expiração seja escrevível.</p>
 *
 * <h2>A autorização atravessa como contrato, não como usuário</h2>
 *
 * <p>{@code corrigir} recebe uma {@link AutorizacaoDeFrequencia}, que este caso de uso preenche
 * a partir de {@code Usuario.podeExecutar(REGISTRAR_FREQUENCIA)}. O pacote {@code frequencia}
 * continua sem importar {@code usuario}: ele recebe a resposta pronta, e não a pessoa. É a
 * decisão E-10 em uso.</p>
 *
 * <h2>Presença é calculada, nunca lida</h2>
 *
 * <p>{@link #situacaoPorParticipante} calcula com a política da atividade em cada chamada.
 * Guardar o resultado criaria um valor que passaria a divergir dos registros no dia em que a
 * política mudasse — que é justamente o que RN-12 e RN-17 impedem.</p>
 */
public final class GerenciarFrequencia {

    private final HistoricoDeFrequenciaRepository frequencias;
    private final AtividadeRepository atividades;
    private final EventoRepository eventos;
    private final InscricaoRepository inscricoes;
    private final UsuarioRepository usuarios;
    private final GeradorDeToken geradorDeToken;
    private final TokenDeFrequenciaRepository tokens;
    private final Relogio relogio;

    public GerenciarFrequencia(
            HistoricoDeFrequenciaRepository frequencias,
            AtividadeRepository atividades,
            EventoRepository eventos,
            InscricaoRepository inscricoes,
            UsuarioRepository usuarios,
            GeradorDeToken geradorDeToken,
            TokenDeFrequenciaRepository tokens,
            Relogio relogio) {
        this.frequencias = frequencias;
        this.atividades = atividades;
        this.eventos = eventos;
        this.inscricoes = inscricoes;
        this.usuarios = usuarios;
        this.geradorDeToken = geradorDeToken;
        this.tokens = tokens;
        this.relogio = relogio;
    }

    /** RF-20: o QR Code da atividade, válido por um tempo curto. */
    public TokenDeFrequencia gerarToken(SessaoDeUsuario sessao, IdAtividade atividadeId, Duration validade) {
        sessao.exigirPermissao(OperacaoProtegida.REGISTRAR_FREQUENCIA);
        carregarAtividade(atividadeId);

        TokenDeFrequencia token =
                new TokenDeFrequencia(geradorDeToken.gerar(), relogio.agora().plus(validade));

        // D-05: o emitido e guardado. Sem isso, a leitura nao teria contra o que conferir, e
        // o unico "controle" seria a validade que o proprio cliente informasse.
        tokens.guardar(atividadeId, token);
        return token;
    }

    /**
     * RF-21: registrar frequência pela leitura do QR Code.
     *
     * <p>Exige inscrição confirmada na atividade. Sem isso, qualquer pessoa com o token
     * marcaria presença numa atividade em que não está inscrita — e a avaliação de RF-26, que
     * depende de presença validada, herdaria o furo.</p>
     */
    public void registrarPorQrCode(
            SessaoDeUsuario sessao, IdAtividade atividadeId, String valorDoToken, TipoDeMarcacao tipo) {

        // 1. Eu emiti este valor, para ESTA atividade? A resposta vem do banco, nao do pedido.
        TokenDeFrequencia token = tokens.buscar(atividadeId, valorDoToken)
                .orElseThrow(() -> new TokenNaoReconhecido(
                        "Este código não foi emitido para esta atividade. "
                                + "Confira se leu o QR Code exibido nesta sala."));

        // 2. Ainda vale? A validade e a que foi gravada na emissao.
        token.exigirValidoEm(relogio.agora());

        // 3. Quem le precisa estar inscrito -- senao qualquer pessoa com o codigo marcaria
        //    presenca numa atividade em que nao esta, e RF-26 herdaria o furo.
        exigirInscricaoConfirmada(sessao.usuarioId(), atividadeId);

        // 4. RNF-11: a releitura do MESMO codigo pela MESMA pessoa e operacao sem efeito, nao
        //    erro. Sai em silencio, como o ControleDeVagas faz com a reserva repetida.
        if (!tokens.consumir(valorDoToken, sessao.usuarioId())) {
            return;
        }

        HistoricoDeFrequencia historico = historicoDe(sessao.usuarioId(), atividadeId);
        historico.registrar(RegistroDeFrequencia.porQrCode(
                sessao.usuarioId(), atividadeId, relogio.agora(), tipo));

        frequencias.guardar(historico);
    }

    /**
     * RF-22: lançamento ou correção manual, por quem está autorizado.
     *
     * <p>A marcação anterior não é apagada — {@code corrigir} acrescenta. RN-12 exige essa
     * rastreabilidade, e é o agregado que a garante, não este método.</p>
     */
    public void corrigirManualmente(
            SessaoDeUsuario sessao,
            IdUsuario participanteId,
            IdAtividade atividadeId,
            TipoDeMarcacao tipo,
            String motivo) {

        sessao.exigirPermissao(OperacaoProtegida.REGISTRAR_FREQUENCIA);

        HistoricoDeFrequencia historico = historicoDe(participanteId, atividadeId);
        historico.corrigir(
                RegistroDeFrequencia.manual(
                        participanteId, atividadeId, relogio.agora(), tipo, sessao.usuarioId(), motivo),
                autorizacaoVigente());

        frequencias.guardar(historico);
    }

    /**
     * RF-23: a situação de cada participante na atividade, pela regra vigente.
     *
     * <p>A regra não é parâmetro: ela vem de {@code atividade.criterioDePresenca()}, que RF-19
     * torna configurável. Recebê-la de fora permitiria a cada chamador escolher a sua, e dois
     * relatórios da mesma atividade poderiam discordar sobre quem esteve presente.</p>
     */
    /**
     * A situação de quem está perguntando — RF-23.
     *
     * <h2>Por que não exige permissão</h2>
     *
     * <p>{@link #situacaoPorParticipante} pede {@code REGISTRAR_FREQUENCIA} porque devolve a
     * presença de <b>todo mundo</b>, e isso é trabalho de organizador. Esta devolve a de uma
     * pessoa só: a que está na sessão. Não há o que autorizar — ninguém precisa de permissão
     * para saber se marcou a própria presença.</p>
     *
     * <p>O participante não é parâmetro, e essa é a garantia: não existe assinatura em que se
     * peça a presença de outra pessoa, então não existe verificação para alguém esquecer de
     * fazer. É a mesma forma de {@code PUT /api/usuarios/eu}.</p>
     *
     * @return a situação e se a atividade já terminou, pelo relógio do servidor
     */
    public PresencaPropria minhaSituacao(SessaoDeUsuario sessao, IdAtividade atividadeId) {
        Atividade atividade = carregarAtividade(atividadeId);

        SituacaoDePresenca situacao = frequencias
                .buscarPorId(new ChaveDeFrequencia(sessao.usuarioId(), atividadeId))
                .map(historico -> historico.calcularSituacao(atividade.criterioDePresenca().politica()))
                .orElse(SituacaoDePresenca.AUSENTE);

        // Quem diz que o prazo passou e o relogio do SERVIDOR: relogio de navegador erra, e um
        // aviso baseado nele erraria junto.
        //
        // O prazo e o fim da propria atividade, e nada alem dele. Existiu aqui uma tolerancia
        // fixa de 40 minutos depois do fim; ela saiu porque era constante GLOBAL num ponto em
        // que a RN-09 exige politica POR ATIVIDADE. Ver o javadoc de PresencaPropria.
        boolean foraDoPrazo = relogio.agora().isAfter(atividade.horario().fim().toInstant());

        Set<TipoDeMarcacao> marcacoes = frequencias
                .buscarPorId(new ChaveDeFrequencia(sessao.usuarioId(), atividadeId))
                .map(historico -> historico.registros().stream()
                        .map(RegistroDeFrequencia::tipo)
                        .collect(Collectors.toCollection(() -> EnumSet.noneOf(TipoDeMarcacao.class))))
                .orElseGet(() -> EnumSet.noneOf(TipoDeMarcacao.class));

        return new PresencaPropria(situacao, foraDoPrazo, Set.copyOf(marcacoes));
    }


    /**
     * O que uma pessoa precisa saber sobre a própria presença numa atividade — RF-23.
     *
     * <h2>Nada aqui é regra</h2>
     *
     * <p>Este retrato existe para a tela escolher o que dizer. {@code foraDoPrazo} <b>não</b>
     * recusa marcação nenhuma: {@code registrarPorQrCode} continua aceitando enquanto houver
     * token válido, e quem de fato fecha a janela é a validade do token, decidida pelo
     * organizador a cada emissão.</p>
     *
     * <h2>Uma tolerância que existiu aqui, e por que foi removida</h2>
     *
     * <p>{@code foraDoPrazo} já considerou o fim da atividade <b>mais 40 minutos fixos</b>. A
     * justificativa era razoável — sala que atrasa é o caso comum, e quem fosse marcar às 11h15
     * numa atividade prevista para as 11h não estava atrasado — e o efeito era apenas de
     * rótulo.</p>
     *
     * <p>Ela saiu mesmo assim, porque era uma <b>constante global</b> num ponto em que a RN-09
     * exige o contrário: <i>"cada atividade possui sua própria política de frequência"</i>.
     * Quarenta minutos valiam igual para prova, minicurso e mesa-redonda. Enquanto fosse só
     * rótulo, ficava fora do alcance da regra — mas bastaria uma linha para passar a recusar
     * marcação, e nesse dia seria uma política de frequência global, contra a RN-09.</p>
     *
     * <p>Sem ela, o prazo vem inteiramente de um dado que já é por atividade: o {@code fim} do
     * próprio horário. Não há o que configurar, porque não há constante. Se a tolerância voltar
     * a ser desejada, o lugar dela é {@code CriterioDePresenca} ou o horário da atividade — não
     * um número fixo nesta classe.</p>
     *
     * @param foraDoPrazo se o relógio do servidor já passou do fim da atividade
     * @param marcacoes os tipos já registrados; é o que permite a tela dizer "falta a saída"
     *                  numa atividade {@code ENTRADA_E_SAIDA}, em vez de só "parcial"
     */
    public record PresencaPropria(
            SituacaoDePresenca situacao, boolean foraDoPrazo, Set<TipoDeMarcacao> marcacoes) {}

    public Map<IdUsuario, SituacaoDePresenca> situacaoPorParticipante(
            SessaoDeUsuario sessao, IdAtividade atividadeId) {

        sessao.exigirPermissao(OperacaoProtegida.REGISTRAR_FREQUENCIA);
        PoliticaDeFrequencia politica = carregarAtividade(atividadeId).criterioDePresenca().politica();

        Map<IdUsuario, SituacaoDePresenca> situacoes = new LinkedHashMap<>();
        frequencias.listarDaAtividade(atividadeId).forEach(historico ->
                situacoes.put(historico.chave().participanteId(), historico.calcularSituacao(politica)));

        return Map.copyOf(situacoes);
    }

    // ------------------------------------------------------------------ apoio

    /**
     * Traduz o perfil do operador no contrato que o domínio de frequência entende.
     *
     * <p>Repare que o que atravessa a fronteira é uma função booleana, não o {@code Usuario}. É
     * o que permite ao pacote {@code frequencia} decidir sobre autorização sem importar
     * {@code usuario} — a inversão de dependência do ROO-08 em um caso concreto.</p>
     */
    private AutorizacaoDeFrequencia autorizacaoVigente() {
        return responsavelId -> usuarios.buscarPorId(responsavelId)
                .map(usuario -> usuario.podeExecutar(OperacaoProtegida.REGISTRAR_FREQUENCIA))
                .orElse(false);
    }

    private HistoricoDeFrequencia historicoDe(IdUsuario participanteId, IdAtividade atividadeId) {
        ChaveDeFrequencia chave = new ChaveDeFrequencia(participanteId, atividadeId);
        return frequencias.buscarPorId(chave).orElseGet(() -> new HistoricoDeFrequencia(chave));
    }

    private Atividade carregarAtividade(IdAtividade atividadeId) {
        Atividade atividade = atividades.buscarPorId(atividadeId)
                .orElseThrow(() ->
                        new RecursoNaoEncontrado("Atividade não encontrada: " + atividadeId.valor() + "."));
        eventos.buscarPorId(atividade.eventoId())
                .orElseThrow(() -> new RecursoNaoEncontrado("Evento da atividade não encontrado."));
        return atividade;
    }

    private void exigirInscricaoConfirmada(IdUsuario participanteId, IdAtividade atividadeId) {
        if (!inscricoes.existeConfirmadaNaAtividade(participanteId, atividadeId)) {
            throw new AcessoNegado("Só quem tem inscrição confirmada na atividade registra frequência nela.");
        }
    }
}
