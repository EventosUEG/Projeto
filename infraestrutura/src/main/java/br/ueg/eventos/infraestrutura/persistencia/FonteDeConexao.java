package br.ueg.eventos.infraestrutura.persistencia;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * De onde os adaptadores JDBC tiram conexão.
 *
 * <h2>Por que existe, se {@code DriverManager} já faz isso</h2>
 *
 * <p>Porque a API precisa que várias operações de uma mesma requisição compartilhem a
 * <b>mesma</b> conexão — é assim que o cadastro grava conta e credencial dentro de uma
 * transação só. Se cada adaptador abrisse a sua, cada um estaria numa transação diferente, e
 * uma falha no meio deixaria conta sem credencial.</p>
 *
 * <p>Com a fonte como interface, {@link ConexaoDaTransacao} devolve a conexão corrente da
 * requisição e {@link FonteDeConexaoMariaDb} abre uma nova. Os adaptadores não sabem a
 * diferença — e é isso que permite testá-los fora de transação.</p>
 */
@FunctionalInterface
public interface FonteDeConexao {

    /**
     * Uma conexão pronta para uso.
     *
     * <p>Quem chama deve fechá-la com {@code try-with-resources}. Quando a fonte é uma
     * transação em curso, o {@code close} é neutralizado — ver {@link ConexaoDaTransacao}.</p>
     */
    Connection abrir() throws SQLException;
}
