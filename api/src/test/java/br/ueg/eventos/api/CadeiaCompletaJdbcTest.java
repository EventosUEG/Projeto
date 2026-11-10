package br.ueg.eventos.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import br.ueg.eventos.infraestrutura.persistencia.BancoDeTeste;
import br.ueg.eventos.infraestrutura.persistencia.FonteDeConexao;
import io.javalin.Javalin;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A cadeia inteira numa corrida só: HTTP → caso de uso → JDBC → MariaDB.
 *
 * <h2>O buraco que este arquivo fecha</h2>
 *
 * <p>Até aqui a integração estava provada em <b>duas metades que se sobrepõem</b>, e nunca em
 * uma. O {@link ApiTest} sobe o Javalin de verdade e fala HTTP de verdade, mas monta a API com
 * os adaptadores em memória. Os testes de {@code infraestrutura} batem no MariaDB de verdade,
 * mas sem HTTP no caminho. Nenhum dos dois percorria a distância entre um {@code POST} e uma
 * linha gravada no banco.</p>
 *
 * <p>Enquanto ninguém percorresse, um defeito podia morar exatamente na emenda — na montagem
 * do {@link Dependencias#comBanco}, na transação da requisição, no mapeamento de um tipo que o
 * adaptador em memória aceita e a coluna recusa — e as duas metades continuariam verdes. A
 * seção 10.2 do PDF chama de <i>integrado</i> o que "usa API, banco e regras reais; não é uma
 * simulação isolada". É esta a evidência disso.</p>
 *
 * <h2>Por que a conferência é feita por SQL, e não por outra chamada à API</h2>
 *
 * <p>Perguntar à API se ela gravou é aceitar a palavra de quem está sendo testado: um cache em
 * memória responderia igual. Cada caso aqui grava <b>pela API</b> e confere <b>por SQL
 * direto</b>, numa conexão que não passa por caso de uso nenhum. Só assim a asserção é sobre o
 * banco, e não sobre o servidor.</p>
 *
 * <h2>O vermelho, preservado — D-08</h2>
 *
 * <p>Teste escrito depois da implementação passa de primeira, e passar de primeira não prova
 * que ele pegaria o defeito. Para saber se estes três medem o banco ou apenas o servidor, a
 * montagem foi trocada por adaptadores em memória, mantidas as asserções por SQL. Os três
 * quebraram, e pelo motivo certo:</p>
 *
 * <pre>
 * cadastroPelaApiChegaAoBanco       a consulta não devolveu linha alguma:
 *                                   SELECT nome FROM usuario WHERE email = ?
 * senhaGravadaComoHashAindaAutentica a consulta não devolveu linha alguma:
 *                                   SELECT c.senha_hash FROM credencial c ...
 * emailRepetidoNaoCriaSegundaLinha  expected: &lt;1&gt; but was: &lt;0&gt;
 * </pre>
 *
 * <p>Nenhum deles é satisfeito pelo código de status que a API devolve: se a linha não chega
 * ao MariaDB, o caso falha mesmo com o {@code 201} e o {@code 409} corretos.</p>
 *
 * <h2>Sem MariaDB, pula — não quebra</h2>
 *
 * <p>Mesma política dos testes de persistência, e pelo mesmo motivo: {@code mvn verify} precisa
 * continuar sendo sinal útil na máquina de quem acabou de clonar o projeto. O README diz como
 * subir o banco para que estes três casos rodem.</p>
 */
class CadeiaCompletaJdbcTest {

    private static final String EMAIL = "cadeia@ueg.br";
    private static final String SENHA = "segredo-da-cadeia";

    private Javalin api;
    private Cliente cliente;
    private FonteDeConexao fonte;

    @BeforeEach
    void subirApiSobreOBanco() {
        assumeTrue(BancoDeTeste.disponivel(), BancoDeTeste::motivoDaAusencia);
        BancoDeTeste.limpar();

        fonte = BancoDeTeste.fonte();

        // A MESMA montagem de producao -- `comBanco` e o que o `Servidor.main` chama atraves
        // de `Dependencias.doAmbiente()`. Trocar isto por uma montagem de teste faria o
        // arquivo perder o proprio motivo de existir.
        api = Servidor.criar(Dependencias.comBanco(fonte));
        api.start(0);
        cliente = new Cliente(api.port());
    }

    @AfterEach
    void derrubarApi() {
        if (api != null) {
            api.stop();
        }
    }

    @Test
    @DisplayName("RF-01: o que entra por POST /api/usuarios existe como linha no MariaDB")
    void cadastroPelaApiChegaAoBanco() {
        var cadastro = cliente.post("/api/usuarios", Map.of(
                "nome", "Ana Souza", "email", EMAIL, "senha", SENHA));

        assertEquals(201, cadastro.status());

        assertEquals("Ana Souza", umValor("SELECT nome FROM usuario WHERE email = ?", EMAIL));
        assertEquals("PARTICIPANTE", umValor("SELECT perfil FROM usuario WHERE email = ?", EMAIL));
    }

    /**
     * RNF-05 na cadeia real, não só no teste do algoritmo.
     *
     * <p>O {@code Pbkdf2ServicoDeSenhaTest} prova que o algoritmo protege e confere. O que
     * ninguém provava é que o hash <b>sobrevive à ida e à volta</b>: gravado por uma
     * requisição, lido por outra, e ainda reconhecendo a senha. Entre as duas existem uma
     * coluna {@code VARCHAR(255)}, um {@code CHECK} de comprimento mínimo e uma releitura —
     * três lugares onde um hash truncado passaria despercebido até alguém tentar entrar.</p>
     */
    @Test
    @DisplayName("RNF-05: a senha atravessa a cadeia como hash, e o login seguinte reconhece")
    void senhaGravadaComoHashAindaAutentica() {
        cliente.post("/api/usuarios", Map.of("nome", "Ana Souza", "email", EMAIL, "senha", SENHA));

        String gravado = umValor(
                "SELECT c.senha_hash FROM credencial c JOIN usuario u ON u.id = c.usuario_id"
                        + " WHERE u.email = ?", EMAIL);

        assertNotEquals(SENHA, gravado, "a senha em texto puro chegou ao banco");
        assertTrue(gravado.length() >= 40, "hash curto demais para ser PBKDF2: " + gravado);

        var login = cliente.post("/api/sessao", Map.of("email", EMAIL, "senha", SENHA));

        assertEquals(200, login.status());
        assertEquals("Ana Souza", login.json().get("nome"));
    }

    /**
     * O caminho de erro, que a seção 10.2 exige junto com o principal.
     *
     * <p>A asserção que importa não é o 409 — é a contagem depois dele. Um 409 devolvido por
     * cima de uma segunda linha já gravada seria pior do que um 500: a API diria "recusei" e o
     * banco teria duas contas com o mesmo e-mail, violando RN-01 em silêncio.</p>
     */
    @Test
    @DisplayName("RN-01: e-mail repetido devolve 409 e o banco continua com uma linha só")
    void emailRepetidoNaoCriaSegundaLinha() {
        cliente.post("/api/usuarios", Map.of("nome", "Ana Souza", "email", EMAIL, "senha", SENHA));

        var repetida = cliente.post("/api/usuarios", Map.of(
                "nome", "Outra Ana", "email", EMAIL, "senha", "outro-segredo"));

        assertEquals(409, repetida.status());
        assertEquals("1", umValor("SELECT COUNT(*) FROM usuario WHERE email = ?", EMAIL));
    }

    /** Uma consulta direta ao MariaDB, fora de qualquer caso de uso ou repositório. */
    private String umValor(String sql, String parametro) {
        try (Connection conexao = fonte.abrir();
                PreparedStatement consulta = conexao.prepareStatement(sql)) {
            consulta.setString(1, parametro);
            try (ResultSet linha = consulta.executeQuery()) {
                assertTrue(linha.next(), "a consulta não devolveu linha alguma: " + sql);
                return linha.getString(1);
            }
        } catch (SQLException falha) {
            throw new IllegalStateException("Falha ao conferir o banco: " + sql, falha);
        }
    }
}
