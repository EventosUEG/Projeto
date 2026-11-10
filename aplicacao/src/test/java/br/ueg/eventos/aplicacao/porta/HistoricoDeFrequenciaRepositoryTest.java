package br.ueg.eventos.aplicacao.porta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.aplicacao.porta.memoria.HistoricoDeFrequenciaEmMemoria;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.frequencia.ChaveDeFrequencia;
import br.ueg.eventos.dominio.frequencia.HistoricoDeFrequencia;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Porta de frequência — Rebeca (tarefa A-4).
 *
 * <p><b>Nome.</b> As anotações da equipe previam {@code PresencaRepository}. O agregado
 * implementado chama-se {@code HistoricoDeFrequencia}, e a porta segue o agregado real —
 * decisão E-06. "Presença" continua existindo no domínio, mas como
 * {@code SituacaoDePresenca}: um resultado calculado por política, não algo que se guarda.
 * Uma porta chamada {@code PresencaRepository} prometeria persistir aquilo que é justamente
 * derivado.</p>
 *
 * <p><b>Identidade.</b> A chave é o par participante + atividade, porque não existe um
 * segundo histórico da mesma pessoa na mesma atividade. Sem uma chave própria o agregado
 * não tinha identidade alguma, e o repositório não teria como guardá-lo.</p>
 *
 * <p>Uma consulta própria: o relatório de presença de uma atividade (RF-23).</p>
 */
class HistoricoDeFrequenciaRepositoryTest
        extends ContratoDeRepositorioTest<HistoricoDeFrequencia, ChaveDeFrequencia> {

    private HistoricoDeFrequenciaRepository repositorio() {
        return new HistoricoDeFrequenciaEmMemoria();
    }

    @Override
    protected Repositorio<HistoricoDeFrequencia, ChaveDeFrequencia> repositorioVazio() {
        return repositorio();
    }

    @Override
    protected HistoricoDeFrequencia agregadoCom(ChaveDeFrequencia chave) {
        return Cenario.historico(chave);
    }

    @Override
    protected ChaveDeFrequencia primeiroId() {
        return Cenario.chaveDeFrequencia();
    }

    @Override
    protected ChaveDeFrequencia segundoId() {
        return new ChaveDeFrequencia(Cenario.outroParticipanteId(), Cenario.atividadeId());
    }

    @Override
    protected HistoricoDeFrequencia agregadoAlterado(ChaveDeFrequencia chave) {
        return Cenario.historicoComCheckIn(chave);
    }

    @Override
    protected ChaveDeFrequencia idDe(HistoricoDeFrequencia historico) {
        return historico.chave();
    }

    @Override
    protected String marcaDe(HistoricoDeFrequencia historico) {
        return String.valueOf(historico.registros().size());
    }


    @Test
    @DisplayName("a chave é derivada do próprio agregado, não informada por fora")
    void chaveVemDoAgregado() {
        HistoricoDeFrequenciaRepository repositorio = repositorio();
        HistoricoDeFrequencia historico = Cenario.historico(Cenario.chaveDeFrequencia());

        repositorio.guardar(historico);

        assertEquals(historico.chave(), Cenario.chaveDeFrequencia());
        assertTrue(repositorio.buscarPorId(historico.chave()).isPresent());
    }

    @Test
    @DisplayName("RF-23: o relatório de presença de uma atividade reúne os históricos dela")
    void listaDaAtividade() {
        HistoricoDeFrequenciaRepository repositorio = repositorio();
        HistoricoDeFrequencia deAna =
                Cenario.historico(new ChaveDeFrequencia(Cenario.participanteId(), Cenario.atividadeId()));
        HistoricoDeFrequencia deBruno =
                Cenario.historico(new ChaveDeFrequencia(Cenario.outroParticipanteId(), Cenario.atividadeId()));
        HistoricoDeFrequencia emOutraAtividade =
                Cenario.historico(new ChaveDeFrequencia(Cenario.participanteId(), Cenario.outraAtividadeId()));
        repositorio.guardar(deAna);
        repositorio.guardar(deBruno);
        repositorio.guardar(emOutraAtividade);

        assertEquals(2, repositorio.listarDaAtividade(Cenario.atividadeId()).size());
        assertEquals(
                List.of(emOutraAtividade), repositorio.listarDaAtividade(Cenario.outraAtividadeId()));
    }

    @Test
    @DisplayName("a listagem por atividade é somente leitura e recusa atividade nula")
    void listagemProtegida() {
        HistoricoDeFrequenciaRepository repositorio = repositorio();
        repositorio.guardar(Cenario.historico(Cenario.chaveDeFrequencia()));

        assertThrows(
                UnsupportedOperationException.class,
                () -> repositorio.listarDaAtividade(Cenario.atividadeId()).clear());
        assertThrows(ValorInvalido.class, () -> repositorio.listarDaAtividade(null));
    }
}
