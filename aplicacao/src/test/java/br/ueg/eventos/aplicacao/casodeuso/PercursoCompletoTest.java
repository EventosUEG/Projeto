package br.ueg.eventos.aplicacao.casodeuso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.aplicacao.erro.AcessoNegado;
import br.ueg.eventos.aplicacao.erro.ConflitoDeDados;
import br.ueg.eventos.aplicacao.erro.RecursoNaoEncontrado;
import br.ueg.eventos.dominio.avaliacao.EscalaNumerica;
import br.ueg.eventos.dominio.avaliacao.JanelaDeRespostas;
import br.ueg.eventos.dominio.avaliacao.ParticipanteInelegivel;
import br.ueg.eventos.dominio.avaliacao.Pergunta;
import br.ueg.eventos.dominio.avaliacao.PerguntaEscala;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeEdicao;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeIdentificacao;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.evento.EventoInvalido;
import br.ueg.eventos.dominio.evento.ModalidadeDoEvento;
import br.ueg.eventos.dominio.frequencia.CriterioDePresenca;
import br.ueg.eventos.dominio.frequencia.SituacaoDePresenca;
import br.ueg.eventos.dominio.frequencia.TipoDeMarcacao;
import br.ueg.eventos.dominio.frequencia.TokenDeFrequencia;
import br.ueg.eventos.dominio.inscricao.CancelamentoInvalido;
import br.ueg.eventos.dominio.inscricao.SemVagaDisponivel;
import br.ueg.eventos.dominio.programacao.ConflitoDeHorario;
import br.ueg.eventos.dominio.programacao.FiltroDeProgramacao;
import br.ueg.eventos.dominio.programacao.PapelNaAtividade;
import br.ueg.eventos.dominio.usuario.Perfil;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * O percurso inteiro, do cadastro à avaliação — os cenários CA-01 a CA-06 em forma de teste.
 *
 * <h2>Por que um teste que atravessa tudo, se já há testes de unidade</h2>
 *
 * <p>Os testes do domínio provam que cada regra funciona isolada. Este prova outra coisa: que as
 * regras <b>se compõem</b>. Um conflito de horário detectado em {@code Atividade} só serve se o
 * caso de uso de inscrição de fato o consultar; uma presença calculada só serve se a avaliação
 * de fato a consultar. Essas ligações não aparecem em teste de unidade nenhum.</p>
 *
 * <p>É também o que a seção 10.2 chama de <i>integrado</i>: o fluxo passa por casos de uso,
 * portas e agregados reais. O que ele não usa é banco e HTTP — esses estão cobertos pelos testes
 * de {@code infraestrutura} e de {@code api}.</p>
 */
class PercursoCompletoTest {

    private Contexto contexto;
    private SessaoDeUsuario organizador;
    private SessaoDeUsuario ana;
    private SessaoDeUsuario bruno;
    private IdEvento evento;
    private IdAtividade minicurso;

    private static final ZonedDateTime INICIO =
            ZonedDateTime.parse("2026-10-20T09:00:00-03:00[America/Sao_Paulo]");
    private static final ZonedDateTime FIM =
            ZonedDateTime.parse("2026-10-20T11:00:00-03:00[America/Sao_Paulo]");

    /** Os dados de RF-04 que o percurso usa quando o conteúdo do evento não é o assunto. */
    private static GerenciarEvento.DadosDoEvento dadosDoEvento() {
        return new GerenciarEvento.DadosDoEvento(
                "Semana de Sistemas de Informação",
                "Minicursos, palestras e mesas da graduação.",
                INICIO,
                FIM,
                ModalidadeDoEvento.PRESENCIAL,
                "Campus Central",
                null,
                null);
    }

