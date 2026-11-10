package br.ueg.eventos.dominio.programacao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.dominio.comum.ValorInvalido;
import java.util.List;
import org.junit.jupiter.api.Test;

class AgendaPessoalTest {

    @Test
    void conflitoEhRecusadoESemAlterarAgenda() {
        AgendaPessoal agenda = new AgendaPessoal(PoliticaDeConflito.BLOQUEAR);
        agenda.adicionar(Cenario.atividadeDas10());

        assertThrows(ConflitoDeHorario.class, () -> agenda.adicionar(Cenario.atividadeDas10e30()));
        assertEquals(1, agenda.itens().size());
        assertEquals(List.of("Oficina das dez"), Cenario.titulos(agenda.itens()));
    }

    @Test
    void itensSaoCronologicosESomenteLeitura() {
        AgendaPessoal agenda = Cenario.agendaForaDeOrdem();

        assertEquals(List.of("08:00", "10:00"), Cenario.horas(agenda.itens()));
        assertThrows(UnsupportedOperationException.class, () -> agenda.itens().clear());
    }

    @Test
    void atividadeSelecionadaDuasVezesNaoDuplicaAgenda() {
        AgendaPessoal agenda = new AgendaPessoal(PoliticaDeConflito.BLOQUEAR);
        agenda.adicionar(Cenario.atividadeDas10());
        agenda.adicionar(Cenario.atividadeDas10());

        assertEquals(1, agenda.itens().size());
    }

    @Test
    void politicaDeAlertaMantemAAtividadeEDevolveOsConflitos() {
        AgendaPessoal agenda = new AgendaPessoal(PoliticaDeConflito.ALERTAR);
        agenda.adicionar(Cenario.atividadeDas10());

        List<Atividade> conflitos = agenda.adicionar(Cenario.atividadeDas10e30());

        assertEquals(List.of("Oficina das dez"), Cenario.titulos(conflitos));
        assertEquals(2, agenda.itens().size());
    }

    @Test
    void selecaoSemConflitoNaoGeraAlerta() {
        AgendaPessoal agenda = new AgendaPessoal(PoliticaDeConflito.ALERTAR);
        agenda.adicionar(Cenario.atividadeDas10());

        List<Atividade> conflitos = agenda.adicionar(Cenario.atividade("Palestra da tarde", "Palestra", "POO",
                "Auditório", "2026-09-10T14:00", "2026-09-10T15:00"));

        assertTrue(conflitos.isEmpty());
        assertEquals(List.of("10:00", "14:00"), Cenario.horas(agenda.itens()));
    }

    @Test
    void agendaExigePoliticaEAtividadeValidas() {
        assertThrows(ValorInvalido.class, () -> new AgendaPessoal(null));
        assertThrows(ValorInvalido.class,
                () -> new AgendaPessoal(PoliticaDeConflito.BLOQUEAR).adicionar(null));
    }
}
