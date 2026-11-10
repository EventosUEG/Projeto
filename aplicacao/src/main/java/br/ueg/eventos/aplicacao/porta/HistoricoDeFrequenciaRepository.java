package br.ueg.eventos.aplicacao.porta;

import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.frequencia.ChaveDeFrequencia;
import br.ueg.eventos.dominio.frequencia.HistoricoDeFrequencia;
import java.util.List;

/**
 * Porta de saída para frequência — dona: Rebeca (tarefa A-4).
 *
 * <h2>Sobre o nome — decisão E-06</h2>
 *
 * <p>As anotações da equipe previam {@code PresencaRepository}. A porta segue o agregado
 * realmente implementado, {@code HistoricoDeFrequencia}, por um motivo que não é de estilo:
 * <b>presença não é coisa que se guarda</b>. No domínio, {@code SituacaoDePresenca} é o
 * resultado de {@code HistoricoDeFrequencia.calcularSituacao(politica)} — muda quando a
 * política muda, sem que nenhum registro seja reescrito. Uma porta chamada
 * {@code PresencaRepository} prometeria persistir justamente o que é derivado, e convidaria
 * alguém a gravar uma coluna "presente" que passaria a divergir dos registros.</p>
 *
 * <h2>Sobre a chave</h2>
 *
 * <p>{@link ChaveDeFrequencia} é o par participante + atividade. Não há identificador
 * gerado, porque não existe segundo histórico da mesma pessoa na mesma atividade. A chave é
 * lida do próprio agregado, por {@code HistoricoDeFrequencia.chave()}.</p>
 *
 * <p>Uma consulta própria: {@link #listarDaAtividade(IdAtividade)}, insumo do relatório de
 * presença de RF-23. O relatório calcula a situação de cada histórico com a política da
 * atividade; a porta não calcula nada.</p>
 */
public interface HistoricoDeFrequenciaRepository
        extends Repositorio<HistoricoDeFrequencia, ChaveDeFrequencia> {

    /** RF-23: os históricos de todos os participantes desta atividade. */
    List<HistoricoDeFrequencia> listarDaAtividade(IdAtividade atividadeId);
}