    @BeforeEach
    void prepararEvento() {
        contexto = new Contexto();

        organizador = contexto.cadastrarEEntrar(
                "Carlos Ferreira", "carlos@ueg.br", "senha-do-carlos", Perfil.ORGANIZADOR);
        ana = contexto.cadastrarEEntrar("Ana Souza", "ana@ueg.br", "senha-da-ana", Perfil.PARTICIPANTE);
        bruno = contexto.cadastrarEEntrar("Bruno Lima", "bruno@ueg.br", "senha-do-bruno", Perfil.PARTICIPANTE);

        evento = contexto.gerenciarEvento().criar(
                organizador,
                new GerenciarEvento.DadosDoEvento(
                        "Semana de Sistemas de Informação",
                        "Minicursos, palestras e mesas da graduação.",
                        ZonedDateTime.parse("2026-10-20T08:00:00-03:00[America/Sao_Paulo]"),
                        ZonedDateTime.parse("2026-10-22T18:00:00-03:00[America/Sao_Paulo]"),
                        ModalidadeDoEvento.PRESENCIAL,
                        "Campus Central",
                        null,
                        null));

        minicurso = contexto.gerenciarProgramacao().cadastrar(
                organizador,
                new GerenciarProgramacao.NovaAtividade(
                        evento,
                        "Arquitetura hexagonal na prática",
                        "Minicurso",
                        INICIO,
                        FIM,
                        "Laboratório 3",
                        "Engenharia de Software",
                        "Intermediário"));
    }

    @Nested
    @DisplayName("CA-01 — o organizador publica e o público consulta os mesmos dados")
    class Publicacao {

        @Test
        @DisplayName("RF-10: o evento em rascunho não aparece; publicado, aparece")
        void publicacaoTornaVisivel() {
            assertTrue(contexto.gerenciarEvento().catalogoPublico().isEmpty());

            contexto.gerenciarEvento().publicar(organizador, evento);

            assertEquals(1, contexto.gerenciarEvento().catalogoPublico().size());
        }

        @Test
        @DisplayName("RF-04: outro organizador não publica o evento alheio — quem recusa é o agregado")
        void outroOrganizadorNaoPublica() {
            SessaoDeUsuario intruso = contexto.cadastrarEEntrar(
                    "Outro Organizador", "outro@ueg.br", "senha-do-outro", Perfil.ORGANIZADOR);

            assertThrows(EventoInvalido.class, () -> contexto.gerenciarEvento().publicar(intruso, evento));
        }

        @Test
        @DisplayName("RNF-06: participante não gerencia evento")
        void participanteNaoGerencia() {
            assertThrows(
                    AcessoNegado.class,
                    () -> contexto.gerenciarEvento().criar(ana, dadosDoEvento()));
        }

        @Test
        @DisplayName("RF-11: a programação de evento não publicado não vaza para o público")
        void programacaoDeRascunhoNaoVaza() {
            assertThrows(
                    RecursoNaoEncontrado.class,
                    () -> contexto.gerenciarProgramacao().consultarPublica(evento, filtroVazio()));
        }

        @Test
        @DisplayName("RF-08 e RF-09: vincular pessoa e consultar com filtros combinados")
        void vinculoEFiltro() {
            contexto.gerenciarProgramacao()
                    .vincular(organizador, minicurso, ana.usuarioId(), PapelNaAtividade.PALESTRANTE);
            contexto.gerenciarEvento().publicar(organizador, evento);

            var achadas = contexto.gerenciarProgramacao().consultarPublica(
                    evento,
                    new FiltroDeProgramacao(
                            INICIO.toLocalDate(),
                            new br.ueg.eventos.dominio.programacao.Trilha("Engenharia de Software"),
                            new br.ueg.eventos.dominio.programacao.TipoDeAtividade("Minicurso"),
                            null,
                            null));

            assertEquals(1, achadas.size());
            assertEquals(1, achadas.get(0).vinculos().size());
        }

        @Test
        @DisplayName("RF-07: atividade que conflita no mesmo local e horário é recusada")
        void conflitoNaProgramacao() {
            assertThrows(
                    ConflitoDeHorario.class,
                    () -> contexto.gerenciarProgramacao().cadastrar(
                            organizador,
                            new GerenciarProgramacao.NovaAtividade(
                                    evento, "Outra coisa na mesma sala", "Palestra",
                                    INICIO, FIM, "Laboratório 3", "Dados", null)));
        }
    }

    @Nested
    @DisplayName("CA-02 e CA-03 — inscrição, vagas, agenda e conflito")
    class InscricaoEAgenda {

        @BeforeEach
        void publicar() {
            contexto.gerenciarEvento().publicar(organizador, evento);
        }

        @Test
        @DisplayName("RF-16 e RF-17: inscrever-se escolhendo atividade monta a agenda — decisão E-02")
        void inscricaoGeraAgenda() {
            contexto.realizarInscricao().executar(ana, evento, minicurso);

            var agenda = contexto.realizarInscricao().agendaPessoal(ana, evento);

            assertEquals(1, agenda.size());
            assertEquals(minicurso, agenda.get(0).id());
        }

