package br.ueg.eventos.aplicacao.porta;

import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.evento.Evento;
import java.util.List;

/**
 * Porta de saída para eventos — dono: Augusto (tarefa A-2).
 *
 * <p>Duas consultas, uma para cada adaptador de entrada:</p>
 *
 * <ul>
 *   <li>{@link #listarVisiveisPublicamente()} — RF-10, o site lista eventos para quem não
 *       está autenticado;</li>
 *   <li>{@link #listarDoOrganizador(IdUsuario)} — RF-06, o organizador administra os seus.</li>
 * </ul>
 *
 * <p>"Visível publicamente" não é um critério novo inventado nesta camada: quem responde é
 * {@code Evento.estaVisivelPublicamente()}, no domínio. O adaptador em memória filtra
 * chamando esse método; o adaptador JDBC vai traduzi-lo para uma cláusula sobre a coluna de
 * situação. Se a regra mudar — hoje publicado e encerrado são visíveis —, muda num lugar só.</p>
 */
public interface EventoRepository extends Repositorio<Evento, IdEvento> {

    /** RF-10: os eventos que o público pode ver, na ordem em que foram guardados. */
    List<Evento> listarVisiveisPublicamente();

    /** RF-06: os eventos sob responsabilidade deste organizador. */
    List<Evento> listarDoOrganizador(IdUsuario organizadorId);
}
