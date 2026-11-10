-- =====================================================================
-- Plataforma de Gestão de Eventos — carga mínima de demonstração
-- Tarefa A-9 · 12/09/2026
--
--   mysql -u root -p plataforma_eventos < banco/dados-demonstracao.sql
--
-- Roda depois de `schema.sql` e é reexecutável: o DELETE inicial limpa na ordem
-- inversa das dependências, então carregar duas vezes não viola restrição.
--
-- ---------------------------------------------------------------------
-- PARA QUE ESTA CARGA SERVE, E PARA QUE NÃO SERVE
-- ---------------------------------------------------------------------
-- Serve para: desenvolver e demonstrar os fluxos com dado coerente, e provar que
-- o esquema aceita os estados que o domínio produz.
--
-- NÃO serve como a base final. Faltam duas coisas, ambas já atribuídas:
--
--   * RNF-10 exige no mínimo 500 PARTICIPANTES e 100 ATIVIDADES na versão final.
--     Aqui há 5 e 4. A carga volumétrica é a tarefa B-5t (Augusto coordena, cada
--     integrante popula o seu domínio). Sem ela, RNF-10 fica descoberto — e ele é
--     requisito de desempenho, então só faz sentido medir com o volume real.
--
--   * A demonstração tem roteiro desde 13/09/2026: ver `012 - Roteiros de Demonstracao.md`.
--
-- ---------------------------------------------------------------------
-- ATENÇÃO DE QUEM FOR DEMONSTRAR — a janela das duas avaliações
-- ---------------------------------------------------------------------
-- Os dois questionários abaixo abrem em 20 e 21/10/2026, logo depois das atividades
-- que eles avaliam. Está semanticamente certo: não se avalia o que ainda não
-- aconteceu.
--
-- A consequência prática é que, ANTES de 20/10, responder qualquer um dos dois é
-- recusado com "Este questionário não está aberto para respostas neste momento" —
-- e a entrega é na primeira semana de outubro. Não é defeito: é a regra da janela
-- (RF-24) funcionando.
--
-- Para demonstrar RF-26 e RF-27 antes dessa data, CRIE o questionário ao vivo pela
-- aba "Avaliação" do desktop, que já vem com a janela começando agora. Isso cobre
-- RF-24 e RF-25 no mesmo gesto. A atividade "Modelagem de domínio com DDD" não tem
-- questionário justamente para servir a isso, e o Bruno está inscrito nela.
--
-- ---------------------------------------------------------------------
-- A AMARRA QUE NÃO PODE SER PERDIDA — decisão E-02
-- ---------------------------------------------------------------------
-- RF-16 pede que o participante possa "selecionar atividades de interesse". Pela
-- decisão E-02, a agenda é gerada EXCLUSIVAMENTE pelas inscrições confirmadas: o
-- participante não acrescenta itens à mão. Isso só atende RF-16 se a escolha
-- acontecer no momento da inscrição — o que exige que o evento use a política
-- EVENTO_COM_ESCOLHA_DE_ATIVIDADES ou POR_ATIVIDADE.
--
--   >> Num evento SOMENTE_EVENTO não existe escolha alguma, e RF-16 fica
--   >> DESCOBERTO. Por isso o evento "Semana de Sistemas de Informação" abaixo usa
--   >> EVENTO_COM_ESCOLHA_DE_ATIVIDADES, e há inscrição em atividade para exercê-la.
--   >> Quem alterar esta carga não pode remover esse caso.
--
-- O segundo evento é SOMENTE_EVENTO de propósito: os dois modos precisam coexistir
-- para que a política polimórfica (decisão D-06) seja demonstrável, e não só dita.
-- =====================================================================

USE plataforma_eventos;

DELETE FROM resposta;
DELETE FROM submissao;
DELETE FROM pergunta_opcao;
DELETE FROM pergunta;
DELETE FROM questionario;
DELETE FROM token_frequencia;
DELETE FROM registro_frequencia;
DELETE FROM historico_frequencia;
DELETE FROM inscricao;
DELETE FROM atividade_vinculo;
DELETE FROM atividade;
DELETE FROM evento;
DELETE FROM credencial;
DELETE FROM usuario;

