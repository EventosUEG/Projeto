package br.ueg.eventos.api;

import br.ueg.eventos.aplicacao.casodeuso.GerenciarFrequencia;
import br.ueg.eventos.aplicacao.casodeuso.SessaoDeUsuario;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.frequencia.SituacaoDePresenca;
import br.ueg.eventos.dominio.frequencia.TipoDeMarcacao;
import br.ueg.eventos.dominio.frequencia.TokenDeFrequencia;
import io.javalin.Javalin;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * RF-20 a RF-23 — QR Code, leitura, correção manual e situação de presença.
 *
 * <h2>O token não viaja inteiro — e já viajou</h2>
 *
 * <p>{@code POST /token} devolve valor e validade, e a leitura manda <b>só o valor</b>. Quem
 * responde "eu emiti isto, para esta atividade, e ainda vale?" é a tabela {@code token_frequencia},
 * consultada pelo caso de uso.</p>
 *
 * <p><b>Como era antes, e por que mudou.</b> O servidor não guardava o token: os dois campos iam
 * e voltavam pelo cliente, e a verificação comparava a validade que o próprio cliente informara.
 * Medido contra o MariaDB, um participante inscrito enviava um valor inventado com validade no
 * ano 2099 e ficava <b>PRESENTE</b> sem ler QR Code nenhum — e RF-26, que exige presença validada,
 * herdava o furo. Decisão <b>D-05</b>, fechada em 13/09/2026.</p>
 *
 * <p><b>RNF-11 também fechou.</b> A releitura do mesmo código pela mesma pessoa é operação sem
 * efeito: responde 204 e não acrescenta linha ao histórico. O par (token, participante) é chave
 * primária em {@code consumo_de_token}, e é a própria chave que responde "já usou?".</p>
 */
final class RotasDeFrequencia {

    private final Sessoes sessoes;
    private final GerenciarFrequencia frequencia;

    RotasDeFrequencia(Sessoes sessoes, GerenciarFrequencia frequencia) {
        this.sessoes = sessoes;
        this.frequencia = frequencia;
    }

    record PedidoDeToken(Integer minutosDeValidade) {}

    /**
     * O corpo da leitura do QR Code — RF-21.
     *
     * <p><b>Só o valor.</b> A validade era campo deste record e vinha do cliente; hoje ela é
     * lida da linha gravada na emissão. Enquanto vinha daqui, quem estava sendo verificado é
     * que dizia até quando o código valia. Decisão D-05.</p>
     */
    record PedidoDeMarcacao(String valorDoToken, String tipo) {}

    record PedidoDeCorrecao(String participanteId, String tipo, String motivo) {}

    void registrarEm(Javalin api) {

        // RF-20: o organizador gera o QR Code da atividade.
        api.post("/api/atividades/{id}/token", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);
            PedidoDeToken pedido = corpoDeToken(contexto);

            TokenDeFrequencia token = frequencia.gerarToken(
                    sessao,
                    RotasDeEvento.atividadeId(contexto),
                    Duration.ofMinutes(pedido.minutosDeValidade() == null ? 30 : pedido.minutosDeValidade()));

            contexto.status(201).json(Map.of(
                    "valor", token.valor(),
                    "expiraEm", token.expiraEm().toString()));
        });

        // RF-21: o participante marca presenca lendo o QR Code.
        api.post("/api/atividades/{id}/frequencia", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);
            PedidoDeMarcacao pedido = contexto.bodyAsClass(PedidoDeMarcacao.class);

            frequencia.registrarPorQrCode(
                    sessao,
                    RotasDeEvento.atividadeId(contexto),
                    pedido.valorDoToken(),
                    TipoDeMarcacao.valueOf(pedido.tipo()));

            contexto.status(204);
        });

        // RF-22: lancamento ou correcao manual, por quem esta autorizado.
        api.post("/api/atividades/{id}/frequencia/correcao", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);
            PedidoDeCorrecao pedido = contexto.bodyAsClass(PedidoDeCorrecao.class);

            frequencia.corrigirManualmente(
                    sessao,
                    new IdUsuario(UUID.fromString(pedido.participanteId())),
                    RotasDeEvento.atividadeId(contexto),
                    TipoDeMarcacao.valueOf(pedido.tipo()),
                    pedido.motivo());

            contexto.status(204);
        });

        // RF-23: a situacao de QUEM PERGUNTA. Sem exigir permissao -- ninguem precisa de
        // autorizacao para saber se marcou a propria presenca --, e sem receber o participante
        // como parametro, o que torna impossivel perguntar pela de outra pessoa.
        api.get("/api/atividades/{id}/minha-frequencia", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);

            var propria = frequencia.minhaSituacao(sessao, RotasDeEvento.atividadeId(contexto));

            contexto.json(Map.of(
                    "situacao", propria.situacao().name(),
                    // E o relogio do SERVIDOR comparado ao fim da atividade. Nada aqui
                    // recusa marcacao: quem fecha a janela de verdade e a validade do token,
                    // decidida pelo organizador a cada emissao. Este campo so existe para a
                    // tela escolher entre "nao marcado" e "fora do prazo".
                    "foraDoPrazo", propria.foraDoPrazo(),
                    "marcacoes", propria.marcacoes().stream().map(Enum::name).sorted().toList()));
        });

        // RF-23: a situacao de cada participante, pela regra da atividade (RF-19).
        api.get("/api/atividades/{id}/frequencia", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);

            Map<IdUsuario, SituacaoDePresenca> situacoes =
                    frequencia.situacaoPorParticipante(sessao, RotasDeEvento.atividadeId(contexto));

            List<Map<String, String>> retrato = new ArrayList<>();
            situacoes.forEach((participante, situacao) -> retrato.add(Map.of(
                    "participanteId", participante.valor().toString(),
                    "situacao", situacao.name())));

            contexto.json(retrato);
        });
    }

    private static PedidoDeToken corpoDeToken(io.javalin.http.Context contexto) {
        String corpo = contexto.body();
        return corpo == null || corpo.isBlank()
                ? new PedidoDeToken(null)
                : contexto.bodyAsClass(PedidoDeToken.class);
    }
}
