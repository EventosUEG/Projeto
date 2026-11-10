package br.ueg.eventos.aplicacao.porta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.dominio.comum.ValorInvalido;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrato que <b>toda</b> implementação de repositório precisa cumprir.
 *
 * <h2>Por que este teste é abstrato</h2>
 *
 * <p>O adaptador em memória da tarefa A-6 e os adaptadores JDBC das tarefas B-1t a B-4t
 * estendem esta classe e passam exatamente nos mesmos testes. É isso que torna o trabalho da
 * semana 6 rede de segurança para a semana 7, em vez de código descartável: quando o JDBC
 * entrou, ele já tinha um contrato a cumprir.</p>
 *
 * <p><b>RNF-11 — operações críticas não podem duplicar por repetição acidental.</b> Guardar
 * duas vezes o mesmo agregado não cria duas linhas: substitui. É a mesma decisão que o domínio
 * já tomou em {@code ControleDeVagas}, onde reservar duas vezes com o mesmo identificador não
 * consome duas vagas.</p>
 *
 * <h2>Por que o contrato não compara agregados com {@code equals}</h2>
 *
 * <p>A primeira versão deste arquivo comparava {@code Optional.of(agregado)} com o que voltava
 * da busca. Passava — mas por um motivo errado: o adaptador em memória devolve <b>a mesma
 * instância</b> que recebeu, então a comparação caía em igualdade por referência. As raízes de
 * agregado deste projeto não sobrescrevem {@code equals}, e não devem: são entidades mutáveis,
 * cuja identidade é o identificador, não o conteúdo.</p>
 *
 * <p>O adaptador JDBC monta um objeto novo a cada leitura, e os dois testes que dependiam
 * disso falharam assim que ele apareceu — que é exatamente o serviço que um teste de contrato
 * presta. A correção foi trocar a comparação por duas perguntas que qualquer implementação
 * honesta responde igual:</p>
 *
 * <ul>
 *   <li><b>identidade</b> — o que voltou tem o identificador pedido? ({@link #idDe})</li>
 *   <li><b>estado</b> — o que voltou preserva o que havia sido gravado? ({@link #marcaDe})</li>
 * </ul>
 *
 * <p>A segunda pergunta deixou o contrato <i>mais</i> forte do que era: ela prova que o
 * adaptador persiste conteúdo, e não apenas que devolve algum objeto. O adaptador em memória
 * acertava isso de graça; o JDBC precisa realmente gravar e reler cada coluna.</p>
 *
 * @param <T>  o agregado
 * @param <ID> o identificador do agregado
 */
public abstract class ContratoDeRepositorioTest<T, ID> {

    /** Uma instância limpa do repositório sob teste. */
    protected abstract Repositorio<T, ID> repositorioVazio();

    /** Um agregado válido, com o identificador informado. */
    protected abstract T agregadoCom(ID id);

    /**
     * O <b>mesmo</b> identificador, com estado observavelmente diferente de
     * {@link #agregadoCom}. É o que permite verificar que guardar de novo substitui de
     * verdade, em vez de apenas não duplicar.
     */
    protected abstract T agregadoAlterado(ID id);

    /** A identidade do agregado, lida do próprio agregado. */
    protected abstract ID idDe(T agregado);

    /**
     * Um traço observável do estado, que difere entre {@link #agregadoCom} e
     * {@link #agregadoAlterado}.
     */
    protected abstract String marcaDe(T agregado);

    /** Dois identificadores distintos e estáveis. */
    protected abstract ID primeiroId();

    protected abstract ID segundoId();

    @Test
    @DisplayName("repositório novo não encontra nada")
    void vazioNaoEncontra() {
        assertTrue(repositorioVazio().buscarPorId(primeiroId()).isEmpty());
    }

    @Test
    @DisplayName("o que foi guardado é encontrado pelo identificador, com o estado que tinha")
    void guardaEEncontra() {
        Repositorio<T, ID> repositorio = repositorioVazio();
        T agregado = agregadoCom(primeiroId());

        repositorio.guardar(agregado);

        T recuperado = repositorio.buscarPorId(primeiroId()).orElseThrow();
        assertEquals(primeiroId(), idDe(recuperado));
        assertEquals(marcaDe(agregado), marcaDe(recuperado));
    }

    @Test
    @DisplayName("guardar duas vezes o mesmo agregado não duplica — RNF-11")
    void guardarEhIdempotente() {
        Repositorio<T, ID> repositorio = repositorioVazio();
        T agregado = agregadoCom(primeiroId());

        repositorio.guardar(agregado);
        repositorio.guardar(agregado);

        assertEquals(1, repositorio.listarTodos().size());
    }

    @Test
    @DisplayName("guardar de novo substitui o estado anterior, não acrescenta")
    void guardarSubstitui() {
        Repositorio<T, ID> repositorio = repositorioVazio();
        T original = agregadoCom(primeiroId());
        T novaVersao = agregadoAlterado(primeiroId());
        assertNotEquals(
                marcaDe(original),
                marcaDe(novaVersao),
                "o cenário precisa de duas versões distinguíveis, senão este teste não prova nada");

        repositorio.guardar(original);
        repositorio.guardar(novaVersao);

        assertEquals(1, repositorio.listarTodos().size());
        assertEquals(marcaDe(novaVersao), marcaDe(repositorio.buscarPorId(primeiroId()).orElseThrow()));
    }

    @Test
    @DisplayName("agregados diferentes convivem")
    void agregadosDiferentesConvivem() {
        Repositorio<T, ID> repositorio = repositorioVazio();

        repositorio.guardar(agregadoCom(primeiroId()));
        repositorio.guardar(agregadoCom(segundoId()));

        assertEquals(2, repositorio.listarTodos().size());
        assertTrue(repositorio.buscarPorId(primeiroId()).isPresent());
        assertTrue(repositorio.buscarPorId(segundoId()).isPresent());
    }

    @Test
    @DisplayName("existePorId responde sem carregar o agregado")
    void existePorId() {
        Repositorio<T, ID> repositorio = repositorioVazio();
        assertFalse(repositorio.existePorId(primeiroId()));

        repositorio.guardar(agregadoCom(primeiroId()));

        assertTrue(repositorio.existePorId(primeiroId()));
    }

    @Test
    @DisplayName("a listagem devolvida é somente leitura")
    void listagemEhSomenteLeitura() {
        Repositorio<T, ID> repositorio = repositorioVazio();
        repositorio.guardar(agregadoCom(primeiroId()));

        assertThrows(UnsupportedOperationException.class, () -> repositorio.listarTodos().clear());
    }

    @Test
    @DisplayName("guardar nulo ou buscar por identificador nulo é recusado")
    void nulosSaoRecusados() {
        Repositorio<T, ID> repositorio = repositorioVazio();

        assertThrows(ValorInvalido.class, () -> repositorio.guardar(null));
        assertThrows(ValorInvalido.class, () -> repositorio.buscarPorId(null));
        assertThrows(ValorInvalido.class, () -> repositorio.existePorId(null));
    }
}
