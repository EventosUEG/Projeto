package br.ueg.eventos.infraestrutura.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import br.ueg.eventos.aplicacao.porta.AvaliacaoRepository;
import br.ueg.eventos.aplicacao.porta.Cenario;
import br.ueg.eventos.aplicacao.porta.HistoricoDeFrequenciaRepository;
import br.ueg.eventos.dominio.avaliacao.EscalaNumerica;
import br.ueg.eventos.dominio.avaliacao.JanelaDeRespostas;
import br.ueg.eventos.dominio.avaliacao.Opcao;
import br.ueg.eventos.dominio.avaliacao.PerguntaEscala;
import br.ueg.eventos.dominio.avaliacao.PerguntaEscolhaUnica;
import br.ueg.eventos.dominio.avaliacao.PerguntaTexto;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeEdicao;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeIdentificacao;
import br.ueg.eventos.dominio.avaliacao.Questionario;
import br.ueg.eventos.dominio.avaliacao.SituacaoDaAvaliacao;
import br.ueg.eventos.dominio.avaliacao.SubmissaoReconstituida;
import br.ueg.eventos.dominio.frequencia.ChaveDeFrequencia;
import br.ueg.eventos.dominio.frequencia.CheckInUnico;
import br.ueg.eventos.dominio.frequencia.HistoricoDeFrequencia;
import br.ueg.eventos.dominio.frequencia.RegistroDeFrequencia;
import br.ueg.eventos.dominio.frequencia.SituacaoDePresenca;
import br.ueg.eventos.dominio.frequencia.TipoDeMarcacao;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.NomeDePessoa;
import br.ueg.eventos.dominio.usuario.Perfil;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Tarefas B-3t e B-4t — frequência (Rebeca) e avaliação (Igor) contra o banco.
 *
 * <p>Os dois estão no mesmo arquivo porque compartilham o mesmo preparo: os dois precisam de um
 * evento com uma atividade e duas pessoas inscritas antes de qualquer coisa.</p>
 *
 * <p>Estes dois agregados são os mais difíceis de persistir do projeto — um é somente
 * acréscimo, o outro se espalha por quatro tabelas —, e é por isso que os testes aqui olham
 * menos o contrato comum e mais o que cada um tem de particular.</p>
 */
class FrequenciaEAvaliacaoJdbcTest {

    @BeforeEach
    void prepararBanco() {
        assumeTrue(BancoDeTeste.disponivel(), BancoDeTeste::motivoDaAusencia);
        BancoDeTeste.limpar();

        UsuarioJdbc usuarios = new UsuarioJdbc(BancoDeTeste.fonte());
        usuarios.guardar(Perfil.ORGANIZADOR.criar(
                Cenario.organizadorId(), new NomeDePessoa("Carlos Ferreira"), new Email("carlos@ueg.br")));
        usuarios.guardar(Cenario.participante(Cenario.participanteId(), Cenario.email()));
        usuarios.guardar(Cenario.participante(Cenario.outroParticipanteId(), Cenario.outroEmail()));

        new EventoJdbc(BancoDeTeste.fonte())
                .guardar(Cenario.evento(Cenario.eventoId(), Cenario.organizadorId()));
        AtividadeJdbc atividades = new AtividadeJdbc(BancoDeTeste.fonte());
        atividades.guardar(Cenario.atividade(Cenario.atividadeId(), Cenario.eventoId()));
        atividades.guardar(Cenario.atividade(Cenario.outraAtividadeId(), Cenario.eventoId()));
    }

    @Nested
    @DisplayName("Frequência — B-3t")
    class Frequencia {

        private HistoricoDeFrequenciaRepository repositorio() {
            return new HistoricoDeFrequenciaJdbc(BancoDeTeste.fonte());
        }

        private ChaveDeFrequencia chave() {
            return Cenario.chaveDeFrequencia();
        }

        @Test
        @DisplayName("histórico sem marcação existe e é recuperável — o inscrito que não deu check-in")
        void historicoVazioExiste() {
            HistoricoDeFrequenciaRepository repositorio = repositorio();
            repositorio.guardar(new HistoricoDeFrequencia(chave()));

            HistoricoDeFrequencia recuperado = repositorio.buscarPorId(chave()).orElseThrow();

            assertTrue(recuperado.registros().isEmpty());
            assertEquals(
                    SituacaoDePresenca.AUSENTE,
                    recuperado.calcularSituacao(new CheckInUnico()),
                    "sem esta linha, 'inscrito sem marcação' e 'não inscrito' seriam indistinguíveis");
        }

