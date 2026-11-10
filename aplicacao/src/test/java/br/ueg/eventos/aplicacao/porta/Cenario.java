package br.ueg.eventos.aplicacao.porta;

import br.ueg.eventos.dominio.avaliacao.JanelaDeRespostas;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeEdicao;
import br.ueg.eventos.dominio.avaliacao.PoliticaDeIdentificacao;
import br.ueg.eventos.dominio.avaliacao.Questionario;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.evento.Evento;
import br.ueg.eventos.dominio.evento.TituloDoEvento;
import br.ueg.eventos.dominio.evento.ModalidadeDoEvento;
import br.ueg.eventos.dominio.evento.LocalDoEvento;
import br.ueg.eventos.dominio.evento.OperadorDoEvento;
import br.ueg.eventos.dominio.evento.DescricaoDoEvento;
import br.ueg.eventos.dominio.evento.PeriodoDoEvento;
import br.ueg.eventos.dominio.frequencia.AutorizacaoDeFrequencia;
import br.ueg.eventos.dominio.frequencia.ChaveDeFrequencia;
import br.ueg.eventos.dominio.frequencia.HistoricoDeFrequencia;
import br.ueg.eventos.dominio.frequencia.RegistroDeFrequencia;
import br.ueg.eventos.dominio.frequencia.TipoDeMarcacao;
import br.ueg.eventos.dominio.inscricao.IdInscricao;
import br.ueg.eventos.dominio.inscricao.Inscricao;
import br.ueg.eventos.dominio.inscricao.PoliticaDeInscricao;
import br.ueg.eventos.dominio.programacao.Atividade;
import br.ueg.eventos.dominio.programacao.AtividadeAvaliavel;
import br.ueg.eventos.dominio.programacao.Categoria;
import br.ueg.eventos.dominio.programacao.HorarioDaAtividade;
import br.ueg.eventos.dominio.programacao.Local;
import br.ueg.eventos.dominio.programacao.TipoDeAtividade;
import br.ueg.eventos.dominio.programacao.Trilha;
import br.ueg.eventos.dominio.usuario.Credencial;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.NomeDePessoa;
import br.ueg.eventos.dominio.usuario.Participante;
import br.ueg.eventos.dominio.usuario.SenhaProtegida;
import br.ueg.eventos.dominio.usuario.Usuario;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.UUID;

/**
 * Agregados de verdade para os testes de contrato das portas.
 *
 * <p>Nenhum dublê de agregado aqui: as portas guardam {@link Usuario}, {@link Evento},
 * {@link Atividade}, {@link Inscricao}, {@link HistoricoDeFrequencia} e
 * {@link Questionario} reais, construídos pelos construtores do domínio. Se uma
 * invariante do domínio mudar, estes testes sentem.</p>
 */
public final class Cenario {

    private Cenario() {
    }

    // ---------------------------------------------------------------- usuário

    public static IdUsuario participanteId() {
        return new IdUsuario(UUID.fromString("2c6f6a3a-5f0b-4b7d-9a1e-77f4c2c5a111"));
    }

    public static IdUsuario outroParticipanteId() {
        return new IdUsuario(UUID.fromString("3d7f7b4b-6a1c-4c8e-8b2f-88e5d3d6b222"));
    }

    public static IdUsuario organizadorId() {
        return new IdUsuario(UUID.fromString("69ad37f0-cf7f-4ca5-a5f5-2e2b81e0f7c4"));
    }

    public static Email email() {
        return new Email("ana.souza@ueg.br");
    }

    public static Email outroEmail() {
        return new Email("bruno.lima@ueg.br");
    }

    public static SenhaProtegida senhaProtegida() {
        return new SenhaProtegida(
                "PBKDF2WithHmacSHA256", "210000:c2FsMTIzNDU2Nzg:3lJ2xQdKf8mZqR7vN1bE9cH0pY6u");
    }

    public static Credencial credencial(IdUsuario usuarioId) {
        return new Credencial(usuarioId, senhaProtegida(), agora());
    }

    /** Credencial da mesma pessoa com outra senha protegida — a troca de senha. */
    public static Credencial credencialAlterada(IdUsuario usuarioId) {
        return new Credencial(
                usuarioId,
                new SenhaProtegida("PBKDF2WithHmacSHA256", "210000:bm92b3NhbA:9nX4oM1kM6bV3xQ7wR2cF5hJ"),
                agora());
    }

    public static Usuario participante(IdUsuario id, Email email) {
        return new Participante(id, new NomeDePessoa("Ana Souza"), email);
    }

    // ----------------------------------------------------------------- evento

    public static IdEvento eventoId() {
        return new IdEvento(UUID.fromString("5e35228d-94c3-442b-a4ed-3b63d668de76"));
    }

    public static IdEvento outroEventoId() {
        return new IdEvento(UUID.fromString("a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d"));
    }

    public static PeriodoDoEvento periodo() {
        return new PeriodoDoEvento(
                ZonedDateTime.parse("2026-10-20T09:00:00-03:00[America/Sao_Paulo]"),
                ZonedDateTime.parse("2026-10-20T17:00:00-03:00[America/Sao_Paulo]"));
    }

