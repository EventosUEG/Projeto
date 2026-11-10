package br.ueg.eventos.dominio.inscricao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.dominio.comum.ValorInvalido;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class InscricaoTest {

    @Test
    void inscricaoComecaPendenteENaoContaComoConfirmada() {
        Inscricao inscricao = Cenario.inscricaoPendente();

        assertEquals(SituacaoDaInscricao.PENDENTE, inscricao.situacao());
        assertFalse(inscricao.estaConfirmada());
    }

    @Test
    void confirmarReservaAVagaEMudaASituacao() {
        ControleDeVagas vagas = ControleDeVagas.limitadoA(1);
        Inscricao inscricao = Cenario.inscricaoPendente();

        inscricao.confirmar(vagas);

        assertEquals(SituacaoDaInscricao.CONFIRMADA, inscricao.situacao());
        assertTrue(inscricao.estaConfirmada());
        assertEquals(0, vagas.disponiveis());
    }

    @Test
    void repetirAConfirmacaoNaoConsomeVagaExtra() {
        ControleDeVagas vagas = ControleDeVagas.limitadoA(1);
        Inscricao inscricao = Cenario.inscricaoPendente();

        inscricao.confirmar(vagas);
        inscricao.confirmar(vagas);

        assertEquals(1, vagas.reservadas());
        assertEquals(SituacaoDaInscricao.CONFIRMADA, inscricao.situacao());
    }

    @Test
    void semVagaAInscricaoNaoFicaConfirmada() {
        ControleDeVagas vagas = ControleDeVagas.limitadoA(1);
        vagas.reservar(Cenario.idInscricao(99));
        Inscricao inscricao = Cenario.inscricaoPendente();

        assertThrows(SemVagaDisponivel.class, () -> inscricao.confirmar(vagas));
        assertEquals(SituacaoDaInscricao.PENDENTE, inscricao.situacao());
        assertFalse(inscricao.estaConfirmada());
    }

    @Test
    void cancelamentoNoPrazoLiberaVaga() {
        ControleDeVagas vagas = ControleDeVagas.limitadoA(1);
        Inscricao inscricao = Cenario.inscricaoConfirmada(vagas);

        inscricao.cancelar(Cenario.agora(), Cenario.prazoAberto(), vagas);

        assertEquals(SituacaoDaInscricao.CANCELADA, inscricao.situacao());
        assertEquals(1, vagas.disponiveis());
    }

    @Test
    void cancelamentoForaDoPrazoPreservaConfirmacao() {
        ControleDeVagas vagas = ControleDeVagas.limitadoA(1);
        Inscricao inscricao = Cenario.inscricaoConfirmada(vagas);

        assertThrows(CancelamentoInvalido.class,
                () -> inscricao.cancelar(Cenario.depoisDoPrazo(), Cenario.prazo(), vagas));

        assertEquals(SituacaoDaInscricao.CONFIRMADA, inscricao.situacao());
        assertEquals(1, vagas.reservadas());
    }

    @Test
    void cancelarInscricaoPendenteEhRecusado() {
        Inscricao inscricao = Cenario.inscricaoPendente();

        assertThrows(CancelamentoInvalido.class,
                () -> inscricao.cancelar(Cenario.agora(), Cenario.prazoAberto(), Cenario.vagas()));
        assertEquals(SituacaoDaInscricao.PENDENTE, inscricao.situacao());
    }

    @Test
    void inscricaoCanceladaNaoVoltaASerConfirmada() {
        ControleDeVagas vagas = ControleDeVagas.limitadoA(1);
        Inscricao inscricao = Cenario.inscricaoConfirmada(vagas);
        inscricao.cancelar(Cenario.agora(), Cenario.prazoAberto(), vagas);

        assertThrows(InscricaoInvalida.class, () -> inscricao.confirmar(vagas));
        assertThrows(CancelamentoInvalido.class,
                () -> inscricao.cancelar(Cenario.agora(), Cenario.prazoAberto(), vagas));
        assertEquals(SituacaoDaInscricao.CANCELADA, inscricao.situacao());
    }

    @Test
    void prazoAceitaOInstanteLimiteERecusaODepois() {
        PrazoDeCancelamento prazo = Cenario.prazo();

        assertTrue(prazo.permite(Cenario.agora()));
        assertTrue(prazo.permite(prazo.limite()));
        assertFalse(prazo.permite(Cenario.depoisDoPrazo()));
    }

    @Test
    void politicaSomenteEventoRecusaAtividade() {
        assertThrows(ValorInvalido.class, () -> new Inscricao(
                Cenario.idInscricao(2), Cenario.participanteId(), Cenario.eventoId(),
                Cenario.atividadeId(), PoliticaDeInscricao.SOMENTE_EVENTO, Cenario.agora()));
    }

    @Test
    void politicaPorAtividadeExigeAtividade() {
        assertThrows(ValorInvalido.class, () -> new Inscricao(
                Cenario.idInscricao(3), Cenario.participanteId(), Cenario.eventoId(),
                null, PoliticaDeInscricao.POR_ATIVIDADE, Cenario.agora()));

        Inscricao valida = new Inscricao(
                Cenario.idInscricao(3), Cenario.participanteId(), Cenario.eventoId(),
                Cenario.atividadeId(), PoliticaDeInscricao.POR_ATIVIDADE, Cenario.agora());

        assertEquals(Optional.of(Cenario.atividadeId()), valida.atividadeId());
    }

    @Test
    void politicaComEscolhaDeAtividadesAceitaComOuSemAtividade() {
        Inscricao semAtividade = new Inscricao(
                Cenario.idInscricao(4), Cenario.participanteId(), Cenario.eventoId(),
                null, PoliticaDeInscricao.EVENTO_COM_ESCOLHA_DE_ATIVIDADES, Cenario.agora());
        Inscricao comAtividade = new Inscricao(
                Cenario.idInscricao(5), Cenario.participanteId(), Cenario.eventoId(),
                Cenario.atividadeId(), PoliticaDeInscricao.EVENTO_COM_ESCOLHA_DE_ATIVIDADES, Cenario.agora());

        assertEquals(Optional.empty(), semAtividade.atividadeId());
        assertEquals(Optional.of(Cenario.atividadeId()), comAtividade.atividadeId());
    }

    @Test
    void inscricaoExigeIdentificadoresPoliticaEMomento() {
        assertThrows(ValorInvalido.class, () -> new Inscricao(
                null, Cenario.participanteId(), Cenario.eventoId(), null,
                PoliticaDeInscricao.SOMENTE_EVENTO, Cenario.agora()));
        assertThrows(ValorInvalido.class, () -> new Inscricao(
                Cenario.idInscricao(6), null, Cenario.eventoId(), null,
                PoliticaDeInscricao.SOMENTE_EVENTO, Cenario.agora()));
        assertThrows(ValorInvalido.class, () -> new Inscricao(
                Cenario.idInscricao(6), Cenario.participanteId(), Cenario.eventoId(), null,
                PoliticaDeInscricao.SOMENTE_EVENTO, null));
    }
}
