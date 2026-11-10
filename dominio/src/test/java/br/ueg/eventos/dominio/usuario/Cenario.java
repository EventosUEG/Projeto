package br.ueg.eventos.dominio.usuario;

import br.ueg.eventos.dominio.comum.IdUsuario;
import java.util.UUID;

final class Cenario {

    private Cenario() {
    }

    static IdUsuario idUsuario() {
        return new IdUsuario(UUID.fromString("69ad37f0-cf7f-4ca5-a5f5-2e2b81e0f7c4"));
    }
}
