package br.ueg.eventos.infraestrutura.seguranca;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.aplicacao.porta.GeradorDeToken;
import br.ueg.eventos.dominio.frequencia.TokenDeFrequencia;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** RF-20 e RN-10 — o valor do QR Code precisa ser opaco e imprevisível. */
class GeradorDeTokenSeguroTest {

    private final GeradorDeToken gerador = new GeradorDeTokenSeguro();

    @Test
    @DisplayName("o valor gerado é aceito pelo formato que o domínio exige")
    void formatoAceitoPeloDominio() {
        assertDoesNotThrow(
                () -> new TokenDeFrequencia(gerador.gerar(), Instant.parse("2026-10-20T11:00:00Z")));
    }

    @Test
    @DisplayName("RN-10: mil tokens seguidos são todos diferentes")
    void tokensNaoSeRepetem() {
        Set<String> vistos = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            vistos.add(gerador.gerar());
        }
        assertEquals(1000, vistos.size(), "repetição significaria gerador previsível");
    }

    @Test
    @DisplayName("o alfabeto e o comprimento cabem no que TokenDeFrequencia aceita")
    void alfabetoEComprimento() {
        String token = gerador.gerar();

        assertTrue(token.matches("[A-Za-z0-9_-]+"), "sem '=' de padding, sem '+' e sem '/'");
        assertTrue(token.length() >= 8, "o domínio exige pelo menos 8 caracteres");
        assertEquals(22, token.length(), "16 bytes em Base64 sem padding dão 22 caracteres");
    }

    @Test
    @DisplayName("RN-10: o valor não carrega nada legível")
    void valorEhOpaco() {
        String token = gerador.gerar();

        assertTrue(!token.contains("@") && !token.contains(" "), "nada de e-mail nem texto");
    }
}
