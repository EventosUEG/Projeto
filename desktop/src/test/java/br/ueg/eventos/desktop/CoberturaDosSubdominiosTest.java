package br.ueg.eventos.desktop;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A janela do organizador alcança os quatro subdomínios da equipe.
 *
 * <h2>Por que ler o arquivo-fonte</h2>
 *
 * <p>O que se quer provar é que a tela <b>chama</b> determinados endpoints. Isso não se observa
 * por reflexão: o caminho é uma constante dentro de um método, e abrir a janela numa suíte de
 * testes exigiria ambiente gráfico, que o servidor de integração pode não ter.</p>
 *
 * <p>Ler o fonte é uma verificação grosseira, e é assumida como tal: ela não prova que o botão
 * funciona — isso quem prova é {@code ApiTest}, por HTTP real, contra os mesmos endpoints. O que
 * ela prova é que a chamada não <b>desapareceu</b>, que é a regressão de que se tem medo aqui.</p>
 */
class CoberturaDosSubdominiosTest {

    private static final Path JANELA =
            Path.of("src", "main", "java", "br", "ueg", "eventos", "desktop", "JanelaDoOrganizador.java");

    @Test
    @DisplayName("Augusto — evento e relatórios: criar, publicar, encerrar e exportar CSV")
    void areaDeAugusto() throws IOException {
        String fonte = fonte();

        assertTrue(fonte.contains("/api/eventos"), "RF-04: criar evento");
        assertTrue(fonte.contains("/publicacao"), "RF-04: publicar");
        assertTrue(fonte.contains("/api/relatorios/inscritos"), "RF-29");
        assertTrue(fonte.contains("/api/relatorios/frequencia.csv"), "RF-30 e RF-31");
    }

    @Test
    @DisplayName("Israell — programação: cadastrar atividade e vincular pessoas (RF-08)")
    void areaDeIsraell() throws IOException {
        String fonte = fonte();

        assertTrue(fonte.contains("/atividades"), "RF-05 a RF-07: cadastrar atividade");
        assertTrue(
                fonte.contains("/api/meus-eventos/"),
                "RF-06: a programação do organizador vem da rota dele, que enxerga rascunho");
        assertTrue(fonte.contains("/vinculos"), "RF-08: vincular pessoa com papel");
    }

    @Test
    @DisplayName("Rebeca — frequência: QR Code, correção manual e situação de presença")
    void areaDeRebeca() throws IOException {
        String fonte = fonte();

        assertTrue(fonte.contains("/token"), "RF-20: gerar QR Code");
        assertTrue(fonte.contains("/frequencia/correcao"), "RF-22: corrigir manualmente");
        assertTrue(fonte.contains("/frequencia\""), "RF-23: situação por participante");
    }

    @Test
    @DisplayName("Igor — avaliação: criar questionário (RF-24, RF-25) e consolidar (RF-28)")
    void areaDeIgor() throws IOException {
        String fonte = fonte();

        assertTrue(fonte.contains("/questionario"), "RF-24 e RF-25: criar o questionário");
        assertTrue(fonte.contains("/consolidacao"), "RF-28: consolidar os resultados");
    }

    private static String fonte() throws IOException {
        return Files.readString(JANELA, StandardCharsets.UTF_8);
    }
}