        @Test
        @DisplayName("RN-12: a correção manual é linha nova; a leitura original permanece")
        void correcaoNaoApagaALeituraOriginal() {
            HistoricoDeFrequenciaRepository repositorio = repositorio();
            HistoricoDeFrequencia historico = new HistoricoDeFrequencia(chave());
            historico.registrar(RegistroDeFrequencia.porQrCode(
                    Cenario.participanteId(),
                    Cenario.atividadeId(),
                    Instant.parse("2026-10-20T09:05:00Z"),
                    TipoDeMarcacao.CHECK_IN));
            repositorio.guardar(historico);

            historico.corrigir(
                    RegistroDeFrequencia.manual(
                            Cenario.participanteId(),
                            Cenario.atividadeId(),
                            Instant.parse("2026-10-20T10:40:00Z"),
                            TipoDeMarcacao.VALIDACAO_MANUAL,
                            Cenario.organizadorId(),
                            "Leitor indisponível"),
                    responsavel -> Cenario.organizadorId().equals(responsavel));
            repositorio.guardar(historico);

            List<RegistroDeFrequencia> gravados =
                    repositorio.buscarPorId(chave()).orElseThrow().registros();

            assertEquals(2, gravados.size());
            assertEquals(TipoDeMarcacao.CHECK_IN, gravados.get(0).tipo());
            assertEquals(TipoDeMarcacao.VALIDACAO_MANUAL, gravados.get(1).tipo());
            assertEquals(Cenario.organizadorId(), gravados.get(1).responsavelId());
            assertEquals("Leitor indisponível", gravados.get(1).motivo());
        }

        @Test
        @DisplayName("RNF-11: guardar o mesmo histórico duas vezes não duplica marcação")
        void gravarDuasVezesNaoDuplica() {
            HistoricoDeFrequenciaRepository repositorio = repositorio();
            HistoricoDeFrequencia historico = new HistoricoDeFrequencia(chave());
            historico.registrar(RegistroDeFrequencia.porQrCode(
                    Cenario.participanteId(),
                    Cenario.atividadeId(),
                    Instant.parse("2026-10-20T09:05:00Z"),
                    TipoDeMarcacao.CHECK_IN));

            repositorio.guardar(historico);
            repositorio.guardar(historico);

            assertEquals(1, repositorio.buscarPorId(chave()).orElseThrow().registros().size());
        }

        @Test
        @DisplayName("RF-23: o relatório reúne os históricos da atividade, e só dela")
        void listaDaAtividade() {
            HistoricoDeFrequenciaRepository repositorio = repositorio();
            repositorio.guardar(new HistoricoDeFrequencia(chave()));
            repositorio.guardar(new HistoricoDeFrequencia(
                    new ChaveDeFrequencia(Cenario.outroParticipanteId(), Cenario.atividadeId())));
            repositorio.guardar(new HistoricoDeFrequencia(
                    new ChaveDeFrequencia(Cenario.participanteId(), Cenario.outraAtividadeId())));

            assertEquals(2, repositorio.listarDaAtividade(Cenario.atividadeId()).size());
            assertEquals(1, repositorio.listarDaAtividade(Cenario.outraAtividadeId()).size());
            assertEquals(3, repositorio.listarTodos().size());
        }
    }

    @Nested
    @DisplayName("Avaliação — B-4t")
    class Avaliacao {

        private AvaliacaoRepository repositorio() {
            return new AvaliacaoJdbc(BancoDeTeste.fonte());
        }

        private Questionario questionarioCompleto(SituacaoDaAvaliacao situacao) {
            return Questionario.reconstituir(
                    "Avaliação do minicurso",
                    "Responda pensando na atividade.",
                    Cenario.questionario(Cenario.atividadeId()).atividade(),
                    PoliticaDeIdentificacao.ANONIMA,
                    PoliticaDeEdicao.SUBSTITUI_ANTERIOR,
                    new JanelaDeRespostas(
                            LocalDateTime.parse("2026-10-20T11:00:00"),
                            LocalDateTime.parse("2026-10-22T23:59:00")),
                    List.of(
                            new PerguntaEscala("Como você avalia?", true, new EscalaNumerica(1, 5)),
                            new PerguntaEscolhaUnica(
                                    "O ritmo foi adequado?",
                                    true,
                                    List.of(new Opcao("Rápido"), new Opcao("Adequado"), new Opcao("Lento"))),
                            new PerguntaTexto("O que melhorar?", false, 1000)),
                    List.of(new SubmissaoReconstituida(
                            Cenario.participanteId(),
                            LocalDateTime.parse("2026-10-21T16:00:00"),
                            PoliticaDeIdentificacao.ANONIMA,
                            situacao,
                            List.of("5", "Adequado", ""))));
        }

