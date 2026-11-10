package br.ueg.eventos.dominio.evento;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.inscricao.PoliticaDeInscricao;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * RF-04 — as "regras gerais" que o critério cita depois de título, descrição, período,
 * local/modalidade e estado. São duas, e cada uma fecha uma lacuna de outro requisito:
 *
 * <ul>
 *   <li><b>Política de inscrição</b> (RF-13): <i>"Organizador define se basta inscrição no
 *       evento, se há escolha de atividades…"</i>. Até 13/09/2026 a política era <b>deduzida
 *       do que o participante fazia</b> — escolheu atividade, virou uma; não escolheu, virou
 *       outra. O organizador não definia nada, e {@code POR_ATIVIDADE} nunca era produzida em
 *       produção, embora existisse e tivesse testes.</li>
 *   <li><b>Antecedência de cancelamento</b> (RF-15): <i>"Permitir cancelamento conforme regra
 *       configurada"</i>. O prazo era derivado do início do evento e fixo. Derivado não é
 *       configurado: um evento que aceite cancelamento até 48 h antes não tinha como dizer
 *       isso.</li>
 * </ul>
 */
class RegrasGeraisDoEventoTest {

    private static final IdUsuario ORGANIZADOR_ID = new IdUsuario(UUID.randomUUID());
    private static final OperadorDoEvento ORGANIZADOR = OperadorDoEvento.dono(ORGANIZADOR_ID);

    private static final ZonedDateTime INICIO =
            ZonedDateTime.parse("2026-10-20T09:00:00-03:00[America/Sao_Paulo]");

    private static Evento evento() {
        return new Evento(
                new IdEvento(UUID.randomUUID()),
                ORGANIZADOR_ID,
                new TituloDoEvento("Semana de Sistemas de Informação"),
                new DescricaoDoEvento(""),
                new PeriodoDoEvento(INICIO, INICIO.plusDays(2)),
                ModalidadeDoEvento.PRESENCIAL,
                new LocalDoEvento("Campus Central"));
    }

    @Nested
    @DisplayName("RF-13: a política de inscrição é do evento")
    class Politica {

        @Test
        @DisplayName("o padrão permite escolher atividades, que é o caso mais comum")
        void padrao() {
            assertEquals(
                    PoliticaDeInscricao.EVENTO_COM_ESCOLHA_DE_ATIVIDADES,
                    evento().politicaDeInscricao());
        }

        @Test
        @DisplayName("o organizador define outra, e é ela que vale")
        void organizadorDefine() {
            Evento evento = evento();

            evento.definirRegrasGerais(
                    ORGANIZADOR,
                    PoliticaDeInscricao.POR_ATIVIDADE,
                    new AntecedenciaDeCancelamento(48));

            assertEquals(PoliticaDeInscricao.POR_ATIVIDADE, evento.politicaDeInscricao());
        }

        @Test
        @DisplayName("depois de publicado não muda: altera o que as pessoas aceitaram")
        void publicadoNaoMuda() {
            Evento evento = evento();
            evento.publicar(ORGANIZADOR);

            assertThrows(
                    EventoInvalido.class,
                    () -> evento.definirRegrasGerais(
                            ORGANIZADOR,
                            PoliticaDeInscricao.SOMENTE_EVENTO,
                            new AntecedenciaDeCancelamento(48)));
        }

        @Test
        @DisplayName("só o organizador define — ou quem tem alcance administrativo (RN-18)")
        void soOOrganizador() {
            assertThrows(
                    EventoInvalido.class,
                    () -> evento().definirRegrasGerais(
                            OperadorDoEvento.dono(new IdUsuario(UUID.randomUUID())),
                            PoliticaDeInscricao.SOMENTE_EVENTO,
                            new AntecedenciaDeCancelamento(48)));

            // A outra metade da RN-18: o administrador passa, e e a mesma pessoa de cima --
            // o que muda e o ALCANCE, nao quem e.
            assertDoesNotThrow(() -> evento().definirRegrasGerais(
                    OperadorDoEvento.administrativo(new IdUsuario(UUID.randomUUID())),
                    PoliticaDeInscricao.SOMENTE_EVENTO,
                    new AntecedenciaDeCancelamento(48)));
        }
    }

    @Nested
    @DisplayName("RF-15: a antecedência de cancelamento")
    class Antecedencia {

        @Test
        @DisplayName("o padrão é 48 horas antes do início")
        void padraoDe48Horas() {
            assertEquals(48, evento().antecedenciaDeCancelamento().horas());
        }

        @Test
        @DisplayName("o prazo é calculado a partir do início, e não informado de fora")
        void prazoDerivaDoInicio() {
            Evento evento = evento();

            assertEquals(
                    INICIO.minusHours(48).toInstant(),
                    evento.prazoDeCancelamento(),
                    "48 h antes de 20/10 09:00 é 18/10 09:00");
        }

        @Test
        @DisplayName("mudar a antecedência move o prazo junto")
        void antecedenciaConfiguravel() {
            Evento evento = evento();

            evento.definirRegrasGerais(
                    ORGANIZADOR,
                    PoliticaDeInscricao.EVENTO_COM_ESCOLHA_DE_ATIVIDADES,
                    new AntecedenciaDeCancelamento(2));

            assertEquals(INICIO.minusHours(2).toInstant(), evento.prazoDeCancelamento());
        }

        @Test
        @DisplayName("zero hora significa 'até o início', e é aceito")
        void zeroEhAteOInicio() {
            Evento evento = evento();

            evento.definirRegrasGerais(
                    ORGANIZADOR,
                    PoliticaDeInscricao.EVENTO_COM_ESCOLHA_DE_ATIVIDADES,
                    new AntecedenciaDeCancelamento(0));

            assertEquals(INICIO.toInstant(), evento.prazoDeCancelamento());
        }

        @Test
        @DisplayName("antecedência negativa é recusada: seria cancelar depois de começar")
        void negativaRecusada() {
            ValorInvalido recusa =
                    assertThrows(ValorInvalido.class, () -> new AntecedenciaDeCancelamento(-1));

            assertTrue(recusa.getMessage().toLowerCase().contains("negativa"));
        }

        @Test
        @DisplayName("o prazo é um instante, e não depende do fuso de quem pergunta")
        void prazoEhInstante() {
            Instant prazo = evento().prazoDeCancelamento();

            assertEquals(Instant.parse("2026-10-18T12:00:00Z"), prazo);
        }
    }
}
