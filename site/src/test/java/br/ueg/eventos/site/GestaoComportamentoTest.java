package br.ueg.eventos.site;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Executa os testes de comportamento de {@code gestao.js} e falha se algum deles falhar.
 *
 * <h2>Por que este teste existe</h2>
 *
 * <p>{@link GestaoNoSiteTest} garante que o site chama as rotas certas — e garante por
 * <b>inspeção de texto</b>: ele lê o arquivo como string. Isso pega o desaparecimento de uma
 * capacidade e <b>não pega defeito nenhum dentro de uma função</b>. Um sinal invertido, um campo
 * lido com o nome errado, um {@code padStart} faltando: tudo passa verde.</p>
 *
 * <p>Esta era a fragilidade mais séria da implementação, medida em 14/09/2026: 873
 * linhas sem teste que as execute. {@code src/test/javascript/gestao.test.js} executa; esta
 * classe é a ponte para que o {@code mvn verify} as veja.</p>
 *
 * <h2>Por que o Node é opcional</h2>
 *
 * <p>A decisão <b>D-04</b> escolheu HTML, CSS e JS puros: sem framework, sem CDN, sem
 * {@code npm install}. Os testes usam {@code node:test}, que vem <b>dentro</b> do Node — nenhuma
 * dependência é baixada. Mas exigir Node acrescentaria um pré-requisito ao projeto, e a RNF-15
 * cobra que ele rode em outra máquina.</p>
 *
 * <p>Então o teste é <b>pulado</b>, com mensagem explícita, quando não há Node — exatamente a
 * disciplina que {@code BancoDeTeste} já usa para o MariaDB. Falhar deixaria {@code mvn verify}
 * vermelho na máquina de quem clonou o projeto, e uma suíte que fica vermelha por ausência de
 * ferramenta opcional deixa de ser sinal.</p>
 *
 * <h2>O fuso é fixado aqui, e não no teste</h2>
 *
 * <p>{@code comFuso} depende do fuso da máquina — é essa a função dele. Sem fixar, o teste
 * passaria em Goiânia e falharia num servidor em UTC. {@code TZ=America/Sao_Paulo} torna as
 * asserções exatas em qualquer lugar, e é o fuso dos dados de demonstração.</p>
 */
class GestaoComportamentoTest {

    private static final Path TESTES_JS =
            Path.of("src", "test", "javascript", "gestao.test.js");

    @Test
    @DisplayName("gestao.js: os 22 testes de comportamento passam (RN-20, RF-13, RF-15)")
    void comportamentoDoGestaoJs() throws IOException, InterruptedException {
        assumeTrue(Files.exists(TESTES_JS), () -> "não encontrei " + TESTES_JS.toAbsolutePath());
        assumeTrue(temNode(), () -> "Node não está instalado nesta máquina; os testes de "
                + "comportamento de gestao.js foram pulados. Instale o Node para que rodem — "
                + "nenhum pacote é baixado, `node:test` vem embutido.");

        ProcessBuilder comando = new ProcessBuilder("node", "--test", TESTES_JS.toString())
                .directory(Path.of(".").toFile())
                .redirectErrorStream(true);

        // TZ tem de estar no ambiente ANTES de o processo subir: o Node le o fuso na partida.
        comando.environment().put("TZ", "America/Sao_Paulo");

        Process processo = comando.start();
        String saida = new String(processo.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        boolean terminou = processo.waitFor(3, TimeUnit.MINUTES);

        assertEquals(true, terminou, "os testes de gestao.js não terminaram em 3 minutos");
        assertEquals(0, processo.exitValue(), () -> "gestao.js tem teste falhando:\n" + saida);
    }

    /** Node presente e executável? Perguntar custa menos que falhar sem explicar. */
    private static boolean temNode() {
        try {
            Process p = new ProcessBuilder("node", "--version").redirectErrorStream(true).start();
            return p.waitFor(30, TimeUnit.SECONDS) && p.exitValue() == 0;
        } catch (IOException | InterruptedException ausente) {
            if (ausente instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return false;
        }
    }

    @Test
    @DisplayName("o arquivo de testes de comportamento é entregue junto com o site")
    void osTestesDeComportamentoSaoEntregues() throws IOException {
        assumeTrue(Files.exists(TESTES_JS), () -> "não encontrei " + TESTES_JS.toAbsolutePath());

        List<String> linhas = Files.readAllLines(TESTES_JS, StandardCharsets.UTF_8);
        String conteudo = String.join("\n", linhas);

        // Sem `node:test` e `node:assert` isto deixaria de ser teste e viraria script.
        assertEquals(true, conteudo.contains("require('node:test')"),
                "os testes usam o executor embutido do Node, sem dependência baixada");
        assertEquals(true, conteudo.contains("require('node:assert/strict')"),
                "asserção estrita: 1 == '1' não pode passar num teste de conversão de tipo");
    }
}
