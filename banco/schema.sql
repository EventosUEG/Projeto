-- =====================================================================
-- Plataforma de Gestão de Eventos — esquema relacional
-- Tarefa A-9 · decisão D-03 (MariaDB 12.2) · 12/09/2026
--
-- COMO EXECUTAR
--   mysql -u root -p < banco/schema.sql
--   mysql -u root -p plataforma_eventos < banco/dados-demonstracao.sql
--
-- O script é reexecutável: os DROP condicionais vêm na ordem inversa das
-- dependências, então rodá-lo duas vezes seguidas em banco limpo não dá erro.
--
-- PRINCÍPIO QUE GOVERNA ESTE ARQUIVO
--   As tabelas espelham os agregados que existem em `dominio/`. Nenhuma tabela
--   foi inventada, e nenhuma restrição contradiz uma invariante do domínio.
--   Onde uma regra NÃO pode ser expressa fielmente em SQL, isso está escrito —
--   em vez de aproximada por uma restrição que proibiria algo legítimo.
--
--   Identificadores usam o tipo UUID nativo do MariaDB, coerente com
--   `comum.IdUsuario`, `comum.IdEvento`, `comum.IdAtividade` e
--   `inscricao.IdInscricao`, que são records sobre java.util.UUID.
-- =====================================================================

CREATE DATABASE IF NOT EXISTS plataforma_eventos
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE plataforma_eventos;

-- ---------------------------------------------------------------------
-- Remoção na ordem inversa das dependências
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS resposta;
DROP TABLE IF EXISTS submissao;
DROP TABLE IF EXISTS pergunta_opcao;
DROP TABLE IF EXISTS pergunta;
DROP TABLE IF EXISTS questionario;
DROP TABLE IF EXISTS consumo_de_token;
DROP TABLE IF EXISTS token_frequencia;
DROP TABLE IF EXISTS registro_frequencia;
DROP TABLE IF EXISTS historico_frequencia;
DROP TABLE IF EXISTS inscricao;
DROP TABLE IF EXISTS atividade_vinculo;
DROP TABLE IF EXISTS atividade;
DROP TABLE IF EXISTS evento;
DROP TABLE IF EXISTS credencial;
DROP TABLE IF EXISTS usuario;

-- =====================================================================
-- USUÁRIO — pacote `dominio.usuario` (Augusto)
-- =====================================================================

-- `usuario.Usuario` é sealed e permite Participante, Organizador e Administrador.
-- As três subclasses não têm estado próprio: diferem só em `perfil()` e em
-- `podeExecutar(OperacaoProtegida)`. Por isso uma tabela com coluna de perfil, e
-- não três tabelas nem herança mapeada — o que varia é comportamento, e
-- comportamento não se persiste.
CREATE TABLE usuario (
    id     UUID         NOT NULL,
    nome   VARCHAR(120) NOT NULL,
    email  VARCHAR(254) NOT NULL,
    perfil ENUM('PARTICIPANTE', 'ORGANIZADOR', 'ADMINISTRADOR') NOT NULL,

    CONSTRAINT pk_usuario PRIMARY KEY (id),

    -- RN-01: e-mail único. Aqui a restrição é fiel — não existe caso legítimo de
    -- dois usuários com o mesmo e-mail. A regra continua morando no caso de uso
    -- (tarefa A-8, via UsuarioRepository.existePorEmail); este índice é rede de
    -- segurança do dado, e é o que impede duplicata em inserção concorrente.
    CONSTRAINT uq_usuario_email UNIQUE (email),

    CONSTRAINT ck_usuario_nome  CHECK (CHAR_LENGTH(TRIM(nome)) > 0),
    CONSTRAINT ck_usuario_email CHECK (email LIKE '%_@_%.__%')
) ENGINE = InnoDB;

