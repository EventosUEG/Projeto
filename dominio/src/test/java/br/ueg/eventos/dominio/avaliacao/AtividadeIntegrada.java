package br.ueg.eventos.dominio.avaliacao;

import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.frequencia.AutorizacaoDeFrequencia;
import br.ueg.eventos.dominio.frequencia.ChaveDeFrequencia;
import br.ueg.eventos.dominio.frequencia.CheckInUnico;
import br.ueg.eventos.dominio.frequencia.HistoricoDeFrequencia;
import br.ueg.eventos.dominio.frequencia.PoliticaDeFrequencia;
import br.ueg.eventos.dominio.frequencia.RegistroDeFrequencia;
import br.ueg.eventos.dominio.frequencia.SituacaoDePresenca;
import br.ueg.eventos.dominio.frequencia.TipoDeMarcacao;
import br.ueg.eventos.dominio.inscricao.ControleDeVagas;
import br.ueg.eventos.dominio.inscricao.Inscricao;
import br.ueg.eventos.dominio.inscricao.PrazoDeCancelamento;
import br.ueg.eventos.dominio.programacao.Atividade;
import br.ueg.eventos.dominio.programacao.AtividadeAvaliavel;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Implementação de {@link AtividadeAvaliavel} montada com os domínios reais dos outros
 * integrantes: a {@link Atividade} de Israell responde identificador e título, a
 * {@link Inscricao} de Rebeca responde "está inscrito" e o {@link HistoricoDeFrequencia}
 * de Rebeca, combinado com a {@link PoliticaDeFrequencia} da atividade, responde "tem
 * presença validada".
 *
 * <p>Diferente do {@code AtividadeFake}, aqui nenhuma resposta é configurada
 * diretamente: cada uma é a conclusão de uma regra que vive no pacote de quem é dono
 * dela. É por isso que este é o teste de contrato, e não mais um dublê.</p>
 *
 * <p>Na camada de aplicação este papel será desempenhado por um adaptador de produção
 * equivalente; enquanto essa camada não existe, o contrato é exercitado aqui.</p>
 */
final class AtividadeIntegrada implements AtividadeAvaliavel {

    private final Atividade atividade;
    private final PoliticaDeFrequencia politicaDeFrequencia;
    private final ControleDeVagas vagas;
    private final Map<IdUsuario, Inscricao> inscricoes = new HashMap<>();
    private final Map<IdUsuario, HistoricoDeFrequencia> frequencias = new HashMap<>();

    AtividadeIntegrada(Atividade atividade, ControleDeVagas vagas) {
        this.atividade = atividade;
        this.vagas = vagas;
        this.politicaDeFrequencia = new CheckInUnico();
    }

    void inscrever(IdUsuario participanteId, Inscricao inscricao) {
        inscricao.confirmar(vagas);
        inscricoes.put(participanteId, inscricao);
        frequencias.put(
                participanteId,
                new HistoricoDeFrequencia(new ChaveDeFrequencia(participanteId, atividade.id())));
    }

    void registrarCheckInPorQrCode(IdUsuario participanteId, Instant instante) {
        historicoDe(participanteId).registrar(RegistroDeFrequencia.porQrCode(
                participanteId, atividade.id(), instante, TipoDeMarcacao.CHECK_IN));
    }

    void validarPresencaManualmenteDe(IdUsuario participanteId) {
        historicoDe(participanteId).corrigir(RegistroDeFrequencia.manual(
                participanteId,
                atividade.id(),
                Instant.parse("2026-09-15T17:00:00Z"),
                TipoDeMarcacao.CHECK_IN,
                Cenario.ORGANIZADOR,
                "Presença confirmada na lista de sala"), autorizacao());
    }

    void cancelarInscricaoDe(IdUsuario participanteId) {
        inscricoes.get(participanteId).cancelar(
                Instant.parse("2026-09-15T10:00:00Z"),
                new PrazoDeCancelamento(Instant.parse("2026-09-15T23:59:59Z")),
                vagas);
    }

    @Override
    public IdAtividade id() {
        return atividade.id();
    }

    @Override
    public String titulo() {
        return atividade.titulo();
    }

    /** RF-26 / RN-13: só inscrição confirmada conta, e a decisão é do domínio de Rebeca. */
    @Override
    public boolean estaInscrito(IdUsuario participanteId) {
        Inscricao inscricao = inscricoes.get(participanteId);
        return inscricao != null && inscricao.estaConfirmada();
    }

    /** RF-26 / RN-13: o veredito vem do cálculo de presença, não de um campo booleano. */
    @Override
    public boolean temPresencaValidada(IdUsuario participanteId) {
        HistoricoDeFrequencia historico = frequencias.get(participanteId);
        return historico != null
                && historico.calcularSituacao(politicaDeFrequencia) == SituacaoDePresenca.PRESENTE;
    }

    private HistoricoDeFrequencia historicoDe(IdUsuario participanteId) {
        HistoricoDeFrequencia historico = frequencias.get(participanteId);
        if (historico == null) {
            throw new IllegalStateException("O participante precisa estar inscrito antes da frequência.");
        }
        return historico;
    }

    private static AutorizacaoDeFrequencia autorizacao() {
        return responsavelId -> Cenario.ORGANIZADOR.equals(responsavelId);
    }
}
