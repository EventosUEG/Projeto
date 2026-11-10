package br.ueg.eventos.dominio.evento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * RF-04 — o que o organizador mantém no evento, além do período e do estado.
 *
 * <p>O critério de aceitação do PDF é uma lista: <i>"Organizador mantém título, descrição,
 * período, local/modalidade, estado e regras gerais"</i>. Até 13/09/2026 o agregado tinha só
 * <b>período</b> e <b>estado</b>, e o site exibia cada evento como "Evento de 20/10/2026" —
 * porque era tudo o que existia para exibir. Também não havia como <b>editar</b>, embora o
 * requisito use a palavra.</p>
 *
 * <p>Duas conferencias seguidas deixaram passar: as duas olharam se existia classe, caso de
 * uso, rota e teste, e nenhuma comparou o requisito com a lista de atributos do critério.</p>
 */
class ApresentacaoDoEventoTest {

    private static final IdUsuario ORGANIZADOR_ID = new IdUsuario(UUID.randomUUID());
    private static final OperadorDoEvento ORGANIZADOR = OperadorDoEvento.dono(ORGANIZADOR_ID);
    private static final OperadorDoEvento OUTRO =
            OperadorDoEvento.dono(new IdUsuario(UUID.randomUUID()));

    private static PeriodoDoEvento periodo() {
        return new PeriodoDoEvento(
                ZonedDateTime.parse("2026-10-20T08:00:00-03:00[America/Sao_Paulo]"),
                ZonedDateTime.parse("2026-10-22T18:00:00-03:00[America/Sao_Paulo]"));
    }

    private static Evento evento(ModalidadeDoEvento modalidade, String local) {
        return new Evento(
                new IdEvento(UUID.randomUUID()),
                ORGANIZADOR_ID,
                new TituloDoEvento("Semana de Sistemas de Informação"),
                new DescricaoDoEvento("Minicursos, palestras e mesas da graduação."),
                periodo(),
                modalidade,
                local == null ? null : new LocalDoEvento(local));
    }

    @Nested
    @DisplayName("Título e descrição")
    class TituloEDescricao {

        @Test
        @DisplayName("o evento passa a ter nome próprio")
        void eventoTemTitulo() {
            Evento evento = evento(ModalidadeDoEvento.PRESENCIAL, "Campus Central");

            assertEquals("Semana de Sistemas de Informação", evento.titulo().valor());
            assertEquals("Minicursos, palestras e mesas da graduação.", evento.descricao().valor());
        }

        @Test
        @DisplayName("título vazio é recusado: um evento sem nome não se distingue de outro")
        void tituloVazio() {
            assertThrows(ValorInvalido.class, () -> new TituloDoEvento("   "));
            assertThrows(ValorInvalido.class, () -> new TituloDoEvento(null));
        }

        @Test
        @DisplayName("o título é normalizado nas pontas")
        void tituloNormalizado() {
            assertEquals("Semana de SI", new TituloDoEvento("  Semana de SI  ").valor());
        }

        @Test
        @DisplayName("descrição pode ser vazia — o requisito pede que exista, não que seja obrigatória")
        void descricaoOpcional() {
            assertEquals("", new DescricaoDoEvento("").valor());
            assertEquals("", new DescricaoDoEvento(null).valor());
        }
    }

    @Nested
    @DisplayName("Local e modalidade")
    class LocalEModalidade {

        @Test
        @DisplayName("evento presencial exige local: presencial sem lugar não é informação")
        void presencialExigeLocal() {
            ValorInvalido recusa = assertThrows(
                    ValorInvalido.class, () -> evento(ModalidadeDoEvento.PRESENCIAL, null));

            assertTrue(recusa.getMessage().toLowerCase().contains("local"));
        }

        @Test
        @DisplayName("evento híbrido também exige, porque tem parte presencial")
        void hibridoExigeLocal() {
            assertThrows(ValorInvalido.class, () -> evento(ModalidadeDoEvento.HIBRIDO, null));
        }

        @Test
        @DisplayName("evento on-line não exige local, e pode informar um mesmo assim")
        void onlineNaoExigeLocal() {
            assertEquals(Optional.empty(), evento(ModalidadeDoEvento.ONLINE, null).local());
            assertEquals(
                    "Canal do YouTube da UEG",
                    evento(ModalidadeDoEvento.ONLINE, "Canal do YouTube da UEG").local().orElseThrow().valor());
        }

