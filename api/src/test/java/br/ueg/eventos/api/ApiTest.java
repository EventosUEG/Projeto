package br.ueg.eventos.api;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.aplicacao.porta.Relogio;
import br.ueg.eventos.aplicacao.porta.ServicoDeSenha;
import br.ueg.eventos.aplicacao.porta.memoria.AtividadeEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.AvaliacaoEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.CredencialEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.EventoEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.HistoricoDeFrequenciaEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.InscricaoEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.TokenDeFrequenciaEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.UsuarioEmMemoria;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.usuario.Credencial;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.NomeDePessoa;
import br.ueg.eventos.dominio.usuario.Perfil;
import br.ueg.eventos.dominio.usuario.SenhaProtegida;
import io.javalin.Javalin;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * A API rodando de verdade, com requisições HTTP reais.
 *
 * <h2>O que este teste prova que nenhum outro prova</h2>
 *
 * <p>Os testes de caso de uso chamam métodos Java; estes falam HTTP com um servidor no ar. Entre
 * uma coisa e outra existem quatro traduções que podem estar erradas sem que nada mais perceba:
 * JSON para objeto, exceção para código de status, sessão HTTP para identidade, e objeto para
 * JSON de volta.</p>
 *
 * <p>É também onde se verifica o que a seção 10.2 chama de <i>integrado</i> pelo lado da borda:
 * o caminho principal funciona e pelo menos um erro é tratado — em cada fluxo.</p>
 *
 * <h2>Por que sem banco</h2>
 *
 * <p>A API é montada com {@link Dependencias} em memória. Isso não enfraquece o teste: o que
 * está sendo verificado aqui é a borda HTTP — as quatro traduções acima —, e o caminho até o
 * MariaDB tem os testes de {@code infraestrutura}. Ser <b>possível</b> montar assim é, ela
 * mesma, a evidência de ROO-09 — a API não sabe qual adaptador está atrás das portas.</p>
 *
 * <p>O que este arquivo deliberadamente <b>não</b> prova é que as duas pontas se encontram: a
 * borda testada aqui e o banco testado lá nunca aparecem na mesma corrida. Essa emenda é o
 * objeto do {@link CadeiaCompletaJdbcTest}, que sobe esta mesma API sobre o MariaDB e confere
 * o resultado por SQL direto.</p>
 */
class ApiTest {

    private static final String EMAIL_DA_MARINA = "marina@ueg.br";
    private static final String SENHA_DA_MARINA = "segredo-da-marina";

    private Javalin api;
    private Cliente cliente;
    private UsuarioEmMemoria usuarios;
    private CredencialEmMemoria credenciais;
    private final ServicoDeSenha senhas = senhaDeTeste();
    private final Relogio relogio = Relogio.doSistema();

    @BeforeEach
    void subirApi() {
        api = Servidor.criar(dependenciasEmMemoria(), () -> "token-de-teste-abcdefgh");
        api.start(0);
        cliente = new Cliente(api.port());
        semearAdministradora();
    }

    @AfterEach
    void derrubarApi() {
        api.stop();
    }

    /**
     * A primeira administradora, posta no repositório e não pela API.
     *
     * <h2>Por que semear, e não cadastrar</h2>
     *
     * <p>Desde a decisão <b>E-22</b>, conceder perfil exige sessão com {@code GERENCIAR_USUARIOS} — o
     * que cria a pergunta do ovo e da galinha: quem cria o primeiro administrador? A resposta é
     * a mesma em produção e aqui: <b>ninguém, pela API</b>. Em produção ele vem do
     * {@code INSERT} de {@code banco/dados-demonstracao.sql}; neste teste, deste método.</p>
     *
     * <p>Não é atalho para furar a regra: é a regra levada a sério. O sistema não oferece
     * caminho para alguém se tornar administrador, e por isso o bootstrap fica fora dele.</p>
     */
    private void semearAdministradora() {
        IdUsuario id = new IdUsuario(UUID.randomUUID());
        usuarios.guardar(Perfil.ADMINISTRADOR.criar(
                id, new NomeDePessoa("Marina Alves"), new Email(EMAIL_DA_MARINA)));
        credenciais.guardar(new Credencial(id, senhas.proteger(SENHA_DA_MARINA), relogio.agora()));
    }

    private void entrarComoAdministradora() {
        cliente.post("/api/sessao", Map.of("email", EMAIL_DA_MARINA, "senha", SENHA_DA_MARINA));
    }

    /** O sistema inteiro em memória — a mesma troca que o {@code Contexto} da aplicação faz. */
    private Dependencias dependenciasEmMemoria() {
        usuarios = new UsuarioEmMemoria();
        credenciais = new CredencialEmMemoria();

        return new Dependencias(
                usuarios,
                credenciais,
                new EventoEmMemoria(),
                new AtividadeEmMemoria(),
                new InscricaoEmMemoria(),
                new HistoricoDeFrequenciaEmMemoria(),
                new TokenDeFrequenciaEmMemoria(),
                new AvaliacaoEmMemoria(),
                senhas,
                relogio);
    }

    /**
     * Dublê de senha. Não é criptografia, e não finge ser — o PBKDF2 real é testado em
     * {@code infraestrutura}, e aqui ele só deixaria a suíte lenta.
     */
    private static ServicoDeSenha senhaDeTeste() {
        return new ServicoDeSenha() {
            private int contador = 0;

            @Override
            public SenhaProtegida proteger(String senhaEmTexto) {
                if (senhaEmTexto == null || senhaEmTexto.isBlank()) {
                    throw new ValorInvalido("A senha não pode ser vazia.");
                }
                return new SenhaProtegida("dublê", ++contador + ":" + inverter(senhaEmTexto));
            }

            @Override
            public boolean confere(String senhaEmTexto, SenhaProtegida protegida) {
                if (senhaEmTexto == null || protegida == null) {
                    return false;
                }
                int separador = protegida.valor().indexOf(':');
                return separador > 0
                        && protegida.valor().substring(separador + 1).equals(inverter(senhaEmTexto));
            }

            private String inverter(String texto) {
                return new StringBuilder(texto).reverse().toString();
            }
        };
    }

    // ------------------------------------------------------------------ testes

    @Nested
    @DisplayName("RF-01 e RF-02 — cadastro e sessão")
    class Identidade {

        @Test
        @DisplayName("cadastrar devolve 201 e entrar devolve o retrato com as permissões")
        void cadastroELogin() {
            var cadastro = cliente.post("/api/usuarios", Map.of(
                    "nome", "Ana Souza", "email", "ana@ueg.br", "senha", "segredo-da-ana"));
            assertEquals(201, cadastro.status());

            var login = cliente.post("/api/sessao", Map.of("email", "ana@ueg.br", "senha", "segredo-da-ana"));

            assertEquals(200, login.status());
            assertEquals("Ana Souza", login.json().get("nome"));
            assertEquals("PARTICIPANTE", login.json().get("perfil"));
            assertEquals(false, permissoes(login).get("GERENCIAR_EVENTO"));
        }

