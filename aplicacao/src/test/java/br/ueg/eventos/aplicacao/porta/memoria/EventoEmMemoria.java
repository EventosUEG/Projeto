package br.ueg.eventos.aplicacao.porta.memoria;

import static br.ueg.eventos.aplicacao.porta.Argumento.exigir;

import br.ueg.eventos.aplicacao.porta.EventoRepository;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.evento.Evento;
import java.util.List;

/**
 * {@link EventoRepository} em memória — tarefa A-6.
 *
 * <p>A visibilidade pública é perguntada ao agregado, não recalculada: quem decide é
 * {@code Evento.estaVisivelPublicamente()}. Se amanhã o evento encerrado deixar de aparecer no
 * site, muda o domínio — e este adaptador, o JDBC e o site acompanham sem edição.</p>
 */
public final class EventoEmMemoria extends RepositorioEmMemoria<Evento, IdEvento>
        implements EventoRepository {

    public EventoEmMemoria() {
        super("evento", Evento::id);
    }

    @Override
    public List<Evento> listarVisiveisPublicamente() {
        return filtrar(Evento::estaVisivelPublicamente);
    }

    @Override
    public List<Evento> listarDoOrganizador(IdUsuario organizadorId) {
        exigir(organizadorId, "A consulta por organizador exige o organizador.");
        return filtrar(evento -> organizadorId.equals(evento.organizadorId()));
    }
}
