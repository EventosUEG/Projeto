package br.ueg.eventos.dominio.inscricao;

import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import java.time.Instant;
import java.util.UUID;

final class Cenario {

    private Cenario() {
    }

    static IdInscricao idInscricao(int numero) {
        return new IdInscricao(new UUID(0L, numero));
    }

    static IdUsuario participanteId() {
        return new IdUsuario(UUID.fromString("2c6f6a3a-5f0b-4b7d-9a1e-77f4c2c5a111"));
    }

    static IdEvento eventoId() {
        return new IdEvento(UUID.fromString("5e35228d-94c3-442b-a4ed-3b63d668de76"));
    }

    static IdAtividade atividadeId() {
        return new IdAtividade(UUID.fromString("9b1d4d1e-4d59-4a4a-9d63-1a51c2b9f0aa"));
    }

    static Instant agora() {
        return Instant.parse("2026-09-10T12:00:00Z");
    }

    static Instant depoisDoPrazo() {
        return Instant.parse("2026-09-10T15:00:00Z");
    }

    static PrazoDeCancelamento prazo() {
        return new PrazoDeCancelamento(Instant.parse("2026-09-10T14:00:00Z"));
    }

    static PrazoDeCancelamento prazoAberto() {
        return new PrazoDeCancelamento(Instant.parse("2026-12-31T23:59:59Z"));
    }

    static ControleDeVagas vagas() {
        return ControleDeVagas.limitadoA(10);
    }

    static Inscricao inscricaoPendente() {
        return new Inscricao(
                idInscricao(1),
                participanteId(),
                eventoId(),
                null,
                PoliticaDeInscricao.SOMENTE_EVENTO,
                agora());
    }

    static Inscricao inscricaoConfirmada() {
        return inscricaoConfirmada(vagas());
    }

    static Inscricao inscricaoConfirmada(ControleDeVagas vagas) {
        Inscricao inscricao = inscricaoPendente();
        inscricao.confirmar(vagas);
        return inscricao;
    }
}