        @Test
        @DisplayName("RN-06: a mesma pessoa não se inscreve duas vezes na mesma atividade")
        void inscricaoRepetida() {
            contexto.realizarInscricao().executar(ana, evento, minicurso);

            assertThrows(
                    ConflitoDeDados.class,
                    () -> contexto.realizarInscricao().executar(ana, evento, minicurso));
        }

        @Test
        @DisplayName("RF-13 e RF-14: a capacidade é da atividade, e a vaga excedente é recusada")
        void vagaAcaba() {
            contexto.gerenciarProgramacao().definirLimiteDeVagas(organizador, minicurso, 1);

            contexto.realizarInscricao().executar(ana, evento, minicurso);

            assertThrows(
                    SemVagaDisponivel.class,
                    () -> contexto.realizarInscricao().executar(bruno, evento, minicurso));
        }

        /**
         * Decisão E-03 — e a distinção que ela depende.
         *
         * <p>"Conflito" quer dizer duas coisas diferentes neste sistema, e confundi-las já
         * produziu um defeito aqui:</p>
         *
         * <ul>
         *   <li><b>Na programação</b> (RF-07): duas atividades conflitam se disputam o
         *       <i>mesmo local</i> em horários sobrepostos. Em locais diferentes elas
         *       coexistem — RN-03 permite explicitamente atividades simultâneas.</li>
         *   <li><b>Na agenda de uma pessoa</b> (RF-18): duas atividades conflitam se os
         *       <i>horários</i> se sobrepõem, <b>não importa o local</b>. Ninguém assiste a
         *       duas palestras ao mesmo tempo em salas diferentes.</li>
         * </ul>
         *
         * <p>A primeira versão deste caso de uso aplicava o critério da programação à agenda —
         * filtrava por {@code conflitaCom}, que compara local. O efeito era que a checagem
         * nunca disparava: um par no mesmo local e horário sequer consegue ser cadastrado, e um
         * par em locais diferentes passava batido. A decisão E-03 existia no papel e não no
         * código.</p>
         */
        @Test
        @DisplayName("E-03 e RF-18: duas atividades no mesmo horário são recusadas, mesmo em salas diferentes")
        void conflitoImpedeInscricao() {
            IdAtividade concorrente = contexto.gerenciarProgramacao().cadastrar(
                    organizador,
                    new GerenciarProgramacao.NovaAtividade(
                            evento, "Palestra simultânea", "Palestra",
                            INICIO, FIM, "Auditório", "Dados", null));

            contexto.realizarInscricao().executar(ana, evento, minicurso);

            assertThrows(
                    ConflitoDeHorario.class,
                    () -> contexto.realizarInscricao().executar(ana, evento, concorrente),
                    "salas diferentes, mesmo horário: a pessoa não pode estar nas duas");

            assertEquals(1, contexto.realizarInscricao().agendaPessoal(ana, evento).size());
        }

        @Test
        @DisplayName("RN-03: atividades em horários que não se sobrepõem convivem na agenda")
        void semSobreposicaoNaoHaConflito() {
            IdAtividade aTarde = contexto.gerenciarProgramacao().cadastrar(
                    organizador,
                    new GerenciarProgramacao.NovaAtividade(
                            evento, "Palestra da tarde", "Palestra",
                            java.time.ZonedDateTime.parse("2026-10-20T14:00:00-03:00[America/Sao_Paulo]"),
                            java.time.ZonedDateTime.parse("2026-10-20T16:00:00-03:00[America/Sao_Paulo]"),
                            "Auditório", "Dados", null));

            contexto.realizarInscricao().executar(ana, evento, minicurso);
            contexto.realizarInscricao().executar(ana, evento, aTarde);

            assertEquals(2, contexto.realizarInscricao().agendaPessoal(ana, evento).size());
        }

