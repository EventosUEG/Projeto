package br.ueg.eventos.dominio.frequencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * O histórico de frequência é o de <b>um participante em uma atividade</b>. Esta chave
 * é essa identidade, transformada em valor: é por ela que a camada de aplicação recupera
 * o histórico, e é ela que impede o agregado de misturar marcações de pessoas diferentes.
 */
class ChaveDeFrequenciaTest {

    @Test
    void chaveGuardaParticipanteEAtividade() {
        ChaveDeFrequencia chave = new ChaveDeFrequencia(Cenario.participanteId(), Cenario.atividadeId());

        assertEquals(Cenario.participanteId(), chave.participanteId());
        assertEquals(Cenario.atividadeId(), chave.atividadeId());
    }

    @Test
    void duasChavesComOsMesmosValoresSaoIguais() {
        assertEquals(
                new ChaveDeFrequencia(Cenario.participanteId(), Cenario.atividadeId()),
                new ChaveDeFrequencia(Cenario.participanteId(), Cenario.atividadeId()));
    }

    @Test
    void mesmoParticipanteEmOutraAtividadeEhOutraChave() {
        IdAtividade outraAtividade = new IdAtividade(UUID.fromString("11111111-2222-3333-4444-555555555555"));

        assertNotEquals(
                new ChaveDeFrequencia(Cenario.participanteId(), Cenario.atividadeId()),
                new ChaveDeFrequencia(Cenario.participanteId(), outraAtividade));
    }

    @Test
    void chaveIncompletaEhRecusada() {
        assertThrows(ValorInvalido.class, () -> new ChaveDeFrequencia(null, Cenario.atividadeId()));
        assertThrows(ValorInvalido.class, () -> new ChaveDeFrequencia(Cenario.participanteId(), null));
    }

    @Test
    void registroDeFrequenciaSabeDizerAQualChavePertence() {
        ChaveDeFrequencia esperada = new ChaveDeFrequencia(Cenario.participanteId(), Cenario.atividadeId());

        assertEquals(esperada, ChaveDeFrequencia.de(Cenario.porQrCode(TipoDeMarcacao.CHECK_IN, Cenario.agora())));
    }
}