-- ---------------------------------------------------------------------
-- Usuários
-- ---------------------------------------------------------------------
INSERT INTO usuario (id, nome, email, perfil) VALUES
    ('11111111-1111-4111-8111-111111111111', 'Marina Alves',    'marina.alves@ueg.br',    'ADMINISTRADOR'),
    ('22222222-2222-4222-8222-222222222222', 'Carlos Ferreira', 'carlos.ferreira@ueg.br', 'ORGANIZADOR'),
    ('33333333-3333-4333-8333-333333333333', 'Ana Souza',       'ana.souza@ueg.br',       'PARTICIPANTE'),
    ('44444444-4444-4444-8444-444444444444', 'Bruno Lima',      'bruno.lima@ueg.br',      'PARTICIPANTE'),
    ('55555555-5555-4555-8555-555555555555', 'Helena Prado',    'helena.prado@ueg.br',    'PARTICIPANTE');

-- CREDENCIAIS REAIS, geradas pelo proprio Pbkdf2ServicoDeSenha do projeto.
--
-- POR QUE ESTES HASHES SAO DE VERDADE, E POR QUE AS SENHAS ESTAO AQUI
--
--   A versao anterior deste arquivo trazia valores INVENTADOS, com o formato certo e sem
--   corresponder a senha nenhuma. Ficava bonito e nao servia: nenhum login funcionava, e
--   "usuarios de demonstracao" -- que o item 11.1.2 exige -- era uma lista de e-mails sem
--   uso. Um arquivo de demonstracao que nao permite demonstrar nada e pior que a ausencia
--   dele, porque parece pronto.
--
--   Os valores abaixo foram gerados pelo algoritmo real (PBKDF2-HMAC-SHA256, 210 mil
--   iteracoes, sal proprio por senha -- decisao E-08) e conferidos programaticamente.
--
--   RNF-05 continua cumprido: o que esta no arquivo e o HASH, nunca o texto. As senhas
--   ficam no README porque sao de demonstracao local, com dados inventados, e a alternativa
--   -- ninguem conseguir entrar -- custa mais do que protege. Em implantacao real, esta
--   carga nao vai junto.
--
--   Para regerar: rode Pbkdf2ServicoDeSenha.proteger com as senhas do README.
INSERT INTO credencial (usuario_id, senha_hash, algoritmo, atualizado_em) VALUES
    -- marina.alves@ueg.br / senha: marina2026
    ('11111111-1111-4111-8111-111111111111',
     '210000:OJelVgjRPZR+2omY5kN0lA:+1KbwABm9XOoMV9UZ3zKyjJtnoZGZGCCK3VPD2ylWj4', 'PBKDF2WithHmacSHA256', '2026-09-01 09:00:00'),
    -- carlos.ferreira@ueg.br / senha: carlos2026
    ('22222222-2222-4222-8222-222222222222',
     '210000:eJjuUAXRhPRataTHl2NqKA:3MnaPclLyK4iF4eDC+J9Ml9y/bUb87qBgOO0zHdwqHs', 'PBKDF2WithHmacSHA256', '2026-09-01 09:00:00'),
    -- ana.souza@ueg.br / senha: ana2026
    ('33333333-3333-4333-8333-333333333333',
     '210000:K0iZCdHr/2+ZhL/0ZKfkCA:43C9WBSG7fvVMW1hAXajPzZZfhXzfrj61w080QGg8wc', 'PBKDF2WithHmacSHA256', '2026-09-01 09:00:00'),
    -- bruno.lima@ueg.br / senha: bruno2026
    ('44444444-4444-4444-8444-444444444444',
     '210000:jajxupYHYMl1K7uX/qoPCQ:ucivZEHVOHqlUd2FoFX0kwEYjL+gXIowQ5F71fn9Tio', 'PBKDF2WithHmacSHA256', '2026-09-01 09:00:00'),
    -- helena.prado@ueg.br / senha: helena2026
    ('55555555-5555-4555-8555-555555555555',
     '210000:zRkSTKfDLcK+5iA/ez5JcA:e3hS5YqrTil/ZfkDqOw911d+VdfC68rnwrrljlzbP9Y', 'PBKDF2WithHmacSHA256', '2026-09-01 09:00:00');

