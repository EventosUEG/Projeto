package br.ueg.eventos.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.dominio.avaliacao.JanelaDeRespostas;
import br.ueg.eventos.dominio.avaliacao.PerguntaEscala;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeEdicao;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeIdentificacao;
import br.ueg.eventos.dominio.avaliacao.Questionario;
import br.ueg.eventos.dominio.avaliacao.SituacaoDaAvaliacao;
import br.ueg.eventos.dominio.avaliacao.SubmissaoReconstituida;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.frequencia.ChaveDeFrequencia;
import br.ueg.eventos.dominio.frequencia.CheckInUnico;
import br.ueg.eventos.dominio.frequencia.HistoricoDeFrequencia;
import br.ueg.eventos.dominio.frequencia.RegistroDeFrequencia;
import br.ueg.eventos.dominio.frequencia.SituacaoDePresenca;
import br.ueg.eventos.dominio.frequencia.TipoDeMarcacao;
import br.ueg.eventos.dominio.inscricao.IdInscricao;
import br.ueg.eventos.dominio.inscricao.Inscricao;
import br.ueg.eventos.dominio.inscricao.PoliticaDeInscricao;
import br.ueg.eventos.dominio.inscricao.SituacaoDaInscricao;
import br.ueg.eventos.dominio.programacao.AtividadeAvaliavel;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Trazer agregados de volta do banco, no estado em que foram gravados.
 *
 * <h2>Por que este teste existe, e por que ele é um só</h2>
 *
 * <p>Três agregados nasceram sem saber ser reidratados, e cada um por um motivo legítimo:
 * {@code Inscricao} começa sempre PENDENTE, {@code HistoricoDeFrequencia} só aceita marcação
 * pelos métodos que validam, e {@code Questionario} bloqueia perguntas novas depois da
 * primeira submissão (RN-17). Tudo isso é correto <b>para criar</b>. Nenhum deles é correto
 * para <i>reler</i> algo que já aconteceu.</p>
 *
 * <p>A tentação seria o adaptador de persistência "andar" o agregado até o estado gravado —
 * chamar {@code confirmar}, depois {@code cancelar}, registrar marcação por marcação. Isso
 * reexecutaria regras que já foram aplicadas no passado, exigiria dados que o banco não
 * guarda (o controle de vagas de então, o prazo de então) e falharia sempre que uma regra
 * mudasse depois do fato.</p>
 *
 * <h2>O que os pontos de reconstituição NÃO fazem</h2>
 *
 * <p>Não afrouxam invariante: os valores continuam passando pelas validações de sempre, e o
 * agregado devolvido continua obedecendo às suas transições dali em diante. Cada teste abaixo
 * verifica as duas metades — o estado voltou, e as regras continuam de pé.</p>
 */
class ReconstituicaoTest {

    private static final IdUsuario PARTICIPANTE =
            new IdUsuario(UUID.fromString("2c6f6a3a-5f0b-4b7d-9a1e-77f4c2c5a111"));
    private static final IdAtividade ATIVIDADE =
            new IdAtividade(UUID.fromString("9b1d4d1e-4d59-4a4a-9d63-1a51c2b9f0aa"));

    @Nested
    @DisplayName("Inscricao")
    class InscricaoReidratada {

        private Inscricao inscricaoEm(SituacaoDaInscricao situacao) {
            return Inscricao.reconstituir(
                    new IdInscricao(UUID.fromString("c0ffee00-1111-4222-8333-444455556666")),
                    PARTICIPANTE,
                    new br.ueg.eventos.dominio.comum.IdEvento(
                            UUID.fromString("5e35228d-94c3-442b-a4ed-3b63d668de76")),
                    ATIVIDADE,
                    PoliticaDeInscricao.POR_ATIVIDADE,
                    Instant.parse("2026-09-15T10:00:00Z"),
                    situacao);
        }

        @Test
        @DisplayName("volta na situação gravada, sem precisar do controle de vagas de então")
        void voltaNaSituacaoGravada() {
            assertTrue(inscricaoEm(SituacaoDaInscricao.CONFIRMADA).estaConfirmada());
            assertFalse(inscricaoEm(SituacaoDaInscricao.PENDENTE).estaConfirmada());
            assertEquals(
                    SituacaoDaInscricao.CANCELADA, inscricaoEm(SituacaoDaInscricao.CANCELADA).situacao());
        }

        @Test
        @DisplayName("continua obedecendo às transições: cancelada não volta a ser confirmada")
        void transicoesContinuamValendo() {
            Inscricao cancelada = inscricaoEm(SituacaoDaInscricao.CANCELADA);

            assertThrows(
                    br.ueg.eventos.dominio.inscricao.InscricaoInvalida.class,
                    () -> cancelada.confirmar(br.ueg.eventos.dominio.inscricao.ControleDeVagas.ilimitado()));
        }

