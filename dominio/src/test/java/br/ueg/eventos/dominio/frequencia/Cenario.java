package br.ueg.eventos.dominio.frequencia;

import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdUsuario;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

final class Cenario {

    private Cenario() {
    }

    static Instant agora() {
        return Instant.parse("2026-09-10T12:00:00Z");
    }

    static Instant instantePassado() {
        return Instant.parse("2026-09-10T11:00:00Z");
    }

    static Instant validadeFutura() {
        return Instant.parse("2026-09-10T13:00:00Z");
    }

    static IdUsuario participanteId() {
        return new IdUsuario(UUID.fromString("2c6f6a3a-5f0b-4b7d-9a1e-77f4c2c5a111"));
    }

    static IdUsuario organizadorId() {
        return new IdUsuario(UUID.fromString("69ad37f0-cf7f-4ca5-a5f5-2e2b81e0f7c4"));
    }

    static IdUsuario outroParticipanteId() {
        return new IdUsuario(UUID.fromString("3d7f7b4b-6a1c-4c8e-8b2f-88e5d3d6b222"));
    }

    static ChaveDeFrequencia chave() {
        return new ChaveDeFrequencia(participanteId(), atividadeId());
    }

    static IdAtividade outraAtividadeId() {
        return new IdAtividade(UUID.fromString("7c2e5f10-3b48-4f91-8d6a-0c9b1e4a7d33"));
    }

    static IdAtividade atividadeId() {
        return new IdAtividade(UUID.fromString("9b1d4d1e-4d59-4a4a-9d63-1a51c2b9f0aa"));
    }

    static TokenDeFrequencia token() {
        return new TokenDeFrequencia("4b7a6f0c9d2e", validadeFutura());
    }

    static RegistroDeFrequencia porQrCode(TipoDeMarcacao tipo, Instant instante) {
        return RegistroDeFrequencia.porQrCode(participanteId(), atividadeId(), instante, tipo);
    }

    static RegistroDeFrequencia manual(TipoDeMarcacao tipo, Instant instante, String motivo, IdUsuario responsavelId) {
        return RegistroDeFrequencia.manual(
                participanteId(), atividadeId(), instante, tipo, responsavelId, motivo);
    }

    static List<RegistroDeFrequencia> checkIn() {
        return List.of(porQrCode(TipoDeMarcacao.CHECK_IN, agora()));
    }

    static List<RegistroDeFrequencia> entradaESaida() {
        return List.of(
                porQrCode(TipoDeMarcacao.ENTRADA, instantePassado()),
                porQrCode(TipoDeMarcacao.SAIDA, agora()));
    }

    static List<RegistroDeFrequencia> somenteEntrada() {
        return List.of(porQrCode(TipoDeMarcacao.ENTRADA, instantePassado()));
    }

    static List<RegistroDeFrequencia> somenteSaida() {
        return List.of(porQrCode(TipoDeMarcacao.SAIDA, agora()));
    }

    static List<RegistroDeFrequencia> validacaoManual() {
        return List.of(manual(
                TipoDeMarcacao.VALIDACAO_MANUAL, agora(), "Leitor indisponível na sala", organizadorId()));
    }

    static AutorizacaoDeFrequencia autorizacaoDoOrganizador() {
        return responsavelId -> organizadorId().equals(responsavelId);
    }

    static AutorizacaoDeFrequencia autorizacaoNegada() {
        return responsavelId -> false;
    }

    static RegistroDeFrequencia correcaoManual(String motivo, IdUsuario responsavelId) {
        return manual(TipoDeMarcacao.VALIDACAO_MANUAL, agora(), motivo, responsavelId);
    }

    static HistoricoDeFrequencia historicoComCheckIn() {
        HistoricoDeFrequencia historico = new HistoricoDeFrequencia(chave());
        historico.registrar(porQrCode(TipoDeMarcacao.CHECK_IN, instantePassado()));
        return historico;
    }
}