-- Tarefa A-7. Tabela separada de `usuario` de propósito: RNF-05 exige que a senha
-- nunca circule em texto aberto, e a maneira mais simples de garantir isso é que a
-- consulta de usuário não tenha como trazê-la. `UsuarioRepository` não conhece
-- esta tabela; a porta de credencial (A-7) é a única que a lê.
CREATE TABLE credencial (
    usuario_id    UUID         NOT NULL,
    senha_hash    VARCHAR(255) NOT NULL,
    algoritmo     VARCHAR(30)  NOT NULL,
    atualizado_em DATETIME(6)  NOT NULL,

    CONSTRAINT pk_credencial PRIMARY KEY (usuario_id),
    CONSTRAINT fk_credencial_usuario FOREIGN KEY (usuario_id)
        REFERENCES usuario (id) ON DELETE CASCADE,

    -- Não há coluna `senha`. A ausência é a restrição.
    CONSTRAINT ck_credencial_hash CHECK (CHAR_LENGTH(senha_hash) >= 40)
) ENGINE = InnoDB;

-- =====================================================================
-- EVENTO — pacote `dominio.evento` (Augusto)
-- =====================================================================

-- `evento.PeriodoDoEvento` exige que início e fim usem o MESMO fuso horário.
-- Uma coluna `fuso` única, em vez de uma por extremidade, torna essa invariante
-- estrutural: não existe estado no banco capaz de violá-la.
-- RF-04 pede que o organizador mantenha "titulo, descricao, periodo, local/modalidade,
-- estado e regras gerais". Ate 13/09/2026 esta tabela tinha periodo e estado, e mais nada:
-- o site exibia cada evento como "Evento de 20/10/2026", porque a data era tudo o que havia.
--
-- `local` e NULL quando a modalidade nao exige -- quem decide isso e
-- `ModalidadeDoEvento.exigeLocal()`, no dominio. O CHECK abaixo repete a regra no banco, para
-- que nenhuma escrita fora da aplicacao crie um presencial sem lugar.
CREATE TABLE evento (
    id              UUID         NOT NULL,
    organizador_id  UUID         NOT NULL,
    titulo          VARCHAR(200) NOT NULL,
    descricao       TEXT         NOT NULL,
    periodo_inicio  DATETIME(6)  NOT NULL,
    periodo_fim     DATETIME(6)  NOT NULL,
    periodo_fuso    VARCHAR(64)  NOT NULL,
    modalidade      ENUM('PRESENCIAL', 'ONLINE', 'HIBRIDO') NOT NULL,
    local           VARCHAR(200) NULL,

    -- RF-04, "regras gerais". Duas configuracoes que o evento impoe a quem se inscreve:
    --   RF-13 - o organizador define se basta inscrever-se no evento, se pode escolher
    --           atividades, ou se escolher e obrigatorio;
    --   RF-15 - quantas horas antes do inicio o cancelamento ainda vale. E relativo, e nao
    --           uma data: mudar o periodo do evento moveria o prazo junto, sem ninguem
    --           precisar lembrar de ajusta-lo. Zero significa "ate o inicio".
    politica_inscricao ENUM('SOMENTE_EVENTO', 'EVENTO_COM_ESCOLHA_DE_ATIVIDADES', 'POR_ATIVIDADE')
                       NOT NULL DEFAULT 'EVENTO_COM_ESCOLHA_DE_ATIVIDADES',
    antecedencia_cancelamento_horas INT NOT NULL DEFAULT 48,
    situacao        ENUM('RASCUNHO', 'PUBLICADO', 'ENCERRADO') NOT NULL,

    CONSTRAINT pk_evento PRIMARY KEY (id),
    CONSTRAINT fk_evento_organizador FOREIGN KEY (organizador_id)
        REFERENCES usuario (id),

    -- PeriodoDoEvento: "o fim do evento não pode ser anterior ao início".
    CONSTRAINT ck_evento_periodo CHECK (periodo_fim >= periodo_inicio),

    -- TituloDoEvento recusa vazio: um evento sem nome não se distingue de outro na lista.
    CONSTRAINT ck_evento_titulo CHECK (CHAR_LENGTH(TRIM(titulo)) > 0),

    -- ModalidadeDoEvento.exigeLocal(): presencial e híbrido precisam de lugar; on-line, não.
    CONSTRAINT ck_evento_local CHECK (
        modalidade = 'ONLINE' OR (local IS NOT NULL AND CHAR_LENGTH(TRIM(local)) > 0)),

    -- AntecedenciaDeCancelamento recusa negativo: seria cancelar depois de comecar.
    CONSTRAINT ck_evento_antecedencia CHECK (antecedencia_cancelamento_horas >= 0)
) ENGINE = InnoDB;

