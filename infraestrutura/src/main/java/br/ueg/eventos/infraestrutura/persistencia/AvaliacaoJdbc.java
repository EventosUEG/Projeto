package br.ueg.eventos.infraestrutura.persistencia;

import br.ueg.eventos.aplicacao.porta.AvaliacaoRepository;
import br.ueg.eventos.dominio.avaliacao.EscalaNumerica;
import br.ueg.eventos.dominio.avaliacao.JanelaDeRespostas;
import br.ueg.eventos.dominio.avaliacao.Opcao;
import br.ueg.eventos.dominio.avaliacao.Pergunta;
import br.ueg.eventos.dominio.avaliacao.PerguntaEscala;
import br.ueg.eventos.dominio.avaliacao.PerguntaEscolhaUnica;
import br.ueg.eventos.dominio.avaliacao.PerguntaTexto;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeEdicao;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeIdentificacao;
import br.ueg.eventos.dominio.avaliacao.Questionario;
import br.ueg.eventos.dominio.avaliacao.SituacaoDaAvaliacao;
import br.ueg.eventos.dominio.avaliacao.SubmissaoReconstituida;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.programacao.AtividadeAvaliavel;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * {@link AvaliacaoRepository} sobre MariaDB — tarefa B-4t.
 *
 * <h2>O agregado inteiro vai e volta</h2>
 *
 * <p>Um questionário são quatro tabelas: ele próprio, as perguntas, as opções das perguntas de
 * escolha única e as submissões com suas respostas. Nenhuma delas tem porta própria, porque
 * nenhuma é raiz de agregado — e é o que impede gravar uma submissão sem passar pelas regras
 * de RN-14 e da {@code PoliticaDeEdicao}.</p>
 *
 * <h2>Uma tabela para três tipos de pergunta</h2>
 *
 * <p>{@link #montarPergunta} é o único {@code switch} por tipo do projeto, e ele existe porque
 * o banco é relacional: uma coluna discriminadora é a forma de representar hierarquia em
 * tabela única. O {@code default} lança em vez de escolher um tipo — um discriminador
 * desconhecido é corrupção, e adivinhar esconderia isso.</p>
 *
 * <p>A partir daqui o polimorfismo volta: ninguém mais pergunta o tipo. É a fronteira esperada
 * entre o mundo relacional e o mundo de objetos, e concentrá-la num método só é o que evita
 * que o {@code instanceof} se espalhe.</p>
 *
 * <h2>Anonimato e persistência — RN-15</h2>
 *
 * <p>A coluna {@code autor_id} existe mesmo em questionário anônimo: sem ela,
 * {@code submissaoValidaDe} não teria como aplicar a {@code PoliticaDeEdicao}. O que a regra
 * proíbe é <b>exibir</b> o autor, e quem cuida disso é
 * {@code PoliticaDeIdentificacao.apresentarAutor}. Por isso a política vigente também é
 * gravada por submissão: trocar a política do questionário depois não pode revelar
 * retroativamente quem respondeu.</p>
 */
public final class AvaliacaoJdbc extends RepositorioJdbc<Questionario, IdAtividade>
        implements AvaliacaoRepository {

    public AvaliacaoJdbc(FonteDeConexao fonte) {
        super(fonte, "questionário");
    }

    @Override
    public void guardar(Questionario questionario) {
        exigirAgregado(questionario);
        String atividadeId = texto(questionario.atividade().id().valor());

        gravar(linha(
                "atividade_id", atividadeId,
                "titulo", questionario.titulo(),
                "instrucoes", questionario.instrucoes(),
                "politica_identificacao", questionario.politicaDeIdentificacao().name(),
                "politica_edicao", questionario.politicaDeEdicao().name(),
                "janela_inicio", questionario.janelaDeRespostas().inicio(),
                "janela_fim", questionario.janelaDeRespostas().fim()));

        regravarPerguntas(atividadeId, questionario.perguntas());
        regravarSubmissoes(atividadeId, questionario);
    }

    @Override
    public List<Questionario> listarPorAtividades(Collection<IdAtividade> atividadeIds) {
        exigir(atividadeIds, "A consulta por atividades exige o conjunto de identificadores.");
        Set<IdAtividade> procuradas = Set.copyOf(atividadeIds);
        if (procuradas.isEmpty()) {
            return List.of();
        }
        String marcadores = procuradas.stream().map(id -> "?").collect(Collectors.joining(", "));
        return buscar(
                "SELECT * FROM questionario WHERE atividade_id IN (" + marcadores + ")",
                procuradas.stream().map(id -> texto(id.valor())).toArray());
    }

    // ------------------------------------------------------------------ gravação

    private void regravarPerguntas(String atividadeId, List<Pergunta> perguntas) {
        executar("DELETE FROM pergunta WHERE atividade_id = ?", atividadeId);

        for (int posicao = 0; posicao < perguntas.size(); posicao++) {
            Pergunta pergunta = perguntas.get(posicao);
            String perguntaId = texto(UUID.randomUUID());

            executar(
                    """
                    INSERT INTO pergunta (id, atividade_id, ordem, tipo, enunciado, obrigatoria,
                                          tamanho_maximo, escala_minimo, escala_maximo)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    perguntaId,
                    atividadeId,
                    posicao + 1,
                    discriminador(pergunta),
                    pergunta.enunciado(),
                    pergunta.obrigatoria(),
                    pergunta instanceof PerguntaTexto texto ? texto.tamanhoMaximo() : null,
                    pergunta instanceof PerguntaEscala escala ? escala.escala().minimo() : null,
                    pergunta instanceof PerguntaEscala escala ? escala.escala().maximo() : null);

            if (pergunta instanceof PerguntaEscolhaUnica escolha) {
                List<Opcao> opcoes = escolha.opcoes();
                for (int ordem = 0; ordem < opcoes.size(); ordem++) {
                    executar(
                            "INSERT INTO pergunta_opcao (pergunta_id, ordem, rotulo) VALUES (?, ?, ?)",
                            perguntaId,
                            ordem + 1,
                            opcoes.get(ordem).rotulo());
                }
            }
        }
    }

    private void regravarSubmissoes(String atividadeId, Questionario questionario) {
        executar("DELETE FROM submissao WHERE atividade_id = ?", atividadeId);

        List<String> perguntaIds = identificadoresDasPerguntas(atividadeId);

        for (SubmissaoReconstituida submissao : questionario.submissoesParaPersistencia()) {
            String submissaoId = texto(UUID.randomUUID());

            executar(
                    """
                    INSERT INTO submissao (id, atividade_id, autor_id, data_hora,
                                           politica_identificacao_vigente, situacao)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """,
                    submissaoId,
                    atividadeId,
                    texto(submissao.autor().valor()),
                    Timestamp.valueOf(submissao.dataHoraSubmissao()),
                    submissao.politicaVigente().name(),
                    submissao.situacao().name());

            for (int posicao = 0; posicao < submissao.conteudos().size(); posicao++) {
                executar(
                        "INSERT INTO resposta (submissao_id, pergunta_id, conteudo) VALUES (?, ?, ?)",
                        submissaoId,
                        perguntaIds.get(posicao),
                        submissao.conteudos().get(posicao));
            }
        }
    }

    // ------------------------------------------------------------------ leitura

    @Override
    protected Questionario montar(ResultSet linha) throws SQLException {
        String atividadeId = linha.getString("atividade_id");
        IdAtividade id = new IdAtividade(UUID.fromString(atividadeId));
        String titulo = linha.getString("titulo");

        List<Pergunta> perguntas = perguntasDe(atividadeId);

        return Questionario.reconstituir(
                titulo,
                linha.getString("instrucoes"),
                new AtividadeIdentificada(id, titulo),
                PoliticaDeIdentificacao.valueOf(linha.getString("politica_identificacao")),
                PoliticaDeEdicao.valueOf(linha.getString("politica_edicao")),
                new JanelaDeRespostas(
                        linha.getTimestamp("janela_inicio").toLocalDateTime(),
                        linha.getTimestamp("janela_fim").toLocalDateTime()),
                perguntas,
                submissoesDe(atividadeId));
    }

    private List<Pergunta> perguntasDe(String atividadeId) {
        record Bruta(String id, String tipo, String enunciado, boolean obrigatoria,
                     Integer tamanhoMaximo, Integer minimo, Integer maximo) {}

        List<Bruta> brutas = consultar(
                "SELECT * FROM pergunta WHERE atividade_id = ? ORDER BY ordem",
                linha -> new Bruta(
                        linha.getString("id"),
                        linha.getString("tipo"),
                        linha.getString("enunciado"),
                        linha.getBoolean("obrigatoria"),
                        (Integer) linha.getObject("tamanho_maximo"),
                        (Integer) linha.getObject("escala_minimo"),
                        (Integer) linha.getObject("escala_maximo")),
                atividadeId);

        List<Pergunta> perguntas = new ArrayList<>();
        for (Bruta bruta : brutas) {
            perguntas.add(montarPergunta(bruta.tipo(), bruta.enunciado(), bruta.obrigatoria(),
                    bruta.tamanhoMaximo(), bruta.minimo(), bruta.maximo(), opcoesDe(bruta.id())));
        }
        return perguntas;
    }

    /**
     * A fronteira entre a coluna discriminadora e o polimorfismo.
     *
     * <p>Daqui para dentro do domínio ninguém mais pergunta o tipo de uma pergunta. Concentrar
     * a tradução num método só é o que impede o {@code instanceof} de se espalhar pelo resto.</p>
     */
    private static Pergunta montarPergunta(
            String tipo,
            String enunciado,
            boolean obrigatoria,
            Integer tamanhoMaximo,
            Integer minimo,
            Integer maximo,
            List<Opcao> opcoes) {
        return switch (tipo) {
            case "TEXTO" -> new PerguntaTexto(enunciado, obrigatoria, tamanhoMaximo);
            case "ESCALA" -> new PerguntaEscala(enunciado, obrigatoria, new EscalaNumerica(minimo, maximo));
            case "ESCOLHA_UNICA" -> new PerguntaEscolhaUnica(enunciado, obrigatoria, opcoes);
            default -> throw new ErroDePersistencia(
                    "Tipo de pergunta desconhecido no banco: " + tipo, null);
        };
    }

    private List<Opcao> opcoesDe(String perguntaId) {
        return consultar(
                "SELECT rotulo FROM pergunta_opcao WHERE pergunta_id = ? ORDER BY ordem",
                linha -> new Opcao(linha.getString("rotulo")),
                perguntaId);
    }

    private List<SubmissaoReconstituida> submissoesDe(String atividadeId) {
        record Bruta(String id, String autor, java.time.LocalDateTime dataHora, String politica,
                     String situacao) {}

        List<Bruta> brutas = consultar(
                "SELECT * FROM submissao WHERE atividade_id = ? ORDER BY data_hora",
                linha -> new Bruta(
                        linha.getString("id"),
                        linha.getString("autor_id"),
                        linha.getTimestamp("data_hora").toLocalDateTime(),
                        linha.getString("politica_identificacao_vigente"),
                        linha.getString("situacao")),
                atividadeId);

        List<SubmissaoReconstituida> submissoes = new ArrayList<>();
        for (Bruta bruta : brutas) {
            submissoes.add(new SubmissaoReconstituida(
                    new IdUsuario(UUID.fromString(bruta.autor())),
                    bruta.dataHora(),
                    PoliticaDeIdentificacao.valueOf(bruta.politica()),
                    SituacaoDaAvaliacao.valueOf(bruta.situacao()),
                    conteudosDe(bruta.id())));
        }
        return submissoes;
    }

    private List<String> conteudosDe(String submissaoId) {
        return consultar(
                """
                SELECT r.conteudo FROM resposta r
                JOIN pergunta p ON p.id = r.pergunta_id
                WHERE r.submissao_id = ?
                ORDER BY p.ordem
                """,
                linha -> {
                    String conteudo = linha.getString("conteudo");
                    return conteudo == null ? "" : conteudo;
                },
                submissaoId);
    }

    private List<String> identificadoresDasPerguntas(String atividadeId) {
        return consultar(
                "SELECT id FROM pergunta WHERE atividade_id = ? ORDER BY ordem",
                linha -> linha.getString("id"),
                atividadeId);
    }

    private static String discriminador(Pergunta pergunta) {
        if (pergunta instanceof PerguntaTexto) {
            return "TEXTO";
        }
        if (pergunta instanceof PerguntaEscala) {
            return "ESCALA";
        }
        if (pergunta instanceof PerguntaEscolhaUnica) {
            return "ESCOLHA_UNICA";
        }
        throw new ErroDePersistencia(
                "Tipo de pergunta sem mapeamento: " + pergunta.getClass().getSimpleName(), null);
    }

    @Override
    protected String tabela() {
        return "questionario";
    }

    @Override
    protected String colunaDeId() {
        return "atividade_id";
    }

    @Override
    protected Object valorDeId(IdAtividade id) {
        return texto(id.valor());
    }

    /**
     * O mínimo de {@link AtividadeAvaliavel} que a releitura consegue oferecer.
     *
     * <p>A identidade é real. O <b>título não é</b>: aqui só existem as colunas da tabela
     * {@code questionario}, e o nome da atividade mora em outra. O valor colocado é o título do
     * questionário, como marcador — e {@code GerenciarAvaliacao.religar} o substitui pelo título
     * verdadeiro antes de qualquer leitura que o exiba.</p>
     *
     * <p><b>Isso já foi um defeito.</b> Enquanto {@code consolidar} lia o questionário direto do
     * repositório, sem religar, o relatório de RF-28 nomeava cada bloco com o título do
     * questionário; num evento com várias atividades avaliadas, todos saíam iguais.</p>
     *
     * <p>Elegibilidade também não é respondida aqui: "esta pessoa está inscrita?" exige consultar
     * inscrição e frequência, que são <b>outros</b> agregados, com outras portas. Um repositório
     * que fosse buscá-los estaria orquestrando, e orquestração é trabalho de caso de uso. Por
     * isso as duas consultas devolvem {@code false}: devolver {@code true} abriria RN-13 para
     * quem recuperasse o questionário pelo caminho errado.</p>
     */
    private record AtividadeIdentificada(IdAtividade id, String titulo) implements AtividadeAvaliavel {

        @Override
        public boolean estaInscrito(IdUsuario participanteId) {
            return false;
        }

        @Override
        public boolean temPresencaValidada(IdUsuario participanteId) {
            return false;
        }
    }
}
