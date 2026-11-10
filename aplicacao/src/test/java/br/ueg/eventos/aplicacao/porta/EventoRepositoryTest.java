package br.ueg.eventos.aplicacao.porta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.aplicacao.porta.memoria.EventoEmMemoria;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.evento.Evento;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Porta de evento — Augusto (tarefa A-2).
 *
 * <p>Duas consultas, cada uma de um caso de uso obrigatório: o site público lista o que
 * está visível (RF-10) e o organizador vê os eventos que administra (RF-06). A pergunta
 * "está visível?" não é reimplementada aqui — quem responde é
 * {@code Evento.estaVisivelPublicamente()}, no domínio.</p>
 */
class EventoRepositoryTest extends ContratoDeRepositorioTest<Evento, IdEvento> {

    private EventoRepository repositorio() {
        return new EventoEmMemoria();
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
    protected IdEvento primeiroId() {
        return Cenario.eventoId();
    }

    @Override
    protected IdEvento segundoId() {
        return Cenario.outroEventoId();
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


    @Test
    @DisplayName("RF-10: o site lista apenas os eventos visíveis publicamente")
    void listaSomenteOsVisiveis() {
        EventoRepository repositorio = repositorio();
        Evento publicado = Cenario.eventoPublicado(Cenario.eventoId(), Cenario.organizadorId());
        Evento rascunho = Cenario.evento(Cenario.outroEventoId(), Cenario.organizadorId());
        repositorio.guardar(publicado);
        repositorio.guardar(rascunho);

        assertEquals(List.of(publicado), repositorio.listarVisiveisPublicamente());
    }

    @Test
    @DisplayName("RF-06: o organizador vê os seus eventos, e só os seus")
    void listaPorOrganizador() {
        EventoRepository repositorio = repositorio();
        Evento meu = Cenario.evento(Cenario.eventoId(), Cenario.organizadorId());
        Evento deOutraPessoa = Cenario.evento(Cenario.outroEventoId(), Cenario.participanteId());
        repositorio.guardar(meu);
        repositorio.guardar(deOutraPessoa);

        assertEquals(List.of(meu), repositorio.listarDoOrganizador(Cenario.organizadorId()));
        assertEquals(List.of(deOutraPessoa), repositorio.listarDoOrganizador(Cenario.participanteId()));
    }

    @Test
    @DisplayName("as listagens são somente leitura e recusam organizador nulo")
    void listagensProtegidas() {
        EventoRepository repositorio = repositorio();
        repositorio.guardar(Cenario.eventoPublicado(Cenario.eventoId(), Cenario.organizadorId()));

        assertThrows(
                UnsupportedOperationException.class, () -> repositorio.listarVisiveisPublicamente().clear());
        assertThrows(ValorInvalido.class, () -> repositorio.listarDoOrganizador(null));
        assertTrue(repositorio.listarDoOrganizador(Cenario.outroParticipanteId()).isEmpty());
    }
}
