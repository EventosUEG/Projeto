package br.ueg.eventos.infraestrutura.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import br.ueg.eventos.aplicacao.casodeuso.GerenciarAvaliacao;
import br.ueg.eventos.aplicacao.casodeuso.SessaoDeUsuario;
import br.ueg.eventos.aplicacao.porta.Cenario;
import br.ueg.eventos.aplicacao.porta.Relogio;
import br.ueg.eventos.dominio.avaliacao.EscalaNumerica;
import br.ueg.eventos.dominio.avaliacao.JanelaDeRespostas;
import br.ueg.eventos.dominio.avaliacao.Pergunta;
import br.ueg.eventos.dominio.avaliacao.PerguntaEscala;
import br.ueg.eventos.dominio.avaliacao.PerguntaTexto;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeEdicao;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeIdentificacao;
import br.ueg.eventos.dominio.avaliacao.SituacaoDaAvaliacao;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.frequencia.ChaveDeFrequencia;
import br.ueg.eventos.dominio.inscricao.ControleDeVagas;
import br.ueg.eventos.dominio.frequencia.HistoricoDeFrequencia;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.NomeDePessoa;
import br.ueg.eventos.dominio.usuario.Perfil;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * RF-26 e RF-27 pelo caminho de producao: caso de uso real sobre adaptadores JDBC reais.
 *
 * <h2>Por que este arquivo existe, e por que nao bastava o ApiTest</h2>
 *
 * <p>{@code ApiTest} monta a API com os adaptadores em memoria, e eles devolvem <b>a mesma
 * instancia</b> a cada leitura. O JDBC devolve uma instancia nova, reconstituida do banco. Essa
 * diferenca e invisivel em quase tudo, e decisiva aqui: {@code Pergunta} compara por
 * <b>identidade</b>, de proposito e com razao registrada no proprio javadoc da classe.</p>
 *
 * <p>O efeito e que um fluxo de resposta que carregue o questionario duas vezes funciona em
 * memoria e falha em producao, com a mensagem "a pergunta nao pertence ao questionario". E o
 * mesmo tipo de defeito que o teste de contrato dos repositorios ja tinha exposto uma vez: o
 * dublê em memoria era generoso demais para flagra-lo.</p>
 */
class CasoDeUsoDeAvaliacaoJdbcTest {

    private GerenciarAvaliacao avaliacao;
    private SessaoDeUsuario participante;
    private IdAtividade atividadeId;

    @BeforeEach
    void prepararBanco() {
        assumeTrue(BancoDeTeste.disponivel(), BancoDeTeste::motivoDaAusencia);
        BancoDeTeste.limpar();

        UsuarioJdbc usuarios = new UsuarioJdbc(BancoDeTeste.fonte());
        usuarios.guardar(Perfil.ORGANIZADOR.criar(
                Cenario.organizadorId(), new NomeDePessoa("Carlos Ferreira"), new Email("carlos@ueg.br")));
        var pessoa = Cenario.participante(Cenario.participanteId(), Cenario.email());
        usuarios.guardar(pessoa);

        new EventoJdbc(BancoDeTeste.fonte())
                .guardar(Cenario.eventoPublicado(Cenario.eventoId(), Cenario.organizadorId()));
        new AtividadeJdbc(BancoDeTeste.fonte())
                .guardar(Cenario.atividade(Cenario.atividadeId(), Cenario.eventoId()));

        atividadeId = Cenario.atividadeId();

        // Inscricao confirmada e presenca validada: sao as duas condicoes de RF-26.
        var inscricao = Cenario.inscricaoEmAtividade(
                Cenario.inscricaoId(), Cenario.participanteId(), Cenario.eventoId(), atividadeId);
        inscricao.confirmar(ControleDeVagas.ilimitado());
        new InscricaoJdbc(BancoDeTeste.fonte()).guardar(inscricao);

        var chave = new ChaveDeFrequencia(Cenario.participanteId(), atividadeId);
        new HistoricoDeFrequenciaJdbc(BancoDeTeste.fonte())
                .guardar(Cenario.historicoComCheckIn(chave));

        avaliacao = new GerenciarAvaliacao(
                new AvaliacaoJdbc(BancoDeTeste.fonte()),
                new AtividadeJdbc(BancoDeTeste.fonte()),
                new InscricaoJdbc(BancoDeTeste.fonte()),
                new HistoricoDeFrequenciaJdbc(BancoDeTeste.fonte()),
                (Relogio) () -> Instant.parse("2026-10-20T15:00:00Z"));

        participante = new SessaoDeUsuario(pessoa);

        avaliacao.criarQuestionario(
                new SessaoDeUsuario(Perfil.ORGANIZADOR.criar(
                        Cenario.organizadorId(),
                        new NomeDePessoa("Carlos Ferreira"),
                        new Email("carlos@ueg.br"))),
                atividadeId,
                "Avaliacao do minicurso",
                "Responda pensando na atividade.",
                PoliticaDeIdentificacao.ANONIMA,
                PoliticaDeEdicao.SUBSTITUI_ANTERIOR,
                new JanelaDeRespostas(
                        LocalDateTime.parse("2026-10-20T11:00:00"),
                        LocalDateTime.parse("2026-10-27T23:59:00")),
                List.of(
                        new PerguntaEscala("Como voce avalia a atividade?", true, new EscalaNumerica(1, 5)),
                        new PerguntaTexto("O que melhoraria?", false, 500)));
    }

    @Test
    @DisplayName("RF-26 e RF-27: responder funciona quando as perguntas vem de outra leitura")
    void responderAposConsultar() {
        // Exatamente o que a tela faz: primeiro mostra o questionario, depois envia as respostas.
        List<Pergunta> mostradas = avaliacao.consultar(atividadeId).perguntas();

        var submetida = avaliacao.responder(
                participante, atividadeId, List.of("5", "Mais exercicios praticos."));

        assertEquals(SituacaoDaAvaliacao.VALIDA, submetida.situacao());
        assertEquals(2, mostradas.size(), "a tela exibiu as duas perguntas");
        assertEquals(
                1,
                avaliacao.consolidar(organizador(), atividadeId).totalDeSubmissoesValidas(),
                "a submissao tem de chegar ao consolidado (RF-28)");
    }

    @Test
    @DisplayName("RF-28: o consolidado nomeia a ATIVIDADE, não o questionário")
    void consolidadoNomeiaAAtividade() {
        var consolidado = avaliacao.consolidar(organizador(), atividadeId);

        assertEquals("Avaliacao do minicurso", consolidado.tituloDoQuestionario());
        assertEquals(
                "Arquitetura hexagonal na prática",
                consolidado.tituloDaAtividade(),
                "sem isto, o relatório do evento inteiro rotula tudo com o nome do questionário "
                        + "e duas atividades ficam indistinguíveis");
    }

    private SessaoDeUsuario organizador() {
        return new SessaoDeUsuario(Perfil.ORGANIZADOR.criar(
                Cenario.organizadorId(), new NomeDePessoa("Carlos Ferreira"), new Email("carlos@ueg.br")));
    }
}
