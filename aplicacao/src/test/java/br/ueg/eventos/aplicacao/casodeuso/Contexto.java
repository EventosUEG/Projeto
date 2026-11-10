package br.ueg.eventos.aplicacao.casodeuso;

import br.ueg.eventos.aplicacao.porta.GeradorDeToken;
import br.ueg.eventos.aplicacao.porta.Relogio;
import br.ueg.eventos.aplicacao.porta.memoria.AtividadeEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.AvaliacaoEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.CredencialEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.EventoEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.HistoricoDeFrequenciaEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.InscricaoEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.TokenDeFrequenciaEmMemoria;
import br.ueg.eventos.aplicacao.porta.memoria.UsuarioEmMemoria;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.usuario.Email;
import br.ueg.eventos.dominio.usuario.NomeDePessoa;
import br.ueg.eventos.dominio.usuario.Perfil;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * O sistema inteiro montado em memória, para os testes de caso de uso.
 *
 * <h2>Por que isto é possível, e o que ele prova</h2>
 *
 * <p>Nenhum caso de uso menciona JDBC, PBKDF2 ou HTTP — todos falam com portas. Trocar o grafo
 * de objetos aqui monta o sistema completo sem banco e sem servidor, e os casos de uso não
 * percebem diferença.</p>
 *
 * <p>Essa possibilidade <b>é</b> a evidência de ROO-09. Uma arquitetura que se diz hexagonal mas
 * cujos testes precisam do banco no ar não é hexagonal: ela só tem interfaces. Aqui a mesma
 * {@code Dependencias} da API troca de implementação e nada mais muda.</p>
 *
 * <h2>O relógio é ajustável</h2>
 *
 * <p>{@link #avancarPara} permite testar prazo de cancelamento, validade de token e janela de
 * resposta sem esperar o tempo passar — que é o motivo de {@code Relogio} ser porta.</p>
 */
final class Contexto {

    private SessaoDeUsuario administradora;

    final UsuarioEmMemoria usuarios = new UsuarioEmMemoria();
    final TokenDeFrequenciaEmMemoria tokens = new TokenDeFrequenciaEmMemoria();
    final CredencialEmMemoria credenciais = new CredencialEmMemoria();
    final EventoEmMemoria eventos = new EventoEmMemoria();
    final AtividadeEmMemoria atividades = new AtividadeEmMemoria();
    final InscricaoEmMemoria inscricoes = new InscricaoEmMemoria();
    final HistoricoDeFrequenciaEmMemoria frequencias = new HistoricoDeFrequenciaEmMemoria();
    final AvaliacaoEmMemoria avaliacoes = new AvaliacaoEmMemoria();
    final ServicoDeSenhaDeTeste senhas = new ServicoDeSenhaDeTeste();

    private Instant agora = Instant.parse("2026-09-12T12:00:00Z");
    private final AtomicInteger contadorDeToken = new AtomicInteger();

    final Relogio relogio = () -> agora;

    /** Gerador determinístico: o teste precisa saber qual token foi emitido. */
    final GeradorDeToken geradorDeToken =
            () -> "token-de-teste-" + contadorDeToken.incrementAndGet();

    void avancarPara(String instante) {
        this.agora = Instant.parse(instante);
    }

    // ------------------------------------------------------------------ casos de uso

    CadastrarUsuario cadastrarUsuario() {
        return new CadastrarUsuario(usuarios, credenciais, senhas, relogio);
    }

    AutenticarUsuario autenticarUsuario() {
        return new AutenticarUsuario(usuarios, credenciais, senhas);
    }

    AtualizarDadosDoParticipante atualizarDados() {
        return new AtualizarDadosDoParticipante(usuarios);
    }

    GerenciarEvento gerenciarEvento() {
        return new GerenciarEvento(eventos);
    }

    GerenciarProgramacao gerenciarProgramacao() {
        return new GerenciarProgramacao(atividades, eventos, usuarios);
    }

    RealizarInscricao realizarInscricao() {
        return new RealizarInscricao(inscricoes, eventos, atividades, frequencias, relogio);
    }

    GerenciarFrequencia gerenciarFrequencia() {
        return new GerenciarFrequencia(
                frequencias, atividades, eventos, inscricoes, usuarios, geradorDeToken, tokens, relogio);
    }

    GerenciarAvaliacao gerenciarAvaliacao() {
        return new GerenciarAvaliacao(avaliacoes, atividades, inscricoes, frequencias, relogio);
    }

    Relatorios relatorios() {
        return new Relatorios(inscricoes, frequencias, atividades, usuarios);
    }

    // ------------------------------------------------------------------ atalhos

    /**
     * Cadastra e já devolve a sessão — o par que quase todo teste precisa.
     *
     * <h2>Por que perfil privilegiado passa por uma sessão administrativa</h2>
     *
     * <p>Desde a decisão E-22, conceder perfil diferente de {@code PARTICIPANTE} exige
     * {@code GERENCIAR_USUARIOS}. Este atalho não contorna a regra: ele a percorre, entrando
     * antes como a administradora semeada. Se contornasse — chamando o caso de uso por dentro —,
     * os testes continuariam verdes no dia em que a regra fosse removida.</p>
     */
    SessaoDeUsuario cadastrarEEntrar(String nome, String email, String senha, Perfil perfil) {
        var pedido = new CadastrarUsuario.Pedido(nome, email, senha, perfil);

        if (perfil == Perfil.PARTICIPANTE) {
            cadastrarUsuario().executar(pedido);
        } else {
            cadastrarUsuario().executar(administradora(), pedido);
        }
        return autenticarUsuario().executar(email, senha);
    }

    /**
     * A administradora do sistema, posta no repositório e não cadastrada pela API.
     *
     * <p>É o mesmo bootstrap que {@code banco/dados-demonstracao.sql} faz em produção: o
     * primeiro administrador não nasce de dentro do sistema, porque o sistema não oferece
     * caminho para alguém se promover. Criada uma vez e reaproveitada.</p>
     */
    SessaoDeUsuario administradora() {
        if (administradora == null) {
            IdUsuario id = new IdUsuario(UUID.randomUUID());
            usuarios.guardar(Perfil.ADMINISTRADOR.criar(
                    id, new NomeDePessoa("Marina Alves"), new Email("marina.alves@ueg.br")));
            administradora = new SessaoDeUsuario(usuarios.buscarPorId(id).orElseThrow());
        }
        return administradora;
    }

    IdUsuario idDe(SessaoDeUsuario sessao) {
        return sessao.usuarioId();
    }
}