-- RF-10: o site lista os eventos visíveis. `Evento.estaVisivelPublicamente()` é
-- verdadeiro para PUBLICADO e ENCERRADO. O índice serve essa consulta; o critério
-- em si fica no domínio, não numa view aqui.
CREATE INDEX ix_evento_situacao     ON evento (situacao);
CREATE INDEX ix_evento_organizador  ON evento (organizador_id);

-- =====================================================================
-- PROGRAMAÇÃO — pacote `dominio.programacao` (Israell)
-- =====================================================================

-- `Trilha`, `Local`, `TipoDeAtividade` e `Categoria` são records de um só campo
-- textual. Viram colunas, não tabelas: não têm identidade própria nem ciclo de
-- vida, e uma tabela daria a eles os dois. `categoria` é a única opcional —
-- `Atividade.categoria()` devolve Optional.
CREATE TABLE atividade (
    id              UUID         NOT NULL,
    evento_id       UUID         NOT NULL,
    titulo          VARCHAR(200) NOT NULL,
    tipo            VARCHAR(60)  NOT NULL,
    horario_inicio  DATETIME(6)  NOT NULL,
    horario_fim     DATETIME(6)  NOT NULL,
    horario_fuso    VARCHAR(64)  NOT NULL,
    local           VARCHAR(120) NOT NULL,
    trilha          VARCHAR(120) NOT NULL,
    categoria       VARCHAR(120)     NULL,

    -- RF-19: o critério de presença é configurável POR atividade. A coluna guarda o nome
    -- de `frequencia.CriterioDePresenca`, e é o enum quem devolve a política que calcula.
    -- Sem esta coluna, RF-19 estaria atendido no domínio e perdido na persistência.
    criterio_presenca ENUM('CHECK_IN_UNICO', 'ENTRADA_E_SAIDA', 'VALIDACAO_MANUAL')
                      NOT NULL DEFAULT 'CHECK_IN_UNICO',

    -- RF-13 e RF-14: a capacidade é configuração DA atividade, não parâmetro de quem chama.
    -- NULL significa sem limite — distinto de zero, que o CHECK abaixo recusa porque
    -- "atividade com zero vagas" não é limitada, é inexistente.
    limite_de_vagas INT NULL,

    CONSTRAINT pk_atividade PRIMARY KEY (id),
    CONSTRAINT fk_atividade_evento FOREIGN KEY (evento_id)
        REFERENCES evento (id) ON DELETE CASCADE,

    CONSTRAINT ck_atividade_titulo  CHECK (CHAR_LENGTH(TRIM(titulo)) > 0),
    -- HorarioDaAtividade: o fim é posterior ao início.
    CONSTRAINT ck_atividade_horario CHECK (horario_fim > horario_inicio),
    CONSTRAINT ck_atividade_vagas   CHECK (limite_de_vagas IS NULL OR limite_de_vagas > 0)
) ENGINE = InnoDB;

-- RF-11: a programação de um evento.
CREATE INDEX ix_atividade_evento ON atividade (evento_id, horario_inicio);

