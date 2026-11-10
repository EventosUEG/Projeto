package br.ueg.eventos.infraestrutura.persistencia;

import br.ueg.eventos.aplicacao.porta.AtividadeRepository;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.frequencia.CriterioDePresenca;
import br.ueg.eventos.dominio.programacao.Atividade;
import br.ueg.eventos.dominio.programacao.Categoria;
import br.ueg.eventos.dominio.programacao.HorarioDaAtividade;
import br.ueg.eventos.dominio.programacao.Local;
import br.ueg.eventos.dominio.programacao.PapelNaAtividade;
import br.ueg.eventos.dominio.programacao.TipoDeAtividade;
import br.ueg.eventos.dominio.programacao.Trilha;
import br.ueg.eventos.dominio.programacao.VinculoDePessoa;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * {@link AtividadeRepository} sobre MariaDB — tarefa B-2t.
 *
 * <h2>Os vínculos são apagados e regravados</h2>
 *
 * <p>{@code VinculoDePessoa} é objeto de valor: não tem identidade própria nem ciclo de vida
 * fora da atividade. Tentar descobrir quais vínculos mudaram para emitir INSERT, UPDATE e
 * DELETE seletivos seria trabalho para conciliar o que a atividade já sabe — ela devolve a
 * lista inteira, e a lista inteira é a verdade.</p>
 *
 * <p>Apagar e regravar é, portanto, a tradução fiel: o estado final no banco é exatamente o
 * estado do agregado. A alternativa "esperta" introduziria a possibilidade de o banco e o
 * agregado discordarem, que é justamente o que não pode acontecer.</p>
 *
 * <h2>Trilha, local, tipo e categoria são colunas</h2>
 *
 * <p>São records de um campo textual, sem identidade e sem ciclo de vida. Tabela própria daria
 * a eles os dois, e criaria a pergunta "o que fazer com uma trilha sem atividade nenhuma?" —
 * pergunta que nenhum requisito faz.</p>
 */
public final class AtividadeJdbc extends RepositorioJdbc<Atividade, IdAtividade>
        implements AtividadeRepository {

    public AtividadeJdbc(FonteDeConexao fonte) {
        super(fonte, "atividade");
    }

    @Override
    public void guardar(Atividade atividade) {
        exigirAgregado(atividade);
        gravar(linha(
                "id", texto(atividade.id().valor()),
                "evento_id", texto(atividade.eventoId().valor()),
                "titulo", atividade.titulo(),
                "tipo", atividade.tipo().nome(),
                "horario_inicio", atividade.horario().inicio().toLocalDateTime(),
                "horario_fim", atividade.horario().fim().toLocalDateTime(),
                "horario_fuso", atividade.horario().inicio().getZone().getId(),
                "local", atividade.local().nome(),
                "trilha", atividade.trilha().nome(),
                "categoria", atividade.categoria().map(Categoria::nome).orElse(null),
                "criterio_presenca", atividade.criterioDePresenca().name(),
                "limite_de_vagas", atividade.limiteDeVagas().orElse(null)));

        executar("DELETE FROM atividade_vinculo WHERE atividade_id = ?", texto(atividade.id().valor()));
        for (VinculoDePessoa vinculo : atividade.vinculos()) {
            executar(
                    "INSERT INTO atividade_vinculo (atividade_id, pessoa_id, papel) VALUES (?, ?, ?)",
                    texto(atividade.id().valor()),
                    texto(vinculo.pessoaId().valor()),
                    vinculo.papel().name());
        }
    }

    @Override
    public List<Atividade> listarDoEvento(IdEvento eventoId) {
        exigir(eventoId, "A consulta da programação exige o evento.");
        return buscar(
                "SELECT * FROM atividade WHERE evento_id = ? ORDER BY horario_inicio",
                texto(eventoId.valor()));
    }

    @Override
    public List<Atividade> listarPorIds(Collection<IdAtividade> ids) {
        exigir(ids, "A consulta por identificadores exige o conjunto de identificadores.");
        Set<IdAtividade> procurados = Set.copyOf(ids);
        if (procurados.isEmpty()) {
            return List.of();
        }
        String marcadores = procurados.stream().map(id -> "?").collect(Collectors.joining(", "));
        return buscar(
                "SELECT * FROM atividade WHERE id IN (" + marcadores + ") ORDER BY horario_inicio",
                procurados.stream().map(id -> texto(id.valor())).toArray());
    }

    @Override
    protected Atividade montar(ResultSet linha) throws SQLException {
        ZoneId fuso = ZoneId.of(linha.getString("horario_fuso"));
        String categoria = linha.getString("categoria");

        Atividade atividade = new Atividade(
                new IdAtividade(uuid(linha, "id")),
                new IdEvento(uuid(linha, "evento_id")),
                linha.getString("titulo"),
                new TipoDeAtividade(linha.getString("tipo")),
                new HorarioDaAtividade(
                        ZonedDateTime.of(linha.getTimestamp("horario_inicio").toLocalDateTime(), fuso),
                        ZonedDateTime.of(linha.getTimestamp("horario_fim").toLocalDateTime(), fuso)),
                new Local(linha.getString("local")),
                new Trilha(linha.getString("trilha")),
                categoria == null ? null : new Categoria(categoria));

        atividade.definirLimiteDeVagas((Integer) linha.getObject("limite_de_vagas"));
        atividade.definirCriterioDePresenca(
                CriterioDePresenca.valueOf(linha.getString("criterio_presenca")));
        vinculosDe(atividade.id()).forEach(atividade::vincular);
        return atividade;
    }

    private List<VinculoDePessoa> vinculosDe(IdAtividade atividadeId) {
        return consultar(
                "SELECT pessoa_id, papel FROM atividade_vinculo WHERE atividade_id = ? ORDER BY papel",
                linha -> new VinculoDePessoa(
                        new IdUsuario(uuid(linha, "pessoa_id")),
                        PapelNaAtividade.valueOf(linha.getString("papel"))),
                texto(atividadeId.valor()));
    }

    @Override
    protected String tabela() {
        return "atividade";
    }

    @Override
    protected String colunaDeId() {
        return "id";
    }

    @Override
    protected Object valorDeId(IdAtividade id) {
        return texto(id.valor());
    }
}
