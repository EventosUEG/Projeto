package br.ueg.eventos.aplicacao.porta;

import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.programacao.Atividade;
import java.util.Collection;
import java.util.List;

/**
 * Porta de saída para atividades — dono: Israell (tarefa A-3).
 *
 * <p>Duas consultas:</p>
 *
 * <ul>
 *   <li>{@link #listarDoEvento(IdEvento)} — RF-11, a programação de um evento;</li>
 *   <li>{@link #listarPorIds(Collection)} — decisão E-03, o caso de uso de inscrição carrega
 *       as atividades em que a pessoa já está inscrita para aplicar
 *       {@code PoliticaDeConflito} antes de confirmar.</li>
 * </ul>
 *
 * <p>A segunda recebe um conjunto em vez de um identificador por vez de propósito. Com
 * consulta unitária, verificar conflito contra cinco inscrições custaria cinco viagens ao
 * banco; RNF-10 fala de 100 atividades, e esse padrão degrada rápido. A porta é pequena, mas
 * não ao ponto de forçar o caso de uso a um laço de consultas.</p>
 *
 * <p>Filtro e ordenação da programação — RF-12 — não estão aqui. Eles vivem em
 * {@code programacao.FiltroDeProgramacao} e {@code Programacao}, que operam sobre a lista já
 * carregada. Repetir esse filtro em SQL criaria duas implementações da mesma regra.</p>
 */
public interface AtividadeRepository extends Repositorio<Atividade, IdAtividade> {

    /** RF-11: as atividades deste evento. */
    List<Atividade> listarDoEvento(IdEvento eventoId);

    /** E-03: as atividades destes identificadores, numa consulta. Ausentes são omitidas. */
    List<Atividade> listarPorIds(Collection<IdAtividade> ids);
}
