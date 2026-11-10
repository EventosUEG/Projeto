package br.ueg.eventos.dominio.avaliacao;

import br.ueg.eventos.dominio.comum.ValorInvalido;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * RF-25 — suporte a resposta textual, escolha única e escala numérica.
 *
 * <p>Cada tipo valida o que só ele sabe validar. Os testes do último bloco são os mais
 * importantes do arquivo: eles verificam o <b>Template Method</b>, isto é, que a regra
 * de obrigatoriedade vale igual para os três tipos sem que nenhum deles a implemente.
 * Se alguém criar um quarto tipo de pergunta e esquecer da obrigatoriedade, ela
 * continuará funcionando — porque não é o subtipo que a implementa.</p>
 */
@DisplayName("Pergunta (RF-25)")
class PerguntaTest {

    @Nested
    @DisplayName("PerguntaTexto")
    class Texto {

        @Test
        @DisplayName("aceita texto dentro do limite")
        void aceitaDentroDoLimite() {
            PerguntaTexto pergunta = new PerguntaTexto("O que melhorar?", false, 20);

            assertDoesNotThrow(() -> pergunta.validar("Mais exemplos"));
        }

        @Test
        @DisplayName("recusa texto acima do limite e informa o tamanho recebido")
        void recusaAcimaDoLimite() {
            PerguntaTexto pergunta = new PerguntaTexto("O que melhorar?", false, 10);

            RespostaInvalida erro = assertThrows(RespostaInvalida.class,
                    () -> pergunta.validar("texto muito maior que dez caracteres"));

            assertTrue(erro.getMessage().contains("O que melhorar?"),
                    "a mensagem deve dizer de qual pergunta se trata");
            assertTrue(erro.getMessage().contains("10 caracteres"),
                    "a mensagem deve dizer qual era o limite: " + erro.getMessage());
        }

        @Test
        @DisplayName("recusa tamanho máximo não positivo na criação")
        void recusaTamanhoInvalido() {
            assertThrows(ValorInvalido.class, () -> new PerguntaTexto("Enunciado", false, 0));
            assertThrows(ValorInvalido.class, () -> new PerguntaTexto("Enunciado", false, -5));
        }
    }

    @Nested
    @DisplayName("PerguntaEscolhaUnica")
    class EscolhaUnica {

        @Test
        @DisplayName("aceita uma das opções, ignorando maiúsculas")
        void aceitaOpcaoValida() {
            PerguntaEscolhaUnica pergunta =
                    PerguntaEscolhaUnica.comRotulos("Domínio do tema", true, "Excelente", "Bom", "Ruim");

            assertDoesNotThrow(() -> pergunta.validar("Bom"));
            assertDoesNotThrow(() -> pergunta.validar("bom"));
        }

        @Test
        @DisplayName("recusa conteúdo que não é nenhuma das opções e lista as válidas")
        void recusaOpcaoInexistente() {
            PerguntaEscolhaUnica pergunta =
                    PerguntaEscolhaUnica.comRotulos("Domínio do tema", true, "Excelente", "Bom");

            RespostaInvalida erro = assertThrows(RespostaInvalida.class,
                    () -> pergunta.validar("Mais ou menos"));

            assertTrue(erro.getMessage().contains("Mais ou menos"));
            assertTrue(erro.getMessage().contains("Excelente"),
                    "a mensagem deve listar as opções aceitas: " + erro.getMessage());
        }

        @Test
        @DisplayName("recusa ser criada com menos de duas opções — escolher exige alternativa")
        void recusaMenosDeDuasOpcoes() {
            ValorInvalido erro = assertThrows(ValorInvalido.class,
                    () -> PerguntaEscolhaUnica.comRotulos("Enunciado", true, "Única"));

            assertTrue(erro.getMessage().contains("duas opções"));
        }

