package br.ueg.eventos.aplicacao.casodeuso;

import br.ueg.eventos.aplicacao.erro.RecursoNaoEncontrado;
import br.ueg.eventos.aplicacao.porta.AtividadeRepository;
import br.ueg.eventos.aplicacao.porta.AvaliacaoRepository;
import br.ueg.eventos.aplicacao.porta.HistoricoDeFrequenciaRepository;
import br.ueg.eventos.aplicacao.porta.InscricaoRepository;
import br.ueg.eventos.aplicacao.porta.Relogio;
import br.ueg.eventos.dominio.avaliacao.Avaliacao;
import br.ueg.eventos.dominio.avaliacao.JanelaDeRespostas;
import br.ueg.eventos.dominio.avaliacao.Pergunta;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeEdicao;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeIdentificacao;
import br.ueg.eventos.dominio.avaliacao.Questionario;
import br.ueg.eventos.dominio.avaliacao.RespostaInformada;
import br.ueg.eventos.dominio.avaliacao.ResultadoConsolidado;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.frequencia.ChaveDeFrequencia;
import br.ueg.eventos.dominio.frequencia.PoliticaDeFrequencia;
import br.ueg.eventos.dominio.frequencia.SituacaoDePresenca;
import br.ueg.eventos.dominio.programacao.Atividade;
import br.ueg.eventos.dominio.programacao.AtividadeAvaliavel;
import br.ueg.eventos.dominio.usuario.OperacaoProtegida;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * RF-24 a RF-28 — criar questionário, responder e consolidar.
 *
 * <h2>Este caso de uso existe por causa de uma fronteira</h2>
 *
 * <p>O pacote {@code avaliacao} não conhece {@code inscricao} nem {@code frequencia}. Ele
 * conhece o contrato {@code AtividadeAvaliavel}, que pergunta duas coisas: "está inscrito?" e
 * "tem presença validada?". Alguém precisa responder — e esse alguém não pode ser um dos três
 * pacotes, senão eles passariam a se importar mutuamente.</p>
 *
 * <p>É aqui. {@link #atividadeAvaliavel} preenche o contrato consultando as portas de inscrição
 * e frequência. RN-13 e RF-26 ficam atendidos sem que nenhum pacote de domínio saia do lugar —
 * é o mesmo padrão que {@code AutorizacaoDeFrequencia} usa, e a evidência mais direta de ROO-08
 * no projeto.</p>
 *
 * <h2>Por que o repositório sozinho não serve para responder</h2>
 *
 * <p>{@code AvaliacaoRepository.buscarPorId} devolve um questionário cuja atividade responde
 * {@code false} às duas perguntas — o adaptador de persistência não tem como saber quem está
 * inscrito, e chutar {@code true} abriria RN-13. Por isso {@link #responder} <b>remonta</b> o
 * questionário com uma atividade ligada às portas certas.</p>
 */
public final class GerenciarAvaliacao {

    private final AvaliacaoRepository avaliacoes;
    private final AtividadeRepository atividades;
    private final InscricaoRepository inscricoes;
    private final HistoricoDeFrequenciaRepository frequencias;
    private final Relogio relogio;

    public GerenciarAvaliacao(
            AvaliacaoRepository avaliacoes,
            AtividadeRepository atividades,
            InscricaoRepository inscricoes,
            HistoricoDeFrequenciaRepository frequencias,
            Relogio relogio) {
        this.avaliacoes = avaliacoes;
        this.atividades = atividades;
        this.inscricoes = inscricoes;
        this.frequencias = frequencias;
        this.relogio = relogio;
    }

    /** RF-24 e RF-25: criar o questionário configurável, com os três tipos de pergunta. */
    public void criarQuestionario(
            SessaoDeUsuario sessao,
            IdAtividade atividadeId,
            String titulo,
            String instrucoes,
            PoliticaDeIdentificacao identificacao,
            PoliticaDeEdicao edicao,
            JanelaDeRespostas janela,
            List<Pergunta> perguntas) {

        sessao.exigirPermissao(OperacaoProtegida.GERENCIAR_EVENTO);

        Questionario questionario = new Questionario(
                titulo, instrucoes, atividadeAvaliavel(atividadeId), identificacao, edicao, janela);
        perguntas.forEach(questionario::adicionarPergunta);

        avaliacoes.guardar(questionario);
    }

    /**
     * RF-26 e RF-27: responder, com elegibilidade e resposta única.
     *
     * <p>Nenhuma das duas regras está escrita aqui: {@code Questionario.responder} verifica
     * elegibilidade (RN-13) e aplica a {@code PoliticaDeEdicao} (RN-14). O que este método faz é
     * ligar o questionário à atividade que sabe responder sobre inscrição e presença.</p>
     */
    public Avaliacao responder(
            SessaoDeUsuario sessao, IdAtividade atividadeId, List<String> conteudos) {

        Questionario gravado = carregar(atividadeId);
        Questionario comElegibilidade = religar(gravado, atividadeId);

        Avaliacao submetida = comElegibilidade.responder(
                sessao.usuarioId(),
                casarComAsPerguntas(comElegibilidade, conteudos),
                relogio.agora().atZone(ZoneId.systemDefault()).toLocalDateTime());

        avaliacoes.guardar(comElegibilidade);
        return submetida;
    }

    /**
     * Liga cada conteúdo à pergunta da <b>mesma</b> leitura do questionário, pela posição.
     *
     * <h2>O defeito que este método existe para impedir</h2>
     *
     * <p>Antes, {@code responder} recebia {@code List<RespostaInformada>} já montada, e quem a
     * montava era a borda HTTP — a partir de uma consulta <b>anterior</b> ao questionário. Com o
     * adaptador em memória isso funcionava, porque as duas leituras devolvem a mesma instância.
     * Com JDBC, a segunda leitura reconstitui objetos novos, e {@code Pergunta} compara por
     * identidade (por decisão registrada no seu javadoc: duas perguntas de mesmo enunciado são
     * perguntas distintas). O resultado era que <b>toda</b> resposta em produção era recusada
     * com "a pergunta não pertence a este questionário", enquanto a suíte ficava verde.</p>
     *
     * <p>Recebendo texto em vez de objetos ligados, a borda não tem mais como trazer perguntas
     * de outra leitura: não existe mais a oportunidade de errar. O casamento é por
     * <b>posição</b>, que é a ordem que {@code Questionario.perguntas()} publica.</p>
     *
     * <p>Conteúdo ausente vira {@code null}, e não é ignorado: uma pergunta obrigatória sem
     * resposta precisa chegar ao domínio para ser recusada lá. Descartá-la aqui transformaria
     * um formulário incompleto em submissão válida.</p>
     */
    private static List<RespostaInformada> casarComAsPerguntas(
            Questionario questionario, List<String> conteudos) {

        List<Pergunta> perguntas = questionario.perguntas();
        List<String> informados = conteudos == null ? List.of() : conteudos;

        List<RespostaInformada> respostas = new ArrayList<>();
        for (int posicao = 0; posicao < perguntas.size(); posicao++) {
            respostas.add(new RespostaInformada(
                    perguntas.get(posicao),
                    posicao < informados.size() ? informados.get(posicao) : null));
        }
        return respostas;
    }

    /**
     * RF-28: consolidar os resultados de uma atividade.
     *
     * <h2>Por que passa pelo religar</h2>
     *
     * <p>O consolidado nomeia a atividade, e o questionário recuperado do banco não sabe esse
     * nome: o adaptador só tem as colunas da tabela {@code questionario}, e preenchia o título da
     * atividade com o título do <b>questionário</b>. O relatório do evento inteiro saía com todos
     * os blocos rotulados igual, e duas atividades ficavam indistinguíveis.</p>
     *
     * <p>Quem sabe o nome é {@code AtividadeRepository}, e juntar os dois é orquestração — que é
     * trabalho daqui, não do adaptador. {@link #religar} já fazia exatamente isso para responder;
     * consolidar passou a usar o mesmo caminho.</p>
     */
    public ResultadoConsolidado consolidar(SessaoDeUsuario sessao, IdAtividade atividadeId) {
        sessao.exigirPermissao(OperacaoProtegida.GERENCIAR_EVENTO);
        return religar(carregar(atividadeId), atividadeId).consolidar();
    }

    /** RF-28: os resultados de todas as atividades de um evento. */
    public List<ResultadoConsolidado> consolidarEvento(SessaoDeUsuario sessao, IdEvento eventoId) {
        sessao.exigirPermissao(OperacaoProtegida.GERENCIAR_EVENTO);

        List<IdAtividade> daProgramacao =
                atividades.listarDoEvento(eventoId).stream().map(Atividade::id).toList();

        return avaliacoes.listarPorAtividades(daProgramacao).stream()
                .map(questionario -> religar(questionario, questionario.atividade().id()).consolidar())
                .toList();
    }

    /** O questionário para exibição. A atividade devolvida não responde elegibilidade. */
    public Questionario consultar(IdAtividade atividadeId) {
        return carregar(atividadeId);
    }

    // ------------------------------------------------------------------ apoio

    private Questionario carregar(IdAtividade atividadeId) {
        return avaliacoes.buscarPorId(atividadeId)
                .orElseThrow(() -> new RecursoNaoEncontrado(
                        "Esta atividade não tem questionário de avaliação: " + atividadeId.valor() + "."));
    }

    /** Reconstrói o questionário gravado com uma atividade capaz de responder elegibilidade. */
    private Questionario religar(Questionario gravado, IdAtividade atividadeId) {
        return Questionario.reconstituir(
                gravado.titulo(),
                gravado.instrucoes(),
                atividadeAvaliavel(atividadeId),
                gravado.politicaDeIdentificacao(),
                gravado.politicaDeEdicao(),
                gravado.janelaDeRespostas(),
                gravado.perguntas(),
                gravado.submissoesParaPersistencia());
    }

    /**
     * O contrato {@code AtividadeAvaliavel} preenchido com dados reais dos outros domínios.
     *
     * <p><b>Presença validada</b> é calculada, não lida: o histórico responde
     * {@code calcularSituacao} com a política da atividade. Guardar um campo "presente" seria
     * uma segunda verdade, que divergiria quando a política mudasse.</p>
     */
    private AtividadeAvaliavel atividadeAvaliavel(IdAtividade atividadeId) {
        Atividade atividade = atividades.buscarPorId(atividadeId)
                .orElseThrow(() ->
                        new RecursoNaoEncontrado("Atividade não encontrada: " + atividadeId.valor() + "."));

        return new AtividadeAvaliavel() {

            @Override
            public IdAtividade id() {
                return atividade.id();
            }

            @Override
            public String titulo() {
                return atividade.titulo();
            }

            @Override
            public boolean estaInscrito(IdUsuario participanteId) {
                return inscricoes.existeConfirmadaNaAtividade(participanteId, atividadeId);
            }

            @Override
            public boolean temPresencaValidada(IdUsuario participanteId) {
                return frequencias
                        .buscarPorId(new ChaveDeFrequencia(participanteId, atividadeId))
                        .map(historico -> historico.calcularSituacao(atividade.criterioDePresenca().politica()))
                        .map(SituacaoDePresenca.PRESENTE::equals)
                        .orElse(false);
            }
        };
    }

}
