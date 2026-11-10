package br.ueg.eventos.desktop;

import com.fasterxml.jackson.databind.JsonNode;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultCellEditor;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * A interface do organizador — decisão D-01 (Swing) e E-05 (o desktop é do Igor).
 *
 * <h2>Esta janela não sabe nenhuma regra</h2>
 *
 * <p>Ela não decide quem pode publicar, se há vaga, se o horário conflita ou quem está presente.
 * Cada botão manda uma requisição e mostra o que voltou — inclusive a mensagem de erro, que vem
 * escrita do servidor (RNF-07).</p>
 *
 * <p>Isso é o que torna a tela descartável no bom sentido: trocá-la inteira não muda
 * comportamento nenhum do sistema. E é também por que a seção 10.1 permite "interface
 * simplificada" — o que não pode ser simplificado está do outro lado do HTTP.</p>
 *
 * <h2>O que ela cobre</h2>
 *
 * <p>Os fluxos do organizador: criar e publicar evento (RF-04), cadastrar atividade (RF-05 a
 * RF-07, RF-13, RF-19), vincular pessoas (RF-08), gerar QR Code (RF-20), corrigir frequência
 * (RF-22), ver presença (RF-23), montar questionário e consolidar avaliação (RF-24, RF-25,
 * RF-28) e exportar os relatórios em CSV (RF-29 a RF-31).</p>
 *
 * <p>As quatro abas cobrem, de propósito, os quatro subdomínios da equipe. Não é organização
 * estética: {@code CoberturaDosSubdominiosTest} falha se alguma delas deixar de chamar a API do
 * seu subdomínio, porque uma tela que some leva junto a evidência de que o requisito é
 * <i>demonstrável</i> — e é isso que a seção 10.2 cobra.</p>
 */
public final class JanelaDoOrganizador extends JFrame {

    private final ClienteDaApi api;

    private final DefaultListModel<ItemDeEvento> modeloDeEventos = new DefaultListModel<>();
    private final JList<ItemDeEvento> listaDeEventos = new JList<>(modeloDeEventos);

    private final DefaultListModel<ItemDeAtividade> modeloDeAtividades = new DefaultListModel<>();
    private final JList<ItemDeAtividade> listaDeAtividades = new JList<>(modeloDeAtividades);

    private final DefaultTableModel modeloDePresenca =
            new DefaultTableModel(new Object[] {"Participante", "E-mail", "Situação", "Marcações"}, 0);

    private final DefaultTableModel modeloDePerguntas = new DefaultTableModel(
            new Object[] {"tipo", "enunciado", "obrigatória", "tamanho máx.", "escala mín.", "escala máx.", "opções (;)"},
            0);

    private final DefaultTableModel modeloDaConsolidacao =
            new DefaultTableModel(new Object[] {"Pergunta", "Resultado"}, 0);

    private final JLabel rodape = new JLabel("Não autenticado.");

    public JanelaDoOrganizador(ClienteDaApi api) {
        super("Plataforma de Gestão de Eventos — Organizador");
        this.api = api;

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(new Dimension(980, 640));
        setLocationRelativeTo(null);

        JTabbedPane abas = new JTabbedPane();
        abas.addTab("Eventos e programação", painelDeProgramacao());
        abas.addTab("Frequência", painelDeFrequencia());
        abas.addTab("Avaliação", painelDeAvaliacao());
        abas.addTab("Relatórios", painelDeRelatorios());

        add(barraSuperior(), BorderLayout.NORTH);
        add(abas, BorderLayout.CENTER);
        add(rodapeInformativo(), BorderLayout.SOUTH);

        listaDeEventos.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listaDeEventos.addListSelectionListener(evento -> {
            if (!evento.getValueIsAdjusting()) {
                carregarAtividades();
            }
        });
    }

    // ------------------------------------------------------------------ topo

    private JPanel barraSuperior() {
        JTextField email = new JTextField("carlos.ferreira@ueg.br", 18);
        JPasswordField senha = new JPasswordField(14);
        JButton entrar = new JButton("Entrar");

        entrar.addActionListener(acao -> comTratamento(() -> {
            JsonNode sessao = api.post("/api/sessao", Map.of(
                    "email", email.getText().trim(),
                    "senha", new String(senha.getPassword())));

            rodape.setText("Autenticado como " + sessao.get("nome").asText()
                    + " (" + sessao.get("perfil").asText() + ")");
            carregarEventos();
        }));

        JPanel barra = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        barra.add(new JLabel("E-mail:"));
        barra.add(email);
        barra.add(new JLabel("Senha:"));
        barra.add(senha);
        barra.add(entrar);
        return barra;
    }