-- `Atividade.vincular` recusa a mesma pessoa no mesmo papel duas vezes, mas
-- aceita a mesma pessoa em papéis diferentes. A chave primária composta pelos três
-- campos é exatamente essa regra.
CREATE TABLE atividade_vinculo (
    atividade_id UUID NOT NULL,
    pessoa_id    UUID NOT NULL,
    papel        ENUM('PALESTRANTE', 'APRESENTADOR', 'RESPONSAVEL') NOT NULL,

    CONSTRAINT pk_atividade_vinculo PRIMARY KEY (atividade_id, pessoa_id, papel),
    CONSTRAINT fk_vinculo_atividade FOREIGN KEY (atividade_id)
        REFERENCES atividade (id) ON DELETE CASCADE,
    CONSTRAINT fk_vinculo_pessoa FOREIGN KEY (pessoa_id)
        REFERENCES usuario (id)
) ENGINE = InnoDB;

-- =====================================================================
-- INSCRIÇÃO — pacote `dominio.inscricao` (Rebeca)
-- =====================================================================

-- `atividade_id` é nulo quando a política é SOMENTE_EVENTO, e pode ser nulo em
-- EVENTO_COM_ESCOLHA_DE_ATIVIDADES. É `PoliticaDeInscricao.validarAlvo` quem
-- decide, e os CHECK abaixo repetem essa decisão no banco sem alterá-la.
CREATE TABLE inscricao (
    id              UUID        NOT NULL,
    participante_id UUID        NOT NULL,
    evento_id       UUID        NOT NULL,
    atividade_id    UUID            NULL,
    politica        ENUM('SOMENTE_EVENTO', 'EVENTO_COM_ESCOLHA_DE_ATIVIDADES', 'POR_ATIVIDADE') NOT NULL,
    momento         DATETIME(6) NOT NULL,
    situacao        ENUM('PENDENTE', 'CONFIRMADA', 'CANCELADA') NOT NULL,

    -- RN-05 e RN-06 proíbem inscrição CONFIRMADA repetida — e só a confirmada.
    -- Uma UNIQUE direta sobre (participante, evento, atividade) proibiria também
    -- reinscrever-se depois de cancelar, o que o domínio permite: seria uma
    -- restrição que CONTRADIZ a invariante.
    --
    -- Esta coluna gerada é nula fora do estado CONFIRMADA, e índice UNIQUE ignora
    -- nulos no MariaDB. O efeito é uma unicidade que vale apenas onde a regra vale.
    -- Os CAST para CHAR não são decorativos: sem eles, COALESCE tenta converter o
    -- literal 'EVENTO' para o tipo UUID da coluna e a inserção falha com
    -- "Incorrect uuid value". A chave é texto, e precisa ser construída como texto.
    chave_unicidade VARCHAR(160) AS (
        CASE WHEN situacao = 'CONFIRMADA'
             THEN CONCAT(CAST(participante_id AS CHAR), ':',
                         CAST(evento_id AS CHAR), ':',
                         COALESCE(CAST(atividade_id AS CHAR), 'EVENTO'))
        END
    ) STORED,

    CONSTRAINT pk_inscricao PRIMARY KEY (id),
    CONSTRAINT fk_inscricao_participante FOREIGN KEY (participante_id)
        REFERENCES usuario (id),
    CONSTRAINT fk_inscricao_evento FOREIGN KEY (evento_id)
        REFERENCES evento (id) ON DELETE CASCADE,
    CONSTRAINT fk_inscricao_atividade FOREIGN KEY (atividade_id)
        REFERENCES atividade (id) ON DELETE CASCADE,

    CONSTRAINT uq_inscricao_confirmada UNIQUE (chave_unicidade),

    -- PoliticaDeInscricao.validarAlvo, traduzido literalmente.
    CONSTRAINT ck_inscricao_alvo CHECK (
        (politica = 'SOMENTE_EVENTO' AND atividade_id IS NULL)
        OR (politica = 'POR_ATIVIDADE' AND atividade_id IS NOT NULL)
        OR  politica = 'EVENTO_COM_ESCOLHA_DE_ATIVIDADES'
    )
) ENGINE = InnoDB;

