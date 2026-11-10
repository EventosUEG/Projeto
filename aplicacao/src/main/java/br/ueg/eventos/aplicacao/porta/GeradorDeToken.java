package br.ueg.eventos.aplicacao.porta;

/**
 * Porta que produz o valor opaco do QR Code — RF-20, RN-10, decisão D-05.
 *
 * <h2>Por que o domínio não gera o token</h2>
 *
 * <p>{@code TokenDeFrequencia} sabe o que um token precisa ser: opaco, no formato
 * {@code [A-Za-z0-9_-]{8,}}, com validade. O que ele não sabe — e não deve saber — é como
 * produzir um valor <b>imprevisível</b>. Isso exige fonte criptográfica de aleatoriedade, que é
 * infraestrutura.</p>
 *
 * <p>A distinção importa para RN-10. Um domínio que gerasse o token teria de escolher um
 * gerador, e a escolha mais fácil — {@code Math.random()} ou um contador — produziria valores
 * adivinháveis. Com a geração atrás desta porta, o requisito "o QR Code não carrega dado
 * sensível e não é adivinhável" tem um lugar único onde ser cumprido e testado.</p>
 */
@FunctionalInterface
public interface GeradorDeToken {

    /**
     * Um valor opaco novo, imprevisível, que satisfaz o formato de {@code TokenDeFrequencia}.
     *
     * <p>Chamadas sucessivas nunca devolvem o mesmo valor.</p>
     */
    String gerar();
}
