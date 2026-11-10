package br.ueg.eventos.aplicacao.porta;

import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.frequencia.TokenDeFrequencia;
import java.util.Optional;

/**
 * Porta de saída dos tokens de frequência emitidos — dona: Rebeca. Decisão **D-05**.
 *
 * <h2>Por que o token passou a ser guardado</h2>
 *
 * <p>Até 13/09/2026 o servidor não guardava nada: {@code POST /token} devolvia valor e validade,
 * e {@code POST /frequencia} recebia os dois <b>de volta do cliente</b>. Verificar o token era
 * comparar a validade que o próprio cliente informara — quem estava sendo verificado é que dizia
 * até quando valia, e o valor não era comparado com nada.</p>
 *
 * <p>O efeito, medido contra o MariaDB: um participante inscrito enviava
 * {@code {"valorDoToken":"euMesmaInventei123","validadeDoToken":"2099-12-31T23:59:00Z"}} e
 * recebia <b>204</b>, ficando <b>PRESENTE</b> sem ler QR Code nenhum. E RF-26, que exige presença
 * validada para avaliar, herdava o furo.</p>
 *
 * <h2>As três perguntas que só o servidor pode responder</h2>
 *
 * <ul>
 *   <li>{@link #guardar} — registra o que foi emitido, e para qual atividade;</li>
 *   <li>{@link #buscar} — <b>eu emiti isto, para esta atividade?</b> O vínculo com a atividade é
 *       coluna, e não texto dentro do token: é o que permite ao token continuar opaco (RN-10) e
 *       ainda assim não valer em outra atividade;</li>
 *   <li>{@link #consumir} — <b>esta pessoa já usou este token?</b> É a resposta a RNF-11.</li>
 * </ul>
 *
 * <h2>Por que o consumo é por pessoa, e não do token inteiro</h2>
 *
 * <p>O QR Code é projetado para a sala: todo mundo lê o mesmo código. Marcar o token como
 * "usado" na primeira leitura deixaria só a primeira pessoa presente. O que RNF-11 pede é que a
 * <b>repetição acidental</b> não duplique — então o par (token, participante) é que é único.</p>
 *
 * <p>É a mesma forma do {@code ControleDeVagas}, que é idempotente por {@code IdInscricao}: a
 * segunda chamada não é erro, é operação sem efeito.</p>
 */
public interface TokenDeFrequenciaRepository {

    /** Registra um token recém-emitido para a atividade. */
    void guardar(IdAtividade atividadeId, TokenDeFrequencia token);

    /**
     * O token emitido para <b>esta</b> atividade com <b>este</b> valor.
     *
     * <p>Vazio quando o valor não foi emitido, ou foi emitido para outra atividade. Quem decide
     * o que fazer com o vazio é o caso de uso; a porta não escolhe mensagem de erro.</p>
     */
    Optional<TokenDeFrequencia> buscar(IdAtividade atividadeId, String valor);

    /**
     * Registra que este participante usou este token, e diz se foi a <b>primeira</b> vez.
     *
     * <p>{@code true} na primeira; {@code false} em qualquer repetição. A operação precisa ser
     * atômica: duas leituras simultâneas do mesmo código não podem as duas receber {@code true},
     * ou a marcação duplica exatamente no caso que RNF-11 quer impedir.</p>
     */
    boolean consumir(String valor, IdUsuario participanteId);
}
