package br.ueg.eventos.site;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * O site alcança os quatro subdomínios da equipe, e não só dois.
 *
 * <h2>Por que este teste existe</h2>
 *
 * <p>Ao conferir a entrega, o mapeamento dos 30 endpoints contra o que cada interface chama
 * mostrou nove requisitos obrigatórios implementados, testados e integrados — mas sem botão em
 * interface nenhuma. Entre eles, RF-24 a RF-28: o subdomínio de avaliação inteiro, sem tela.</p>
 *
 * <p>O item 10.1 permite interface simplificada; ele <b>não</b> permite que a simplificação seja
 * silenciosa. Um documento declarando a lacuna envelheceria em silêncio. Este teste não: se
 * alguém remover a tela de avaliação do site, a suíte fica vermelha.</p>
 *
 * <p>A verificação é por endpoint chamado, e não por elemento de tela, porque o endpoint é o que
 * prova <b>integração</b>. Um formulário bonito que não chama a API passaria em qualquer
 * asserção sobre HTML.</p>
 */
class CoberturaDosSubdominiosTest {

    @Test
    @DisplayName("Augusto — usuário e evento: catálogo, sessão e dados próprios (RF-03)")
    void areaDeAugusto() throws IOException {
        String script = conteudoDe("static/app.js");

        assertTrue(script.contains("'/api/eventos'"), "RF-10: catálogo público");
        assertTrue(script.contains("'/api/sessao'"), "RF-02: sessão");
        assertTrue(script.contains("'/api/usuarios'"), "RF-01: cadastro");
        assertTrue(script.contains("'/api/usuarios/eu'"), "RF-03: atualizar os próprios dados");
    }

    @Test
    @DisplayName("Israell — programação: atividades do evento com os filtros de RF-09")
    void areaDeIsraell() throws IOException {
        String script = conteudoDe("static/app.js");

        assertTrue(script.contains("/atividades"), "RF-11: programação do evento");
        assertTrue(script.contains("filtros"), "RF-09: filtros combináveis");
    }

    @Test
    @DisplayName("Rebeca — inscrição e frequência: inscrever, cancelar (RF-15) e marcar presença (RF-21)")
    void areaDeRebeca() throws IOException {
        String script = conteudoDe("static/app.js");

        assertTrue(script.contains("'/api/inscricoes'"), "RF-12: inscrever-se");
        assertTrue(script.contains("/agenda"), "RF-17: agenda pessoal");
        assertTrue(script.contains("/inscricoes/"), "RF-15: cancelar uma inscrição pelo identificador");
        assertTrue(script.contains("/frequencia"), "RF-21: marcar presença lendo o QR Code");
    }

    @Test
    @DisplayName("Igor — avaliação: responder o questionário da atividade (RF-26, RF-27)")
    void areaDeIgor() throws IOException {
        String script = conteudoDe("static/app.js");

        assertTrue(script.contains("/questionario"), "RF-26: obter o questionário para preencher");
        assertTrue(script.contains("/avaliacoes"), "RF-27: enviar as respostas");
    }

    private static String conteudoDe(String recurso) throws IOException {
        try (InputStream entrada =
                CoberturaDosSubdominiosTest.class.getClassLoader().getResourceAsStream(recurso)) {
            assertNotNull(entrada, recurso + " deveria estar empacotado");
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
