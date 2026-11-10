package br.ueg.eventos.site;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * O site faz, para organizador e administrador, tudo o que o desktop faz.
 *
 * <h2>Por que este teste existe</h2>
 *
 * <p>O item 8.1.5 pede que as duas interfaces consumam a mesma API, e RNF-02 que o
 * comportamento seja o mesmo nas duas. Enquanto o site atendia só o participante, isso era
 * verdade por omissão: não havia o que divergir. Com as telas de gestão no site, passa a haver
 * — e a forma de divergir é silenciosa: alguém acrescenta um botão no desktop, ninguém
 * acrescenta no site, e a diferença só aparece na apresentação.</p>
 *
 * <h2>Por que por endpoint, e não por elemento de tela</h2>
 *
 * <p>É a mesma escolha de {@link CoberturaDosSubdominiosTest}: o endpoint é o que prova
 * integração. Um formulário que não chama a API passaria em qualquer asserção sobre HTML.</p>
 *
 * <p>A lista abaixo é o inventário do que {@code JanelaDoOrganizador} chama. Se alguém abrir uma
 * capacidade nova no desktop, o caminho honesto é acrescentar a linha aqui e vê-la vermelha até
 * o site também a ter.</p>
 *
 * <h2>Os nomes nos blocos são dos requisitos, não do código</h2>
 *
 * <p>Os testes estão agrupados por integrante — Augusto, Israell, Rebeca, Igor — porque cada
 * grupo confere as capacidades de <b>um subdomínio</b>, e o subdomínio tem dono. O arquivo
 * {@code gestao.js} que eles verificam é do <b>Igor</b> por inteiro (decisão E-21, pela mesma
 * razão da E-05: as telas de quem administra são dele).</p>
 *
 * <p>A distinção importa na hora de responder por uma decisão: a aba de Frequência é do Igor
 * <i>como tela</i>, e RF-20, RF-22 e RF-23 continuam sendo da Rebeca <i>como regra</i>.</p>
 */
class GestaoNoSiteTest {

    @Test
    @DisplayName("as telas de gestão são empacotadas com o resto do site")
    void empacotado() throws IOException {
        try (InputStream entrada = classLoader().getResourceAsStream("static/gestao.js")) {
            assertNotNull(entrada, "static/gestao.js deveria estar empacotado no módulo site");
        }
        assertTrue(
                conteudoDe("static/index.html").contains("gestao.js"),
                "a página precisa carregar o script, senão ele é só um arquivo no jar");
        assertTrue(
                conteudoDe("static/index.html").contains("secao-gestao"),
                "a seção de gestão existe na página");
    }

    @Test
    @DisplayName("Augusto — RF-04 a RF-07: criar, editar, publicar e encerrar o evento")
    void gestaoDeEventos() throws IOException {
        String script = rotasDe("static/gestao.js");

        assertTrue(script.contains("'/api/meus-eventos'"), "RF-06: os eventos de quem organiza");
        assertTrue(script.contains("'/api/eventos'"), "RF-04: criar");
        assertTrue(script.contains("'PUT'"), "RF-04: editar substitui o conjunto inteiro");
        assertTrue(script.contains("/publicacao"), "RF-07: publicar");
        assertTrue(script.contains("/encerramento"), "RF-07: encerrar");
    }

    @Test
    @DisplayName("Israell — RF-05, RF-08, RF-13 e RF-19: programação, pessoas, vagas e critério")
    void gestaoDaProgramacao() throws IOException {
        String script = rotasDe("static/gestao.js");

        assertTrue(
                script.contains("/api/meus-eventos/{}/atividades"),
                "RF-06: a programação do organizador inclui o que está em rascunho");
        assertTrue(
                script.contains("/api/eventos/{}/atividades"), "RF-05: cadastrar atividade");
        assertTrue(script.contains("/vinculos"), "RF-08: vincular palestrante");
        assertTrue(script.contains("/vagas"), "RF-13: limite de vagas");
        assertTrue(script.contains("criterioDePresenca"), "RF-19: critério de presença");
    }

