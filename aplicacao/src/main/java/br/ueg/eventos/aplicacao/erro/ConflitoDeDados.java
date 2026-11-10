package br.ueg.eventos.aplicacao.erro;

/**
 * O pedido é válido em si, mas colide com o que já existe — HTTP 409.
 *
 * <p>Exemplo canônico: RN-01, e-mail já cadastrado. O {@code Email} é perfeitamente válido;
 * o problema é que outra conta já o usa, e isso só se sabe consultando a coleção.</p>
 */
public class ConflitoDeDados extends ErroDeAplicacao {

    public ConflitoDeDados(String mensagem) {
        super(mensagem);
    }
}
