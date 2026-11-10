package br.ueg.eventos.infraestrutura.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import br.ueg.eventos.aplicacao.porta.AtividadeRepository;
import br.ueg.eventos.aplicacao.porta.Cenario;
import br.ueg.eventos.aplicacao.porta.ContratoDeRepositorioTest;
import br.ueg.eventos.aplicacao.porta.Repositorio;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.programacao.Atividade;
import br.ueg.eventos.dominio.programacao.PapelNaAtividade;
import br.ueg.eventos.dominio.programacao.VinculoDePessoa;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.NomeDePessoa;
import br.ueg.eventos.dominio.usuario.Perfil;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tarefa B-2t — adaptador JDBC de atividade e programação (Israell). */
class AtividadeJdbcTest extends ContratoDeRepositorioTest<Atividade, IdAtividade> {

    @BeforeEach
    void prepararBanco() {
        assumeTrue(BancoDeTeste.disponivel(), BancoDeTeste::motivoDaAusencia);
        BancoDeTeste.limpar();
        new UsuarioJdbc(BancoDeTeste.fonte())
                .guardar(Perfil.ORGANIZADOR.criar(
                        Cenario.organizadorId(),
                        new NomeDePessoa("Carlos Ferreira"),
                        new Email("carlos.ferreira@ueg.br")));
        EventoJdbc eventos = new EventoJdbc(BancoDeTeste.fonte());
        eventos.guardar(Cenario.evento(Cenario.eventoId(), Cenario.organizadorId()));
        eventos.guardar(Cenario.evento(Cenario.outroEventoId(), Cenario.organizadorId()));
    }

    private AtividadeRepository repositorio() {
        return new AtividadeJdbc(BancoDeTeste.fonte());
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

    @Override
    protected IdAtividade primeiroId() {
        return Cenario.atividadeId();
    }

    @Override
    protected IdAtividade segundoId() {
        return Cenario.outraAtividadeId();
    }

    @Test
    @DisplayName("RF-11: a programação de um evento traz só as atividades daquele evento")
    void listaDoEvento() {
        AtividadeRepository repositorio = repositorio();
        repositorio.guardar(Cenario.atividade(Cenario.atividadeId(), Cenario.eventoId()));
        repositorio.guardar(Cenario.atividade(Cenario.outraAtividadeId(), Cenario.outroEventoId()));

        assertEquals(1, repositorio.listarDoEvento(Cenario.eventoId()).size());
        assertEquals(1, repositorio.listarDoEvento(Cenario.outroEventoId()).size());
    }

    @Test
    @DisplayName("E-03: a busca por conjunto de identificadores traz o que existe e ignora o resto")
    void listaPorIds() {
        AtividadeRepository repositorio = repositorio();
        repositorio.guardar(Cenario.atividade(Cenario.atividadeId(), Cenario.eventoId()));

        assertEquals(1, repositorio.listarPorIds(Set.of(Cenario.atividadeId())).size());
        assertTrue(repositorio.listarPorIds(Set.of(Cenario.outraAtividadeId())).isEmpty());
        assertTrue(repositorio.listarPorIds(Set.of()).isEmpty());
    }

    @Test
    @DisplayName("RF-08: os vínculos de pessoa vão e voltam, e regravar não duplica")
    void vinculosSobrevivemAoIdaEVolta() {
        AtividadeRepository repositorio = repositorio();
        Atividade atividade = Cenario.atividade(Cenario.atividadeId(), Cenario.eventoId());
        atividade.vincular(new VinculoDePessoa(Cenario.organizadorId(), PapelNaAtividade.PALESTRANTE));
        atividade.vincular(new VinculoDePessoa(Cenario.organizadorId(), PapelNaAtividade.RESPONSAVEL));

        repositorio.guardar(atividade);
        repositorio.guardar(atividade);

        Atividade recuperada = repositorio.buscarPorId(Cenario.atividadeId()).orElseThrow();
        assertEquals(2, recuperada.vinculos().size(), "regravar não pode duplicar vínculo");
    }

    @Test
    @DisplayName("RF-06: a categoria opcional continua opcional depois do banco")
    void classificacoesSobrevivem() {
        AtividadeRepository repositorio = repositorio();
        Atividade original = Cenario.atividade(Cenario.atividadeId(), Cenario.eventoId());
        repositorio.guardar(original);

        Atividade recuperada = repositorio.buscarPorId(Cenario.atividadeId()).orElseThrow();

        assertEquals(original.trilha(), recuperada.trilha());
        assertEquals(original.local(), recuperada.local());
        assertEquals(original.tipo(), recuperada.tipo());
        assertEquals(original.categoria(), recuperada.categoria());
        assertEquals(original.horario(), recuperada.horario());
    }

    @Test
    @DisplayName("RF-07: duas atividades relidas continuam sabendo se conflitam")
    void conflitoContinuaDetectavelDepoisDoBanco() {
        AtividadeRepository repositorio = repositorio();
        repositorio.guardar(Cenario.atividade(Cenario.atividadeId(), Cenario.eventoId()));
        repositorio.guardar(
                Cenario.atividadeChamada(Cenario.outraAtividadeId(), Cenario.eventoId(), "Mesma sala, mesma hora"));

        var atividades = repositorio.listarDoEvento(Cenario.eventoId());

        assertTrue(
                atividades.get(0).conflitaCom(atividades.get(1)),
                "mesmo local e horário sobreposto: o conflito é do domínio e não se perde no banco");
    }
}
