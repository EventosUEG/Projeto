package br.ueg.eventos.dominio.frequencia;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.ueg.eventos.dominio.comum.ValorInvalido;
import org.junit.jupiter.api.Test;

class TokenDeFrequenciaTest {

    @Test
    void tokenNaoAceitaDadoPessoalLegivel() {
        assertThrows(ValorInvalido.class,
                () -> new TokenDeFrequencia("ana@exemplo.com", Cenario.validadeFutura()));
        assertThrows(ValorInvalido.class,
                () -> new TokenDeFrequencia("Ana Souza", Cenario.validadeFutura()));
        assertThrows(ValorInvalido.class,
                () -> new TokenDeFrequencia("123.456.789-00", Cenario.validadeFutura()));
    }

    @Test
    void tokenMuitoCurtoOuEmBrancoEhRecusado() {
        assertThrows(ValorInvalido.class, () -> new TokenDeFrequencia("   ", Cenario.validadeFutura()));
        assertThrows(ValorInvalido.class, () -> new TokenDeFrequencia(null, Cenario.validadeFutura()));
        assertThrows(ValorInvalido.class, () -> new TokenDeFrequencia("abc123", Cenario.validadeFutura()));
    }

    @Test
    void validadeEhObrigatoria() {
        assertThrows(ValorInvalido.class, () -> new TokenDeFrequencia("4b7a6f0c9d2e", null));
    }

    @Test
    void tokenExpiradoEhRecusado() {
        TokenDeFrequencia token = new TokenDeFrequencia("4b7a6f0c9d2e", Cenario.instantePassado());

        assertThrows(TokenExpirado.class, () -> token.exigirValidoEm(Cenario.agora()));
    }

    @Test
    void tokenNoInstanteExatoDaExpiracaoEhRecusado() {
        TokenDeFrequencia token = Cenario.token();

        assertThrows(TokenExpirado.class, () -> token.exigirValidoEm(Cenario.validadeFutura()));
    }

    @Test
    void tokenDentroDaValidadeEhAceito() {
        assertDoesNotThrow(() -> Cenario.token().exigirValidoEm(Cenario.agora()));
    }

    @Test
    void instanteNuloEhTratadoComoTokenInvalido() {
        TokenDeFrequencia token = Cenario.token();

        assertThrows(TokenExpirado.class, () -> token.exigirValidoEm(null));
    }

    @Test
    void tokenComValorDiferenteNaoCorrespondeAoEmitido() {
        TokenDeFrequencia emitido = Cenario.token();
        TokenDeFrequencia adulterado = new TokenDeFrequencia("4b7a6f0c9d2f", Cenario.validadeFutura());

        assertNotEquals(emitido, adulterado);
        assertEquals(emitido, new TokenDeFrequencia("4b7a6f0c9d2e", Cenario.validadeFutura()));
    }
}
