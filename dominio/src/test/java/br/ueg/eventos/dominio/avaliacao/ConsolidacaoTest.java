package br.ueg.eventos.dominio.avaliacao;

import br.ueg.eventos.dominio.comum.IdUsuario;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * RF-28 — consolidar resultados: quantidades, distribuições simples e comentários,
 * preservando a identificação conforme a política adotada.
 */
@DisplayName("Consolidação dos resultados (RF-28)")
class ConsolidacaoTest {

    private Questionario questionario;
    private Pergunta nota;
    private Pergunta recomendaria;
    private Pergunta comentario;

    private Questionario montar(PoliticaDeIdentificacao politica) {
        AtividadeFake atividade = AtividadeFake.chamada("Palestra de encerramento")
                .comPresencaValidada(Cenario.ANA)
                .comPresencaValidada(Cenario.BRUNO)
                .comPresencaValidada(Cenario.CARLA);

        questionario = new Questionario(
                "Avaliação do encerramento", "Três perguntas rápidas.",
                atividade, politica, PoliticaDeEdicao.SUBSTITUI_ANTERIOR, Cenario.janelaPadrao());

        nota = PerguntaEscala.notaDeUmACinco("Nota geral");
        recomendaria = PerguntaEscolhaUnica.comRotulos("Recomendaria?", true, "Sim", "Talvez", "Não");
        comentario = PerguntaTexto.comentarioOpcional("Comentários");

        questionario.adicionarPergunta(nota);
        questionario.adicionarPergunta(recomendaria);
        questionario.adicionarPergunta(comentario);
        return questionario;
    }

    private void responder(IdUsuario quem, String valorNota, String escolha, String texto) {
        questionario.responder(quem, List.of(
                RespostaInformada.de(nota, valorNota),
                RespostaInformada.de(recomendaria, escolha),
                RespostaInformada.de(comentario, texto)), Cenario.DURANTE);
    }

    @Test
    @DisplayName("questionário sem respostas consolida vazio, sem quebrar")
    void consolidaVazio() {
        montar(PoliticaDeIdentificacao.IDENTIFICADA);

        ResultadoConsolidado resultado = questionario.consolidar();

        assertTrue(resultado.vazio());
        assertEquals(0, resultado.totalDeSubmissoesValidas());
        assertEquals(3, resultado.resumos().size(), "toda pergunta aparece, mesmo sem respostas");
        assertTrue(resultado.apresentacaoTextual().contains("Nenhuma resposta"));
    }

    @Test
    @DisplayName("cada tipo de pergunta produz o seu próprio tipo de resumo, sem switch")
    void cadaTipoProduzOSeuResumo() {
        montar(PoliticaDeIdentificacao.IDENTIFICADA);
        responder(Cenario.ANA, "5", "Sim", "Ótima");

        List<ResumoDaPergunta> resumos = questionario.consolidar().resumos();

        // Questionario.consolidar percorre as perguntas e chama pergunta.consolidar(...).
        // Nao ha um unico if sobre tipo — e mesmo assim cada resumo sai da classe certa.
        // Esta e a evidencia direta do ROO-05.
        assertInstanceOf(ResumoDeEscala.class, resumos.get(0));
        assertInstanceOf(ResumoDeEscolhaUnica.class, resumos.get(1));
        assertInstanceOf(ResumoDeTexto.class, resumos.get(2));
    }

    @Test
    @DisplayName("escala: apura distribuição e média")
    void escalaApuraDistribuicaoEMedia() {
        montar(PoliticaDeIdentificacao.IDENTIFICADA);
        responder(Cenario.ANA, "5", "Sim", "");
        responder(Cenario.BRUNO, "3", "Talvez", "");
        responder(Cenario.CARLA, "4", "Sim", "");

        ResumoDeEscala resumo = (ResumoDeEscala) questionario.consolidar().resumos().get(0);

        assertEquals(3, resumo.totalDeRespostas());
        assertEquals(1, resumo.quantidadeDe(5));
        assertEquals(1, resumo.quantidadeDe(4));
        assertEquals(1, resumo.quantidadeDe(3));
        assertEquals(0, resumo.quantidadeDe(1));
        assertEquals(4.0, resumo.media().orElseThrow(), 0.0001);
    }

    @Test
    @DisplayName("escala sem respostas não inventa média zero")
    void escalaSemRespostasNaoTemMedia() {
        montar(PoliticaDeIdentificacao.IDENTIFICADA);

        ResumoDeEscala resumo = (ResumoDeEscala) questionario.consolidar().resumos().get(0);

        // Media 0,00 numa escala de 1 a 5 seria uma mentira: levaria o organizador a
        // achar que a atividade foi pessima, quando na verdade ninguem respondeu.
        assertTrue(resumo.media().isEmpty());
        assertTrue(resumo.linhas().stream().anyMatch(l -> l.contains("não há respostas")));
    }

    @Test
    @DisplayName("escolha única: conta cada opção, inclusive as que ninguém escolheu")
    void escolhaContaTodasAsOpcoes() {
        montar(PoliticaDeIdentificacao.IDENTIFICADA);
        responder(Cenario.ANA, "5", "Sim", "");
        responder(Cenario.BRUNO, "4", "Sim", "");
        responder(Cenario.CARLA, "3", "Talvez", "");

        ResumoDeEscolhaUnica resumo = (ResumoDeEscolhaUnica) questionario.consolidar().resumos().get(1);

        assertEquals(2, resumo.votosDe(new Opcao("Sim")));
        assertEquals(1, resumo.votosDe(new Opcao("Talvez")));
        // "Ninguem marcou Nao" e um resultado, nao uma ausencia de resultado.
        assertEquals(0, resumo.votosDe(new Opcao("Não")));
        assertEquals(3, resumo.contagem().size(), "todas as opções aparecem no relatório");
    }