-- ---------------------------------------------------------------------
-- Eventos
-- ---------------------------------------------------------------------
-- Publicado: é o que o site lista (RF-10), porque `estaVisivelPublicamente()` é
-- verdadeiro para PUBLICADO e ENCERRADO.
-- As TRÊS MODALIDADES aparecem aqui, e isso é proposital: `ModalidadeDoEvento.exigeLocal()`
-- só é demonstrável se houver um ONLINE sem local ao lado de um PRESENCIAL com local.
INSERT INTO evento
    (id, organizador_id, titulo, descricao, periodo_inicio, periodo_fim, periodo_fuso,
     modalidade, local, politica_inscricao, antecedencia_cancelamento_horas, situacao) VALUES
    ('a0000000-0000-4000-8000-000000000001', '22222222-2222-4222-8222-222222222222',
     'Semana de Sistemas de Informação',
     'Minicursos, palestras e mesas-redondas da graduação em SI, com trilhas de engenharia de software e de dados.',
     '2026-10-20 09:00:00.000000', '2026-10-22 18:00:00.000000', 'America/Sao_Paulo',
     -- RF-13: escolher atividade é opcional aqui, e é o que faz RF-16 ser exercitável.
     -- RF-15: 48 h de antecedência, o padrão da plataforma.
     'PRESENCIAL', 'Campus Central — UEG, Anápolis',
     'EVENTO_COM_ESCOLHA_DE_ATIVIDADES', 48, 'PUBLICADO'),

    -- ONLINE, e sem local: prova que a modalidade decide a exigência, e não uma coluna NOT NULL.
    ('a0000000-0000-4000-8000-000000000002', '22222222-2222-4222-8222-222222222222',
     'Meetup de Software Livre',
     'Encontro aberto da comunidade, transmitido ao vivo.',
     '2026-11-05 19:00:00.000000', '2026-11-05 22:00:00.000000', 'America/Sao_Paulo',
     -- SOMENTE_EVENTO de propósito: os dois modos precisam coexistir para que a política
     -- polimórfica (D-06) seja demonstrável, e não só dita. Aqui não há o que escolher.
     -- Antecedência 0: cancelamento vale até o instante em que começa.
     'ONLINE', NULL, 'SOMENTE_EVENTO', 0, 'PUBLICADO'),

    -- Rascunho: existe para provar o outro lado de RF-10 — o site NÃO pode listá-lo.
    -- HIBRIDO, com local: a terceira modalidade, e a que também exige lugar físico.
    ('a0000000-0000-4000-8000-000000000003', '22222222-2222-4222-8222-222222222222',
     'Jornada de Extensão 2027',
     'Edição em preparação: programação ainda sendo montada.',
     '2027-03-10 08:00:00.000000', '2027-03-12 18:00:00.000000', 'America/Sao_Paulo',
     -- POR_ATIVIDADE: a terceira política, que antes de 13/09/2026 existia no enum e nunca
     -- era produzida pelo sistema. Aqui inscrever-se sem escolher atividade é recusado.
     'HIBRIDO', 'Campus Central e transmissão on-line', 'POR_ATIVIDADE', 24, 'RASCUNHO'),

    -- PRESENCIAL, um dia so. Existe para a grade mostrar DURACAO: a prova ocupa cinco horas
    -- seguidas, e o bloco dela tem cinco vezes a altura da premiacao. Numa lista de cartoes
    -- isso nao aparece; numa regua de tempo, aparece sozinho.
    --
    -- ENTRADA_E_SAIDA na prova (RF-19): quem sai antes do fim tem presenca PARCIAL, e e a
    -- unica atividade da carga que exercita o criterio de duas marcacoes.
    ('a0000000-0000-4000-8000-000000000004', '22222222-2222-4222-8222-222222222222',
     'Maratona de Programação — seletiva regional',
     'Prova em equipes de três, no modelo ICPC. Aquecimento pela manhã, prova à tarde e premiação no fim do dia.',
     '2026-10-24 08:00:00.000000', '2026-10-24 17:00:00.000000', 'America/Sao_Paulo',
     'PRESENCIAL', 'Bloco de Laboratórios — UEG, Anápolis',
     'EVENTO_COM_ESCOLHA_DE_ATIVIDADES', 72, 'PUBLICADO'),

    -- ONLINE em TRES noites diferentes: e o evento que exercita a navegacao por dia da grade.
    -- Os outros cabem num dia so, entao as abas de dia nem apareciam.
    ('a0000000-0000-4000-8000-000000000005', '22222222-2222-4222-8222-222222222222',
     'Ciclo de palestras: primeiro emprego em TI',
     'Três noites com quem contrata: como é a entrevista, o que pesa no currículo e o que esperar dos primeiros meses.',
     '2026-11-17 19:00:00.000000', '2026-11-19 20:30:00.000000', 'America/Sao_Paulo',
     'ONLINE', 'Transmissão pelo canal da UEG no YouTube',
     'EVENTO_COM_ESCOLHA_DE_ATIVIDADES', 2, 'PUBLICADO');

