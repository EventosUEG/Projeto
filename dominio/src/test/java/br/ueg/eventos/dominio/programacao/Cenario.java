package br.ueg.eventos.dominio.programacao;

import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

final class Cenario {

    static final ZoneId FUSO_DO_EVENTO = ZoneId.of("America/Sao_Paulo");

    private Cenario() {
    }

    static ZonedDateTime instante(String textoLocal) {
        return LocalDateTime.parse(textoLocal).atZone(FUSO_DO_EVENTO);
    }

    static HorarioDaAtividade horario(String inicio, String fim) {
        return new HorarioDaAtividade(instante(inicio), instante(fim));
    }

    static IdEvento eventoId() {
        return new IdEvento(UUID.fromString("5e35228d-94c3-442b-a4ed-3b63d668de76"));
    }

    static IdUsuario pessoaId(String semente) {
        return new IdUsuario(UUID.nameUUIDFromBytes(semente.getBytes(StandardCharsets.UTF_8)));
    }

    static Atividade atividade(String titulo, String tipo, String trilha, String local, String inicio, String fim) {
        return atividade(titulo, tipo, trilha, null, local, inicio, fim);
    }

    static Atividade atividade(
            String titulo, String tipo, String trilha, String categoria, String local, String inicio, String fim) {
        return new Atividade(
                new IdAtividade(UUID.nameUUIDFromBytes(titulo.getBytes(StandardCharsets.UTF_8))),
                eventoId(),
                titulo,
                new TipoDeAtividade(tipo),
                horario(inicio, fim),
                new Local(local),
                new Trilha(trilha),
                categoria == null ? null : new Categoria(categoria));
    }

    static Programacao programacaoComQuatroAtividades() {
        Programacao programacao = new Programacao(PoliticaDeConflito.BLOQUEAR);
        programacao.adicionar(atividade("Palestra de Abertura", "Palestra", "POO", null,
                "Auditório", "2026-09-10T09:00", "2026-09-10T10:00"));
        programacao.adicionar(atividade("Oficina de Objetos", "Oficina", "POO", "Extensão",
                "Laboratório 1", "2026-09-10T14:00", "2026-09-10T16:00"));
        programacao.adicionar(atividade("Oficina de Redes", "Oficina", "Redes", "Extensão",
                "Laboratório 2", "2026-09-10T14:00", "2026-09-10T16:00"));
        programacao.adicionar(atividade("Oficina de Objetos Avançada", "Oficina", "POO", null,
                "Laboratório 1", "2026-09-11T14:00", "2026-09-11T16:00"));
        return programacao;
    }

    static List<String> titulos(List<Atividade> atividades) {
        return atividades.stream().map(Atividade::titulo).toList();
    }

    static AgendaPessoal agendaForaDeOrdem() {
        AgendaPessoal agenda = new AgendaPessoal(PoliticaDeConflito.BLOQUEAR);
        agenda.adicionar(atividade("Oficina das dez", "Oficina", "POO", "Laboratório 1",
                "2026-09-10T10:00", "2026-09-10T11:00"));
        agenda.adicionar(atividade("Palestra das oito", "Palestra", "Redes", "Auditório",
                "2026-09-10T08:00", "2026-09-10T09:00"));
        return agenda;
    }

    static List<String> horas(List<Atividade> atividades) {
        return atividades.stream()
                .map(atividade -> atividade.horario().inicio().format(DateTimeFormatter.ofPattern("HH:mm")))
                .toList();
    }

    static Atividade atividadeDas10() {
        return atividade("Oficina das dez", "Oficina", "POO", "Laboratório 1",
                "2026-09-10T10:00", "2026-09-10T11:00");
    }

    static Atividade atividadeDas10e30() {
        return atividade("Palestra das dez e trinta", "Palestra", "Redes", "Auditório",
                "2026-09-10T10:30", "2026-09-10T11:30");
    }
}
