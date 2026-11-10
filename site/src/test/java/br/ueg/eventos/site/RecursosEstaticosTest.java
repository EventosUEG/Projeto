package br.ueg.eventos.site;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Prova que as páginas do site são empacotadas como recurso e que o módulo **não**
 * carrega o domínio.
 *
 * <p>O item 8.1.5 exige que o site seja cliente da API compartilhada, sem acesso direto
 * ao banco. Aqui a garantia é mais forte: ele também não enxerga o domínio — só fala HTTP.</p>
 */
class RecursosEstaticosTest {

    @Test
    @DisplayName("a página inicial é empacotada e chega ao classpath")
    void paginaInicialEmpacotada() throws IOException {
        try (InputStream entrada = classLoader().getResourceAsStream("static/index.html")) {
            assertNotNull(entrada, "static/index.html deveria estar empacotado no módulo site");
            String conteudo = new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
            assertFalse(conteudo.isBlank(), "a página inicial não pode estar vazia");
        }
    }

    @Test
    @DisplayName("o site não enxerga o domínio: ele só consome a API por HTTP")
    void naoEnxergaODominio() {
        assertNull(
                classLoader().getResource("br/ueg/eventos/dominio/comum/IdUsuario.class"),
                "o site não deve ter o domínio no classpath — ele é cliente da API (item 8.1.5)");
    }

    private static ClassLoader classLoader() {
        return RecursosEstaticosTest.class.getClassLoader();
    }

    @Test
    @DisplayName("as três peças do site são empacotadas: página, estilo e comportamento")
    void tresPecasEmpacotadas() throws IOException {
        for (String recurso : new String[] {"static/index.html", "static/estilo.css", "static/app.js"}) {
            try (InputStream entrada = classLoader().getResourceAsStream(recurso)) {
                assertNotNull(entrada, recurso + " deveria estar empacotado no módulo site");
            }
        }
    }

    @Test
    @DisplayName("RNF-02: o site conversa com a API, e é o único jeito de ele obter dados")
    void soFalaComAApi() throws IOException {
        String script = conteudoDe("static/app.js");

        assertTrue(script.contains("fetch("), "o site obtém dados por HTTP");
        assertTrue(
                script.contains("credentials: 'include'"),
                "sem isso o cookie de sessão não viaja e toda chamada autenticada volta 401");
        assertFalse(script.contains("jdbc:"), "o site não fala com banco");
        assertFalse(script.contains("mariadb"), "o site não fala com banco");
    }

    @Test
    @DisplayName("RF-10, RF-11, RF-12 e RF-17 têm seção correspondente na página")
    void secoesDosRequisitos() throws IOException {
        String pagina = conteudoDe("static/index.html");

        assertTrue(pagina.contains("secao-eventos"), "RF-10");
        assertTrue(pagina.contains("secao-programacao"), "RF-11");
        assertTrue(pagina.contains("janela-de-acesso"), "RF-12: cadastro a partir do site");
        assertTrue(pagina.contains("secao-agenda"), "RF-17");
        assertTrue(pagina.contains("id=\"filtros\""), "RF-09: filtros combináveis");
    }

    /**
     * O perfil de quem entrou fica visível.
     *
     * <h2>Por que isso merece teste</h2>
     *
     * <p>Os três perfis veem telas diferentes — organizador tem o menu de gestão, participante
     * não. Sem dizer o perfil em lugar nenhum, a diferença vira adivinhação: "não estou vendo
     * Gestão porque não tenho permissão, ou porque a tela quebrou?". E é exatamente a troca de
     * perfil que se demonstra na apresentação do trabalho.</p>
     *
     * <h2>Por que o nome do perfil, e não a permissão</h2>
     *
     * <p>É o contrário do que {@code GestaoNoSiteTest} exige, e de propósito. Lá a pergunta é
     * "esta pessoa PODE?", e quem responde é o domínio, por {@code permissoes}. Aqui a pergunta
     * é "esta pessoa É o quê?", e a resposta é o {@code perfil} que a sessão já devolve — um
     * rótulo, não uma decisão. Deduzir o nome a partir das permissões remontaria por fora uma
     * informação que vem pronta.</p>
     */
    @Test
    @DisplayName("RF-02: quem entrou vê qual é o seu perfil, sem deduzir pela tela")
    void oPerfilApareceNoCabecalho() throws IOException {
        String pagina = conteudoDe("static/index.html");
        String script = conteudoDe("static/app.js");
        String estilo = conteudoDe("static/estilo.css");

        assertTrue(pagina.contains("id=\"perfil\""), "o cabeçalho tem onde dizer o perfil");
        assertTrue(
                script.contains("estado.usuario.perfil"),
                "o rótulo vem do perfil que a sessão devolve, e não de um palpite da tela");

        // Os três, nomeados. ADMINISTRADOR em caixa alta é constante de enum, não texto de tela.
        for (String perfil : new String[] {"Participante", "Organizador", "Administrador"}) {
            assertTrue(script.contains("'" + perfil + "'"), perfil + " tem nome legível");
            assertTrue(
                    estilo.contains(".etiqueta-" + perfil.toLowerCase()),
                    "cada perfil se distingue à vista: " + perfil);
        }
    }

