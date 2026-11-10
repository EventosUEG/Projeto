package br.ueg.eventos.aplicacao.porta.memoria;

import static br.ueg.eventos.aplicacao.porta.Argumento.exigir;

import br.ueg.eventos.aplicacao.porta.Repositorio;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Base dos seis adaptadores em memória da tarefa A-6.
 *
 * <h2>Para que serve</h2>
 *
 * <p>Sem ela, os quatro integrantes ficariam parados esperando o esquema do banco (A-9) e os
 * adaptadores JDBC (B-1t a B-4t) para escrever o primeiro caso de uso. Com ela, o caso de uso
 * é escrito e testado desde já, contra as portas — que é exatamente o que a arquitetura
 * hexagonal promete e o que ROO-09 precisa evidenciar.</p>
 *
 * <h2>Duas escolhas que não são acidentais</h2>
 *
 * <p><b>{@link LinkedHashMap}.</b> A ordem de inserção é preservada, então as listagens são
 * determinísticas e os testes podem comparar listas inteiras em vez de conjuntos. O adaptador
 * JDBC precisará de {@code ORDER BY} explícito para manter essa garantia — está anotado aqui
 * porque é o tipo de diferença que só aparece em produção.</p>
 *
 * <p><b>A identidade é extraída do agregado</b>, por uma função informada pela subclasse, e
 * nunca passada à parte em {@code guardar}. É isso que torna a escrita idempotente sem
 * esforço — a mesma chave sempre substitui — e que impede guardar um agregado sob uma chave
 * que não é a dele. RNF-11 pede exatamente esse comportamento.</p>
 *
 * <p>Nenhuma regra de negócio aqui: este adaptador guarda e devolve.</p>
 *
 * @param <T>  o agregado
 * @param <ID> a identidade do agregado
 */
abstract class RepositorioEmMemoria<T, ID> implements Repositorio<T, ID> {

    private final Map<ID, T> guardados = new LinkedHashMap<>();
    private final Function<T, ID> identidade;
    private final String nome;

    RepositorioEmMemoria(String nome, Function<T, ID> identidade) {
        this.nome = nome;
        this.identidade = identidade;
    }

    @Override
    public final void guardar(T agregado) {
        exigir(agregado, "Não é possível guardar " + nome + " nulo.");
        guardados.put(identidade.apply(agregado), agregado);
    }

    @Override
    public final Optional<T> buscarPorId(ID id) {
        return Optional.ofNullable(guardados.get(exigirId(id)));
    }

    @Override
    public final boolean existePorId(ID id) {
        return guardados.containsKey(exigirId(id));
    }

    @Override
    public final List<T> listarTodos() {
        return List.copyOf(guardados.values());
    }

    /** Os agregados que satisfazem o critério, na ordem em que foram guardados. */
    protected final List<T> filtrar(Predicate<T> criterio) {
        List<T> encontrados = new ArrayList<>();
        for (T agregado : guardados.values()) {
            if (criterio.test(agregado)) {
                encontrados.add(agregado);
            }
        }
        return List.copyOf(encontrados);
    }

    protected final ID exigirId(ID id) {
        return exigir(id, "A consulta de " + nome + " exige o identificador.");
    }
}
