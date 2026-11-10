package br.ueg.eventos.aplicacao.porta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.aplicacao.porta.memoria.AvaliacaoEmMemoria;
import br.ueg.eventos.dominio.avaliacao.Questionario;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Porta de avaliação — Igor (tarefa A-5, decisão E-04).
 *
 * <p><b>Por que a chave é {@code IdAtividade}.</b> O {@code Questionario} não tem
 * identificador próprio: a sua identidade é a atividade que ele avalia, e não faria sentido
 * haver dois questionários da mesma atividade — RN-14 trata a avaliação como uma por
 * atividade. Inventar um {@code IdQuestionario} criaria uma segunda fonte de verdade sobre
 * a mesma coisa.</p>
 *
 * <p><b>O que a porta guarda.</b> O {@code Questionario} inteiro, com perguntas e
 * submissões — é ele o agregado. A {@code Avaliacao} (uma submissão) é interna a ele e não
 * tem porta própria: quem a recupera é o questionário, por
 * {@code submissaoValidaDe(participante)}.</p>
 *
 * <p>Uma consulta própria: o relatório consolidado de um evento precisa dos questionários
 * das suas atividades (RF-28). O questionário não conhece o evento — conhece a atividade —
 * então a camada de aplicação traz os identificadores da programação e pede este conjunto.</p>
 */
class AvaliacaoRepositoryTest extends ContratoDeRepositorioTest<Questionario, IdAtividade> {

    private AvaliacaoRepository repositorio() {
        return new AvaliacaoEmMemoria();
    }

    @Override
    protected Repositorio<Questionario, IdAtividade> repositorioVazio() {
        return repositorio();
    }

    @Override
    protected Questionario agregadoCom(IdAtividade id) {
        return Cenario.questionario(id);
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
    protected Questionario agregadoAlterado(IdAtividade id) {
        return Cenario.questionarioChamado(id, "Avaliação revisada do minicurso");
    }

    @Override
    protected IdAtividade idDe(Questionario questionario) {
        return questionario.atividade().id();
    }

    @Override
    protected String marcaDe(Questionario questionario) {
        return questionario.titulo();
    }


    @Test
    @DisplayName("a chave vem da atividade avaliada, não de um identificador inventado")
    void chaveVemDaAtividadeAvaliada() {
        AvaliacaoRepository repositorio = repositorio();
        Questionario questionario = Cenario.questionario(Cenario.atividadeId());

        repositorio.guardar(questionario);

        assertEquals(Cenario.atividadeId(), questionario.atividade().id());
        assertTrue(repositorio.buscarPorId(Cenario.atividadeId()).isPresent());
    }

    @Test
    @DisplayName("RN-14: guardar de novo a mesma atividade substitui — não existe segundo questionário")
    void umQuestionarioPorAtividade() {
        AvaliacaoRepository repositorio = repositorio();
        repositorio.guardar(Cenario.questionario(Cenario.atividadeId()));
        Questionario substituto = Cenario.questionario(Cenario.atividadeId());

        repositorio.guardar(substituto);

        assertEquals(1, repositorio.listarTodos().size());
        assertEquals(substituto, repositorio.buscarPorId(Cenario.atividadeId()).orElseThrow());
    }

    @Test
    @DisplayName("RF-28: o relatório de um evento recupera os questionários das suas atividades")
    void listaPorAtividades() {
        AvaliacaoRepository repositorio = repositorio();
        Questionario doMinicurso = Cenario.questionario(Cenario.atividadeId());
        Questionario daPalestra = Cenario.questionario(Cenario.outraAtividadeId());
        repositorio.guardar(doMinicurso);
        repositorio.guardar(daPalestra);

        assertEquals(List.of(doMinicurso), repositorio.listarPorAtividades(Set.of(Cenario.atividadeId())));
        assertEquals(
                2,
                repositorio
                        .listarPorAtividades(Set.of(Cenario.atividadeId(), Cenario.outraAtividadeId()))
                        .size());
    }

    @Test
    @DisplayName("atividade sem questionário é ausência, não erro")
    void atividadeSemQuestionario() {
        AvaliacaoRepository repositorio = repositorio();
        repositorio.guardar(Cenario.questionario(Cenario.atividadeId()));

        assertTrue(repositorio.listarPorAtividades(Set.of(Cenario.outraAtividadeId())).isEmpty());
        assertTrue(repositorio.listarPorAtividades(Set.of()).isEmpty());
    }

    @Test
    @DisplayName("a listagem é somente leitura e recusa conjunto nulo")
    void listagemProtegida() {
        AvaliacaoRepository repositorio = repositorio();
        repositorio.guardar(Cenario.questionario(Cenario.atividadeId()));

        assertThrows(
                UnsupportedOperationException.class,
                () -> repositorio.listarPorAtividades(Set.of(Cenario.atividadeId())).clear());
        assertThrows(ValorInvalido.class, () -> repositorio.listarPorAtividades(null));
    }
}
