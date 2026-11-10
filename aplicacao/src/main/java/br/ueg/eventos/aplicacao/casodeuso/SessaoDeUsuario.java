package br.ueg.eventos.aplicacao.casodeuso;

import br.ueg.eventos.aplicacao.erro.AcessoNegado;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.usuario.OperacaoProtegida;
import br.ueg.eventos.dominio.usuario.Perfil;
import br.ueg.eventos.dominio.usuario.Usuario;

/**
 * Quem está operando, no escopo de uma requisição — RF-02, RNF-06.
 *
 * <h2>Ela delega; não decide</h2>
 *
 * <p>{@link #pode(OperacaoProtegida)} pergunta a {@code Usuario.podeExecutar}. A alternativa —
 * guardar só o {@link Perfil} e resolver a permissão aqui com um {@code switch} — criaria uma
 * segunda implementação da mesma regra, e as duas divergiriam no dia em que uma operação nova
 * fosse acrescentada em apenas um dos lugares. O {@code switch} exaustivo do domínio quebraria
 * a compilação nesse dia; um {@code switch} aqui, com {@code default}, não quebraria nada — só
 * passaria a responder errado.</p>
 *
 * <h2>Vida curta, de propósito</h2>
 *
 * <p>A sessão embrulha o agregado, então o adaptador de entrada <b>não</b> deve guardá-la entre
 * requisições: o que ele guarda é o {@link IdUsuario}, e a sessão é remontada do repositório a
 * cada uso. Assim, quando a pessoa altera o cadastro por RF-03, a requisição seguinte já
 * enxerga o dado novo — e não existe cópia envelhecida em lugar nenhum.</p>
 */
public record SessaoDeUsuario(Usuario usuario) {

    public SessaoDeUsuario {
        if (usuario == null) {
            throw new ValorInvalido("A sessão precisa de um usuário autenticado.");
        }
    }

    public IdUsuario usuarioId() {
        return usuario.id();
    }

    public Perfil perfil() {
        return usuario.perfil();
    }

    public String nome() {
        return usuario.nome().valor();
    }

    public String email() {
        return usuario.email().valor();
    }

    /** RNF-06: a resposta vem do domínio, não de uma tabela de permissões nesta camada. */
    public boolean pode(OperacaoProtegida operacao) {
        return usuario.podeExecutar(operacao);
    }

    /** A mesma pergunta, em forma de guarda: quem não pode, não passa daqui. */
    public void exigirPermissao(OperacaoProtegida operacao) {
        if (!pode(operacao)) {
            throw new AcessoNegado(operacao);
        }
    }
}
