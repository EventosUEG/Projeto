package br.ueg.eventos.infraestrutura.seguranca;

import br.ueg.eventos.aplicacao.porta.ServicoDeSenha;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.usuario.SenhaProtegida;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * {@link ServicoDeSenha} com PBKDF2-HMAC-SHA256 — decisão E-08, atendendo RNF-05.
 *
 * <h2>Formato do valor gravado</h2>
 *
 * <pre>{@code <iteracoes>:<sal em Base64>:<hash em Base64>}</pre>
 *
 * <p>As iterações vão <b>dentro</b> do valor, não numa constante lida na hora de conferir.
 * A diferença aparece no dia em que o custo for aumentado: com o número gravado por
 * credencial, as senhas antigas continuam conferindo com o custo com que foram criadas, e as
 * novas nascem com o custo maior. Se o custo fosse lido de uma constante, subir esse número
 * invalidaria todas as credenciais existentes de uma vez — todo mundo trancado para fora.</p>
 *
 * <h2>Duas escolhas de segurança que são fáceis de errar</h2>
 *
 * <p><b>Sal por senha, de {@link SecureRandom}.</b> Sem ele, duas contas com a mesma senha
 * teriam o mesmo hash, e quem lesse a tabela descobriria isso sem quebrar criptografia
 * nenhuma.</p>
 *
 * <p><b>Comparação em tempo constante</b>, por {@link MessageDigest#isEqual}. Um
 * {@code Arrays.equals} comum retorna assim que acha o primeiro byte diferente, e essa
 * diferença de tempo é mensurável. Não é um risco relevante nesta disciplina, mas escrever a
 * versão insegura seria ensinar o hábito errado, e a versão correta é uma linha.</p>
 *
 * <h2>Por que nenhum erro vira exceção ao conferir</h2>
 *
 * <p>{@link #confere} devolve {@code false} para senha errada, argumento nulo e valor
 * corrompido no banco. Lançar exceção distinta em cada caso contaria ao atacante qual dos três
 * aconteceu — e para o caso de uso de autenticação os três significam a mesma coisa: não
 * entra.</p>
 */
public final class Pbkdf2ServicoDeSenha implements ServicoDeSenha {

    /** Custo padrão das senhas novas. Recomendação do OWASP para PBKDF2-HMAC-SHA256. */
    public static final int ITERACOES = 210_000;

    private static final String ALGORITMO = "PBKDF2WithHmacSHA256";
    private static final int BYTES_DE_SAL = 16;
    private static final int BITS_DA_CHAVE = 256;

    private final SecureRandom aleatorio = new SecureRandom();
    private final int iteracoes;

    public Pbkdf2ServicoDeSenha() {
        this(ITERACOES);
    }

    /** Construtor de custo explícito. Usado em teste, para não pagar 210 mil iterações por caso. */
    public Pbkdf2ServicoDeSenha(int iteracoes) {
        if (iteracoes < 1) {
            throw new ValorInvalido("O número de iterações do PBKDF2 deve ser positivo.");
        }
        this.iteracoes = iteracoes;
    }

    @Override
    public SenhaProtegida proteger(String senhaEmTexto) {
        if (senhaEmTexto == null || senhaEmTexto.isBlank()) {
            throw new ValorInvalido("A senha não pode ser vazia.");
        }
        byte[] sal = new byte[BYTES_DE_SAL];
        aleatorio.nextBytes(sal);

        byte[] hash = derivar(senhaEmTexto, sal, iteracoes);

        return new SenhaProtegida(
                ALGORITMO,
                iteracoes + ":" + codificar(sal) + ":" + codificar(hash));
    }

    @Override
    public boolean confere(String senhaEmTexto, SenhaProtegida protegida) {
        if (senhaEmTexto == null || protegida == null) {
            return false;
        }
        String[] partes = protegida.valor().split(":");
        if (partes.length != 3) {
            return false;
        }
        try {
            int iteracoesGravadas = Integer.parseInt(partes[0]);
            byte[] sal = Base64.getDecoder().decode(partes[1]);
            byte[] esperado = Base64.getDecoder().decode(partes[2]);

            return MessageDigest.isEqual(esperado, derivar(senhaEmTexto, sal, iteracoesGravadas));
        } catch (IllegalArgumentException valorCorrompido) {
            // NumberFormatException e a decodificacao Base64 invalida sao as duas
            // IllegalArgumentException. Credencial ilegivel no banco significa a mesma
            // coisa que senha errada: nao entra.
            return false;
        }
    }

    private static byte[] derivar(String senha, byte[] sal, int iteracoes) {
        PBEKeySpec especificacao =
                new PBEKeySpec(senha.toCharArray(), sal, iteracoes, BITS_DA_CHAVE);
        try {
            return SecretKeyFactory.getInstance(ALGORITMO).generateSecret(especificacao).getEncoded();
        } catch (NoSuchAlgorithmException ausente) {
            throw new IllegalStateException(
                    "O JDK não oferece " + ALGORITMO + ", que RNF-05 exige neste projeto.", ausente);
        } catch (InvalidKeySpecException invalida) {
            throw new IllegalStateException("Parâmetros inválidos para derivar a senha.", invalida);
        } finally {
            especificacao.clearPassword();
        }
    }

    private static String codificar(byte[] bytes) {
        return Base64.getEncoder().withoutPadding().encodeToString(bytes);
    }
}
