package br.ueg.eventos.aplicacao.casodeuso;

import br.ueg.eventos.aplicacao.erro.RecursoNaoEncontrado;
import br.ueg.eventos.aplicacao.porta.AtividadeRepository;
import br.ueg.eventos.aplicacao.porta.HistoricoDeFrequenciaRepository;
import br.ueg.eventos.aplicacao.porta.InscricaoRepository;
import br.ueg.eventos.aplicacao.porta.UsuarioRepository;
import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.frequencia.HistoricoDeFrequencia;
import br.ueg.eventos.dominio.frequencia.PoliticaDeFrequencia;
import br.ueg.eventos.dominio.frequencia.SituacaoDePresenca;
import br.ueg.eventos.dominio.inscricao.Inscricao;
import br.ueg.eventos.dominio.inscricao.SituacaoDaInscricao;
import br.ueg.eventos.dominio.programacao.Atividade;
import br.ueg.eventos.dominio.usuario.OperacaoProtegida;
import br.ueg.eventos.dominio.usuario.Usuario;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * RF-29 e RF-30 — relatório de inscritos e relatório de frequência.
 *
 * <h2>Duas consultas, um problema: não fazer N+1</h2>
 *
 * <p>Um relatório de 500 participantes (RNF-10) que buscasse o nome de cada um individualmente
 * faria 500 viagens ao banco. Aqui as pessoas são carregadas uma vez, em bloco, e indexadas por
 * identificador — é para isso que {@code listarTodos} serve neste caso.</p>
 *
 * <p>Para a escala de RNF-10 isso basta e é simples de verificar. Se a base crescer muito além
 * disso, a correção é acrescentar {@code listarPorIds} à porta de usuário — o mesmo caminho que
 * {@code AtividadeRepository} já tomou pela decisão E-03. A escolha está registrada aqui para
 * que, no dia em que o número mudar, se saiba onde mexer.</p>
 *
 * <h2>Nada é calculado duas vezes</h2>
 *
 * <p>A situação de presença vem de {@code historico.calcularSituacao} com o critério da
 * atividade (RF-19). O relatório não tem regra própria de "quem esteve presente" — se tivesse,
 * ele poderia discordar da tela.</p>
 */
public final class Relatorios {

    private final InscricaoRepository inscricoes;
    private final HistoricoDeFrequenciaRepository frequencias;
    private final AtividadeRepository atividades;
    private final UsuarioRepository usuarios;

    public Relatorios(
            InscricaoRepository inscricoes,
            HistoricoDeFrequenciaRepository frequencias,
            AtividadeRepository atividades,
            UsuarioRepository usuarios) {
        this.inscricoes = inscricoes;
        this.frequencias = frequencias;
        this.atividades = atividades;
        this.usuarios = usuarios;
    }

    /** Uma linha do relatório de inscritos — RF-29. */
    public record LinhaDeInscrito(String participante, String email, String atividade, String situacao) {}

    /**
     * O relatório de inscritos — RF-29.
     *
     * <h2>Por que existe, se antes bastava a lista</h2>
     *
     * <p>O critério do requisito é <i>"Relatório contém identificação, situação e
     * <b>totalizações básicas</b>"</i>. Até 13/09/2026 saíam só as linhas: identificação e
     * situação, sem nenhuma soma. Quem quisesse saber quantos confirmaram contava na mão.</p>
     *
     * <p>{@code porSituacao} é mapa e não campos fixos porque {@code SituacaoDaInscricao} pode
     * ganhar um valor: com campos, o valor novo apareceria nas linhas e sumiria do total, sem
     * erro nenhum. Situações sem nenhuma inscrição aparecem com zero — a ausência de uma chave
     * seria lida como "não sei", e o que se quer dizer é "nenhuma".</p>
     */
    public record RelatorioDeInscritos(
            List<LinhaDeInscrito> linhas, int total, Map<String, Integer> porSituacao) {}

    /** Uma linha do relatório de frequência — RF-30. */
    public record LinhaDeFrequencia(
            String participante, String email, String atividade, String situacao, int marcacoes) {}