    @Test
    @DisplayName("Rebeca — RF-20, RF-22 e RF-23: token, correção manual e a lista da sala")
    void gestaoDaFrequencia() throws IOException {
        String script = rotasDe("static/gestao.js");

        assertTrue(script.contains("/api/atividades/{}/token"), "RF-20: gerar o código da sala");
        assertTrue(
                script.contains("/api/atividades/{}/frequencia/correcao"),
                "RF-22: lançamento manual, com o motivo registrado");
        assertTrue(
                script.contains("/api/atividades/{}/frequencia`"),
                "RF-23: a situação de cada participante — a lista da sala, sem sufixo");
    }

    @Test
    @DisplayName("Igor — RF-24, RF-25 e RF-28: montar o questionário e ver o consolidado")
    void gestaoDaAvaliacao() throws IOException {
        String script = rotasDe("static/gestao.js");

        assertTrue(script.contains("/questionario"), "RF-24 e RF-25: criar com as perguntas");
        assertTrue(script.contains("/consolidacao"), "RF-28: o resultado consolidado");
    }

    @Test
    @DisplayName("RF-29 a RF-31: os relatórios e a exportação em CSV")
    void relatorios() throws IOException {
        String script = rotasDe("static/gestao.js");

        assertTrue(script.contains("/api/relatorios/inscritos"), "RF-29");
        assertTrue(script.contains("/api/relatorios/frequencia"), "RF-30");
        assertTrue(script.contains(".csv"), "RF-31: exportar — o desktop não faz, o site faz");
    }

    /**
     * <p>A primeira versão deste teste exigia que {@code gestao.js} citasse {@code ORGANIZADOR} e
     * {@code ADMINISTRADOR}. Estava errada: {@code /api/sessao} devolve {@code permissoes}, o
     * mapa que o próprio domínio calcula em {@code Usuario.podeExecutar}. Uma lista de perfis no
     * JavaScript seria uma segunda cópia dessa decisão — e no dia em que ela mudasse, a cópia
     * continuaria respondendo a antiga, sem erro nenhum. Por isso a asserção é a inversa: o site
     * pergunta pela OPERAÇÃO, e não conhece nome de perfil.</p>
     */
    @Test
    @DisplayName("a gestão é oferecida por permissão do domínio, não por nome de perfil")
    void soParaQuemPodeAdministrar() throws IOException {
        String script = conteudoDe("static/gestao.js");

        assertTrue(
                script.contains("GERENCIAR_EVENTO"),
                "quem responde 'esta pessoa administra?' é o domínio, via permissões da sessão");
        assertFalse(
                script.contains("'ORGANIZADOR'") || script.contains("'ADMINISTRADOR'"),
                "uma lista de perfis aqui duplicaria Usuario.podeExecutar e envelheceria sozinha");
        assertTrue(
                conteudoDe("static/app.js").contains("podeAdministrar()"),
                "o menu e a vista usam a mesma pergunta, para não divergirem entre si");
    }

    /**
     * As rotas como elas se leem, sem a interpolação do JavaScript.
     *
     * <p>O script chama {@code `/api/eventos/${id}/atividades`}. Procurar esse texto cru aqui
     * amarraria o teste ao NOME da variável interpolada: renomear {@code id} quebraria uma
     * asserção sobre roteamento, que não tem nada com o nome da variável. Trocando cada
     * {@code ${...}} por {@code {}}, sobra a forma da rota — que é o que se quer comparar, e é
     * como ela aparece na tabela de rotas da API.</p>
     */
    private static String rotasDe(String recurso) throws IOException {
        StringBuilder rotas = new StringBuilder();
        String conteudo = conteudoDe(recurso);

        for (int i = 0; i < conteudo.length(); i++) {
            boolean abreInterpolacao = conteudo.charAt(i) == '$'
                    && i + 1 < conteudo.length()
                    && conteudo.charAt(i + 1) == '{';
            if (!abreInterpolacao) {
                rotas.append(conteudo.charAt(i));
                continue;
            }
            int fecha = conteudo.indexOf('}', i);
            if (fecha < 0) {
                rotas.append(conteudo.charAt(i));
                continue;
            }
            rotas.append("{}");
            i = fecha;
        }
        return rotas.toString();
    }

    private static ClassLoader classLoader() {
        return GestaoNoSiteTest.class.getClassLoader();
    }

    private static String conteudoDe(String recurso) throws IOException {
        try (InputStream entrada = classLoader().getResourceAsStream(recurso)) {
            assertNotNull(entrada, recurso + " deveria estar empacotado");
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
