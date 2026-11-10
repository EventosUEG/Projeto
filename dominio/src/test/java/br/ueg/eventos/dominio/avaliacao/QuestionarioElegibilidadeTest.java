package br.ueg.eventos.dominio.avaliacao;

import br.ueg.eventos.dominio.comum.IdUsuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * RF-26 e RN-13 — só participante inscrito e com presença validada pode avaliar,
 * e o motivo da recusa precisa ser apresentado.
 *
 * <p>Este arquivo cobre o cenário CA-06 do documento de requisitos: <i>"participante
 * inscrito e presente responde questionário; outro usuário inelegível é impedido"</i>.</p>
 */
@DisplayName("Elegibilidade para responder (RF-26, RN-13, CA-06)")
class QuestionarioElegibilidadeTest {

    private Questionario questionarioCom(AtividadeFake atividade) {
        return Cenario.comUmaPerguntaObrigatoria(atividade, PoliticaDeEdicao.BLOQUEIA_NOVA_TENTATIVA);
    }

    @Test
    @DisplayName("participante inscrito e com presença validada é elegível")
    void inscritoComPresencaEhElegivel() {
        AtividadeFake atividade = AtividadeFake.chamada("Palestra de abertura")
                .comPresencaValidada(Cenario.ANA);
        Questionario questionario = questionarioCom(atividade);

        ResultadoDeElegibilidade resultado =
                questionario.verificarElegibilidade(Cenario.ANA, Cenario.DURANTE);

        assertTrue(resultado.elegivel());
        assertTrue(resultado.motivo().isEmpty(), "quem é elegível não tem motivo de recusa");
    }

    @Test
    @DisplayName("quem não está inscrito é recusado com o motivo NAO_INSCRITO")
    void naoInscritoEhRecusado() {
        AtividadeFake atividade = AtividadeFake.chamada("Palestra de abertura")
                .comPresencaValidada(Cenario.ANA);
        Questionario questionario = questionarioCom(atividade);

        ResultadoDeElegibilidade resultado =
                questionario.verificarElegibilidade(Cenario.VISITANTE, Cenario.DURANTE);

        assertFalse(resultado.elegivel());
        assertEquals(MotivoDeInelegibilidade.NAO_INSCRITO, resultado.motivo().orElseThrow());
    }

    @Test
    @DisplayName("inscrito sem presença validada é recusado com o motivo SEM_PRESENCA_VALIDADA")
    void inscritoSemPresencaEhRecusado() {
        AtividadeFake atividade = AtividadeFake.chamada("Palestra de abertura")
                .comInscrito(Cenario.BRUNO);
        Questionario questionario = questionarioCom(atividade);

        ResultadoDeElegibilidade resultado =
                questionario.verificarElegibilidade(Cenario.BRUNO, Cenario.DURANTE);

        assertFalse(resultado.elegivel());
        assertEquals(MotivoDeInelegibilidade.SEM_PRESENCA_VALIDADA, resultado.motivo().orElseThrow());
    }

    @Test
    @DisplayName("elegível, porém fora da janela, é recusado por FORA_DA_JANELA_DE_RESPOSTAS")
    void foraDaJanelaEhRecusado() {
        AtividadeFake atividade = AtividadeFake.chamada("Palestra de abertura")
                .comPresencaValidada(Cenario.ANA);
        Questionario questionario = questionarioCom(atividade);

        assertEquals(MotivoDeInelegibilidade.FORA_DA_JANELA_DE_RESPOSTAS,
                questionario.verificarElegibilidade(Cenario.ANA, Cenario.ANTES).motivo().orElseThrow());

        assertEquals(MotivoDeInelegibilidade.FORA_DA_JANELA_DE_RESPOSTAS,
                questionario.verificarElegibilidade(Cenario.ANA, Cenario.DEPOIS).motivo().orElseThrow());
    }

    @Test
    @DisplayName("os instantes de abertura e de fechamento ainda permitem responder")
    void extremosDaJanelaSaoAceitos() {
        AtividadeFake atividade = AtividadeFake.chamada("Palestra de abertura")
                .comPresencaValidada(Cenario.ANA);
        Questionario questionario = questionarioCom(atividade);

        assertTrue(questionario.verificarElegibilidade(Cenario.ANA, Cenario.ABERTURA).elegivel());
        assertTrue(questionario.verificarElegibilidade(Cenario.ANA, Cenario.FECHAMENTO).elegivel());
    }

    @Test
    @DisplayName("quando há mais de um impedimento, informa o mais permanente primeiro")
    void informaOImpedimentoMaisRelevante() {
        // O visitante nao esta inscrito E esta fora da janela. Dizer a ele "o questionario
        // esta fechado" seria enganoso: mesmo aberto ele nao poderia responder. A ordem
        // das verificacoes em verificarElegibilidade existe por causa disso.
        AtividadeFake atividade = AtividadeFake.chamada("Palestra de abertura");
        Questionario questionario = questionarioCom(atividade);

        ResultadoDeElegibilidade resultado =
                questionario.verificarElegibilidade(Cenario.VISITANTE, Cenario.DEPOIS);

        assertEquals(MotivoDeInelegibilidade.NAO_INSCRITO, resultado.motivo().orElseThrow());
    }

    @Test
    @DisplayName("tentar responder sendo inelegível lança exceção que carrega o motivo")
    void responderInelegivelLancaComMotivo() {
        AtividadeFake atividade = AtividadeFake.chamada("Palestra de abertura")
                .comInscrito(Cenario.BRUNO);
        Questionario questionario = questionarioCom(atividade);

        ParticipanteInelegivel erro = assertThrows(ParticipanteInelegivel.class,
                () -> questionario.responder(Cenario.BRUNO, Cenario.nota(questionario, "5"), Cenario.DURANTE));

        assertEquals(MotivoDeInelegibilidade.SEM_PRESENCA_VALIDADA, erro.motivo());
        assertTrue(erro.getMessage().contains("presença"),
                "a mensagem precisa ser compreensível para o participante: " + erro.getMessage());
    }

    @Test
    @DisplayName("verificar e responder usam a mesma apuração, então nunca divergem")
    void verificarEResponderConcordam() {
        AtividadeFake atividade = AtividadeFake.chamada("Palestra de abertura")
                .comInscrito(Cenario.BRUNO)
                .comPresencaValidada(Cenario.ANA);
        Questionario questionario = questionarioCom(atividade);

        for (IdUsuario participante : new IdUsuario[]{Cenario.ANA, Cenario.BRUNO, Cenario.VISITANTE}) {
            boolean elegivel = questionario.verificarElegibilidade(participante, Cenario.DURANTE).elegivel();

            if (elegivel) {
                questionario.responder(participante, Cenario.nota(questionario, "4"), Cenario.DURANTE);
            } else {
                assertThrows(ParticipanteInelegivel.class,
                        () -> questionario.responder(participante, Cenario.nota(questionario, "4"), Cenario.DURANTE),
                        "quem foi considerado inelegível deve ser barrado ao tentar: " + participante);
            }
        }
    }

    @Test
    @DisplayName("o texto do motivo é legível para quem vai lê-lo na tela")
    void motivoTemTextoLegivel() {
        for (MotivoDeInelegibilidade motivo : MotivoDeInelegibilidade.values()) {
            String explicacao = motivo.explicacao();

            assertFalse(explicacao.isBlank(), "todo motivo precisa de explicação: " + motivo);
            assertTrue(explicacao.length() > 20, "explicação curta demais para orientar: " + explicacao);
        }
    }
}
