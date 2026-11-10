package br.ueg.eventos.dominio.avaliacao;

import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Testes dos objetos de valor do subdomínio (ROO-03).
 *
 * <p>O que se verifica aqui não é "o getter devolve o que foi passado" — isso não é
 * comportamento. O que se verifica é que <b>o objeto se recusa a existir em estado
 * inválido</b>. É essa recusa que permite que todo o resto do código confie neles sem
 * reverificar nada.</p>
 */
@DisplayName("Objetos de valor")
class ObjetosDeValorTest {

    @Nested
    @DisplayName("JanelaDeRespostas")
    class JanelaDeRespostasTest {

        @Test
        @DisplayName("recusa janela que termina antes de começar")
        void recusaJanelaInvertida() {
            ValorInvalido erro = assertThrows(ValorInvalido.class,
                    () -> new JanelaDeRespostas(Cenario.FECHAMENTO, Cenario.ABERTURA));

            assertTrue(erro.getMessage().contains("posterior"),
                    "a mensagem deve explicar o que se esperava: " + erro.getMessage());
        }

        @Test
        @DisplayName("recusa janela sem início ou sem fim")
        void recusaJanelaIncompleta() {
            assertThrows(ValorInvalido.class, () -> new JanelaDeRespostas(null, Cenario.FECHAMENTO));
            assertThrows(ValorInvalido.class, () -> new JanelaDeRespostas(Cenario.ABERTURA, null));
        }

        @Test
        @DisplayName("aceita momento dentro da janela")
        void aceitaMomentoDentro() {
            assertTrue(Cenario.janelaPadrao().contem(Cenario.DURANTE));
        }

        @Test
        @DisplayName("inclui os dois extremos")
        void incluiExtremos() {
            JanelaDeRespostas janela = Cenario.janelaPadrao();

            assertTrue(janela.contem(Cenario.ABERTURA), "o instante de abertura deve valer");
            assertTrue(janela.contem(Cenario.FECHAMENTO), "o instante de fechamento deve valer");
        }

        @Test
        @DisplayName("recusa momento antes da abertura e depois do fechamento")
        void recusaMomentoFora() {
            JanelaDeRespostas janela = Cenario.janelaPadrao();

            assertFalse(janela.contem(Cenario.ANTES));
            assertFalse(janela.contem(Cenario.DEPOIS));
        }

        @Test
        @DisplayName("trata momento nulo como fora da janela, sem estourar")
        void momentoNuloNaoQuebra() {
            assertFalse(Cenario.janelaPadrao().contem(null));
        }
    }

    @Nested
    @DisplayName("EscalaNumerica")
    class EscalaNumericaTest {

        @Test
        @DisplayName("recusa escala com mínimo maior ou igual ao máximo")
        void recusaEscalaInvertida() {
            assertThrows(ValorInvalido.class, () -> new EscalaNumerica(5, 1));
            assertThrows(ValorInvalido.class, () -> new EscalaNumerica(3, 3));
        }

        @Test
        @DisplayName("reconhece os valores que pertencem à faixa, inclusive os extremos")
        void reconheceValoresDaFaixa() {
            EscalaNumerica escala = EscalaNumerica.deUmACinco();

            assertTrue(escala.contem(1));
            assertTrue(escala.contem(3));
            assertTrue(escala.contem(5));
            assertFalse(escala.contem(0));
            assertFalse(escala.contem(6));
        }

        @Test
        @DisplayName("conta quantos valores distintos aceita")
        void contaValores() {
            assertEquals(5, EscalaNumerica.deUmACinco().quantidadeDeValores());
            assertEquals(11, new EscalaNumerica(0, 10).quantidadeDeValores());
        }
    }

    @Nested
    @DisplayName("Opcao")
    class OpcaoTest {

        @Test
        @DisplayName("recusa rótulo vazio ou só com espaços")
        void recusaRotuloVazio() {
            assertThrows(ValorInvalido.class, () -> new Opcao(""));
            assertThrows(ValorInvalido.class, () -> new Opcao("   "));
            assertThrows(ValorInvalido.class, () -> new Opcao(null));
        }

        @Test
        @DisplayName("compara conteúdo ignorando maiúsculas e espaços nas pontas")
        void comparaIgnorandoCaixa() {
            Opcao opcao = new Opcao("Excelente");

            assertTrue(opcao.correspondeA("excelente"));
            assertTrue(opcao.correspondeA("  EXCELENTE  "));
            assertFalse(opcao.correspondeA("Bom"));
        }

        @Test
        @DisplayName("duas opções com o mesmo rótulo são iguais — é objeto de valor")
        void igualdadePorValor() {
            assertEquals(new Opcao("Bom"), new Opcao("Bom"));
            assertEquals(new Opcao("Bom").hashCode(), new Opcao("Bom").hashCode());
        }
    }

    @Nested
    @DisplayName("IdUsuario como identidade do participante")
    class IdentidadeDoParticipanteTest {

        // O alvo isolado tinha um `IdParticipante` próprio, baseado em texto, com testes
        // de recusa de valor vazio e de normalização de espaços. Na integração ele deu
        // lugar ao `IdUsuario` compartilhado, cujas invariantes já estão cobertas por
        // `comum.IdentificadoresTest`. O que continua sendo responsabilidade da avaliação
        // é o uso do identificador como chave de participante — é isso que se testa aqui.

        @Test
        @DisplayName("dois identificadores com o mesmo valor são o mesmo participante")
        void igualdadePorValor() {
            assertEquals(Cenario.participante("ana@ueg.br"), Cenario.participante("ana@ueg.br"));
        }

        @Test
        @DisplayName("participantes diferentes não se confundem na detecção de resposta repetida")
        void participantesDiferentesNaoSeConfundem() {
            assertNotEquals(Cenario.ANA, Cenario.BRUNO);
        }
    }

    @Test
    @DisplayName("a janela padrão do cenário é coerente com as datas usadas nos testes")
    void janelaDoCenarioEhCoerente() {
        // Guarda contra alguém alterar Cenario e quebrar dezenas de testes sem entender por quê.
        LocalDateTime meio = Cenario.DURANTE;

        assertTrue(meio.isAfter(Cenario.ABERTURA));
        assertTrue(meio.isBefore(Cenario.FECHAMENTO));
    }
}
