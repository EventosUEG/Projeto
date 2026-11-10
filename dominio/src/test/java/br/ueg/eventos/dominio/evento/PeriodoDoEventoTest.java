package br.ueg.eventos.dominio.evento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.ueg.eventos.dominio.comum.ValorInvalido;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;

class PeriodoDoEventoTest {

    @Test
    void fimAnteriorAoInicioEhRecusado() {
        ZonedDateTime inicio = ZonedDateTime.parse("2026-09-10T10:00:00-03:00[America/Sao_Paulo]");

        assertThrows(ValorInvalido.class, () -> new PeriodoDoEvento(inicio, inicio.minusMinutes(1)));
    }

    @Test
    void periodoPreservaOFusoConfiguradoNoInicio() {
        ZonedDateTime inicio = ZonedDateTime.parse("2026-09-10T10:00:00-03:00[America/Sao_Paulo]");
        ZonedDateTime fim = ZonedDateTime.parse("2026-09-10T12:00:00-03:00[America/Sao_Paulo]");

        assertEquals(ZoneId.of("America/Sao_Paulo"), new PeriodoDoEvento(inicio, fim).fuso());
    }

    @Test
    void inicioOuFimNuloEhRecusado() {
        ZonedDateTime instante = ZonedDateTime.parse("2026-09-10T10:00:00-03:00[America/Sao_Paulo]");

        assertThrows(ValorInvalido.class, () -> new PeriodoDoEvento(null, instante));
        assertThrows(ValorInvalido.class, () -> new PeriodoDoEvento(instante, null));
    }

    @Test
    void zonasDiferentesSaoRecusadas() {
        ZonedDateTime inicio = ZonedDateTime.parse("2026-09-10T10:00:00-03:00[America/Sao_Paulo]");
        ZonedDateTime fim = ZonedDateTime.parse("2026-09-10T12:00:00-04:00[America/La_Paz]");

        assertThrows(ValorInvalido.class, () -> new PeriodoDoEvento(inicio, fim));
    }
}
