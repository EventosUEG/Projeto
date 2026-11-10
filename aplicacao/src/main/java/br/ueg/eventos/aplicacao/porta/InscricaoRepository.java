package br.ueg.eventos.aplicacao.porta;

import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.inscricao.IdInscricao;
import br.ueg.eventos.dominio.inscricao.Inscricao;
import java.util.List;

/**
 * Porta de saída para inscrições — dona: Rebeca (tarefa A-4).
 *
 * <p>Quatro consultas, uma por regra obrigatória:</p>
 *
 * <ul>
 *   <li>{@link #listarConfirmadasDoParticipante(IdUsuario, IdEvento)} — RF-17 e RN-08: a
 *       agenda pessoal <b>deriva</b> das inscrições confirmadas. Pela decisão E-02 ela não
 *       tem outra fonte, então esta consulta é o insumo único da agenda;</li>
 *   <li>{@link #existeConfirmadaNoEvento(IdUsuario, IdEvento)} — RN-05;</li>
 *   <li>{@link #existeConfirmadaNaAtividade(IdUsuario, IdAtividade)} — RN-06;</li>
 *   <li>{@link #listarConfirmadasDaAtividade(IdAtividade)} — o {@code ControleDeVagas} de uma
 *       atividade precisa ser reconstruído quando o sistema sobe.</li>
 * </ul>
 *
 * <p><b>Por que a última devolve inscrições e não uma contagem.</b>
 * {@code ControleDeVagas.reservar} recebe {@code IdInscricao} e mantém um conjunto — é assim
 * que ele é idempotente, atendendo RNF-11. Reconstruí-lo a partir de um número perderia
 * exatamente a informação que dá essa garantia: com uma contagem, reprocessar a mesma
 * inscrição consumiria vaga de novo.</p>
 *
 * <p>Quem define "confirmada" é {@code Inscricao.estaConfirmada()}. A porta aplica o critério
 * do domínio; não o reescreve.</p>
 */
public interface InscricaoRepository extends Repositorio<Inscricao, IdInscricao> {

    /** RF-17 / RN-08: insumo da agenda pessoal deste participante neste evento. */
    List<Inscricao> listarConfirmadasDoParticipante(IdUsuario participanteId, IdEvento eventoId);

    /** RN-05: esta pessoa já tem inscrição confirmada neste evento? */
    boolean existeConfirmadaNoEvento(IdUsuario participanteId, IdEvento eventoId);

    /** RN-06: esta pessoa já tem inscrição confirmada nesta atividade? */
    boolean existeConfirmadaNaAtividade(IdUsuario participanteId, IdAtividade atividadeId);

    /** Insumo para reconstruir o {@code ControleDeVagas} da atividade. */
    List<Inscricao> listarConfirmadasDaAtividade(IdAtividade atividadeId);

    /**
     * RF-29 — <b>todas</b> as inscrições do evento, em qualquer situação.
     *
     * <h2>Por que esta não filtra, sendo que as outras quatro filtram</h2>
     *
     * <p>As outras existem para <b>decidir</b>: vaga, repetição, agenda. Para decidir, só a
     * inscrição confirmada conta — uma cancelada não ocupa lugar nem impede nova inscrição.</p>
     *
     * <p>Esta existe para <b>relatar</b>, e relatar só o que deu certo é esconder metade do
     * que aconteceu. O critério de RF-29 pede a coluna "situação", que com filtro teria um
     * único valor possível; e RN-12 exige rastreabilidade do cancelamento, que é justamente o
     * que se consulta aqui.</p>
     */
    List<Inscricao> listarDoEvento(IdEvento eventoId);
}
