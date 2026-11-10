package br.ueg.eventos.aplicacao.porta;

import java.util.List;
import java.util.Optional;

/**
 * O que toda porta de repositório precisa oferecer.
 *
 * <h2>Por que existe um contrato comum</h2>
 *
 * <p>As seis portas compartilham quatro operações — guardar, buscar, verificar existência e
 * listar — com a mesma semântica. Repeti-las seis vezes convidaria a divergirem: uma
 * implementação trataria o guardar repetido como duplicação, outra como substituição, e o
 * sistema passaria a depender de qual repositório foi chamado.</p>
 *
 * <p>Cada porta específica **acrescenta** as consultas de que o seu caso de uso precisa.
 * Este contrato é o piso, não o teto — e não é um CRUD genérico: não há `deletar`, porque
 * nenhum requisito obrigatório apaga agregado, e não haverá até que algum peça.</p>
 *
 * <h2>Invariante que vale para toda implementação</h2>
 *
 * <p><b>{@code guardar} é idempotente.</b> Guardar duas vezes o mesmo agregado substitui,
 * não acrescenta. É o que RNF-11 exige — "operações críticas não podem produzir duplicidade
 * por repetição acidental" — e é a mesma decisão que o domínio já tomou em
 * {@code ControleDeVagas}.</p>
 *
 * <p>O teste {@code ContratoDeRepositorioTest} fixa essa e as demais garantias. Tanto o
 * adaptador em memória quanto o futuro adaptador JDBC passam por ele.</p>
 *
 * @param <T>  o agregado
 * @param <ID> o identificador do agregado
 */
public interface Repositorio<T, ID> {

    /** Guarda o agregado. Chamar de novo com o mesmo identificador substitui. */
    void guardar(T agregado);

    Optional<T> buscarPorId(ID id);

    boolean existePorId(ID id);

    /** Todos os agregados, em lista somente leitura. */
    List<T> listarTodos();
}