-- ---------------------------------------------------------------------
-- Atividades da Semana de SI
-- ---------------------------------------------------------------------
-- AS DUAS PRIMEIRAS SÃO SIMULTÂNEAS, EM LOCAIS DIFERENTES. Isso é proposital, e a
-- versão anterior desta carga estava errada.
--
-- Antes, elas estavam no MESMO local e horário, para "mostrar o conflito". O problema é
-- que esse estado é INALCANÇÁVEL pela aplicação: RF-07 recusa cadastrar a segunda. A carga
-- representava algo que o sistema nunca produziria — e, pior, a consulta da programação
-- quebrava ao relê-la, o que só apareceu ao rodar a API contra este banco.
--
-- Simultâneas em locais diferentes, por outro lado, é estado legítimo (RN-03 permite) e
-- demonstra o conflito que realmente importa para quem usa: o da AGENDA (RF-18). Ana está
-- inscrita numa; tentar inscrevê-la na outra é recusado, porque ninguém assiste às duas.
--
--   >> Quem alterar esta carga não pode pôr duas atividades no mesmo local e horário: a
--   >> aplicação não aceitaria, e o banco passaria a divergir do que ela permite.
INSERT INTO atividade
    (id, evento_id, titulo, tipo, horario_inicio, horario_fim, horario_fuso, local, trilha, categoria) VALUES
    ('b0000000-0000-4000-8000-000000000001', 'a0000000-0000-4000-8000-000000000001',
     'Arquitetura hexagonal na prática', 'Minicurso',
     '2026-10-20 09:00:00.000000', '2026-10-20 11:00:00.000000', 'America/Sao_Paulo',
     'Laboratório 3', 'Engenharia de Software', 'Intermediário'),
    ('b0000000-0000-4000-8000-000000000002', 'a0000000-0000-4000-8000-000000000001',
     'Modelagem de domínio com DDD', 'Minicurso',
     '2026-10-20 09:00:00.000000', '2026-10-20 11:00:00.000000', 'America/Sao_Paulo',
     'Laboratório 4', 'Engenharia de Software', 'Avançado'),
    ('b0000000-0000-4000-8000-000000000003', 'a0000000-0000-4000-8000-000000000001',
     'Carreira em dados', 'Palestra',
     '2026-10-21 14:00:00.000000', '2026-10-21 15:30:00.000000', 'America/Sao_Paulo',
     'Auditório', 'Dados', NULL),
    ('b0000000-0000-4000-8000-000000000004', 'a0000000-0000-4000-8000-000000000002',
     'Meetup de software livre', 'Roda de conversa',
     '2026-11-05 19:00:00.000000', '2026-11-05 21:30:00.000000', 'America/Sao_Paulo',
     'Sala 12', 'Comunidade', NULL),

    -- Maratona: três blocos SEQUENCIAIS no mesmo dia, com durações bem diferentes.
    ('b0000000-0000-4000-8000-000000000005', 'a0000000-0000-4000-8000-000000000004',
     'Aquecimento e regras da prova', 'Oficina',
     '2026-10-24 08:00:00.000000', '2026-10-24 10:00:00.000000', 'America/Sao_Paulo',
     'Laboratório 1', 'Algoritmos', 'Iniciante'),
    ('b0000000-0000-4000-8000-000000000006', 'a0000000-0000-4000-8000-000000000004',
     'Prova — 5 horas', 'Competição',
     '2026-10-24 10:00:00.000000', '2026-10-24 15:00:00.000000', 'America/Sao_Paulo',
     'Laboratório 1', 'Algoritmos', 'Avançado'),
    ('b0000000-0000-4000-8000-000000000007', 'a0000000-0000-4000-8000-000000000004',
     'Resolução comentada e premiação', 'Palestra',
     '2026-10-24 16:00:00.000000', '2026-10-24 17:00:00.000000', 'America/Sao_Paulo',
     'Auditório', 'Algoritmos', NULL),

    -- Ciclo on-line: uma noite por dia, três dias. É o que faz as abas de dia aparecerem.
    ('b0000000-0000-4000-8000-000000000008', 'a0000000-0000-4000-8000-000000000005',
     'Como é a entrevista técnica', 'Palestra',
     '2026-11-17 19:00:00.000000', '2026-11-17 20:30:00.000000', 'America/Sao_Paulo',
     'YouTube — canal da UEG', 'Carreira', NULL),
    ('b0000000-0000-4000-8000-000000000009', 'a0000000-0000-4000-8000-000000000005',
     'O que pesa num currículo de estágio', 'Palestra',
     '2026-11-18 19:00:00.000000', '2026-11-18 20:30:00.000000', 'America/Sao_Paulo',
     'YouTube — canal da UEG', 'Carreira', NULL),
    ('b0000000-0000-4000-8000-00000000000a', 'a0000000-0000-4000-8000-000000000005',
     'Os primeiros seis meses', 'Roda de conversa',
     '2026-11-19 19:00:00.000000', '2026-11-19 20:30:00.000000', 'America/Sao_Paulo',
     'YouTube — canal da UEG', 'Carreira', NULL);

