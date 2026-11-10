package br.ueg.eventos.aplicacao.casodeuso;

import br.ueg.eventos.aplicacao.erro.AcessoNegado;
import br.ueg.eventos.aplicacao.erro.ConflitoDeDados;
import br.ueg.eventos.aplicacao.porta.CredencialRepository;
import br.ueg.eventos.aplicacao.porta.Relogio;
import br.ueg.eventos.aplicacao.porta.ServicoDeSenha;
import br.ueg.eventos.aplicacao.porta.UsuarioRepository;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.usuario.Credencial;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.NomeDePessoa;
import br.ueg.eventos.dominio.usuario.OperacaoProtegida;
import br.ueg.eventos.dominio.usuario.Perfil;
import br.ueg.eventos.dominio.usuario.SenhaProtegida;
import java.util.UUID;

/**
 * RF-01 — <i>cadastrar usuário com nome, e-mail e senha; rejeitar e-mail duplicado</i>.
 *
 * <h2>O pouco que este caso de uso faz</h2>
 *
 * <p>Ele não valida nome nem e-mail: {@code NomeDePessoa} e {@code Email} fazem isso no
 * construtor, e fazem para todo mundo, não só para quem passar por aqui. Ele não sabe proteger
 * senha — pede ao {@code ServicoDeSenha}. Ele não decide o que cada perfil pode — isso vive nas
 * subclasses de {@code Usuario}.</p>
 *
 * <p>Restam duas responsabilidades, e as duas exigem enxergar além de um agregado só:</p>
 *
 * <ol>
 *   <li><b>RN-01.</b> "Este e-mail já pertence a alguém?" não é pergunta que um {@code Usuario}
 *       responda sobre si mesmo; depende da coleção inteira.</li>
 *   <li><b>Compor o cadastro.</b> Conta e credencial são agregados separados por causa de
 *       RNF-05, e alguém precisa gravar os dois como uma coisa só.</li>
 * </ol>
 *
 * <p>Nem a tradução de {@code Perfil} em subclasse está aqui: ela é {@code Perfil.criar}, e
 * mora no enum porque o adaptador de persistência precisa da mesma tradução ao ler a coluna
 * {@code perfil}. Duas cópias divergiriam no dia em que um quarto perfil aparecesse.</p>
 *
 * <h2>A ordem das operações, e o que ela protege</h2>
 *
 * <p>Primeiro constrói os objetos de valor, depois checa duplicidade, depois protege a senha, e
 * só então grava. Assim dado inválido falha <b>antes</b> de qualquer escrita, e um cadastro
 * recusado não deixa rastro. O teste {@code dadoInvalidoNaoGrava} trava essa ordem.</p>
 *
 * <h2>Sobre atomicidade</h2>
 *
 * <p>Gravar conta e credencial são duas chamadas. Sem transação, uma falha entre elas deixaria
 * conta sem credencial — e a pessoa nunca entraria. O adaptador de API envolve cada requisição
 * numa transação; as portas permanecem ignorantes disso, que é justamente o ponto.</p>
 */
public final class CadastrarUsuario {

    private final UsuarioRepository usuarios;
    private final CredencialRepository credenciais;
    private final ServicoDeSenha senhas;
    private final Relogio relogio;

    public CadastrarUsuario(
            UsuarioRepository usuarios,
            CredencialRepository credenciais,
            ServicoDeSenha senhas,
            Relogio relogio) {
        this.usuarios = usuarios;
        this.credenciais = credenciais;
        this.senhas = senhas;
        this.relogio = relogio;
    }

    /**
     * Dados de entrada do cadastro.
     *
     * <p>É um record, e não quatro parâmetros soltos, por um motivo prático: {@code nome},
     * {@code email} e {@code senhaEmTexto} são todos {@code String}, e trocar dois deles de
     * lugar numa chamada compilaria sem erro. Nomeados na construção, a troca fica visível.</p>
     */
    public record Pedido(String nome, String email, String senhaEmTexto, Perfil perfil) {

        public Pedido {
            if (nome == null) {
                throw new ValorInvalido("O cadastro exige o nome.");
            }
            if (email == null) {
                throw new ValorInvalido("O cadastro exige o e-mail.");
            }
            if (senhaEmTexto == null) {
                throw new ValorInvalido("O cadastro exige a senha.");
            }
            if (perfil == null) {
                throw new ValorInvalido("O cadastro exige o perfil.");
            }
        }
    }

    /**
     * O cadastro público — RF-12, e o único caminho aberto a quem não está autenticado.
     *
     * <h2>Por que ele recusa perfil privilegiado, em vez de rebaixar em silêncio</h2>
     *
     * <p>Esta rota já aceitou o perfil que viesse no pedido, inclusive {@code ADMINISTRADOR}.
     * O efeito era concreto: um visitante sem sessão se cadastrava como
     * administrador e entrava com as quatro permissões. O item 10.1.2 do protocolo permite
     * simplificar a interface e proíbe, com essa palavra, que a simplificação elimine
     * <b>autorização</b>; RNF-06 exige a verificação no servidor.</p>
     *
     * <p>Criar a conta como participante sem avisar seria pior do que recusar: quem integra
     * pediu uma coisa e receberia outra, sem sinal nenhum. É a mesma razão pela qual um perfil
     * desconhecido vira 400 em vez de virar participante.</p>
     */
    public IdUsuario executar(Pedido pedido) {
        if (pedido.perfil() != Perfil.PARTICIPANTE) {
            throw new AcessoNegado(
                    "Criar conta de " + pedido.perfil().name().toLowerCase()
                            + " é operação administrativa: exige sessão com "
                            + OperacaoProtegida.GERENCIAR_USUARIOS + ".");
        }
        return cadastrar(pedido);
    }

    /**
     * O cadastro administrativo — seção 3 do protocolo: <i>"o administrador gerencia usuários
     * organizadores"</i>.
     *
     * <p>É o consumidor que faltava a {@code GERENCIAR_USUARIOS}: a operação existia no enum,
     * era concedida ao administrador, negada ao organizador e testada nos dois — e nenhum
     * caminho do sistema a exigia. Uma permissão que ninguém pede é uma
     * regra que ninguém aplica.</p>
     *
     * <p>Sem esta porta, o único jeito de existir um organizador era o {@code INSERT} do script
     * de demonstração.</p>
     */
    public IdUsuario executar(SessaoDeUsuario sessao, Pedido pedido) {
        sessao.exigirPermissao(OperacaoProtegida.GERENCIAR_USUARIOS);
        return cadastrar(pedido);
    }

    private IdUsuario cadastrar(Pedido pedido) {
        NomeDePessoa nome = new NomeDePessoa(pedido.nome());
        Email email = new Email(pedido.email());
        if (pedido.senhaEmTexto().isBlank()) {
            throw new ValorInvalido("A senha não pode ser vazia.");
        }

        if (usuarios.existePorEmail(email)) {
            throw new ConflitoDeDados("O e-mail " + email.valor() + " já pertence a outra conta.");
        }

        SenhaProtegida senha = senhas.proteger(pedido.senhaEmTexto());
        IdUsuario id = new IdUsuario(UUID.randomUUID());

        usuarios.guardar(pedido.perfil().criar(id, nome, email));
        credenciais.guardar(new Credencial(id, senha, relogio.agora()));

        return id;
    }

}
