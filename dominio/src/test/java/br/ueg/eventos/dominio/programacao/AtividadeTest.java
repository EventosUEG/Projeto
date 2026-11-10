package br.ueg.eventos.dominio.programacao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.frequencia.ValidacaoManual;
import br.ueg.eventos.dominio.frequencia.EntradaESaida;
import br.ueg.eventos.dominio.frequencia.CriterioDePresenca;
import br.ueg.eventos.dominio.frequencia.CheckInUnico;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AtividadeTest {

    @Test
    void tipoConfiguradoNaoDependeDeEnumFechado() {
        assertEquals("Mostra de Software", new TipoDeAtividade("Mostra de Software").nome());
    }

    @Test
    void tipoSemNomeEhRecusado() {
        assertThrows(ValorInvalido.class, () -> new TipoDeAtividade("   "));
        assertThrows(ValorInvalido.class, () -> new TipoDeAtividade(null));
    }

    @Test
    void classificacoesNormalizamOEspacoEmBranco() {
        assertEquals("POO", new Trilha("  POO  ").nome());
        assertEquals("Extensão", new Categoria(" Extensão ").nome());
        assertEquals("Laboratório 1", new Local(" Laboratório 1 ").nome());
    }

    @Test
    void horariosSobrepostosSaoDetectados() {
        HorarioDaAtividade a = Cenario.horario("2026-09-10T10:00", "2026-09-10T11:00");
        HorarioDaAtividade b = Cenario.horario("2026-09-10T10:30", "2026-09-10T11:30");

        assertTrue(a.sobrepoe(b));
        assertTrue(b.sobrepoe(a));
    }

    @Test
    void horariosEncostadosNaoSaoSobrepostos() {
        HorarioDaAtividade a = Cenario.horario("2026-09-10T10:00", "2026-09-10T11:00");
        HorarioDaAtividade b = Cenario.horario("2026-09-10T11:00", "2026-09-10T12:00");

        assertFalse(a.sobrepoe(b));
    }

    @Test
    void horarioComFimAnteriorOuIgualAoInicioEhRecusado() {
        assertThrows(ValorInvalido.class, () -> Cenario.horario("2026-09-10T11:00", "2026-09-10T10:00"));
        assertThrows(ValorInvalido.class, () -> Cenario.horario("2026-09-10T10:00", "2026-09-10T10:00"));
    }

    @Test
    void horarioComZonasDiferentesEhRecusado() {
        ZonedDateTime inicio = ZonedDateTime.parse("2026-09-10T10:00:00-03:00[America/Sao_Paulo]");
        ZonedDateTime fim = ZonedDateTime.parse("2026-09-10T12:00:00-04:00[America/La_Paz]");

        assertThrows(ValorInvalido.class, () -> new HorarioDaAtividade(inicio, fim));
    }

    @Test
    void atividadeExigeTituloIdentificadorEHorario() {
        assertThrows(ValorInvalido.class, () -> Cenario.atividade(
                "   ", "Oficina", "POO", "Laboratório 1", "2026-09-10T10:00", "2026-09-10T11:00"));
        assertThrows(ValorInvalido.class, () -> new Atividade(
                null, Cenario.eventoId(), "Oficina de Objetos", new TipoDeAtividade("Oficina"),
                Cenario.horario("2026-09-10T10:00", "2026-09-10T11:00"), new Local("Laboratório 1"),
                new Trilha("POO"), null));
        assertThrows(ValorInvalido.class, () -> new Atividade(
                new IdAtividade(UUID.randomUUID()), Cenario.eventoId(), "Oficina de Objetos",
                new TipoDeAtividade("Oficina"), null, new Local("Laboratório 1"), new Trilha("POO"), null));
    }

    @Test
    void categoriaEhClassificacaoOpcional() {
        assertEquals(Optional.empty(), Cenario.atividadeDas10().categoria());

        Atividade comCategoria = new Atividade(
                new IdAtividade(UUID.randomUUID()), Cenario.eventoId(), "Mostra de Software",
                new TipoDeAtividade("Mostra"), Cenario.horario("2026-09-10T14:00", "2026-09-10T16:00"),
                new Local("Bloco B"), new Trilha("POO"), new Categoria("Extensão"));

        assertEquals(Optional.of(new Categoria("Extensão")), comCategoria.categoria());
    }

    @Test
    void pessoasSaoVinculadasPelosPapeisConfigurados() {
        Atividade atividade = Cenario.atividadeDas10();

        atividade.vincular(new VinculoDePessoa(Cenario.pessoaId("ana"), PapelNaAtividade.PALESTRANTE));
        atividade.vincular(new VinculoDePessoa(Cenario.pessoaId("bruno"), PapelNaAtividade.APRESENTADOR));
        atividade.vincular(new VinculoDePessoa(Cenario.pessoaId("clara"), PapelNaAtividade.RESPONSAVEL));

        assertEquals(
                List.of(PapelNaAtividade.PALESTRANTE, PapelNaAtividade.APRESENTADOR, PapelNaAtividade.RESPONSAVEL),
                atividade.vinculos().stream().map(VinculoDePessoa::papel).toList());
    }

    @Test
    void vinculoRepetidoDaMesmaPessoaNoMesmoPapelEhRecusado() {
        Atividade atividade = Cenario.atividadeDas10();
        VinculoDePessoa vinculo = new VinculoDePessoa(Cenario.pessoaId("ana"), PapelNaAtividade.PALESTRANTE);
        atividade.vincular(vinculo);

        assertThrows(ValorInvalido.class, () -> atividade.vincular(vinculo));
        assertEquals(1, atividade.vinculos().size());
    }

    @Test
    void vinculosSaoDevolvidosSomenteParaLeitura() {
        Atividade atividade = Cenario.atividadeDas10();
        atividade.vincular(new VinculoDePessoa(Cenario.pessoaId("ana"), PapelNaAtividade.PALESTRANTE));

        assertThrows(UnsupportedOperationException.class, () -> atividade.vinculos().clear());
    }

    @Test
    void mesmoLocalComHorariosSobrepostosConflita() {
        Atividade manha = Cenario.atividade("Oficina A", "Oficina", "POO", "Laboratório 1",
                "2026-09-10T10:00", "2026-09-10T11:00");
        Atividade sobreposta = Cenario.atividade("Oficina B", "Oficina", "Redes", "Laboratório 1",
                "2026-09-10T10:30", "2026-09-10T11:30");

        assertTrue(manha.conflitaCom(sobreposta));
    }

    @Test
    void locaisDiferentesPodemOcorrerAoMesmoTempo() {
        Atividade laboratorio = Cenario.atividade("Oficina A", "Oficina", "POO", "Laboratório 1",
                "2026-09-10T10:00", "2026-09-10T11:00");
        Atividade auditorio = Cenario.atividade("Palestra A", "Palestra", "Redes", "Auditório",
                "2026-09-10T10:00", "2026-09-10T11:00");

        assertFalse(laboratorio.conflitaCom(auditorio));
    }

    // ------------------------------------------------------------------
    // RF-19: o criterio de presenca e configuravel POR ATIVIDADE
    // ------------------------------------------------------------------

    @Test
    @DisplayName("RF-19: a atividade nasce com um critério de presença padrão, e ele é declarado")
    void criterioPadrao() {
        assertEquals(CriterioDePresenca.CHECK_IN_UNICO, Cenario.atividadeDas10().criterioDePresenca());
    }

    @Test
    @DisplayName("RF-19: o organizador troca o critério da atividade")
    void criterioEhConfiguravel() {
        Atividade atividade = Cenario.atividadeDas10();

        atividade.definirCriterioDePresenca(CriterioDePresenca.ENTRADA_E_SAIDA);

        assertEquals(CriterioDePresenca.ENTRADA_E_SAIDA, atividade.criterioDePresenca());
    }

    @Test
    @DisplayName("o critério nulo é recusado: não existe atividade sem regra de presença")
    void criterioNuloEhRecusado() {
        assertThrows(
                ValorInvalido.class, () -> Cenario.atividadeDas10().definirCriterioDePresenca(null));
    }

    @Test
    @DisplayName("cada critério entrega a política que o domínio de frequência usa")
    void cadaCriterioEntregaSuaPolitica() {
        assertInstanceOf(CheckInUnico.class, CriterioDePresenca.CHECK_IN_UNICO.politica());
        assertInstanceOf(EntradaESaida.class, CriterioDePresenca.ENTRADA_E_SAIDA.politica());
        assertInstanceOf(ValidacaoManual.class, CriterioDePresenca.VALIDACAO_MANUAL.politica());
    }

    // ------------------------------------------------------------------
    // RF-13 e RF-14: a capacidade e configuracao DA ATIVIDADE
    // ------------------------------------------------------------------

    @Test
    @DisplayName("RF-13: a atividade nasce sem limite de vagas")
    void semLimitePorPadrao() {
        assertTrue(Cenario.atividadeDas10().limiteDeVagas().isEmpty());
    }

    @Test
    @DisplayName("RF-13: o organizador define a capacidade da atividade")
    void capacidadeEhConfiguravel() {
        Atividade atividade = Cenario.atividadeDas10();

        atividade.definirLimiteDeVagas(30);

        assertEquals(30, atividade.limiteDeVagas().orElseThrow());
    }

    @Test
    @DisplayName("RF-13: voltar a ser ilimitada é uma decisão válida")
    void voltarASerIlimitada() {
        Atividade atividade = Cenario.atividadeDas10();
        atividade.definirLimiteDeVagas(30);

        atividade.definirLimiteDeVagas(null);

        assertTrue(atividade.limiteDeVagas().isEmpty());
    }

    @Test
    @DisplayName("capacidade zero ou negativa é recusada: seria atividade sem ninguém")
    void capacidadeInvalida() {
        assertThrows(ValorInvalido.class, () -> Cenario.atividadeDas10().definirLimiteDeVagas(0));
        assertThrows(ValorInvalido.class, () -> Cenario.atividadeDas10().definirLimiteDeVagas(-5));
    }

    @Test
    @DisplayName("a atividade monta o próprio ControleDeVagas, conforme a sua configuração")
    void montaOProprioControle() {
        Atividade semLimite = Cenario.atividadeDas10();
        assertFalse(semLimite.controleDeVagas().estaAtivo());

        Atividade comLimite = Cenario.atividadeDas10();
        comLimite.definirLimiteDeVagas(2);
        assertEquals(2, comLimite.controleDeVagas().disponiveis());
    }
}
