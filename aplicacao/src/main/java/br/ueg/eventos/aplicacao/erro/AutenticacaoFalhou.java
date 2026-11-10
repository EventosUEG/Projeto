package br.ueg.eventos.aplicacao.erro;

/**
 * Não foi possível confirmar quem é — HTTP 401.
 *
 * <h2>Uma mensagem só, de propósito</h2>
 *
 * <p>E-mail inexistente, senha errada, conta sem credencial e argumento vazio produzem este
 * mesmo erro com o mesmo texto. Mensagens distintas transformariam a autenticação num
 * verificador de e-mails cadastrados: bastaria comparar as respostas para descobrir quem tem
 * conta. Para quem de fato errou a senha, saber "credenciais inválidas" basta — a pessoa já
 * conhece o próprio e-mail.</p>
 */
public class AutenticacaoFalhou extends ErroDeAplicacao {

    public static final String MENSAGEM = "Credenciais inválidas.";

    public AutenticacaoFalhou() {
        super(MENSAGEM);
    }
}