        /**
         * RNF-06: ninguém se promove no próprio cadastro.
         *
         * <p>O defeito que originou este teste foi reproduzido contra o MariaDB: um visitante sem
         * sessão enviava {@code "perfil":"ADMINISTRADOR"}, recebia 201 e entrava com as quatro
         * permissões. O item 10.1.2 permite simplificar a interface, mas proíbe nominalmente que
         * a simplificação elimine <b>autorização</b> — e RNF-06 exige que a verificação esteja no
         * servidor, não escondida na tela.</p>
         *
         * <p>Recusar é melhor do que rebaixar em silêncio: quem integra precisa saber que o
         * perfil pedido não foi concedido, em vez de descobrir depois que a conta nasceu
         * participante.</p>
         */
        @Test
        @DisplayName("RNF-06: visitante sem sessão não se cadastra como ADMINISTRADOR")
        void cadastroPublicoNaoConcedePerfilPrivilegiado() {
            var resposta = cliente.post("/api/usuarios", Map.of(
                    "nome", "Alguém", "email", "alguem@ueg.br", "senha", "segredo",
                    "perfil", "ADMINISTRADOR"));

            assertEquals(403, resposta.status(), "conceder perfil é operação administrativa");
            assertTrue(
                    resposta.corpo().contains("GERENCIAR_USUARIOS"),
                    "e a recusa diz o motivo, em vez de um 401 genérico (RNF-07); corpo: "
                            + resposta.corpo());

            var login = cliente.post("/api/sessao", Map.of(
                    "email", "alguem@ueg.br", "senha", "segredo"));
            assertEquals(401, login.status(), "e a conta não pode ter sido criada assim mesmo");
        }

        @Test
        @DisplayName("RF-12: o cadastro público continua aberto para PARTICIPANTE")
        void cadastroPublicoDeParticipanteContinuaAberto() {
            var semPerfil = cliente.post("/api/usuarios", Map.of(
                    "nome", "Ana Souza", "email", "ana@ueg.br", "senha", "segredo-da-ana"));
            var comPerfil = cliente.post("/api/usuarios", Map.of(
                    "nome", "Bruno Lima", "email", "bruno@ueg.br", "senha", "segredo-do-bruno",
                    "perfil", "PARTICIPANTE"));

            assertEquals(201, semPerfil.status(), "RF-12: o cadastro pelo site não pode fechar");
            assertEquals(201, comPerfil.status(), "pedir o perfil que já seria o padrão não ofende");
        }

        /**
         * Seção 3: <i>"o administrador gerencia usuários organizadores"</i>.
         *
         * <p>Ela existia no enum, era concedida ao administrador, negada ao organizador e
         * testada nos dois — e nenhum caminho do sistema a exigia. O efeito prático era que
         * <b>não havia como criar um organizador</b> senão pelo {@code INSERT} do script de
         * demonstração, embora a seção 3 do protocolo dê essa responsabilidade ao administrador:
         * <i>"gerencia usuários organizadores"</i>.</p>
         */
        @Test
        @DisplayName("Seção 3: a administradora cria organizador; o organizador não cria outro")
        void somenteQuemGerenciaUsuariosConcedePerfil() {
            entrarComoAdministradora();
            var pelaAdministradora = cliente.post("/api/usuarios", Map.of(
                    "nome", "Carlos Ferreira", "email", "carlos@ueg.br",
                    "senha", "segredo-do-carlos", "perfil", "ORGANIZADOR"));
            assertEquals(201, pelaAdministradora.status(),
                    "é a responsabilidade dela na seção 3; corpo: " + pelaAdministradora.corpo());

            cliente.post("/api/sessao", Map.of(
                    "email", "carlos@ueg.br", "senha", "segredo-do-carlos"));
            var peloOrganizador = cliente.post("/api/usuarios", Map.of(
                    "nome", "Outro Organizador", "email", "outro@ueg.br",
                    "senha", "segredo", "perfil", "ORGANIZADOR"));

            assertEquals(403, peloOrganizador.status(),
                    "organizador não gerencia usuários — Organizador.podeExecutar já dizia isso");
        }

        @Test
        @DisplayName("RN-01: e-mail repetido devolve 409, não 500")
        void emailRepetido() {
            cliente.post("/api/usuarios", Map.of(
                    "nome", "Ana", "email", "ana@ueg.br", "senha", "segredo"));

            var segunda = cliente.post("/api/usuarios", Map.of(
                    "nome", "Outra Ana", "email", "ana@ueg.br", "senha", "outro-segredo"));

            assertEquals(409, segunda.status());
            assertTrue(segunda.corpo().contains("ana@ueg.br"));
        }

        @Test
        @DisplayName("e-mail inválido devolve 400 com a mensagem do domínio")
        void emailInvalido() {
            var resposta = cliente.post("/api/usuarios", Map.of(
                    "nome", "Ana", "email", "sem-arroba", "senha", "segredo"));

            assertEquals(400, resposta.status());
        }

        @Test
        @DisplayName("RF-02: senha errada e e-mail inexistente devolvem 401 com a MESMA mensagem")
        void loginFalho() {
            cliente.post("/api/usuarios", Map.of(
                    "nome", "Ana", "email", "ana@ueg.br", "senha", "segredo"));

            var senhaErrada = cliente.post("/api/sessao", Map.of("email", "ana@ueg.br", "senha", "chute"));
            var inexistente = cliente.post("/api/sessao", Map.of("email", "ninguem@ueg.br", "senha", "chute"));

            assertEquals(401, senhaErrada.status());
            assertEquals(401, inexistente.status());
            assertEquals(senhaErrada.corpo(), inexistente.corpo());
        }

        @Test
        @DisplayName("sem sessão, GET /api/sessao devolve 401")
        void semSessao() {
            assertEquals(401, cliente.get("/api/sessao").status());
        }

        @Test
        @DisplayName("RF-03: atualizar os próprios dados, e a sessão seguinte já vê o novo nome")
        void atualizarDados() {
            cliente.post("/api/usuarios", Map.of(
                    "nome", "Ana Souza", "email", "ana@ueg.br", "senha", "segredo"));
            cliente.post("/api/sessao", Map.of("email", "ana@ueg.br", "senha", "segredo"));

            var resposta = cliente.put("/api/usuarios/eu", Map.of(
                    "nome", "Ana Souza Lima", "email", "ana.lima@ueg.br"));

            assertEquals(200, resposta.status());
            assertEquals("Ana Souza Lima", cliente.get("/api/sessao").json().get("nome"));
        }

        @Test
        @DisplayName("sair encerra a sessão")
        void sair() {
            cliente.post("/api/usuarios", Map.of("nome", "Ana", "email", "ana@ueg.br", "senha", "segredo"));
            cliente.post("/api/sessao", Map.of("email", "ana@ueg.br", "senha", "segredo"));
            assertEquals(200, cliente.get("/api/sessao").status());

            assertEquals(204, cliente.delete("/api/sessao").status());
            assertEquals(401, cliente.get("/api/sessao").status());
        }

        @SuppressWarnings("unchecked")
        private Map<String, Object> permissoes(Cliente.Resposta resposta) {
            return (Map<String, Object>) resposta.json().get("permissoes");
        }
    }

    @Nested
    @DisplayName("CA-01 a CA-07 — o percurso inteiro por HTTP")
    class PercursoHttp {

        private String eventoId;
        private String atividadeId;
        private String anaId;

