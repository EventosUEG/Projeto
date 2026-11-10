package br.ueg.eventos.aplicacao.casodeuso;

import br.ueg.eventos.dominio.comum.ValorInvalido;
import java.util.List;

/**
 * RF-31 — <i>exportação em CSV portátil, em UTF-8</i>.
 *
 * <h2>Três decisões que decidem se o arquivo abre do outro lado</h2>
 *
 * <p><b>BOM no início.</b> O Excel em português, no Windows, lê CSV como ANSI por padrão:
 * "Avaliação" vira "AvaliaÃ§Ã£o". O BOM de UTF-8 é o que faz o Excel reconhecer a codificação
 * sozinho. Ele é invisível em qualquer leitor moderno, então o custo é nenhum e o ganho é o
 * arquivo abrir legível na máquina de quem vai conferir.</p>
 *
 * <p><b>Ponto e vírgula como separador.</b> Na configuração regional brasileira, a vírgula é
 * separador decimal, e o Excel espera {@code ;} no CSV. Com vírgula, o arquivo abre com tudo
 * numa coluna só. "Portátil", em RF-31, quer dizer <i>abre onde vai ser aberto</i>.</p>
 *
 * <p><b>Aspas e escape.</b> Um campo com {@code ;}, aspas ou quebra de linha vai entre aspas, e
 * a aspa interna é duplicada — a regra do RFC 4180. Sem isso, um título de atividade com ponto
 * e vírgula desloca todas as colunas seguintes da linha, silenciosamente.</p>
 *
 * <h2>Por que isto não é um adaptador</h2>
 *
 * <p>CSV é formato de dado, não tecnologia de entrada ou saída: esta classe não escreve arquivo,
 * não abre fluxo, não conhece HTTP. Ela devolve texto. Quem transforma em download é a API, e
 * quem transforma em arquivo é o desktop — os dois usando o mesmo texto, como RNF-02 pede.</p>
 */
public final class ExportadorCsv {

    /** Byte Order Mark de UTF-8, em forma de caractere. */
    private static final String BOM = "﻿";

    private static final String SEPARADOR = ";";
    private static final String FIM_DE_LINHA = "\r\n";

    private ExportadorCsv() {
    }

    /**
     * Monta o CSV.
     *
     * @param cabecalho os nomes das colunas
     * @param linhas    os valores, cada lista com o mesmo tamanho do cabeçalho
     */
    public static String montar(List<String> cabecalho, List<List<String>> linhas) {
        if (cabecalho == null || cabecalho.isEmpty()) {
            throw new ValorInvalido("A exportação CSV exige o cabeçalho das colunas.");
        }
        if (linhas == null) {
            throw new ValorInvalido("A exportação CSV exige as linhas, ainda que vazias.");
        }

        StringBuilder csv = new StringBuilder(BOM);
        csv.append(juntar(cabecalho)).append(FIM_DE_LINHA);

        for (List<String> linha : linhas) {
            if (linha.size() != cabecalho.size()) {
                throw new ValorInvalido(
                        "A linha tem " + linha.size() + " campos e o cabeçalho tem " + cabecalho.size()
                                + ": o arquivo sairia desalinhado.");
            }
            csv.append(juntar(linha)).append(FIM_DE_LINHA);
        }
        return csv.toString();
    }

    private static String juntar(List<String> campos) {
        return campos.stream().map(ExportadorCsv::escapar).reduce((um, outro) -> um + SEPARADOR + outro).orElse("");
    }

    /** RFC 4180: campo com separador, aspas ou quebra de linha vai entre aspas; aspa dobra. */
    private static String escapar(String campo) {
        String valor = campo == null ? "" : campo;

        boolean precisaDeAspas =
                valor.contains(SEPARADOR) || valor.contains("\"") || valor.contains("\n") || valor.contains("\r");

        return precisaDeAspas ? "\"" + valor.replace("\"", "\"\"") + "\"" : valor;
    }
}
