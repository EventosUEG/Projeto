package br.ueg.eventos.dominio.programacao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProgramacaoTest {

    @Test
    void combinaDataTrilhaETipo() {
        Programacao programacao = Cenario.programacaoComQuatroAtividades();
        FiltroDeProgramacao filtro = new FiltroDeProgramacao(
                LocalDate.of(2026, 9, 10), new Trilha("POO"), new TipoDeAtividade("Oficina"), null, null);

        assertEquals(List.of("Oficina de Objetos"), Cenario.titulos(programacao.consultar(filtro)));
    }

    @Test
    void combinaDataTipoECategoria() {
        Programacao programacao = Cenario.programacaoComQuatroAtividades();
        FiltroDeProgramacao filtro = new FiltroDeProgramacao(
                LocalDate.of(2026, 9, 10), null, new TipoDeAtividade("Oficina"), null, new Categoria("Extensão"));

        assertEquals(
                List.of("Oficina de Objetos", "Oficina de Redes"),
                Cenario.titulos(programacao.consultar(filtro)));
    }

    @Test
    void filtroSemCriterioDevolveTudoEmOrdemCronologica() {
        Programacao programacao = Cenario.programacaoComQuatroAtividades();

        assertEquals(
                List.of("Palestra de Abertura", "Oficina de Objetos", "Oficina de Redes", "Oficina de Objetos Avançada"),
                Cenario.titulos(programacao.consultar(new FiltroDeProgramacao(null, null, null, null, null))));
    }

    @Test
    void combinacaoSemResultadoDevolveListaVazia() {
        Programacao programacao = Cenario.programacaoComQuatroAtividades();
        FiltroDeProgramacao filtro = new FiltroDeProgramacao(
                LocalDate.of(2026, 9, 10), new Trilha("POO"), null, new Local("Laboratório 2"), null);

        assertEquals(List.of(), programacao.consultar(filtro));
    }

    @Test
    void atividadeSemCategoriaNaoEntraEmFiltroDeCategoria() {
        Programacao programacao = Cenario.programacaoComQuatroAtividades();
        FiltroDeProgramacao filtro = new FiltroDeProgramacao(
                LocalDate.of(2026, 9, 11), null, null, null, new Categoria("Extensão"));

        assertEquals(List.of(), programacao.consultar(filtro));
    }

    @Test
    void consultaDevolveListaSomenteLeitura() {
        List<Atividade> resultado = Cenario.programacaoComQuatroAtividades()
                .consultar(new FiltroDeProgramacao(null, null, null, null, null));

        assertThrows(UnsupportedOperationException.class, resultado::clear);
    }

    @Test
    void mesmoLocalComHorarioSobrepostoEhBloqueado() {
        Programacao programacao = new Programacao(PoliticaDeConflito.BLOQUEAR);
        programacao.adicionar(Cenario.atividade("Oficina A", "Oficina", "POO", "Laboratório 1",
                "2026-09-10T10:00", "2026-09-10T11:00"));
        Atividade sobreposta = Cenario.atividade("Oficina B", "Oficina", "Redes", "Laboratório 1",
                "2026-09-10T10:30", "2026-09-10T11:30");

        assertThrows(ConflitoDeHorario.class, () -> programacao.adicionar(sobreposta));
        assertEquals(
                List.of("Oficina A"),
                Cenario.titulos(programacao.consultar(new FiltroDeProgramacao(null, null, null, null, null))));
    }

    @Test
    void locaisDiferentesNoMesmoHorarioSaoAceitos() {
        Programacao programacao = new Programacao(PoliticaDeConflito.BLOQUEAR);
        programacao.adicionar(Cenario.atividade("Oficina A", "Oficina", "POO", "Laboratório 1",
                "2026-09-10T10:00", "2026-09-10T11:00"));
        programacao.adicionar(Cenario.atividade("Palestra A", "Palestra", "Redes", "Auditório",
                "2026-09-10T10:00", "2026-09-10T11:00"));

        assertEquals(
                2,
                programacao.consultar(new FiltroDeProgramacao(null, null, null, null, null)).size());
    }

    @Test
    void politicaDeAlertaAceitaEDevolveOsConflitosDetectados() {
        Programacao programacao = new Programacao(PoliticaDeConflito.ALERTAR);
        programacao.adicionar(Cenario.atividade("Oficina A", "Oficina", "POO", "Laboratório 1",
                "2026-09-10T10:00", "2026-09-10T11:00"));

        List<Atividade> conflitos = programacao.adicionar(Cenario.atividade("Oficina B", "Oficina", "POO",
                "Laboratório 1", "2026-09-10T10:30", "2026-09-10T11:30"));

        assertEquals(List.of("Oficina A"), Cenario.titulos(conflitos));
        assertEquals(
                2,
                programacao.consultar(new FiltroDeProgramacao(null, null, null, null, null)).size());
    }

    @Test
    void conflitoDeHorarioEhErroDeDominioComMensagemEmPortugues() {
        Programacao programacao = new Programacao(PoliticaDeConflito.BLOQUEAR);
        programacao.adicionar(Cenario.atividade("Oficina A", "Oficina", "POO", "Laboratório 1",
                "2026-09-10T10:00", "2026-09-10T11:00"));
        Atividade sobreposta = Cenario.atividade("Oficina B", "Oficina", "POO", "Laboratório 1",
                "2026-09-10T10:30", "2026-09-10T11:30");

        ConflitoDeHorario erro =
                assertThrows(ConflitoDeHorario.class, () -> programacao.adicionar(sobreposta));

        assertTrue(erro.getMessage().contains("Oficina B"));
    }
}
