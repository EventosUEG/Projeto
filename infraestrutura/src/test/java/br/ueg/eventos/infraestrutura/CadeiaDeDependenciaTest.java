package br.ueg.eventos.infraestrutura;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Prova que este módulo alcança as portas e o driver, e que ele é o <b>único</b> lugar
 * onde o JDBC entra.
 *
 * <p>O teste irmão em `aplicacao` garante o outro lado: lá o driver não existe. Os dois
 * juntos é que tornam a inversão de dependência do ROO-08 verificável.</p>
 */
class CadeiaDeDependenciaTest {

    @Test
    @DisplayName("a infraestrutura enxerga as portas que precisa implementar")
    void alcancaAsPortas() {
        assertDoesNotThrow(() -> assertNotNull(
                Class.forName("br.ueg.eventos.aplicacao.porta.UsuarioRepository")));
    }

    @Test
    @DisplayName("o driver do MariaDB está disponível aqui — e só aqui")
    void driverDisponivel() {
        assertDoesNotThrow(() -> assertNotNull(Class.forName("org.mariadb.jdbc.Driver")));
    }
}
