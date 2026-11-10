package br.ueg.eventos.infraestrutura.seguranca;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.aplicacao.porta.ServicoDeSenha;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.usuario.SenhaProtegida;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * RNF-05 — <i>senha com hash apropriado, nunca em texto puro</i>.
 *
 * <h2>Por que PBKDF2, e não Argon2 ou bcrypt</h2>
 *
 * <p>PBKDF2 com HMAC-SHA256 vem <b>no próprio JDK</b>, via
 * {@code javax.crypto.SecretKeyFactory}. Argon2 em Java exige biblioteca nativa e JNA; bcrypt
 * exige dependência externa. Num projeto de disciplina, que precisa ser clonado e executado
 * por outra pessoa seguindo só o README, cada dependência nativa é um jeito a mais de a
 * execução falhar na máquina do professor.</p>
 *
 * <p>PBKDF2 é aprovado pelo NIST e é "hash apropriado" no sentido do requisito: tem sal por
 * senha e custo configurável. Argon2 é melhor contra ataque com GPU; a diferença não muda a
 * nota e custa uma dependência nativa. A decisão está registrada como E-08.</p>
 *
 * <h2>O que estes testes travam</h2>
 *
 * <p>O mais importante é {@link #mesmaSenhaProduzValoresDiferentes()}. Sem sal por senha, duas
 * pessoas com a mesma senha teriam o mesmo hash no banco — e quem olhasse a tabela descobriria
 * isso sem quebrar nada.</p>
 */
class Pbkdf2ServicoDeSenhaTest {

    private final ServicoDeSenha servico = new Pbkdf2ServicoDeSenha();

    @Test
    @DisplayName("a senha protegida não contém o texto original em lugar nenhum")
    void naoGuardaOTextoOriginal() {
        SenhaProtegida protegida = servico.proteger("Minha Senha Secreta 123");

        assertFalse(protegida.valor().contains("Minha"));
        assertFalse(protegida.valor().contains("Secreta"));
        assertFalse(protegida.valor().contains("123"));
        assertFalse(protegida.toString().contains("Minha"));
    }

    @Test
    @DisplayName("a mesma senha protegida duas vezes produz valores diferentes — sal por senha")
    void mesmaSenhaProduzValoresDiferentes() {
        SenhaProtegida primeira = servico.proteger("mesma-senha");
        SenhaProtegida segunda = servico.proteger("mesma-senha");

        assertNotEquals(
                primeira.valor(),
                segunda.valor(),
                "sem sal por senha, duas contas com a mesma senha teriam o mesmo hash no banco");
    }

    @Test
    @DisplayName("apesar de valores diferentes, as duas conferem com a senha certa")
    void ambasConferem() {
        assertTrue(servico.confere("mesma-senha", servico.proteger("mesma-senha")));
        assertTrue(servico.confere("mesma-senha", servico.proteger("mesma-senha")));
    }

    @Test
    @DisplayName("senha errada não confere, e não lança")
    void senhaErradaNaoConfere() {
        SenhaProtegida protegida = servico.proteger("senha-correta");

        assertFalse(servico.confere("senha-errada", protegida));
        assertFalse(servico.confere("senha-correta ", protegida), "espaço no fim é outra senha");
        assertFalse(servico.confere("Senha-Correta", protegida), "a comparação diferencia maiúsculas");
    }

    @Test
    @DisplayName("acentos e caracteres não-ASCII funcionam: a codificação é UTF-8")
    void aceitaAcentos() {
        SenhaProtegida protegida = servico.proteger("sessão-de-avaliação-2026");

        assertTrue(servico.confere("sessão-de-avaliação-2026", protegida));
        assertFalse(servico.confere("sessao-de-avaliacao-2026", protegida));
    }

    @Test
    @DisplayName("o algoritmo e o custo ficam gravados junto, para permitir troca futura")
    void declaraAlgoritmoECusto() {
        SenhaProtegida protegida = servico.proteger("qualquer");

        assertEquals("PBKDF2WithHmacSHA256", protegida.algoritmo());
        assertTrue(
                protegida.valor().startsWith(Pbkdf2ServicoDeSenha.ITERACOES + ":"),
                "o número de iterações precisa estar no valor: aumentá-lo depois não pode "
                        + "invalidar as credenciais já gravadas");
    }

    @Test
    @DisplayName("uma senha gravada com custo menor continua conferindo")
    void conferaValorComOutroCusto() {
        SenhaProtegida comCustoMenor = new Pbkdf2ServicoDeSenha(1000).proteger("senha-antiga");

        assertTrue(
                servico.confere("senha-antiga", comCustoMenor),
                "o serviço lê o custo gravado no valor em vez de assumir o custo atual");
    }

    @Test
    @DisplayName("senha vazia é recusada na proteção")
    void senhaVaziaEhRecusada() {
        assertThrows(ValorInvalido.class, () -> servico.proteger(null));
        assertThrows(ValorInvalido.class, () -> servico.proteger(""));
        assertThrows(ValorInvalido.class, () -> servico.proteger("   "));
    }

    @Test
    @DisplayName("conferir com argumento nulo devolve falso, não explode")
    void conferirComNuloEhFalso() {
        assertFalse(servico.confere(null, servico.proteger("x")));
        assertFalse(servico.confere("x", null));
    }

    @Test
    @DisplayName("valor corrompido no banco não confere e não derruba a autenticação")
    void valorCorrompidoNaoConfere() {
        assertFalse(servico.confere("x", new SenhaProtegida("PBKDF2WithHmacSHA256", "lixo")));
        assertFalse(servico.confere("x", new SenhaProtegida("PBKDF2WithHmacSHA256", "abc:def:ghi")));
    }
}