        @Test
        @DisplayName("RF-15: cancelar no prazo libera a vaga para a próxima pessoa")
        void cancelamentoLiberaVaga() {
            contexto.gerenciarProgramacao().definirLimiteDeVagas(organizador, minicurso, 1);
            var inscricaoDaAna = contexto.realizarInscricao().executar(ana, evento, minicurso);

            contexto.realizarInscricao().cancelar(ana, inscricaoDaAna);

            assertFalse(
                    contexto.inscricoes.existeConfirmadaNaAtividade(ana.usuarioId(), minicurso));
            contexto.realizarInscricao().executar(bruno, evento, minicurso);
            assertEquals(1, contexto.realizarInscricao().agendaPessoal(bruno, evento).size());
        }

        @Test
        @DisplayName("RF-15: depois que o evento começa, o cancelamento é recusado")
        void cancelamentoForaDoPrazo() {
            var inscricaoDaAna = contexto.realizarInscricao().executar(ana, evento, minicurso);

            contexto.avancarPara("2026-10-20T12:00:01Z"); // um segundo depois do início

            assertThrows(
                    CancelamentoInvalido.class,
                    () -> contexto.realizarInscricao().cancelar(ana, inscricaoDaAna),
                    "o prazo é o início do evento, e quem o aplica é o servidor");
        }

        @Test
        @DisplayName("RF-15: as inscrições do participante trazem o identificador para cancelar")
        void minhasInscricoesTrazemOIdentificador() {
            var inscricaoDaAna = contexto.realizarInscricao().executar(ana, evento, minicurso);

            var minhas = contexto.realizarInscricao().minhasInscricoes(ana, evento);

            assertEquals(1, minhas.size());
            assertEquals(inscricaoDaAna, minhas.get(0).id());
            assertEquals(
                    0,
                    contexto.realizarInscricao().minhasInscricoes(bruno, evento).size(),
                    "cada pessoa só enxerga as próprias");
        }

        @Test
        @DisplayName("a inscrição em atividade já abre o histórico de frequência vazio")
        void historicoNasceComAInscricao() {
            contexto.realizarInscricao().executar(ana, evento, minicurso);

            assertEquals(1, contexto.frequencias.listarDaAtividade(minicurso).size());
            assertTrue(contexto.frequencias.listarDaAtividade(minicurso).get(0).registros().isEmpty());
        }
    }

    @Nested
    @DisplayName("CA-04 e CA-05 — frequência por QR Code e correção manual")
    class Frequencia {

        @BeforeEach
        void inscrever() {
            contexto.gerenciarEvento().publicar(organizador, evento);
            contexto.realizarInscricao().executar(ana, evento, minicurso);
        }

        @Test
        @DisplayName("RF-20 e RF-21: o organizador gera o token e o participante marca presença")
        void checkInPorQrCode() {
            TokenDeFrequencia token =
                    contexto.gerenciarFrequencia().gerarToken(organizador, minicurso, Duration.ofMinutes(30));

            contexto.gerenciarFrequencia()
                    .registrarPorQrCode(ana, minicurso, token.valor(), TipoDeMarcacao.CHECK_IN);

            assertEquals(
                    SituacaoDePresenca.PRESENTE,
                    contexto.gerenciarFrequencia()
                            .situacaoPorParticipante(organizador, minicurso)
                            .get(ana.usuarioId()));
        }

        @Test
        @DisplayName("RF-20: token expirado não registra nada")
        void tokenExpirado() {
            TokenDeFrequencia token =
                    contexto.gerenciarFrequencia().gerarToken(organizador, minicurso, Duration.ofMinutes(5));

            contexto.avancarPara("2026-09-12T13:00:00Z");

            assertThrows(
                    br.ueg.eventos.dominio.frequencia.TokenExpirado.class,
                    () -> contexto.gerenciarFrequencia()
                            .registrarPorQrCode(ana, minicurso, token.valor(), TipoDeMarcacao.CHECK_IN));
        }

        @Test
        @DisplayName("quem não está inscrito não registra frequência, mesmo com o token na mão")
        void naoInscritoNaoRegistra() {
            TokenDeFrequencia token =
                    contexto.gerenciarFrequencia().gerarToken(organizador, minicurso, Duration.ofMinutes(30));

            assertThrows(
                    AcessoNegado.class,
                    () -> contexto.gerenciarFrequencia()
                            .registrarPorQrCode(bruno, minicurso, token.valor(), TipoDeMarcacao.CHECK_IN));
        }

