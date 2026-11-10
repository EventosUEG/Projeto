package br.ueg.eventos.aplicacao.casodeuso;

import br.ueg.eventos.aplicacao.porta.Relogio;
import java.time.Instant;

/**
 * Relógios de teste.
 *
 * <p>Um caso de uso que chamasse {@code Instant.now()} direto seria impossível de testar em
 * prazo: não há como escrever "cancelar depois do limite" se o agora é o agora de verdade. Por
 * isso o tempo entra como porta — e aqui ele é fixo, o que também torna os testes
 * determinísticos.</p>
 */
final class Relogios {

    private Relogios() {
    }

    static Relogio fixo() {
        return () -> Instant.parse("2026-09-12T12:00:00Z");
    }

    static Relogio em(String instante) {
        Instant momento = Instant.parse(instante);
        return () -> momento;
    }
}