        @Test
        @DisplayName("quem sabe se exige local é a modalidade, não um switch espalhado")
        void aModalidadeDecide() {
            assertTrue(ModalidadeDoEvento.PRESENCIAL.exigeLocal());
            assertTrue(ModalidadeDoEvento.HIBRIDO.exigeLocal());
            assertTrue(!ModalidadeDoEvento.ONLINE.exigeLocal());
        }
    }

    @Nested
    @DisplayName("RF-04: editar")
    class Editar {

        @Test
        @DisplayName("em rascunho, tudo pode mudar")
        void rascunhoAceitaTudo() {
            Evento evento = evento(ModalidadeDoEvento.PRESENCIAL, "Campus Central");

            evento.corrigirApresentacao(
                    ORGANIZADOR, new TituloDoEvento("Semana de SI 2026"), new DescricaoDoEvento("Nova."));
            evento.mudarRealizacao(
                    ORGANIZADOR, periodo(), ModalidadeDoEvento.ONLINE, null);

            assertEquals("Semana de SI 2026", evento.titulo().valor());
            assertEquals(ModalidadeDoEvento.ONLINE, evento.modalidade());
            assertEquals(Optional.empty(), evento.local());
        }

        @Test
        @DisplayName("publicado: o texto ainda se corrige — erro de digitação não vira definitivo")
        void publicadoAceitaCorrecaoDeTexto() {
            Evento evento = evento(ModalidadeDoEvento.PRESENCIAL, "Campus Central");
            evento.publicar(ORGANIZADOR);

            evento.corrigirApresentacao(
                    ORGANIZADOR,
                    new TituloDoEvento("Semana de Sistemas de Informação 2026"),
                    new DescricaoDoEvento("Programação atualizada."));

            assertEquals("Semana de Sistemas de Informação 2026", evento.titulo().valor());
        }

        @Test
        @DisplayName("publicado: período, local e modalidade NÃO mudam — há gente inscrita")
        void publicadoRecusaMudarRealizacao() {
            Evento evento = evento(ModalidadeDoEvento.PRESENCIAL, "Campus Central");
            evento.publicar(ORGANIZADOR);

            EventoInvalido recusa = assertThrows(
                    EventoInvalido.class,
                    () -> evento.mudarRealizacao(
                            ORGANIZADOR, periodo(), ModalidadeDoEvento.ONLINE, null));

            assertTrue(recusa.getMessage().toLowerCase().contains("publicado"));
        }

        @Test
        @DisplayName("encerrado não muda nem o texto: o que passou é histórico")
        void encerradoNaoMuda() {
            Evento evento = evento(ModalidadeDoEvento.PRESENCIAL, "Campus Central");
            evento.publicar(ORGANIZADOR);
            evento.encerrar(ORGANIZADOR);

            assertThrows(
                    EventoInvalido.class,
                    () -> evento.corrigirApresentacao(
                            ORGANIZADOR, new TituloDoEvento("Outro"), new DescricaoDoEvento("")));
        }

        @Test
        @DisplayName("só o organizador edita — a mesma regra de publicar e encerrar")
        void soOOrganizadorEdita() {
            Evento evento = evento(ModalidadeDoEvento.PRESENCIAL, "Campus Central");

            assertThrows(
                    EventoInvalido.class,
                    () -> evento.corrigirApresentacao(
                            OUTRO, new TituloDoEvento("Sequestrado"), new DescricaoDoEvento("")));
        }

        @Test
        @DisplayName("a recusa não deixa o evento pela metade")
        void recusaPreservaOEstado() {
            Evento evento = evento(ModalidadeDoEvento.PRESENCIAL, "Campus Central");
            evento.publicar(ORGANIZADOR);

            assertThrows(
                    EventoInvalido.class,
                    () -> evento.mudarRealizacao(ORGANIZADOR, periodo(), ModalidadeDoEvento.ONLINE, null));

            assertEquals(ModalidadeDoEvento.PRESENCIAL, evento.modalidade());
            assertEquals("Campus Central", evento.local().orElseThrow().valor());
        }
    }
}
