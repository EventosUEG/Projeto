package br.ueg.eventos.infraestrutura.persistencia;

import br.ueg.eventos.aplicacao.porta.Repositorio;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Base dos adaptadores JDBC — tarefas B-1t a B-4t.
 *
 * <h2>Ela guarda só o que seria copiado em todos</h2>
 *
 * <p>Abrir conexão, preparar comando, percorrer resultado e traduzir {@link SQLException}.
 * Nenhuma decisão de mapeamento: cada adaptador diz o seu próprio SQL e monta o seu próprio
 * agregado, porque é aí que eles realmente diferem.</p>
 *
 * <h2>Duas escolhas que valem o comentário</h2>
 *
 * <p><b>{@link #gravar} faz UPDATE e, se não achou linha, INSERT — e não
 * {@code ON DUPLICATE KEY UPDATE}.</b> A diferença não é de estilo, e custou um teste vermelho
 * para aparecer.</p>
 *
 * <p>No MariaDB, {@code ON DUPLICATE KEY UPDATE} dispara em <b>qualquer</b> chave única, não só
 * na primária. Com ele, gravar uma inscrição nova que colidisse com {@code uq_inscricao_confirmada}
 * — isto é, uma violação de RN-05 — não daria erro: sobrescreveria a linha de outra pessoa e
 * devolveria sucesso. O mesmo valia para {@code uq_usuario_email} e RN-01: um cadastro com
 * e-mail já usado silenciosamente assumiria a conta existente.</p>
 *
 * <p>Fazendo UPDATE pela chave primária e INSERT quando ela não existe, a idempotência de
 * RNF-11 continua — gravar o mesmo agregado duas vezes atualiza —, mas a colisão em outra chave
 * única volta a ser o erro que ela é.</p>
 *
 * <p><b>{@link SQLException} vira {@link ErroDePersistencia}.</b> Deixar a exceção marcada
 * subir obrigaria {@code Repositorio} a declarar {@code throws SQLException} — e aí a porta,
 * que vive em {@code aplicacao}, passaria a falar de JDBC. Toda a inversão de dependência iria
 * junto. O tipo não-marcado mantém a assinatura limpa e ainda distingue falha de infraestrutura
 * de erro de domínio.</p>
 *
 * @param <T>  o agregado
 * @param <ID> a identidade do agregado
 */
abstract class RepositorioJdbc<T, ID> implements Repositorio<T, ID> {

    protected final FonteDeConexao fonte;
    private final String nome;

    protected RepositorioJdbc(FonteDeConexao fonte, String nome) {
        this.fonte = fonte;
        this.nome = nome;
    }

    /** Monta o agregado a partir de uma linha. */
    protected abstract T montar(ResultSet linha) throws SQLException;

    protected abstract String tabela();

    protected abstract String colunaDeId();

    protected abstract Object valorDeId(ID id);

    @Override
    public Optional<T> buscarPorId(ID id) {
        exigir(id, "A consulta de " + nome + " exige o identificador.");
        return primeiro("SELECT * FROM " + tabela() + " WHERE " + colunaDeId() + " = ?", valorDeId(id));
    }

    @Override
    public boolean existePorId(ID id) {
        exigir(id, "A consulta de " + nome + " exige o identificador.");
        return consultar(
                        "SELECT 1 FROM " + tabela() + " WHERE " + colunaDeId() + " = ?",
                        linha -> Boolean.TRUE,
                        valorDeId(id))
                .stream()
                .findFirst()
                .orElse(Boolean.FALSE);
    }

    @Override
    public List<T> listarTodos() {
        return buscar("SELECT * FROM " + tabela());
    }

    // ------------------------------------------------------------------ apoio

    protected final List<T> buscar(String sql, Object... parametros) {
        return consultar(sql, this::montar, parametros);
    }

    protected final Optional<T> primeiro(String sql, Object... parametros) {
        return buscar(sql, parametros).stream().findFirst();
    }

    protected final <R> List<R> consultar(String sql, LeitorDeLinha<R> leitor, Object... parametros) {
        try (Connection conexao = fonte.abrir();
                PreparedStatement comando = conexao.prepareStatement(sql)) {
            preencher(comando, parametros);
            try (ResultSet resultado = comando.executeQuery()) {
                List<R> encontrados = new ArrayList<>();
                while (resultado.next()) {
                    encontrados.add(leitor.ler(resultado));
                }
                return List.copyOf(encontrados);
            }
        } catch (SQLException falha) {
            throw new ErroDePersistencia("Falha ao consultar " + nome + ".", falha);
        }
    }

    protected final void executar(String sql, Object... parametros) {
        contar(sql, parametros);
    }

    protected final int contar(String sql, Object... parametros) {
        try (Connection conexao = fonte.abrir();
                PreparedStatement comando = conexao.prepareStatement(sql)) {
            preencher(comando, parametros);
            return comando.executeUpdate();
        } catch (SQLException falha) {
            throw new ErroDePersistencia("Falha ao gravar " + nome + ".", falha);
        }
    }

    /**
     * Grava o agregado: atualiza a linha da chave primária ou, se ela não existe, insere.
     *
     * <p>Ver o comentário da classe para o motivo de não ser
     * {@code INSERT ... ON DUPLICATE KEY UPDATE}: aquele atalho transforma violação de RN-01 e
     * de RN-05 em sobrescrita silenciosa.</p>
     *
     * @param colunas todas as colunas da linha, <b>incluindo</b> a de identificador, na ordem
     */
    protected final void gravar(LinkedHashMap<String, Object> colunas) {
        String id = colunaDeId();

        List<String> demais = colunas.keySet().stream().filter(coluna -> !coluna.equals(id)).toList();
        List<Object> valoresDaAtualizacao = new ArrayList<>();
        demais.forEach(coluna -> valoresDaAtualizacao.add(colunas.get(coluna)));
        valoresDaAtualizacao.add(colunas.get(id));

        String atribuicoes = demais.stream().map(coluna -> coluna + " = ?").collect(Collectors.joining(", "));
        int alteradas = contar(
                "UPDATE " + tabela() + " SET " + atribuicoes + " WHERE " + id + " = ?",
                valoresDaAtualizacao.toArray());

        if (alteradas == 0) {
            String nomes = String.join(", ", colunas.keySet());
            String marcadores = colunas.keySet().stream().map(coluna -> "?").collect(Collectors.joining(", "));
            executar(
                    "INSERT INTO " + tabela() + " (" + nomes + ") VALUES (" + marcadores + ")",
                    colunas.values().toArray());
        }
    }

    /** Açúcar para montar o mapa ordenado de colunas sem ruído no ponto de chamada. */
    protected static LinkedHashMap<String, Object> linha(Object... paresDeColunaEValor) {
        LinkedHashMap<String, Object> colunas = new LinkedHashMap<>();
        for (int posicao = 0; posicao < paresDeColunaEValor.length; posicao += 2) {
            colunas.put((String) paresDeColunaEValor[posicao], paresDeColunaEValor[posicao + 1]);
        }
        return colunas;
    }

    protected final void exigirAgregado(T agregado) {
        exigir(agregado, "Não é possível guardar " + nome + " nulo.");
    }

    protected final void exigir(Object valor, String mensagem) {
        if (valor == null) {
            throw new ValorInvalido(mensagem);
        }
    }

    /** UUID vai e volta como texto: o driver aceita String na coluna UUID do MariaDB. */
    protected static String texto(UUID valor) {
        return valor == null ? null : valor.toString();
    }

    protected static UUID uuid(ResultSet linha, String coluna) throws SQLException {
        String valor = linha.getString(coluna);
        return valor == null ? null : UUID.fromString(valor);
    }

    private static void preencher(PreparedStatement comando, Object... parametros) throws SQLException {
        for (int posicao = 0; posicao < parametros.length; posicao++) {
            comando.setObject(posicao + 1, parametros[posicao]);
        }
    }

    @FunctionalInterface
    protected interface LeitorDeLinha<R> {
        R ler(ResultSet linha) throws SQLException;
    }
}
