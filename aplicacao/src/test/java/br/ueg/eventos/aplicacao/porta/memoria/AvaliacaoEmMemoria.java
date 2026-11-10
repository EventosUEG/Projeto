package br.ueg.eventos.aplicacao.porta.memoria;

import static br.ueg.eventos.aplicacao.porta.Argumento.exigir;

import br.ueg.eventos.aplicacao.porta.AvaliacaoRepository;
import br.ueg.eventos.dominio.avaliacao.Questionario;
import br.ueg.eventos.dominio.comum.IdAtividade;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * {@link AvaliacaoRepository} em memória — tarefa A-6.
 *
 * <p>A chave é lida de {@code questionario.atividade().id()}. Guardar duas vezes a mesma
 * atividade substitui, o que é a leitura literal de RN-14: uma avaliação por atividade.</p>
 */
public final class AvaliacaoEmMemoria extends RepositorioEmMemoria<Questionario, IdAtividade>
        implements AvaliacaoRepository {

    public AvaliacaoEmMemoria() {
        super("questionário", questionario -> questionario.atividade().id());
    }

    @Override
    public List<Questionario> listarPorAtividades(Collection<IdAtividade> atividadeIds) {
        exigir(atividadeIds, "A consulta por atividades exige o conjunto de identificadores.");
        Set<IdAtividade> procuradas = Set.copyOf(atividadeIds);
        return filtrar(questionario -> procuradas.contains(questionario.atividade().id()));
    }
}
