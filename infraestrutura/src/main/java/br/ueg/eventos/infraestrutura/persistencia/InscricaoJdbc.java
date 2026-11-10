package br.ueg.eventos.infraestrutura.persistencia;

import br.ueg.eventos.aplicacao.porta.InscricaoRepository;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.inscricao.IdInscricao;
import br.ueg.eventos.dominio.inscricao.Inscricao;
import br.ueg.eventos.dominio.inscricao.PoliticaDeInscricao;
import br.ueg.eventos.dominio.inscricao.SituacaoDaInscricao;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;

/**
 * {@link InscricaoRepository} sobre MariaDB — tarefa B-3t.
 *
 * <h2>"Confirmada" é o nome de um estado do domínio, não uma string no SQL</h2>
 *
 * <p>As quatro consultas filtram por {@code situacao = 'CONFIRMADA'}, e o nome vem de
 * {@code SituacaoDaInscricao.CONFIRMADA.name()} em vez de estar escrito à mão. Renomear a
 * constante no domínio quebraria a compilação aqui — em vez de deixar o SQL passar a não
 * encontrar nada, silenciosamente.</p>
 *
 * <h2>A unicidade de RN-05 e RN-06 é do banco, e é de propósito</h2>
 *
 * <p>O caso de uso pergunta antes ({@code existeConfirmadaNoEvento}), mas entre a pergunta e a
 * gravação existe uma janela em que outra requisição pode inserir. O índice sobre a coluna
 * gerada {@code chave_unicidade} fecha essa janela: a segunda gravação falha. É o mesmo papel
 * que o {@code UNIQUE} de e-mail cumpre para RN-01.</p>
 */
public final class InscricaoJdbc extends RepositorioJdbc<Inscricao, IdInscricao>
        implements InscricaoRepository {

    private static final String CONFIRMADA = SituacaoDaInscricao.CONFIRMADA.name();

    public InscricaoJdbc(FonteDeConexao fonte) {
        super(fonte, "inscrição");
    }

    @Override
    public void guardar(Inscricao inscricao) {
        exigirAgregado(inscricao);
        gravar(linha(
                "id", texto(inscricao.id().valor()),
                "participante_id", texto(inscricao.participanteId().valor()),
                "evento_id", texto(inscricao.eventoId().valor()),
                "atividade_id",
                        inscricao.atividadeId().map(IdAtividade::valor).map(UUID::toString).orElse(null),
                "politica", inscricao.politica().name(),
                "momento", Timestamp.from(inscricao.momento()),
                "situacao", inscricao.situacao().name()));
    }

    @Override
    public List<Inscricao> listarConfirmadasDoParticipante(IdUsuario participanteId, IdEvento eventoId) {
        exigir(participanteId, "A agenda exige o participante.");
        exigir(eventoId, "A agenda exige o evento.");
        return buscar(
                "SELECT * FROM inscricao WHERE participante_id = ? AND evento_id = ? AND situacao = ?"
                        + " ORDER BY momento",
                texto(participanteId.valor()),
                texto(eventoId.valor()),
                CONFIRMADA);
    }

    @Override
    public boolean existeConfirmadaNoEvento(IdUsuario participanteId, IdEvento eventoId) {
        return !listarConfirmadasDoParticipante(participanteId, eventoId).isEmpty();
    }

    @Override
    public boolean existeConfirmadaNaAtividade(IdUsuario participanteId, IdAtividade atividadeId) {
        exigir(participanteId, "A verificação de inscrição repetida exige o participante.");
        exigir(atividadeId, "A verificação de inscrição repetida exige a atividade.");
        return !consultar(
                        "SELECT 1 FROM inscricao WHERE participante_id = ? AND atividade_id = ?"
                                + " AND situacao = ?",
                        linha -> Boolean.TRUE,
                        texto(participanteId.valor()),
                        texto(atividadeId.valor()),
                        CONFIRMADA)
                .isEmpty();
    }

    @Override
    public List<Inscricao> listarDoEvento(IdEvento eventoId) {
        // RF-29: sem clausula de situacao. As outras consultas desta classe filtram por
        // CONFIRMADA porque servem a decisao; esta serve ao relatorio, e relatorio que esconde
        // o cancelamento perde a rastreabilidade que RN-12 pede.
        exigir(eventoId, "O relatório de inscritos exige o evento.");
        return buscar(
                "SELECT * FROM inscricao WHERE evento_id = ? ORDER BY momento",
                texto(eventoId.valor()));
    }

    @Override
    public List<Inscricao> listarConfirmadasDaAtividade(IdAtividade atividadeId) {
        exigir(atividadeId, "A reconstrução do controle de vagas exige a atividade.");
        return buscar(
                "SELECT * FROM inscricao WHERE atividade_id = ? AND situacao = ? ORDER BY momento",
                texto(atividadeId.valor()),
                CONFIRMADA);
    }

    @Override
    protected Inscricao montar(ResultSet linha) throws SQLException {
        String atividade = linha.getString("atividade_id");

        return Inscricao.reconstituir(
                new IdInscricao(uuid(linha, "id")),
                new IdUsuario(uuid(linha, "participante_id")),
                new IdEvento(uuid(linha, "evento_id")),
                atividade == null ? null : new IdAtividade(UUID.fromString(atividade)),
                PoliticaDeInscricao.valueOf(linha.getString("politica")),
                linha.getTimestamp("momento").toInstant(),
                SituacaoDaInscricao.valueOf(linha.getString("situacao")));
    }

    @Override
    protected String tabela() {
        return "inscricao";
    }

    @Override
    protected String colunaDeId() {
        return "id";
    }

    @Override
    protected Object valorDeId(IdInscricao id) {
        return texto(id.valor());
    }
}
