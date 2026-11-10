package br.ueg.eventos.infraestrutura.persistencia;

import br.ueg.eventos.aplicacao.porta.UsuarioRepository;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.NomeDePessoa;
import br.ueg.eventos.dominio.usuario.Perfil;
import br.ueg.eventos.dominio.usuario.Usuario;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * {@link UsuarioRepository} sobre MariaDB — tarefa B-1t.
 *
 * <h2>Uma tabela, tres subclasses</h2>
 *
 * <p>A coluna {@code perfil} volta a ser {@code Participante}, {@code Organizador} ou
 * {@code Administrador} por {@code Perfil.criar} — a mesma traducao que o cadastro usa. Um
 * {@code switch} aqui seria a segunda copia da mesma regra, e o dia em que um quarto perfil
 * aparecesse so uma das duas seria lembrada.</p>
 *
 * <p>A senha nao aparece em nenhuma consulta deste arquivo: ela esta em outra tabela, com outra
 * porta. RNF-05 sai de graca da estrutura.</p>
 */
public final class UsuarioJdbc extends RepositorioJdbc<Usuario, IdUsuario> implements UsuarioRepository {

    public UsuarioJdbc(FonteDeConexao fonte) {
        super(fonte, "usuário");
    }

    @Override
    public void guardar(Usuario usuario) {
        exigirAgregado(usuario);
        gravar(linha(
                "id", texto(usuario.id().valor()),
                "nome", usuario.nome().valor(),
                "email", usuario.email().valor(),
                "perfil", usuario.perfil().name()));
    }

    @Override
    public Optional<Usuario> buscarPorEmail(Email email) {
        exigir(email, "A consulta por e-mail exige o e-mail.");
        return primeiro("SELECT * FROM usuario WHERE email = ?", email.valor());
    }

    @Override
    public boolean existePorEmail(Email email) {
        exigir(email, "A consulta por e-mail exige o e-mail.");
        List<Boolean> achou =
                consultar("SELECT 1 FROM usuario WHERE email = ?", linha -> Boolean.TRUE, email.valor());
        return !achou.isEmpty();
    }

    @Override
    protected Usuario montar(ResultSet linha) throws SQLException {
        return Perfil.valueOf(linha.getString("perfil"))
                .criar(
                        new IdUsuario(uuid(linha, "id")),
                        new NomeDePessoa(linha.getString("nome")),
                        new Email(linha.getString("email")));
    }

    @Override
    protected String tabela() {
        return "usuario";
    }

    @Override
    protected String colunaDeId() {
        return "id";
    }

    @Override
    protected Object valorDeId(IdUsuario id) {
        return texto(id.valor());
    }
}