-- RF-19 e RF-13, por atividade. O UPDATE separado mantém o INSERT acima legível: são as duas
-- configurações que o organizador define depois de cadastrar (ver decisões E-19 e a aba
-- "Eventos e programação" do desktop).
UPDATE atividade SET criterio_presenca = 'ENTRADA_E_SAIDA', limite_de_vagas = 30
 WHERE id = 'b0000000-0000-4000-8000-000000000006';
UPDATE atividade SET limite_de_vagas = 40
 WHERE id = 'b0000000-0000-4000-8000-000000000005';

-- A mesma pessoa pode ter papéis diferentes na mesma atividade, mas não o mesmo
-- papel duas vezes — é o que `Atividade.vincular` recusa e a chave primária impede.
INSERT INTO atividade_vinculo (atividade_id, pessoa_id, papel) VALUES
    ('b0000000-0000-4000-8000-000000000001', '22222222-2222-4222-8222-222222222222', 'RESPONSAVEL'),
    ('b0000000-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', 'PALESTRANTE'),
    ('b0000000-0000-4000-8000-000000000002', '22222222-2222-4222-8222-222222222222', 'RESPONSAVEL'),
    ('b0000000-0000-4000-8000-000000000003', '11111111-1111-4111-8111-111111111111', 'PALESTRANTE'),
    ('b0000000-0000-4000-8000-000000000003', '11111111-1111-4111-8111-111111111111', 'RESPONSAVEL'),
    ('b0000000-0000-4000-8000-000000000004', '22222222-2222-4222-8222-222222222222', 'APRESENTADOR'),
    ('b0000000-0000-4000-8000-000000000005', '22222222-2222-4222-8222-222222222222', 'RESPONSAVEL'),
    ('b0000000-0000-4000-8000-000000000006', '22222222-2222-4222-8222-222222222222', 'RESPONSAVEL'),
    ('b0000000-0000-4000-8000-000000000007', '11111111-1111-4111-8111-111111111111', 'PALESTRANTE'),
    ('b0000000-0000-4000-8000-000000000008', '11111111-1111-4111-8111-111111111111', 'PALESTRANTE'),
    ('b0000000-0000-4000-8000-000000000009', '11111111-1111-4111-8111-111111111111', 'PALESTRANTE'),
    ('b0000000-0000-4000-8000-00000000000a', '22222222-2222-4222-8222-222222222222', 'APRESENTADOR');

