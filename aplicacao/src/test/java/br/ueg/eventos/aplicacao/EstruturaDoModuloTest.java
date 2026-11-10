package br.ueg.eventos.aplicacao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Prova a direção da dependência exigida pelo item 8.1: a aplicação enxerga o domínio.
 *
 * <p>O inverso — domínio enxergar aplicação — é impedido em tempo de compilação pelo
 * próprio grafo do Maven, e não tem como ser testado em tempo de execução.</p>
 */
class EstruturaDoModuloTest {

    @Test
    @DisplayName("a aplicação constrói objetos do domínio")
    void enxergaODominio() {
        UUID valor = UUID.fromString("2c6f6a3a-5f0b-4b7d-9a1e-77f4c2c5a111");

        assertEquals(valor, new IdUsuario(valor).valor());
    }

    @Test
    @DisplayName("as invariantes do domínio continuam valendo quando chamadas daqui")
    void invariantesDoDominioValemNaAplicacao() {
        assertThrows(ValorInvalido.class, () -> new IdUsuario(null));
    }

    @Test
    @DisplayName("nem JDBC nem HTTP chegam até aqui: a aplicação só declara portas")
    void infraestruturaNaoEntra() {
        assertNull(
                classeSeExistir("org.mariadb.jdbc.Driver"),
                "o driver JDBC não pode estar no classpath da aplicação — ele vive em `infraestrutura`");
        assertNull(
                classeSeExistir("io.javalin.Javalin"),
                "o Javalin não pode estar no classpath da aplicação — ele vive em `api`");
    }

    private static Class<?> classeSeExistir(String nome) {
        try {
            return Class.forName(nome);
        } catch (ClassNotFoundException ausente) {
            return null;
        }
    }
}
