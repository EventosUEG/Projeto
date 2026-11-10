package br.ueg.eventos.aplicacao.casodeuso;

import br.ueg.eventos.aplicacao.erro.ConflitoDeDados;
import br.ueg.eventos.aplicacao.erro.RecursoNaoEncontrado;
import br.ueg.eventos.aplicacao.porta.UsuarioRepository;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.NomeDePessoa;
import br.ueg.eventos.dominio.usuario.Usuario;

/**
 * RF-03 — <i>participante consulta e atualiza dados básicos</i>.
 *
 * <h2>Duas coisas que este caso de uso não deixa acontecer</h2>
 *
 * <p><b>Alterar a conta de outra pessoa.</b> O identificador alterado é sempre
 * {@code sessao.usuarioId()}, nunca um parâmetro. Se viesse de fora, a API teria de lembrar de
 * conferir a cada rota — e bastaria esquecer uma vez.</p>
 *
 * <p><b>Trocar para um e-mail já usado.</b> RN-01 vale também na alteração, não só no cadastro.
 * A verificação ignora o caso em que o e-mail é o mesmo de antes: alterar só o nome não pode
 * falhar por "e-mail duplicado" contra a própria conta.</p>
 *
 * <p>Quem decide <b>o que</b> pode mudar é {@code Usuario.atualizarDados}: nome e e-mail, nunca
 * identificador nem perfil. Este caso de uso não escolhe campos — ele chama o método que já
 * existe, e é por isso que não há risco de a API alterar algo a mais.</p>
 */
public final class AtualizarDadosDoParticipante {

    private final UsuarioRepository usuarios;

    public AtualizarDadosDoParticipante(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    public Usuario executar(SessaoDeUsuario sessao, String nome, String email) {
        Usuario usuario = usuarios.buscarPorId(sessao.usuarioId())
                .orElseThrow(() -> new RecursoNaoEncontrado("Usuário não encontrado."));

        NomeDePessoa novoNome = new NomeDePessoa(nome);
        Email novoEmail = new Email(email);

        boolean mudouDeEmail = !novoEmail.equals(usuario.email());
        if (mudouDeEmail && usuarios.existePorEmail(novoEmail)) {
            throw new ConflitoDeDados("O e-mail " + novoEmail.valor() + " já pertence a outra conta.");
        }

        usuario.atualizarDados(novoNome, novoEmail);
        usuarios.guardar(usuario);
        return usuario;
    }
}
