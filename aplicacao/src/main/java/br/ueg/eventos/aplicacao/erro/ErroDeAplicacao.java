package br.ueg.eventos.aplicacao.erro;

/**
 * Base dos erros que a <b>camada de aplicação</b> produz — distintos dos erros de domínio.
 *
 * <h2>Por que não reusar {@code ErroDeDominio}</h2>
 *
 * <p>Os dois falam de coisas diferentes. {@code ValorInvalido} diz "este objeto não pode
 * existir com esses valores" — é uma invariante de um agregado, e vale sozinha. Já "este
 * e-mail já pertence a alguém" não é afirmável olhando um {@code Usuario}: depende da coleção
 * inteira, e por isso só a camada que tem repositório pode dizê-la.</p>
 *
 * <p>A separação também paga na borda. O adaptador de API precisa traduzir falha em código
 * HTTP, e a tradução é direta <b>porque</b> os tipos são distintos:</p>
 *
 * <table border="1">
 *   <caption>Tradução usada pelo adaptador de API</caption>
 *   <tr><th>Erro</th><th>HTTP</th></tr>
 *   <tr><td>{@code ValorInvalido} e demais {@code ErroDeDominio}</td><td>400</td></tr>
 *   <tr><td>{@link AutenticacaoFalhou}</td><td>401</td></tr>
 *   <tr><td>{@link AcessoNegado}</td><td>403</td></tr>
 *   <tr><td>{@link RecursoNaoEncontrado}</td><td>404</td></tr>
 *   <tr><td>{@link ConflitoDeDados}</td><td>409</td></tr>
 * </table>
 *
 * <p>Com um único tipo de erro, essa tabela viraria comparação de mensagem — que quebra
 * silenciosamente no dia em que alguém melhorar o texto.</p>
 */
public abstract class ErroDeAplicacao extends RuntimeException {

    protected ErroDeAplicacao(String mensagem) {
        super(mensagem);
    }
}
