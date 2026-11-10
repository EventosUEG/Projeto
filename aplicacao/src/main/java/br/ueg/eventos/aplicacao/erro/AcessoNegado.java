package br.ueg.eventos.aplicacao.erro;

import br.ueg.eventos.dominio.usuario.OperacaoProtegida;

/**
 * Sabe-se quem é, mas o perfil não permite — HTTP 403. RNF-06.
 *
 * <p>A mensagem nomeia a operação porque aqui a identidade já está confirmada: dizer o que
 * faltou não revela nada que a pessoa autenticada não pudesse descobrir tentando.</p>
 */
public class AcessoNegado extends ErroDeAplicacao {

    public AcessoNegado(OperacaoProtegida operacao) {
        super("O perfil deste usuário não permite a operação " + operacao.name() + ".");
    }

    public AcessoNegado(String mensagem) {
        super(mensagem);
    }
}
