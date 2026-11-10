package br.ueg.eventos.dominio.inscricao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.dominio.comum.ValorInvalido;
import org.junit.jupiter.api.Test;

class ControleDeVagasTest {

    @Test
    void naoConfirmaAcimaDoLimite() {
        ControleDeVagas vagas = ControleDeVagas.limitadoA(1);
        vagas.reservar(Cenario.idInscricao(1));

        assertThrows(SemVagaDisponivel.class, () -> vagas.reservar(Cenario.idInscricao(2)));
        assertEquals(1, vagas.reservadas());
    }

    @Test
    void repetirMesmaReservaNaoConsomeOutraVaga() {
        ControleDeVagas vagas = ControleDeVagas.limitadoA(1);
        vagas.reservar(Cenario.idInscricao(1));
        vagas.reservar(Cenario.idInscricao(1));

        assertEquals(0, vagas.disponiveis());
        assertEquals(1, vagas.reservadas());
    }

    @Test
    void ultimaVagaEhConfirmadaAntesDaRecusa() {
        ControleDeVagas vagas = ControleDeVagas.limitadoA(2);
        vagas.reservar(Cenario.idInscricao(1));
        vagas.reservar(Cenario.idInscricao(2));

        assertEquals(0, vagas.disponiveis());
        assertThrows(SemVagaDisponivel.class, () -> vagas.reservar(Cenario.idInscricao(3)));
    }

    @Test
    void controleDesativadoNuncaRecusaReserva() {
        ControleDeVagas vagas = ControleDeVagas.ilimitado();
        vagas.reservar(Cenario.idInscricao(1));
        vagas.reservar(Cenario.idInscricao(2));
        vagas.reservar(Cenario.idInscricao(3));

        assertEquals(3, vagas.reservadas());
        assertTrue(vagas.temVagaDisponivel());
    }

    @Test
    void liberarDevolveAVagaEPermiteNovaReserva() {
        ControleDeVagas vagas = ControleDeVagas.limitadoA(1);
        vagas.reservar(Cenario.idInscricao(1));
        vagas.liberar(Cenario.idInscricao(1));

        assertEquals(1, vagas.disponiveis());
        vagas.reservar(Cenario.idInscricao(2));
        assertEquals(1, vagas.reservadas());
    }

    @Test
    void liberarReservaInexistenteNaoAlteraAContagem() {
        ControleDeVagas vagas = ControleDeVagas.limitadoA(2);
        vagas.reservar(Cenario.idInscricao(1));
        vagas.liberar(Cenario.idInscricao(9));

        assertEquals(1, vagas.reservadas());
        assertEquals(1, vagas.disponiveis());
    }

    @Test
    void limiteInvalidoEIdentificadorNuloSaoRecusados() {
        assertThrows(ValorInvalido.class, () -> ControleDeVagas.limitadoA(0));
        assertThrows(ValorInvalido.class, () -> ControleDeVagas.limitadoA(-1));
        assertThrows(ValorInvalido.class, () -> ControleDeVagas.limitadoA(1).reservar(null));
        assertThrows(ValorInvalido.class, () -> ControleDeVagas.limitadoA(1).liberar(null));
    }
}
