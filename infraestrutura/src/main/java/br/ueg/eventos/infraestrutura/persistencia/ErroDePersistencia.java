package br.ueg.eventos.infraestrutura.persistencia;

/**
 * Falha de infraestrutura ao ler ou gravar.
 *
 * <p>Existe para que {@code SQLException}, que é marcada, não obrigue as portas de
 * {@code aplicacao} a declararem {@code throws SQLException} — o que faria a camada de dentro
 * falar de JDBC e desmontaria a inversão de dependência inteira.</p>
 *
 * <p>Ela é deliberadamente <b>distinta</b> de {@code ErroDeDominio} e de
 * {@code ErroDeAplicacao}: "o banco caiu" não é a mesma coisa que "este e-mail já existe", e a
 * borda precisa dessa diferença para responder 500 num caso e 409 no outro. A causa original
 * vai junto, para que o diagnóstico não se perca.</p>
 */
public class ErroDePersistencia extends RuntimeException {

    public ErroDePersistencia(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
