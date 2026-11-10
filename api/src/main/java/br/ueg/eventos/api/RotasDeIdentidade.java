package br.ueg.eventos.api;

import br.ueg.eventos.aplicacao.casodeuso.AtualizarDadosDoParticipante;
import br.ueg.eventos.aplicacao.casodeuso.AutenticarUsuario;
import br.ueg.eventos.aplicacao.casodeuso.CadastrarUsuario;
import br.ueg.eventos.aplicacao.casodeuso.SessaoDeUsuario;
import br.ueg.eventos.dominio.usuario.OperacaoProtegida;
import br.ueg.eventos.dominio.usuario.Perfil;
import io.javalin.Javalin;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * RF-01, RF-02 e RF-03 — cadastro, sessão e dados do participante.
 *
 * <h2>O que a API devolve sobre uma pessoa</h2>
 *
 * <p>Identificador, nome, e-mail, perfil e o mapa de permissões. <b>Nunca</b> senha nem hash —
 * e isso não depende de cuidado aqui: {@code Usuario} não tem método que devolva senha, porque a
 * credencial é outro agregado (RNF-05). A API não teria como vazá-la mesmo se quisesse.</p>
 *
 * <p>O mapa de permissões é enviado porque a interface precisa dele para decidir o que mostrar.
 * Ele é <b>informativo</b>: a decisão que vale é a do servidor, em cada caso de uso. Uma tela
 * que escondesse um botão não impediria ninguém de chamar a rota — RNF-06 é cumprido no
 * servidor, e o mapa serve só para a tela não oferecer o que vai ser negado.</p>
 */
final class RotasDeIdentidade {

    private final Sessoes sessoes;
    private final CadastrarUsuario cadastrar;
    private final AutenticarUsuario autenticar;
    private final AtualizarDadosDoParticipante atualizarDados;

    RotasDeIdentidade(
            Sessoes sessoes,
            CadastrarUsuario cadastrar,
            AutenticarUsuario autenticar,
            AtualizarDadosDoParticipante atualizarDados) {
        this.sessoes = sessoes;
        this.cadastrar = cadastrar;
        this.autenticar = autenticar;
        this.atualizarDados = atualizarDados;
    }

    /** O corpo do cadastro — RF-01. */
    record PedidoDeCadastro(String nome, String email, String senha, String perfil) {}

    /** O corpo do login — RF-02. */
    record PedidoDeLogin(String email, String senha) {}

    /** O corpo da atualização — RF-03. */
    record PedidoDeAtualizacao(String nome, String email) {}

    void registrarEm(Javalin api) {

        // RF-01 - cadastro: uma rota, dois caminhos, escolhidos pelo perfil pedido.
        //
        // PARTICIPANTE e o cadastro publico do RF-12, e continua aberto a quem nao tem sessao.
        // Qualquer outro perfil e operacao administrativa: exige sessao, e a sessao exige
        // GERENCIAR_USUARIOS dentro do caso de uso. Sem isso, um visitante se cadastrava como
        // ADMINISTRADOR e entrava com as quatro permissoes.
        //
        // A escolha esta aqui, mas a GUARDA nao: quem recusa e CadastrarUsuario, nas duas
        // entradas. Se outro adaptador chamar o caso de uso direto, a regra continua valendo.
        api.post("/api/usuarios", contexto -> {
            PedidoDeCadastro recebido = contexto.bodyAsClass(PedidoDeCadastro.class);
            var pedido = new CadastrarUsuario.Pedido(
                    recebido.nome(), recebido.email(), recebido.senha(), perfilDe(recebido.perfil()));

            // Sem sessao, o pedido privilegiado cai no cadastro publico DE PROPOSITO: e ele que
            // sabe dizer o motivo -- "criar conta de organizador exige GERENCIAR_USUARIOS" --
            // em vez do "Credenciais invalidas" que um 401 traria, e que nao explica nada a
            // quem nao tentou credencial nenhuma (RNF-07).
            var id = pedido.perfil() == Perfil.PARTICIPANTE
                    ? cadastrar.executar(pedido)
                    : sessoes.atual(contexto)
                            .map(sessao -> cadastrar.executar(sessao, pedido))
                            .orElseGet(() -> cadastrar.executar(pedido));

            contexto.status(201).json(Map.of("id", id.valor().toString()));
        });

        // RF-02 - entrar.
        api.post("/api/sessao", contexto -> {
            PedidoDeLogin pedido = contexto.bodyAsClass(PedidoDeLogin.class);

            SessaoDeUsuario sessao = autenticar.executar(pedido.email(), pedido.senha());
            sessoes.iniciar(contexto, sessao);

            contexto.json(retrato(sessao));
        });

        // Quem sou eu. Devolve 401 quando nao ha sessao -- e o que a tela usa para saber se
        // deve mostrar o formulario de login.
        api.get("/api/sessao", contexto -> contexto.json(retrato(sessoes.exigir(contexto))));

        api.delete("/api/sessao", contexto -> {
            sessoes.encerrar(contexto);
            contexto.status(204);
        });

        // RF-03 - o caminho e /eu, nao /{id}: nao existe rota para alterar a conta de outra
        // pessoa, entao nao existe verificacao para alguem esquecer de fazer.
        api.put("/api/usuarios/eu", contexto -> {
            SessaoDeUsuario sessao = sessoes.exigir(contexto);
            PedidoDeAtualizacao pedido = contexto.bodyAsClass(PedidoDeAtualizacao.class);

            atualizarDados.executar(sessao, pedido.nome(), pedido.email());

            contexto.json(retrato(sessoes.exigir(contexto)));
        });
    }

    /**
     * O perfil pedido no cadastro.
     *
     * <p>Ausente vira {@code PARTICIPANTE}, que é o cadastro público de RF-12. Um valor
     * desconhecido vira {@code IllegalArgumentException}, traduzida em 400 — em vez de virar
     * participante silenciosamente, que esconderia o erro de quem está integrando.</p>
     *
     * <p>Perfil diferente de {@code PARTICIPANTE} só é concedido a quem já está autenticado com
     * {@code GERENCIAR_USUARIOS} — ver a escolha dos dois caminhos em {@code registrarEm}.</p>
     *
     * <p><b>Histórico, porque a versão anterior desta nota estava errada.</b> Ela declarava,
     * como simplificação de escopo, que a rota aceitava qualquer perfil sem sessão: <i>"o
     * cadastro aberto é o que torna a demonstração possível sem uma tela de administração que
     * nenhum requisito obrigatório pede"</i>. O efeito real era um visitante anônimo se
     * cadastrar como {@code ADMINISTRADOR} e receber as quatro permissões. O item 10.1.2 permite
     * simplificação declarada e proíbe, nessa palavra, eliminar <b>autorização</b> — então a
     * declaração não cobria o que estava sendo feito. Ver a decisão <b>E-22</b>.</p>
     */
    private static Perfil perfilDe(String informado) {
        return informado == null || informado.isBlank()
                ? Perfil.PARTICIPANTE
                : Perfil.valueOf(informado.trim().toUpperCase());
    }

    private static Map<String, Object> retrato(SessaoDeUsuario sessao) {
        return Map.of(
                "id", sessao.usuarioId().valor().toString(),
                "nome", sessao.nome(),
                "email", sessao.email(),
                "perfil", sessao.perfil().name(),
                "permissoes",
                        Arrays.stream(OperacaoProtegida.values())
                                .collect(Collectors.toMap(Enum::name, sessao::pode)));
    }
}
