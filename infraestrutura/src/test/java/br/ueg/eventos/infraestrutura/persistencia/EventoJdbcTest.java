package br.ueg.eventos.infraestrutura.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import br.ueg.eventos.aplicacao.porta.Cenario;
import br.ueg.eventos.aplicacao.porta.ContratoDeRepositorioTest;
import br.ueg.eventos.aplicacao.porta.EventoRepository;
import br.ueg.eventos.aplicacao.porta.Repositorio;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.evento.Evento;
import br.ueg.eventos.dominio.evento.TituloDoEvento;
import br.ueg.eventos.dominio.evento.ModalidadeDoEvento;
import br.ueg.eventos.dominio.evento.LocalDoEvento;
import br.ueg.eventos.dominio.evento.DescricaoDoEvento;
import br.ueg.eventos.dominio.evento.SituacaoDoEvento;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.NomeDePessoa;
import br.ueg.eventos.dominio.usuario.Perfil;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tarefa B-1t — adaptador JDBC de evento.
 *
 * <h2>Por que o organizador é inserido antes de cada caso</h2>
 *
 * <p>{@code evento.organizador_id} tem chave estrangeira para {@code usuario}. O adaptador em
 * memória não se importava com isso; o banco se importa, e está certo — um evento sem
 * organizador existente seria dado órfão. É o tipo de diferença que só aparece quando o teste
 * roda contra banco de verdade, e é o motivo de estes testes não usarem H2.</p>
 */
class EventoJdbcTest extends ContratoDeRepositorioTest<Evento, IdEvento> {

    @BeforeEach
    void exigirBanco() {
        assumeTrue(BancoDeTeste.disponivel(), BancoDeTeste::motivoDaAusencia);
        BancoDeTeste.limpar();
        new UsuarioJdbc(BancoDeTeste.fonte())
                .guardar(Perfil.ORGANIZADOR.criar(
                        Cenario.organizadorId(),
                        new NomeDePessoa("Carlos Ferreira"),
                        new Email("carlos.ferreira@ueg.br")));
    }

    private EventoRepository repositorio() {
        return new EventoJdbc(BancoDeTeste.fonte());
    }

    @Override
    protected Repositorio<Evento, IdEvento> repositorioVazio() {
        return repositorio();
    }

    @Override
    protected Evento agregadoCom(IdEvento id) {
        return Cenario.evento(id, Cenario.organizadorId());
    }

    @Override
    protected Evento agregadoAlterado(IdEvento id) {
        return Cenario.eventoPublicado(id, Cenario.organizadorId());
    }

    @Override
    protected IdEvento idDe(Evento evento) {
        return evento.id();
    }

    @Override
    protected String marcaDe(Evento evento) {
        return evento.situacao().name();
    }

    @Override
    protected IdEvento primeiroId() {
        return Cenario.eventoId();
    }

    @Override
    protected IdEvento segundoId() {
        return Cenario.outroEventoId();
    }

    @Test
    @DisplayName("RF-10: a consulta pública traz publicado e encerrado, e não traz rascunho")
    void listaVisiveisPublicamente() {
        EventoRepository repositorio = repositorio();
        repositorio.guardar(Cenario.eventoPublicado(Cenario.eventoId(), Cenario.organizadorId()));
        repositorio.guardar(Cenario.evento(Cenario.outroEventoId(), Cenario.organizadorId()));

        List<Evento> visiveis = repositorio.listarVisiveisPublicamente();

        assertEquals(1, visiveis.size());
        assertEquals(Cenario.eventoId(), visiveis.get(0).id());
    }

    @Test
    @DisplayName("evento encerrado continua consultável — a cláusula IN vem de SituacaoDoEvento.publicas()")
    void encerradoContinuaVisivel() {
        EventoRepository repositorio = repositorio();
        repositorio.guardar(Evento.reconstituir(
                Cenario.eventoId(),
                Cenario.organizadorId(),
                new TituloDoEvento("Semana de Sistemas de Informação"),
                new DescricaoDoEvento("Edição já encerrada."),
                Cenario.periodo(),
                ModalidadeDoEvento.PRESENCIAL,
                new LocalDoEvento("Campus Central"),
                null,
                null,
                SituacaoDoEvento.ENCERRADO));

        assertEquals(1, repositorio.listarVisiveisPublicamente().size());
    }

    @Test
    @DisplayName("RF-06: o organizador vê os seus eventos")
    void listaDoOrganizador() {
        EventoRepository repositorio = repositorio();
        repositorio.guardar(Cenario.evento(Cenario.eventoId(), Cenario.organizadorId()));

        assertEquals(1, repositorio.listarDoOrganizador(Cenario.organizadorId()).size());
        assertTrue(repositorio.listarDoOrganizador(Cenario.participanteId()).isEmpty());
    }

    @Test
    @DisplayName("o período volta do banco com o mesmo fuso e os mesmos instantes")
    void periodoSobreviveAoIdaEVolta() {
        EventoRepository repositorio = repositorio();
        Evento original = Cenario.evento(Cenario.eventoId(), Cenario.organizadorId());
        repositorio.guardar(original);

        Evento recuperado = repositorio.buscarPorId(Cenario.eventoId()).orElseThrow();

        assertEquals(original.periodo(), recuperado.periodo());
        assertEquals(
                original.periodo().inicio().getZone(),
                recuperado.periodo().inicio().getZone(),
                "o fuso tem de ser recomposto: sem ele, 9h em São Paulo viraria 9h em UTC");
        assertEquals(original.organizadorId(), recuperado.organizadorId());
    }
}
