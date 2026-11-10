package br.ueg.eventos.aplicacao.porta;

import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.Usuario;
import java.util.Optional;

/**
 * Porta de saída para usuários — dono: Augusto (tarefa A-2).
 *
 * <p>Duas consultas além do contrato comum, e cada uma tem um requisito atrás:</p>
 *
 * <ul>
 *   <li>{@link #buscarPorEmail(Email)} — RF-02 autentica por e-mail e senha;</li>
 *   <li>{@link #existePorEmail(Email)} — RN-01 proíbe e-mail repetido no cadastro.</li>
 * </ul>
 *
 * <p>As duas existem separadamente porque perguntam coisas diferentes: o cadastro só precisa
 * saber <i>se</i> o e-mail está em uso, e não deve carregar a conta de outra pessoa para
 * descobrir isso.</p>
 *
 * <p>A senha não aparece aqui. Ela entra na tarefa A-7, como {@code Credencial} com hash, e
 * terá porta própria — RNF-05 exige que ela nunca circule em texto aberto, e a maneira mais
 * simples de garantir isso é o repositório de usuário não conhecê-la.</p>
 */
public interface UsuarioRepository extends Repositorio<Usuario, IdUsuario> {

    /** RF-02: a conta correspondente ao e-mail informado, se existir. */
    Optional<Usuario> buscarPorEmail(Email email);

    /** RN-01: este e-mail já pertence a alguém? */
    boolean existePorEmail(Email email);
}