        /**
         * RF-23: o prazo é o fim da atividade, e nada além dele.
         *
         * <h2>O que havia antes, e por que saiu</h2>
         *
         * <p>Existia uma tolerância fixa de 40 minutos depois do fim previsto: quem consultasse
         * até 14:40Z ainda via "não marcado", e só depois disso via "fora do prazo". O motivo
         * declarado era bom — sala que atrasa é o caso comum — e o efeito era só de rótulo.</p>
         *
         * <p>Saiu porque era uma <b>constante global num ponto onde a RN-09 exige configuração
         * por atividade</b>: <i>"cada atividade possui sua própria política de frequência"</i>.
         * Quarenta minutos valiam igual para prova, minicurso e mesa-redonda. Enquanto fosse só
         * rótulo, estava fora do alcance da regra; bastaria uma linha para passar a recusar
         * marcação, e nesse dia viraria política global de frequência — contra a RN-09.</p>
         *
         * <p>Sem ela, o prazo passa a vir inteiramente do dado que já é por atividade: o
         * {@code fim} do próprio horário. Não há mais nada a configurar, porque não há mais
         * constante.</p>
         */
        @Test
        @DisplayName("RF-23: fora do prazo é depois do fim da atividade, sem tolerância")
        void foraDoPrazoSegueOFimDaAtividade() {
            // O minicurso termina 20/10 as 11:00-03:00, que e 14:00Z.
            contexto.avancarPara("2026-10-20T13:59:00Z");
            assertFalse(
                    contexto.gerenciarFrequencia().minhaSituacao(ana, minicurso).foraDoPrazo(),
                    "enquanto a atividade não terminou, marcar ainda faz sentido");

            contexto.avancarPara("2026-10-20T14:01:00Z");
            assertTrue(
                    contexto.gerenciarFrequencia().minhaSituacao(ana, minicurso).foraDoPrazo(),
                    "um minuto depois do fim já é depois do fim — não há tolerância");
        }

        @Test
        @DisplayName("RF-19 e RF-23: com ENTRADA_E_SAIDA, a consulta diz o que já foi marcado")
        void marcacoesFeitasAparecem() {
            contexto.gerenciarProgramacao().definirCriterioDePresenca(
                    organizador, minicurso, CriterioDePresenca.ENTRADA_E_SAIDA);

            var token = contexto.gerenciarFrequencia()
                    .gerarToken(organizador, minicurso, Duration.ofMinutes(30));
            contexto.gerenciarFrequencia()
                    .registrarPorQrCode(ana, minicurso, token.valor(), TipoDeMarcacao.ENTRADA);

            var propria = contexto.gerenciarFrequencia().minhaSituacao(ana, minicurso);

            assertEquals(SituacaoDePresenca.PARCIAL, propria.situacao());
            assertTrue(propria.marcacoes().contains(TipoDeMarcacao.ENTRADA));
            assertFalse(
                    propria.marcacoes().contains(TipoDeMarcacao.SAIDA),
                    "é o que permite a tela dizer 'falta a saída' em vez de só 'parcial'");
        }

        @Test
        @DisplayName("RF-22 e RN-12: a correção manual preserva a leitura original e a autoria")
        void correcaoManualPreservaHistorico() {
            TokenDeFrequencia token =
                    contexto.gerenciarFrequencia().gerarToken(organizador, minicurso, Duration.ofMinutes(30));
            contexto.gerenciarFrequencia().registrarPorQrCode(ana, minicurso, token.valor(), TipoDeMarcacao.CHECK_IN);

            contexto.gerenciarFrequencia().corrigirManualmente(
                    organizador,
                    ana.usuarioId(),
                    minicurso,
                    TipoDeMarcacao.VALIDACAO_MANUAL,
                    "Confirmado na lista de sala");

            var registros = contexto.frequencias.listarDaAtividade(minicurso).get(0).registros();

            assertEquals(2, registros.size());
            assertEquals(TipoDeMarcacao.CHECK_IN, registros.get(0).tipo());
            assertEquals(organizador.usuarioId(), registros.get(1).responsavelId());
        }

        @Test
        @DisplayName("RNF-06: participante não corrige frequência de ninguém")
        void participanteNaoCorrige() {
            assertThrows(
                    AcessoNegado.class,
                    () -> contexto.gerenciarFrequencia().corrigirManualmente(
                            ana, ana.usuarioId(), minicurso, TipoDeMarcacao.VALIDACAO_MANUAL, "tentando"));
        }
    }

