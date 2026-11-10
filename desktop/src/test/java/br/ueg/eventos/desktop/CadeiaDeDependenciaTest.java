package br.ueg.eventos.desktop;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Prova que o desktop é <b>cliente da API</b>, e não um segundo caminho até o domínio.
 *
 * <h2>Por que este teste inverteu</h2>
 *
 * <p>Na tarefa A-0 este arquivo afirmava o contrário: que o desktop alcançava o domínio
 * através da aplicação. Isso contrariava a decisão E-01, que diz que "os dois adaptadores
 * de entrada chamam a mesma API". Com acesso direto, RNF-02 — <i>contratos de backend
 * únicos para consumidores, mesma fonte de dados</i> — seria uma afirmação de documento:
 * nada impediria a tela de ler o banco por um caminho e o site por outro, e as duas
 * divergirem.</p>
 *
 * <p>Agora a garantia é estrutural. O desktop não tem como divergir do site porque não tem
 * como chegar aos dados por outro lugar. Decisão E-09.</p>
 */
class CadeiaDeDependenciaTest {

    @Test
    @DisplayName("o desktop NÃO alcança o domínio: ele fala HTTP, como o site")
    void naoAlcancaODominio() {
        assertNull(
                classeSeExistir("br.ueg.eventos.dominio.comum.IdUsuario"),
                "o desktop não pode ter o domínio no classpath — ele é cliente da API (RNF-02, E-09)");
        assertNull(
                classeSeExistir("br.ueg.eventos.aplicacao.porta.UsuarioRepository"),
                "o desktop não pode ter as portas no classpath — quem as usa é a API");
    }

    @Test
    @DisplayName("tem o que precisa para ser cliente: Swing do JDK e um cliente HTTP")
    void temOQuePrecisa() {
        assertDoesNotThrow(() -> {
            assertNotNull(Class.forName("javax.swing.JFrame"));
            assertNotNull(Class.forName("java.net.http.HttpClient"));
            assertNotNull(Class.forName("com.fasterxml.jackson.databind.ObjectMapper"));
        });
    }

    private static Class<?> classeSeExistir(String nome) {
        try {
            return Class.forName(nome);
        } catch (ClassNotFoundException ausente) {
            return null;
        }
    }
}
