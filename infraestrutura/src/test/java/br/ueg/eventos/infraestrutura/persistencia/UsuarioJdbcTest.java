package br.ueg.eventos.infraestrutura.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import br.ueg.eventos.aplicacao.porta.Cenario;
import br.ueg.eventos.aplicacao.porta.ContratoDeRepositorioTest;
import br.ueg.eventos.aplicacao.porta.Repositorio;
import br.ueg.eventos.aplicacao.porta.UsuarioRepository;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.usuario.Administrador;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.NomeDePessoa;
import br.ueg.eventos.dominio.usuario.Organizador;
import br.ueg.eventos.dominio.usuario.Participante;
import br.ueg.eventos.dominio.usuario.Perfil;
import br.ueg.eventos.dominio.usuario.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tarefa B-1t — adaptador JDBC de usuário, contra MariaDB de verdade.
 *
 * <h2>O ponto desta classe é a linha do {@code extends}</h2>
 *
 * <p>Ela estende <b>o mesmo</b> {@code ContratoDeRepositorioTest} que {@code UsuarioEmMemoria}
 * passa, importado do test-jar de {@code aplicacao}. Não é um teste parecido: é o mesmo
 * arquivo. Por isso "o adaptador novo se comporta como o antigo" deixa de ser esperança.</p>
 *
 * <p>Foi isso que a tarefa A-6 comprou. Sem o contrato escrito na semana do adaptador em
 * memória, esta classe precisaria redescobrir, agora, o que "guardar duas vezes" significa.</p>
 */
class UsuarioJdbcTest extends ContratoDeRepositorioTest<Usuario, IdUsuario> {

    @BeforeEach
    void exigirBanco() {
        assumeTrue(BancoDeTeste.disponivel(), BancoDeTeste::motivoDaAusencia);
        BancoDeTeste.limpar();
    }

    private UsuarioRepository repositorio() {
        return new UsuarioJdbc(BancoDeTeste.fonte());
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
    @DisplayName("RF-02: a busca por e-mail funciona contra o banco")
    void buscaPorEmail() {
        UsuarioRepository repositorio = repositorio();
        repositorio.guardar(Cenario.participante(Cenario.participanteId(), Cenario.email()));

        assertEquals(
                Cenario.participanteId(),
                repositorio.buscarPorEmail(Cenario.email()).orElseThrow().id());
        assertFalse(repositorio.buscarPorEmail(Cenario.outroEmail()).isPresent());
    }

    @Test
    @DisplayName("o perfil gravado volta como a subclasse certa — a tradução é Perfil.criar")
    void perfilVoltaComoSubclasse() {
        UsuarioRepository repositorio = repositorio();
        NomeDePessoa nome = new NomeDePessoa("Pessoa de Teste");

        repositorio.guardar(Perfil.PARTICIPANTE.criar(Cenario.participanteId(), nome, Cenario.email()));
        repositorio.guardar(
                Perfil.ORGANIZADOR.criar(Cenario.organizadorId(), nome, new Email("org@ueg.br")));
        repositorio.guardar(
                Perfil.ADMINISTRADOR.criar(Cenario.outroParticipanteId(), nome, new Email("adm@ueg.br")));

        assertInstanceOf(Participante.class, repositorio.buscarPorId(Cenario.participanteId()).orElseThrow());
        assertInstanceOf(Organizador.class, repositorio.buscarPorId(Cenario.organizadorId()).orElseThrow());
        assertInstanceOf(
                Administrador.class, repositorio.buscarPorId(Cenario.outroParticipanteId()).orElseThrow());
    }

    @Test
    @DisplayName("o que volta do banco é igual em valor ao que entrou")
    void idaEVoltaPreservaOsDados() {
        UsuarioRepository repositorio = repositorio();
        Usuario original = Cenario.participante(Cenario.participanteId(), Cenario.email());
        repositorio.guardar(original);

        Usuario recuperado = repositorio.buscarPorId(Cenario.participanteId()).orElseThrow();

        assertEquals(original.id(), recuperado.id());
        assertEquals(original.nome(), recuperado.nome());
        assertEquals(original.email(), recuperado.email());
        assertEquals(original.perfil(), recuperado.perfil());
    }

    @Test
    @DisplayName("guardar de novo atualiza a linha existente, em vez de violar a chave primária")
    void guardarDeNovoAtualiza() {
        UsuarioRepository repositorio = repositorio();
        repositorio.guardar(Cenario.participante(Cenario.participanteId(), Cenario.email()));

        Usuario comOutroNome = Cenario.participante(Cenario.participanteId(), Cenario.email());
        comOutroNome.atualizarDados(new NomeDePessoa("Ana Souza Lima"), Cenario.email());
        repositorio.guardar(comOutroNome);

        assertEquals(1, repositorio.listarTodos().size());
        assertEquals(
                "Ana Souza Lima", repositorio.buscarPorId(Cenario.participanteId()).orElseThrow().nome().valor());
    }
}
