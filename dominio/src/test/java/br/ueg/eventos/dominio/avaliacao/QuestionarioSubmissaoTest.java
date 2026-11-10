package br.ueg.eventos.dominio.avaliacao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * RF-27 e RN-14 — no máximo uma resposta válida por participante, com a segunda
 * tentativa bloqueada ou substituindo a anterior conforme a política.
 *
 * <p>Os dois comportamentos são legítimos; o requisito exige apenas que a regra esteja
 * documentada. Aqui eles são duas constantes de {@link PoliticaDeEdicao}, e o
 * questionário não sabe qual está em vigor.</p>
 */
@DisplayName("Submissão e múltiplas tentativas (RF-27, RN-14)")
class QuestionarioSubmissaoTest {

    private Questionario questionarioCom(PoliticaDeEdicao politica) {
        AtividadeFake atividade = AtividadeFake.chamada("Oficina de Java")
                .comPresencaValidada(Cenario.ANA)
                .comPresencaValidada(Cenario.BRUNO);
        return Cenario.comUmaPerguntaObrigatoria(atividade, politica);
    }

    @Test
    @DisplayName("a primeira submissão nasce válida e passa a ser a resposta do participante")
    void primeiraSubmissaoEhValida() {
        Questionario questionario = questionarioCom(PoliticaDeEdicao.BLOQUEIA_NOVA_TENTATIVA);

        Avaliacao avaliacao = questionario.responder(
                Cenario.ANA, Cenario.nota(questionario, "5"), Cenario.DURANTE);

        assertTrue(avaliacao.valida());
        assertEquals(SituacaoDaAvaliacao.VALIDA, avaliacao.situacao());
        assertEquals(1, questionario.submissoesValidas().size());
        assertSame(avaliacao, questionario.submissaoValidaDe(Cenario.ANA).orElseThrow());
    }

    @Test
    @DisplayName("com política de bloqueio, a segunda tentativa é recusada por JA_RESPONDIDO")
    void segundaTentativaBloqueada() {
        Questionario questionario = questionarioCom(PoliticaDeEdicao.BLOQUEIA_NOVA_TENTATIVA);
        questionario.responder(Cenario.ANA, Cenario.nota(questionario, "5"), Cenario.DURANTE);

        ParticipanteInelegivel erro = assertThrows(ParticipanteInelegivel.class,
                () -> questionario.responder(Cenario.ANA, Cenario.nota(questionario, "1"), Cenario.DURANTE));

        assertEquals(MotivoDeInelegibilidade.JA_RESPONDIDO, erro.motivo());
        assertEquals(1, questionario.submissoesValidas().size(), "a recusa não pode criar submissão");
    }

    @Test
    @DisplayName("com política de substituição, a nova resposta vale e a anterior é aposentada")
    void segundaTentativaSubstitui() {
        Questionario questionario = questionarioCom(PoliticaDeEdicao.SUBSTITUI_ANTERIOR);
        Avaliacao primeira = questionario.responder(
                Cenario.ANA, Cenario.nota(questionario, "2"), Cenario.DURANTE);

        Avaliacao segunda = questionario.responder(
                Cenario.ANA, Cenario.nota(questionario, "5"), Cenario.DURANTE.plusMinutes(10));

        assertEquals(SituacaoDaAvaliacao.SUBSTITUIDA, primeira.situacao());
        assertEquals(SituacaoDaAvaliacao.VALIDA, segunda.situacao());
        assertNotSame(primeira, segunda);
        assertEquals(1, questionario.submissoesValidas().size(),
                "continua havendo no máximo uma resposta válida por participante (RN-14)");
        assertSame(segunda, questionario.submissaoValidaDe(Cenario.ANA).orElseThrow());
    }

    @Test
    @DisplayName("a submissão substituída permanece no histórico, não é apagada (RN-17)")
    void substituidaPermaneceNoHistorico() {
        Questionario questionario = questionarioCom(PoliticaDeEdicao.SUBSTITUI_ANTERIOR);
        Avaliacao primeira = questionario.responder(
                Cenario.ANA, Cenario.nota(questionario, "2"), Cenario.DURANTE);
        Avaliacao segunda = questionario.responder(
                Cenario.ANA, Cenario.nota(questionario, "5"), Cenario.DURANTE.plusMinutes(10));

        List<Avaliacao> historico = questionario.historicoDeSubmissoes();

        assertEquals(2, historico.size());
        assertTrue(historico.contains(primeira));
        assertTrue(historico.contains(segunda));
    }

    @Test
    @DisplayName("uma submissão inválida NÃO aposenta a resposta anterior")
    void submissaoInvalidaNaoDerrubaAAnterior() {
        // Este e o teste que justifica a ordem das linhas em Questionario.responder.
        // Se a anterior fosse marcada como substituida ANTES de a nova ser construida,
        // uma nova submissao invalida deixaria o participante sem resposta nenhuma:
        // a antiga aposentada e a nova nunca criada. A operacao precisa ser tudo-ou-nada.
        Questionario questionario = questionarioCom(PoliticaDeEdicao.SUBSTITUI_ANTERIOR);
        Avaliacao primeira = questionario.responder(
                Cenario.ANA, Cenario.nota(questionario, "3"), Cenario.DURANTE);

        assertThrows(RespostaInvalida.class,
                () -> questionario.responder(Cenario.ANA, Cenario.nota(questionario, "99"),
                        Cenario.DURANTE.plusMinutes(5)));

        assertEquals(SituacaoDaAvaliacao.VALIDA, primeira.situacao(),
                "a resposta válida anterior precisa sobreviver a uma tentativa malsucedida");
        assertEquals(1, questionario.submissoesValidas().size());
        assertSame(primeira, questionario.submissaoValidaDe(Cenario.ANA).orElseThrow());
    }

    @Test
    @DisplayName("a resposta de um participante não interfere na de outro")
    void participantesSaoIndependentes() {
        Questionario questionario = questionarioCom(PoliticaDeEdicao.BLOQUEIA_NOVA_TENTATIVA);

        Avaliacao deAna = questionario.responder(
                Cenario.ANA, Cenario.nota(questionario, "5"), Cenario.DURANTE);
        Avaliacao deBruno = questionario.responder(
                Cenario.BRUNO, Cenario.nota(questionario, "3"), Cenario.DURANTE);

        assertTrue(deAna.valida());
        assertTrue(deBruno.valida());
        assertEquals(2, questionario.submissoesValidas().size());
    }

    @Test
    @DisplayName("participante sem submissão não tem resposta válida")
    void semSubmissaoNaoHaRespostaValida() {
        Questionario questionario = questionarioCom(PoliticaDeEdicao.BLOQUEIA_NOVA_TENTATIVA);

        assertTrue(questionario.submissaoValidaDe(Cenario.ANA).isEmpty());
    }

    @Test
    @DisplayName("as duas políticas declaram comportamentos opostos quanto à substituição")
    void politicasSaoOpostas() {
        assertTrue(PoliticaDeEdicao.SUBSTITUI_ANTERIOR.permiteSubstituicao());
        assertTrue(!PoliticaDeEdicao.BLOQUEIA_NOVA_TENTATIVA.permiteSubstituicao());
    }
}
