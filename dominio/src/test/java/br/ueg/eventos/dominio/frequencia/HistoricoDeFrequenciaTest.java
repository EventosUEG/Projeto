package br.ueg.eventos.dominio.frequencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.ueg.eventos.dominio.comum.ValorInvalido;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class HistoricoDeFrequenciaTest {

    @Test
    void correcaoManualPreservaRegistroAnteriorEAutoria() {
        HistoricoDeFrequencia historico = Cenario.historicoComCheckIn();

        historico.corrigir(Cenario.correcaoManual("Leitura duplicada", Cenario.organizadorId()), Cenario.autorizacaoDoOrganizador());

        assertEquals(2, historico.registros().size());
        assertEquals(TipoDeMarcacao.CHECK_IN, historico.registros().get(0).tipo());
        assertEquals(OrigemDaMarcacao.QR_CODE, historico.registros().get(0).origem());
        assertEquals(OrigemDaMarcacao.MANUAL, historico.registros().get(1).origem());
        assertEquals(Cenario.organizadorId(), historico.registros().get(1).responsavelId());
        assertEquals("Leitura duplicada", historico.registros().get(1).motivo());
        assertEquals(Cenario.agora(), historico.registros().get(1).instante());
    }

    @Test
    void correcaoSemAutorizacaoFalhaENaoAcrescentaNada() {
        HistoricoDeFrequencia historico = new HistoricoDeFrequencia(Cenario.chave());
        historico.registrar(Cenario.porQrCode(TipoDeMarcacao.CHECK_IN, Cenario.instantePassado()));

        assertThrows(CorrecaoNaoAutorizada.class,
                () -> historico.corrigir(Cenario.correcaoManual("Sem permissão", Cenario.participanteId()), Cenario.autorizacaoNegada()));
        assertEquals(1, historico.registros().size());
    }

    @Test
    void registrarAceitaSomenteLeituraPorQrCode() {
        HistoricoDeFrequencia historico = Cenario.historicoComCheckIn();

        assertThrows(ValorInvalido.class,
                () -> historico.registrar(Cenario.correcaoManual("Lançamento manual", Cenario.organizadorId())));
        assertEquals(1, historico.registros().size());
    }

    @Test
    void historicoNaoAceitaRegistroNuloNemAutorizacaoNula() {
        assertThrows(ValorInvalido.class, () -> new HistoricoDeFrequencia(null));
        assertThrows(
                ValorInvalido.class,
                () -> Cenario.historicoComCheckIn()
                        .corrigir(Cenario.correcaoManual("Sem autorização informada", Cenario.organizadorId()), null));
        assertThrows(ValorInvalido.class, () -> Cenario.historicoComCheckIn().registrar(null));
        assertThrows(ValorInvalido.class, () -> Cenario.historicoComCheckIn().corrigir(null, Cenario.autorizacaoDoOrganizador()));
    }

    @Test
    void registrosSaoDevolvidosSomenteParaLeitura() {
        HistoricoDeFrequencia historico = Cenario.historicoComCheckIn();

        assertThrows(UnsupportedOperationException.class, () -> historico.registros().clear());
    }

    @Test
    void situacaoEhCalculadaPelaPoliticaConfiguradaSemAlterarOHistorico() {
        HistoricoDeFrequencia historico = Cenario.historicoComCheckIn();

        assertEquals(SituacaoDePresenca.PRESENTE, historico.calcularSituacao(new CheckInUnico()));
        assertEquals(SituacaoDePresenca.AUSENTE, historico.calcularSituacao(new ValidacaoManual()));
        assertEquals(1, historico.registros().size());
    }

    @Test
    void correcaoManualMudaASituacaoSemApagarALeituraOriginal() {
        HistoricoDeFrequencia historico = Cenario.historicoComCheckIn();

        assertEquals(SituacaoDePresenca.AUSENTE, historico.calcularSituacao(new ValidacaoManual()));

        historico.corrigir(Cenario.correcaoManual("Confirmado na lista de sala", Cenario.organizadorId()), Cenario.autorizacaoDoOrganizador());

        assertEquals(SituacaoDePresenca.PRESENTE, historico.calcularSituacao(new ValidacaoManual()));
        assertEquals(SituacaoDePresenca.PRESENTE, historico.calcularSituacao(new CheckInUnico()));
        assertEquals(2, historico.registros().size());
    }

    // ------------------------------------------------------------------
    // Identidade: um historico e de um participante em uma atividade
    // ------------------------------------------------------------------

    @Test
    void historicoPublicaAChaveDoParticipanteNaAtividade() {
        assertEquals(Cenario.chave(), Cenario.historicoComCheckIn().chave());
    }

    @Test
    void marcacaoDeOutroParticipanteEhRecusada() {
        HistoricoDeFrequencia historico = Cenario.historicoComCheckIn();
        RegistroDeFrequencia deOutraPessoa = RegistroDeFrequencia.porQrCode(
                Cenario.outroParticipanteId(), Cenario.atividadeId(), Cenario.agora(), TipoDeMarcacao.CHECK_IN);

        assertThrows(ValorInvalido.class, () -> historico.registrar(deOutraPessoa));
        assertEquals(1, historico.registros().size());
    }

    @Test
    void marcacaoDeOutraAtividadeEhRecusada() {
        HistoricoDeFrequencia historico = Cenario.historicoComCheckIn();
        RegistroDeFrequencia deOutraAtividade = RegistroDeFrequencia.porQrCode(
                Cenario.participanteId(), Cenario.outraAtividadeId(), Cenario.agora(), TipoDeMarcacao.CHECK_IN);

        assertThrows(ValorInvalido.class, () -> historico.registrar(deOutraAtividade));
        assertEquals(1, historico.registros().size());
    }

    @Test
    void correcaoDeOutraAtividadeTambemEhRecusada() {
        HistoricoDeFrequencia historico = Cenario.historicoComCheckIn();
        RegistroDeFrequencia correcaoForaDaChave = RegistroDeFrequencia.manual(
                Cenario.participanteId(),
                Cenario.outraAtividadeId(),
                Instant.parse("2026-09-10T12:30:00Z"),
                TipoDeMarcacao.VALIDACAO_MANUAL,
                Cenario.organizadorId(),
                "Atividade errada");

        assertThrows(ValorInvalido.class, () -> historico.corrigir(correcaoForaDaChave, Cenario.autorizacaoDoOrganizador()));
        assertEquals(1, historico.registros().size());
    }
}
