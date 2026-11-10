package br.ueg.eventos.aplicacao.casodeuso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.aplicacao.erro.ConflitoDeDados;
import br.ueg.eventos.aplicacao.porta.memoria.CredencialEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.UsuarioEmMemoria;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.Perfil;
import br.ueg.eventos.dominio.usuario.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * RF-01 — <i>cadastrar usuário com nome, e-mail e senha; rejeitar e-mail duplicado</i>.
 * RN-01 — e-mail identifica uma única conta. RNF-05 — senha nunca em texto puro.
 *
 * <h2>Onde a regra mora, e por que não aqui</h2>
 *
 * <p>Este caso de uso não valida nome nem formato de e-mail: quem faz isso são
 * {@code NomeDePessoa} e {@code Email}, no construtor. Não protege a senha: quem faz é o
 * {@code ServicoDeSenha}. Não decide o que cada perfil pode: quem decide é
 * {@code Usuario.podeExecutar}.</p>
 *
 * <p>O que sobra para ele é exatamente o que nenhum objeto isolado consegue fazer: <b>olhar a
 * coleção inteira</b> para saber se o e-mail já pertence a alguém, e gravar duas coisas — a
 * conta e a credencial — que juntas formam um cadastro. Essa é a fronteira entre ROO-01 e a
 * camada de aplicação, e é o que a seção 8.4 cobra.</p>
 */
class CadastrarUsuarioTest {

    private UsuarioEmMemoria usuarios;
    private CredencialEmMemoria credenciais;
    private ServicoDeSenhaDeTeste senhas;
    private CadastrarUsuario cadastrar;

    @BeforeEach
    void preparar() {
        usuarios = new UsuarioEmMemoria();
        credenciais = new CredencialEmMemoria();
        senhas = new ServicoDeSenhaDeTeste();
        cadastrar = new CadastrarUsuario(usuarios, credenciais, senhas, Relogios.fixo());
    }

    private static CadastrarUsuario.Pedido pedido(String email) {
        return new CadastrarUsuario.Pedido("Ana Souza", email, "segredo-da-ana", Perfil.PARTICIPANTE);
    }

    @Test
    @DisplayName("cadastro válido cria a conta e a credencial")
    void cadastroValido() {
        IdUsuario id = cadastrar.executar(pedido("ana.souza@ueg.br"));

        assertNotNull(id);
        Usuario gravado = usuarios.buscarPorId(id).orElseThrow();
        assertEquals("Ana Souza", gravado.nome().valor());
        assertEquals(new Email("ana.souza@ueg.br"), gravado.email());
        assertEquals(Perfil.PARTICIPANTE, gravado.perfil());
        assertTrue(credenciais.existePorId(id), "sem credencial a pessoa nunca conseguiria entrar");
    }

    @Test
    @DisplayName("o perfil pedido determina o tipo real do usuário — sem cadeia de if no chamador")
    void perfilDeterminaOTipo() {
        // Conceder perfil e operacao administrativa desde a decisao E-22: passa pela sessao de
        // quem tem GERENCIAR_USUARIOS. O que este teste afirma continua sendo outra coisa --
        // que o Perfil traduz a si mesmo na subclasse certa, sem if no chamador.
        SessaoDeUsuario administradora = sessaoAdministrativa();

        IdUsuario organizador = cadastrar.executar(administradora, new CadastrarUsuario.Pedido(
                "Carlos Ferreira", "carlos@ueg.br", "senha-do-carlos", Perfil.ORGANIZADOR));
        IdUsuario administrador = cadastrar.executar(administradora, new CadastrarUsuario.Pedido(
                "Marina Alves", "marina@ueg.br", "senha-da-marina", Perfil.ADMINISTRADOR));

        assertEquals(Perfil.ORGANIZADOR, usuarios.buscarPorId(organizador).orElseThrow().perfil());
        assertEquals(Perfil.ADMINISTRADOR, usuarios.buscarPorId(administrador).orElseThrow().perfil());
    }

    @Test
    @DisplayName("RNF-05: a senha em texto nunca chega ao repositório")
    void senhaNuncaEmTexto() {
        IdUsuario id = cadastrar.executar(pedido("ana.souza@ueg.br"));

        String gravado = credenciais.buscarPorId(id).orElseThrow().senha().valor();

        assertFalse(gravado.contains("segredo-da-ana"), "a senha em texto não pode aparecer no que foi gravado");
        assertTrue(senhas.protegeuAlgumaVez(), "o caso de uso tem de passar pela porta de senha");
    }

    @Test
    @DisplayName("RN-01: e-mail já cadastrado é recusado, e nada é gravado")
    void emailDuplicadoEhRecusado() {
        cadastrar.executar(pedido("ana.souza@ueg.br"));

        ConflitoDeDados erro =
                assertThrows(ConflitoDeDados.class, () -> cadastrar.executar(pedido("ana.souza@ueg.br")));

        assertTrue(erro.getMessage().contains("ana.souza@ueg.br"));
        assertEquals(1, usuarios.listarTodos().size(), "a segunda tentativa não pode deixar rastro");
        assertEquals(1, credenciais.listarTodos().size());
    }

    @Test
    @DisplayName("RN-01: a comparação usa o e-mail normalizado, não o texto digitado")
    void duplicidadeIgnoraMaiusculasEEspacos() {
        cadastrar.executar(pedido("ana.souza@ueg.br"));

        assertThrows(ConflitoDeDados.class, () -> cadastrar.executar(pedido("  ANA.SOUZA@UEG.BR  ")));
    }

    @Test
    @DisplayName("dado inválido é recusado pelo domínio, antes de qualquer gravação")
    void dadoInvalidoNaoGrava() {
        assertThrows(
                ValorInvalido.class,
                () -> cadastrar.executar(new CadastrarUsuario.Pedido(
                        "Ana", "sem-arroba", "senha-qualquer", Perfil.PARTICIPANTE)));
        assertThrows(
                ValorInvalido.class,
                () -> cadastrar.executar(new CadastrarUsuario.Pedido(
                        "  ", "ana@ueg.br", "senha-qualquer", Perfil.PARTICIPANTE)));
        assertThrows(
                ValorInvalido.class,
                () -> cadastrar.executar(new CadastrarUsuario.Pedido(
                        "Ana", "ana@ueg.br", "   ", Perfil.PARTICIPANTE)));

        assertTrue(usuarios.listarTodos().isEmpty());
        assertTrue(credenciais.listarTodos().isEmpty());
    }

    @Test
    @DisplayName("o pedido recusa campos ausentes antes de chegar ao caso de uso")
    void pedidoIncompletoEhRecusado() {
        assertThrows(
                ValorInvalido.class,
                () -> new CadastrarUsuario.Pedido(null, "ana@ueg.br", "senha", Perfil.PARTICIPANTE));
        assertThrows(
                ValorInvalido.class,
                () -> new CadastrarUsuario.Pedido("Ana", "ana@ueg.br", "senha", null));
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
