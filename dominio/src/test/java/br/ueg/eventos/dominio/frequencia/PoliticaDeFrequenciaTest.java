package br.ueg.eventos.dominio.frequencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import br.ueg.eventos.dominio.comum.ValorInvalido;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class PoliticaDeFrequenciaTest {

    static Stream<Arguments> politicasESituacoes() {
        return Stream.of(
                arguments(new CheckInUnico(), Cenario.checkIn(), SituacaoDePresenca.PRESENTE),
                arguments(new CheckInUnico(), List.of(), SituacaoDePresenca.AUSENTE),
                arguments(new CheckInUnico(), Cenario.somenteEntrada(), SituacaoDePresenca.AUSENTE),
                arguments(new EntradaESaida(), Cenario.entradaESaida(), SituacaoDePresenca.PRESENTE),
                arguments(new EntradaESaida(), Cenario.somenteEntrada(), SituacaoDePresenca.PARCIAL),
                arguments(new EntradaESaida(), Cenario.somenteSaida(), SituacaoDePresenca.PARCIAL),
                arguments(new EntradaESaida(), List.of(), SituacaoDePresenca.AUSENTE),
                arguments(new ValidacaoManual(), Cenario.validacaoManual(), SituacaoDePresenca.PRESENTE),
                arguments(new ValidacaoManual(), Cenario.checkIn(), SituacaoDePresenca.AUSENTE),
                arguments(new ValidacaoManual(), List.of(), SituacaoDePresenca.AUSENTE));
    }

    @ParameterizedTest
    @MethodSource("politicasESituacoes")
    void calculaSituacaoConformePolitica(
            PoliticaDeFrequencia politica,
            List<RegistroDeFrequencia> registros,
            SituacaoDePresenca esperada) {
        assertEquals(esperada, politica.calcular(registros));
    }

    @Test
    void oCalculoEhReproduzivelENaoAlteraOsRegistros() {
        List<RegistroDeFrequencia> registros = Cenario.entradaESaida();
        PoliticaDeFrequencia politica = new EntradaESaida();

        assertEquals(politica.calcular(registros), politica.calcular(registros));
        assertEquals(2, registros.size());
    }

    @Test
    void trocarAPoliticaNaoReescreveOsRegistros() {
        List<RegistroDeFrequencia> registros = Cenario.somenteEntrada();

        assertEquals(SituacaoDePresenca.PARCIAL, new EntradaESaida().calcular(registros));
        assertEquals(SituacaoDePresenca.AUSENTE, new CheckInUnico().calcular(registros));
        assertEquals(Cenario.somenteEntrada(), registros);
    }

    @Test
    void listaNulaDeRegistrosEhRecusada() {
        assertThrows(ValorInvalido.class, () -> new CheckInUnico().calcular(null));
        assertThrows(ValorInvalido.class, () -> new EntradaESaida().calcular(null));
        assertThrows(ValorInvalido.class, () -> new ValidacaoManual().calcular(null));
    }

    @Test
    void registroPorQrCodeNaoAceitaResponsavelNemMotivo() {
        assertThrows(ValorInvalido.class, () -> new RegistroDeFrequencia(
                Cenario.participanteId(), Cenario.atividadeId(), Cenario.agora(),
                TipoDeMarcacao.CHECK_IN, OrigemDaMarcacao.QR_CODE, Cenario.organizadorId(), null));
        assertThrows(ValorInvalido.class, () -> new RegistroDeFrequencia(
                Cenario.participanteId(), Cenario.atividadeId(), Cenario.agora(),
                TipoDeMarcacao.CHECK_IN, OrigemDaMarcacao.QR_CODE, null, "motivo qualquer"));
    }

    @Test
    void registroManualExigeResponsavelEMotivo() {
        assertThrows(ValorInvalido.class, () -> Cenario.manual(
                TipoDeMarcacao.VALIDACAO_MANUAL, Cenario.agora(), "   ", Cenario.organizadorId()));
        assertThrows(ValorInvalido.class, () -> Cenario.manual(
                TipoDeMarcacao.VALIDACAO_MANUAL, Cenario.agora(), "Leitor indisponível", null));
    }

    @Test
    void registroGuardaParticipanteAtividadeInstanteTipoEOrigem() {
        RegistroDeFrequencia registro = Cenario.porQrCode(TipoDeMarcacao.CHECK_IN, Cenario.agora());

        assertEquals(Cenario.participanteId(), registro.participanteId());
        assertEquals(Cenario.atividadeId(), registro.atividadeId());
        assertEquals(Cenario.agora(), registro.instante());
        assertEquals(TipoDeMarcacao.CHECK_IN, registro.tipo());
        assertEquals(OrigemDaMarcacao.QR_CODE, registro.origem());
    }
}
