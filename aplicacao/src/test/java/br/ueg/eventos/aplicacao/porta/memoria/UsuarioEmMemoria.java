package br.ueg.eventos.aplicacao.porta.memoria;

import static br.ueg.eventos.aplicacao.porta.Argumento.exigir;

import br.ueg.eventos.aplicacao.porta.UsuarioRepository;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.Usuario;
import java.util.Optional;

/**
 * {@link UsuarioRepository} em memória — tarefa A-6.
 *
 * <p>A unicidade de e-mail de RN-01 <b>não</b> é imposta aqui: quem recusa o cadastro
 * duplicado é o caso de uso da tarefa A-8, consultando {@link #existePorEmail(Email)}. O
 * adaptador só responde à pergunta. No banco haverá também restrição {@code UNIQUE}, mas como
 * rede de segurança do dado, não como o lugar onde a regra mora.</p>
 */
public final class UsuarioEmMemoria extends RepositorioEmMemoria<Usuario, IdUsuario>
        implements UsuarioRepository {

    public UsuarioEmMemoria() {
        super("usuário", Usuario::id);
    }

    @Override
    public Optional<Usuario> buscarPorEmail(Email email) {
        exigir(email, "A consulta por e-mail exige o e-mail.");
        return filtrar(usuario -> email.equals(usuario.email())).stream().findFirst();
    }

    @Override
    public boolean existePorEmail(Email email) {
        return buscarPorEmail(email).isPresent();
    }
}
