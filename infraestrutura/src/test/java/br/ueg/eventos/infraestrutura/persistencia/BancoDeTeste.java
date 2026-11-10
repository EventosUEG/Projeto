package br.ueg.eventos.infraestrutura.persistencia;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Banco real para os testes dos adaptadores JDBC — tarefas B-1t a B-4t.
 *
 * <h2>Por que banco de verdade, e não H2 em memória</h2>
 *
 * <p>O esquema usa recursos específicos do MariaDB: tipo {@code UUID} nativo, coluna gerada
 * {@code STORED} e {@code CHECK} com {@code REGEXP}. Testar contra H2 provaria que o adaptador
 * funciona em H2 — e o dia em que o {@code CHECK} do banco real recusasse uma linha, o teste
 * estaria verde. A seção 10.2 chama isso de "não é simulação isolada".</p>
 *
 * <h2>O que acontece quando não há MariaDB na máquina</h2>
 *
 * <p>Os testes são <b>pulados</b>, com mensagem explícita, em vez de falharem. Falhar deixaria
 * {@code mvn verify} vermelho na máquina de quem clonou o projeto sem subir o banco, o que
 * tornaria a suíte inútil como sinal. O README explica como subir o banco para que eles rodem.</p>
 *
 * <h2>Banco separado do de demonstração</h2>
 *
 * <p>O esquema é criado em {@code plataforma_eventos_teste}, não em
 * {@code plataforma_eventos}. Os testes apagam todas as tabelas entre casos; apontá-los para o
 * banco de demonstração destruiria a carga a cada execução.</p>
 */
public final class BancoDeTeste {

    public static final String BANCO = "plataforma_eventos_teste";

    private static final String SERVIDOR =
            System.getProperty("banco.servidor", System.getenv().getOrDefault("BANCO_SERVIDOR", "127.0.0.1:3306"));
    private static final String USUARIO =
            System.getProperty("banco.usuario", System.getenv().getOrDefault("BANCO_USUARIO", "eventos"));
    private static final String SENHA =
            System.getProperty("banco.senha", System.getenv().getOrDefault("BANCO_SENHA", "eventos"));

    /** Ordem inversa das dependências: o mesmo cuidado que o DROP de `schema.sql` tem. */
    private static final List<String> TABELAS = List.of(
            "resposta", "submissao", "pergunta_opcao", "pergunta", "questionario",
            "consumo_de_token", "token_frequencia", "registro_frequencia", "historico_frequencia",
            "inscricao", "atividade_vinculo", "atividade", "evento", "credencial", "usuario");

    private static Boolean disponivel;

    private BancoDeTeste() {
    }

    /** O banco está no ar? Só é perguntado uma vez por execução da suíte. */
    public static synchronized boolean disponivel() {
        if (disponivel == null) {
            disponivel = tentarPreparar();
        }
        return disponivel;
    }

    public static String motivoDaAusencia() {
        return "MariaDB não acessível em " + SERVIDOR + " — os testes de persistência foram pulados. "
                + "Suba o banco e rode `mvn verify` de novo; veja o README.";
    }

    public static FonteDeConexao fonte() {
        return new FonteDeConexaoMariaDb(url(BANCO), USUARIO, SENHA);
    }

    /** Deixa o banco vazio. Chamado antes de cada caso, para que um teste não veja o outro. */
    public static void limpar() {
        try (Connection conexao = DriverManager.getConnection(url(BANCO), USUARIO, SENHA);
                Statement comando = conexao.createStatement()) {
            comando.execute("SET FOREIGN_KEY_CHECKS = 0");
            for (String tabela : TABELAS) {
                comando.execute("TRUNCATE TABLE " + tabela);
            }
            comando.execute("SET FOREIGN_KEY_CHECKS = 1");
        } catch (SQLException falha) {
            throw new IllegalStateException("Não foi possível limpar o banco de teste.", falha);
        }
    }

    private static boolean tentarPreparar() {
        try (Connection conexao = DriverManager.getConnection(url(""), USUARIO, SENHA)) {
            criarEsquema(conexao);
            return true;
        } catch (SQLException | IOException | RuntimeException indisponivel) {
            return false;
        }
    }

    /**
     * Roda o {@code banco/schema.sql} de verdade, com o nome do banco trocado.
     *
     * <p>Usar o arquivo entregue, e não um DDL duplicado aqui, é o que faz estes testes
     * provarem algo sobre a entrega: se alguém quebrar o esquema, eles quebram junto.</p>
     */
    private static void criarEsquema(Connection conexao) throws SQLException, IOException {
        Path arquivo = Path.of("..", "banco", "schema.sql");
        String ddl = Files.readString(arquivo, StandardCharsets.UTF_8)
                .replace("plataforma_eventos", BANCO);

        try (Statement comando = conexao.createStatement()) {
            for (String instrucao : semComentarios(ddl).split(";")) {
                if (!instrucao.isBlank()) {
                    comando.execute(instrucao);
                }
            }
        }
    }

    /** Tira os comentários de linha antes de partir em `;`, para não cortar dentro de um. */
    private static String semComentarios(String ddl) {
        StringBuilder limpo = new StringBuilder();
        for (String linha : ddl.split("\\R")) {
            if (!linha.stripLeading().startsWith("--")) {
                limpo.append(linha).append('\n');
            }
        }
        return limpo.toString();
    }

    private static String url(String banco) {
        return "jdbc:mariadb://" + SERVIDOR + "/" + banco;
    }
}