-- RF-17 / RN-08: a agenda pessoal deriva das inscrições confirmadas (decisão E-02).
CREATE INDEX ix_inscricao_agenda    ON inscricao (participante_id, evento_id, situacao);
-- Insumo da reconstrução de `ControleDeVagas`.
CREATE INDEX ix_inscricao_atividade ON inscricao (atividade_id, situacao);

-- =====================================================================
-- FREQUÊNCIA — pacote `dominio.frequencia` (Rebeca)
-- =====================================================================

-- Decisão E-06: a identidade de `HistoricoDeFrequencia` é o par participante +
-- atividade, não um UUID gerado. A chave primária composta é essa decisão.
--
-- A tabela existe separada dos registros porque um histórico pode estar vazio —
-- a pessoa inscrita que ainda não fez check-in tem histórico, sem marcação alguma.
CREATE TABLE historico_frequencia (
    participante_id UUID NOT NULL,
    atividade_id    UUID NOT NULL,

    CONSTRAINT pk_historico_frequencia PRIMARY KEY (participante_id, atividade_id),
    CONSTRAINT fk_historico_participante FOREIGN KEY (participante_id)
        REFERENCES usuario (id),
    CONSTRAINT fk_historico_atividade FOREIGN KEY (atividade_id)
        REFERENCES atividade (id) ON DELETE CASCADE
) ENGINE = InnoDB;

-- RN-11, RN-12 e RN-17: somente acréscimo. Não há UPDATE nem DELETE previstos —
-- uma correção é uma NOVA linha de origem MANUAL, e a anterior permanece. É por
-- isso que não existe coluna `ativo` nem `substituido_por`: marcar a anterior
-- como inválida seria alterá-la.
--
-- `ordem` preserva a sequência de inserção. O domínio conta com a ordem da lista
-- de `registros()`, e duas marcações podem ter o mesmo `instante`; sem esta coluna,
-- o adaptador JDBC não teria como reproduzir a ordem que o adaptador em memória dá
-- de graça.
--
-- NÃO há coluna de situação de presença. `SituacaoDePresenca` é resultado de
-- `calcularSituacao(politica)`: gravá-la criaria um valor que passaria a divergir
-- dos registros quando a política da atividade mudasse (decisão E-06).
CREATE TABLE registro_frequencia (
    id              UUID        NOT NULL,
    participante_id UUID        NOT NULL,
    atividade_id    UUID        NOT NULL,
    ordem           INT         NOT NULL,
    instante        DATETIME(6) NOT NULL,
    tipo            ENUM('CHECK_IN', 'ENTRADA', 'SAIDA', 'VALIDACAO_MANUAL') NOT NULL,
    origem          ENUM('QR_CODE', 'MANUAL') NOT NULL,
    responsavel_id  UUID            NULL,
    motivo          VARCHAR(500)    NULL,

    CONSTRAINT pk_registro_frequencia PRIMARY KEY (id),
    CONSTRAINT fk_registro_historico FOREIGN KEY (participante_id, atividade_id)
        REFERENCES historico_frequencia (participante_id, atividade_id) ON DELETE CASCADE,
    CONSTRAINT fk_registro_responsavel FOREIGN KEY (responsavel_id)
        REFERENCES usuario (id),

    CONSTRAINT uq_registro_ordem UNIQUE (participante_id, atividade_id, ordem),

    -- `RegistroDeFrequencia`: MANUAL exige responsável e motivo (RF-22, RN-12);
    -- QR_CODE não aceita nenhum dos dois, porque não há intervenção humana a
    -- registrar. As duas metades do CHECK são as duas metades do construtor.
    CONSTRAINT ck_registro_origem CHECK (
        (origem = 'MANUAL'  AND responsavel_id IS NOT NULL
                            AND motivo IS NOT NULL AND CHAR_LENGTH(TRIM(motivo)) > 0)
        OR
        (origem = 'QR_CODE' AND responsavel_id IS NULL AND motivo IS NULL)
    )
) ENGINE = InnoDB;