    @Nested
    @DisplayName("CA-06 — avaliação restrita a quem esteve presente")
    class Avaliacao {

        private final List<Pergunta> perguntas =
                List.of(new PerguntaEscala("Como você avalia?", true, new EscalaNumerica(1, 5)));

        @BeforeEach
        void prepararQuestionario() {
            contexto.gerenciarEvento().publicar(organizador, evento);
            contexto.realizarInscricao().executar(ana, evento, minicurso);
            contexto.realizarInscricao().executar(bruno, evento, minicurso);

            contexto.gerenciarAvaliacao().criarQuestionario(
                    organizador,
                    minicurso,
                    "Avaliação do minicurso",
                    "Responda pensando na atividade.",
                    PoliticaDeIdentificacao.ANONIMA,
                    PoliticaDeEdicao.SUBSTITUI_ANTERIOR,
                    new JanelaDeRespostas(
                            LocalDateTime.parse("2026-09-01T00:00:00"),
                            LocalDateTime.parse("2026-12-31T23:59:00")),
                    perguntas);
        }

        @Test
        @DisplayName("RF-26 e RN-13: quem tem presença validada responde")
        void presenteResponde() {
            darPresencaPara(ana);

            var submissao = contexto.gerenciarAvaliacao().responder(
                    ana, minicurso, List.of("5"));

            assertTrue(submissao.valida());
            assertEquals("Anônimo", submissao.autorApresentavel());
        }

        @Test
        @DisplayName("RN-13: quem está inscrito mas não compareceu é recusado, com o motivo")
        void ausenteNaoResponde() {
            ParticipanteInelegivel recusa = assertThrows(
                    ParticipanteInelegivel.class,
                    () -> contexto.gerenciarAvaliacao().responder(
                            bruno, minicurso, List.of("4")));

            assertFalse(recusa.getMessage().isBlank(), "RF-26 pede que o motivo seja apresentado");
        }

        @Test
        @DisplayName("RN-14 e RN-17: a segunda resposta substitui, e a primeira permanece no histórico")
        void segundaRespostaSubstitui() {
            darPresencaPara(ana);
            contexto.gerenciarAvaliacao()
                    .responder(ana, minicurso, List.of("3"));

            contexto.gerenciarAvaliacao()
                    .responder(ana, minicurso, List.of("5"));

            var questionario = contexto.gerenciarAvaliacao().consultar(minicurso);
            assertEquals(2, questionario.historicoDeSubmissoes().size());
            assertEquals(1, questionario.submissoesValidas().size());
        }

        @Test
        @DisplayName("RF-28: a consolidação resume as respostas válidas")
        void consolidacao() {
            darPresencaPara(ana);
            contexto.gerenciarAvaliacao()
                    .responder(ana, minicurso, List.of("5"));

            var consolidado = contexto.gerenciarAvaliacao().consolidar(organizador, minicurso);

            assertEquals(1, consolidado.totalDeSubmissoesValidas());
        }

        private void darPresencaPara(SessaoDeUsuario participante) {
            TokenDeFrequencia token =
                    contexto.gerenciarFrequencia().gerarToken(organizador, minicurso, Duration.ofMinutes(30));
            contexto.gerenciarFrequencia()
                    .registrarPorQrCode(participante, minicurso, token.valor(), TipoDeMarcacao.CHECK_IN);
        }
    }

    @Nested
    @DisplayName("CA-07 — relatórios e exportação")
    class RelatoriosECsv {

        @BeforeEach
        void inscrever() {
            contexto.gerenciarEvento().publicar(organizador, evento);
            contexto.realizarInscricao().executar(ana, evento, minicurso);
            contexto.realizarInscricao().executar(bruno, evento, minicurso);
        }

        @Test
        @DisplayName("RF-29: o relatório de inscritos traz nome, e-mail e atividade")
        void relatorioDeInscritos() {
            var relatorio = contexto.relatorios().inscritos(organizador, evento, minicurso);
            var linhas = relatorio.linhas();

            assertEquals(2, linhas.size());
            assertTrue(linhas.stream().anyMatch(linha -> linha.participante().equals("Ana Souza")));
            assertTrue(linhas.stream().allMatch(linha -> linha.atividade().contains("hexagonal")));
        }

