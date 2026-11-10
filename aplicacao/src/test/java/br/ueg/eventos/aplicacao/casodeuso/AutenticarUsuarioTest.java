package br.ueg.eventos.aplicacao.casodeuso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.aplicacao.erro.AcessoNegado;
import br.ueg.eventos.aplicacao.erro.AutenticacaoFalhou;
import br.ueg.eventos.aplicacao.porta.memoria.CredencialEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.UsuarioEmMemoria;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.OperacaoProtegida;
import br.ueg.eventos.dominio.usuario.Perfil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * RF-02 — <i>autenticar e aplicar permissões por perfil</i>.
 *
 * <h2>A decisão que mais importa aqui</h2>
 *
 * <p>E-mail inexistente e senha errada produzem <b>a mesma exceção, com a mesma mensagem</b>.
 * Distinguir as duas — "usuário não encontrado" e "senha incorreta" — transforma a tela de
 * login num verificador de e-mails cadastrados: qualquer pessoa descobre quem tem conta na
 * plataforma testando endereços. É uma mensagem mais útil para quem ataca do que para quem
 * errou a senha, que já sabe o próprio e-mail.</p>
 *
 * <h2>Por que a sessão embrulha o Usuario em vez de copiar perfil e nome</h2>
 *
 * <p>A pergunta "esta pessoa pode fazer isto?" tem <b>uma</b> resposta no projeto:
 * {@code Usuario.podeExecutar}, abstrato e implementado em cada subclasse. Se
 * {@link SessaoDeUsuario} guardasse só o {@code Perfil} e decidisse sozinha, existiriam duas
 * implementações da mesma regra — e um dia elas divergiriam.</p>
 *
 * <p>A sessão é, portanto, uma fachada de vida curta sobre o agregado: ela delega. O que o
 * adaptador de entrada guarda entre requisições é apenas o {@code IdUsuario}; a sessão é
 * remontada do repositório a cada requisição, e por isso nunca fica desatualizada quando a
 * pessoa altera o cadastro por RF-03.</p>
 */
class AutenticarUsuarioTest {

    private UsuarioEmMemoria usuarios;
    private CredencialEmMemoria credenciais;
    private ServicoDeSenhaDeTeste senhas;
    private AutenticarUsuario autenticar;
    private IdUsuario anaId;

    @BeforeEach
    void preparar() {
        usuarios = new UsuarioEmMemoria();
        credenciais = new CredencialEmMemoria();
        senhas = new ServicoDeSenhaDeTeste();
        anaId = new CadastrarUsuario(usuarios, credenciais, senhas, Relogios.fixo())
                .executar(new CadastrarUsuario.Pedido(
                        "Ana Souza", "ana.souza@ueg.br", "segredo-da-ana", Perfil.PARTICIPANTE));
        autenticar = new AutenticarUsuario(usuarios, credenciais, senhas);
    }

    @Test
    @DisplayName("credencial correta devolve a sessão com identidade e perfil")
    void credencialCorreta() {
        SessaoDeUsuario sessao = autenticar.executar("ana.souza@ueg.br", "segredo-da-ana");

        assertEquals(anaId, sessao.usuarioId());
        assertEquals(Perfil.PARTICIPANTE, sessao.perfil());
        assertEquals("Ana Souza", sessao.nome());
    }

    @Test
    @DisplayName("o e-mail é normalizado antes da busca: maiúsculas e espaços não impedem entrar")
    void emailNormalizado() {
        assertEquals(anaId, autenticar.executar("  ANA.SOUZA@UEG.BR ", "segredo-da-ana").usuarioId());
    }

    @Test
    @DisplayName("senha errada e e-mail inexistente falham com a MESMA mensagem")
    void mensagemNaoRevelaSeOEmailExiste() {
        AutenticacaoFalhou senhaErrada =
                assertThrows(AutenticacaoFalhou.class, () -> autenticar.executar("ana.souza@ueg.br", "chute"));
        AutenticacaoFalhou emailInexistente =
                assertThrows(AutenticacaoFalhou.class, () -> autenticar.executar("ninguem@ueg.br", "chute"));

        assertEquals(senhaErrada.getMessage(), emailInexistente.getMessage());
        assertFalse(
                senhaErrada.getMessage().toLowerCase().contains("senha"),
                "a mensagem não pode dizer que foi a senha: isso confirma que o e-mail existe");
    }