    /**
     * RF-25: cada tipo de pergunta ganha o seu controle.
     *
     * <h2>O que estava errado</h2>
     *
     * <p>O site desenhava {@code <input type="text">} para os três tipos. O formato aparecia
     * embaixo como texto — <i>"uma das opções: Ótimo, Bom, Ruim"</i> —, mas quem respondia a uma
     * escala de 1 a 5 recebia o mesmo campo livre de quem escrevia um comentário, e uma escolha
     * única obrigava a digitar a opção em vez de oferecê-la. O critério do RF-25 tem três
     * palavras: <i>"cada tipo é <b>exibido</b>, validado e persistido"</i> — as duas últimas
     * estavam cumpridas; a primeira, não.</p>
     *
     * <h2>Por que o teste olha o tipo, e não o texto do formato</h2>
     *
     * <p>A tela escolhe o controle pelo campo {@code tipo} que a API passou a enviar. Deduzi-lo
     * da frase reimplementaria em JavaScript a decisão que {@code PerguntaTexto},
     * {@code PerguntaEscolhaUnica} e {@code PerguntaEscala} já tomam — e este teste falharia
     * de propósito se alguém tentasse, porque {@code descricaoDoFormato} não aparece aqui.</p>
     */
    @Test
    @DisplayName("RF-25: escolha única vira lista, escala vira campo numérico com limites")
    void cadaTipoDePerguntaTemOSeuControle() throws IOException {
        String script = conteudoDe("static/app.js");

        assertTrue(
                script.contains("ESCOLHA_UNICA"),
                "a tela escolhe o controle pelo tipo que a API envia, e não adivinhando pelo texto");
        assertTrue(script.contains("ESCALA"), "idem para a escala");

        assertTrue(
                script.contains("createElement('select')"),
                "escolha única oferece as opções em vez de exigir que sejam digitadas");
        assertTrue(
                script.contains("'number'"),
                "escala é campo numérico — teclado numérico no celular, e setas no teclado");
        assertTrue(
                script.contains(".min =") && script.contains(".max ="),
                "e com os limites da escala, que a API agora informa");

        // A validacao continua no dominio. O controle certo evita o erro; nao o substitui.
        assertTrue(
                script.contains("pergunta.formato"),
                "a frase do formato continua visível: é ela que orienta quem preenche (RNF-07)");

        // O detalhe que quase passou: a API casa resposta e pergunta POR POSICAO. Um seletor
        // que so pegasse 'input' deixaria a escolha unica de fora e deslocaria todas as
        // respostas seguintes -- sem erro nenhum, e com os dados trocados de lugar.
        assertTrue(
                script.contains("#perguntas-da-avaliacao select'"),
                "o envio precisa recolher também os <select>, ou a resposta deles some");
        assertFalse(
                script.contains("querySelectorAll('#perguntas-da-avaliacao input')"),
                "este seletor perderia a escolha única e deslocaria as respostas por posição");
    }

    @Test
    @DisplayName("RNF-09: dá para voltar ao início de qualquer lugar, sem rolar a página")
    void sempreDaParaVoltarAoInicio() throws IOException {
        String pagina = conteudoDe("static/index.html");
        String estilo = conteudoDe("static/estilo.css");
        String script = conteudoDe("static/app.js");

        assertTrue(
                pagina.contains("id=\"ir-para-inicio\""),
                "o título do cabeçalho é o caminho de volta — é onde todo mundo tenta primeiro");
        assertTrue(
                estilo.contains("position: sticky"),
                "o cabeçalho acompanha a rolagem; senão o caminho de volta some numa página longa");

        int voltar = pagina.indexOf("id=\"voltar-aos-eventos\"");
        int lista = pagina.indexOf("id=\"lista-de-atividades\"");
        assertTrue(voltar > 0 && lista > 0, "a programação tem lista e botão de voltar");
        assertTrue(
                voltar < lista,
                "o voltar vem ANTES da lista: depois dela ele ficava no meio da página, "
                        + "entre as atividades e a agenda, e ninguém o encontrava");

        assertTrue(
                script.contains("function irParaInicio()"),
                "os dois caminhos de volta chamam a mesma função, para não divergirem");
    }

    private static String conteudoDe(String recurso) throws IOException {
        try (InputStream entrada = classLoader().getResourceAsStream(recurso)) {
            assertNotNull(entrada, recurso + " deveria estar empacotado");
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
