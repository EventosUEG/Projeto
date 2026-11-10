package br.ueg.eventos.infraestrutura.seguranca;

import br.ueg.eventos.aplicacao.porta.GeradorDeToken;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * {@link GeradorDeToken} criptográfico — RF-20, RN-10, fechando a decisão D-05.
 *
 * <h2>Por que 16 bytes, e por que Base64 sem padding</h2>
 *
 * <p><b>128 bits de {@link SecureRandom}.</b> O token vale poucos minutos e identifica uma
 * operação, não uma pessoa; 128 bits tornam adivinhação impraticável dentro da validade. Um
 * contador ou {@code Math.random()} produziriam valores previsíveis — e RN-10 não fala só de
 * "não conter dado sensível", fala de o QR Code não entregar acesso a quem não o leu.</p>
 *
 * <p><b>Base64 URL-safe, sem padding.</b> O alfabeto é {@code [A-Za-z0-9_-]}, exatamente o que
 * {@code TokenDeFrequencia} aceita. O padding {@code =} não pertence a esse alfabeto e seria
 * recusado pelo domínio; o URL-safe também evita {@code +} e {@code /}, que precisariam de
 * escape ao virar parâmetro de URL no fluxo do QR Code.</p>
 *
 * <p>O valor é opaco por construção: nada nele deriva de participante, atividade ou horário.
 * O vínculo com a atividade fica em coluna do banco, e é isso que mantém RN-10 cumprido.</p>
 */
public final class GeradorDeTokenSeguro implements GeradorDeToken {

    private static final int BYTES = 16;

    private final SecureRandom aleatorio = new SecureRandom();

    @Override
    public String gerar() {
        byte[] valor = new byte[BYTES];
        aleatorio.nextBytes(valor);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(valor);
    }
}
