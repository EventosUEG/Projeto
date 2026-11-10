package br.ueg.eventos.api;

import br.ueg.eventos.aplicacao.erro.AcessoNegado;
import br.ueg.eventos.aplicacao.erro.AutenticacaoFalhou;
import br.ueg.eventos.aplicacao.erro.ConflitoDeDados;
import br.ueg.eventos.aplicacao.erro.RecursoNaoEncontrado;
import br.ueg.eventos.dominio.comum.ErroDeDominio;
import br.ueg.eventos.infraestrutura.persistencia.ErroDePersistencia;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.util.Map;

/**
 * Traduz exceção em código HTTP — RNF-07 e RNF-14.
 *
 * <h2>A tradução é por tipo, e é por isso que os tipos existem</h2>
 *
 * <p>Cada erro vira o código que descreve o que aconteceu, sem que nenhuma rota precise tratar
 * erro. Esta é a razão prática de {@code ErroDeAplicacao} ser uma hierarquia em vez de um tipo
 * só: com um tipo só, esta tabela viraria comparação de mensagem — que quebra no dia em que
 * alguém melhorar um texto.</p>
 *
 * <table border="1">
 *   <caption>Tradução</caption>
 *   <tr><th>Erro</th><th>HTTP</th><th>Significado</th></tr>
 *   <tr><td>{@code ErroDeDominio}</td><td>400</td><td>o pedido viola uma invariante</td></tr>
 *   <tr><td>{@link AutenticacaoFalhou}</td><td>401</td><td>não sei quem é você</td></tr>
 *   <tr><td>{@link AcessoNegado}</td><td>403</td><td>sei quem é, e não pode</td></tr>
 *   <tr><td>{@link RecursoNaoEncontrado}</td><td>404</td><td>não existe, ou não é seu</td></tr>
 *   <tr><td>{@link ConflitoDeDados}</td><td>409</td><td>colide com o que já existe</td></tr>
 *   <tr><td>{@link ErroDePersistencia}</td><td>500</td><td>o banco falhou</td></tr>
 * </table>
 *
 * <h2>RNF-14: o que vai no corpo da resposta</h2>
 *
 * <p>Das falhas de negócio vai a mensagem, que é escrita para quem usa e não revela estrutura
 * interna — RNF-07 pede mensagem clara. Da falha de <b>infraestrutura</b> vai um texto genérico:
 * a mensagem original do banco pode conter nome de tabela, de coluna e trecho de SQL, e isso é
 * mapa para quem quiser atacar. O detalhe fica no log do servidor, que é onde a equipe olha.</p>
 */
final class TradutorDeErros {

    private TradutorDeErros() {
    }

    static void registrarEm(Javalin api) {
        api.exception(AutenticacaoFalhou.class, (erro, contexto) -> responder(contexto, 401, erro.getMessage()));
        api.exception(AcessoNegado.class, (erro, contexto) -> responder(contexto, 403, erro.getMessage()));
        api.exception(RecursoNaoEncontrado.class, (erro, contexto) -> responder(contexto, 404, erro.getMessage()));
        api.exception(ConflitoDeDados.class, (erro, contexto) -> responder(contexto, 409, erro.getMessage()));

        // Toda excecao do dominio vira 400: elas descrevem pedido invalido, e a mensagem delas
        // foi escrita em portugues para quem usa o sistema (ROO-11).
        api.exception(ErroDeDominio.class, (erro, contexto) -> responder(contexto, 400, erro.getMessage()));

        api.exception(IllegalArgumentException.class,
                (erro, contexto) -> responder(contexto, 400, "Requisição malformada."));

        api.exception(ErroDePersistencia.class, (erro, contexto) -> {
            erro.printStackTrace();
            responder(contexto, 500, "Falha ao acessar os dados. Tente novamente.");
        });
    }

    private static void responder(Context contexto, int codigo, String mensagem) {
        contexto.status(codigo).json(Map.of("erro", mensagem == null ? "" : mensagem));
    }
}
