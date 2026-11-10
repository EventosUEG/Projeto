package br.ueg.eventos.aplicacao.erro;

/**
 * O identificador informado não corresponde a nada — HTTP 404.
 *
 * <p>Sempre que um caso de uso precisa carregar um agregado para operar sobre ele, a ausência
 * é este erro. Devolver {@code null} ou um {@code Optional} vazio para a borda transferiria a
 * decisão de "o que fazer quando não existe" para cada adaptador, e cada um responderia
 * diferente.</p>
 */
public class RecursoNaoEncontrado extends ErroDeAplicacao {

    public RecursoNaoEncontrado(String mensagem) {
        super(mensagem);
    }
}