-- RF-23: relatório de presença de uma atividade.
CREATE INDEX ix_registro_atividade ON registro_frequencia (atividade_id, instante);

-- RN-10: o token é OPACO. `TokenDeFrequencia` aceita apenas [A-Za-z0-9_-]{8,} —
-- nenhum participante, atividade, CPF, e-mail ou senha legível dentro do valor.
-- O vínculo com a atividade é coluna, justamente para não estar no texto do token.
--
-- Decisão D-05, fechada em 13/09/2026. O token emitido é gravado aqui, e é contra esta
-- tabela que a leitura confere. Antes disso o servidor não guardava nada: valor e validade
-- iam e voltavam pelo cliente, então um participante inscrito enviava um valor inventado com
-- validade no ano 2099 e ficava PRESENTE sem ler QR Code nenhum.
--
-- O vínculo com a atividade é COLUNA, e não texto dentro do token. É o que permite ao valor
-- continuar opaco (RN-10) e, ainda assim, não valer em outra atividade.
CREATE TABLE token_frequencia (
    valor        VARCHAR(64) NOT NULL,
    atividade_id UUID        NOT NULL,
    expira_em    DATETIME(6) NOT NULL,

    CONSTRAINT pk_token_frequencia PRIMARY KEY (valor),
    CONSTRAINT fk_token_atividade FOREIGN KEY (atividade_id)
        REFERENCES atividade (id) ON DELETE CASCADE,

    CONSTRAINT ck_token_opaco CHECK (valor REGEXP '^[A-Za-z0-9_-]{8,}$')
) ENGINE = InnoDB;

-- RNF-11: a releitura do mesmo QR Code pela mesma pessoa não pode duplicar a marcação.
--
-- A chave primária é o PAR (token, participante), e não o token sozinho. O QR Code é
-- projetado para a sala inteira: marcar o token como "usado" na primeira leitura deixaria
-- só a primeira pessoa presente. O que não pode repetir é a leitura de uma MESMA pessoa.
--
-- Quem responde "já usou?" é a própria chave: a segunda inserção viola a primária, e a
-- violação é a resposta. Consultar antes de inserir abriria janela entre a consulta e a
-- escrita — duas leituras simultâneas do mesmo código passariam as duas.
CREATE TABLE consumo_de_token (
    valor           VARCHAR(64) NOT NULL,
    participante_id UUID        NOT NULL,
    consumido_em    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    CONSTRAINT pk_consumo_de_token PRIMARY KEY (valor, participante_id),
    CONSTRAINT fk_consumo_token FOREIGN KEY (valor)
        REFERENCES token_frequencia (valor) ON DELETE CASCADE,
    CONSTRAINT fk_consumo_participante FOREIGN KEY (participante_id)
        REFERENCES usuario (id) ON DELETE CASCADE
) ENGINE = InnoDB;

-- =====================================================================
-- AVALIAÇÃO — pacote `dominio.avaliacao` (Igor)
-- =====================================================================

-- A chave primária é a ATIVIDADE, não um `id_questionario`. `Questionario` não tem
-- identificador próprio: RN-14 trata a avaliação como uma por atividade, e um UUID
-- gerado criaria uma segunda forma de dizer a mesma coisa, capaz de divergir.
-- É a mesma decisão que `AvaliacaoRepository extends Repositorio<Questionario, IdAtividade>`.
CREATE TABLE questionario (
    atividade_id            UUID         NOT NULL,
    titulo                  VARCHAR(200) NOT NULL,
    instrucoes              TEXT         NOT NULL,
    politica_identificacao  ENUM('IDENTIFICADA', 'ANONIMA') NOT NULL,
    politica_edicao         ENUM('BLOQUEIA_NOVA_TENTATIVA', 'SUBSTITUI_ANTERIOR') NOT NULL,
    janela_inicio           DATETIME(6)  NOT NULL,
    janela_fim              DATETIME(6)  NOT NULL,

    CONSTRAINT pk_questionario PRIMARY KEY (atividade_id),
    CONSTRAINT fk_questionario_atividade FOREIGN KEY (atividade_id)
        REFERENCES atividade (id) ON DELETE CASCADE,

    CONSTRAINT ck_questionario_titulo CHECK (CHAR_LENGTH(TRIM(titulo)) > 0),
    -- JanelaDeRespostas: o fim é posterior ao início.
    CONSTRAINT ck_questionario_janela CHECK (janela_fim > janela_inicio)
) ENGINE = InnoDB;