    public static Evento evento(IdEvento id, IdUsuario organizadorId) {
        return new Evento(
                id,
                organizadorId,
                new TituloDoEvento("Semana de Sistemas de Informação"),
                new DescricaoDoEvento("Minicursos, palestras e mesas da graduação."),
                periodo(),
                ModalidadeDoEvento.PRESENCIAL,
                new LocalDoEvento("Campus Central"));
    }

    public static Evento eventoPublicado(IdEvento id, IdUsuario organizadorId) {
        Evento evento = evento(id, organizadorId);
        evento.publicar(OperadorDoEvento.dono(organizadorId));
        return evento;
    }

    // -------------------------------------------------------------- atividade

    public static IdAtividade atividadeId() {
        return new IdAtividade(UUID.fromString("9b1d4d1e-4d59-4a4a-9d63-1a51c2b9f0aa"));
    }

    public static IdAtividade outraAtividadeId() {
        return new IdAtividade(UUID.fromString("7c2e5f10-3b48-4f91-8d6a-0c9b1e4a7d33"));
    }

    public static Atividade atividade(IdAtividade id, IdEvento eventoId) {
        return atividadeChamada(id, eventoId, "Arquitetura hexagonal na prática");
    }

    /** Mesma atividade com outro título — o traço observável que o contrato compara. */
    public static Atividade atividadeChamada(IdAtividade id, IdEvento eventoId, String titulo) {
        return new Atividade(
                id,
                eventoId,
                titulo,
                new TipoDeAtividade("Minicurso"),
                new HorarioDaAtividade(
                        ZonedDateTime.parse("2026-10-20T09:00:00-03:00[America/Sao_Paulo]"),
                        ZonedDateTime.parse("2026-10-20T11:00:00-03:00[America/Sao_Paulo]")),
                new Local("Laboratório 3"),
                new Trilha("Engenharia de Software"),
                new Categoria("Intermediário"));
    }

    // --------------------------------------------------------------- inscrição

    public static IdInscricao inscricaoId() {
        return new IdInscricao(UUID.fromString("c0ffee00-1111-4222-8333-444455556666"));
    }

    public static IdInscricao outraInscricaoId() {
        return new IdInscricao(UUID.fromString("d0d0caca-7777-4888-8999-aaaabbbbcccc"));
    }

    public static Instant agora() {
        return Instant.parse("2026-09-12T12:00:00Z");
    }

    public static Inscricao inscricao(IdInscricao id, IdUsuario participanteId, IdEvento eventoId) {
        return new Inscricao(id, participanteId, eventoId, null, PoliticaDeInscricao.SOMENTE_EVENTO, agora());
    }

    public static Inscricao inscricaoEmAtividade(
            IdInscricao id, IdUsuario participanteId, IdEvento eventoId, IdAtividade atividadeId) {
        return new Inscricao(
                id, participanteId, eventoId, atividadeId, PoliticaDeInscricao.POR_ATIVIDADE, agora());
    }

    // -------------------------------------------------------------- frequência

    public static AutorizacaoDeFrequencia autorizacaoDoOrganizador() {
        return responsavelId -> organizadorId().equals(responsavelId);
    }

    public static ChaveDeFrequencia chaveDeFrequencia() {
        return new ChaveDeFrequencia(participanteId(), atividadeId());
    }

    public static HistoricoDeFrequencia historico(ChaveDeFrequencia chave) {
        return new HistoricoDeFrequencia(chave);
    }

    /** O mesmo histórico com uma marcação dentro: é o que distingue as duas versões. */
    public static HistoricoDeFrequencia historicoComCheckIn(ChaveDeFrequencia chave) {
        HistoricoDeFrequencia historico = historico(chave);
        historico.registrar(RegistroDeFrequencia.porQrCode(
                chave.participanteId(), chave.atividadeId(), agora(), TipoDeMarcacao.CHECK_IN));
        return historico;
    }

    // --------------------------------------------------------------- avaliação

    public static Questionario questionario(IdAtividade atividadeId) {
        return questionarioChamado(atividadeId, "Avaliação do minicurso");
    }

    /** Mesmo questionário com outro título — o traço observável que o contrato compara. */
    public static Questionario questionarioChamado(IdAtividade atividadeId, String titulo) {
        return new Questionario(
                titulo,
                "Responda pensando na atividade que acabou de assistir.",
                new AtividadeSomenteIdentificada(atividadeId),
                PoliticaDeIdentificacao.ANONIMA,
                PoliticaDeEdicao.BLOQUEIA_NOVA_TENTATIVA,
                new JanelaDeRespostas(
                        LocalDateTime.parse("2026-10-20T11:00:00"),
                        LocalDateTime.parse("2026-10-21T23:59:00")));
    }

    /**
     * A parte de {@link AtividadeAvaliavel} de que a porta de avaliação depende é só a
     * identidade: é por ela que o questionário é guardado e recuperado. Elegibilidade não
     * é assunto de repositório, então aqui ela é recusada por padrão.
     */
    private record AtividadeSomenteIdentificada(IdAtividade id) implements AtividadeAvaliavel {

        @Override
        public String titulo() {
            return "Arquitetura hexagonal na prática";
        }

        @Override
        public boolean estaInscrito(IdUsuario participanteId) {
            return false;
        }

        @Override
        public boolean temPresencaValidada(IdUsuario participanteId) {
            return false;
        }
    }
}
