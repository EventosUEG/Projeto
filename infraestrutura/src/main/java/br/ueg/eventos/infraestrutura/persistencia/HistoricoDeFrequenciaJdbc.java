package br.ueg.eventos.infraestrutura.persistencia;

import br.ueg.eventos.aplicacao.porta.HistoricoDeFrequenciaRepository;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.frequencia.ChaveDeFrequencia;
import br.ueg.eventos.dominio.frequencia.HistoricoDeFrequencia;
import br.ueg.eventos.dominio.frequencia.OrigemDaMarcacao;
import br.ueg.eventos.dominio.frequencia.RegistroDeFrequencia;
import br.ueg.eventos.dominio.frequencia.TipoDeMarcacao;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * {@link HistoricoDeFrequenciaRepository} sobre MariaDB — tarefa B-3t.
 *
 * <h2>Duas tabelas para um agregado, e por quê</h2>
 *
 * <p>{@code historico_frequencia} guarda só o par (participante, atividade);
 * {@code registro_frequencia} guarda as marcações. A tabela do histórico parece vazia de
 * conteúdo, mas carrega um fato: <b>um histórico sem marcação nenhuma existe</b>. É a pessoa
 * inscrita que ainda não deu check-in, e ela precisa aparecer no relatório de RF-23 como
 * ausente. Sem essa tabela, "inscrito sem marcação" e "não inscrito" ficariam indistinguíveis.</p>
 *
 * <h2>A gravação é somente acréscimo</h2>
 *
 * <p>Não há UPDATE nem DELETE de marcação: {@link #guardar} insere apenas as que ainda não
 * estão gravadas, comparando pela coluna {@code ordem}. RN-12 e RN-17 exigem que uma correção
 * seja uma linha nova, e que a anterior permaneça — reescrever a tabela inteira a cada
 * gravação apagaria e recriaria linhas que, conceitualmente, não deveriam poder sumir.</p>
 *
 * <p>A coluna {@code ordem} existe porque duas marcações podem ter o mesmo instante, e o
 * domínio conta com a ordem da lista. Sem ela, o {@code ORDER BY} não teria critério estável.</p>
 */
public final class HistoricoDeFrequenciaJdbc
        extends RepositorioJdbc<HistoricoDeFrequencia, ChaveDeFrequencia>
        implements HistoricoDeFrequenciaRepository {

    public HistoricoDeFrequenciaJdbc(FonteDeConexao fonte) {
        super(fonte, "histórico de frequência");
    }

    @Override
    public void guardar(HistoricoDeFrequencia historico) {
        exigirAgregado(historico);
        ChaveDeFrequencia chave = historico.chave();

        // Chave composta: o `gravar` da base atualiza por uma coluna de identidade, e aqui a
        // identidade sao duas. A linha nao tem outra coluna para atualizar, entao inserir apenas
        // quando ela falta e exatamente o comportamento certo -- e sem ON DUPLICATE KEY, que
        // mascararia colisao em outra chave unica.
        if (!existePorId(chave)) {
            executar(
                    "INSERT INTO historico_frequencia (participante_id, atividade_id) VALUES (?, ?)",
                    texto(chave.participanteId().valor()),
                    texto(chave.atividadeId().valor()));
        }

        int jaGravados = marcacoesDe(chave).size();
        List<RegistroDeFrequencia> registros = historico.registros();

        for (int ordem = jaGravados; ordem < registros.size(); ordem++) {
            RegistroDeFrequencia registro = registros.get(ordem);
            executar(
                    """
                    INSERT INTO registro_frequencia (id, participante_id, atividade_id, ordem, instante,
                                                     tipo, origem, responsavel_id, motivo)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    texto(UUID.randomUUID()),
                    texto(registro.participanteId().valor()),
                    texto(registro.atividadeId().valor()),
                    ordem + 1,
                    Timestamp.from(registro.instante()),
                    registro.tipo().name(),
                    registro.origem().name(),
                    registro.responsavelId() == null ? null : texto(registro.responsavelId().valor()),
                    registro.motivo());
        }
    }

    @Override
    public Optional<HistoricoDeFrequencia> buscarPorId(ChaveDeFrequencia chave) {
        exigir(chave, "A consulta de histórico de frequência exige o identificador.");
        boolean existe = !consultar(
                        "SELECT 1 FROM historico_frequencia WHERE participante_id = ? AND atividade_id = ?",
                        linha -> Boolean.TRUE,
                        texto(chave.participanteId().valor()),
                        texto(chave.atividadeId().valor()))
                .isEmpty();

        return existe
                ? Optional.of(HistoricoDeFrequencia.reconstituir(chave, marcacoesDe(chave)))
                : Optional.empty();
    }

    @Override
    public boolean existePorId(ChaveDeFrequencia chave) {
        return buscarPorId(chave).isPresent();
    }

    @Override
    public List<HistoricoDeFrequencia> listarTodos() {
        return montarTodos("SELECT participante_id, atividade_id FROM historico_frequencia");
    }

    @Override
    public List<HistoricoDeFrequencia> listarDaAtividade(IdAtividade atividadeId) {
        exigir(atividadeId, "O relatório de presença exige a atividade.");
        return montarTodos(
                "SELECT participante_id, atividade_id FROM historico_frequencia WHERE atividade_id = ?",
                texto(atividadeId.valor()));
    }

    private List<HistoricoDeFrequencia> montarTodos(String sql, Object... parametros) {
        List<ChaveDeFrequencia> chaves = consultar(
                sql,
                linha -> new ChaveDeFrequencia(
                        new IdUsuario(uuid(linha, "participante_id")),
                        new IdAtividade(uuid(linha, "atividade_id"))),
                parametros);

        List<HistoricoDeFrequencia> historicos = new ArrayList<>();
        for (ChaveDeFrequencia chave : chaves) {
            historicos.add(HistoricoDeFrequencia.reconstituir(chave, marcacoesDe(chave)));
        }
        return List.copyOf(historicos);
    }

    private List<RegistroDeFrequencia> marcacoesDe(ChaveDeFrequencia chave) {
        return consultar(
                """
                SELECT * FROM registro_frequencia
                WHERE participante_id = ? AND atividade_id = ?
                ORDER BY ordem
                """,
                HistoricoDeFrequenciaJdbc::marcacao,
                texto(chave.participanteId().valor()),
                texto(chave.atividadeId().valor()));
    }

    private static RegistroDeFrequencia marcacao(ResultSet linha) throws SQLException {
        String responsavel = linha.getString("responsavel_id");

        return new RegistroDeFrequencia(
                new IdUsuario(uuid(linha, "participante_id")),
                new IdAtividade(uuid(linha, "atividade_id")),
                linha.getTimestamp("instante").toInstant(),
                TipoDeMarcacao.valueOf(linha.getString("tipo")),
                OrigemDaMarcacao.valueOf(linha.getString("origem")),
                responsavel == null ? null : new IdUsuario(UUID.fromString(responsavel)),
                linha.getString("motivo"));
    }

    @Override
    protected HistoricoDeFrequencia montar(ResultSet linha) throws SQLException {
        throw new UnsupportedOperationException(
                "O histórico é montado a partir de duas tabelas; ver buscarPorId e montarTodos.");
    }

    @Override
    protected String tabela() {
        return "historico_frequencia";
    }

    @Override
    protected String colunaDeId() {
        return "participante_id";
    }

    @Override
    protected Object valorDeId(ChaveDeFrequencia chave) {
        return texto(chave.participanteId().valor());
    }
}
