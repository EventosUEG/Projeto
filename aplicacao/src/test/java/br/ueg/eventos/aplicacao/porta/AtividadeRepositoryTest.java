package br.ueg.eventos.aplicacao.porta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.aplicacao.porta.memoria.AtividadeEmMemoria;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.programacao.Atividade;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Porta de atividade — Israell (tarefa A-3).
 *
 * <p>Duas consultas. A programação de um evento é RF-11. A busca por um conjunto de
 * identificadores existe por causa da decisão E-03: o caso de uso de inscrição precisa
 * carregar as atividades em que a pessoa já está inscrita para aplicar
 * {@code PoliticaDeConflito} antes de confirmar. Sem ela, o caso de uso faria uma consulta
 * por atividade — no adaptador JDBC, uma consulta por linha.</p>
 */
class AtividadeRepositoryTest extends ContratoDeRepositorioTest<Atividade, IdAtividade> {

    private AtividadeRepository repositorio() {
        return new AtividadeEmMemoria();
    }

    @Override
    protected Repositorio<Atividade, IdAtividade> repositorioVazio() {
        return repositorio();
    }

    @Override
    protected Atividade agregadoCom(IdAtividade id) {
        return Cenario.atividade(id, Cenario.eventoId());
    }

    @Override
    protected IdAtividade primeiroId() {
        return Cenario.atividadeId();
    }

    @Override
    protected IdAtividade segundoId() {
        return Cenario.outraAtividadeId();
    }

    @Override
    protected Atividade agregadoAlterado(IdAtividade id) {
        return Cenario.atividadeChamada(id, Cenario.eventoId(), "Oficina de testes de contrato");
    }

    @Override
    protected IdAtividade idDe(Atividade atividade) {
        return atividade.id();
    }

    @Override
    protected String marcaDe(Atividade atividade) {
        return atividade.titulo();
    }


    @Test
    @DisplayName("RF-11: a programação de um evento traz só as atividades daquele evento")
    void listaPorEvento() {
        AtividadeRepository repositorio = repositorio();
        Atividade daqui = Cenario.atividade(Cenario.atividadeId(), Cenario.eventoId());
        Atividade deOutroEvento = Cenario.atividade(Cenario.outraAtividadeId(), Cenario.outroEventoId());
        repositorio.guardar(daqui);
        repositorio.guardar(deOutroEvento);

        assertEquals(List.of(daqui), repositorio.listarDoEvento(Cenario.eventoId()));
        assertEquals(List.of(deOutroEvento), repositorio.listarDoEvento(Cenario.outroEventoId()));
    }

    @Test
    @DisplayName("E-03: carrega de uma vez as atividades de um conjunto de identificadores")
    void listaPorIds() {
        AtividadeRepository repositorio = repositorio();
        Atividade uma = Cenario.atividade(Cenario.atividadeId(), Cenario.eventoId());
        Atividade outra = Cenario.atividade(Cenario.outraAtividadeId(), Cenario.eventoId());
        repositorio.guardar(uma);
        repositorio.guardar(outra);

        assertEquals(List.of(uma), repositorio.listarPorIds(Set.of(Cenario.atividadeId())));
        assertEquals(
                2, repositorio.listarPorIds(Set.of(Cenario.atividadeId(), Cenario.outraAtividadeId())).size());
    }

    @Test
    @DisplayName("identificador desconhecido é ausência, não erro; conjunto vazio devolve vazio")
    void idsDesconhecidosNaoQuebram() {
        AtividadeRepository repositorio = repositorio();
        repositorio.guardar(Cenario.atividade(Cenario.atividadeId(), Cenario.eventoId()));

        assertTrue(repositorio.listarPorIds(Set.of(Cenario.outraAtividadeId())).isEmpty());
        assertTrue(repositorio.listarPorIds(Set.of()).isEmpty());
    }

    @Test
    @DisplayName("as listagens são somente leitura e recusam argumento nulo")
    void listagensProtegidas() {
        AtividadeRepository repositorio = repositorio();
        repositorio.guardar(Cenario.atividade(Cenario.atividadeId(), Cenario.eventoId()));

        assertThrows(
                UnsupportedOperationException.class,
                () -> repositorio.listarDoEvento(Cenario.eventoId()).clear());
        assertThrows(ValorInvalido.class, () -> repositorio.listarDoEvento(null));
        assertThrows(ValorInvalido.class, () -> repositorio.listarPorIds(null));
    }
}
