package br.ueg.eventos.dominio.avaliacao;

import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.inscricao.ControleDeVagas;
import br.ueg.eventos.dominio.inscricao.IdInscricao;
import br.ueg.eventos.dominio.inscricao.Inscricao;
import br.ueg.eventos.dominio.inscricao.PoliticaDeInscricao;
import br.ueg.eventos.dominio.programacao.Atividade;
import br.ueg.eventos.dominio.programacao.AtividadeAvaliavel;
import br.ueg.eventos.dominio.programacao.HorarioDaAtividade;
import br.ueg.eventos.dominio.programacao.Local;
import br.ueg.eventos.dominio.programacao.TipoDeAtividade;
import br.ueg.eventos.dominio.programacao.Trilha;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Dados e atalhos compartilhados pelos testes.
 *
 * <p>Existe para que cada teste mostre <b>o que ele está verificando</b>, e não dez
 * linhas de montagem de cenário repetidas em todo arquivo. Um teste ilegível não
 * documenta nada — e o item 8.3 pede "testes de regras que demonstrem comportamento e
 * não apenas cobertura superficial".</p>
 */
final class Cenario {

    static final IdUsuario ANA = participante("ana@aluno.ueg.br");
    static final IdUsuario BRUNO = participante("bruno@aluno.ueg.br");
    static final IdUsuario CARLA = participante("carla@aluno.ueg.br");
    static final IdUsuario VISITANTE = participante("visitante@externo.com");

    /** Meio da janela padrão. Use como "agora" na maioria dos testes. */
    static final LocalDateTime DURANTE = LocalDateTime.of(2026, 9, 15, 14, 0);

    static final LocalDateTime ABERTURA = LocalDateTime.of(2026, 9, 15, 12, 0);
    static final LocalDateTime FECHAMENTO = LocalDateTime.of(2026, 9, 15, 18, 0);

    static final LocalDateTime ANTES = LocalDateTime.of(2026, 9, 15, 11, 59);
    static final LocalDateTime DEPOIS = LocalDateTime.of(2026, 9, 15, 18, 1);

    private Cenario() {
    }

    /**
     * Deriva um {@link IdUsuario} estável a partir do e-mail que identificava o
     * participante no alvo isolado. O identificador compartilhado é um UUID, mas o
     * cenário continua legível e determinista: o mesmo e-mail gera sempre o mesmo id.
     */
    static IdUsuario participante(String email) {
        return new IdUsuario(UUID.nameUUIDFromBytes(email.getBytes(StandardCharsets.UTF_8)));
    }

    /** Texto pelo qual a identidade real aparece no relatório identificado. */
    static String textoDe(IdUsuario participante) {
        return participante.valor().toString();
    }

    static JanelaDeRespostas janelaPadrao() {
        return new JanelaDeRespostas(ABERTURA, FECHAMENTO);
    }

    /**
     * Questionário com uma única pergunta de escala obrigatória — o mínimo necessário
     * para exercitar elegibilidade e submissão sem ruído.
     */
    static Questionario comUmaPerguntaObrigatoria(AtividadeAvaliavel atividade,
                                                  PoliticaDeEdicao politicaDeEdicao) {
        Questionario questionario = new Questionario(
                "Avaliação da atividade",
                "Responda com sinceridade.",
                atividade,
                PoliticaDeIdentificacao.IDENTIFICADA,
                politicaDeEdicao,
                janelaPadrao());
        questionario.adicionarPergunta(PerguntaEscala.notaDeUmACinco("Nota geral"));
        return questionario;
    }

    /** A nota da primeira pergunta do questionário, como lista de respostas informadas. */
    static List<RespostaInformada> nota(Questionario questionario, String valor) {
        return List.of(RespostaInformada.de(questionario.perguntas().get(0), valor));
    }

    // --- Montagem da atividade real, usada pelo teste de contrato da fronteira ---

    static final IdUsuario ORGANIZADOR = participante("organizador@ueg.br");

    private static final Instant CHECK_IN = Instant.parse("2026-09-15T13:00:00Z");

    /** Atividade de verdade, do pacote de Israell, para sustentar o contrato. */
    static Atividade atividadeReal() {
        return new Atividade(
                new IdAtividade(UUID.nameUUIDFromBytes("oficina-de-objetos".getBytes(StandardCharsets.UTF_8))),
                new IdEvento(UUID.fromString("5e35228d-94c3-442b-a4ed-3b63d668de76")),
                "Oficina de Objetos",
                new TipoDeAtividade("Oficina"),
                new HorarioDaAtividade(
                        ZonedDateTime.parse("2026-09-15T10:00:00-03:00[America/Sao_Paulo]"),
                        ZonedDateTime.parse("2026-09-15T12:00:00-03:00[America/Sao_Paulo]")),
                new Local("Laboratório 1"),
                new Trilha("POO"),
                null);
    }

    private static AtividadeIntegrada atividadeComAnaInscrita() {
        Atividade atividade = atividadeReal();
        AtividadeIntegrada integrada = new AtividadeIntegrada(atividade, ControleDeVagas.limitadoA(30));
        integrada.inscrever(ANA, new Inscricao(
                new IdInscricao(UUID.nameUUIDFromBytes("inscricao-ana".getBytes(StandardCharsets.UTF_8))),
                ANA,
                atividade.eventoId(),
                atividade.id(),
                PoliticaDeInscricao.POR_ATIVIDADE,
                Instant.parse("2026-09-01T09:00:00Z")));
        return integrada;
    }

    /** Inscrição confirmada, mas ainda sem nenhuma marcação de frequência. */
    static AtividadeIntegrada atividadeComParticipanteApenasInscrito() {
        return atividadeComAnaInscrita();
    }

    /** Inscrição confirmada e check-in lido por QR Code: o caso elegível da RN-13. */
    static AtividadeIntegrada atividadeComParticipanteInscritoEPresente() {
        AtividadeIntegrada integrada = atividadeComAnaInscrita();
        integrada.registrarCheckInPorQrCode(ANA, CHECK_IN);
        return integrada;
    }

    /** Questionário mínimo ligado a uma atividade que atende ao contrato da fronteira. */
    static Questionario questionarioDa(AtividadeAvaliavel atividade) {
        return comUmaPerguntaObrigatoria(atividade, PoliticaDeEdicao.SUBSTITUI_ANTERIOR);
    }
}