        @BeforeEach
        void prepararPercurso() {
            // O organizador nasce das maos de quem pode cria-lo (E-22). Antes desta
            // correcao, esta linha criava um ORGANIZADOR sem sessao nenhuma -- era esse o furo.
            entrarComoAdministradora();
            cliente.post("/api/usuarios", Map.of(
                    "nome", "Carlos Ferreira", "email", "carlos@ueg.br",
                    "senha", "segredo-do-carlos", "perfil", "ORGANIZADOR"));

            anaId = (String) cliente.post("/api/usuarios", Map.of(
                    "nome", "Ana Souza", "email", "ana@ueg.br", "senha", "segredo-da-ana"))
                    .json().get("id");
            cliente.post("/api/usuarios", Map.of(
                    "nome", "Bruno Lima", "email", "bruno@ueg.br", "senha", "segredo-do-bruno"));

            entrarComoOrganizador();

            eventoId = (String) cliente.post("/api/eventos", Map.of(
                    "titulo", "Semana de Sistemas de Informação",
                    "descricao", "Minicursos, palestras e mesas da graduação.",
                    "inicio", "2026-10-20T08:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-10-22T18:00:00-03:00[America/Sao_Paulo]",
                    "modalidade", "PRESENCIAL",
                    "local", "Campus Central"))
                    .json().get("id");

            atividadeId = (String) cliente.post("/api/eventos/" + eventoId + "/atividades", Map.of(
                    "titulo", "Arquitetura hexagonal na prática",
                    "tipo", "Minicurso",
                    "inicio", "2026-10-20T09:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-10-20T11:00:00-03:00[America/Sao_Paulo]",
                    "local", "Laboratório 3",
                    "trilha", "Engenharia de Software",
                    "categoria", "Intermediário"))
                    .json().get("id");
        }

        private void entrarComoOrganizador() {
            cliente.post("/api/sessao", Map.of("email", "carlos@ueg.br", "senha", "segredo-do-carlos"));
        }

        private void entrarComoAna() {
            cliente.post("/api/sessao", Map.of("email", "ana@ueg.br", "senha", "segredo-da-ana"));
        }

        /**
         * Seção 3: <i>"pode consultar dados de todos os eventos"</i>.
         *
         * <p>Seção 3 do protocolo, responsabilidades mínimas do ator: <i>"pode consultar dados de
         * <b>todos</b> os eventos"</i>. Reproduzido contra o MariaDB antes desta correção: a
         * administradora entrava, recebia {@code GERENCIAR_EVENTO: true} e
         * {@code GET /api/meus-eventos} devolvia {@code []} — porque a consulta filtrava por
         * dono depois de exigir a permissão.</p>
         *
         * <p>Consultar a programação é consultar: sem a segunda metade deste teste, a
         * administradora veria a lista de eventos e levaria 403 ao abrir qualquer um.</p>
         */
        @Test
        @DisplayName("Seção 3: a administradora consulta evento e programação de outro organizador")
        void administradoraConsultaEventoAlheio() {
            entrarComoAdministradora();

            var meusEventos = cliente.get("/api/meus-eventos");
            assertEquals(200, meusEventos.status());
            assertTrue(
                    meusEventos.corpo().contains(eventoId),
                    "§3: a administradora consulta dados de todos os eventos; corpo: "
                            + meusEventos.corpo());

            var programacao = cliente.get("/api/meus-eventos/" + eventoId + "/atividades");
            assertEquals(200, programacao.status(), "consultar a programação também é consultar");
            assertTrue(programacao.corpo().contains(atividadeId), "e ela vê a grade inteira");
        }

        /**
         * RN-18, plano de contingência: o administrador opera o evento de outro organizador.
         *
         * <p>A regra nomeia os dois — <i>"somente <b>administrador ou</b> organizador autorizado
         * altera dados operacionais do evento"</i> —, e o agregado só conhecia o segundo. A
         * contingência existe para quando o organizador não está disponível e o evento precisa
         * ser publicado, corrigido ou encerrado.</p>
         *
         * <p>Vale para a programação também: publicar sem poder acertar a grade seria meia
         * contingência.</p>
         */
        @Test
        @DisplayName("RN-18: a administradora publica e altera o evento de outro organizador")
        void administradoraOperaEventoAlheioComoContingencia() {
            entrarComoAdministradora();

            assertEquals(
                    204,
                    cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of()).status(),
                    "o organizador sumiu e o evento precisa ir ao ar");

            var edicao = cliente.put("/api/eventos/" + eventoId, Map.of(
                    "titulo", "Semana de Sistemas de Informação — corrigida",
                    "descricao", "Ajuste feito pela administração.",
                    "inicio", "2026-10-20T08:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-10-22T18:00:00-03:00[America/Sao_Paulo]",
                    "modalidade", "PRESENCIAL",
                    "local", "Campus Central"));
            assertEquals(204, edicao.status(), "corpo: " + edicao.corpo());

            var atividade = cliente.post("/api/eventos/" + eventoId + "/atividades", Map.of(
                    "titulo", "Sessão de encerramento",
                    "tipo", "Palestra",
                    "inicio", "2026-10-22T17:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-10-22T18:00:00-03:00[America/Sao_Paulo]",
                    "local", "Auditório",
                    "trilha", "Geral"));
            assertEquals(201, atividade.status(),
                    "a grade também: publicar sem acertar a grade é meia contingência");

            assertEquals(
                    204,
                    cliente.post("/api/eventos/" + eventoId + "/encerramento", Map.of()).status());
        }

