package br.ueg.eventos.dominio.avaliacao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A submissão em si: composição de respostas, obrigatoriedade, imutabilidade e a
 * política de identificação congelada (RN-15).
 */
@DisplayName("Avaliação — a submissão (RN-15, RN-17)")
class AvaliacaoTest {

    private Questionario questionarioCompleto(PoliticaDeIdentificacao politica) {
        AtividadeFake atividade = AtividadeFake.chamada("Palestra sobre POO")
                .comPresencaValidada(Cenario.ANA);

        Questionario questionario = new Questionario(
                "Avaliação da palestra", "Obrigado por responder.",
                atividade, politica, PoliticaDeEdicao.SUBSTITUI_ANTERIOR, Cenario.janelaPadrao());

        questionario.adicionarPergunta(PerguntaEscala.notaDeUmACinco("Nota geral"));
        questionario.adicionarPergunta(PerguntaTexto.comentarioOpcional("Comentários"));
        return questionario;
    }

    private List<RespostaInformada> respostas(Questionario questionario, String nota, String comentario) {
        return List.of(
                RespostaInformada.de(questionario.perguntas().get(0), nota),
                RespostaInformada.de(questionario.perguntas().get(1), comentario));
    }

    @Test
    @DisplayName("registra data, hora, autor e respostas")
    void registraOsDadosDaSubmissao() {
        Questionario questionario = questionarioCompleto(PoliticaDeIdentificacao.IDENTIFICADA);

        Avaliacao avaliacao = questionario.responder(
                Cenario.ANA, respostas(questionario, "5", "Excelente didática"), Cenario.DURANTE);

        assertEquals(Cenario.DURANTE, avaliacao.dataHoraSubmissao());
        assertEquals(2, avaliacao.respostas().size());
        assertEquals("5", avaliacao.respostas().get(0).conteudo());
        assertEquals("Excelente didática", avaliacao.respostas().get(1).conteudo());
    }

    @Test
    @DisplayName("recusa submissão que deixa pergunta obrigatória em branco")
    void recusaObrigatoriaEmBranco() {
        Questionario questionario = questionarioCompleto(PoliticaDeIdentificacao.IDENTIFICADA);

        SubmissaoInvalida erro = assertThrows(SubmissaoInvalida.class,
                () -> questionario.responder(Cenario.ANA,
                        List.of(RespostaInformada.de(questionario.perguntas().get(1), "só comentário")),
                        Cenario.DURANTE));

        assertTrue(erro.getMessage().contains("Nota geral"),
                "a mensagem deve nomear a pergunta que faltou: " + erro.getMessage());
    }

    @Test
    @DisplayName("aceita submissão que deixa apenas a pergunta opcional em branco")
    void aceitaOpcionalEmBranco() {
        Questionario questionario = questionarioCompleto(PoliticaDeIdentificacao.IDENTIFICADA);

        Avaliacao avaliacao = questionario.responder(
                Cenario.ANA, respostas(questionario, "4", ""), Cenario.DURANTE);

        assertTrue(avaliacao.valida());
        assertFalse(avaliacao.respostas().get(1).preenchida());
    }

    @Test
    @DisplayName("recusa resposta para pergunta que não pertence ao questionário")
    void recusaPerguntaEstranha() {
        Questionario questionario = questionarioCompleto(PoliticaDeIdentificacao.IDENTIFICADA);
        Pergunta intrusa = PerguntaTexto.comentarioOpcional("Pergunta de outro questionário");

        SubmissaoInvalida erro = assertThrows(SubmissaoInvalida.class,
                () -> questionario.responder(Cenario.ANA,
                        List.of(RespostaInformada.de(questionario.perguntas().get(0), "5"),
                                RespostaInformada.de(intrusa, "qualquer coisa")),
                        Cenario.DURANTE));

        assertTrue(erro.getMessage().contains("não pertence"));
    }

    @Test
    @DisplayName("recusa a mesma pergunta respondida duas vezes na mesma submissão")
    void recusaPerguntaRepetida() {
        Questionario questionario = questionarioCompleto(PoliticaDeIdentificacao.IDENTIFICADA);
        Pergunta nota = questionario.perguntas().get(0);

        SubmissaoInvalida erro = assertThrows(SubmissaoInvalida.class,
                () -> questionario.responder(Cenario.ANA,
                        List.of(RespostaInformada.de(nota, "5"), RespostaInformada.de(nota, "1")),
                        Cenario.DURANTE));

        assertTrue(erro.getMessage().contains("mais de uma vez"));
    }