    private JPanel rodapeInformativo() {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        painel.setBorder(BorderFactory.createEmptyBorder(0, 4, 4, 4));
        painel.add(rodape);
        return painel;
    }

    // ------------------------------------------------------------------ RF-04 a RF-13

    private JPanel painelDeProgramacao() {
        JPanel acoesDoEvento = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));

        JTextField titulo = new JTextField("Semana de Sistemas de Informação", 26);
        JTextField descricao = new JTextField("Minicursos, palestras e mesas da graduação.", 34);
        JTextField inicio = new JTextField("2026-10-20T08:00:00-03:00[America/Sao_Paulo]", 30);
        JTextField fim = new JTextField("2026-10-22T18:00:00-03:00[America/Sao_Paulo]", 30);
        JComboBox<String> modalidade = new JComboBox<>(new String[] {"PRESENCIAL", "ONLINE", "HIBRIDO"});
        JTextField local = new JTextField("Campus Central", 22);

        // RF-04: os campos do evento vao juntos na criacao e na edicao, entao o corpo e o mesmo.
        java.util.function.Supplier<Map<String, Object>> corpoDoEvento = () -> {
            Map<String, Object> corpo = new LinkedHashMap<>();
            corpo.put("titulo", titulo.getText().trim());
            corpo.put("descricao", descricao.getText().trim());
            corpo.put("inicio", inicio.getText().trim());
            corpo.put("fim", fim.getText().trim());
            corpo.put("modalidade", modalidade.getSelectedItem());
            corpo.put("local", local.getText().trim());
            return corpo;
        };

        JButton criar = new JButton("Criar evento");
        criar.addActionListener(acao -> comTratamento(() -> {
            api.post("/api/eventos", corpoDoEvento.get());
            carregarEventos();
        }));

        // RF-04 pede "criar, EDITAR, consultar e encerrar". O que muda depois de publicado quem
        // decide e o agregado -- esta tela manda tudo e mostra a recusa que vier.
        JButton salvar = new JButton("Salvar alterações");
        salvar.addActionListener(acao -> comTratamento(() -> {
            api.put("/api/eventos/" + eventoSelecionado().id(), corpoDoEvento.get());
            rodape.setText("Evento atualizado. Depois de publicado, só título e descrição mudam.");
            carregarEventos();
        }));

        JButton publicar = new JButton("Publicar");
        publicar.addActionListener(acao -> comTratamento(() -> {
            api.post("/api/eventos/" + eventoSelecionado().id() + "/publicacao", Map.of());
            carregarEventos();
        }));

        JButton encerrar = new JButton("Encerrar");
        encerrar.addActionListener(acao -> comTratamento(() -> {
            api.post("/api/eventos/" + eventoSelecionado().id() + "/encerramento", Map.of());
            carregarEventos();
        }));

        JPanel linhaUm = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        linhaUm.add(new JLabel("Título:"));
        linhaUm.add(titulo);
        linhaUm.add(new JLabel("Descrição:"));
        linhaUm.add(descricao);

        JPanel linhaDois = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        linhaDois.add(new JLabel("Início:"));
        linhaDois.add(inicio);
        linhaDois.add(new JLabel("Fim:"));
        linhaDois.add(fim);

        JPanel linhaTres = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        linhaTres.add(new JLabel("Modalidade:"));
        linhaTres.add(modalidade);
        linhaTres.add(new JLabel("Local:"));
        linhaTres.add(local);
        linhaTres.add(criar);
        linhaTres.add(salvar);
        linhaTres.add(publicar);
        linhaTres.add(encerrar);

        acoesDoEvento.setLayout(new BoxLayout(acoesDoEvento, BoxLayout.Y_AXIS));
        acoesDoEvento.add(linhaUm);
        acoesDoEvento.add(linhaDois);
        acoesDoEvento.add(linhaTres);

        JSplitPane divisao = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT,
                comTitulo(new JScrollPane(listaDeEventos), "Meus eventos (RF-06)"),
                comTitulo(new JScrollPane(listaDeAtividades), "Programação (RF-11)"));
        divisao.setDividerLocation(360);

        JPanel rodapeDaAba = new JPanel(new BorderLayout());
        rodapeDaAba.add(formularioDeAtividade(), BorderLayout.CENTER);
        rodapeDaAba.add(formularioDeVinculo(), BorderLayout.SOUTH);

        JPanel painel = new JPanel(new BorderLayout());
        painel.add(acoesDoEvento, BorderLayout.NORTH);
        painel.add(divisao, BorderLayout.CENTER);
        painel.add(rodapeDaAba, BorderLayout.SOUTH);
        return painel;
    }

    /**
     * RF-08 — vincular uma pessoa à atividade selecionada, com o papel que ela cumpre.
     *
     * <p>O papel vem de uma lista fechada porque {@code PapelNaAtividade} é um enum: digitar
     * livremente só produziria 400 do servidor. A tela oferece o que existe; quem valida
     * continua sendo o domínio.</p>
     */
    private JPanel formularioDeVinculo() {
        JTextField pessoa = new JTextField(32);
        JComboBox<String> papel = new JComboBox<>(new String[] {"PALESTRANTE", "APRESENTADOR"});

        JButton vincular = new JButton("Vincular pessoa (RF-08)");
        vincular.addActionListener(acao -> comTratamento(() -> {
            api.post("/api/atividades/" + atividadeSelecionada().id() + "/vinculos", Map.of(
                    "pessoaId", pessoa.getText().trim(),
                    "papel", String.valueOf(papel.getSelectedItem())));

            rodape.setText("Pessoa vinculada como " + papel.getSelectedItem() + ".");
            carregarAtividades();
        }));

        JTextField novoLimite = new JTextField(6);
        JButton definirVagas = new JButton("Definir limite de vagas (RF-13)");
        definirVagas.addActionListener(acao -> comTratamento(() -> {
            api.put("/api/atividades/" + atividadeSelecionada().id() + "/vagas",
                    java.util.Collections.singletonMap("limiteDeVagas", limiteInformado(novoLimite)));

            rodape.setText(novoLimite.getText().isBlank()
                    ? "Controle de vagas desligado nesta atividade."
                    : "Limite definido em " + novoLimite.getText().trim() + " vaga(s).");
            carregarAtividades();
        }));

        JPanel grade = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        grade.add(new JLabel("Pessoa (id):"));
        grade.add(pessoa);
        grade.add(new JLabel("Papel:"));
        grade.add(papel);
        grade.add(vincular);
        grade.add(new JLabel("   Vagas:"));
        grade.add(novoLimite);
        grade.add(definirVagas);

        return comTitulo(grade, "Atividade selecionada: pessoas (RF-08) e vagas (RF-13)");
    }

    /**
     * O que o campo de vagas manda para a API.
     *
     * <p>Campo vazio vira {@code null}, e {@code null} desliga o controle — que é o padrão de
     * RF-13. Mandar zero seria uma atividade sem nenhuma vaga, que é coisa diferente e que o
     * domínio recusa.</p>
     */
    private static Integer limiteInformado(JTextField campo) {
        String texto = campo.getText().trim();
        return texto.isEmpty() ? null : Integer.valueOf(texto);
    }

    private JPanel formularioDeAtividade() {
        Map<String, JTextField> campos = new LinkedHashMap<>();
        campos.put("titulo", new JTextField("Arquitetura hexagonal na prática"));
        campos.put("tipo", new JTextField("Minicurso"));
        campos.put("inicio", new JTextField("2026-10-20T09:00:00-03:00[America/Sao_Paulo]"));
        campos.put("fim", new JTextField("2026-10-20T11:00:00-03:00[America/Sao_Paulo]"));
        campos.put("local", new JTextField("Laboratório 3"));
        campos.put("trilha", new JTextField("Engenharia de Software"));
        campos.put("categoria", new JTextField("Intermediário"));

        JComboBox<String> criterio =
                new JComboBox<>(new String[] {"CHECK_IN_UNICO", "ENTRADA_E_SAIDA", "VALIDACAO_MANUAL"});

        // RF-13. Vazio significa "sem controle de vagas", que e o padrao -- por isso o campo
        // nasce vazio em vez de com um numero qualquer.
        JTextField limiteDeVagas = new JTextField();

        JPanel grade = new JPanel(new GridLayout(0, 4, 6, 6));
        campos.forEach((nome, campo) -> {
            grade.add(new JLabel(nome + ":"));
            grade.add(campo);
        });
        grade.add(new JLabel("critério de presença (RF-19):"));
        grade.add(criterio);
        grade.add(new JLabel("limite de vagas (RF-13, vazio = sem limite):"));
        grade.add(limiteDeVagas);

        JButton cadastrar = new JButton("Cadastrar atividade (RF-05 a RF-07)");
        cadastrar.addActionListener(acao -> comTratamento(() -> {
            Map<String, Object> corpo = new LinkedHashMap<>();
            campos.forEach((nome, campo) -> corpo.put(nome, campo.getText().trim()));
            corpo.put("criterioDePresenca", criterio.getSelectedItem());
            corpo.put("limiteDeVagas", limiteInformado(limiteDeVagas));

            api.post("/api/eventos/" + eventoSelecionado().id() + "/atividades", corpo);
            carregarAtividades();
        }));
        grade.add(new JLabel());
        grade.add(cadastrar);

        return comTitulo(grade, "Nova atividade");
    }

    // ------------------------------------------------------------------ RF-20 a RF-23

    private JPanel painelDeFrequencia() {
        JTextField valorDoToken = new JTextField(28);
        JTextField validadeDoToken = new JTextField(28);
        JTextField participante = new JTextField(28);
        JTextField motivo = new JTextField("Leitor indisponível na sala", 28);

        JButton gerar = new JButton("Gerar QR Code (RF-20)");
        gerar.addActionListener(acao -> comTratamento(() -> {
            JsonNode token = api.post(
                    "/api/atividades/" + atividadeSelecionada().id() + "/token",
                    Map.of("minutosDeValidade", 30));

            valorDoToken.setText(token.get("valor").asText());
            validadeDoToken.setText(token.get("expiraEm").asText());

            // A validade e exibida para o organizador saber ate quando projetar o QR Code. Ela
            // NAO e enviada de volta na leitura: quem a guarda e o servidor (D-05).
            rodape.setText("Token gerado. É opaco (RN-10), vale 30 minutos e a validade fica no"
                    + " servidor — quem lê manda só o valor.");
        }));

        JButton corrigir = new JButton("Lançar/corrigir manualmente (RF-22)");
        corrigir.addActionListener(acao -> comTratamento(() -> {
            api.post("/api/atividades/" + atividadeSelecionada().id() + "/frequencia/correcao", Map.of(
                    "participanteId", participante.getText().trim(),
                    "tipo", "VALIDACAO_MANUAL",
                    "motivo", motivo.getText().trim()));

            rodape.setText("Correção registrada. A marcação anterior permanece (RN-12).");
            carregarPresenca();
        }));

        JButton atualizar = new JButton("Ver presença (RF-23)");
        atualizar.addActionListener(acao -> comTratamento(this::carregarPresenca));

        JPanel acoes = new JPanel();
        acoes.setLayout(new BoxLayout(acoes, BoxLayout.Y_AXIS));
        acoes.add(linha("Token (projete este valor):", valorDoToken));
        acoes.add(linha("Vale até (informativo):", validadeDoToken));
        acoes.add(linha("Participante (id):", participante));
        acoes.add(linha("Motivo:", motivo));
        acoes.add(linha(gerar, corrigir, atualizar));

        JPanel painel = new JPanel(new BorderLayout());
        painel.add(acoes, BorderLayout.NORTH);
        painel.add(comTitulo(new JScrollPane(new JTable(modeloDePresenca)), "Presença na atividade"),
                BorderLayout.CENTER);
        return painel;
    }

    // ------------------------------------------------------------------ RF-24, RF-25 e RF-28

    /**
     * A aba de avaliacao: montar o questionario e ler o consolidado.
     *
     * <h2>Por que a tabela tem uma coluna por parametro de todos os tipos</h2>
     *
     * <p>As tres perguntas tem configuracoes diferentes: texto tem tamanho maximo, escala tem
     * minimo e maximo, escolha unica tem opcoes. A tabela mostra todas as colunas e usa a que o
     * tipo exigir; as outras ficam vazias e sao ignoradas ao montar o corpo.</p>
     *
     * <p>Esconder e mostrar colunas conforme o tipo seria mais bonito e teria um preco: a tela
     * passaria a saber quais parametros cada tipo aceita, uma regra que hoje vive em
     * {@code PerguntaTexto}, {@code PerguntaEscala} e {@code PerguntaEscolhaUnica}. No dia em que
     * um tipo ganhasse um parametro, a tela estaria errada sem ninguem perceber.</p>
     */
    private JPanel painelDeAvaliacao() {
        JTextField titulo = new JTextField("Avaliacao do minicurso", 26);
        JTextField instrucoes = new JTextField("Responda pensando na atividade que voce assistiu.", 40);
        // A janela padrao e "de agora ate daqui a uma semana", e nao uma data fixa.
        //
        // Com data fixa o formulario envelhece: o valor que estava certo quando foi escrito vira
        // uma janela FECHADA alguns dias depois, e quem clicasse em "Criar questionario" montaria
        // um questionario que ninguem consegue responder -- sem nenhum erro na tela.
        JTextField janelaInicio = new JTextField(
                java.time.LocalDateTime.now().withNano(0).withSecond(0).toString(), 20);
        JTextField janelaFim = new JTextField(
                java.time.LocalDateTime.now().plusDays(7).withNano(0).withSecond(0).toString(), 20);

        JComboBox<String> identificacao = new JComboBox<>(new String[] {"ANONIMA", "IDENTIFICADA"});
        JComboBox<String> edicao =
                new JComboBox<>(new String[] {"BLOQUEIA_NOVA_TENTATIVA", "SUBSTITUI_ANTERIOR"});

        JTable perguntas = new JTable(modeloDePerguntas);
        perguntas.getColumnModel().getColumn(0).setCellEditor(new DefaultCellEditor(
                new JComboBox<>(new String[] {"TEXTO", "ESCALA", "ESCOLHA_UNICA"})));
        preencherPerguntasDeExemplo();

        JButton acrescentar = new JButton("+ pergunta");
        acrescentar.addActionListener(acao ->
                modeloDePerguntas.addRow(new Object[] {"TEXTO", "", "true", "500", "", "", ""}));

        JButton remover = new JButton("- pergunta");
        remover.addActionListener(acao -> {
            int linha = perguntas.getSelectedRow();
            if (linha >= 0) {
                modeloDePerguntas.removeRow(linha);
            }
        });

        JButton criar = new JButton("Criar questionario (RF-24, RF-25)");
        criar.addActionListener(acao -> comTratamento(() -> {
            if (perguntas.isEditing()) {
                perguntas.getCellEditor().stopCellEditing();
            }

            Map<String, Object> corpo = new LinkedHashMap<>();
            corpo.put("titulo", titulo.getText().trim());
            corpo.put("instrucoes", instrucoes.getText().trim());
            corpo.put("politicaDeIdentificacao", String.valueOf(identificacao.getSelectedItem()));
            corpo.put("politicaDeEdicao", String.valueOf(edicao.getSelectedItem()));
            corpo.put("janelaInicio", janelaInicio.getText().trim());
            corpo.put("janelaFim", janelaFim.getText().trim());
            corpo.put("perguntas", perguntasInformadas());

            api.post("/api/atividades/" + atividadeSelecionada().id() + "/questionario", corpo);
            rodape.setText("Questionario criado com " + modeloDePerguntas.getRowCount() + " pergunta(s).");
        }));

        JButton consolidar = new JButton("Consolidar a atividade (RF-28)");
        consolidar.addActionListener(acao -> comTratamento(() ->
                mostrarConsolidado(api.get(
                        "/api/atividades/" + atividadeSelecionada().id() + "/consolidacao"))));

        JButton consolidarEvento = new JButton("Consolidar o evento inteiro (RF-28)");
        consolidarEvento.addActionListener(acao -> comTratamento(() -> {
            JsonNode consolidados = api.get("/api/eventos/" + eventoSelecionado().id() + "/consolidacao");

            modeloDaConsolidacao.setRowCount(0);
            consolidados.forEach(consolidado -> {
                modeloDaConsolidacao.addRow(new Object[] {
                        "--- " + consolidado.get("atividade").asText() + " ---",
                        consolidado.get("totalDeSubmissoesValidas").asInt() + " submissao(oes)"});
                consolidado.get("resumos").forEach(resumo -> modeloDaConsolidacao.addRow(new Object[] {
                        resumo.get("enunciado").asText(), resumo.get("apresentacao").asText()}));
            });
            rodape.setText("Consolidacao do evento: " + consolidados.size() + " questionario(s).");
        }));

        JPanel cabecalho = new JPanel();
        cabecalho.setLayout(new BoxLayout(cabecalho, BoxLayout.Y_AXIS));
        cabecalho.add(linha("Titulo:", titulo));
        cabecalho.add(linha("Instrucoes:", instrucoes));
        cabecalho.add(linha("Janela - inicio:", janelaInicio));
        cabecalho.add(linha("Janela - fim:", janelaFim));

        JPanel politicas = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        politicas.add(new JLabel("Identificacao (RN-15):"));
        politicas.add(identificacao);
        politicas.add(new JLabel("Reenvio (RF-27):"));
        politicas.add(edicao);
        politicas.add(acrescentar);
        politicas.add(remover);
        cabecalho.add(politicas);
        cabecalho.add(linha(criar, consolidar, consolidarEvento));

        JSplitPane divisao = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                comTitulo(new JScrollPane(perguntas), "Perguntas (RF-25: texto, escala e escolha unica)"),
                comTitulo(new JScrollPane(new JTable(modeloDaConsolidacao)), "Consolidado (RF-28)"));
        divisao.setDividerLocation(200);

        JPanel painel = new JPanel(new BorderLayout());
        painel.add(comTitulo(cabecalho, "Novo questionario"), BorderLayout.NORTH);
        painel.add(divisao, BorderLayout.CENTER);
        return painel;
    }

    /** Uma de cada tipo: e o jeito mais curto de demonstrar RF-25 numa apresentacao. */
    private void preencherPerguntasDeExemplo() {
        modeloDePerguntas.setRowCount(0);
        modeloDePerguntas.addRow(new Object[] {
                "ESCALA", "Como voce avalia a atividade?", "true", "", "1", "5", ""});
        modeloDePerguntas.addRow(new Object[] {
                "ESCOLHA_UNICA", "O tempo foi adequado?", "true", "", "", "",
                "Curto demais;Adequado;Longo demais"});
        modeloDePerguntas.addRow(new Object[] {
                "TEXTO", "O que faria a atividade melhorar?", "false", "500", "", "", ""});
    }

    /**
     * Traduz a tabela no formato que {@code RotasDeAvaliacao.PedidoDePergunta} espera.
     *
     * <p>Campo vazio vira {@code null}, e nao zero nem texto vazio: {@code null} e o que a borda
     * da API le como "nao informado". Mandar zero num tamanho maximo criaria uma pergunta de
     * texto que nenhuma resposta satisfaz.</p>
     */
    private List<Map<String, Object>> perguntasInformadas() {
        List<Map<String, Object>> informadas = new ArrayList<>();

        for (int linha = 0; linha < modeloDePerguntas.getRowCount(); linha++) {
            Map<String, Object> pergunta = new LinkedHashMap<>();
            pergunta.put("tipo", textoDaCelula(linha, 0));
            pergunta.put("enunciado", textoDaCelula(linha, 1));
            pergunta.put("obrigatoria", Boolean.parseBoolean(textoDaCelula(linha, 2)));
            pergunta.put("tamanhoMaximo", inteiroDaCelula(linha, 3));
            pergunta.put("escalaMinimo", inteiroDaCelula(linha, 4));
            pergunta.put("escalaMaximo", inteiroDaCelula(linha, 5));

            String opcoes = textoDaCelula(linha, 6);
            pergunta.put("opcoes", opcoes.isBlank() ? List.of() : List.of(opcoes.split(";")));

            informadas.add(pergunta);
        }
        return informadas;
    }

    private void mostrarConsolidado(JsonNode consolidado) {
        modeloDaConsolidacao.setRowCount(0);
        modeloDaConsolidacao.addRow(new Object[] {"Questionario", consolidado.get("questionario").asText()});
        modeloDaConsolidacao.addRow(new Object[] {
                "Submissoes validas", consolidado.get("totalDeSubmissoesValidas").asText()});
        modeloDaConsolidacao.addRow(new Object[] {"Identificacao", consolidado.get("identificacao").asText()});

        consolidado.get("resumos").forEach(resumo -> modeloDaConsolidacao.addRow(new Object[] {
                resumo.get("enunciado").asText(), resumo.get("apresentacao").asText()}));

        rodape.setText(consolidado.get("vazio").asBoolean()
                ? "Ainda nao ha submissao valida. O consolidado veio vazio, e isso e um resultado."
                : "Consolidacao pronta.");
    }

    private String textoDaCelula(int linha, int coluna) {
        Object valor = modeloDePerguntas.getValueAt(linha, coluna);
        return valor == null ? "" : valor.toString().trim();
    }

    private Integer inteiroDaCelula(int linha, int coluna) {
        String valor = textoDaCelula(linha, coluna);
        return valor.isBlank() ? null : Integer.valueOf(valor);
    }

    // ------------------------------------------------------------------ RF-29 a RF-31

    private JPanel painelDeRelatorios() {
        DefaultTableModel modelo =
                new DefaultTableModel(new Object[] {"Participante", "E-mail", "Atividade", "Situação"}, 0);

        JButton inscritos = new JButton("Relatório de inscritos (RF-29)");
        inscritos.addActionListener(acao -> comTratamento(() -> {
            JsonNode relatorio = api.get("/api/relatorios/inscritos?evento=" + eventoSelecionado().id());

            // A mesma tabela serve aos dois relatorios, entao o cabecalho e reposto a cada
            // consulta -- caso contrario o de inscritos herdaria a coluna "Marcações".
            modelo.setColumnIdentifiers(
                    new Object[] {"Participante", "E-mail", "Atividade", "Situação"});
            modelo.setRowCount(0);
            relatorio.get("linhas").forEach(linha -> modelo.addRow(new Object[] {
                    linha.get("participante").asText(),
                    linha.get("email").asText(),
                    linha.get("atividade").asText(),
                    linha.get("situacao").asText()}));

            // RF-29: as totalizacoes vao para o rodape, e nao viram linha da tabela -- linha de
            // total dentro dos dados atrapalha quem ordenar a coluna.
            StringBuilder resumo = new StringBuilder(relatorio.get("total").asText() + " inscrito(s)");
            relatorio.get("porSituacao").fields().forEachRemaining(situacao ->
                    resumo.append("  ·  ").append(situacao.getKey()).append(": ").append(situacao.getValue().asInt()));
            rodape.setText(resumo.toString());
        }));

        JButton exportar = new JButton("Exportar CSV (RF-31)");
        exportar.addActionListener(acao -> comTratamento(() -> {
            String csv = api.texto("/api/relatorios/inscritos.csv?evento=" + eventoSelecionado().id());
            salvar(csv, "inscritos.csv");
        }));

        // RF-30: apresentar na tela, nao so exportar. A rota JSON ja existia e nenhuma
        // interface a consumia.
        JButton frequencia = new JButton("Relatório de frequência (RF-30)");
        frequencia.addActionListener(acao -> comTratamento(() -> {
            JsonNode linhas = api.get(
                    "/api/relatorios/frequencia?atividade=" + atividadeSelecionada().id());

            modelo.setColumnIdentifiers(
                    new Object[] {"Participante", "E-mail", "Atividade", "Situação", "Marcações"});
            modelo.setRowCount(0);
            linhas.forEach(linha -> modelo.addRow(new Object[] {
                    linha.get("participante").asText(),
                    linha.get("email").asText(),
                    linha.get("atividade").asText(),
                    linha.get("situacao").asText(),
                    linha.get("marcacoes").asInt()}));

            rodape.setText(linhas.size() + " registro(s) de frequência.");
        }));

        JButton exportarFrequencia = new JButton("Exportar frequência em CSV (RF-30)");
        exportarFrequencia.addActionListener(acao -> comTratamento(() -> {
            String csv = api.texto(
                    "/api/relatorios/frequencia.csv?atividade=" + atividadeSelecionada().id());
            salvar(csv, "frequencia.csv");
        }));

        JPanel acoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        acoes.add(inscritos);
        acoes.add(exportar);
        acoes.add(frequencia);
        acoes.add(exportarFrequencia);

        JPanel painel = new JPanel(new BorderLayout());
        painel.add(acoes, BorderLayout.NORTH);
        painel.add(new JScrollPane(new JTable(modelo)), BorderLayout.CENTER);
        return painel;
    }

    /**
     * Grava o CSV como o servidor o mandou, byte a byte.
     *
     * <p>Escrever com {@code StandardCharsets.UTF_8} e sem reprocessar o texto é o que preserva o
     * BOM que {@code ExportadorCsv} colocou. Reescrever o arquivo com a codificação padrão da
     * máquina — que no Windows costuma ser windows-1252 — quebraria os acentos exatamente no
     * arquivo que RF-31 manda ser portátil.</p>
     */
    private void salvar(String csv, String nomeSugerido) throws IOException {
        JFileChooser seletor = new JFileChooser();
        seletor.setSelectedFile(new java.io.File(nomeSugerido));

        if (seletor.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            Path destino = seletor.getSelectedFile().toPath();
            Files.writeString(destino, csv, StandardCharsets.UTF_8);
            rodape.setText("CSV salvo em " + destino + " (UTF-8 com BOM).");
        }
    }

    // ------------------------------------------------------------------ carga

    private void carregarEventos() {
        JsonNode eventos = api.get("/api/meus-eventos");

        modeloDeEventos.clear();
        eventos.forEach(evento -> modeloDeEventos.addElement(new ItemDeEvento(
                evento.get("id").asText(),
                evento.get("titulo").asText(),
                ZonedDateTime.parse(evento.get("inicio").asText()).toLocalDate().toString(),
                evento.get("situacao").asText())));

        if (!modeloDeEventos.isEmpty()) {
            listaDeEventos.setSelectedIndex(0);
        }
    }

    private void carregarAtividades() {
        comTratamento(() -> {
            ItemDeEvento evento = listaDeEventos.getSelectedValue();
            modeloDeAtividades.clear();
            if (evento == null) {
                return;
            }
            // /api/meus-eventos/{id}/atividades, e nao a rota publica: esta janela e do
            // organizador e precisa enxergar evento em RASCUNHO. Com a rota publica, cadastrar
            // uma atividade funcionava e conferi-la devolvia 404 sobre o proprio evento.
            JsonNode atividades = api.get("/api/meus-eventos/" + evento.id() + "/atividades");
            atividades.forEach(atividade -> modeloDeAtividades.addElement(new ItemDeAtividade(
                    atividade.get("id").asText(),
                    atividade.get("titulo").asText(),
                    atividade.get("local").asText())));
        });
    }

    private void carregarPresenca() {
        JsonNode situacoes = api.get("/api/atividades/" + atividadeSelecionada().id() + "/frequencia");

        modeloDePresenca.setRowCount(0);
        situacoes.forEach(linha -> modeloDePresenca.addRow(new Object[] {
                linha.get("participanteId").asText(), "", linha.get("situacao").asText(), ""}));
    }

    // ------------------------------------------------------------------ apoio

    private ItemDeEvento eventoSelecionado() {
        ItemDeEvento evento = listaDeEventos.getSelectedValue();
        if (evento == null) {
            throw new IllegalStateException("Selecione um evento na lista.");
        }
        return evento;
    }

    private ItemDeAtividade atividadeSelecionada() {
        ItemDeAtividade atividade = listaDeAtividades.getSelectedValue();
        if (atividade == null) {
            throw new IllegalStateException("Selecione uma atividade na programação.");
        }
        return atividade;
    }

    /**
     * Executa a ação e transforma qualquer falha em caixa de mensagem.
     *
     * <p>A mensagem exibida é a que veio da API — a tela não reescreve texto de erro, porque
     * reescrever significaria manter duas versões do mesmo aviso, e elas divergiriam.</p>
     */
    private void comTratamento(AcaoQuePodeFalhar acao) {
        try {
            acao.executar();
        } catch (ClienteDaApi.FalhaDaApi falha) {
            JOptionPane.showMessageDialog(
                    this, falha.getMessage(), "Erro " + falha.status(), JOptionPane.WARNING_MESSAGE);
        } catch (Exception falha) {
            JOptionPane.showMessageDialog(
                    this, falha.getMessage(), "Erro", JOptionPane.WARNING_MESSAGE);
        }
    }

    @FunctionalInterface
    private interface AcaoQuePodeFalhar {
        void executar() throws Exception;
    }

    private static JPanel linha(String rotulo, JTextField campo) {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        painel.add(new JLabel(rotulo));
        painel.add(campo);
        return painel;
    }

    private static JPanel linha(JButton... botoes) {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        List<JButton> lista = new ArrayList<>(List.of(botoes));
        lista.forEach(painel::add);
        painel.add(Box.createHorizontalGlue());
        return painel;
    }

    private static JPanel comTitulo(java.awt.Component componente, String titulo) {
        JPanel painel = new JPanel(new BorderLayout());
        painel.setBorder(BorderFactory.createTitledBorder(titulo));
        painel.add(componente, BorderLayout.CENTER);
        return painel;
    }

    /** O que a lista mostra de um evento. {@code toString} é o que o Swing desenha. */
    record ItemDeEvento(String id, String titulo, String data, String situacao) {
        @Override
        public String toString() {
            return titulo + "  ·  " + data + "  ·  " + situacao;
        }
    }

    record ItemDeAtividade(String id, String titulo, String local) {
        @Override
        public String toString() {
            return titulo + "  ·  " + local;
        }
    }

    public static void main(String[] argumentos) {
        SwingUtilities.invokeLater(
                () -> new JanelaDoOrganizador(ClienteDaApi.doAmbiente()).setVisible(true));
    }
}
