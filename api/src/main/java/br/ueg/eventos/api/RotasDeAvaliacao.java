package br.ueg.eventos.api;

import br.ueg.eventos.aplicacao.casodeuso.GerenciarAvaliacao;
import br.ueg.eventos.aplicacao.casodeuso.SessaoDeUsuario;
import br.ueg.eventos.dominio.avaliacao.EscalaNumerica;
import br.ueg.eventos.dominio.avaliacao.FormaDeResposta;
import br.ueg.eventos.dominio.avaliacao.JanelaDeRespostas;
import br.ueg.eventos.dominio.avaliacao.Opcao;
import br.ueg.eventos.dominio.avaliacao.Pergunta;
import br.ueg.eventos.dominio.avaliacao.PerguntaEscala;
import br.ueg.eventos.dominio.avaliacao.PerguntaEscolhaUnica;
import br.ueg.eventos.dominio.avaliacao.PerguntaTexto;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeEdicao;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeIdentificacao;
import br.ueg.eventos.dominio.avaliacao.Questionario;
import br.ueg.eventos.dominio.avaliacao.ResultadoConsolidado;
import br.ueg.eventos.dominio.avaliacao.ResumoDaPergunta;
import io.javalin.Javalin;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RF-24 a RF-28 — questionário, resposta e consolidação.
 *
 * <h2>O que a API não devolve</h2>
 *
 * <p>O autor de uma submissão nunca aparece no JSON — nem quando o questionário é IDENTIFICADA.
 * O que sai é {@code autorApresentavel()}, que é a política de identificação aplicada (RN-15).
 * Uma rota que devolvesse {@code autorId} deixaria a decisão de exibir nas mãos de cada tela, e
 * bastaria uma esquecer.</p>
 *
 * <h2>Perguntas chegam como um formato só, e viram três tipos</h2>
 *
 * <p>{@link PedidoDePergunta} tem os campos de todos os tipos, e {@link #montarPergunta}
 * escolhe qual construir. Isso é tradução de JSON para objeto, e acontece na borda — que é o
 * lugar certo. Depois daqui ninguém pergunta o tipo: a validação de conteúdo é polimórfica.</p>
 */
final class RotasDeAvaliacao {

    private final Sessoes sessoes;
    private final GerenciarAvaliacao avaliacao;

    RotasDeAvaliacao(Sessoes sessoes, GerenciarAvaliacao avaliacao) {
        this.sessoes = sessoes;
        this.avaliacao = avaliacao;
    }

    record PedidoDePergunta(
            String tipo,
            String enunciado,
            Boolean obrigatoria,
            Integer tamanhoMaximo,
            Integer escalaMinimo,
            Integer escalaMaximo,
            List<String> opcoes) {}

    record PedidoDeQuestionario(
            String titulo,
            String instrucoes,
            String politicaDeIdentificacao,
            String politicaDeEdicao,
            String janelaInicio,
            String janelaFim,
            List<PedidoDePergunta> perguntas) {}

    record PedidoDeResposta(List<String> conteudos) {}

    void registrarEm(Javalin api) {

        // RF-24 e RF-25.
        api.post("/api/atividades/{id}/questionario", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);
            PedidoDeQuestionario pedido = contexto.bodyAsClass(PedidoDeQuestionario.class);

            avaliacao.criarQuestionario(
                    sessao,
                    RotasDeEvento.atividadeId(contexto),
                    pedido.titulo(),
                    pedido.instrucoes(),
                    PoliticaDeIdentificacao.valueOf(pedido.politicaDeIdentificacao()),
                    PoliticaDeEdicao.valueOf(pedido.politicaDeEdicao()),
                    new JanelaDeRespostas(
                            LocalDateTime.parse(pedido.janelaInicio()),
                            LocalDateTime.parse(pedido.janelaFim())),
                    pedido.perguntas().stream().map(RotasDeAvaliacao::montarPergunta).toList());

            contexto.status(201);
        });

        // O questionario para preencher. Publico: quem vai responder precisa ve-lo antes de
        // saber se e elegivel -- a elegibilidade e verificada no envio, com o motivo (RF-26).
        api.get("/api/atividades/{id}/questionario", contexto ->
                contexto.json(retrato(avaliacao.consultar(RotasDeEvento.atividadeId(contexto)))));

        // RF-26 e RF-27: responder. As respostas vao na ORDEM das perguntas.
        api.post("/api/atividades/{id}/avaliacoes", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);
            PedidoDeResposta pedido = contexto.bodyAsClass(PedidoDeResposta.class);

            // Os conteudos vao como texto, na ORDEM das perguntas. A borda nao carrega o
            // questionario para casar pergunta e resposta: fazer isso aqui significaria uma
            // segunda leitura, e as perguntas dela nao sao as mesmas instancias que o caso de
            // uso vai usar -- era exatamente esse o defeito que quebrava RF-26 em producao.
            var submissao = avaliacao.responder(
                    sessao, RotasDeEvento.atividadeId(contexto), pedido.conteudos());

            contexto.status(201).json(Map.of(
                    "situacao", submissao.situacao().name(),
                    "autor", submissao.autorApresentavel(),
                    "dataHora", submissao.dataHoraSubmissao().toString()));
        });

        // RF-28.
        api.get("/api/atividades/{id}/consolidacao", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);
            contexto.json(retrato(avaliacao.consolidar(sessao, RotasDeEvento.atividadeId(contexto))));
        });

        api.get("/api/eventos/{id}/consolidacao", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);

            contexto.json(avaliacao.consolidarEvento(sessao, RotasDeEvento.eventoId(contexto)).stream()
                    .map(RotasDeAvaliacao::retrato)
                    .toList());
        });
    }

    // ------------------------------------------------------------------ apoio

    /**
     * Traduz o pedido em uma das três subclasses de {@code Pergunta}.
     *
     * <p>Tipo desconhecido lança {@code IllegalArgumentException}, que vira 400. Escolher um tipo
     * padrão esconderia o erro de integração e produziria um questionário diferente do pedido.</p>
     */
    private static Pergunta montarPergunta(PedidoDePergunta pedido) {
        boolean obrigatoria = pedido.obrigatoria() != null && pedido.obrigatoria();

        return switch (pedido.tipo() == null ? "" : pedido.tipo().toUpperCase()) {
            case "TEXTO" -> new PerguntaTexto(
                    pedido.enunciado(), obrigatoria,
                    pedido.tamanhoMaximo() == null ? 1000 : pedido.tamanhoMaximo());
            case "ESCALA" -> new PerguntaEscala(
                    pedido.enunciado(), obrigatoria,
                    new EscalaNumerica(pedido.escalaMinimo(), pedido.escalaMaximo()));
            case "ESCOLHA_UNICA" -> new PerguntaEscolhaUnica(
                    pedido.enunciado(), obrigatoria,
                    pedido.opcoes().stream().map(Opcao::new).toList());
            default -> throw new IllegalArgumentException(
                    "Tipo de pergunta desconhecido: " + pedido.tipo()
                            + ". Use TEXTO, ESCALA ou ESCOLHA_UNICA.");
        };
    }

    /**
     * O retrato de uma pergunta — RF-25, <i>"cada tipo é <b>exibido</b>"</i>.
     *
     * <h2>Duas descrições, dois destinatários</h2>
     *
     * <p>{@code formato} é a frase que orienta quem preenche (RNF-07). {@code tipo},
     * {@code opcoes}, {@code minimo}, {@code maximo} e {@code tamanhoMaximo} são o que a tela
     * usa para montar o controle certo — lista, campo numérico com limites ou caixa de texto.
     * Antes de a forma existir, só a frase atravessava, e o site desenhava um campo de texto
     * livre para os três tipos.</p>
     *
     * <p>Nenhum {@code instanceof} aqui: quem responde é {@code Pergunta.formaDeResposta()}, no
     * domínio. Um quarto tipo de pergunta aparece nesta rota sem que ela mude.</p>
     *
     * <p>{@code LinkedHashMap} e não {@code Map.of} porque os campos que não se aplicam vêm
     * nulos — escala não tem tamanho máximo — e {@code Map.of} recusa valor nulo. Enviar a chave
     * com {@code null} é mais honesto que omiti-la: diz que o campo existe e não se aplica.</p>
     */
    private static Map<String, Object> retrato(Pergunta pergunta) {
        FormaDeResposta forma = pergunta.formaDeResposta();

        Map<String, Object> retrato = new LinkedHashMap<>();
        retrato.put("enunciado", pergunta.enunciado());
        retrato.put("obrigatoria", pergunta.obrigatoria());
        retrato.put("formato", pergunta.descricaoDoFormato());
        retrato.put("tipo", forma.tipo().name());
        retrato.put("opcoes", forma.opcoes());
        retrato.put("minimo", forma.minimo());
        retrato.put("maximo", forma.maximo());
        retrato.put("tamanhoMaximo", forma.tamanhoMaximo());
        return retrato;
    }

    private static Map<String, Object> retrato(Questionario questionario) {
        List<Map<String, Object>> perguntas = new ArrayList<>();
        for (Pergunta pergunta : questionario.perguntas()) {
            perguntas.add(retrato(pergunta));
        }

        Map<String, Object> retrato = new LinkedHashMap<>();
        retrato.put("atividadeId", questionario.atividade().id().valor().toString());
        retrato.put("titulo", questionario.titulo());
        retrato.put("instrucoes", questionario.instrucoes());
        retrato.put("identificacao", questionario.politicaDeIdentificacao().name());
        retrato.put("edicao", questionario.politicaDeEdicao().name());
        retrato.put("janelaInicio", questionario.janelaDeRespostas().inicio().toString());
        retrato.put("janelaFim", questionario.janelaDeRespostas().fim().toString());
        retrato.put("perguntas", perguntas);
        return retrato;
    }

    private static Map<String, Object> retrato(ResultadoConsolidado consolidado) {
        List<Map<String, String>> resumos = new ArrayList<>();
        for (ResumoDaPergunta resumo : consolidado.resumos()) {
            resumos.add(Map.of(
                    "enunciado", resumo.enunciado(),
                    "apresentacao", resumo.apresentacaoTextual()));
        }

        Map<String, Object> retrato = new LinkedHashMap<>();
        retrato.put("questionario", consolidado.tituloDoQuestionario());
        retrato.put("atividade", consolidado.tituloDaAtividade());
        retrato.put("identificacao", consolidado.politicaDeIdentificacao().name());
        retrato.put("totalDeSubmissoesValidas", consolidado.totalDeSubmissoesValidas());
        retrato.put("vazio", consolidado.vazio());
        retrato.put("resumos", resumos);
        return retrato;
    }
}
