package br.ueg.eventos.api;

import br.ueg.eventos.aplicacao.casodeuso.RealizarInscricao;
import br.ueg.eventos.aplicacao.casodeuso.SessaoDeUsuario;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.inscricao.IdInscricao;
import io.javalin.Javalin;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * RF-12 a RF-19 — inscrever, escolher atividade, consultar agenda e cancelar.
 *
 * <h2>O que o corpo do pedido NÃO carrega</h2>
 *
 * <p>Não carrega o limite de vagas. A capacidade é configuração da atividade (RF-13), lida de
 * {@code atividade.limiteDeVagas()} dentro do caso de uso. Se viesse daqui, duas telas poderiam
 * informar limites diferentes para a mesma atividade e confirmar números incompatíveis de
 * inscritos — e o erro só apareceria quando alguém contasse as cadeiras.</p>
 *
 * <p>Vale a mesma leitura para o cancelamento: o que ele recebe é o prazo-limite do evento, que
 * é do evento e não da inscrição.</p>
 */
final class RotasDeInscricao {

    private final Sessoes sessoes;
    private final RealizarInscricao inscricoes;

    RotasDeInscricao(Sessoes sessoes, RealizarInscricao inscricoes) {
        this.sessoes = sessoes;
        this.inscricoes = inscricoes;
    }

    record PedidoDeInscricao(String eventoId, String atividadeId) {}

    void registrarEm(Javalin api) {

        // RF-12 a RF-16: inscrever-se, escolhendo ou nao uma atividade.
        api.post("/api/inscricoes", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);
            PedidoDeInscricao pedido = contexto.bodyAsClass(PedidoDeInscricao.class);

            IdInscricao id = inscricoes.executar(
                    sessao,
                    new IdEvento(UUID.fromString(pedido.eventoId())),
                    pedido.atividadeId() == null || pedido.atividadeId().isBlank()
                            ? null
                            : new IdAtividade(UUID.fromString(pedido.atividadeId())));

            contexto.status(201).json(Map.of("id", id.valor().toString()));
        });

        // RF-15: cancelar. E DELETE porque, do ponto de vista de quem usa, a inscricao deixa de
        // valer -- mas a linha permanece no banco com situacao CANCELADA, que e o que RN-12 pede.
        //
        // Nao ha corpo, e essa ausencia e a correcao de um defeito: o prazo vinha daqui, entao
        // qualquer cliente escolhia o proprio limite. Agora ele e derivado do evento, no caso de
        // uso. Um corpo enviado por engano e simplesmente ignorado.
        api.delete("/api/inscricoes/{id}", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);

            inscricoes.cancelar(sessao, new IdInscricao(UUID.fromString(contexto.pathParam("id"))));

            contexto.status(204);
        });

        // RF-15: as inscricoes confirmadas desta pessoa neste evento. E o insumo do botao de
        // cancelar: a agenda devolve atividade, e atividade nao carrega IdInscricao.
        api.get("/api/eventos/{id}/inscricoes", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);

            contexto.json(inscricoes.minhasInscricoes(sessao, RotasDeEvento.eventoId(contexto)).stream()
                    .map(RotasDeInscricao::retrato)
                    .toList());
        });

        // RF-17: a agenda pessoal, derivada das inscricoes confirmadas (decisao E-02).
        api.get("/api/eventos/{id}/agenda", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);

            contexto.json(inscricoes.agendaPessoal(sessao, RotasDeEvento.eventoId(contexto)).stream()
                    .map(RotasDeEvento::retrato)
                    .toList());
        });
    }

    /**
     * O retrato de uma inscrição.
     *
     * <p>Não traz o participante: esta rota só devolve as inscrições de quem está na sessão, e
     * repetir o identificador em cada linha convidaria alguma tela a filtrar por ele — o que
     * seria filtrar no cliente algo que o servidor já garantiu.</p>
     */
    private static Map<String, Object> retrato(br.ueg.eventos.dominio.inscricao.Inscricao inscricao) {
        Map<String, Object> retrato = new LinkedHashMap<>();
        retrato.put("id", inscricao.id().valor().toString());
        retrato.put("eventoId", inscricao.eventoId().valor().toString());
        retrato.put(
                "atividadeId",
                inscricao.atividadeId().map(id -> id.valor().toString()).orElse(null));
        retrato.put("situacao", inscricao.situacao().name());
        return retrato;
    }

}
