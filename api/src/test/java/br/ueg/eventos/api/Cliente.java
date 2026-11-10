package br.ueg.eventos.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Cliente HTTP dos testes de API — o mesmo papel que o navegador cumpre para o site.
 *
 * <h2>O cookie de sessão é guardado, e é isso que torna o teste realista</h2>
 *
 * <p>{@link CookieManager} preserva o cookie de sessão entre requisições, exatamente como um
 * navegador. Sem ele, cada chamada chegaria sem sessão e nenhum fluxo autenticado seria
 * testável — e o teste acabaria contornando a autenticação em vez de exercitá-la.</p>
 *
 * <p>É o que permite ao teste "entrar como organizador" e, depois, "entrar como Ana": trocar de
 * sessão é fazer login de novo, como uma pessoa faria.</p>
 */
final class Cliente {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpClient http;
    private final String base;

    Cliente(int porta) {
        CookieManager cookies = new CookieManager();
        cookies.setCookiePolicy(CookiePolicy.ACCEPT_ALL);

        this.http = HttpClient.newBuilder().cookieHandler(cookies).build();
        this.base = "http://localhost:" + porta;
    }

    Resposta get(String caminho) {
        return enviar(requisicao(caminho).GET());
    }

    Resposta post(String caminho, Object corpo) {
        return enviar(requisicao(caminho)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(escrever(corpo), StandardCharsets.UTF_8)));
    }

    Resposta put(String caminho, Object corpo) {
        return enviar(requisicao(caminho)
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(escrever(corpo), StandardCharsets.UTF_8)));
    }

    Resposta delete(String caminho) {
        return enviar(requisicao(caminho).DELETE());
    }

    /**
     * DELETE com corpo — é o que {@code DELETE /api/inscricoes/{id}} espera, para receber o
     * prazo-limite do evento. O construtor não tem atalho para isso, daí o {@code method}.
     */
    Resposta delete(String caminho, Object corpo) {
        return enviar(requisicao(caminho)
                .header("Content-Type", "application/json")
                .method("DELETE", HttpRequest.BodyPublishers.ofString(escrever(corpo), StandardCharsets.UTF_8)));
    }

    private HttpRequest.Builder requisicao(String caminho) {
        return HttpRequest.newBuilder(URI.create(base + caminho));
    }

    private Resposta enviar(HttpRequest.Builder construtor) {
        try {
            HttpResponse<String> resposta =
                    http.send(construtor.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new Resposta(resposta.statusCode(), resposta.body());
        } catch (IOException | InterruptedException falha) {
            if (falha instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException("Falha ao chamar a API de teste.", falha);
        }
    }

    private static String escrever(Object corpo) {
        try {
            return JSON.writeValueAsString(corpo);
        } catch (IOException falha) {
            throw new IllegalStateException("Corpo de requisição inválido.", falha);
        }
    }

    /** O que a API devolveu: código, texto bruto e as formas já convertidas. */
    record Resposta(int status, String corpo) {

        @SuppressWarnings("unchecked")
        Map<String, Object> json() {
            return ler(Map.class);
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> lista() {
            return ler(List.class);
        }

        private <T> T ler(Class<T> tipo) {
            try {
                return JSON.readValue(corpo, tipo);
            } catch (IOException falha) {
                throw new IllegalStateException(
                        "A resposta não era o JSON esperado (status " + status + "): " + corpo, falha);
            }
        }
    }
}
