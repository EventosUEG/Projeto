package br.ueg.eventos.api;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * O comando que o README publica precisa continuar subindo a API — RNF-15, item 11.1.2.
 *
 * <h2>Por que um teste sobre o `pom.xml`, e não sobre código</h2>
 *
 * <p>{@code mvn -q -pl api -am exec:java} roda o goal em <b>cada</b> módulo selecionado por
 * {@code -am}, inclusive no pom agregador, que não tem classe principal. A decisão <b>E-11</b>
 * resolveu isso com {@code <skip>true</skip>} no pom raiz, herdado por todos e religado por
 * {@code api} e {@code desktop}.</p>
 *
 * <p><b>E essa solução, sozinha, parou de funcionar.</b> O {@code exec-maven-plugin} 3.6.4
 * valida os parâmetros obrigatórios do mojo <b>antes</b> de consultar o {@code skip}: como
 * {@code mainClass} é obrigatório e o agregador não o declarava, o comando morria na validação,
 * sem nunca chegar ao código que o desligaria:</p>
 *
 * <pre>
 * [ERROR] ... on project plataforma-eventos: The parameters 'mainClass' for goal
 *         org.codehaus.mojo:exec-maven-plugin:3.6.4:java are missing or invalid
 * </pre>
 *
 * <p>Daí as <b>duas</b> linhas que este teste exige juntas. O {@code mainClass} do raiz nunca é
 * executado — o {@code skip} o impede —, e existe só para a validação passar. Tirar qualquer uma
 * das duas quebra o comando de novo, e quem tirasse não veria erro nenhum no build: o defeito só
 * aparece na linha de comando, que nenhum outro teste percorre.</p>
 *
 * <h2>O que este teste não cobre</h2>
 *
 * <p>Ele não executa o Maven — isso custaria um build dentro do build. Ele prende a configuração
 * que faz o comando funcionar; o porquê está registrado na decisão <b>E-11</b> e no adendo
 * dela.</p>
 */
class ComandoDeExecucaoTest {

    @Test
    @DisplayName("E-11: o pom raiz desliga o exec:java E declara uma classe principal")
    void oPomRaizTemAsDuasLinhas() throws IOException {
        String bloco = blocoDoExecPluginNoPomRaiz();

        assertTrue(
                bloco.contains("<skip>true</skip>"),
                "sem o skip, exec:java tentaria rodar no agregador — é a decisão E-11");
        assertTrue(
                bloco.contains("<mainClass>"),
                "sem uma classe principal, o plugin 3.6.4 falha na validação ANTES de olhar o "
                        + "skip, e 'mvn -pl api -am exec:java' morre no agregador");
    }

    /** O trecho do `pom.xml` raiz entre a abertura e o fechamento do plugin de execução. */
    private static String blocoDoExecPluginNoPomRaiz() throws IOException {
        String pom = Files.readString(Path.of("..", "pom.xml"), StandardCharsets.UTF_8);

        int marca = pom.indexOf("exec-maven-plugin");
        assertTrue(marca > 0, "o pom raiz deveria configurar o exec-maven-plugin");

        int abre = pom.lastIndexOf("<plugin>", marca);
        int fecha = pom.indexOf("</plugin>", marca);
        assertTrue(abre >= 0 && fecha > abre, "o bloco <plugin> do exec deveria estar fechado");

        return pom.substring(abre, fecha);
    }
}