-- `Pergunta` é uma hierarquia de três subclasses — PerguntaTexto, PerguntaEscala e
-- PerguntaEscolhaUnica. Tabela única com discriminador, porque as três diferem em
-- pouquíssimo estado (um inteiro, dois inteiros, uma lista) e muito comportamento.
-- Os CHECK garantem que cada tipo só tenha as suas colunas preenchidas — sem isso
-- o discriminador seria decorativo.
--
-- `ordem` é NOT NULL e UNIQUE por questionário porque, no domínio, a ordem das
-- perguntas é a ordem da lista — `Pergunta` deliberadamente não tem campo `ordem`
-- para não haver duas fontes de verdade. Aqui a lista não existe, então a coluna é
-- a única fonte, e a UNIQUE impede duas perguntas na mesma posição.
CREATE TABLE pergunta (
    id              UUID         NOT NULL,
    atividade_id    UUID         NOT NULL,
    ordem           INT          NOT NULL,
    tipo            ENUM('TEXTO', 'ESCALA', 'ESCOLHA_UNICA') NOT NULL,
    enunciado       VARCHAR(500) NOT NULL,
    obrigatoria     BOOLEAN      NOT NULL,
    tamanho_maximo  INT              NULL,
    escala_minimo   INT              NULL,
    escala_maximo   INT              NULL,

    CONSTRAINT pk_pergunta PRIMARY KEY (id),
    CONSTRAINT fk_pergunta_questionario FOREIGN KEY (atividade_id)
        REFERENCES questionario (atividade_id) ON DELETE CASCADE,

    CONSTRAINT uq_pergunta_ordem UNIQUE (atividade_id, ordem),

    CONSTRAINT ck_pergunta_enunciado CHECK (CHAR_LENGTH(TRIM(enunciado)) > 0),

    -- PerguntaTexto: tamanhoMaximo > 0. EscalaNumerica: minimo < maximo.
    CONSTRAINT ck_pergunta_tipo CHECK (
        (tipo = 'TEXTO'
            AND tamanho_maximo IS NOT NULL AND tamanho_maximo > 0
            AND escala_minimo IS NULL AND escala_maximo IS NULL)
        OR (tipo = 'ESCALA'
            AND tamanho_maximo IS NULL
            AND escala_minimo IS NOT NULL AND escala_maximo IS NOT NULL
            AND escala_minimo < escala_maximo)
        OR (tipo = 'ESCOLHA_UNICA'
            AND tamanho_maximo IS NULL
            AND escala_minimo IS NULL AND escala_maximo IS NULL)
    )
) ENGINE = InnoDB;

-- `Opcao` é record de um rótulo, mas ao contrário de Trilha e Local é uma COLEÇÃO
-- ordenada dentro da pergunta — por isso tabela, e não coluna.
CREATE TABLE pergunta_opcao (
    pergunta_id UUID         NOT NULL,
    ordem       INT          NOT NULL,
    rotulo      VARCHAR(200) NOT NULL,

    CONSTRAINT pk_pergunta_opcao PRIMARY KEY (pergunta_id, ordem),
    CONSTRAINT fk_opcao_pergunta FOREIGN KEY (pergunta_id)
        REFERENCES pergunta (id) ON DELETE CASCADE,

    -- Opcao recusa rótulo vazio; PerguntaEscolhaUnica recusa rótulo repetido.
    CONSTRAINT uq_opcao_rotulo UNIQUE (pergunta_id, rotulo),
    CONSTRAINT ck_opcao_rotulo CHECK (CHAR_LENGTH(TRIM(rotulo)) > 0)
) ENGINE = InnoDB;