-- ---------------------------------------------------------------------
-- Inscrições
-- ---------------------------------------------------------------------
-- >> AQUI está a amarra da decisão E-02. As três primeiras linhas usam
-- >> EVENTO_COM_ESCOLHA_DE_ATIVIDADES com atividade preenchida: é a "seleção de
-- >> atividades de interesse" de RF-16 acontecendo no ato da inscrição.
INSERT INTO inscricao
    (id, participante_id, evento_id, atividade_id, politica, momento, situacao) VALUES
    -- Ana escolheu duas atividades que NÃO conflitam entre si.
    ('c0000000-0000-4000-8000-000000000001', '33333333-3333-4333-8333-333333333333',
     'a0000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000001',
     'EVENTO_COM_ESCOLHA_DE_ATIVIDADES', '2026-09-15 10:00:00.000000', 'CONFIRMADA'),
    ('c0000000-0000-4000-8000-000000000002', '33333333-3333-4333-8333-333333333333',
     'a0000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000003',
     'EVENTO_COM_ESCOLHA_DE_ATIVIDADES', '2026-09-15 10:02:00.000000', 'CONFIRMADA'),
    -- Bruno escolheu o minicurso que conflita com o da Ana — no MESMO horário e
    -- local que o dela. Pessoas diferentes, então nada é recusado: o conflito é
    -- por agenda de uma pessoa, não por sala.
    ('c0000000-0000-4000-8000-000000000003', '44444444-4444-4444-8444-444444444444',
     'a0000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000002',
     'EVENTO_COM_ESCOLHA_DE_ATIVIDADES', '2026-09-16 08:30:00.000000', 'CONFIRMADA'),
    -- Helena entrou só no evento: o outro lado da política polimórfica (D-06).
    ('c0000000-0000-4000-8000-000000000004', '55555555-5555-4555-8555-555555555555',
     'a0000000-0000-4000-8000-000000000002', NULL,
     'SOMENTE_EVENTO', '2026-09-20 21:00:00.000000', 'CONFIRMADA'),
    -- Cancelada. Existe para provar duas coisas: que o cancelamento preserva a
    -- linha (RN-12) e que a unicidade de RN-05 vale só para CONFIRMADA — esta não
    -- impede Helena de se inscrever de novo no mesmo evento.
    ('c0000000-0000-4000-8000-000000000005', '55555555-5555-4555-8555-555555555555',
     'a0000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000003',
     'EVENTO_COM_ESCOLHA_DE_ATIVIDADES', '2026-09-18 11:00:00.000000', 'CANCELADA'),
    -- Pendente: inscrição pedida e ainda não confirmada. Não ocupa vaga nem conta
    -- como repetição.
    ('c0000000-0000-4000-8000-000000000006', '44444444-4444-4444-8444-444444444444',
     'a0000000-0000-4000-8000-000000000002', NULL,
     'SOMENTE_EVENTO', '2026-09-21 07:45:00.000000', 'PENDENTE');

-- ---------------------------------------------------------------------
-- Frequência
-- ---------------------------------------------------------------------
-- Um histórico por (participante, atividade) inscrito — decisão E-06. O da Ana na
-- palestra fica VAZIO de propósito: é o caso "inscrita, ainda sem marcação", que
-- precisa existir no banco para que a política de frequência tenha o que calcular
-- como AUSENTE.
INSERT INTO historico_frequencia (participante_id, atividade_id) VALUES
    ('33333333-3333-4333-8333-333333333333', 'b0000000-0000-4000-8000-000000000001'),
    ('33333333-3333-4333-8333-333333333333', 'b0000000-0000-4000-8000-000000000003'),
    ('44444444-4444-4444-8444-444444444444', 'b0000000-0000-4000-8000-000000000002');