        @Test
        @DisplayName("os três tipos de pergunta voltam como as subclasses certas")
        void tresTiposDePergunta() {
            AvaliacaoRepository repositorio = repositorio();
            repositorio.guardar(questionarioCompleto(SituacaoDaAvaliacao.VALIDA));

            Questionario recuperado = repositorio.buscarPorId(Cenario.atividadeId()).orElseThrow();

            assertEquals(3, recuperado.perguntas().size());
            assertTrue(recuperado.perguntas().get(0) instanceof PerguntaEscala);
            assertTrue(recuperado.perguntas().get(1) instanceof PerguntaEscolhaUnica);
            assertTrue(recuperado.perguntas().get(2) instanceof PerguntaTexto);
            assertEquals(
                    3,
                    ((PerguntaEscolhaUnica) recuperado.perguntas().get(1)).opcoes().size(),
                    "as opções são coleção ordenada: elas têm tabela própria");
        }

        @Test
        @DisplayName("RN-15: a política vigente da submissão é a gravada, não a atual do questionário")
        void politicaVigenteEhCongelada() {
            AvaliacaoRepository repositorio = repositorio();
            repositorio.guardar(questionarioCompleto(SituacaoDaAvaliacao.VALIDA));

            Questionario recuperado = repositorio.buscarPorId(Cenario.atividadeId()).orElseThrow();

            assertEquals(
                    PoliticaDeIdentificacao.ANONIMA,
                    recuperado.submissoesParaPersistencia().get(0).politicaVigente());
            assertEquals(
                    "Anônimo",
                    recuperado.submissaoValidaDe(Cenario.participanteId()).orElseThrow().autorApresentavel());
        }

        @Test
        @DisplayName("RN-17: a submissão substituída permanece no histórico depois do banco")
        void substituidaPermanece() {
            AvaliacaoRepository repositorio = repositorio();
            repositorio.guardar(questionarioCompleto(SituacaoDaAvaliacao.SUBSTITUIDA));

            Questionario recuperado = repositorio.buscarPorId(Cenario.atividadeId()).orElseThrow();

            assertEquals(1, recuperado.historicoDeSubmissoes().size());
            assertTrue(recuperado.submissoesValidas().isEmpty());
            assertFalse(recuperado.submissaoValidaDe(Cenario.participanteId()).isPresent());
        }

        @Test
        @DisplayName("a resposta em branco de pergunta opcional volta como não preenchida")
        void respostaEmBrancoSobrevive() {
            AvaliacaoRepository repositorio = repositorio();
            repositorio.guardar(questionarioCompleto(SituacaoDaAvaliacao.VALIDA));

            var respostas =
                    repositorio.buscarPorId(Cenario.atividadeId()).orElseThrow()
                            .submissaoValidaDe(Cenario.participanteId()).orElseThrow().respostas();

            assertEquals("5", respostas.get(0).conteudo());
            assertFalse(respostas.get(2).preenchida());
        }

        @Test
        @DisplayName("RF-28: o relatório do evento recupera os questionários das atividades pedidas")
        void listaPorAtividades() {
            AvaliacaoRepository repositorio = repositorio();
            repositorio.guardar(questionarioCompleto(SituacaoDaAvaliacao.VALIDA));

            assertEquals(1, repositorio.listarPorAtividades(Set.of(Cenario.atividadeId())).size());
            assertTrue(repositorio.listarPorAtividades(Set.of(Cenario.outraAtividadeId())).isEmpty());
            assertTrue(repositorio.listarPorAtividades(Set.of()).isEmpty());
        }

        @Test
        @DisplayName("RN-14: regravar o mesmo questionário substitui, e não duplica pergunta nem submissão")
        void regravarNaoDuplica() {
            AvaliacaoRepository repositorio = repositorio();
            repositorio.guardar(questionarioCompleto(SituacaoDaAvaliacao.VALIDA));
            repositorio.guardar(questionarioCompleto(SituacaoDaAvaliacao.VALIDA));

            Questionario recuperado = repositorio.buscarPorId(Cenario.atividadeId()).orElseThrow();

            assertEquals(1, repositorio.listarTodos().size());
            assertEquals(3, recuperado.perguntas().size());
            assertEquals(1, recuperado.historicoDeSubmissoes().size());
        }
    }
}
