package br.ueg.eventos.aplicacao.porta;

import br.ueg.eventos.dominio.avaliacao.Questionario;
import br.ueg.eventos.dominio.comum.IdAtividade;
import java.util.Collection;
import java.util.List;

/**
 * Porta de saída para avaliações — dono: Igor (tarefa A-5, decisão E-04).
 *
 * <h2>O agregado é o questionário</h2>
 *
 * <p>A porta guarda {@code Questionario} inteiro: perguntas e submissões incluídas. A
 * {@code Avaliacao} — uma submissão — não tem porta própria porque não é raiz de agregado:
 * o construtor dela tem visibilidade de pacote, e quem a recupera é o questionário, por
 * {@code submissaoValidaDe(participante)}. Dar porta própria à submissão permitiria
 * gravá-la sem passar pelas regras de RN-17 e da {@code PoliticaDeEdicao}.</p>
 *
 * <h2>A chave é a atividade avaliada</h2>
 *
 * <p>O {@code Questionario} não tem identificador próprio, e é intencional: RN-14 trata a
 * avaliação como uma por atividade. Criar um {@code IdQuestionario} produziria duas formas
 * de dizer a mesma coisa, que poderiam divergir. A identidade é a atividade, lida por
 * {@code questionario.atividade().id()}.</p>
 *
 * <p>Uma consulta própria: {@link #listarPorAtividades(Collection)}. O relatório consolidado
 * de RF-28 é por evento, mas o questionário conhece atividade, não evento — a camada de
 * aplicação obtém os identificadores na {@code AtividadeRepository} e pede este conjunto. Pôr
 * {@code listarDoEvento} aqui obrigaria a avaliação a conhecer o evento, acoplamento que o
 * contrato {@code AtividadeAvaliavel} evita de propósito.</p>
 */
public interface AvaliacaoRepository extends Repositorio<Questionario, IdAtividade> {

    /** RF-28: os questionários destas atividades. Atividade sem questionário é omitida. */
    List<Questionario> listarPorAtividades(Collection<IdAtividade> atividadeIds);
}
