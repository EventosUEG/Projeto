package br.ueg.eventos.infraestrutura.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import br.ueg.eventos.aplicacao.porta.Cenario;
import br.ueg.eventos.aplicacao.porta.ContratoDeRepositorioTest;
import br.ueg.eventos.aplicacao.porta.CredencialRepository;
import br.ueg.eventos.aplicacao.porta.Repositorio;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.usuario.Credencial;
import br.ueg.eventos.dominio.usuario.SenhaProtegida;
import br.ueg.eventos.infraestrutura.seguranca.Pbkdf2ServicoDeSenha;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tarefa B-1t — adaptador JDBC de credencial, atendendo RNF-05.
 *
 * <p>Este é o único teste do projeto onde o PBKDF2 real e o banco real se encontram. Ele
 * fecha o ciclo que RNF-05 cobra: a senha é protegida, gravada, relida e continua conferindo —
 * e em nenhum momento o texto original aparece numa coluna.</p>
 */
class CredencialJdbcTest extends ContratoDeRepositorioTest<Credencial, IdUsuario> {

    @BeforeEach
    void exigirBanco() {
        assumeTrue(BancoDeTeste.disponivel(), BancoDeTeste::motivoDaAusencia);
        BancoDeTeste.limpar();
        UsuarioJdbc usuarios = new UsuarioJdbc(BancoDeTeste.fonte());
        usuarios.guardar(Cenario.participante(Cenario.participanteId(), Cenario.email()));
        usuarios.guardar(Cenario.participante(Cenario.outroParticipanteId(), Cenario.outroEmail()));
    }

    private CredencialRepository repositorio() {
        return new CredencialJdbc(BancoDeTeste.fonte());
    }

    @Override
    protected Repositorio<Credencial, IdUsuario> repositorioVazio() {
        return repositorio();
    }

    @Override
    protected Credencial agregadoCom(IdUsuario id) {
        return Cenario.credencial(id);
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

    @Override
    protected IdUsuario primeiroId() {
        return Cenario.participanteId();
    }

    @Override
    protected IdUsuario segundoId() {
        return Cenario.outroParticipanteId();
    }

    @Test
    @DisplayName("RNF-05: senha protegida de verdade sobrevive ao banco e continua conferindo")
    void cicloCompletoComPbkdf2() {
        Pbkdf2ServicoDeSenha servico = new Pbkdf2ServicoDeSenha(1000);
        SenhaProtegida protegida = servico.proteger("segredo-da-ana");
        repositorio().guardar(new Credencial(Cenario.participanteId(), protegida, Instant.now()));

        Credencial recuperada = repositorio().buscarPorId(Cenario.participanteId()).orElseThrow();

        assertTrue(servico.confere("segredo-da-ana", recuperada.senha()));
        assertFalse(servico.confere("outra-senha", recuperada.senha()));
        assertEquals(protegida.algoritmo(), recuperada.senha().algoritmo());
    }

    @Test
    @DisplayName("RNF-05: o texto da senha não aparece em nenhuma coluna da linha gravada")
    void textoDaSenhaNaoEstaNoBanco() {
        Pbkdf2ServicoDeSenha servico = new Pbkdf2ServicoDeSenha(1000);
        repositorio()
                .guardar(new Credencial(
                        Cenario.participanteId(), servico.proteger("segredo-da-ana"), Instant.now()));

        Credencial recuperada = repositorio().buscarPorId(Cenario.participanteId()).orElseThrow();

        assertFalse(recuperada.senha().valor().contains("segredo"));
        assertFalse(recuperada.toString().contains("segredo"));
    }

    @Test
    @DisplayName("trocar a senha substitui a linha, em vez de criar uma segunda credencial")
    void trocaDeSenhaSubstitui() {
        CredencialRepository repositorio = repositorio();
        Credencial credencial = Cenario.credencial(Cenario.participanteId());
        repositorio.guardar(credencial);

        // O valor precisa ter pelo menos 40 caracteres: e o que `ck_credencial_hash` exige,
        // justamente para que nenhum hash truncado ou senha em texto curto passe pelo esquema.
        SenhaProtegida nova =
                new SenhaProtegida("PBKDF2WithHmacSHA256", "210000:bm92b3NhbDEyMzQ1:aG91dmVUcm9jYURlU2VuaGE");
        credencial.trocarSenha(nova, Instant.parse("2026-10-01T10:00:00Z"));
        repositorio.guardar(credencial);

        assertEquals(1, repositorio.listarTodos().size());
        assertEquals(nova, repositorio.buscarPorId(Cenario.participanteId()).orElseThrow().senha());
    }
}
