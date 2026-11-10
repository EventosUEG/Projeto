package br.ueg.eventos.infraestrutura.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import br.ueg.eventos.aplicacao.porta.Cenario;
import br.ueg.eventos.aplicacao.porta.TokenDeFrequenciaRepository;
import br.ueg.eventos.dominio.frequencia.TokenDeFrequencia;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.NomeDePessoa;
import br.ueg.eventos.dominio.usuario.Perfil;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * O token guardado, contra o MariaDB — decisão **D-05**, fechada em 13/09/2026.
 *
 * <p>É aqui que a garantia de RNF-11 realmente se prova. O dublê em memória usa um {@code Set},
 * e um {@code Set} nunca atende duas chamadas ao mesmo tempo — ele não tem como mostrar se a
 * atomicidade existe. Quem responde "já usou?" em produção é a chave primária composta, e ela
 * só existe no banco.</p>
 */
class TokenDeFrequenciaJdbcTest {

    private TokenDeFrequenciaRepository tokens;

    @BeforeEach
    void prepararBanco() {
        assumeTrue(BancoDeTeste.disponivel(), BancoDeTeste::motivoDaAusencia);
        BancoDeTeste.limpar();

        UsuarioJdbc usuarios = new UsuarioJdbc(BancoDeTeste.fonte());
        usuarios.guardar(Perfil.ORGANIZADOR.criar(
                Cenario.organizadorId(), new NomeDePessoa("Carlos Ferreira"), new Email("carlos@ueg.br")));
        usuarios.guardar(Cenario.participante(Cenario.participanteId(), Cenario.email()));
        usuarios.guardar(Cenario.participante(Cenario.outroParticipanteId(), Cenario.outroEmail()));

        new EventoJdbc(BancoDeTeste.fonte())
                .guardar(Cenario.evento(Cenario.eventoId(), Cenario.organizadorId()));
        AtividadeJdbc atividades = new AtividadeJdbc(BancoDeTeste.fonte());
        atividades.guardar(Cenario.atividade(Cenario.atividadeId(), Cenario.eventoId()));
        atividades.guardar(Cenario.atividade(Cenario.outraAtividadeId(), Cenario.eventoId()));

        tokens = new TokenDeFrequenciaJdbc(BancoDeTeste.fonte());
    }

    private static TokenDeFrequencia token(String valor) {
        return new TokenDeFrequencia(valor, Instant.parse("2026-10-20T12:30:00Z"));
    }

    @Test
    @DisplayName("o token emitido é encontrado pela atividade para a qual foi emitido")
    void encontraOEmitido() {
        tokens.guardar(Cenario.atividadeId(), token("MiKrZ9-pQw7TnB4xLm2QeA"));

        var achado = tokens.buscar(Cenario.atividadeId(), "MiKrZ9-pQw7TnB4xLm2QeA");

        assertTrue(achado.isPresent());
        assertEquals("MiKrZ9-pQw7TnB4xLm2QeA", achado.get().valor());
        assertEquals(
                Instant.parse("2026-10-20T12:30:00Z"),
                achado.get().expiraEm(),
                "a validade vem da emissão, não de quem apresenta o token");
    }

    @Test
    @DisplayName("o token de uma atividade não é encontrado por outra")
    void naoValeEmOutraAtividade() {
        tokens.guardar(Cenario.atividadeId(), token("MiKrZ9-pQw7TnB4xLm2QeA"));

        assertTrue(tokens.buscar(Cenario.outraAtividadeId(), "MiKrZ9-pQw7TnB4xLm2QeA").isEmpty());
    }

    @Test
    @DisplayName("valor nunca emitido não é encontrado")
    void inventadoNaoEEncontrado() {
        assertTrue(tokens.buscar(Cenario.atividadeId(), "euMesmaInventei123").isEmpty());
        assertTrue(tokens.buscar(Cenario.atividadeId(), null).isEmpty());
        assertTrue(tokens.buscar(Cenario.atividadeId(), "   ").isEmpty());
    }

    @Test
    @DisplayName("RNF-11: o mesmo par (token, participante) só consome uma vez")
    void consumoEIdempotente() {
        tokens.guardar(Cenario.atividadeId(), token("MiKrZ9-pQw7TnB4xLm2QeA"));

        assertTrue(tokens.consumir("MiKrZ9-pQw7TnB4xLm2QeA", Cenario.participanteId()));
        assertFalse(
                tokens.consumir("MiKrZ9-pQw7TnB4xLm2QeA", Cenario.participanteId()),
                "a segunda leitura é operação sem efeito, e quem diz isso é a chave primária");
    }

    @Test
    @DisplayName("o consumo é por pessoa: o mesmo QR Code serve a sala inteira")
    void consumoEPorPessoa() {
        tokens.guardar(Cenario.atividadeId(), token("MiKrZ9-pQw7TnB4xLm2QeA"));

        assertTrue(tokens.consumir("MiKrZ9-pQw7TnB4xLm2QeA", Cenario.participanteId()));
        assertTrue(
                tokens.consumir("MiKrZ9-pQw7TnB4xLm2QeA", Cenario.outroParticipanteId()),
                "marcar o token inteiro como usado deixaria só a primeira pessoa presente");
    }

    @Test
    @DisplayName("um token novo volta a permitir a leitura da mesma pessoa")
    void tokenNovoLiberaDeNovo() {
        tokens.guardar(Cenario.atividadeId(), token("MiKrZ9-pQw7TnB4xLm2QeA"));
        tokens.guardar(Cenario.atividadeId(), token("Zx8vTq2-LpWn5RkAe1YuBc"));

        assertTrue(tokens.consumir("MiKrZ9-pQw7TnB4xLm2QeA", Cenario.participanteId()));
        assertTrue(
                tokens.consumir("Zx8vTq2-LpWn5RkAe1YuBc", Cenario.participanteId()),
                "entrada e saída são duas leituras, com dois códigos");
    }
}
