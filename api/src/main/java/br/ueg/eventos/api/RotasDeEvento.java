package br.ueg.eventos.api;

import br.ueg.eventos.aplicacao.casodeuso.GerenciarEvento;
import br.ueg.eventos.aplicacao.casodeuso.GerenciarProgramacao;
import br.ueg.eventos.aplicacao.casodeuso.SessaoDeUsuario;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.evento.Evento;
import br.ueg.eventos.dominio.inscricao.PoliticaDeInscricao;
import br.ueg.eventos.dominio.evento.ModalidadeDoEvento;
import br.ueg.eventos.dominio.evento.LocalDoEvento;
import br.ueg.eventos.dominio.frequencia.CriterioDePresenca;
import br.ueg.eventos.dominio.programacao.Atividade;
import br.ueg.eventos.dominio.programacao.Categoria;
import br.ueg.eventos.dominio.programacao.FiltroDeProgramacao;
import br.ueg.eventos.dominio.programacao.Local;
import br.ueg.eventos.dominio.programacao.PapelNaAtividade;
import br.ueg.eventos.dominio.programacao.TipoDeAtividade;
import br.ueg.eventos.dominio.programacao.Trilha;
import br.ueg.eventos.dominio.programacao.VinculoDePessoa;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * RF-04 a RF-11 — eventos e programação, na parte pública e na do organizador.
 *
 * <h2>Rota pública e rota de organizador são caminhos diferentes</h2>
 *
 * <p>{@code GET /api/eventos} e {@code GET /api/eventos/{id}/atividades} não exigem sessão: são
 * o site público de RF-10 e RF-11. {@code GET /api/meus-eventos} exige, e mostra inclusive
 * rascunhos.</p>
 *
 * <p>Separar as rotas — em vez de uma só que mostra mais quando há sessão — é o que torna o
 * vazamento difícil: a rota pública chama {@code catalogoPublico()}, que só sabe devolver o que
 * está visível. Não existe caminho em que ela devolva rascunho, nem por engano.</p>
 */
final class RotasDeEvento {

    private final Sessoes sessoes;
    private final GerenciarEvento eventos;
    private final GerenciarProgramacao programacao;

    RotasDeEvento(Sessoes sessoes, GerenciarEvento eventos, GerenciarProgramacao programacao) {
        this.sessoes = sessoes;
        this.eventos = eventos;
        this.programacao = programacao;
    }

    /** O corpo de criação e de edição do evento — RF-04. */
    record PedidoDeEvento(
            String titulo,
            String descricao,
            String inicio,
            String fim,
            String modalidade,
            String local,
            String politicaDeInscricao,
            Integer antecedenciaDeCancelamentoEmHoras) {}

    record PedidoDeAtividade(
            String titulo,
            String tipo,
            String inicio,
            String fim,
            String local,
            String trilha,
            String categoria,
            String criterioDePresenca,
            Integer limiteDeVagas) {}

    /** RF-13: o corpo de {@code PUT /api/atividades/{id}/vagas}. */
    record PedidoDeVagas(Integer limiteDeVagas) {}

    record PedidoDeVinculo(String pessoaId, String papel) {}

