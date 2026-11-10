package br.ueg.eventos.aplicacao.porta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.aplicacao.porta.memoria.InscricaoEmMemoria;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.inscricao.ControleDeVagas;
import br.ueg.eventos.dominio.inscricao.IdInscricao;
import br.ueg.eventos.dominio.inscricao.Inscricao;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Porta de inscrição — Rebeca (tarefa A-4).
 *
 * <p>Quatro consultas, cada uma exigida por uma regra obrigatória:</p>
 *
 * <ul>
 *   <li>a agenda pessoal deriva das inscrições confirmadas (RF-17, RN-08, decisão E-02);</li>
 *   <li>a inscrição repetida no evento tem de ser recusada (RN-05);</li>
 *   <li>a inscrição repetida na atividade também (RN-06);</li>
 *   <li>ao subir, o sistema reconstrói o {@code ControleDeVagas} de uma atividade — e ele
 *       reserva por {@code IdInscricao}, não por contagem, então a porta devolve as
 *       inscrições, não um número.</li>
 * </ul>
 *
 * <p>Quem decide o que é "confirmada" é {@code Inscricao.estaConfirmada()}: o critério é do
 * domínio, o repositório apenas aplica.</p>
 */
class InscricaoRepositoryTest extends ContratoDeRepositorioTest<Inscricao, IdInscricao> {

    private InscricaoRepository repositorio() {
        return new InscricaoEmMemoria();
    }

    @Override
    protected Repositorio<Inscricao, IdInscricao> repositorioVazio() {
        return repositorio();
    }

    @Override
    protected Inscricao agregadoCom(IdInscricao id) {
        return Cenario.inscricao(id, Cenario.participanteId(), Cenario.eventoId());
    }

    @Override
    protected IdInscricao primeiroId() {
        return Cenario.inscricaoId();
    }

    @Override
    protected IdInscricao segundoId() {
        return Cenario.outraInscricaoId();
    }

    @Override
    protected Inscricao agregadoAlterado(IdInscricao id) {
        return confirmada(agregadoCom(id));
    }

    @Override
    protected IdInscricao idDe(Inscricao inscricao) {
        return inscricao.id();
    }

    @Override
    protected String marcaDe(Inscricao inscricao) {
        return inscricao.situacao().name();
    }


    private static Inscricao confirmada(Inscricao inscricao) {
        inscricao.confirmar(ControleDeVagas.ilimitado());
        return inscricao;
    }

    @Test
    @DisplayName("RF-17 / RN-08: a agenda vê as confirmadas da pessoa no evento, não as pendentes")
    void listaConfirmadasDoParticipanteNoEvento() {
        InscricaoRepository repositorio = repositorio();
        Inscricao minhaConfirmada = confirmada(Cenario.inscricaoEmAtividade(
                Cenario.inscricaoId(), Cenario.participanteId(), Cenario.eventoId(), Cenario.atividadeId()));
        Inscricao minhaPendente = Cenario.inscricaoEmAtividade(
                Cenario.outraInscricaoId(),
                Cenario.participanteId(),
                Cenario.eventoId(),
                Cenario.outraAtividadeId());
        repositorio.guardar(minhaConfirmada);
        repositorio.guardar(minhaPendente);

        assertEquals(
                List.of(minhaConfirmada),
                repositorio.listarConfirmadasDoParticipante(Cenario.participanteId(), Cenario.eventoId()));
    }

    @Test
    @DisplayName("RN-05: a mesma pessoa não se inscreve duas vezes no mesmo evento")
    void detectaInscricaoRepetidaNoEvento() {
        InscricaoRepository repositorio = repositorio();
        assertFalse(repositorio.existeConfirmadaNoEvento(Cenario.participanteId(), Cenario.eventoId()));

        repositorio.guardar(confirmada(
                Cenario.inscricao(Cenario.inscricaoId(), Cenario.participanteId(), Cenario.eventoId())));

        assertTrue(repositorio.existeConfirmadaNoEvento(Cenario.participanteId(), Cenario.eventoId()));
        assertFalse(repositorio.existeConfirmadaNoEvento(Cenario.outroParticipanteId(), Cenario.eventoId()));
        assertFalse(repositorio.existeConfirmadaNoEvento(Cenario.participanteId(), Cenario.outroEventoId()));
    }

