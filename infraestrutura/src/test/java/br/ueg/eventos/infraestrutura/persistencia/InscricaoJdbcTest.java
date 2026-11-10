package br.ueg.eventos.infraestrutura.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import br.ueg.eventos.aplicacao.porta.Cenario;
import br.ueg.eventos.aplicacao.porta.ContratoDeRepositorioTest;
import br.ueg.eventos.aplicacao.porta.InscricaoRepository;
import br.ueg.eventos.aplicacao.porta.Repositorio;
import br.ueg.eventos.dominio.inscricao.ControleDeVagas;
import br.ueg.eventos.dominio.inscricao.IdInscricao;
import br.ueg.eventos.dominio.inscricao.Inscricao;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.NomeDePessoa;
import br.ueg.eventos.dominio.usuario.Perfil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tarefa B-3t — adaptador JDBC de inscrição (Rebeca). */
class InscricaoJdbcTest extends ContratoDeRepositorioTest<Inscricao, IdInscricao> {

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
        new AtividadeJdbc(BancoDeTeste.fonte())
                .guardar(Cenario.atividade(Cenario.atividadeId(), Cenario.eventoId()));
    }

    private InscricaoRepository repositorio() {
        return new InscricaoJdbc(BancoDeTeste.fonte());
    }

    private static Inscricao confirmada(Inscricao inscricao) {
        inscricao.confirmar(ControleDeVagas.ilimitado());
        return inscricao;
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

    @Override
    protected IdInscricao primeiroId() {
        return Cenario.inscricaoId();
    }

    @Override
    protected IdInscricao segundoId() {
        return Cenario.outraInscricaoId();
    }

    @Test
    @DisplayName("RF-17 / RN-08: a agenda vê as confirmadas, não as pendentes")
    void agendaSoVeConfirmadas() {
        InscricaoRepository repositorio = repositorio();
        repositorio.guardar(confirmada(Cenario.inscricaoEmAtividade(
                Cenario.inscricaoId(), Cenario.participanteId(), Cenario.eventoId(), Cenario.atividadeId())));
        repositorio.guardar(
                Cenario.inscricao(Cenario.outraInscricaoId(), Cenario.participanteId(), Cenario.eventoId()));

        assertEquals(
                1,
                repositorio
                        .listarConfirmadasDoParticipante(Cenario.participanteId(), Cenario.eventoId())
                        .size());
    }

    @Test
    @DisplayName("RF-29: o relatório vê TODAS as situações, e é a única consulta que vê")
    void relatorioVeTodasAsSituacoes() {
        InscricaoRepository repositorio = repositorio();

        // Uma confirmada em atividade, uma pendente so no evento.
        repositorio.guardar(confirmada(Cenario.inscricaoEmAtividade(
                Cenario.inscricaoId(), Cenario.participanteId(), Cenario.eventoId(), Cenario.atividadeId())));
        repositorio.guardar(Cenario.inscricao(
                Cenario.outraInscricaoId(), Cenario.outroParticipanteId(), Cenario.eventoId()));

        assertEquals(
                2,
                repositorio.listarDoEvento(Cenario.eventoId()).size(),
                "sem filtro de situação: a coluna 'situação' de RF-29 só diz algo se houver "
                        + "mais de um valor possível, e RN-12 pede a rastreabilidade do cancelamento");

        assertEquals(
                1,
                repositorio.listarConfirmadasDaAtividade(Cenario.atividadeId()).size(),
                "as consultas que servem à DECISÃO continuam filtrando — vaga não é ocupada "
                        + "por inscrição pendente");
    }

    @Test
    @DisplayName("RF-29: o relatório de um evento não enxerga inscrição de outro")
    void relatorioNaoVazaEntreEventos() {
        InscricaoRepository repositorio = repositorio();
        repositorio.guardar(confirmada(Cenario.inscricaoEmAtividade(
                Cenario.inscricaoId(), Cenario.participanteId(), Cenario.eventoId(), Cenario.atividadeId())));

        assertTrue(repositorio.listarDoEvento(Cenario.outroEventoId()).isEmpty());
    }

    @Test
    @DisplayName("RN-05 e RN-06: repetição é detectada pela consulta, contra o banco")
    void repeticaoEhDetectada() {
        InscricaoRepository repositorio = repositorio();
        repositorio.guardar(confirmada(Cenario.inscricaoEmAtividade(
                Cenario.inscricaoId(), Cenario.participanteId(), Cenario.eventoId(), Cenario.atividadeId())));

        assertTrue(repositorio.existeConfirmadaNoEvento(Cenario.participanteId(), Cenario.eventoId()));
        assertTrue(repositorio.existeConfirmadaNaAtividade(Cenario.participanteId(), Cenario.atividadeId()));
        assertFalse(repositorio.existeConfirmadaNoEvento(Cenario.outroParticipanteId(), Cenario.eventoId()));
    }

    @Test
    @DisplayName("RN-05: o índice do banco fecha a janela entre a consulta e a gravação")
    void oBancoRecusaASegundaConfirmada() {
        InscricaoRepository repositorio = repositorio();
        repositorio.guardar(confirmada(
                Cenario.inscricao(Cenario.inscricaoId(), Cenario.participanteId(), Cenario.eventoId())));

        Inscricao duplicada = confirmada(
                Cenario.inscricao(Cenario.outraInscricaoId(), Cenario.participanteId(), Cenario.eventoId()));

        assertThrows(
                ErroDePersistencia.class,
                () -> repositorio.guardar(duplicada),
                "o uq_inscricao_confirmada existe justamente para o caso em que duas requisições passam "
                        + "pela verificação ao mesmo tempo");
    }

    @Test
    @DisplayName("cancelar e inscrever de novo funciona — a unicidade vale só para CONFIRMADA")
    void reinscricaoDepoisDeCancelar() {
        InscricaoRepository repositorio = repositorio();
        Inscricao primeira = confirmada(
                Cenario.inscricao(Cenario.inscricaoId(), Cenario.participanteId(), Cenario.eventoId()));
        primeira.cancelar(
                Cenario.agora(),
                new br.ueg.eventos.dominio.inscricao.PrazoDeCancelamento(
                        Cenario.agora().plusSeconds(3600)),
                ControleDeVagas.ilimitado());
        repositorio.guardar(primeira);

        repositorio.guardar(confirmada(
                Cenario.inscricao(Cenario.outraInscricaoId(), Cenario.participanteId(), Cenario.eventoId())));

        assertEquals(2, repositorio.listarTodos().size());
    }

    @Test
    @DisplayName("a inscrição só de evento volta com atividade vazia — PoliticaDeInscricao preservada")
    void inscricaoSomenteEvento() {
        InscricaoRepository repositorio = repositorio();
        repositorio.guardar(
                Cenario.inscricao(Cenario.inscricaoId(), Cenario.participanteId(), Cenario.eventoId()));

        Inscricao recuperada = repositorio.buscarPorId(Cenario.inscricaoId()).orElseThrow();

        assertTrue(recuperada.atividadeId().isEmpty());
        assertEquals(
                br.ueg.eventos.dominio.inscricao.PoliticaDeInscricao.SOMENTE_EVENTO, recuperada.politica());
        assertEquals(Cenario.agora(), recuperada.momento());
    }

    @Test
    @DisplayName("o ControleDeVagas é reconstruído a partir das confirmadas da atividade")
    void reconstroiControleDeVagas() {
        InscricaoRepository repositorio = repositorio();
        repositorio.guardar(confirmada(Cenario.inscricaoEmAtividade(
                Cenario.inscricaoId(), Cenario.participanteId(), Cenario.eventoId(), Cenario.atividadeId())));
        repositorio.guardar(confirmada(Cenario.inscricaoEmAtividade(
                Cenario.outraInscricaoId(),
                Cenario.outroParticipanteId(),
                Cenario.eventoId(),
                Cenario.atividadeId())));

        ControleDeVagas vagas = ControleDeVagas.limitadoA(3);
        repositorio.listarConfirmadasDaAtividade(Cenario.atividadeId())
                .forEach(inscricao -> vagas.reservar(inscricao.id()));

        assertEquals(2, vagas.reservadas());
        assertEquals(1, vagas.disponiveis());
    }
}