        @Test
        @DisplayName("a política continua validando o alvo")
        void politicaContinuaValendo() {
            assertThrows(
                    ValorInvalido.class,
                    () -> Inscricao.reconstituir(
                            new IdInscricao(UUID.fromString("c0ffee00-1111-4222-8333-444455556666")),
                            PARTICIPANTE,
                            new br.ueg.eventos.dominio.comum.IdEvento(
                                    UUID.fromString("5e35228d-94c3-442b-a4ed-3b63d668de76")),
                            null,
                            PoliticaDeInscricao.POR_ATIVIDADE,
                            Instant.parse("2026-09-15T10:00:00Z"),
                            SituacaoDaInscricao.CONFIRMADA));
        }

        @Test
        @DisplayName("a situação gravada é obrigatória")
        void situacaoEhObrigatoria() {
            assertThrows(ValorInvalido.class, () -> inscricaoEm(null));
        }
    }

    @Nested
    @DisplayName("HistoricoDeFrequencia")
    class FrequenciaReidratada {

        private final ChaveDeFrequencia chave = new ChaveDeFrequencia(PARTICIPANTE, ATIVIDADE);

        private RegistroDeFrequencia checkIn() {
            return RegistroDeFrequencia.porQrCode(
                    PARTICIPANTE, ATIVIDADE, Instant.parse("2026-10-20T09:05:00Z"), TipoDeMarcacao.CHECK_IN);
        }

        private RegistroDeFrequencia correcao() {
            return RegistroDeFrequencia.manual(
                    PARTICIPANTE,
                    ATIVIDADE,
                    Instant.parse("2026-10-20T10:40:00Z"),
                    TipoDeMarcacao.VALIDACAO_MANUAL,
                    new IdUsuario(UUID.fromString("69ad37f0-cf7f-4ca5-a5f5-2e2b81e0f7c4")),
                    "Leitor indisponível");
        }

        @Test
        @DisplayName("volta com as marcações na ordem gravada, incluindo as manuais")
        void voltaComAsMarcacoes() {
            HistoricoDeFrequencia historico =
                    HistoricoDeFrequencia.reconstituir(chave, List.of(checkIn(), correcao()));

            assertEquals(2, historico.registros().size());
            assertEquals(TipoDeMarcacao.CHECK_IN, historico.registros().get(0).tipo());
            assertEquals(TipoDeMarcacao.VALIDACAO_MANUAL, historico.registros().get(1).tipo());
            assertEquals(SituacaoDePresenca.PRESENTE, historico.calcularSituacao(new CheckInUnico()));
        }

        @Test
        @DisplayName("a chave continua sendo o limite: marcação de fora dela é recusada na reidratação")
        void chaveContinuaSendoOLimite() {
            RegistroDeFrequencia deOutraPessoa = RegistroDeFrequencia.porQrCode(
                    new IdUsuario(UUID.fromString("3d7f7b4b-6a1c-4c8e-8b2f-88e5d3d6b222")),
                    ATIVIDADE,
                    Instant.parse("2026-10-20T09:05:00Z"),
                    TipoDeMarcacao.CHECK_IN);

            assertThrows(
                    ValorInvalido.class,
                    () -> HistoricoDeFrequencia.reconstituir(chave, List.of(deOutraPessoa)));
        }

        @Test
        @DisplayName("histórico vazio é estado legítimo: inscrito que ainda não deu check-in")
        void historicoVazio() {
            assertTrue(HistoricoDeFrequencia.reconstituir(chave, List.of()).registros().isEmpty());
        }
    }

    @Nested
    @DisplayName("Questionario")
    class AvaliacaoReidratada {

        private Questionario questionarioComUmaPergunta() {
            return Questionario.reconstituir(
                    "Avaliação do minicurso",
                    "Responda pensando na atividade.",
                    new AtividadeMinima(),
                    PoliticaDeIdentificacao.ANONIMA,
                    PoliticaDeEdicao.SUBSTITUI_ANTERIOR,
                    new JanelaDeRespostas(
                            LocalDateTime.parse("2026-10-20T11:00:00"),
                            LocalDateTime.parse("2026-10-22T23:59:00")),
                    List.of(new PerguntaEscala(
                            "Como você avalia?", true, new br.ueg.eventos.dominio.avaliacao.EscalaNumerica(1, 5))),
                    List.of());
        }

        @Test
        @DisplayName("volta com as perguntas na ordem gravada")
        void voltaComAsPerguntas() {
            Questionario questionario = questionarioComUmaPergunta();

            assertEquals(1, questionario.perguntas().size());
            assertEquals("Como você avalia?", questionario.perguntas().get(0).enunciado());
        }

