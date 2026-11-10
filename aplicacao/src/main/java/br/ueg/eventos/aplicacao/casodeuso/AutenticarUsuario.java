package br.ueg.eventos.aplicacao.casodeuso;

import br.ueg.eventos.aplicacao.erro.AutenticacaoFalhou;
import br.ueg.eventos.aplicacao.porta.CredencialRepository;
import br.ueg.eventos.aplicacao.porta.ServicoDeSenha;
import br.ueg.eventos.aplicacao.porta.UsuarioRepository;
import br.ueg.eventos.dominio.comum.ErroDeDominio;
import br.ueg.eventos.dominio.usuario.Credencial;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.Usuario;
import java.util.Optional;

/**
 * RF-02 — <i>autenticar e aplicar permissões por perfil</i>.
 *
 * <h2>Quatro falhas, uma resposta</h2>
 *
 * <p>E-mail malformado, e-mail inexistente, conta sem credencial e senha errada terminam todos
 * em {@link AutenticacaoFalhou}, com o mesmo texto. Respostas distintas permitiriam descobrir
 * quais e-mails têm conta apenas comparando o que a API devolve — informação útil para quem
 * ataca, e inútil para quem só digitou a senha errada.</p>
 *
 * <p>Repare que até e-mail inválido cai aqui, em vez de deixar subir o {@code ValorInvalido} do
 * domínio. Do lado de fora, "o formato está errado" e "não existe conta" precisam ser
 * indistinguíveis; se o primeiro virasse HTTP 400 e o segundo 401, a diferença de código já
 * entregaria a informação que a mensagem única esconde.</p>
 *
 * <h2>Por que o caso de uso não emite token nem cookie</h2>
 *
 * <p>Ele devolve uma {@link SessaoDeUsuario} — quem é e o que pode. Se isso vira sessão HTTP,
 * cookie ou nada é assunto do adaptador de entrada. É o que permite ao desktop e ao site usarem
 * o mesmo caso de uso com transportes diferentes.</p>
 */
public final class AutenticarUsuario {

    private final UsuarioRepository usuarios;
    private final CredencialRepository credenciais;
    private final ServicoDeSenha senhas;

    public AutenticarUsuario(
            UsuarioRepository usuarios, CredencialRepository credenciais, ServicoDeSenha senhas) {
        this.usuarios = usuarios;
        this.credenciais = credenciais;
        this.senhas = senhas;
    }

    public SessaoDeUsuario executar(String email, String senhaEmTexto) {
        Usuario usuario = porEmail(email).orElseThrow(AutenticacaoFalhou::new);

        Credencial credencial =
                credenciais.buscarPorId(usuario.id()).orElseThrow(AutenticacaoFalhou::new);

        if (!senhas.confere(senhaEmTexto, credencial.senha())) {
            throw new AutenticacaoFalhou();
        }
        return new SessaoDeUsuario(usuario);
    }

    /**
     * Busca pelo e-mail normalizado.
     *
     * <p>O {@code catch} transforma e-mail malformado em "não encontrado" em vez de deixá-lo
     * subir — ver o parágrafo sobre indistinguibilidade no comentário da classe.</p>
     */
    private Optional<Usuario> porEmail(String email) {
        if (email == null) {
            return Optional.empty();
        }
        try {
            return usuarios.buscarPorEmail(new Email(email));
        } catch (ErroDeDominio emailMalformado) {
            return Optional.empty();
        }
    }
}