        @Test
        @DisplayName("recusa opções repetidas, que tornariam a contagem ambígua")
        void recusaOpcoesRepetidas() {
            ValorInvalido erro = assertThrows(ValorInvalido.class,
                    () -> PerguntaEscolhaUnica.comRotulos("Enunciado", true, "Bom", "Ruim", "Bom"));

            assertTrue(erro.getMessage().contains("repetidas"));
        }
    }

    @Nested
    @DisplayName("PerguntaEscala")
    class Escala {

        @Test
        @DisplayName("aceita valor dentro da escala")
        void aceitaValorDaEscala() {
            PerguntaEscala pergunta = PerguntaEscala.notaDeUmACinco("Nota geral");

            assertDoesNotThrow(() -> pergunta.validar("1"));
            assertDoesNotThrow(() -> pergunta.validar("5"));
        }

        @Test
        @DisplayName("recusa valor fora da escala dizendo qual é a faixa")
        void recusaValorForaDaEscala() {
            PerguntaEscala pergunta = PerguntaEscala.notaDeUmACinco("Nota geral");

            RespostaInvalida erro = assertThrows(RespostaInvalida.class, () -> pergunta.validar("9"));

            assertTrue(erro.getMessage().contains("fora da escala"));
            assertTrue(erro.getMessage().contains("de 1 a 5"),
                    "a mensagem deve informar a faixa aceita: " + erro.getMessage());
        }

        @Test
        @DisplayName("recusa texto não numérico com mensagem diferente da de valor fora da faixa")
        void recusaTextoNaoNumerico() {
            PerguntaEscala pergunta = PerguntaEscala.notaDeUmACinco("Nota geral");

            RespostaInvalida erro = assertThrows(RespostaInvalida.class, () -> pergunta.validar("ótimo"));

            // As duas falhas sao diferentes e precisam de orientacoes diferentes:
            // "nao e numero" pede outro tipo de entrada; "fora da escala" pede outro valor.
            assertTrue(erro.getMessage().contains("não é um número inteiro"),
                    "mensagem recebida: " + erro.getMessage());
        }
    }

    @Nested
    @DisplayName("Template Method: obrigatoriedade vale igual para todos os tipos")
    class Obrigatoriedade {

        private final List<Pergunta> obrigatorias = List.of(
                new PerguntaTexto("Comentário", true, 100),
                PerguntaEscolhaUnica.comRotulos("Escolha", true, "A", "B"),
                PerguntaEscala.notaDeUmACinco("Nota"));

        private final List<Pergunta> opcionais = List.of(
                new PerguntaTexto("Comentário", false, 100),
                PerguntaEscolhaUnica.comRotulos("Escolha", false, "A", "B"),
                new PerguntaEscala("Nota", false, EscalaNumerica.deUmACinco()));

        @Test
        @DisplayName("pergunta obrigatória recusa conteúdo vazio, nulo ou só espaços")
        void obrigatoriaRecusaVazio() {
            for (Pergunta pergunta : obrigatorias) {
                assertThrows(RespostaInvalida.class, () -> pergunta.validar(""),
                        "deveria recusar vazio: " + pergunta.enunciado());
                assertThrows(RespostaInvalida.class, () -> pergunta.validar(null),
                        "deveria recusar nulo: " + pergunta.enunciado());
                assertThrows(RespostaInvalida.class, () -> pergunta.validar("   "),
                        "deveria recusar espaços: " + pergunta.enunciado());
            }
        }

        @Test
        @DisplayName("pergunta opcional aceita ficar em branco")
        void opcionalAceitaVazio() {
            for (Pergunta pergunta : opcionais) {
                assertDoesNotThrow(() -> pergunta.validar(""),
                        "deveria aceitar vazio: " + pergunta.enunciado());
                assertDoesNotThrow(() -> pergunta.validar(null),
                        "deveria aceitar nulo: " + pergunta.enunciado());
            }
        }