        @Test
        @DisplayName("volta com as submissões, preservando validade e substituição — RN-17")
        void voltaComAsSubmissoes() {
            Questionario base = questionarioComUmaPergunta();
            Questionario questionario = Questionario.reconstituir(
                    base.titulo(),
                    base.instrucoes(),
                    base.atividade(),
                    base.politicaDeIdentificacao(),
                    base.politicaDeEdicao(),
                    base.janelaDeRespostas(),
                    base.perguntas(),
                    List.of(
                            new SubmissaoReconstituida(
                                    PARTICIPANTE,
                                    LocalDateTime.parse("2026-10-21T16:00:00"),
                                    PoliticaDeIdentificacao.ANONIMA,
                                    SituacaoDaAvaliacao.SUBSTITUIDA,
                                    List.of("3")),
                            new SubmissaoReconstituida(
                                    PARTICIPANTE,
                                    LocalDateTime.parse("2026-10-21T18:30:00"),
                                    PoliticaDeIdentificacao.ANONIMA,
                                    SituacaoDaAvaliacao.VALIDA,
                                    List.of("5"))));

            assertEquals(2, questionario.historicoDeSubmissoes().size());
            assertEquals(1, questionario.submissoesValidas().size());
            assertEquals("5", questionario.submissaoValidaDe(PARTICIPANTE).orElseThrow().respostas().get(0).conteudo());
        }

        @Test
        @DisplayName("o que sai para persistir é exatamente o que volta na reidratação")
        void ciclofechado() {
            Questionario base = questionarioComUmaPergunta();
            List<SubmissaoReconstituida> gravadas = List.of(
                    new SubmissaoReconstituida(
                            PARTICIPANTE,
                            LocalDateTime.parse("2026-10-21T16:00:00"),
                            PoliticaDeIdentificacao.ANONIMA,
                            SituacaoDaAvaliacao.SUBSTITUIDA,
                            List.of("3")),
                    new SubmissaoReconstituida(
                            PARTICIPANTE,
                            LocalDateTime.parse("2026-10-21T18:30:00"),
                            PoliticaDeIdentificacao.ANONIMA,
                            SituacaoDaAvaliacao.VALIDA,
                            List.of("5")));

            Questionario reidratado = Questionario.reconstituir(
                    base.titulo(), base.instrucoes(), base.atividade(), base.politicaDeIdentificacao(),
                    base.politicaDeEdicao(), base.janelaDeRespostas(), base.perguntas(), gravadas);

            assertEquals(gravadas, reidratado.submissoesParaPersistencia());
        }

        @Test
        @DisplayName("RN-15: o autor só sai pela visão de persistência, nunca por um getter público")
        void autorNaoEhPublico() {
            boolean algumMetodoPublicoDevolveAutor =
                    java.util.Arrays.stream(br.ueg.eventos.dominio.avaliacao.Avaliacao.class.getMethods())
                            .anyMatch(metodo -> metodo.getReturnType().equals(IdUsuario.class));

            assertFalse(
                    algumMetodoPublicoDevolveAutor,
                    "expor o autor publicamente permitiria a uma tela contornar apresentarAutor (RN-15)");
        }

        @Test
        @DisplayName("RN-17: questionário reidratado com submissão não aceita pergunta nova")
        void comSubmissaoNaoAceitaPerguntaNova() {
            Questionario base = questionarioComUmaPergunta();
            Questionario questionario = Questionario.reconstituir(
                    base.titulo(),
                    base.instrucoes(),
                    base.atividade(),
                    base.politicaDeIdentificacao(),
                    base.politicaDeEdicao(),
                    base.janelaDeRespostas(),
                    base.perguntas(),
                    List.of(new SubmissaoReconstituida(
                            PARTICIPANTE,
                            LocalDateTime.parse("2026-10-21T16:00:00"),
                            PoliticaDeIdentificacao.ANONIMA,
                            SituacaoDaAvaliacao.VALIDA,
                            List.of("4"))));

            assertFalse(questionario.podeSerAlterado());
        }
    }

    /** O mínimo de {@link AtividadeAvaliavel} que a reidratação precisa: identidade e título. */
    private static final class AtividadeMinima implements AtividadeAvaliavel {

        @Override
        public IdAtividade id() {
            return ATIVIDADE;
        }

        @Override
        public String titulo() {
            return "Arquitetura hexagonal na prática";
        }

        @Override
        public boolean estaInscrito(IdUsuario participanteId) {
            return true;
        }

        @Override
        public boolean temPresencaValidada(IdUsuario participanteId) {
            return true;
        }
    }
}
