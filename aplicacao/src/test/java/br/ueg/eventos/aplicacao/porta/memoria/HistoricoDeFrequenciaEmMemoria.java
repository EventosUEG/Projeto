package br.ueg.eventos.aplicacao.porta.memoria;

import static br.ueg.eventos.aplicacao.porta.Argumento.exigir;

import br.ueg.eventos.aplicacao.porta.HistoricoDeFrequenciaRepository;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.frequencia.ChaveDeFrequencia;
import br.ueg.eventos.dominio.frequencia.HistoricoDeFrequencia;
import java.util.List;

/**
 * {@link HistoricoDeFrequenciaRepository} em memória — tarefa A-6.
 *
 * <p>A chave vem de {@code HistoricoDeFrequencia.chave()}, o que significa que não há como
 * guardar o histórico de uma pessoa sob a chave de outra. Antes da decisão E-06 o agregado não
 * tinha chave, e este adaptador teria de recebê-la por parâmetro — abrindo justamente essa
 * possibilidade.</p>
 *
 * <p>Nenhuma situação de presença é calculada aqui. Presença é resultado de
 * {@code calcularSituacao(politica)}, e quem escolhe a política é a atividade.</p>
 */
public final class HistoricoDeFrequenciaEmMemoria
        extends RepositorioEmMemoria<HistoricoDeFrequencia, ChaveDeFrequencia>
        implements HistoricoDeFrequenciaRepository {

    public HistoricoDeFrequenciaEmMemoria() {
        super("histórico de frequência", HistoricoDeFrequencia::chave);
    }

    @Override
    public List<HistoricoDeFrequencia> listarDaAtividade(IdAtividade atividadeId) {
        exigir(atividadeId, "O relatório de presença exige a atividade.");
        return filtrar(historico -> atividadeId.equals(historico.chave().atividadeId()));
    }
}
