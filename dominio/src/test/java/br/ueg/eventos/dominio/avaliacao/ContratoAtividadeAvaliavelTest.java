package br.ueg.eventos.dominio.avaliacao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.dominio.programacao.AtividadeAvaliavel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Prova que a fronteira {@link AtividadeAvaliavel} funciona com uma atividade montada a
 * partir dos domínios reais dos outros integrantes — a {@code Atividade} de Israell, a
 * {@code Inscricao} de Rebeca e o {@code HistoricoDeFrequencia} de Rebeca — e não apenas
 * com o {@code AtividadeFake}.
 *
 * <p>É o teste que sustenta RF-26 e RN-13 de ponta a ponta: a avaliação continua
 * dependendo de três métodos, mas agora esses três métodos são respondidos por decisões
 * tomadas dentro dos pacotes de quem é dono delas.</p>
 */
class ContratoAtividadeAvaliavelTest {

    @Test
    @DisplayName("inscrito e com presença validada é elegível pela fronteira da atividade")
    void questionarioConsultaElegibilidadePelaFronteiraDaAtividade() {
        AtividadeAvaliavel atividade = Cenario.atividadeComParticipanteInscritoEPresente();
        Questionario questionario = Cenario.questionarioDa(atividade);

        assertTrue(questionario.verificarElegibilidade(Cenario.ANA, Cenario.DURANTE).elegivel());
    }

    @Test
    @DisplayName("inscrito sem presença validada é barrado por SEM_PRESENCA_VALIDADA")
    void inscritoSemPresencaNaoEhElegivel() {
        AtividadeAvaliavel atividade = Cenario.atividadeComParticipanteApenasInscrito();
        Questionario questionario = Cenario.questionarioDa(atividade);

        ResultadoDeElegibilidade resultado =
                questionario.verificarElegibilidade(Cenario.ANA, Cenario.DURANTE);

        assertFalse(resultado.elegivel());
        assertEquals(MotivoDeInelegibilidade.SEM_PRESENCA_VALIDADA, resultado.motivo().orElseThrow());
    }

    @Test
    @DisplayName("quem não tem inscrição confirmada é barrado por NAO_INSCRITO")
    void semInscricaoConfirmadaNaoEhElegivel() {
        AtividadeAvaliavel atividade = Cenario.atividadeComParticipanteInscritoEPresente();
        Questionario questionario = Cenario.questionarioDa(atividade);

        ResultadoDeElegibilidade resultado =
                questionario.verificarElegibilidade(Cenario.VISITANTE, Cenario.DURANTE);

        assertFalse(resultado.elegivel());
        assertEquals(MotivoDeInelegibilidade.NAO_INSCRITO, resultado.motivo().orElseThrow());
    }

    @Test
    @DisplayName("cancelar a inscrição no domínio de Rebeca retira a elegibilidade")
    void inscricaoCanceladaRetiraAElegibilidade() {
        AtividadeIntegrada atividade = Cenario.atividadeComParticipanteInscritoEPresente();
        Questionario questionario = Cenario.questionarioDa(atividade);
        assertTrue(questionario.verificarElegibilidade(Cenario.ANA, Cenario.DURANTE).elegivel());

        atividade.cancelarInscricaoDe(Cenario.ANA);

        ResultadoDeElegibilidade resultado =
                questionario.verificarElegibilidade(Cenario.ANA, Cenario.DURANTE);

        assertFalse(resultado.elegivel());
        assertEquals(MotivoDeInelegibilidade.NAO_INSCRITO, resultado.motivo().orElseThrow());
    }

    @Test
    @DisplayName("correção manual de frequência autorizada torna o participante elegível")
    void correcaoManualDeFrequenciaTornaElegivel() {
        AtividadeIntegrada atividade = Cenario.atividadeComParticipanteApenasInscrito();
        Questionario questionario = Cenario.questionarioDa(atividade);
        assertFalse(questionario.verificarElegibilidade(Cenario.ANA, Cenario.DURANTE).elegivel());

        atividade.validarPresencaManualmenteDe(Cenario.ANA);

        assertTrue(questionario.verificarElegibilidade(Cenario.ANA, Cenario.DURANTE).elegivel());
    }

    @Test
    @DisplayName("o título da atividade real identifica o relatório consolidado")
    void tituloDaAtividadeRealIdentificaORelatorio() {
        AtividadeAvaliavel atividade = Cenario.atividadeComParticipanteInscritoEPresente();
        Questionario questionario = Cenario.questionarioDa(atividade);
        questionario.responder(Cenario.ANA, Cenario.nota(questionario, "5"), Cenario.DURANTE);

        assertEquals(atividade.titulo(), questionario.consolidar().tituloDaAtividade());
    }
}