    /**
     * RF-29 — inscritos por evento ou por atividade.
     *
     * @param atividadeId quando informado, restringe à atividade; {@code null} traz o evento todo
     */
    public RelatorioDeInscritos inscritos(
            SessaoDeUsuario sessao, IdEvento eventoId, IdAtividade atividadeId) {
        sessao.exigirPermissao(OperacaoProtegida.GERENCIAR_EVENTO);

        // Todas as situacoes: a coluna "situacao" de RF-29 so diz alguma coisa se houver mais
        // de um valor possivel. Filtrar por atividade acontece aqui, e nao numa segunda consulta,
        // para que os dois recortes enxerguem exatamente o mesmo conjunto.
        List<Inscricao> encontradas = inscricoes.listarDoEvento(eventoId).stream()
                .filter(inscricao -> atividadeId == null
                        || inscricao.atividadeId().filter(atividadeId::equals).isPresent())
                .toList();

        Map<IdUsuario, Usuario> pessoas = pessoasPorId();
        Map<IdAtividade, Atividade> programacao = programacaoPorId(eventoId);

        List<LinhaDeInscrito> linhas = new ArrayList<>();
        for (Inscricao inscricao : encontradas) {
            linhas.add(new LinhaDeInscrito(
                    nomeDe(pessoas, inscricao.participanteId()),
                    emailDe(pessoas, inscricao.participanteId()),
                    inscricao.atividadeId()
                            .map(id -> tituloDe(programacao, id))
                            .orElse("(somente o evento)"),
                    inscricao.situacao().name()));
        }

        return new RelatorioDeInscritos(List.copyOf(linhas), linhas.size(), totalPorSituacao(linhas));
    }

    /** RF-29: quantas em cada situação, com zero para as que não aparecem. */
    private static Map<String, Integer> totalPorSituacao(List<LinhaDeInscrito> linhas) {
        Map<String, Integer> totais = new java.util.LinkedHashMap<>();
        for (SituacaoDaInscricao situacao : SituacaoDaInscricao.values()) {
            totais.put(situacao.name(), 0);
        }
        for (LinhaDeInscrito linha : linhas) {
            totais.merge(linha.situacao(), 1, Integer::sum);
        }
        return Map.copyOf(totais);
    }

    /** RF-30 — frequência de uma atividade, com a situação calculada pelo critério dela. */
    public List<LinhaDeFrequencia> frequencia(SessaoDeUsuario sessao, IdAtividade atividadeId) {
        sessao.exigirPermissao(OperacaoProtegida.REGISTRAR_FREQUENCIA);

        Atividade atividade = atividades.buscarPorId(atividadeId)
                .orElseThrow(() ->
                        new RecursoNaoEncontrado("Atividade não encontrada: " + atividadeId.valor() + "."));

        PoliticaDeFrequencia politica = atividade.criterioDePresenca().politica();
        Map<IdUsuario, Usuario> pessoas = pessoasPorId();

        List<LinhaDeFrequencia> linhas = new ArrayList<>();
        for (HistoricoDeFrequencia historico : frequencias.listarDaAtividade(atividadeId)) {
            IdUsuario participanteId = historico.chave().participanteId();
            SituacaoDePresenca situacao = historico.calcularSituacao(politica);

            linhas.add(new LinhaDeFrequencia(
                    nomeDe(pessoas, participanteId),
                    emailDe(pessoas, participanteId),
                    atividade.titulo(),
                    situacao.name(),
                    historico.registros().size()));
        }
        return List.copyOf(linhas);
    }

    // ------------------------------------------------------------------ apoio

    private Map<IdUsuario, Usuario> pessoasPorId() {
        return usuarios.listarTodos().stream().collect(Collectors.toMap(Usuario::id, Function.identity()));
    }

    private Map<IdAtividade, Atividade> programacaoPorId(IdEvento eventoId) {
        return atividades.listarDoEvento(eventoId).stream()
                .collect(Collectors.toMap(Atividade::id, Function.identity()));
    }

    private static String nomeDe(Map<IdUsuario, Usuario> pessoas, IdUsuario id) {
        return Optional.ofNullable(pessoas.get(id)).map(usuario -> usuario.nome().valor()).orElse("(removido)");
    }

    private static String emailDe(Map<IdUsuario, Usuario> pessoas, IdUsuario id) {
        return Optional.ofNullable(pessoas.get(id)).map(usuario -> usuario.email().valor()).orElse("");
    }

    private static String tituloDe(Map<IdAtividade, Atividade> programacao, IdAtividade id) {
        return Optional.ofNullable(programacao.get(id)).map(Atividade::titulo).orElse("(atividade removida)");
    }
}
