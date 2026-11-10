package br.ueg.eventos.infraestrutura.persistencia;

import br.ueg.eventos.aplicacao.porta.EventoRepository;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.evento.AntecedenciaDeCancelamento;
import br.ueg.eventos.dominio.evento.Evento;
import br.ueg.eventos.dominio.inscricao.PoliticaDeInscricao;
import br.ueg.eventos.dominio.evento.TituloDoEvento;
import br.ueg.eventos.dominio.evento.ModalidadeDoEvento;
import br.ueg.eventos.dominio.evento.LocalDoEvento;
import br.ueg.eventos.dominio.evento.DescricaoDoEvento;
import br.ueg.eventos.dominio.evento.PeriodoDoEvento;
import br.ueg.eventos.dominio.evento.SituacaoDoEvento;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * {@link EventoRepository} sobre MariaDB — tarefa B-1t.
 *
 * <h2>A cláusula de visibilidade é derivada, não digitada</h2>
 *
 * <p>{@link #listarVisiveisPublicamente()} poderia ter
 * {@code WHERE situacao IN ('PUBLICADO','ENCERRADO')} escrito à mão. Teria funcionado hoje e
 * teria sido a terceira cópia da regra de RF-10 — com o agregado e o adaptador em memória. O
 * dia em que "encerrado" saísse do site, alguém teria de lembrar deste arquivo.</p>
 *
 * <p>Aqui a lista de situações vem de {@code SituacaoDoEvento.publicas()}, e os
 * {@code ?} são gerados a partir dela. A regra continua num lugar só; o SQL acompanha.</p>
 *
 * <h2>O fuso é coluna, e por quê</h2>
 *
 * <p>{@code PeriodoDoEvento} exige que início e fim usem o mesmo fuso, e o esquema torna isso
 * estrutural com uma coluna {@code periodo_fuso} única. O horário vai para o banco como
 * {@code DATETIME} sem deslocamento, e o fuso é recomposto na leitura — assim um evento em
 * São Paulo continua às 9h de São Paulo mesmo que o servidor esteja em UTC.</p>
 */
public final class EventoJdbc extends RepositorioJdbc<Evento, IdEvento> implements EventoRepository {

    public EventoJdbc(FonteDeConexao fonte) {
        super(fonte, "evento");
    }

    @Override
    public void guardar(Evento evento) {
        exigirAgregado(evento);
        gravar(linha(
                "id", texto(evento.id().valor()),
                "organizador_id", texto(evento.organizadorId().valor()),
                "titulo", evento.titulo().valor(),
                "descricao", evento.descricao().valor(),
                "periodo_inicio", evento.periodo().inicio().toLocalDateTime(),
                "periodo_fim", evento.periodo().fim().toLocalDateTime(),
                "periodo_fuso", evento.periodo().inicio().getZone().getId(),
                "modalidade", evento.modalidade().name(),
                // Ausente vira NULL, e nao string vazia: o CHECK do banco distingue os dois, e
                // "" seria um local informado e invalido em vez de um local nao informado.
                "local", evento.local().map(LocalDoEvento::valor).orElse(null),
                "politica_inscricao", evento.politicaDeInscricao().name(),
                "antecedencia_cancelamento_horas", evento.antecedenciaDeCancelamento().horas(),
                "situacao", evento.situacao().name()));
    }

    @Override
    public List<Evento> listarVisiveisPublicamente() {
        List<SituacaoDoEvento> publicas = SituacaoDoEvento.publicas();
        String marcadores = publicas.stream().map(situacao -> "?").collect(Collectors.joining(", "));

        return buscar(
                "SELECT * FROM evento WHERE situacao IN (" + marcadores + ") ORDER BY periodo_inicio",
                publicas.stream().map(Enum::name).toArray());
    }

    @Override
    public List<Evento> listarDoOrganizador(IdUsuario organizadorId) {
        exigir(organizadorId, "A consulta por organizador exige o organizador.");
        return buscar(
                "SELECT * FROM evento WHERE organizador_id = ? ORDER BY periodo_inicio",
                texto(organizadorId.valor()));
    }

    @Override
    protected Evento montar(ResultSet linha) throws SQLException {
        ZoneId fuso = ZoneId.of(linha.getString("periodo_fuso"));

        String local = linha.getString("local");

        return Evento.reconstituir(
                new IdEvento(uuid(linha, "id")),
                new IdUsuario(uuid(linha, "organizador_id")),
                new TituloDoEvento(linha.getString("titulo")),
                new DescricaoDoEvento(linha.getString("descricao")),
                new PeriodoDoEvento(
                        ZonedDateTime.of(linha.getTimestamp("periodo_inicio").toLocalDateTime(), fuso),
                        ZonedDateTime.of(linha.getTimestamp("periodo_fim").toLocalDateTime(), fuso)),
                ModalidadeDoEvento.valueOf(linha.getString("modalidade")),
                local == null ? null : new LocalDoEvento(local),
                PoliticaDeInscricao.valueOf(linha.getString("politica_inscricao")),
                new AntecedenciaDeCancelamento(linha.getInt("antecedencia_cancelamento_horas")),
                SituacaoDoEvento.valueOf(linha.getString("situacao")));
    }

    @Override
    protected String tabela() {
        return "evento";
    }

    @Override
    protected String colunaDeId() {
        return "id";
    }

    @Override
    protected Object valorDeId(IdEvento id) {
        return texto(id.valor());
    }
}
