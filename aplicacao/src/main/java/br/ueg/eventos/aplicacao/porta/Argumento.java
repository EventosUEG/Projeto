package br.ueg.eventos.aplicacao.porta;

import br.ueg.eventos.dominio.comum.ValorInvalido;

/**
 * Guarda de argumento das portas.
 *
 * <p>Existe por uma decisão de comportamento: consultar um repositório com identificador
 * nulo é <b>erro de quem chama</b>, não "não encontrei". Devolver {@code Optional.empty()}
 * nesse caso esconderia o defeito — o caso de uso seguiria como se o registro não
 * existisse. O contrato exige {@code ValorInvalido}, a mesma exceção que o domínio já usa,
 * para que a camada de aplicação não invente um segundo vocabulário de erro.</p>
 *
 * <p>O adaptador JDBC das tarefas B-1t a B-4t reusa esta mesma guarda, e por isso passa nos
 * mesmos testes de contrato que o adaptador em memória.</p>
 */
public final class Argumento {

    private Argumento() {
    }

    public static <T> T exigir(T valor, String mensagem) {
        if (valor == null) {
            throw new ValorInvalido(mensagem);
        }
        return valor;
    }
}
