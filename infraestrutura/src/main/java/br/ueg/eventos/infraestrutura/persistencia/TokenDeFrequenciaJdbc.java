package br.ueg.eventos.infraestrutura.persistencia;

import br.ueg.eventos.aplicacao.porta.TokenDeFrequenciaRepository;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.frequencia.TokenDeFrequencia;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Timestamp;
import java.util.Optional;

/**
 * Tokens de frequência emitidos, em MariaDB — decisão **D-05**. Dona: Rebeca.
 *
 * <p>Não estende {@code RepositorioJdbc} porque não é um {@code Repositorio<T, ID>}: não guarda
 * agregado nem tem identificador único de negócio. É uma porta de serviço com três operações
 * próprias, como {@code ServicoDeSenha} e {@code GeradorDeToken}.</p>
 */
public final class TokenDeFrequenciaJdbc implements TokenDeFrequenciaRepository {

    private final FonteDeConexao fonte;

    public TokenDeFrequenciaJdbc(FonteDeConexao fonte) {
        this.fonte = fonte;
    }

    @Override
    public void guardar(IdAtividade atividadeId, TokenDeFrequencia token) {
        String comando = """
                INSERT INTO token_frequencia (valor, atividade_id, expira_em)
                VALUES (?, ?, ?)""";

        try (Connection conexao = fonte.abrir();
                PreparedStatement escrita = conexao.prepareStatement(comando)) {

            escrita.setString(1, token.valor());
            escrita.setString(2, atividadeId.valor().toString());
            escrita.setTimestamp(3, Timestamp.from(token.expiraEm()));
            escrita.executeUpdate();

        } catch (SQLException falha) {
            throw new ErroDePersistencia("Falha ao guardar o token de frequência.", falha);
        }
    }

    @Override
    public Optional<TokenDeFrequencia> buscar(IdAtividade atividadeId, String valor) {
        if (valor == null || valor.isBlank()) {
            return Optional.empty();
        }

        // A atividade entra no WHERE, e nao e conferida depois em Java: assim um token de outra
        // atividade simplesmente nao e encontrado, e nao existe caminho em que a conferencia
        // seja esquecida.
        String consulta = """
                SELECT valor, expira_em
                  FROM token_frequencia
                 WHERE valor = ? AND atividade_id = ?""";

        try (Connection conexao = fonte.abrir();
                PreparedStatement leitura = conexao.prepareStatement(consulta)) {

            leitura.setString(1, valor);
            leitura.setString(2, atividadeId.valor().toString());

            try (ResultSet linha = leitura.executeQuery()) {
                if (!linha.next()) {
                    return Optional.empty();
                }
                return Optional.of(new TokenDeFrequencia(
                        linha.getString("valor"),
                        linha.getTimestamp("expira_em").toInstant()));
            }

        } catch (SQLException falha) {
            throw new ErroDePersistencia("Falha ao consultar o token de frequência.", falha);
        }
    }

    /**
     * {@inheritDoc}
     *
     * <h2>A chave primária é quem responde</h2>
     *
     * <p>A implementação tenta <b>inserir</b> e trata a violação da chave primária como "já
     * consumido". Consultar antes de inserir pareceria mais claro e teria uma janela entre a
     * consulta e a escrita: duas leituras simultâneas do mesmo código passariam as duas pela
     * consulta, e as duas marcariam presença — exatamente a duplicidade que RNF-11 proíbe.</p>
     *
     * <p>Aqui a atomicidade não é uma escolha de código, é uma garantia do banco.</p>
     */
    @Override
    public boolean consumir(String valor, IdUsuario participanteId) {
        String comando = """
                INSERT INTO consumo_de_token (valor, participante_id)
                VALUES (?, ?)""";

        try (Connection conexao = fonte.abrir();
                PreparedStatement escrita = conexao.prepareStatement(comando)) {

            escrita.setString(1, valor);
            escrita.setString(2, participanteId.valor().toString());
            escrita.executeUpdate();
            return true;

        } catch (SQLIntegrityConstraintViolationException jaConsumido) {
            return false;
        } catch (SQLException falha) {
            throw new ErroDePersistencia("Falha ao registrar o consumo do token.", falha);
        }
    }
}
