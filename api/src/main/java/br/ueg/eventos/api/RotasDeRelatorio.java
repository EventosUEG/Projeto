package br.ueg.eventos.api;

import br.ueg.eventos.aplicacao.casodeuso.ExportadorCsv;
import br.ueg.eventos.aplicacao.casodeuso.Relatorios;
import br.ueg.eventos.aplicacao.casodeuso.SessaoDeUsuario;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * RF-29, RF-30 e RF-31 — relatórios e exportação em CSV.
 *
 * <h2>O mesmo relatório sai em JSON e em CSV</h2>
 *
 * <p>As rotas {@code /api/relatorios/inscritos} e {@code .../inscritos.csv} chamam o <b>mesmo</b>
 * caso de uso e diferem só no formato da resposta. Nenhum número é calculado duas vezes, então o
 * CSV não tem como discordar da tela — que é um jeito clássico de relatório perder a
 * credibilidade.</p>
 *
 * <h2>Três cabeçalhos que fazem o download funcionar</h2>
 *
 * <p><b>{@code Content-Type: text/csv; charset=utf-8}</b> diz ao navegador como interpretar os
 * bytes. <b>{@code Content-Disposition: attachment}</b> faz baixar em vez de exibir como texto na
 * aba. E o corpo é escrito em bytes UTF-8 explicitamente, com o BOM que {@code ExportadorCsv}
 * coloca — sem ele, o Excel em português abre "Avaliação" como "AvaliaÃ§Ã£o".</p>
 */
final class RotasDeRelatorio {

    private final Sessoes sessoes;
    private final Relatorios relatorios;

    RotasDeRelatorio(Sessoes sessoes, Relatorios relatorios) {
        this.sessoes = sessoes;
        this.relatorios = relatorios;
    }

    private static final List<String> CABECALHO_DE_INSCRITOS =
            List.of("Participante", "E-mail", "Atividade", "Situação");

    private static final List<String> CABECALHO_DE_FREQUENCIA =
            List.of("Participante", "E-mail", "Atividade", "Situação", "Marcações");

    void registrarEm(Javalin api) {

        // RF-29: linhas E totalizacoes. O CSV logo abaixo continua so com as linhas -- uma
        // linha de total no meio de um arquivo de dados quebra quem for abri-lo numa planilha
        // dinamica, e RF-31 pede um arquivo portatil, nao um relatorio formatado.
        api.get("/api/relatorios/inscritos", contexto -> {
            var relatorio = inscritos(contexto);

            contexto.json(Map.of(
                    "total", relatorio.total(),
                    "porSituacao", relatorio.porSituacao(),
                    "linhas", relatorio.linhas().stream()
                            .map(linha -> Map.of(
                                    "participante", linha.participante(),
                                    "email", linha.email(),
                                    "atividade", linha.atividade(),
                                    "situacao", linha.situacao()))
                            .toList()));
        });

        api.get("/api/relatorios/inscritos.csv", contexto ->
                baixarCsv(contexto, "inscritos.csv", ExportadorCsv.montar(
                        CABECALHO_DE_INSCRITOS,
                        inscritos(contexto).linhas().stream()
                                .map(linha -> List.of(
                                        linha.participante(),
                                        linha.email(),
                                        linha.atividade(),
                                        linha.situacao()))
                                .toList())));

        // RF-30.
        api.get("/api/relatorios/frequencia", contexto ->
                contexto.json(frequencia(contexto)));

        api.get("/api/relatorios/frequencia.csv", contexto ->
                baixarCsv(contexto, "frequencia.csv", ExportadorCsv.montar(
                        CABECALHO_DE_FREQUENCIA,
                        frequencia(contexto).stream()
                                .map(linha -> List.of(
                                        linha.participante(),
                                        linha.email(),
                                        linha.atividade(),
                                        linha.situacao(),
                                        String.valueOf(linha.marcacoes())))
                                .toList())));
    }

    private Relatorios.RelatorioDeInscritos inscritos(Context contexto) {
        SessaoDeUsuario sessao = sessoes.exigir(contexto);
        String atividade = contexto.queryParam("atividade");

        return relatorios.inscritos(
                sessao,
                new IdEvento(UUID.fromString(exigirParametro(contexto, "evento"))),
                atividade == null || atividade.isBlank()
                        ? null
                        : new IdAtividade(UUID.fromString(atividade)));
    }

    private List<Relatorios.LinhaDeFrequencia> frequencia(Context contexto) {
        SessaoDeUsuario sessao = sessoes.exigir(contexto);

        return relatorios.frequencia(
                sessao, new IdAtividade(UUID.fromString(exigirParametro(contexto, "atividade"))));
    }

    /** RF-31: a resposta é um arquivo, e o navegador precisa saber disso. */
    private static void baixarCsv(Context contexto, String nomeDoArquivo, String csv) {
        contexto.contentType("text/csv; charset=utf-8")
                .header("Content-Disposition", "attachment; filename=\"" + nomeDoArquivo + "\"")
                .result(csv.getBytes(StandardCharsets.UTF_8));
    }

    private static String exigirParametro(Context contexto, String nome) {
        String valor = contexto.queryParam(nome);
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("O parâmetro '" + nome + "' é obrigatório.");
        }
        return valor;
    }
}
