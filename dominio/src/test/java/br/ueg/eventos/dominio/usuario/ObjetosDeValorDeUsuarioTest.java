package br.ueg.eventos.dominio.usuario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.ueg.eventos.dominio.comum.ValorInvalido;
import org.junit.jupiter.api.Test;

class ObjetosDeValorDeUsuarioTest {

    @Test
    void emailNormalizaEspacosExternosEMaiusculas() {
        Email email = new Email("  PESSOA@EXEMPLO.COM  ");

        assertEquals("pessoa@exemplo.com", email.valor());
        assertEquals(new Email("pessoa@exemplo.com"), email);
    }

    @Test
    void emailSemDominioEhRecusado() {
        assertThrows(ValorInvalido.class, () -> new Email("pessoa@"));
    }

    @Test
    void emailSemUsuarioEhRecusado() {
        assertThrows(ValorInvalido.class, () -> new Email("@exemplo.com"));
    }

    @Test
    void emailSemSufixoEhRecusado() {
        assertThrows(ValorInvalido.class, () -> new Email("pessoa@exemplo"));
    }

    @Test
    void emailNuloEhRecusado() {
        assertThrows(ValorInvalido.class, () -> new Email(null));
    }

    @Test
    void nomeVazioEhRecusado() {
        assertThrows(ValorInvalido.class, () -> new NomeDePessoa("  "));
    }

    @Test
    void nomeNuloEhRecusado() {
        assertThrows(ValorInvalido.class, () -> new NomeDePessoa(null));
    }

    @Test
    void nomeRemoveEspacosExternos() {
        NomeDePessoa nome = new NomeDePessoa("  Ana Maria  ");

        assertEquals("Ana Maria", nome.valor());
    }
}
