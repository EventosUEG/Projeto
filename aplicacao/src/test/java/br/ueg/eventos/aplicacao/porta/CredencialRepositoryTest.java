package br.ueg.eventos.aplicacao.porta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.aplicacao.porta.memoria.CredencialEmMemoria;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.usuario.Credencial;
import java.lang.reflect.Method;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Porta de credencial — Augusto (tarefa A-7).
 *
 * <p>Não tem consulta própria nenhuma, e isso é a decisão: só se recupera credencial pelo
 * identificador do usuário, que é a única coisa que a autenticação tem em mãos depois de
 * achar a conta pelo e-mail. Não há {@code buscarPorSenha}, não há {@code listarTodas} útil —
 * uma listagem de credenciais não serve a nenhum caso de uso obrigatório e seria só uma
 * superfície a mais por onde hash vazaria.</p>
 *
 * <p>A chave é {@link IdUsuario}: não existe segunda credencial da mesma pessoa.</p>
 */
class CredencialRepositoryTest extends ContratoDeRepositorioTest<Credencial, IdUsuario> {

    @Override
    protected Repositorio<Credencial, IdUsuario> repositorioVazio() {
        return new CredencialEmMemoria();
    }

    @Override
    protected Credencial agregadoCom(IdUsuario id) {
        return Cenario.credencial(id);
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
    protected Credencial agregadoAlterado(IdUsuario id) {
        return Cenario.credencialAlterada(id);
    }

    @Override
    protected IdUsuario idDe(Credencial credencial) {
        return credencial.usuarioId();
    }

    @Override
    protected String marcaDe(Credencial credencial) {
        return credencial.senha().valor();
    }


    @Test
    @DisplayName("a chave é o usuário: guardar de novo troca a credencial, não cria uma segunda")
    void umaCredencialPorUsuario() {
        CredencialRepository repositorio = new CredencialEmMemoria();
        repositorio.guardar(Cenario.credencial(Cenario.participanteId()));
        Credencial nova = Cenario.credencial(Cenario.participanteId());

        repositorio.guardar(nova);

        assertEquals(1, repositorio.listarTodos().size());
        assertEquals(nova, repositorio.buscarPorId(Cenario.participanteId()).orElseThrow());
    }

    @Test
    @DisplayName("RNF-05: a porta não oferece nenhum caminho para consultar por senha")
    void naoHaConsultaPorSenha() {
        boolean algumaConsultaUsaSenha = Arrays.stream(CredencialRepository.class.getMethods())
                .map(Method::getName)
                .anyMatch(nome -> nome.toLowerCase().contains("senha") || nome.toLowerCase().contains("hash"));

        assertFalse(algumaConsultaUsaSenha, "procurar credencial por senha não serve a caso de uso nenhum");
        assertTrue(CredencialRepository.class.getDeclaredMethods().length == 0,
                "a porta de credencial não acrescenta consulta alguma ao contrato comum");
    }
}
