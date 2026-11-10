package br.ueg.eventos.infraestrutura.persistencia;

import br.ueg.eventos.aplicacao.porta.CredencialRepository;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.usuario.Credencial;
import br.ueg.eventos.dominio.usuario.SenhaProtegida;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

/**
 * {@link CredencialRepository} sobre MariaDB — tarefa B-1t, atendendo RNF-05.
 *
 * <p>O valor gravado ja chega protegido: este adaptador nunca ve senha em texto, porque
 * {@code SenhaProtegida} e o unico tipo que atravessa a porta. O algoritmo vai numa coluna
 * propria para que credenciais criadas com esquemas diferentes convivam quando o projeto trocar
 * de algoritmo.</p>
 */
public final class CredencialJdbc extends RepositorioJdbc<Credencial, IdUsuario>
        implements CredencialRepository {

    public CredencialJdbc(FonteDeConexao fonte) {
        super(fonte, "credencial");
    }

    @Override
    public void guardar(Credencial credencial) {
        exigirAgregado(credencial);
        gravar(linha(
                "usuario_id", texto(credencial.usuarioId().valor()),
                "senha_hash", credencial.senha().valor(),
                "algoritmo", credencial.senha().algoritmo(),
                "atualizado_em", Timestamp.from(credencial.atualizadoEm())));
    }

    @Override
    protected Credencial montar(ResultSet linha) throws SQLException {
        return new Credencial(
                new IdUsuario(uuid(linha, "usuario_id")),
                new SenhaProtegida(linha.getString("algoritmo"), linha.getString("senha_hash")),
                linha.getTimestamp("atualizado_em").toInstant());
    }

    @Override
    protected String tabela() {
        return "credencial";
    }

    @Override
    protected String colunaDeId() {
        return "usuario_id";
    }

    @Override
    protected Object valorDeId(IdUsuario id) {
        return texto(id.valor());
    }
}