        @Test
        @DisplayName("nenhuma subclasse precisou implementar a regra de obrigatoriedade")
        void regraViveNaSuperclasse() {
            // Este teste documenta o ganho do Template Method: os tres tipos passam nos
            // dois testes acima sem que nenhum deles trate obrigatoriedade. A verificacao
            // esta em Pergunta.validar, que e final. Um quarto tipo de pergunta herda o
            // comportamento correto sem escrever uma linha.
            Pergunta qualquer = obrigatorias.get(0);

            assertTrue(qualquer.obrigatoria());
            assertThrows(RespostaInvalida.class, () -> qualquer.validar(" "));
        }
    }

    /**
     * RF-25, a metade que faltava: <i>"cada tipo é <b>exibido</b>, validado e persistido"</i>.
     *
     * <h2>Por que a pergunta descreve a própria forma</h2>
     *
     * <p>A tela precisa desenhar controles diferentes — caixa de texto, lista de opções, campo
     * numérico com limites — e até aqui só recebia {@code descricaoDoFormato()}, uma frase em
     * português. Frase serve para o ser humano ler; não serve para montar um {@code <select>}.
     * A alternativa seria a tela adivinhar o tipo pelo texto da frase, o que reimplementaria em
     * JavaScript a decisão que estas três classes já tomam.</p>
     *
     * <p>É polimorfismo, não campo: cada subclasse responde por si, e não existe {@code if} por
     * tipo em lugar nenhum. Um quarto tipo de pergunta é obrigado pelo compilador a dizer como
     * quer ser desenhado — que é exatamente o que o "ao menos" do RF-25 pede.</p>
     */
    @Nested
    @DisplayName("RF-25: cada tipo diz como quer ser exibido")
    class FormaDeResposta {

        @Test
        @DisplayName("texto informa o tamanho máximo, e nada de escala ou opções")
        void texto() {
            var forma = new PerguntaTexto("Comentário livre", false, 500).formaDeResposta();

            assertEquals(TipoDePergunta.TEXTO, forma.tipo());
            assertEquals(500, forma.tamanhoMaximo());
            assertTrue(forma.opcoes().isEmpty());
            assertNull(forma.minimo());
            assertNull(forma.maximo());
        }

        @Test
        @DisplayName("escolha única entrega os rótulos, na ordem em que foram declarados")
        void escolhaUnica() {
            var forma = PerguntaEscolhaUnica
                    .comRotulos("Como avalia?", true, "Ótimo", "Bom", "Ruim")
                    .formaDeResposta();

            assertEquals(TipoDePergunta.ESCOLHA_UNICA, forma.tipo());
            assertEquals(List.of("Ótimo", "Bom", "Ruim"), forma.opcoes());
            assertNull(forma.tamanhoMaximo());
        }

        @Test
        @DisplayName("escala entrega os limites — é o que vira min e max no campo numérico")
        void escala() {
            var forma = PerguntaEscala.notaDeUmACinco("Nota da atividade").formaDeResposta();

            assertEquals(TipoDePergunta.ESCALA, forma.tipo());
            assertEquals(1, forma.minimo());
            assertEquals(5, forma.maximo());
            assertTrue(forma.opcoes().isEmpty());
        }

        @Test
        @DisplayName("a lista de opções é imutável: quem recebe não altera a pergunta")
        void opcoesNaoVazam() {
            var forma = PerguntaEscolhaUnica.comRotulos("Como avalia?", true, "Sim", "Não")
                    .formaDeResposta();

            assertThrows(UnsupportedOperationException.class, () -> forma.opcoes().add("Talvez"));
        }
    }

    @Test
    @DisplayName("recusa enunciado vazio, qualquer que seja o tipo")
    void recusaEnunciadoVazio() {
        assertThrows(ValorInvalido.class, () -> new PerguntaTexto("", true, 10));
        assertThrows(ValorInvalido.class, () -> PerguntaEscolhaUnica.comRotulos("  ", true, "A", "B"));
        assertThrows(ValorInvalido.class, () -> PerguntaEscala.notaDeUmACinco(null));
    }
}