    @Test
    @DisplayName("uma resposta inválida impede a criação da submissão inteira")
    void respostaInvalidaImpedeASubmissao() {
        Questionario questionario = questionarioCompleto(PoliticaDeIdentificacao.IDENTIFICADA);

        assertThrows(RespostaInvalida.class,
                () -> questionario.responder(Cenario.ANA,
                        respostas(questionario, "10", "comentário válido"), Cenario.DURANTE));

        assertEquals(0, questionario.submissoesValidas().size(),
                "nada pode ser registrado quando a submissão é recusada");
    }

    @Test
    @DisplayName("com política identificada, apresenta o nome de quem respondeu")
    void identificadaMostraOAutor() {
        Questionario questionario = questionarioCompleto(PoliticaDeIdentificacao.IDENTIFICADA);

        Avaliacao avaliacao = questionario.responder(
                Cenario.ANA, respostas(questionario, "5", "ótimo"), Cenario.DURANTE);

        assertEquals(Cenario.textoDe(Cenario.ANA), avaliacao.autorApresentavel());
    }

    @Test
    @DisplayName("com política anônima, a identidade não aparece na apresentação (RN-15)")
    void anonimaEscondeOAutor() {
        Questionario questionario = questionarioCompleto(PoliticaDeIdentificacao.ANONIMA);

        Avaliacao avaliacao = questionario.responder(
                Cenario.ANA, respostas(questionario, "5", "ótimo"), Cenario.DURANTE);

        assertEquals("Anônimo", avaliacao.autorApresentavel());
        assertFalse(avaliacao.apresentacaoTextual().contains(Cenario.textoDe(Cenario.ANA)),
                "o texto apresentado não pode conter a identidade real");
    }

    @Test
    @DisplayName("a política é congelada no envio, e não consultada depois no questionário")
    void politicaEhCongelada() {
        Questionario questionario = questionarioCompleto(PoliticaDeIdentificacao.ANONIMA);

        Avaliacao avaliacao = questionario.responder(
                Cenario.ANA, respostas(questionario, "3", ""), Cenario.DURANTE);

        // Hoje o Questionario nao permite trocar a politica: o campo e final. O
        // congelamento tem valor mesmo assim, por dois motivos. Primeiro, torna a
        // submissao autossuficiente — ela sabe se apresentar sem perguntar nada a
        // ninguem. Segundo, se um dia a equipe permitir editar a politica, as
        // submissoes antigas continuarao respeitando o combinado no momento do envio,
        // que e o que a RN-17 exige.
        assertEquals(PoliticaDeIdentificacao.ANONIMA, avaliacao.politicaVigente());
        assertEquals(questionario.politicaDeIdentificacao(), avaliacao.politicaVigente());
    }

    @Test
    @DisplayName("a lista de respostas de uma submissão não pode ser alterada")
    void respostasSaoImutaveis() {
        Questionario questionario = questionarioCompleto(PoliticaDeIdentificacao.IDENTIFICADA);
        Avaliacao avaliacao = questionario.responder(
                Cenario.ANA, respostas(questionario, "5", "ok"), Cenario.DURANTE);

        assertThrows(UnsupportedOperationException.class, () -> avaliacao.respostas().clear());
    }

    @Test
    @DisplayName("uma submissão já substituída não pode ser substituída de novo")
    void naoSubstituiDuasVezes() {
        Questionario questionario = questionarioCompleto(PoliticaDeIdentificacao.IDENTIFICADA);
        Avaliacao primeira = questionario.responder(
                Cenario.ANA, respostas(questionario, "2", ""), Cenario.DURANTE);
        questionario.responder(
                Cenario.ANA, respostas(questionario, "5", ""), Cenario.DURANTE.plusMinutes(5));

        assertEquals(SituacaoDaAvaliacao.SUBSTITUIDA, primeira.situacao());
        assertThrows(IllegalStateException.class, primeira::marcarComoSubstituida);
    }

    @Test
    @DisplayName("a apresentação textual mostra as respostas de forma legível")
    void apresentacaoTextualEhLegivel() {
        Questionario questionario = questionarioCompleto(PoliticaDeIdentificacao.IDENTIFICADA);
        Avaliacao avaliacao = questionario.responder(
                Cenario.ANA, respostas(questionario, "5", "Muito boa"), Cenario.DURANTE);

        String texto = avaliacao.apresentacaoTextual();

        assertTrue(texto.contains("Nota geral: 5"));
        assertTrue(texto.contains("Comentários: Muito boa"));
        assertTrue(texto.contains("15/09/2026"));
    }
}
