package br.ueg.eventos.api;

import br.ueg.eventos.aplicacao.casodeuso.AtualizarDadosDoParticipante;
import br.ueg.eventos.aplicacao.casodeuso.AutenticarUsuario;
import br.ueg.eventos.aplicacao.casodeuso.CadastrarUsuario;
import br.ueg.eventos.aplicacao.casodeuso.GerenciarAvaliacao;
import br.ueg.eventos.aplicacao.casodeuso.GerenciarEvento;
import br.ueg.eventos.aplicacao.casodeuso.GerenciarFrequencia;
import br.ueg.eventos.aplicacao.casodeuso.GerenciarProgramacao;
import br.ueg.eventos.aplicacao.casodeuso.RealizarInscricao;
import br.ueg.eventos.aplicacao.casodeuso.Relatorios;
import br.ueg.eventos.aplicacao.porta.GeradorDeToken;
import br.ueg.eventos.infraestrutura.seguranca.GeradorDeTokenSeguro;
import io.javalin.Javalin;

/**
 * O servidor HTTP — decisão D-02: Javalin com sessão.
 *
 * <h2>Este arquivo é a única coisa que sabe montar o sistema</h2>
 *
 * <p>Ele recebe {@link Dependencias} — as implementações das portas — e constrói os casos de
 * uso e as rotas. Nenhuma outra classe do projeto conhece ao mesmo tempo uma porta e a sua
 * implementação.</p>
 *
 * <p>Por isso {@link #criar} recebe as dependências em vez de montá-las: é o que permite aos
 * testes de endpoint subirem a API inteira com os adaptadores em memória, sem banco. Se o
 * servidor construísse {@code new UsuarioJdbc(...)} internamente, testar HTTP exigiria MariaDB
 * no ar, e a arquitetura hexagonal perderia justamente o benefício que ROO-09 cobra.</p>
 *
 * <h2>Por que sessão e não token</h2>
 *
 * <p>Sessão HTTP é o que a decisão D-02 escolheu, e para os dois consumidores previstos — o site
 * e o desktop Swing, ambos falando com um servidor só — ela é suficiente e mais simples: não há
 * chave de assinatura para guardar, nem expiração para gerenciar. A troca por JWT só valeria com
 * mais de um serviço, que não é o caso.</p>
 */
public final class Servidor {

    private Servidor() {
    }

    /** Sobe a API com as dependências informadas. */
    public static Javalin criar(Dependencias dependencias) {
        return criar(dependencias, new GeradorDeTokenSeguro());
    }

    /** Variante com gerador de token informado — os testes precisam de um determinístico. */
    public static Javalin criar(Dependencias dependencias, GeradorDeToken geradorDeToken) {
        Javalin api = Javalin.create(configuracao -> {
            configuracao.showJavalinBanner = false;
            // O site e servido por outro processo (ou aberto do disco) e chama esta API pelo
            // navegador. Sem CORS, o navegador bloqueia a resposta antes de o JavaScript ve-la.
            configuracao.bundledPlugins.enableCors(cors ->
                    cors.addRule(regra -> {
                        regra.allowCredentials = true;
                        regra.reflectClientOrigin = true;
                    }));
        });

        TradutorDeErros.registrarEm(api);

        Sessoes sessoes = new Sessoes(dependencias.usuarios());

        var cadastrar = new CadastrarUsuario(
                dependencias.usuarios(),
                dependencias.credenciais(),
                dependencias.senhas(),
                dependencias.relogio());
        var autenticar = new AutenticarUsuario(
                dependencias.usuarios(), dependencias.credenciais(), dependencias.senhas());
        var atualizarDados = new AtualizarDadosDoParticipante(dependencias.usuarios());
        var eventos = new GerenciarEvento(dependencias.eventos());
        var programacao = new GerenciarProgramacao(
                dependencias.atividades(), dependencias.eventos(), dependencias.usuarios());
        var inscricoes = new RealizarInscricao(
                dependencias.inscricoes(),
                dependencias.eventos(),
                dependencias.atividades(),
                dependencias.frequencias(),
                dependencias.relogio());
        var frequencia = new GerenciarFrequencia(
                dependencias.frequencias(),
                dependencias.atividades(),
                dependencias.eventos(),
                dependencias.inscricoes(),
                dependencias.usuarios(),
                geradorDeToken,
                dependencias.tokens(),
                dependencias.relogio());
        var avaliacao = new GerenciarAvaliacao(
                dependencias.avaliacoes(),
                dependencias.atividades(),
                dependencias.inscricoes(),
                dependencias.frequencias(),
                dependencias.relogio());
        var relatorios = new Relatorios(
                dependencias.inscricoes(),
                dependencias.frequencias(),
                dependencias.atividades(),
                dependencias.usuarios());

        new RotasDeIdentidade(sessoes, cadastrar, autenticar, atualizarDados).registrarEm(api);
        new RotasDeEvento(sessoes, eventos, programacao).registrarEm(api);
        new RotasDeInscricao(sessoes, inscricoes).registrarEm(api);
        new RotasDeFrequencia(sessoes, frequencia).registrarEm(api);
        new RotasDeAvaliacao(sessoes, avaliacao).registrarEm(api);
        new RotasDeRelatorio(sessoes, relatorios).registrarEm(api);

        return api;
    }

    public static void main(String[] argumentos) {
        int porta = Integer.parseInt(System.getProperty("api.porta", System.getenv()
                .getOrDefault("API_PORTA", "7070")));

        criar(Dependencias.doAmbiente()).start(porta);
    }
}