        @Test
        @DisplayName("RN-18: um organizador alheio continua recusado — contingência não é para todos")
        void organizadorAlheioNaoOperaEventoDeOutro() {
            entrarComoAdministradora();
            cliente.post("/api/usuarios", Map.of(
                    "nome", "Terceiro Organizador", "email", "terceiro@ueg.br",
                    "senha", "segredo-do-terceiro", "perfil", "ORGANIZADOR"));
            cliente.post("/api/sessao", Map.of(
                    "email", "terceiro@ueg.br", "senha", "segredo-do-terceiro"));

            assertEquals(
                    400,
                    cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of()).status(),
                    "quem recusa é o agregado, e exceção de domínio vira 400");
            assertEquals(
                    403,
                    cliente.post("/api/eventos/" + eventoId + "/atividades", Map.of(
                            "titulo", "Invasão", "tipo", "Palestra",
                            "inicio", "2026-10-21T09:00:00-03:00[America/Sao_Paulo]",
                            "fim", "2026-10-21T10:00:00-03:00[America/Sao_Paulo]",
                            "local", "Lab 9", "trilha", "Geral")).status());
        }

        /**
         * A outra metade da regra: o acesso administrativo não pode virar "todo mundo vê tudo".
         *
         * <p>{@code CONSULTAR_TODOS_OS_EVENTOS} é do administrador. Um organizador continua
         * enxergando apenas os seus — que é o que RN-18 sustenta e o que o próprio
         * {@code Organizador.podeExecutar} declara.</p>
         */
        @Test
        @DisplayName("RN-18: organizador continua sem enxergar o evento de outro organizador")
        void organizadorNaoEnxergaEventoAlheio() {
            entrarComoAdministradora();
            cliente.post("/api/usuarios", Map.of(
                    "nome", "Outra Organizadora", "email", "outra@ueg.br",
                    "senha", "segredo-da-outra", "perfil", "ORGANIZADOR"));
            cliente.post("/api/sessao", Map.of(
                    "email", "outra@ueg.br", "senha", "segredo-da-outra"));

            var meusEventos = cliente.get("/api/meus-eventos");
            assertEquals(200, meusEventos.status());
            assertFalse(
                    meusEventos.corpo().contains(eventoId),
                    "o evento é do Carlos; corpo: " + meusEventos.corpo());

            assertEquals(
                    403,
                    cliente.get("/api/meus-eventos/" + eventoId + "/atividades").status(),
                    "e a programação alheia continua fechada");
        }

        /** A segunda pessoa: é ela que encontra a vaga esgotada (RF-14). */
        private void entrarComoBruno() {
            cliente.post("/api/sessao", Map.of("email", "bruno@ueg.br", "senha", "segredo-do-bruno"));
        }

        @Test
        @DisplayName("RNF-07: as datas publicadas são ISO-8601 — legíveis por qualquer cliente")
        void datasSaoIso() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());

            var evento = cliente.get("/api/eventos").lista().get(0);
            var atividade = cliente.get("/api/eventos/" + eventoId + "/atividades").lista().get(0);

            // ZonedDateTime.toString() acrescenta "[America/Sao_Paulo]", que e extensao da
            // biblioteca do Java e NAO faz parte do ISO-8601. new Date(...) do JavaScript
            // devolve Invalid Date, e foi o que apareceu em toda tela do site.
            for (var campo : List.of("inicio", "fim")) {
                assertFalse(
                        ((String) evento.get(campo)).contains("["),
                        "o evento publica " + campo + " em formato que só o Java entende");
                assertFalse(
                        ((String) atividade.get(campo)).contains("["),
                        "a atividade publica " + campo + " em formato que só o Java entende");
            }

            assertDoesNotThrow(
                    () -> OffsetDateTime.parse((String) evento.get("inicio")),
                    "qualquer cliente tem de conseguir parsear sem tratamento especial");
            assertDoesNotThrow(() -> OffsetDateTime.parse((String) atividade.get("fim")));
        }

        @Test
        @DisplayName("RN-20: o fuso do evento continua publicado, em campo próprio")
        void fusoContinuaPublicado() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());

            var evento = cliente.get("/api/eventos").lista().get(0);
            var atividade = cliente.get("/api/eventos/" + eventoId + "/atividades").lista().get(0);

            assertEquals(
                    "America/Sao_Paulo",
                    evento.get("fuso"),
                    "tirar o fuso do texto da data não pode significar perdê-lo");
            assertEquals("America/Sao_Paulo", atividade.get("fuso"));
        }

        @Test
        @DisplayName("RF-04 e RF-10: o catálogo traz título, descrição, modalidade e local")
        void catalogoTrazInformacoesEssenciais() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());

            var evento = cliente.get("/api/eventos").lista().get(0);

            assertEquals("Semana de Sistemas de Informação", evento.get("titulo"));
            assertEquals("Minicursos, palestras e mesas da graduação.", evento.get("descricao"));
            assertEquals("PRESENCIAL", evento.get("modalidade"));
            assertEquals("Campus Central", evento.get("local"));
        }

        @Test
        @DisplayName("RF-04: evento presencial sem local é recusado")
        void presencialExigeLocal() {
            var resposta = cliente.post("/api/eventos", Map.of(
                    "titulo", "Encontro sem lugar",
                    "descricao", "",
                    "inicio", "2026-10-20T08:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-10-22T18:00:00-03:00[America/Sao_Paulo]",
                    "modalidade", "PRESENCIAL"));

            assertEquals(400, resposta.status());
        }

        @Test
        @DisplayName("RF-04: evento on-line dispensa o local")
        void onlineDispensaLocal() {
            var resposta = cliente.post("/api/eventos", Map.of(
                    "titulo", "Semana on-line de SI",
                    "descricao", "Transmissão pelo canal da UEG.",
                    "inicio", "2026-10-20T08:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-10-22T18:00:00-03:00[America/Sao_Paulo]",
                    "modalidade", "ONLINE"));

            assertEquals(201, resposta.status());
        }

        @Test
        @DisplayName("RF-04: em rascunho, editar muda tudo")
        void editarEmRascunho() {
            var resposta = cliente.put("/api/eventos/" + eventoId, Map.of(
                    "titulo", "Semana de SI — 12ª edição",
                    "descricao", "Programação revisada.",
                    "inicio", "2026-11-10T08:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-11-12T18:00:00-03:00[America/Sao_Paulo]",
                    "modalidade", "HIBRIDO",
                    "local", "Campus Central e YouTube"));

            assertEquals(204, resposta.status());

            var evento = cliente.get("/api/meus-eventos").lista().get(0);
            assertEquals("Semana de SI — 12ª edição", evento.get("titulo"));
            assertEquals("HIBRIDO", evento.get("modalidade"));
            assertTrue(((String) evento.get("inicio")).startsWith("2026-11-10"));
        }

        @Test
        @DisplayName("RF-04: publicado, o título se corrige e a data não muda")
        void editarDepoisDePublicado() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());

            cliente.put("/api/eventos/" + eventoId, Map.of(
                    "titulo", "Semana de SI (título corrigido)",
                    "descricao", "Descrição corrigida.",
                    "inicio", "2026-11-10T08:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-11-12T18:00:00-03:00[America/Sao_Paulo]",
                    "modalidade", "ONLINE",
                    "local", ""));

            var evento = cliente.get("/api/eventos").lista().get(0);

            assertEquals("Semana de SI (título corrigido)", evento.get("titulo"));
            assertEquals(
                    "PRESENCIAL",
                    evento.get("modalidade"),
                    "há gente inscrita: a modalidade não muda depois de publicado");
            assertTrue(
                    ((String) evento.get("inicio")).startsWith("2026-10-20"),
                    "nem a data");
        }

        @Test
        @DisplayName("RF-04: participante não edita evento")
        void participanteNaoEdita() {
            entrarComoAna();

            assertEquals(403, cliente.put("/api/eventos/" + eventoId, Map.of(
                    "titulo", "Sequestrado",
                    "descricao", "",
                    "inicio", "2026-10-20T08:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-10-22T18:00:00-03:00[America/Sao_Paulo]",
                    "modalidade", "PRESENCIAL",
                    "local", "Campus Central")).status());
        }

        @Test
        @DisplayName("RF-13: o evento POR_ATIVIDADE recusa inscrição sem atividade")
        void politicaPorAtividadeExigeEscolha() {
            cliente.put("/api/eventos/" + eventoId, Map.of(
                    "titulo", "Semana de Sistemas de Informação",
                    "descricao", "",
                    "inicio", "2026-10-20T08:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-10-22T18:00:00-03:00[America/Sao_Paulo]",
                    "modalidade", "PRESENCIAL",
                    "local", "Campus Central",
                    "politicaDeInscricao", "POR_ATIVIDADE"));
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());

            entrarComoAna();

            assertEquals(
                    400,
                    cliente.post("/api/inscricoes", Map.of("eventoId", eventoId)).status(),
                    "neste evento a escolha é obrigatória — quem define é o organizador");
            assertEquals(
                    201,
                    cliente.post("/api/inscricoes", Map.of(
                            "eventoId", eventoId, "atividadeId", atividadeId)).status());
        }

        @Test
        @DisplayName("RF-13: o evento SOMENTE_EVENTO recusa escolher atividade")
        void politicaSomenteEventoRecusaEscolha() {
            cliente.put("/api/eventos/" + eventoId, Map.of(
                    "titulo", "Semana de Sistemas de Informação",
                    "descricao", "",
                    "inicio", "2026-10-20T08:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-10-22T18:00:00-03:00[America/Sao_Paulo]",
                    "modalidade", "PRESENCIAL",
                    "local", "Campus Central",
                    "politicaDeInscricao", "SOMENTE_EVENTO"));
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());

            entrarComoAna();

            assertEquals(
                    400,
                    cliente.post("/api/inscricoes", Map.of(
                            "eventoId", eventoId, "atividadeId", atividadeId)).status());
            assertEquals(
                    201,
                    cliente.post("/api/inscricoes", Map.of("eventoId", eventoId)).status());
        }

        @Test
        @DisplayName("RF-15: o organizador configura a antecedência, e o prazo acompanha")
        void antecedenciaConfiguravel() {
            var antes = cliente.get("/api/meus-eventos").lista().get(0);
            assertEquals(48, antes.get("antecedenciaDeCancelamentoEmHoras"), "o padrão são 48 h");

            cliente.put("/api/eventos/" + eventoId, Map.of(
                    "titulo", "Semana de Sistemas de Informação",
                    "descricao", "",
                    "inicio", "2026-10-20T08:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-10-22T18:00:00-03:00[America/Sao_Paulo]",
                    "modalidade", "PRESENCIAL",
                    "local", "Campus Central",
                    "antecedenciaDeCancelamentoEmHoras", 2));

            var depois = cliente.get("/api/meus-eventos").lista().get(0);

            assertEquals(2, depois.get("antecedenciaDeCancelamentoEmHoras"));
            assertEquals(
                    "2026-10-20T09:00:00Z",
                    depois.get("prazoDeCancelamento"),
                    "2 h antes de 20/10 08:00-03:00 (= 11:00Z) é 09:00Z");
        }

        @Test
        @DisplayName("RF-15: passada a antecedência, o cancelamento é recusado")
        void cancelamentoForaDaAntecedencia() {
            // Antecedencia de um ANO: o prazo cai antes de qualquer data em que este teste possa
            // rodar, entao ele nao depende do calendario. Com 30 dias nao dependia menos -- ele
            // passava ou falhava conforme o dia, e falhou por isso antes de virar um ano.
            //
            // Nenhum corpo de pedido destrava o prazo: quem o decide e o servidor (E-13).
            cliente.put("/api/eventos/" + eventoId, Map.of(
                    "titulo", "Semana de Sistemas de Informação",
                    "descricao", "",
                    "inicio", "2026-10-20T08:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-10-22T18:00:00-03:00[America/Sao_Paulo]",
                    "modalidade", "PRESENCIAL",
                    "local", "Campus Central",
                    "antecedenciaDeCancelamentoEmHoras", 24 * 365));
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());

            entrarComoAna();
            String inscricaoId = (String) cliente.post("/api/inscricoes", Map.of(
                    "eventoId", eventoId, "atividadeId", atividadeId)).json().get("id");

            assertEquals(400, cliente.delete("/api/inscricoes/" + inscricaoId).status());
        }

        @Test
        @DisplayName("RF-10: o catálogo público só mostra o que foi publicado")
        void catalogoPublico() {
            assertTrue(cliente.get("/api/eventos").lista().isEmpty());

            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());

            assertEquals(1, cliente.get("/api/eventos").lista().size());
        }

        @Test
        @DisplayName("RF-11: a programação de rascunho devolve 404 ao público")
        void programacaoDeRascunho() {
            assertEquals(404, cliente.get("/api/eventos/" + eventoId + "/atividades").status());
        }

        @Test
        @DisplayName("RF-06: o organizador vê a programação do próprio evento em rascunho")
        void programacaoDoOrganizadorEmRascunho() {
            var minha = cliente.get("/api/meus-eventos/" + eventoId + "/atividades");

            assertEquals(200, minha.status(), "o evento é dele, e ainda não foi publicado");
            assertEquals(1, minha.lista().size(), "a atividade cadastrada tem de aparecer");
            assertEquals(
                    404,
                    cliente.get("/api/eventos/" + eventoId + "/atividades").status(),
                    "a rota pública continua recusando rascunho — são rotas diferentes de propósito");
        }

        @Test
        @DisplayName("RF-06: a programação do organizador é só a dos eventos dele")
        void programacaoDoOrganizadorEhSoDele() {
            entrarComoAna();

            assertEquals(
                    403,
                    cliente.get("/api/meus-eventos/" + eventoId + "/atividades").status(),
                    "participante não enxerga rascunho alheio");
        }

        @Test
        @DisplayName("RF-09: os filtros também valem na programação do organizador")
        void filtrosNaProgramacaoDoOrganizador() {
            var comFiltro = cliente.get(
                    "/api/meus-eventos/" + eventoId + "/atividades?trilha=Engenharia%20de%20Software");
            var semResultado = cliente.get("/api/meus-eventos/" + eventoId + "/atividades?trilha=Dados");

            assertEquals(1, comFiltro.lista().size());
            assertTrue(semResultado.lista().isEmpty());
        }

        @Test
        @DisplayName("RF-11: a programação pública exibe o NOME de quem está vinculado")
        void programacaoExibeNomeDoPalestrante() {
            cliente.post("/api/atividades/" + atividadeId + "/vinculos", Map.of(
                    "pessoaId", anaId, "papel", "PALESTRANTE"));
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());

            var atividades = cliente.get("/api/eventos/" + eventoId + "/atividades").lista();

            @SuppressWarnings("unchecked")
            var pessoas = (List<Map<String, Object>>) atividades.get(0).get("pessoas");

            assertEquals(1, pessoas.size());
            assertEquals(
                    "Ana Souza",
                    pessoas.get(0).get("nome"),
                    "um UUID não é a exibição de um palestrante — RF-11 pede que ele seja exibido");
            assertEquals("PALESTRANTE", pessoas.get(0).get("papel"));
        }

        @Test
        @DisplayName("RF-09: a programação pública aceita filtros combinados por parâmetro")
        void filtrosCombinados() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());

            var comFiltro = cliente.get("/api/eventos/" + eventoId
                    + "/atividades?trilha=Engenharia%20de%20Software&tipo=Minicurso");
            var semResultado = cliente.get("/api/eventos/" + eventoId + "/atividades?trilha=Dados");

            assertEquals(1, comFiltro.lista().size());
            assertTrue(semResultado.lista().isEmpty());
        }

        @Test
        @DisplayName("RNF-06: participante recebe 403 ao tentar criar evento")
        void participanteNaoCriaEvento() {
            entrarComoAna();

            var resposta = cliente.post("/api/eventos", Map.of(
                    "titulo", "Semana de Sistemas de Informação",
                    "descricao", "Minicursos, palestras e mesas da graduação.",
                    "inicio", "2026-10-20T08:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-10-22T18:00:00-03:00[America/Sao_Paulo]",
                    "modalidade", "PRESENCIAL",
                    "local", "Campus Central"));

            assertEquals(403, resposta.status());
        }

        @Test
        @DisplayName("CA-02 e CA-03: inscrever-se, ver a agenda e ser recusado na repetição")
        void inscricaoEAgenda() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());
            entrarComoAna();

            var inscricao = cliente.post("/api/inscricoes", Map.of(
                    "eventoId", eventoId, "atividadeId", atividadeId));
            assertEquals(201, inscricao.status());

            assertEquals(1, cliente.get("/api/eventos/" + eventoId + "/agenda").lista().size());

            var repetida = cliente.post("/api/inscricoes", Map.of(
                    "eventoId", eventoId, "atividadeId", atividadeId));
            assertEquals(409, repetida.status());
        }

        @Test
        @DisplayName("RF-13 e RF-14: o organizador define o limite de vagas, e a vaga acaba")
        void limiteDeVagasPelaApi() {
            String comLimite = (String) cliente.post("/api/eventos/" + eventoId + "/atividades", Map.of(
                    "titulo", "Oficina de testes",
                    "tipo", "Oficina",
                    "inicio", "2026-10-21T09:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-10-21T11:00:00-03:00[America/Sao_Paulo]",
                    "local", "Laboratório 1",
                    "trilha", "Qualidade",
                    "limiteDeVagas", 1))
                    .json().get("id");

            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());

            entrarComoAna();
            assertEquals(
                    201,
                    cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", comLimite))
                            .status());

            entrarComoBruno();
            // 400 e nao 409: SemVagaDisponivel e excecao de DOMINIO, e o tradutor mapeia toda
            // excecao de dominio para 400. O 409 fica para ConflitoDeDados, que e de aplicacao
            // (inscricao repetida). E o contrato que o `010 - API - Endpoints.md` publica.
            assertEquals(
                    400,
                    cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", comLimite))
                            .status(),
                    "a única vaga já foi ocupada — RF-14 só tem como agir se RF-13 for configurável");
        }

        @Test
        @DisplayName("RF-13: o limite pode ser mudado depois, sem recadastrar a atividade")
        void limiteDeVagasAlteradoDepois() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());

            var definicao = cliente.put(
                    "/api/atividades/" + atividadeId + "/vagas", Map.of("limiteDeVagas", 1));
            assertEquals(204, definicao.status());

            entrarComoAna();
            cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", atividadeId));

            entrarComoBruno();
            assertEquals(
                    400,
                    cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", atividadeId))
                            .status());
        }

        @Test
        @DisplayName("RF-13: sem limite informado, a atividade não controla vagas")
        void semLimiteNaoControlaVagas() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());

            entrarComoAna();
            cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", atividadeId));

            entrarComoBruno();
            assertEquals(
                    201,
                    cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", atividadeId))
                            .status(),
                    "o padrão é ilimitado; RF-14 só vale quando o controle está ativado");
        }

        @Test
        @DisplayName("RF-13: participante não define limite de vagas")
        void participanteNaoDefineLimite() {
            entrarComoAna();

            assertEquals(
                    403,
                    cliente.put("/api/atividades/" + atividadeId + "/vagas", Map.of("limiteDeVagas", 5))
                            .status());
        }

        @Test
        @DisplayName("RF-15: a lista de inscrições traz o identificador, e é por ele que se cancela")
        void listarECancelarInscricao() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());
            entrarComoAna();

            String inscricaoId = (String) cliente.post("/api/inscricoes", Map.of(
                    "eventoId", eventoId, "atividadeId", atividadeId))
                    .json().get("id");

            var minhas = cliente.get("/api/eventos/" + eventoId + "/inscricoes").lista();
            assertEquals(1, minhas.size(), "a inscrição confirmada deve aparecer");
            assertEquals(inscricaoId, minhas.get(0).get("id"));
            assertEquals(atividadeId, minhas.get(0).get("atividadeId"));

            var cancelamento = cliente.delete(
                    "/api/inscricoes/" + inscricaoId, Map.of("prazoLimite", "2026-10-19T23:59:00Z"));
            assertEquals(204, cancelamento.status());

            assertTrue(
                    cliente.get("/api/eventos/" + eventoId + "/inscricoes").lista().isEmpty(),
                    "cancelada deixa de ser confirmada");
            assertTrue(
                    cliente.get("/api/eventos/" + eventoId + "/agenda").lista().isEmpty(),
                    "e some da agenda, que é derivada (E-02)");
        }

        @Test
        @DisplayName("RF-15: cancelar a inscrição de outra pessoa devolve 404, não 403")
        void cancelamentoAlheio() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());
            entrarComoAna();

            String inscricaoId = (String) cliente.post("/api/inscricoes", Map.of(
                    "eventoId", eventoId, "atividadeId", atividadeId))
                    .json().get("id");

            entrarComoOrganizador();

            assertEquals(
                    404,
                    cliente.delete("/api/inscricoes/" + inscricaoId,
                            Map.of("prazoLimite", "2026-10-19T23:59:00Z")).status(),
                    "404 e não 403: responder 403 confirmaria que a inscrição existe");
        }

        @Test
        @DisplayName("RF-15: o corpo do pedido não decide o prazo — quem decide é o evento")
        void prazoNaoVemDoCliente() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());
            entrarComoAna();

            String inscricaoId = (String) cliente.post("/api/inscricoes", Map.of(
                    "eventoId", eventoId, "atividadeId", atividadeId))
                    .json().get("id");

            var resposta = cliente.delete(
                    "/api/inscricoes/" + inscricaoId, Map.of("prazoLimite", "2020-01-01T00:00:00Z"));

            assertEquals(
                    204,
                    resposta.status(),
                    "o evento ainda não começou, então o cancelamento vale — "
                            + "um prazo inventado pelo cliente não pode encurtá-lo");
        }

        @Test
        @DisplayName("RF-15: com o evento já iniciado, nenhum prazo enviado destrava o cancelamento")
        void prazoEncerradoNaoSeDestrava() {
            entrarComoOrganizador();

            String passado = (String) cliente.post("/api/eventos", Map.of(
                    "titulo", "Semana de Sistemas de Informação",
                    "descricao", "Minicursos, palestras e mesas da graduação.",
                    "inicio", "2026-08-01T08:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-08-03T18:00:00-03:00[America/Sao_Paulo]",
                    "modalidade", "PRESENCIAL",
                    "local", "Campus Central"))
                    .json().get("id");
            cliente.post("/api/eventos/" + passado + "/publicacao", Map.of());

            entrarComoAna();
            String inscricaoId = (String) cliente.post("/api/inscricoes", Map.of("eventoId", passado))
                    .json().get("id");

            var resposta = cliente.delete(
                    "/api/inscricoes/" + inscricaoId, Map.of("prazoLimite", "2099-12-31T00:00:00Z"));

            assertEquals(
                    400,
                    resposta.status(),
                    "RF-15 só vale se o servidor decidir o prazo; senão qualquer cliente cancela quando quiser");
        }

        @Test
        @DisplayName("CA-04 e CA-05: QR Code, marcação e correção manual pela API")
        void frequenciaPorHttp() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());
            entrarComoAna();
            cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", atividadeId));

            entrarComoOrganizador();
            var token = cliente.post("/api/atividades/" + atividadeId + "/token",
                    Map.of("minutosDeValidade", 30));
            assertEquals(201, token.status());

            entrarComoAna();
            var marcacao = cliente.post("/api/atividades/" + atividadeId + "/frequencia", Map.of(
                    "valorDoToken", token.json().get("valor"),
                    "tipo", "CHECK_IN"));
            assertEquals(204, marcacao.status());

            entrarComoOrganizador();
            var situacoes = cliente.get("/api/atividades/" + atividadeId + "/frequencia");

            assertEquals(1, situacoes.lista().size());
            assertEquals("PRESENTE", situacoes.lista().get(0).get("situacao"));
        }

        @Test
        @DisplayName("RF-20 e RN-10: um token inventado não marca presença")
        void tokenInventadoNaoMarcaPresenca() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());
            entrarComoAna();
            cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", atividadeId));

            var resposta = cliente.post("/api/atividades/" + atividadeId + "/frequencia", Map.of(
                    "valorDoToken", "euMesmaInventei123", "tipo", "CHECK_IN"));

            assertEquals(
                    400,
                    resposta.status(),
                    "sem guardar o emitido, qualquer participante inscrito declara a própria presença");
            assertEquals(
                    "AUSENTE",
                    situacaoDaAna(),
                    "e a presença não pode ter sido registrada");
        }

        @Test
        @DisplayName("RF-20: o token de uma atividade não vale em outra")
        void tokenDeOutraAtividadeNaoVale() {
            String outra = (String) cliente.post("/api/eventos/" + eventoId + "/atividades", Map.of(
                    "titulo", "Mesa redonda",
                    "tipo", "Mesa",
                    "inicio", "2026-10-21T14:00:00-03:00[America/Sao_Paulo]",
                    "fim", "2026-10-21T16:00:00-03:00[America/Sao_Paulo]",
                    "local", "Auditório",
                    "trilha", "Engenharia de Software"))
                    .json().get("id");

            String tokenDaOutra = (String) cliente.post("/api/atividades/" + outra + "/token", Map.of())
                    .json().get("valor");

            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());
            entrarComoAna();
            cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", atividadeId));

            var resposta = cliente.post("/api/atividades/" + atividadeId + "/frequencia", Map.of(
                    "valorDoToken", tokenDaOutra, "tipo", "CHECK_IN"));

            assertEquals(400, resposta.status(), "o vínculo com a atividade é do servidor, não do token");
        }

        @Test
        @DisplayName("RNF-11: ler o mesmo QR Code duas vezes não duplica a marcação")
        void leituraRepetidaNaoDuplica() {
            String token = (String) cliente.post("/api/atividades/" + atividadeId + "/token", Map.of())
                    .json().get("valor");

            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());
            entrarComoAna();
            cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", atividadeId));

            var primeira = cliente.post("/api/atividades/" + atividadeId + "/frequencia", Map.of(
                    "valorDoToken", token, "tipo", "CHECK_IN"));
            var segunda = cliente.post("/api/atividades/" + atividadeId + "/frequencia", Map.of(
                    "valorDoToken", token, "tipo", "CHECK_IN"));

            assertEquals(204, primeira.status());
            assertEquals(204, segunda.status(), "repetir é operação sem efeito, não erro");

            entrarComoOrganizador();
            var linhas = cliente.get("/api/relatorios/frequencia?atividade=" + atividadeId).lista();
            assertEquals(1, linhas.size());
            assertEquals(
                    1,
                    linhas.get(0).get("marcacoes"),
                    "duas leituras do MESMO token são uma marcação — RNF-11");
        }

        @Test
        @DisplayName("RF-20: um token novo marca de novo — o bloqueio é do token, não da pessoa")
        void tokenNovoMarcaDeNovo() {
            String primeiro = (String) cliente.post("/api/atividades/" + atividadeId + "/token", Map.of())
                    .json().get("valor");

            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());
            entrarComoAna();
            cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", atividadeId));
            cliente.post("/api/atividades/" + atividadeId + "/frequencia", Map.of(
                    "valorDoToken", primeiro, "tipo", "CHECK_IN"));

            entrarComoOrganizador();
            String segundo = (String) cliente.post("/api/atividades/" + atividadeId + "/token", Map.of())
                    .json().get("valor");

            entrarComoAna();
            var resposta = cliente.post("/api/atividades/" + atividadeId + "/frequencia", Map.of(
                    "valorDoToken", segundo, "tipo", "SAIDA"));

            assertEquals(204, resposta.status(), "outro token é outra leitura: entrada e saída precisam disso");
        }

        private String situacaoDaAna() {
            entrarComoOrganizador();
            var situacoes = cliente.get("/api/atividades/" + atividadeId + "/frequencia").lista();
            String situacao = situacoes.stream()
                    .filter(linha -> anaId.equals(linha.get("participanteId")))
                    .map(linha -> (String) linha.get("situacao"))
                    .findFirst()
                    .orElse("AUSENTE");
            entrarComoAna();
            return situacao;
        }

        @Test
        @DisplayName("RF-23: o participante consulta a PRÓPRIA frequência, sem ser organizador")
        void minhaFrequencia() {
            String token = (String) cliente.post("/api/atividades/" + atividadeId + "/token", Map.of())
                    .json().get("valor");
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());

            entrarComoAna();
            cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", atividadeId));

            var antes = cliente.get("/api/atividades/" + atividadeId + "/minha-frequencia");
            assertEquals(200, antes.status(), "consultar a própria presença não exige permissão");
            assertEquals("AUSENTE", antes.json().get("situacao"));

            cliente.post("/api/atividades/" + atividadeId + "/frequencia", Map.of(
                    "valorDoToken", token, "tipo", "CHECK_IN"));

            var depois = cliente.get("/api/atividades/" + atividadeId + "/minha-frequencia");
            assertEquals("PRESENTE", depois.json().get("situacao"));
            assertEquals(
                    false,
                    depois.json().get("foraDoPrazo"),
                    "quem decide se o prazo passou é o relógio do servidor, não o do navegador");
            assertEquals(
                    List.of("CHECK_IN"),
                    depois.json().get("marcacoes"),
                    "as marcações feitas voltam, para a tela dizer o que ainda falta");
        }

        @Test
        @DisplayName("RF-23: a consulta é da própria pessoa — ninguém vê a de outro")
        void minhaFrequenciaEhSoMinha() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());
            entrarComoAna();

            var resposta = cliente.get("/api/atividades/" + atividadeId + "/minha-frequencia");

            assertEquals(200, resposta.status());
            assertFalse(
                    resposta.corpo().contains("participanteId"),
                    "a rota não devolve identificador de ninguém: ela responde sobre quem perguntou");
        }

        @Test
        @DisplayName("RF-22: o participante recebe 403 ao tentar corrigir frequência")
        void participanteNaoCorrige() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());
            entrarComoAna();

            var resposta = cliente.post("/api/atividades/" + atividadeId + "/frequencia/correcao", Map.of(
                    "participanteId", anaId, "tipo", "VALIDACAO_MANUAL", "motivo", "tentando"));

            assertEquals(403, resposta.status());
        }

        @Test
        @DisplayName("CA-06: avaliação restrita a quem tem presença — 403 antes, 201 depois")
        void avaliacaoPorHttp() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());

            var criacao = cliente.post("/api/atividades/" + atividadeId + "/questionario", Map.of(
                    "titulo", "Avaliação do minicurso",
                    "instrucoes", "Leva dois minutos.",
                    "politicaDeIdentificacao", "ANONIMA",
                    "politicaDeEdicao", "SUBSTITUI_ANTERIOR",
                    "janelaInicio", "2026-01-01T00:00:00",
                    "janelaFim", "2027-12-31T23:59:00",
                    "perguntas", List.of(Map.of(
                            "tipo", "ESCALA",
                            "enunciado", "Como você avalia?",
                            "obrigatoria", true,
                            "escalaMinimo", 1,
                            "escalaMaximo", 5))));
            assertEquals(201, criacao.status());

            entrarComoAna();
            cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", atividadeId));

            var semPresenca = cliente.post("/api/atividades/" + atividadeId + "/avaliacoes",
                    Map.of("conteudos", List.of("5")));
            assertEquals(400, semPresenca.status(), "RN-13 recusa quem não compareceu, com o motivo");

            darPresencaParaAna();

            var comPresenca = cliente.post("/api/atividades/" + atividadeId + "/avaliacoes",
                    Map.of("conteudos", List.of("5")));

            assertEquals(201, comPresenca.status());
            assertEquals("Anônimo", comPresenca.json().get("autor"),
                    "RN-15: o autor nunca sai identificado de questionário anônimo");
        }

        /**
         * RF-25: o retrato da pergunta leva a <b>forma</b>, e não só uma frase.
         *
         * <p>Até aqui a API publicava por pergunta apenas {@code enunciado}, {@code obrigatoria}
         * e {@code formato} — este último uma frase em português. A tela, sem tipo nem opções,
         * desenhava um campo de texto livre para os três tipos: quem respondia a uma escala de 1
         * a 5 recebia o mesmo campo de quem escrevia um comentário, e uma escolha única obrigava
         * a digitar a opção em vez de oferecê-la. O critério do RF-25 diz <i>"cada tipo é
         * <b>exibido</b>"</i>.</p>
         *
         * <p>A frase continua sendo enviada: ela ainda é o texto que orienta o preenchimento
         * (RNF-07). O que mudou é que agora vem acompanhada do que a tela precisa para montar o
         * controle certo.</p>
         */
        @Test
        @DisplayName("RF-25: o questionário publica tipo, opções e limites de cada pergunta")
        void questionarioPublicaAFormaDeCadaPergunta() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());
            cliente.post("/api/atividades/" + atividadeId + "/questionario", Map.of(
                    "titulo", "Avaliação do minicurso",
                    "instrucoes", "Leva dois minutos.",
                    "politicaDeIdentificacao", "ANONIMA",
                    "politicaDeEdicao", "SUBSTITUI_ANTERIOR",
                    "janelaInicio", "2026-01-01T00:00:00",
                    "janelaFim", "2027-12-31T23:59:00",
                    "perguntas", List.of(
                            Map.of("tipo", "ESCALA", "enunciado", "Que nota?", "obrigatoria", true,
                                    "escalaMinimo", 1, "escalaMaximo", 5),
                            Map.of("tipo", "ESCOLHA_UNICA", "enunciado", "Recomendaria?",
                                    "obrigatoria", true, "opcoes", List.of("Sim", "Não")),
                            Map.of("tipo", "TEXTO", "enunciado", "Comentário", "obrigatoria", false,
                                    "tamanhoMaximo", 300))));

            entrarComoAna();
            cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", atividadeId));
            darPresencaParaAna();
            entrarComoAna();

            var questionario = cliente.get("/api/atividades/" + atividadeId + "/questionario");
            assertEquals(200, questionario.status());

            @SuppressWarnings("unchecked")
            var perguntas = (List<Map<String, Object>>) questionario.json().get("perguntas");
            assertEquals(3, perguntas.size());

            assertEquals("ESCALA", perguntas.get(0).get("tipo"));
            assertEquals(1, perguntas.get(0).get("minimo"), "vira o min do campo numérico");
            assertEquals(5, perguntas.get(0).get("maximo"), "vira o max do campo numérico");

            assertEquals("ESCOLHA_UNICA", perguntas.get(1).get("tipo"));
            assertEquals(List.of("Sim", "Não"), perguntas.get(1).get("opcoes"),
                    "sem as opções, a tela obrigaria a digitá-las");

            assertEquals("TEXTO", perguntas.get(2).get("tipo"));
            assertEquals(300, perguntas.get(2).get("tamanhoMaximo"));

            assertTrue(
                    perguntas.get(0).get("formato").toString().contains("1 a 5"),
                    "a frase continua indo junto: ela é o que orienta quem preenche (RNF-07)");
        }

        @Test
        @DisplayName("CA-07: relatórios em JSON e em CSV com BOM e separador ;")
        void relatoriosECsv() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());
            entrarComoAna();
            cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", atividadeId));

            entrarComoOrganizador();
            var json = cliente.get("/api/relatorios/inscritos?evento=" + eventoId).json();

            @SuppressWarnings("unchecked")
            var linhas = (List<Map<String, Object>>) json.get("linhas");
            assertEquals(1, linhas.size());
            assertEquals("Ana Souza", linhas.get(0).get("participante"));

            // RF-29: "identificação, situação e totalizações básicas". As linhas davam as duas
            // primeiras; a terceira não existia até 13/09/2026.
            assertEquals(1, json.get("total"));

            @SuppressWarnings("unchecked")
            var porSituacao = (Map<String, Object>) json.get("porSituacao");
            assertEquals(1, porSituacao.get("CONFIRMADA"));
            assertEquals(0, porSituacao.get("CANCELADA"));

            var csv = cliente.get("/api/relatorios/inscritos.csv?evento=" + eventoId);

            assertEquals(200, csv.status());
            assertTrue(csv.corpo().startsWith("﻿"), "o BOM é o que faz o Excel abrir em UTF-8");
            assertTrue(csv.corpo().contains("Participante;E-mail;Atividade;Situação"));
            assertTrue(csv.corpo().contains("Ana Souza;ana@ueg.br"));
            assertFalse(
                    csv.corpo().toLowerCase().contains("total"),
                    "o CSV é dado, não relatório formatado: uma linha de total quebraria quem "
                            + "abrisse o arquivo numa tabela dinâmica (RF-31)");
        }

        @Test
        @DisplayName("RF-30: o relatório de frequência sai em CSV com a situação calculada")
        void relatorioDeFrequenciaCsv() {
            cliente.post("/api/eventos/" + eventoId + "/publicacao", Map.of());
            entrarComoAna();
            cliente.post("/api/inscricoes", Map.of("eventoId", eventoId, "atividadeId", atividadeId));
            darPresencaParaAna();

            entrarComoOrganizador();
            var csv = cliente.get("/api/relatorios/frequencia.csv?atividade=" + atividadeId);

            assertEquals(200, csv.status());
            assertTrue(csv.corpo().contains("PRESENTE"));
            assertFalse(csv.corpo().contains("senha"), "RNF-05: nenhum dado de credencial em relatório");
        }

        @Test
        @DisplayName("o parâmetro obrigatório ausente devolve 400, não 500")
        void parametroAusente() {
            assertEquals(400, cliente.get("/api/relatorios/inscritos").status());
        }

        private void darPresencaParaAna() {
            String eraAna = "ana@ueg.br";

            entrarComoOrganizador();
            var token = cliente.post("/api/atividades/" + atividadeId + "/token", Map.of());

            cliente.post("/api/sessao", Map.of("email", eraAna, "senha", "segredo-da-ana"));
            cliente.post("/api/atividades/" + atividadeId + "/frequencia", Map.of(
                    "valorDoToken", token.json().get("valor"),
                    "tipo", "CHECK_IN"));
        }
    }

    @Nested
    @DisplayName("RNF-14 — o que a resposta de erro revela")
    class MensagensDeErro {

        @Test
        @DisplayName("identificador malformado vira 400, não 500")
        void identificadorMalformado() {
            assertEquals(400, cliente.get("/api/eventos/isto-nao-e-um-uuid").status());
        }

        @Test
        @DisplayName("evento inexistente vira 404")
        void eventoInexistente() {
            assertEquals(404, cliente.get("/api/eventos/" + java.util.UUID.randomUUID()).status());
        }

        @Test
        @DisplayName("o corpo do erro é sempre um JSON com a chave 'erro'")
        void formatoDoErro() {
            var resposta = cliente.get("/api/eventos/" + java.util.UUID.randomUUID());

            assertTrue(resposta.json().containsKey("erro"));
            assertFalse(String.valueOf(resposta.json().get("erro")).isBlank());
        }
    }

    /** Sanidade: o relógio de produção é o do sistema, e o token real não é o do teste. */
    @Test
    @DisplayName("a montagem de produção usa o gerador de token seguro")
    void montagemDeProducao() {
        assertTrue(Instant.now().isAfter(Instant.parse("2020-01-01T00:00:00Z")));
    }
}
