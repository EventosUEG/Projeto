package br.ueg.eventos.aplicacao.porta.memoria;

import static br.ueg.eventos.aplicacao.porta.Argumento.exigir;

import br.ueg.eventos.aplicacao.porta.InscricaoRepository;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.inscricao.IdInscricao;
import br.ueg.eventos.dominio.inscricao.Inscricao;
import java.util.List;

/**
 * {@link InscricaoRepository} em memória — tarefa A-6.
 *
 * <p>Todas as quatro consultas filtram por {@code Inscricao.estaConfirmada()}. A pendente e a
 * cancelada continuam guardadas — RN-12 e a rastreabilidade dependem disso —, mas não contam
 * para agenda, para repetição nem para vaga ocupada.</p>
 *
 * <p>A inscrição só de evento tem {@code atividadeId()} vazio, e por isso nunca aparece na
 * consulta por atividade. É consequência de {@code PoliticaDeInscricao.SOMENTE_EVENTO}, não de
 * um caso especial escrito aqui.</p>
 */
public final class InscricaoEmMemoria extends RepositorioEmMemoria<Inscricao, IdInscricao>
        implements InscricaoRepository {

    public InscricaoEmMemoria() {
        super("inscrição", Inscricao::id);
    }

    @Override
    public List<Inscricao> listarConfirmadasDoParticipante(IdUsuario participanteId, IdEvento eventoId) {
        exigir(participanteId, "A agenda exige o participante.");
        exigir(eventoId, "A agenda exige o evento.");
        return filtrar(inscricao -> inscricao.estaConfirmada()
                && participanteId.equals(inscricao.participanteId())
                && eventoId.equals(inscricao.eventoId()));
    }

    @Override
    public boolean existeConfirmadaNoEvento(IdUsuario participanteId, IdEvento eventoId) {
        return !listarConfirmadasDoParticipante(participanteId, eventoId).isEmpty();
    }

    @Override
    public boolean existeConfirmadaNaAtividade(IdUsuario participanteId, IdAtividade atividadeId) {
        exigir(participanteId, "A verificação de inscrição repetida exige o participante.");
        exigir(atividadeId, "A verificação de inscrição repetida exige a atividade.");
        return !filtrar(inscricao -> inscricao.estaConfirmada()
                        && participanteId.equals(inscricao.participanteId())
                        && inscricao.atividadeId().filter(atividadeId::equals).isPresent())
                .isEmpty();
    }

    @Override
    public List<Inscricao> listarDoEvento(IdEvento eventoId) {
        // Sem filtro de situacao, de proposito: e a porta do relatorio (RF-29).
        return listarTodos().stream()
                .filter(inscricao -> inscricao.eventoId().equals(eventoId))
                .toList();
    }

    @Override
    public List<Inscricao> listarConfirmadasDaAtividade(IdAtividade atividadeId) {
        exigir(atividadeId, "A reconstrução do controle de vagas exige a atividade.");
        return filtrar(inscricao -> inscricao.estaConfirmada()
                && inscricao.atividadeId().filter(atividadeId::equals).isPresent());
    }
}
