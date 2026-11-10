package br.ueg.eventos.aplicacao.porta;

import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.usuario.Credencial;

/**
 * Porta de saída para credenciais — dono: Augusto (tarefa A-7).
 *
 * <h2>A porta mais interessante é a que não acrescenta nada</h2>
 *
 * <p>Ela herda as quatro operações do contrato comum e <b>não declara nenhuma consulta
 * própria</b>. A ausência é a decisão: a autenticação já achou a conta pelo e-mail em
 * {@code UsuarioRepository}, e o que falta é buscar a credencial por identificador. Não
 * existe {@code buscarPorSenha} nem consulta que receba hash — cada uma dessas seria uma
 * superfície a mais por onde a credencial vazaria, a serviço de nenhum requisito.</p>
 *
 * <p>A chave é {@link IdUsuario} porque não existe segunda credencial da mesma pessoa — a
 * mesma escolha de identidade natural que {@code AvaliacaoRepository} faz com a atividade.</p>
 */
public interface CredencialRepository extends Repositorio<Credencial, IdUsuario> {
}