    @Test
    @DisplayName("conta sem credencial falha igual — não é caminho alternativo de entrada")
    void contaSemCredencial() {
        UsuarioEmMemoria soUsuarios = new UsuarioEmMemoria();
        soUsuarios.guardar(usuarios.buscarPorId(anaId).orElseThrow());
        AutenticarUsuario semCredencial =
                new AutenticarUsuario(soUsuarios, new CredencialEmMemoria(), senhas);

        assertThrows(
                AutenticacaoFalhou.class, () -> semCredencial.executar("ana.souza@ueg.br", "segredo-da-ana"));
    }

    @Test
    @DisplayName("argumentos vazios falham como autenticação, não como erro de programação")
    void argumentosVazios() {
        assertThrows(AutenticacaoFalhou.class, () -> autenticar.executar(null, "x"));
        assertThrows(AutenticacaoFalhou.class, () -> autenticar.executar("ana.souza@ueg.br", null));
        assertThrows(AutenticacaoFalhou.class, () -> autenticar.executar("  ", "  "));
        assertThrows(AutenticacaoFalhou.class, () -> autenticar.executar("não-é-e-mail", "x"));
    }

    @Test
    @DisplayName("RF-02: a sessão responde o que o perfil pode, delegando ao domínio")
    void permissaoPorPerfil() {
        SessaoDeUsuario participante = autenticar.executar("ana.souza@ueg.br", "segredo-da-ana");

        assertFalse(participante.pode(OperacaoProtegida.GERENCIAR_EVENTO));
        assertFalse(participante.pode(OperacaoProtegida.REGISTRAR_FREQUENCIA));

        IdUsuario carlosId = new CadastrarUsuario(usuarios, credenciais, senhas, Relogios.fixo())
                .executar(sessaoAdministrativa(), new CadastrarUsuario.Pedido(
                        "Carlos Ferreira", "carlos@ueg.br", "senha-do-carlos", Perfil.ORGANIZADOR));
        SessaoDeUsuario organizador = autenticar.executar("carlos@ueg.br", "senha-do-carlos");

        assertEquals(carlosId, organizador.usuarioId());
        assertTrue(organizador.pode(OperacaoProtegida.GERENCIAR_EVENTO));
        assertTrue(organizador.pode(OperacaoProtegida.REGISTRAR_FREQUENCIA));
    }

    @Test
    @DisplayName("exigirPermissao deixa passar quem pode e barra quem não pode")
    void exigirPermissao() {
        SessaoDeUsuario participante = autenticar.executar("ana.souza@ueg.br", "segredo-da-ana");

        AcessoNegado negado = assertThrows(
                AcessoNegado.class, () -> participante.exigirPermissao(OperacaoProtegida.GERENCIAR_EVENTO));
        assertTrue(negado.getMessage().contains("GERENCIAR_EVENTO"));
    }

    /**
     * A administradora do bootstrap: posta no repositório, não cadastrada pela API.
     *
     * <p>Desde a decisão E-22, conceder perfil exige {@code GERENCIAR_USUARIOS} — e o primeiro
     * administrador não pode vir de dentro do sistema, ou a regra não seria regra. Em produção
     * ele vem do {@code INSERT} de {@code banco/dados-demonstracao.sql}.</p>
     */
    private SessaoDeUsuario sessaoAdministrativa() {
        IdUsuario id = new IdUsuario(java.util.UUID.randomUUID());
        usuarios.guardar(Perfil.ADMINISTRADOR.criar(
                id,
                new br.ueg.eventos.dominio.usuario.NomeDePessoa("Administradora"),
                new Email("administradora@ueg.br")));
        return new SessaoDeUsuario(usuarios.buscarPorId(id).orElseThrow());
    }
}