    void registrarEm(Javalin api) {

        // ---------------------------------------------------------- publico

        // RF-10.
        api.get("/api/eventos", contexto ->
                contexto.json(eventos.catalogoPublico().stream().map(RotasDeEvento::retrato).toList()));

        api.get("/api/eventos/{id}", contexto ->
                contexto.json(retrato(eventos.consultarPublico(eventoId(contexto)))));

        // RF-11 e RF-09: a programacao publica, com os filtros combinaveis como parametros.
        api.get("/api/eventos/{id}/atividades", contexto ->
                contexto.json(comNomes(programacao.consultarPublica(eventoId(contexto), filtroDe(contexto)))));

        // ---------------------------------------------------- organizador

        api.get("/api/meus-eventos", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);
            contexto.json(eventos.meusEventos(sessao).stream().map(RotasDeEvento::retrato).toList());
        });

        // RF-06 e RF-09: a programacao do ORGANIZADOR, inclusive de evento em rascunho.
        //
        // Rota separada da publica de proposito, e nao a mesma rota "mostrando mais quando ha
        // sessao": a publica chama consultarPublica(), que so sabe devolver o que esta visivel,
        // entao nao existe caminho em que ela vaze rascunho -- nem por engano.
        //
        // Sem esta rota, o desktop listava a programacao pela publica e o organizador recebia
        // 404 sobre o proprio evento logo depois de cadastrar a atividade.
        api.get("/api/meus-eventos/{id}/atividades", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);

            contexto.json(comNomes(
                    programacao.consultarComoOrganizador(sessao, eventoId(contexto), filtroDe(contexto))));
        });

        // RF-04.
        api.post("/api/eventos", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);
            PedidoDeEvento pedido = contexto.bodyAsClass(PedidoDeEvento.class);

            IdEvento id = eventos.criar(sessao, dadosDe(pedido));

            contexto.status(201).json(Map.of("id", id.valor().toString()));
        });

        // RF-04: editar. E PUT porque substitui o conjunto inteiro dos dados do evento.
        //
        // O que pode mudar depende da situacao, e quem sabe disso e o agregado: em PUBLICADO o
        // texto se corrige e a data nao. A rota nao escolhe -- ela manda tudo e deixa a recusa
        // vir de la, com a mensagem de la.
        api.put("/api/eventos/{id}", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);
            PedidoDeEvento pedido = contexto.bodyAsClass(PedidoDeEvento.class);

            eventos.editar(sessao, eventoId(contexto), dadosDe(pedido));

            contexto.status(204);
        });

        api.post("/api/eventos/{id}/publicacao", contexto -> {
            eventos.publicar(sessoes.exigir(contexto), eventoId(contexto));
            contexto.status(204);
        });

        api.post("/api/eventos/{id}/encerramento", contexto -> {
            eventos.encerrar(sessoes.exigir(contexto), eventoId(contexto));
            contexto.status(204);
        });

        // RF-05 a RF-07 e RF-19.
        api.post("/api/eventos/{id}/atividades", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);
            PedidoDeAtividade pedido = contexto.bodyAsClass(PedidoDeAtividade.class);

            IdAtividade id = programacao.cadastrar(
                    sessao,
                    new GerenciarProgramacao.NovaAtividade(
                            eventoId(contexto),
                            pedido.titulo(),
                            pedido.tipo(),
                            ZonedDateTime.parse(pedido.inicio()),
                            ZonedDateTime.parse(pedido.fim()),
                            pedido.local(),
                            pedido.trilha(),
                            pedido.categoria()));

            if (pedido.criterioDePresenca() != null && !pedido.criterioDePresenca().isBlank()) {
                programacao.definirCriterioDePresenca(
                        sessao, id, CriterioDePresenca.valueOf(pedido.criterioDePresenca()));
            }
            // RF-13: limite ausente significa "sem controle de vagas", que e o padrao. Chamar
            // com null aqui seria equivalente, mas chamar so quando ha valor deixa a intencao
            // legivel e evita uma escrita a toa no banco.
            if (pedido.limiteDeVagas() != null) {
                programacao.definirLimiteDeVagas(sessao, id, pedido.limiteDeVagas());
            }
            contexto.status(201).json(Map.of("id", id.valor().toString()));
        });

        // RF-13: definir ou remover o limite de vagas de uma atividade ja cadastrada.
        //
        // E PUT porque a operacao e idempotente e substitui o valor inteiro: mandar 30 duas
        // vezes deixa 30, nao 60. Corpo com limiteDeVagas nulo desliga o controle.
        //
        // Sem esta rota e sem o campo no cadastro, RF-13 existia so em Java: nenhuma interface
        // conseguia ativar o controle, e por consequencia RF-14 nunca agia.
        api.put("/api/atividades/{id}/vagas", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);
            PedidoDeVagas pedido = contexto.bodyAsClass(PedidoDeVagas.class);

            programacao.definirLimiteDeVagas(sessao, atividadeId(contexto), pedido.limiteDeVagas());

            contexto.status(204);
        });

        // RF-08.
        api.post("/api/atividades/{id}/vinculos", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);
            PedidoDeVinculo pedido = contexto.bodyAsClass(PedidoDeVinculo.class);

            programacao.vincular(
                    sessao,
                    atividadeId(contexto),
                    new IdUsuario(UUID.fromString(pedido.pessoaId())),
                    PapelNaAtividade.valueOf(pedido.papel()));

            contexto.status(204);
        });
    }

    // ------------------------------------------------------------------ apoio

    /**
     * Traduz o corpo do pedido nos dados do caso de uso.
     *
     * <p>Modalidade desconhecida vira {@code IllegalArgumentException}, que o tradutor
     * transforma em 400. Escolher {@code PRESENCIAL} por padrão esconderia o erro de integração
     * e criaria um evento diferente do pedido.</p>
     */
    private static GerenciarEvento.DadosDoEvento dadosDe(PedidoDeEvento pedido) {
        return new GerenciarEvento.DadosDoEvento(
                pedido.titulo(),
                pedido.descricao(),
                ZonedDateTime.parse(pedido.inicio()),
                ZonedDateTime.parse(pedido.fim()),
                ModalidadeDoEvento.valueOf(pedido.modalidade() == null
                        ? "PRESENCIAL"
                        : pedido.modalidade().trim().toUpperCase()),
                pedido.local(),
                pedido.politicaDeInscricao() == null
                        ? null
                        : PoliticaDeInscricao.valueOf(pedido.politicaDeInscricao().trim().toUpperCase()),
                pedido.antecedenciaDeCancelamentoEmHoras());
    }

    static IdEvento eventoId(Context contexto) {
        return new IdEvento(UUID.fromString(contexto.pathParam("id")));
    }

    static IdAtividade atividadeId(Context contexto) {
        return new IdAtividade(UUID.fromString(contexto.pathParam("id")));
    }

    /**
     * Monta o filtro de RF-09 a partir dos parâmetros de consulta.
     *
     * <p>Parâmetro ausente vira {@code null}, e {@code FiltroDeProgramacao} trata nulo como
     * "não restringe". A regra de combinação continua no domínio; aqui só se traduz texto em
     * objeto de valor.</p>
     */
    private static FiltroDeProgramacao filtroDe(Context contexto) {
        return new FiltroDeProgramacao(
                valor(contexto, "data", LocalDate::parse),
                valor(contexto, "trilha", Trilha::new),
                valor(contexto, "tipo", TipoDeAtividade::new),
                valor(contexto, "local", Local::new),
                valor(contexto, "categoria", Categoria::new));
    }

    private static <T> T valor(Context contexto, String parametro, java.util.function.Function<String, T> converter) {
        String texto = contexto.queryParam(parametro);
        return texto == null || texto.isBlank() ? null : converter.apply(texto.trim());
    }

    /**
     * Uma data que qualquer cliente consegue ler.
     *
     * <h2>Por que não {@code ZonedDateTime.toString()}</h2>
     *
     * <p>Ele produz {@code 2026-10-20T09:00-03:00[America/Sao_Paulo]}. O sufixo entre colchetes
     * é <b>extensão da biblioteca do Java</b>, e não faz parte do ISO-8601 — nenhum outro
     * ecossistema o parseia. No navegador, {@code new Date(...)} devolvia <b>Invalid Date</b>, e
     * como toda tela do site formata data, o defeito aparecia em todas elas de uma vez.</p>
     *
     * <p>O que sai agora é {@code ISO_OFFSET_DATE_TIME}: o deslocamento basta para situar o
     * instante, e é o que o cliente precisa para renderizar. O <b>nome</b> do fuso continua
     * publicado, em campo próprio — ver {@code fuso}.</p>
     */
    private static String iso(ZonedDateTime momento) {
        return momento.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    static Map<String, Object> retrato(Evento evento) {
        Map<String, Object> retrato = new java.util.LinkedHashMap<>();
        retrato.put("id", evento.id().valor().toString());
        retrato.put("organizadorId", evento.organizadorId().valor().toString());
        retrato.put("titulo", evento.titulo().valor());
        retrato.put("descricao", evento.descricao().valor());
        retrato.put("modalidade", evento.modalidade().name());
        retrato.put("local", evento.local().map(LocalDoEvento::valor).orElse(null));
        retrato.put("politicaDeInscricao", evento.politicaDeInscricao().name());
        retrato.put("antecedenciaDeCancelamentoEmHoras", evento.antecedenciaDeCancelamento().horas());
        // RF-15: o prazo ja calculado, para a tela nao refazer a conta -- e nao errar.
        retrato.put("prazoDeCancelamento", evento.prazoDeCancelamento().toString());
        retrato.put("inicio", iso(evento.periodo().inicio()));
        retrato.put("fim", iso(evento.periodo().fim()));
        // RN-20: o deslocamento situa o instante; o NOME do fuso e o que sobrevive a mudanca de
        // horario de verao. Tirar o colchete da data nao pode significar perder essa informacao.
        retrato.put("fuso", evento.periodo().fuso().getId());
        retrato.put("situacao", evento.situacao().name());
        retrato.put("visivelPublicamente", evento.estaVisivelPublicamente());
        return retrato;
    }

    /**
     * RF-11: a programação com o <b>nome</b> de cada pessoa vinculada, e não só o identificador.
     *
     * <p>Uma consulta ao repositório de usuários resolve todos os vínculos de uma vez; buscar
     * pessoa por pessoa dentro do laço de atividades faria uma consulta por vínculo.</p>
     */
    private List<Map<String, Object>> comNomes(List<Atividade> daProgramacao) {
        Map<IdUsuario, String> nomes = programacao.nomesDasPessoas(daProgramacao);
        return daProgramacao.stream().map(atividade -> retrato(atividade, nomes)).toList();
    }

    static Map<String, Object> retrato(Atividade atividade) {
        return retrato(atividade, Map.of());
    }

    static Map<String, Object> retrato(Atividade atividade, Map<IdUsuario, String> nomes) {
        List<Map<String, String>> pessoas = new ArrayList<>();
        for (VinculoDePessoa vinculo : atividade.vinculos()) {
            Map<String, String> pessoa = new java.util.LinkedHashMap<>();
            pessoa.put("pessoaId", vinculo.pessoaId().valor().toString());
            pessoa.put("nome", nomes.get(vinculo.pessoaId()));
            pessoa.put("papel", vinculo.papel().name());
            pessoas.add(pessoa);
        }

        Map<String, Object> retrato = new java.util.LinkedHashMap<>();
        retrato.put("id", atividade.id().valor().toString());
        retrato.put("eventoId", atividade.eventoId().valor().toString());
        retrato.put("titulo", atividade.titulo());
        retrato.put("tipo", atividade.tipo().nome());
        retrato.put("inicio", iso(atividade.horario().inicio()));
        retrato.put("fim", iso(atividade.horario().fim()));
        retrato.put("fuso", atividade.horario().inicio().getZone().getId());
        retrato.put("local", atividade.local().nome());
        retrato.put("trilha", atividade.trilha().nome());
        retrato.put("categoria", atividade.categoria().map(Categoria::nome).orElse(null));
        retrato.put("criterioDePresenca", atividade.criterioDePresenca().name());
        retrato.put("limiteDeVagas", atividade.limiteDeVagas().orElse(null));
        retrato.put("pessoas", pessoas);
        return retrato;
    }
}