INSERT INTO registro_frequencia
    (id, participante_id, atividade_id, ordem, instante, tipo, origem, responsavel_id, motivo) VALUES
    -- Leitura automática do QR Code (RF-21): sem responsável e sem motivo.
    ('d0000000-0000-4000-8000-000000000001', '33333333-3333-4333-8333-333333333333',
     'b0000000-0000-4000-8000-000000000001', 1,
     '2026-10-20 09:05:00.000000', 'CHECK_IN', 'QR_CODE', NULL, NULL),
    -- Correção manual (RF-22, RN-12): com responsável e motivo, e SEM apagar a
    -- linha acima. O leitor falhou para o Bruno, e o organizador validou na lista.
    ('d0000000-0000-4000-8000-000000000002', '44444444-4444-4444-8444-444444444444',
     'b0000000-0000-4000-8000-000000000002', 1,
     '2026-10-20 10:40:00.000000', 'VALIDACAO_MANUAL', 'MANUAL',
     '22222222-2222-4222-8222-222222222222', 'Leitor de QR Code indisponível no Laboratório 3'),
    -- Entrada e saída na mesma atividade: insumo de EntradaESaida.
    ('d0000000-0000-4000-8000-000000000003', '44444444-4444-4444-8444-444444444444',
     'b0000000-0000-4000-8000-000000000002', 2,
     '2026-10-20 10:05:00.000000', 'ENTRADA', 'QR_CODE', NULL, NULL),
    ('d0000000-0000-4000-8000-000000000004', '44444444-4444-4444-8444-444444444444',
     'b0000000-0000-4000-8000-000000000002', 3,
     '2026-10-20 11:55:00.000000', 'SAIDA', 'QR_CODE', NULL, NULL);

-- RN-10: valores opacos. Nenhum participante, atividade, CPF ou e-mail legível
-- dentro do texto do token — o vínculo com a atividade é coluna.
-- PENDENTE: a geração criptográfica é da tarefa B-13t (decisão D-05 está parcial).
-- Estes dois valores são placeholders com o formato que a coluna exige.
INSERT INTO token_frequencia (valor, atividade_id, expira_em) VALUES
    ('Jx7Qw2_aR9-bK4mT', 'b0000000-0000-4000-8000-000000000001', '2026-10-20 11:00:00.000000'),
    ('Zp5Nd8-cV1_hY6sL', 'b0000000-0000-4000-8000-000000000002', '2026-10-20 12:00:00.000000');

-- ---------------------------------------------------------------------
-- Avaliação
-- ---------------------------------------------------------------------
-- Dois questionários, um de cada política de identificação e de edição — sem os
-- dois lados, o polimorfismo das políticas (D-06, ROO-05) não fica demonstrável.
INSERT INTO questionario
    (atividade_id, titulo, instrucoes, politica_identificacao, politica_edicao, janela_inicio, janela_fim) VALUES
    ('b0000000-0000-4000-8000-000000000001',
     'Avaliação do minicurso de arquitetura hexagonal',
     'Responda pensando na atividade que você acabou de assistir. Leva menos de dois minutos.',
     'ANONIMA', 'BLOQUEIA_NOVA_TENTATIVA',
     '2026-10-20 11:00:00.000000', '2026-10-22 23:59:00.000000'),
    ('b0000000-0000-4000-8000-000000000003',
     'Avaliação da palestra Carreira em dados',
     'Sua resposta é identificada e o organizador poderá contatá-lo.',
     'IDENTIFICADA', 'SUBSTITUI_ANTERIOR',
     '2026-10-21 15:30:00.000000', '2026-10-23 23:59:00.000000');

