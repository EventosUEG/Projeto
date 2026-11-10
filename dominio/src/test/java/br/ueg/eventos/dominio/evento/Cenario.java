package br.ueg.eventos.dominio.evento;

import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import java.time.ZonedDateTime;
import java.util.UUID;

final class Cenario {

    private Cenario() {
    }

    static TituloDoEvento tituloValido() {
        return new TituloDoEvento("Semana de Sistemas de Informação");
    }

    static DescricaoDoEvento descricaoValida() {
        return new DescricaoDoEvento("Minicursos, palestras e mesas da graduação.");
    }

    static LocalDoEvento localValido() {
        return new LocalDoEvento("Campus Central");
    }

    static Evento eventoValido() {
        return new Evento(new IdEvento(UUID.fromString("5e35228d-94c3-442b-a4ed-3b63d668de76")), organizadorId(), tituloValido(), descricaoValida(), periodoValido(), ModalidadeDoEvento.PRESENCIAL, localValido());
    }

    static Evento eventoEncerrado() {
        Evento evento = eventoValido();
        evento.publicar(organizador());
        evento.encerrar(organizador());
        return evento;
    }

    static IdUsuario organizadorId() {
        return new IdUsuario(UUID.fromString("69ad37f0-cf7f-4ca5-a5f5-2e2b81e0f7c4"));
    }

    /** O organizador agindo sobre o proprio evento — o caso comum (RN-18). */
    static OperadorDoEvento organizador() {
        return OperadorDoEvento.dono(organizadorId());
    }

    /** Outra pessoa qualquer: serve de intruso e de administrador, conforme o alcance. */
    static IdUsuario outroUsuarioId() {
        return new IdUsuario(UUID.fromString("b4594f14-4d61-4fb4-a8e7-2a3bf6b3073b"));
    }

    static PeriodoDoEvento periodoValido() {
        return new PeriodoDoEvento(
                ZonedDateTime.parse("2026-10-20T09:00:00-03:00[America/Sao_Paulo]"),
                ZonedDateTime.parse("2026-10-20T17:00:00-03:00[America/Sao_Paulo]"));
    }
}
