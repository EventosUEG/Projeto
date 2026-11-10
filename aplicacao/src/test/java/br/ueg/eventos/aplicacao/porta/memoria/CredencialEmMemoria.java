package br.ueg.eventos.aplicacao.porta.memoria;

import br.ueg.eventos.aplicacao.porta.CredencialRepository;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.usuario.Credencial;

/**
 * {@link CredencialRepository} em memória — tarefa A-6, estendida em A-7.
 *
 * <p>A chave vem de {@code Credencial.usuarioId()}, então guardar de novo troca a credencial
 * da pessoa em vez de criar uma segunda. É o comportamento que a troca de senha precisa.</p>
 */
public final class CredencialEmMemoria extends RepositorioEmMemoria<Credencial, IdUsuario>
        implements CredencialRepository {

    public CredencialEmMemoria() {
        super("credencial", Credencial::usuarioId);
    }
}