-- Os três tipos de pergunta, para que a consolidação exercite os três resumos.
INSERT INTO pergunta
    (id, atividade_id, ordem, tipo, enunciado, obrigatoria, tamanho_maximo, escala_minimo, escala_maximo) VALUES
    ('e0000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000001', 1,
     'ESCALA', 'Como você avalia o minicurso de forma geral?', TRUE, NULL, 1, 5),
    ('e0000000-0000-4000-8000-000000000002', 'b0000000-0000-4000-8000-000000000001', 2,
     'ESCOLHA_UNICA', 'O ritmo do minicurso foi adequado?', TRUE, NULL, NULL, NULL),
    -- Opcional: existe para que haja resposta em branco na base, e o
    -- `Resposta.preenchida()` tenha o que distinguir.
    ('e0000000-0000-4000-8000-000000000003', 'b0000000-0000-4000-8000-000000000001', 3,
     'TEXTO', 'O que poderia melhorar?', FALSE, 1000, NULL, NULL),
    ('e0000000-0000-4000-8000-000000000004', 'b0000000-0000-4000-8000-000000000003', 1,
     'ESCALA', 'A palestra atendeu às suas expectativas?', TRUE, NULL, 1, 10);

INSERT INTO pergunta_opcao (pergunta_id, ordem, rotulo) VALUES
    ('e0000000-0000-4000-8000-000000000002', 1, 'Rápido demais'),
    ('e0000000-0000-4000-8000-000000000002', 2, 'Adequado'),
    ('e0000000-0000-4000-8000-000000000002', 3, 'Lento demais');

-- `politica_identificacao_vigente` repete a política do questionário porque ela é
-- CONGELADA na submissão: mudar a do questionário depois não pode revelar quem
-- respondeu anonimamente (RN-15).
INSERT INTO submissao
    (id, atividade_id, autor_id, data_hora, politica_identificacao_vigente, situacao) VALUES
    ('f0000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000001',
     '33333333-3333-4333-8333-333333333333', '2026-10-20 11:20:00.000000', 'ANONIMA', 'VALIDA'),
    -- Helena respondeu a palestra, mudou de ideia e respondeu de novo: com
    -- SUBSTITUI_ANTERIOR a primeira fica SUBSTITUIDA e permanece na base (RN-17).
    -- As duas linhas convivem porque a unicidade vale só para VALIDA.
    ('f0000000-0000-4000-8000-000000000002', 'b0000000-0000-4000-8000-000000000003',
     '55555555-5555-4555-8555-555555555555', '2026-10-21 16:00:00.000000', 'IDENTIFICADA', 'SUBSTITUIDA'),
    ('f0000000-0000-4000-8000-000000000003', 'b0000000-0000-4000-8000-000000000003',
     '55555555-5555-4555-8555-555555555555', '2026-10-21 18:30:00.000000', 'IDENTIFICADA', 'VALIDA');

INSERT INTO resposta (submissao_id, pergunta_id, conteudo) VALUES
    ('f0000000-0000-4000-8000-000000000001', 'e0000000-0000-4000-8000-000000000001', '5'),
    ('f0000000-0000-4000-8000-000000000001', 'e0000000-0000-4000-8000-000000000002', 'Adequado'),
    -- Pergunta opcional deixada em branco: NULL, não string vazia.
    ('f0000000-0000-4000-8000-000000000001', 'e0000000-0000-4000-8000-000000000003', NULL),
    ('f0000000-0000-4000-8000-000000000002', 'e0000000-0000-4000-8000-000000000004', '7'),
    ('f0000000-0000-4000-8000-000000000003', 'e0000000-0000-4000-8000-000000000004', '9');

-- ---------------------------------------------------------------------
-- Conferência
-- ---------------------------------------------------------------------
-- A última linha é a que importa: se ela voltar 0, RF-16 está descoberto.
SELECT 'usuarios'                    AS item, COUNT(*) AS total FROM usuario
UNION ALL SELECT 'eventos',                   COUNT(*) FROM evento
UNION ALL SELECT 'atividades',                COUNT(*) FROM atividade
UNION ALL SELECT 'inscricoes',                COUNT(*) FROM inscricao
UNION ALL SELECT 'registros de frequencia',   COUNT(*) FROM registro_frequencia
UNION ALL SELECT 'questionarios',             COUNT(*) FROM questionario
UNION ALL SELECT 'submissoes',                COUNT(*) FROM submissao
UNION ALL SELECT 'E-02: inscricoes com escolha de atividade (precisa ser > 0)',
                 COUNT(*) FROM inscricao
                 WHERE politica <> 'SOMENTE_EVENTO' AND atividade_id IS NOT NULL;
