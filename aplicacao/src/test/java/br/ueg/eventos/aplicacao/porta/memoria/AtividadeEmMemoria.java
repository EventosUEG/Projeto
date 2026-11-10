package br.ueg.eventos.aplicacao.porta.memoria;

import static br.ueg.eventos.aplicacao.porta.Argumento.exigir;

import br.ueg.eventos.aplicacao.porta.AtividadeRepository;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.programacao.Atividade;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * {@link AtividadeRepository} em memória — tarefa A-6.
 *
 * <p>{@link #listarPorIds(Collection)} devolve as encontradas e omite as ausentes, sem
 * reclamar. É a semântica certa para o uso que a decisão E-03 faz dela: o caso de uso de
 * inscrição quer as atividades que existem para checar conflito, e uma atividade removida não
 * é conflito com nada.</p>
 */
public final class AtividadeEmMemoria extends RepositorioEmMemoria<Atividade, IdAtividade>
        implements AtividadeRepository {

    public AtividadeEmMemoria() {
        super("atividade", Atividade::id);
    }

    @Override
    public List<Atividade> listarDoEvento(IdEvento eventoId) {
        exigir(eventoId, "A consulta da programação exige o evento.");
        return filtrar(atividade -> eventoId.equals(atividade.eventoId()));
    }

    @Override
    public List<Atividade> listarPorIds(Collection<IdAtividade> ids) {
        exigir(ids, "A consulta por identificadores exige o conjunto de identificadores.");
        Set<IdAtividade> procurados = Set.copyOf(ids);
        return filtrar(atividade -> procurados.contains(atividade.id()));
    }
}
