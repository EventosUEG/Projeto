package br.ueg.eventos.aplicacao.porta.memoria;

import br.ueg.eventos.aplicacao.porta.TokenDeFrequenciaRepository;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.frequencia.TokenDeFrequencia;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Dublê em memória da porta de tokens — decisão D-05.
 *
 * <p>O consumo é um {@code Set} de pares (valor, participante): a segunda chamada de
 * {@code consumir} devolve {@code false} porque {@code Set.add} devolve {@code false}. É o mesmo
 * mecanismo que o JDBC obtém com a chave primária composta — lá, a segunda inserção viola a
 * chave, e a violação <b>é</b> a resposta.</p>
 */
public final class TokenDeFrequenciaEmMemoria implements TokenDeFrequenciaRepository {

    private final Map<String, IdAtividade> atividadePorValor = new HashMap<>();
    private final Map<String, TokenDeFrequencia> emitidos = new HashMap<>();
    private final Set<String> consumos = new HashSet<>();

    @Override
    public void guardar(IdAtividade atividadeId, TokenDeFrequencia token) {
        atividadePorValor.put(token.valor(), atividadeId);
        emitidos.put(token.valor(), token);
    }

    @Override
    public Optional<TokenDeFrequencia> buscar(IdAtividade atividadeId, String valor) {
        if (valor == null || !atividadeId.equals(atividadePorValor.get(valor))) {
            return Optional.empty();
        }
        return Optional.ofNullable(emitidos.get(valor));
    }

    @Override
    public boolean consumir(String valor, IdUsuario participanteId) {
        return consumos.add(valor + "|" + participanteId.valor());
    }
}
