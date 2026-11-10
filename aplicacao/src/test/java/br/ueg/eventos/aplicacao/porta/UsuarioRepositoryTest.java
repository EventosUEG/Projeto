package br.ueg.eventos.aplicacao.porta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.aplicacao.porta.memoria.UsuarioEmMemoria;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.usuario.Usuario;
import java.util.Optional;
import br.ueg.eventos.dominio.usuario.NomeDePessoa;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Porta de usuário — Augusto (tarefa A-2).
 *
 * <p>Além do contrato comum, o cadastro precisa recusar e-mail repetido (RN-01) e a
 * autenticação precisa achar a pessoa pelo e-mail informado (RF-02). São só essas duas
 * consultas: nada mais foi pedido por um caso de uso obrigatório.</p>
 */
class UsuarioRepositoryTest extends ContratoDeRepositorioTest<Usuario, IdUsuario> {

    private UsuarioRepository repositorio() {
        return new UsuarioEmMemoria();
    }

    @Override
    protected Repositorio<Usuario, IdUsuario> repositorioVazio() {
        return repositorio();
    }

    @Override
    protected Usuario agregadoCom(IdUsuario id) {
        return Cenario.participante(id, id.equals(primeiroId()) ? Cenario.email() : Cenario.outroEmail());
    }

    @Override
    protected IdUsuario primeiroId() {
        return Cenario.participanteId();
    }

    @Override
    protected IdUsuario segundoId() {
        return Cenario.outroParticipanteId();
    }

    @Override
    protected Usuario agregadoAlterado(IdUsuario id) {
        Usuario alterado = agregadoCom(id);
        alterado.atualizarDados(new NomeDePessoa("Ana Souza Lima"), Cenario.email());
        return alterado;
    }

    @Override
    protected IdUsuario idDe(Usuario usuario) {
        return usuario.id();
    }

    @Override
    protected String marcaDe(Usuario usuario) {
        return usuario.nome().valor();
    }


    @Test
    @DisplayName("RF-02: a autenticação encontra a pessoa pelo e-mail")
    void buscaPorEmail() {
        UsuarioRepository repositorio = repositorio();
        Usuario ana = Cenario.participante(Cenario.participanteId(), Cenario.email());
        repositorio.guardar(ana);

        assertEquals(Optional.of(ana), repositorio.buscarPorEmail(Cenario.email()));
        assertEquals(Optional.empty(), repositorio.buscarPorEmail(Cenario.outroEmail()));
    }

    @Test
    @DisplayName("RN-01: o cadastro consegue perguntar se o e-mail já está em uso")
    void existePorEmail() {
        UsuarioRepository repositorio = repositorio();
        assertFalse(repositorio.existePorEmail(Cenario.email()));

        repositorio.guardar(Cenario.participante(Cenario.participanteId(), Cenario.email()));

        assertTrue(repositorio.existePorEmail(Cenario.email()));
        assertFalse(repositorio.existePorEmail(Cenario.outroEmail()));
    }

    @Test
    @DisplayName("consultar por e-mail nulo é recusado, não devolve vazio")
    void emailNuloEhRecusado() {
        UsuarioRepository repositorio = repositorio();

        assertThrows(ValorInvalido.class, () -> repositorio.buscarPorEmail(null));
        assertThrows(ValorInvalido.class, () -> repositorio.existePorEmail(null));
    }
}
