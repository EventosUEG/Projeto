package br.ueg.eventos.infraestrutura.persistencia;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * {@link FonteDeConexao} que abre conexão nova no MariaDB — decisão D-03.
 *
 * <h2>Sobre não haver pool</h2>
 *
 * <p>Cada chamada abre e fecha uma conexão. Num sistema de produção isso seria caro e um pool
 * (HikariCP, por exemplo) seria obrigatório. Aqui é uma <b>simplificação declarada</b>, no
 * sentido que a seção 10.1 do PDF permite: ela não elimina persistência, integração nem
 * autorização — só troca desempenho por uma dependência a menos.</p>
 *
 * <p>O limite dessa escolha tem número: RNF-10 pede consultas testadas com 500 participantes e
 * 100 atividades. Se a medição da tarefa B-5t mostrar que o custo de abrir conexão domina o
 * tempo, é aqui que o pool entra — e entra sem que nenhum adaptador mude, porque todos falam
 * com a interface.</p>
 */
public final class FonteDeConexaoMariaDb implements FonteDeConexao {

    private final String url;
    private final String usuario;
    private final String senha;

    public FonteDeConexaoMariaDb(String url, String usuario, String senha) {
        this.url = url;
        this.usuario = usuario;
        this.senha = senha;
    }

    /**
     * Lê a configuração do ambiente, com os mesmos padrões que o README documenta.
     *
     * <h2>Por que o padrão não é {@code root}</h2>
     *
     * <p>Duas razões. A prática: uma aplicação não deve conectar como superusuário do banco —
     * um defeito de SQL vira dano irreversível. A concreta: nesta máquina o {@code root} do
     * MariaDB só aceita conexão pelo socket local, e o driver JDBC, ao tentar TCP, cai em
     * negociação GSS-API e falha. O usuário {@code eventos} existe justamente para que a
     * aplicação e os testes conectem por TCP como qualquer cliente conectaria.</p>
     *
     * <p>Criação em {@code banco/usuario-de-aplicacao.sql}; o README repete o comando.</p>
     */
    public static FonteDeConexaoMariaDb doAmbiente() {
        String servidor = configuracao("BANCO_SERVIDOR", "banco.servidor", "127.0.0.1:3306");
        String banco = configuracao("BANCO_NOME", "banco.nome", "plataforma_eventos");
        return new FonteDeConexaoMariaDb(
                "jdbc:mariadb://" + servidor + "/" + banco,
                configuracao("BANCO_USUARIO", "banco.usuario", "eventos"),
                configuracao("BANCO_SENHA", "banco.senha", "eventos"));
    }

    @Override
    public Connection abrir() throws SQLException {
        return DriverManager.getConnection(url, usuario, senha);
    }

    public String url() {
        return url;
    }

    private static String configuracao(String variavel, String propriedade, String padrao) {
        String daPropriedade = System.getProperty(propriedade);
        if (daPropriedade != null) {
            return daPropriedade;
        }
        String doAmbiente = System.getenv(variavel);
        return doAmbiente != null ? doAmbiente : padrao;
    }
}