    @Test
    @DisplayName("texto: reúne os comentários preenchidos e ignora os vazios")
    void textoReuneComentarios() {
        montar(PoliticaDeIdentificacao.IDENTIFICADA);
        responder(Cenario.ANA, "5", "Sim", "Melhor palestra do evento");
        responder(Cenario.BRUNO, "4", "Sim", "");
        responder(Cenario.CARLA, "3", "Talvez", "Faltou tempo para perguntas");

        ResumoDeTexto resumo = (ResumoDeTexto) questionario.consolidar().resumos().get(2);

        assertEquals(2, resumo.totalDeRespostas(), "comentário em branco não vira comentário");
        assertTrue(resumo.comentarios().stream().anyMatch(c -> c.contains("Melhor palestra")));
        assertTrue(resumo.comentarios().stream().anyMatch(c -> c.contains("Faltou tempo")));
    }

    @Test
    @DisplayName("política identificada: os comentários mostram quem escreveu")
    void identificadaMostraAutorNosComentarios() {
        montar(PoliticaDeIdentificacao.IDENTIFICADA);
        responder(Cenario.ANA, "5", "Sim", "Excelente");

        ResumoDeTexto resumo = (ResumoDeTexto) questionario.consolidar().resumos().get(2);

        assertTrue(resumo.comentarios().get(0).startsWith(Cenario.textoDe(Cenario.ANA)));
    }

    @Test
    @DisplayName("política anônima: nenhuma identidade aparece no relatório inteiro (RN-15, RNF-08)")
    void anonimaNaoVazaIdentidadeEmLugarNenhum() {
        montar(PoliticaDeIdentificacao.ANONIMA);
        responder(Cenario.ANA, "5", "Sim", "Excelente");
        responder(Cenario.BRUNO, "2", "Não", "Poderia ser melhor");

        String relatorio = questionario.consolidar().apresentacaoTextual();

        assertFalse(relatorio.contains(Cenario.textoDe(Cenario.ANA)), "vazou a identidade de Ana");
        assertFalse(relatorio.contains(Cenario.textoDe(Cenario.BRUNO)), "vazou a identidade de Bruno");
        assertTrue(relatorio.contains("Anônimo"));
        assertTrue(relatorio.contains("Excelente"), "o conteúdo do comentário continua visível");
    }

    @Test
    @DisplayName("submissões substituídas não entram na consolidação")
    void substituidasNaoContam() {
        montar(PoliticaDeIdentificacao.IDENTIFICADA);
        responder(Cenario.ANA, "1", "Não", "primeira impressão");

        // Ana muda de ideia e responde de novo.
        questionario.responder(Cenario.ANA, List.of(
                RespostaInformada.de(nota, "5"),
                RespostaInformada.de(recomendaria, "Sim"),
                RespostaInformada.de(comentario, "depois de pensar melhor")),
                Cenario.DURANTE.plusMinutes(30));

        ResultadoConsolidado resultado = questionario.consolidar();
        ResumoDeEscala escala = (ResumoDeEscala) resultado.resumos().get(0);
        ResumoDeTexto texto = (ResumoDeTexto) resultado.resumos().get(2);

        assertEquals(1, resultado.totalDeSubmissoesValidas());
        assertEquals(5.0, escala.media().orElseThrow(), 0.0001);
        assertEquals(0, escala.quantidadeDe(1), "a nota substituída não pode contar");
        assertTrue(texto.comentarios().stream().noneMatch(c -> c.contains("primeira impressão")));
    }

    @Test
    @DisplayName("o cabeçalho do relatório identifica questionário, atividade e política")
    void cabecalhoIdentificaOContexto() {
        montar(PoliticaDeIdentificacao.ANONIMA);
        responder(Cenario.ANA, "4", "Sim", "");

        ResultadoConsolidado resultado = questionario.consolidar();
        String texto = resultado.apresentacaoTextual();

        assertEquals("Avaliação do encerramento", resultado.tituloDoQuestionario());
        assertEquals("Palestra de encerramento", resultado.tituloDaAtividade());
        assertTrue(texto.contains("Palestra de encerramento"));
        assertTrue(texto.contains("anônima"));
        assertTrue(texto.contains("Submissões válidas: 1"));
    }

    @Test
    @DisplayName("números são formatados igual em qualquer máquina, independente do idioma")
    void formatacaoNaoDependeDaMaquina() {
        // Sem Locale.ROOT no String.format, uma maquina configurada em ingles imprimiria
        // "4.50" e outra em portugues "4,50". O teste passaria para mim e falharia para
        // o colega — o pior tipo de teste que existe.
        montar(PoliticaDeIdentificacao.IDENTIFICADA);
        responder(Cenario.ANA, "4", "Sim", "");
        responder(Cenario.BRUNO, "5", "Sim", "");

        ResumoDeEscala resumo = (ResumoDeEscala) questionario.consolidar().resumos().get(0);

        assertTrue(resumo.linhas().stream().anyMatch(l -> l.contains("média: 4,50")),
                "linhas obtidas: " + resumo.linhas());
    }

    @Test
    @DisplayName("a lista de resumos não pode ser alterada por quem recebe o relatório")
    void resumosSaoImutaveis() {
        montar(PoliticaDeIdentificacao.IDENTIFICADA);
        responder(Cenario.ANA, "4", "Sim", "");

        ResultadoConsolidado resultado = questionario.consolidar();

        org.junit.jupiter.api.Assertions.assertThrows(UnsupportedOperationException.class,
                () -> resultado.resumos().clear());
    }
}