    @Test
    @DisplayName("RN-06: a mesma pessoa não se inscreve duas vezes na mesma atividade")
    void detectaInscricaoRepetidaNaAtividade() {
        InscricaoRepository repositorio = repositorio();
        repositorio.guardar(confirmada(Cenario.inscricaoEmAtividade(
                Cenario.inscricaoId(), Cenario.participanteId(), Cenario.eventoId(), Cenario.atividadeId())));

        assertTrue(repositorio.existeConfirmadaNaAtividade(Cenario.participanteId(), Cenario.atividadeId()));
        assertFalse(repositorio.existeConfirmadaNaAtividade(Cenario.participanteId(), Cenario.outraAtividadeId()));
    }

    @Test
    @DisplayName("inscrição pendente não conta como repetição: só a confirmada ocupa o lugar")
    void pendenteNaoContaComoRepeticao() {
        InscricaoRepository repositorio = repositorio();
        repositorio.guardar(
                Cenario.inscricao(Cenario.inscricaoId(), Cenario.participanteId(), Cenario.eventoId()));

        assertFalse(repositorio.existeConfirmadaNoEvento(Cenario.participanteId(), Cenario.eventoId()));
    }

    @Test
    @DisplayName("a reconstrução de ControleDeVagas recebe as inscrições confirmadas da atividade")
    void listaConfirmadasDaAtividade() {
        InscricaoRepository repositorio = repositorio();
        repositorio.guardar(confirmada(Cenario.inscricaoEmAtividade(
                Cenario.inscricaoId(), Cenario.participanteId(), Cenario.eventoId(), Cenario.atividadeId())));
        repositorio.guardar(confirmada(Cenario.inscricaoEmAtividade(
                Cenario.outraInscricaoId(),
                Cenario.outroParticipanteId(),
                Cenario.eventoId(),
                Cenario.atividadeId())));

        List<Inscricao> confirmadas = repositorio.listarConfirmadasDaAtividade(Cenario.atividadeId());

        assertEquals(2, confirmadas.size());
        ControleDeVagas vagas = ControleDeVagas.limitadoA(10);
        confirmadas.forEach(inscricao -> vagas.reservar(inscricao.id()));
        assertEquals(2, vagas.reservadas());
    }

    @Test
    @DisplayName("as consultas recusam argumento nulo e devolvem lista somente leitura")
    void consultasProtegidas() {
        InscricaoRepository repositorio = repositorio();
        repositorio.guardar(confirmada(Cenario.inscricaoEmAtividade(
                Cenario.inscricaoId(), Cenario.participanteId(), Cenario.eventoId(), Cenario.atividadeId())));

        assertThrows(
                UnsupportedOperationException.class,
                () -> repositorio.listarConfirmadasDaAtividade(Cenario.atividadeId()).clear());
        assertThrows(
                ValorInvalido.class, () -> repositorio.listarConfirmadasDoParticipante(null, Cenario.eventoId()));
        assertThrows(
                ValorInvalido.class,
                () -> repositorio.listarConfirmadasDoParticipante(Cenario.participanteId(), null));
        assertThrows(ValorInvalido.class, () -> repositorio.existeConfirmadaNoEvento(null, Cenario.eventoId()));
        assertThrows(ValorInvalido.class, () -> repositorio.existeConfirmadaNaAtividade(null, Cenario.atividadeId()));
        assertThrows(ValorInvalido.class, () -> repositorio.listarConfirmadasDaAtividade(null));
    }
}
