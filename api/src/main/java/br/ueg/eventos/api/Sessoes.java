package br.ueg.eventos.api;

import br.ueg.eventos.aplicacao.casodeuso.SessaoDeUsuario;
import br.ueg.eventos.aplicacao.erro.AutenticacaoFalhou;
import br.ueg.eventos.aplicacao.porta.UsuarioRepository;
import br.ueg.eventos.dominio.comum.IdUsuario;
import io.javalin.http.Context;
import java.util.UUID;

/**
 * A ponte entre a sessão HTTP e a {@link SessaoDeUsuario} da camada de aplicação — RF-02, D-02.
 *
 * <h2>O que fica guardado entre requisições é só o identificador</h2>
 *
 * <p>A sessão HTTP recebe uma {@code String} com o {@code IdUsuario}, e nada mais. A
 * {@link SessaoDeUsuario} — que embrulha o agregado {@code Usuario} — é remontada do repositório
 * a cada requisição.</p>
 *
 * <p>Guardar o objeto inteiro na sessão seria mais rápido e estaria errado por dois motivos. O
 * primeiro é atualidade: quando a pessoa altera o cadastro por RF-03, uma cópia na sessão
 * continuaria com o nome antigo até ela sair e entrar de novo. O segundo é permissão: se o
 * perfil de alguém mudasse, a sessão em curso continuaria podendo o que já não pode — e isso é
 * RNF-06 sendo contornado por cache.</p>
 *
 * <p>O custo é uma consulta por requisição, que é o mesmo custo que qualquer verificação de
 * autorização séria tem.</p>
 */
final class Sessoes {

    private static final String ATRIBUTO = "usuarioId";

    private final UsuarioRepository usuarios;

    Sessoes(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    /**
     * Marca quem entrou.
     *
     * <h2>A troca do identificador de sessão não é enfeite</h2>
     *
     * <p>Sem ela, o identificador que o navegador já tinha antes do login continua valendo
     * depois. Isso é o que permite <i>fixação de sessão</i>: um atacante faz a vítima abrir o
     * site com um identificador que ele conhece e, quando ela autentica, aquele mesmo
     * identificador passa a valer como sessão autenticada — dele também.</p>
     *
     * <p>A ordem das três linhas importa. {@code getSession(true)} cria a sessão se ela ainda não
     * existe, porque {@code changeSessionId} lança {@code IllegalStateException} quando não há o
     * que trocar. Depois troca-se o identificador, e só então o atributo é gravado.</p>
     */
    void iniciar(Context contexto, SessaoDeUsuario sessao) {
        contexto.req().getSession(true);
        contexto.req().changeSessionId();
        contexto.sessionAttribute(ATRIBUTO, sessao.usuarioId().valor().toString());
    }

    /** Sair. Sem sessão em curso, não há o que invalidar — e isso não é erro. */
    void encerrar(Context contexto) {
        var sessao = contexto.req().getSession(false);
        if (sessao != null) {
            sessao.invalidate();
        }
    }

    /** A sessão de quem está operando, ou 401 se não houver ninguém autenticado. */
    SessaoDeUsuario exigir(Context contexto) {
        return atual(contexto).orElseThrow(AutenticacaoFalhou::new);
    }

    java.util.Optional<SessaoDeUsuario> atual(Context contexto) {
        String id = contexto.sessionAttribute(ATRIBUTO);
        if (id == null) {
            return java.util.Optional.empty();
        }
        return usuarios.buscarPorId(new IdUsuario(UUID.fromString(id))).map(SessaoDeUsuario::new);
    }
}
