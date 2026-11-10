package br.ueg.eventos.dominio.comum;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class IdentificadoresTest {

    @Test
    void recusaIdentificadorDeUsuarioNulo() {
        assertThrows(ValorInvalido.class, () -> new IdUsuario(null));
    }

    @Test
    void consideraIguaisIdentificadoresDeEventoComMesmoUuid() {
        UUID uuid = UUID.fromString("f9d271c1-370e-4d89-80b1-0bf73823d173");

        assertEquals(new IdEvento(uuid), new IdEvento(uuid));
    }
}
