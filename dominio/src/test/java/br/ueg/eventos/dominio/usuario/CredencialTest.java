package br.ueg.eventos.dominio.usuario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * RNF-05 — <i>senha com hash apropriado, nunca em texto puro</i>.
 *
 * <h2>Por que a credencial é um agregado separado de {@link Usuario}</h2>
 *
 * <p>Se a senha protegida fosse um campo de {@code Usuario}, toda consulta de usuário —
 * listar participantes, exibir o organizador de um evento, montar o relatório de inscritos —
 * carregaria a credencial junto. Bastaria um {@code toString} descuidado, um log ou um DTO
 * gerado por reflexão para que ela vazasse.</p>
 *
 * <p>Separando, o vazamento deixa de depender de disciplina: {@code UsuarioRepository} não
 * tem como devolver a senha, porque não a conhece.</p>
 *
 * <h2>Onde o algoritmo mora</h2>
 *
 * <p>Aqui, não. O domínio sabe que existe uma senha protegida e sabe que ela tem um
 * algoritmo declarado; <b>como</b> proteger é decisão de infraestrutura, atrás da porta
 * {@code ServicoDeSenha}. Isso é o que permite trocar PBKDF2 por Argon2 sem tocar no domínio.</p>
 */
class CredencialTest {

    private static final IdUsuario USUARIO =
            new IdUsuario(UUID.fromString("2c6f6a3a-5f0b-4b7d-9a1e-77f4c2c5a111"));
    private static final Instant AGORA = Instant.parse("2026-09-12T12:00:00Z");

    private static SenhaProtegida senhaProtegida() {
        return new SenhaProtegida("PBKDF2WithHmacSHA256", "210000:c2FsMTIzNDU2Nzg:3lJ2xQdKf8mZqR7vN1bE9cH0pY6u");
    }

    @Nested
    @DisplayName("SenhaProtegida")
    class SenhaProtegidaTest {

        @Test
        @DisplayName("guarda o algoritmo declarado e o valor protegido")
        void guardaAlgoritmoEValor() {
            SenhaProtegida senha = senhaProtegida();

            assertEquals("PBKDF2WithHmacSHA256", senha.algoritmo());
            assertTrue(senha.valor().startsWith("210000:"));
        }

        @Test
        @DisplayName("RNF-05: toString não revela o valor protegido")
        void toStringNaoRevela() {
            String texto = senhaProtegida().toString();

            assertFalse(
                    texto.contains("3lJ2xQdKf8mZqR7vN1bE9cH0pY6u"),
                    "o hash não pode aparecer em log, mensagem de erro nem depuração");
            assertTrue(texto.contains("PBKDF2WithHmacSHA256"), "o algoritmo pode aparecer: não é segredo");
        }

        @Test
        @DisplayName("algoritmo e valor são obrigatórios")
        void exigeAlgoritmoEValor() {
            assertThrows(ValorInvalido.class, () -> new SenhaProtegida(null, "abc"));
            assertThrows(ValorInvalido.class, () -> new SenhaProtegida("  ", "abc"));
            assertThrows(ValorInvalido.class, () -> new SenhaProtegida("PBKDF2", null));
            assertThrows(ValorInvalido.class, () -> new SenhaProtegida("PBKDF2", " "));
        }

        @Test
        @DisplayName("duas senhas protegidas com os mesmos valores são iguais")
        void igualdadePorValor() {
            assertEquals(senhaProtegida(), senhaProtegida());
            assertNotEquals(senhaProtegida(), new SenhaProtegida("Argon2id", "outro-valor-qualquer"));
        }
    }

    @Nested
    @DisplayName("Credencial")
    class CredencialDoUsuario {

        @Test
        @DisplayName("pertence a um usuário e guarda quando foi atualizada")
        void guardaDonoEMomento() {
            Credencial credencial = new Credencial(USUARIO, senhaProtegida(), AGORA);

            assertEquals(USUARIO, credencial.usuarioId());
            assertEquals(senhaProtegida(), credencial.senha());
            assertEquals(AGORA, credencial.atualizadoEm());
        }

        @Test
        @DisplayName("trocar a senha substitui o valor e marca o instante")
        void trocaSenha() {
            Credencial credencial = new Credencial(USUARIO, senhaProtegida(), AGORA);
            SenhaProtegida nova = new SenhaProtegida("PBKDF2WithHmacSHA256", "210000:bm92b3NhbA:9nX4oM1kM6bV3xQ7wR2c");
            Instant depois = Instant.parse("2026-09-13T08:00:00Z");

            credencial.trocarSenha(nova, depois);

            assertEquals(nova, credencial.senha());
            assertEquals(depois, credencial.atualizadoEm());
        }

        @Test
        @DisplayName("a troca não pode retroceder no tempo")
        void trocaNaoRetrocede() {
            Credencial credencial = new Credencial(USUARIO, senhaProtegida(), AGORA);
            SenhaProtegida nova = new SenhaProtegida("PBKDF2WithHmacSHA256", "210000:bm92b3NhbA:9nX4oM1kM6bV3xQ7wR2c");

            assertThrows(
                    ValorInvalido.class,
                    () -> credencial.trocarSenha(nova, Instant.parse("2026-09-11T08:00:00Z")));
            assertEquals(senhaProtegida(), credencial.senha());
        }

        @Test
        @DisplayName("RNF-05: toString não revela nem o hash nem o dono")
        void toStringNaoRevela() {
            String texto = new Credencial(USUARIO, senhaProtegida(), AGORA).toString();

            assertFalse(texto.contains("3lJ2xQdKf8mZqR7vN1bE9cH0pY6u"));
            assertFalse(texto.contains("2c6f6a3a"));
        }

        @Test
        @DisplayName("dono, senha e instante são obrigatórios")
        void exigeTudo() {
            assertThrows(ValorInvalido.class, () -> new Credencial(null, senhaProtegida(), AGORA));
            assertThrows(ValorInvalido.class, () -> new Credencial(USUARIO, null, AGORA));
            assertThrows(ValorInvalido.class, () -> new Credencial(USUARIO, senhaProtegida(), null));
        }
    }

    @Nested
    @DisplayName("A separação entre Usuario e Credencial")
    class SeparacaoDeAgregados {

        @Test
        @DisplayName("Usuario não expõe nenhum método que devolva senha")
        void usuarioNaoExpoeSenha() {
            boolean algumMetodoDevolveSenha = java.util.Arrays.stream(Usuario.class.getMethods())
                    .anyMatch(metodo -> metodo.getReturnType().equals(SenhaProtegida.class)
                            || metodo.getName().toLowerCase().contains("senha"));

            assertFalse(
                    algumMetodoDevolveSenha,
                    "RNF-05: se Usuario devolvesse senha, toda consulta de usuário a carregaria junto");
        }
    }
}