-- `Avaliacao` — uma submissão. Não tem porta própria: quem a recupera é o
-- questionário, porque o construtor dela tem visibilidade de pacote e passar por
-- fora dele burlaria RN-17 e a PoliticaDeEdicao.
--
-- SOBRE `autor_id` E RN-15. A coluna existe mesmo em questionário ANÔNIMO, e é
-- necessária: `submissaoValidaDe(participante)` precisa saber quem já respondeu
-- para aplicar a PoliticaDeEdicao. O que RN-15 proíbe é EXIBIR o autor, e é
-- `PoliticaDeIdentificacao.apresentarAutor` quem cuida disso — a política ANÔNIMA
-- recebe o autor e o descarta.
--   >> Consequência para quem escrever relatório, CSV ou tela: nunca selecionar
--   >> `autor_id` diretamente. A apresentação passa por `autorApresentavel()`.
--
-- `politica_identificacao_vigente` é uma cópia, não redundância: a política é
-- CONGELADA no momento da submissão. Trocar a política do questionário depois não
-- pode retroativamente revelar quem respondeu anonimamente.
CREATE TABLE submissao (
    id                             UUID        NOT NULL,
    atividade_id                   UUID        NOT NULL,
    autor_id                       UUID        NOT NULL,
    data_hora                      DATETIME(6) NOT NULL,
    politica_identificacao_vigente ENUM('IDENTIFICADA', 'ANONIMA') NOT NULL,
    situacao                       ENUM('VALIDA', 'SUBSTITUIDA') NOT NULL,

    -- `situacao` só caminha de VALIDA para SUBSTITUIDA, e no máximo uma submissão
    -- válida por pessoa e atividade pode existir. Mesma técnica da inscrição:
    -- a coluna é nula fora do estado VALIDA, e UNIQUE ignora nulos.
    chave_valida VARCHAR(160) AS (
        CASE WHEN situacao = 'VALIDA'
             THEN CONCAT(CAST(autor_id AS CHAR), ':', CAST(atividade_id AS CHAR))
        END
    ) STORED,

    CONSTRAINT pk_submissao PRIMARY KEY (id),
    CONSTRAINT fk_submissao_questionario FOREIGN KEY (atividade_id)
        REFERENCES questionario (atividade_id) ON DELETE CASCADE,
    CONSTRAINT fk_submissao_autor FOREIGN KEY (autor_id)
        REFERENCES usuario (id),

    CONSTRAINT uq_submissao_valida UNIQUE (chave_valida)
) ENGINE = InnoDB;

-- RF-28: o relatório consolidado percorre as submissões de uma atividade.
CREATE INDEX ix_submissao_atividade ON submissao (atividade_id, situacao);

-- A chave composta é a regra "a mesma pergunta não pode ser respondida duas vezes
-- na mesma submissão", que `Avaliacao` verifica ao montar as respostas.
--
-- `conteudo` é NULL quando a pergunta é opcional e ficou em branco:
-- `Resposta.preenchida()` distingue os dois casos, e a consolidação ignora as não
-- preenchidas. Guardar string vazia apagaria essa distinção.
CREATE TABLE resposta (
    submissao_id UUID NOT NULL,
    pergunta_id  UUID NOT NULL,
    conteudo     TEXT     NULL,

    CONSTRAINT pk_resposta PRIMARY KEY (submissao_id, pergunta_id),
    CONSTRAINT fk_resposta_submissao FOREIGN KEY (submissao_id)
        REFERENCES submissao (id) ON DELETE CASCADE,
    CONSTRAINT fk_resposta_pergunta FOREIGN KEY (pergunta_id)
        REFERENCES pergunta (id) ON DELETE CASCADE
) ENGINE = InnoDB;
