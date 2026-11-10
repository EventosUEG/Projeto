package br.ueg.eventos.dominio.avaliacao;

import br.ueg.eventos.dominio.comum.ValorInvalido;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * RF-24 — criar questionários configuráveis — e RN-17 — mudanças de regra não podem
 * alterar silenciosamente registros já consolidados.
 */
@DisplayName("Configuração do questionário (RF-24, RN-17)")
class QuestionarioConfiguracaoTest {

    private Questionario novoQuestionario() {
        AtividadeFake atividade = AtividadeFake.chamada("Mesa-redonda")
                .comPresencaValidada(Cenario.ANA);
        return new Questionario(
                "Avaliação da mesa-redonda",
                "Leve menos de dois minutos.",
                atividade,
                PoliticaDeIdentificacao.ANONIMA,
                PoliticaDeEdicao.SUBSTITUI_ANTERIOR,
                Cenario.janelaPadrao());
    }

    @Test
    @DisplayName("exige título")
    void exigeTitulo() {
        AtividadeFake atividade = AtividadeFake.chamada("Mesa-redonda");

        assertThrows(ValorInvalido.class, () -> new Questionario(
                "  ", "instruções", atividade,
                PoliticaDeIdentificacao.ANONIMA,
                PoliticaDeEdicao.SUBSTITUI_ANTERIOR,
                Cenario.janelaPadrao()));
    }

    @Test
    @DisplayName("exige atividade, políticas e janela — a RN-15 pede política antes do envio")
    void exigeColaboradoresObrigatorios() {
        AtividadeFake atividade = AtividadeFake.chamada("Mesa-redonda");

        assertThrows(NullPointerException.class, () -> new Questionario(
                "Título", "", null,
                PoliticaDeIdentificacao.ANONIMA, PoliticaDeEdicao.SUBSTITUI_ANTERIOR, Cenario.janelaPadrao()));

        assertThrows(NullPointerException.class, () -> new Questionario(
                "Título", "", atividade,
                null, PoliticaDeEdicao.SUBSTITUI_ANTERIOR, Cenario.janelaPadrao()));

        assertThrows(NullPointerException.class, () -> new Questionario(
                "Título", "", atividade,
                PoliticaDeIdentificacao.ANONIMA, null, Cenario.janelaPadrao()));

        assertThrows(NullPointerException.class, () -> new Questionario(
                "Título", "", atividade,
                PoliticaDeIdentificacao.ANONIMA, PoliticaDeEdicao.SUBSTITUI_ANTERIOR, null));
    }

    @Test
    @DisplayName("aceita perguntas de tipos diferentes, na ordem em que foram cadastradas")
    void aceitaPerguntasDeTiposDiferentes() {
        Questionario questionario = novoQuestionario();

        questionario.adicionarPergunta(PerguntaEscala.notaDeUmACinco("Nota geral"));
        questionario.adicionarPergunta(
                PerguntaEscolhaUnica.comRotulos("Recomendaria?", true, "Sim", "Não"));
        questionario.adicionarPergunta(PerguntaTexto.comentarioOpcional("Comentários"));

        assertEquals(3, questionario.perguntas().size());
        assertEquals("Nota geral", questionario.perguntas().get(0).enunciado());
        assertEquals("Recomendaria?", questionario.perguntas().get(1).enunciado());
        assertEquals("Comentários", questionario.perguntas().get(2).enunciado());
    }

    @Test
    @DisplayName("a lista de perguntas devolvida não pode ser alterada por fora")
    void listaDePerguntasEhSomenteLeitura() {
        Questionario questionario = novoQuestionario();
        questionario.adicionarPergunta(PerguntaEscala.notaDeUmACinco("Nota geral"));

        // Sem unmodifiableList, esta linha funcionaria e furaria a RN-17 sem passar
        // por adicionarPergunta, que e onde a regra e verificada.
        assertThrows(UnsupportedOperationException.class,
                () -> questionario.perguntas().add(PerguntaTexto.comentarioOpcional("Extra")));
    }

    @Test
    @DisplayName("depois da primeira submissão, o questionário não aceita mais perguntas (RN-17)")
    void bloqueiaAlteracaoAposPrimeiraSubmissao() {
        Questionario questionario = novoQuestionario();
        questionario.adicionarPergunta(PerguntaEscala.notaDeUmACinco("Nota geral"));
        assertTrue(questionario.podeSerAlterado());

        questionario.responder(Cenario.ANA, Cenario.nota(questionario, "4"), Cenario.DURANTE);

        assertFalse(questionario.podeSerAlterado());
        QuestionarioBloqueado erro = assertThrows(QuestionarioBloqueado.class,
                () -> questionario.adicionarPergunta(PerguntaTexto.comentarioOpcional("Tarde demais")));

        assertTrue(erro.getMessage().contains("RN-17"),
                "a mensagem deve dizer qual regra está sendo protegida: " + erro.getMessage());
    }

    @Test
    @DisplayName("questionário sem perguntas não aceita respostas")
    void semPerguntasNaoAceitaResposta() {
        Questionario questionario = novoQuestionario();

        QuestionarioBloqueado erro = assertThrows(QuestionarioBloqueado.class,
                () -> questionario.responder(Cenario.ANA, java.util.List.of(), Cenario.DURANTE));

        assertTrue(erro.getMessage().contains("não tem perguntas"));
    }

    @Test
    @DisplayName("informa se está aberto num dado momento")
    void informaSeEstaAberto() {
        Questionario questionario = novoQuestionario();

        assertTrue(questionario.estaAbertoEm(Cenario.DURANTE));
        assertFalse(questionario.estaAbertoEm(Cenario.ANTES));
        assertFalse(questionario.estaAbertoEm(Cenario.DEPOIS));
    }
}
