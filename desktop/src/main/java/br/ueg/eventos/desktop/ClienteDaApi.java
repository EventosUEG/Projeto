package br.ueg.eventos.desktop;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * O acesso do desktop aos dados — inteiramente por HTTP, decisão E-09.
 *
 * <h2>Por que o desktop não chama os casos de uso diretamente</h2>
 *
 * <p>Seria possível: bastaria o módulo depender de {@code aplicacao} e montar o grafo como a API
 * monta. E seria mais rápido, sem serialização no meio.</p>
 *
 * <p>Só que RNF-02 pede <i>"contratos de backend únicos para consumidores, mesma fonte de
 * dados"</i>. Com acesso direto, nada impediria a tela de ler por um caminho e o site por outro,
 * e os dois divergirem — e o requisito viraria uma afirmação de documento. Falando o mesmo HTTP,
 * a garantia é estrutural: o desktop não tem como discordar do site, porque não tem outro lugar
 * de onde tirar resposta.</p>
 *
 * <p>É também o que o teste {@code CadeiaDeDependenciaTest} verifica — ele prova que o domínio
 * <b>não</b> está no classpath deste módulo.</p>
 *
 * <h2>O cookie de sessão</h2>
 *
 * <p>{@link CookieManager} guarda o cookie entre chamadas, como um navegador faria. É o que
 * permite ao desktop usar a mesma autenticação por sessão da decisão D-02 sem inventar um
 * segundo mecanismo só para ele.</p>
 */
public final class ClienteDaApi {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpClient http;
    private final String base;

    public ClienteDaApi(String base) {
        CookieManager cookies = new CookieManager();
        cookies.setCookiePolicy(CookiePolicy.ACCEPT_ALL);

        this.http = HttpClient.newBuilder().cookieHandler(cookies).build();
        this.base = base;
    }

    public static ClienteDaApi doAmbiente() {
        return new ClienteDaApi(System.getProperty("api.base",
                System.getenv().getOrDefault("API_BASE", "http://localhost:7070")));
    }

    /** Uma falha vinda da API, já com a mensagem que o servidor escreveu (RNF-07). */
    public static final class FalhaDaApi extends RuntimeException {

        private final int status;

        FalhaDaApi(int status, String mensagem) {
            super(mensagem);
            this.status = status;
        }

        public int status() {
            return status;
        }
    }

    public JsonNode get(String caminho) {
        return enviar(HttpRequest.newBuilder(URI.create(base + caminho)).GET());
    }

    public JsonNode post(String caminho, Object corpo) {
        return enviar(HttpRequest.newBuilder(URI.create(base + caminho))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(escrever(corpo), StandardCharsets.UTF_8)));
    }

    /** PUT — substitui um valor inteiro; usado por RF-13 (limite de vagas). */
    public JsonNode put(String caminho, Object corpo) {
        return enviar(HttpRequest.newBuilder(URI.create(base + caminho))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(escrever(corpo), StandardCharsets.UTF_8)));
    }

    public JsonNode delete(String caminho) {
        return enviar(HttpRequest.newBuilder(URI.create(base + caminho)).DELETE());
    }

    /** Baixa texto cru — usado pela exportação CSV de RF-31, que não é JSON. */
    public String texto(String caminho) {
        try {
            HttpResponse<String> resposta = http.send(
                    HttpRequest.newBuilder(URI.create(base + caminho)).GET().build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            if (resposta.statusCode() >= 400) {
                throw new FalhaDaApi(resposta.statusCode(), mensagemDe(resposta.body()));
            }
            return resposta.body();
        } catch (IOException | InterruptedException falha) {
            return interrompido(falha);
        }
    }

    public static String parametro(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------ interno

    private JsonNode enviar(HttpRequest.Builder construtor) {
        try {
            HttpResponse<String> resposta = http.send(
                    construtor.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            String corpo = resposta.body();
            if (resposta.statusCode() >= 400) {
                throw new FalhaDaApi(resposta.statusCode(), mensagemDe(corpo));
            }
            return corpo == null || corpo.isBlank() ? JSON.nullNode() : JSON.readTree(corpo);
        } catch (IOException | InterruptedException falha) {
            return interrompido(falha);
        }
    }

    /** A API devolve {@code {"erro": "..."}}; fora disso, mostra-se o que veio. */
    private static String mensagemDe(String corpo) {
        try {
            JsonNode json = JSON.readTree(corpo);
            return json.has("erro") ? json.get("erro").asText() : corpo;
        } catch (IOException naoEraJson) {
            return corpo == null || corpo.isBlank() ? "A API não respondeu." : corpo;
        }
    }

    private static <T> T interrompido(Exception falha) {
        if (falha instanceof InterruptedException) {
            Thread.currentThread().interrupt();
        }
        throw new FalhaDaApi(0,
                "Não foi possível falar com a API. Ela está no ar? " + falha.getMessage());
    }

    private static String escrever(Object corpo) {
        try {
            return JSON.writeValueAsString(corpo == null ? Map.of() : corpo);
        } catch (IOException falha) {
            throw new IllegalStateException("Corpo de requisição inválido.", falha);
        }
    }
}