        @Test
        @DisplayName("RF-29: a inscrição cancelada aparece, com a situação dela")
        void relatorioMostraCancelada() {
            // A Ana ja esta inscrita pelo preparo desta secao; cancelar a inscricao dela e o
            // que produz a linha CANCELADA que o relatorio precisa mostrar.
            var daAna = contexto.realizarInscricao().minhasInscricoes(ana, evento).get(0);
            contexto.realizarInscricao().cancelar(ana, daAna.id());

            var relatorio = contexto.relatorios().inscritos(organizador, evento, null);

            assertTrue(
                    relatorio.linhas().stream().anyMatch(linha -> "CANCELADA".equals(linha.situacao())),
                    "um relatório de inscritos que esconde cancelamentos torna a coluna "
                            + "'situação' decorativa — e RN-12 existe para essa rastreabilidade");
            assertEquals(
                    1,
                    relatorio.porSituacao().get("CANCELADA"),
                    "e a totalização precisa contá-la");
        }

        @Test
        @DisplayName("RF-29: e as totalizações básicas, que o critério nomeia")
        void relatorioDeInscritosTotaliza() {
            var relatorio = contexto.relatorios().inscritos(organizador, evento, minicurso);

            assertEquals(2, relatorio.total());
            assertEquals(2, relatorio.porSituacao().get("CONFIRMADA"));
            assertEquals(
                    0,
                    relatorio.porSituacao().get("CANCELADA"),
                    "situação sem ninguém aparece com zero: ausência de chave seria lida como "
                            + "'não sei', e o que se quer dizer é 'nenhuma'");
        }

        @Test
        @DisplayName("RF-30: o relatório de frequência usa o critério da atividade — RF-19")
        void relatorioDeFrequencia() {
            var linhas = contexto.relatorios().frequencia(organizador, minicurso);

            assertEquals(2, linhas.size());
            assertTrue(linhas.stream().allMatch(linha -> linha.situacao().equals("AUSENTE")));
        }

        @Test
        @DisplayName("RF-31: o CSV sai em UTF-8 com BOM, separador ; e campos escapados")
        void exportacaoCsv() {
            String csv = ExportadorCsv.montar(
                    List.of("Participante", "Atividade"),
                    List.of(List.of("Ana Souza", "Arquitetura; com ponto e vírgula")));

            assertTrue(csv.startsWith("﻿"), "sem BOM o Excel abre 'Avaliação' como 'AvaliaÃ§Ã£o'");
            assertTrue(csv.contains("Participante;Atividade"));
            assertTrue(
                    csv.contains("\"Arquitetura; com ponto e vírgula\""),
                    "sem aspas, o ponto e vírgula deslocaria as colunas seguintes");
        }

        @Test
        @DisplayName("RNF-06: participante não vê relatório")
        void participanteNaoVeRelatorio() {
            assertThrows(
                    AcessoNegado.class, () -> contexto.relatorios().inscritos(ana, evento, null));
        }
    }

    @Nested
    @DisplayName("RF-03 — o participante mantém os próprios dados")
    class DadosDoParticipante {

        @Test
        @DisplayName("atualiza nome e e-mail, e a sessão seguinte já enxerga o novo")
        void atualizaDados() {
            contexto.atualizarDados().executar(ana, "Ana Souza Lima", "ana.lima@ueg.br");

            var novaSessao = contexto.autenticarUsuario().executar("ana.lima@ueg.br", "senha-da-ana");
            assertEquals("Ana Souza Lima", novaSessao.nome());
        }

        @Test
        @DisplayName("RN-01: não é possível mudar para um e-mail que já é de outra conta")
        void emailDeOutraConta() {
            assertThrows(
                    ConflitoDeDados.class,
                    () -> contexto.atualizarDados().executar(ana, "Ana Souza", "bruno@ueg.br"));
        }

        @Test
        @DisplayName("mudar só o nome não falha por 'e-mail duplicado' contra a própria conta")
        void mudarSoONome() {
            contexto.atualizarDados().executar(ana, "Ana S. Souza", "ana@ueg.br");

            assertEquals(
                    "Ana S. Souza",
                    contexto.usuarios.buscarPorId(ana.usuarioId()).orElseThrow().nome().valor());
        }
    }

    private static FiltroDeProgramacao filtroVazio() {
        return new FiltroDeProgramacao(null, null, null, null, null);
    }
}
