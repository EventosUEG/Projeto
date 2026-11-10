# Rastreabilidade consolidada — RF × ROO × evidência

**Entregável 11.1, item 8** — *matriz relacionando RFs e critérios de POO*.
**Atualizada em:** 14 de setembro de 2026.

As quatro matrizes por integrante continuam em `docs/integrantes/<nome>/05-rastreabilidade.md`
e são a fonte desta. Aqui elas estão reunidas com o que mudou depois da integração: **cada
linha aponta o teste que a sustenta**, e a coluna de situação distingue *testado* de
*demonstrável*.

---

## Como ler a coluna "situação"

A seção 10.2 do PDF define sete condições de pronto. Três delas separam estados diferentes, e
misturá-las esconderia o que falta:

| Situação | Significa |
|---|---|
| **testado** | há teste automatizado cobrindo a regra |
| **integrado** | passa por caso de uso, porta e banco reais |
| **demonstrável** | executável ponta a ponta pela API ou pela interface |

Uma linha marcada **demonstrável** implica as outras duas.

---

## 1. Requisitos funcionais

### Identidade e acesso — Augusto

| RF | Requisito | ROO | Onde está | Teste | Situação |
|---|---|---|---|---|---|
| RF-01 | Cadastrar usuário; rejeitar e-mail duplicado | ROO-01, ROO-03 | `CadastrarUsuario`, `Email`, `NomeDePessoa` | `CadastrarUsuarioTest` (7), `ApiTest.cadastroELogin` | **demonstrável** |
| RF-02 | Autenticar e aplicar permissões por perfil | ROO-05, ROO-06 | `AutenticarUsuario`, `SessaoDeUsuario`, `Usuario.podeExecutar` | `AutenticarUsuarioTest` (7), `ApiTest.loginFalho` | **demonstrável** |
| RF-03 | Consultar e atualizar dados básicos | ROO-02, ROO-11 | `AtualizarDadosDoParticipante`, `Usuario.atualizarDados` | `PercursoCompletoTest$DadosDoParticipante` (3), `ApiTest.atualizarDados` | **demonstrável** |
| RF-04 | Criar, editar, consultar e encerrar eventos | ROO-01, ROO-02, ROO-03 | `Evento` com `TituloDoEvento`, `DescricaoDoEvento`, `ModalidadeDoEvento`, `LocalDoEvento` e as regras gerais; `corrigirApresentacao`, `mudarRealizacao`, `definirRegrasGerais`; `PUT /api/eventos/{id}` | `ApresentacaoDoEventoTest` (14), `RegrasGeraisDoEventoTest` (10), `ApiTest.editarDepoisDePublicado`, `GestaoNoSiteTest` | **demonstrável** |
| RF-10 | Publicar eventos para consulta pública | ROO-02, ROO-11 | `GerenciarEvento.catalogoPublico`, `SituacaoDoEvento.publicas`; o cartão traz título, descrição, modalidade e local | `ApiTest.catalogoTrazInformacoesEssenciais`, `EventoJdbcTest.listaVisiveisPublicamente` | **demonstrável** |

### Programação — Israell

| RF | Requisito | ROO | Onde está | Teste | Situação |
|---|---|---|---|---|---|
| RF-05 | Atividades de tipos diversos, sem categoria fixa | ROO-03, ROO-09 | `TipoDeAtividade`, `Atividade` | `AtividadeTest`, `AtividadeJdbcTest`, `GestaoNoSiteTest` | **demonstrável** |
| RF-06 | Organizar por trilha, categoria ou espaço | ROO-03, ROO-01 | `Trilha`, `Categoria`, `Local`; `GET /api/meus-eventos/{id}/atividades` mostra a grade ao organizador, inclusive em rascunho | `AtividadeJdbcTest.classificacoesSobrevivem`, `ApiTest.programacaoDoOrganizadorEmRascunho`, `GestaoNoSiteTest` | **demonstrável** |
| RF-07 | Horários e locais com detecção de conflito | ROO-03, ROO-02 | `HorarioDaAtividade.sobrepoe`, `Programacao`, `PoliticaDeConflito` | `PercursoCompletoTest.conflitoNaProgramacao`, `AtividadeJdbcTest.conflitoContinuaDetectavelDepoisDoBanco`, `GestaoNoSiteTest` | **demonstrável** |
| RF-08 | Vincular pessoas com papéis | ROO-03, ROO-02 | `VinculoDePessoa`, `Atividade.vincular` | `AtividadeJdbcTest.vinculosSobrevivemAoIdaEVolta`, `GestaoNoSiteTest` | **demonstrável** |
| RF-09 | Consultar com três filtros combináveis | ROO-05, ROO-09 | `FiltroDeProgramacao`, `Programacao.consultar` | `ProgramacaoTest`, `ApiTest.filtrosCombinados` | **demonstrável** |
| RF-11 | Programação e pessoas em destaque no site | ROO-07 | `GerenciarProgramacao.consultarPublica` e `nomesDasPessoas` — o site exibe **nome e papel**, não contagem | `ApiTest.programacaoExibeNomeDoPalestrante`, `ApiTest.programacaoDeRascunho`, `RecursosEstaticosTest` | **demonstrável** |
| RF-16 | Selecionar atividades de interesse | ROO-01 | `AgendaPessoal.adicionar` é a regra; quem a aciona é `RealizarInscricao`, da Rebeca (decisão E-02) | `AgendaPessoalTest`, `PercursoCompletoTest.inscricaoGeraAgenda` | **demonstrável** |
| RF-17 | Agenda em ordem cronológica | ROO-04 | `RealizarInscricao.agendaPessoal`, `AgendaPessoal` | `PercursoCompletoTest.inscricaoGeraAgenda`, `ApiTest.inscricaoEAgenda` | **demonstrável** |
| RF-18 | Alertar ou impedir atividades conflitantes | ROO-05 | `AgendaPessoal`, `PoliticaDeConflito` | `PercursoCompletoTest.conflitoImpedeInscricao` | **demonstrável** |

### Inscrição e frequência — Rebeca

| RF | Requisito | ROO | Onde está | Teste | Situação |
|---|---|---|---|---|---|
| RF-12 | Cadastro e inscrição a partir do site | ROO-01 | `CadastrarUsuario` + `RealizarInscricao`, `site/app.js` | `ApiTest$PercursoHttp`, `RecursosEstaticosTest.secoesDosRequisitos` | **demonstrável** |
| RF-13 | Configurar inscrição por evento e atividade | ROO-05, ROO-09 | `Evento.politicaDeInscricao` — o **organizador** define; `PoliticaDeInscricao.validarAlvo` recusa a combinação errada; `Atividade.limiteDeVagas` | `ApiTest.politicaPorAtividadeExigeEscolha`, `ApiTest.politicaSomenteEventoRecusaEscolha`, `ApiTest.limiteDeVagasPelaApi`, `GestaoNoSiteTest` | **demonstrável** |
| RF-14 | Não confirmar acima do limite | ROO-02, ROO-03 | `ControleDeVagas`, `Atividade.controleDeVagas` | `ControleDeVagasTest` (7), `PercursoCompletoTest.vagaAcaba`, `ApiTest.limiteDeVagasPelaApi` (por HTTP) | **demonstrável** |
| RF-15 | Cancelar conforme prazo e liberar vaga | ROO-02, ROO-03 | `AntecedenciaDeCancelamento` (padrão 48 h, configurável) + `Evento.prazoDeCancelamento()`; o servidor decide o prazo (E-13) | `RegrasGeraisDoEventoTest$Antecedencia` (6), `ApiTest.antecedenciaConfiguravel`, `ApiTest.cancelamentoForaDaAntecedencia` | **demonstrável** |
| RF-19 | Configurar critério de presença por atividade | ROO-05 | `CriterioDePresenca`, `Atividade.definirCriterioDePresenca` | `AtividadeTest.criterioEhConfiguravel`, `AtividadeJdbcTest`, `GestaoNoSiteTest` | **demonstrável** |
| RF-20 | Gerar QR Code associado à frequência | ROO-03, ROO-09 | `TokenDeFrequencia`, `GeradorDeToken` + `GeradorDeTokenSeguro`, `TokenDeFrequenciaRepository` | `TokenDeFrequenciaTest` (8), `TokenDeFrequenciaJdbcTest` (6), `GeradorDeTokenSeguroTest`, `GestaoNoSiteTest` | **demonstrável** |
| RF-21 | Registrar frequência por leitura do QR Code | ROO-01 | `GerenciarFrequencia.registrarPorQrCode` | `PercursoCompletoTest.checkInPorQrCode`, `ApiTest.frequenciaPorHttp` | **demonstrável** |
| RF-22 | Lançamento ou correção manual por autorizado | ROO-07, ROO-08 | `HistoricoDeFrequencia.corrigir`, `AutorizacaoDeFrequencia` | `HistoricoDeFrequenciaTest` (11), `FrequenciaEAvaliacaoJdbcTest`, `GestaoNoSiteTest` | **demonstrável** |
| RF-23 | Calcular situação segundo regra vigente | ROO-05 | `PoliticaDeFrequencia`, `calcularSituacao` | `PoliticaDeFrequenciaTest` (16), `ApiTest.frequenciaPorHttp`, `GestaoNoSiteTest` | **demonstrável** |

### Avaliação — Igor

| RF | Requisito | ROO | Onde está | Teste | Situação |
|---|---|---|---|---|---|
| RF-24 | Criar questionários configuráveis | ROO-01, ROO-03 | `Questionario`, `JanelaDeRespostas` | `QuestionarioConfiguracaoTest` (7), `ApiTest.avaliacaoPorHttp`, `GestaoNoSiteTest` | **demonstrável** |
| RF-25 | Texto, escolha única e escala numérica | ROO-06, ROO-05 | `PerguntaTexto`, `PerguntaEscolhaUnica`, `PerguntaEscala` | `PerguntaTest` (18), `FrequenciaEAvaliacaoJdbcTest.tresTiposDePergunta`, `GestaoNoSiteTest` | **demonstrável** |
| RF-26 | Restringir a inscrito com presença, com motivo | ROO-07, ROO-08 | `AtividadeAvaliavel`, `GerenciarAvaliacao.atividadeAvaliavel` | `QuestionarioElegibilidadeTest` (9), `PercursoCompletoTest.ausenteNaoResponde` | **demonstrável** |
| RF-27 | Evitar múltiplas respostas ao mesmo questionário | ROO-05 | `PoliticaDeEdicao` | `QuestionarioSubmissaoTest` (8), `PercursoCompletoTest.segundaRespostaSubstitui` | **demonstrável** |
| RF-28 | Consolidar resultados | ROO-04, ROO-05 | `ResultadoConsolidado`, `ResumoDaPergunta` | `ConsolidacaoTest` (12), `PercursoCompletoTest.consolidacao`, `GestaoNoSiteTest` | **demonstrável** |

### Relatórios — Augusto

| RF | Requisito | ROO | Onde está | Teste | Situação |
|---|---|---|---|---|---|
| RF-29 | Relatório de inscritos por evento e atividade | ROO-04, ROO-05 | `Relatorios.RelatorioDeInscritos` — linhas **e** totalizações por situação | `PercursoCompletoTest.relatorioDeInscritosTotaliza`, `ApiTest.relatoriosECsv`, `GestaoNoSiteTest` | **demonstrável** |
| RF-30 | Relatório de frequência | ROO-04, ROO-05 | `Relatorios.frequencia` | `PercursoCompletoTest.relatorioDeFrequencia`, `ApiTest.relatorioDeFrequenciaCsv`, `GestaoNoSiteTest` | **demonstrável** |
| RF-31 | Exportação CSV portátil em UTF-8 | ROO-02 | `ExportadorCsv`, `RotasDeRelatorio` | `PercursoCompletoTest.exportacaoCsv`, `ApiTest.relatoriosECsv`, `GestaoNoSiteTest` | **demonstrável** |

**Cobertura: 31 de 31 requisitos obrigatórios.** RF-32 a RF-36 estão fora de escopo pela decisão
de equipe **E-28**, em `docs/decisoes/README.md`.

---

## 2. Regras de negócio

| RN | Regra | Onde vive | Teste |
|---|---|---|---|
| RN-01 | E-mail identifica uma única conta | `Email` (normaliza) + `CadastrarUsuario` + `uq_usuario_email` | `CadastrarUsuarioTest.emailDuplicadoEhRecusado`, `ApiTest.emailRepetido` |
| RN-02 | Fotografia é opcional | **simplificação declarada:** a equipe optou por não implementar imagem. Nada no sistema pede foto, então nenhum fluxo é bloqueado por ausência dela — que é o que a regra exige | `AtividadeTest`, `ApiTest.programacaoExibeNomeDoPalestrante` |
| RN-03 | Evento pode ter atividades simultâneas | `Programacao.noMesmoLocal` filtra por local | `ProgramacaoTest`, `PercursoCompletoTest.semSobreposicaoNaoHaConflito` |
| RN-04 | O estado do evento controla visibilidade | `SituacaoDoEvento.visivelPublicamente` | `EventoTest.aSituacaoSabeSeEhPublica` |
| RN-05 | Sem inscrição repetida no evento | `RealizarInscricao` + `uq_inscricao_confirmada` | `InscricaoJdbcTest.oBancoRecusaASegundaConfirmada` |
| RN-06 | Sem inscrição repetida na atividade | idem | `PercursoCompletoTest.inscricaoRepetida`, `ApiTest.inscricaoEAgenda` |
| RN-07 | Política de conflito única e documentada | `PoliticaDeConflito` — usada por `Programacao` e por `AgendaPessoal` | `PercursoCompletoTest.conflitoImpedeInscricao` |
| RN-08 | A agenda deriva de escolhas e inscrições válidas | `RealizarInscricao.agendaPessoal` (decisão E-02) | `PercursoCompletoTest.inscricaoGeraAgenda` |
| RN-09 | Frequência ligada à inscrição | `GerenciarFrequencia.exigirInscricaoConfirmada` | `PercursoCompletoTest.naoInscritoNaoRegistra` |
| RN-10 | QR Code sem senha nem dado pessoal | `TokenDeFrequencia` não tem campo onde caiba; o vínculo com a atividade é coluna do banco, não texto do token | `TokenDeFrequenciaTest`, `TokenDeFrequenciaJdbcTest.naoValeEmOutraAtividade` |
| RN-11 | Marcação imutável, rastreável | `RegistroDeFrequencia` (record) | `HistoricoDeFrequenciaTest` |
| RN-12 | Correção preserva o registro anterior | `HistoricoDeFrequencia.corrigir` (somente acréscimo) | `FrequenciaEAvaliacaoJdbcTest.correcaoNaoApagaALeituraOriginal` |
| RN-13 | Só inscrito com presença validada avalia | `Questionario.verificarElegibilidade` | `QuestionarioElegibilidadeTest`, `ApiTest.avaliacaoPorHttp` |
| RN-14 | No máximo uma resposta válida | `PoliticaDeEdicao` + `uq_submissao_valida` | `QuestionarioSubmissaoTest` |
| RN-15 | Política de identificação antes do envio | `PoliticaDeIdentificacao` congelada na submissão | `FrequenciaEAvaliacaoJdbcTest.politicaVigenteEhCongelada` |
| RN-17 | Mudanças não alteram registros consolidados | `SituacaoDaAvaliacao`, `Questionario.podeSerAlterado` | `ReconstituicaoTest.comSubmissaoNaoAceitaPerguntaNova` |
| RN-18 | Só administrador ou organizador autorizado altera dados do evento | `OperacaoProtegida`; `OperadorDoEvento` leva ao agregado **quem** opera e com que **alcance** — o organizador alcança os seus, o administrador alcança todos, como contingência (E-26) | `AutorizacaoTest`, `EventoTest$OperacaoAdministrativa`, `ApiTest.administradoraOperaEventoAlheioComoContingencia`, `ApiTest.organizadorAlheioNaoOperaEventoDeOutro` |
| RN-19 | Banco único é a fonte compartilhada por desktop, API e site | decisão **E-09**: os dois adaptadores de entrada falam a mesma API, e nenhum alcança o domínio | `CadeiaDeDependenciaTest`, `RecursosEstaticosTest`, `verificar.ps1` etapa 5 |
| RN-20 | Horários e datas consideram o fuso do evento | `PeriodoDoEvento`, `HorarioDaAtividade` | `PeriodoDoEventoTest`, `AtividadeTest` |

RN-16 trata de certificado (desejável) e está fora de escopo.

---

## 3. Requisitos não funcionais

| RNF | Exigência | Como é cumprido | Evidência |
|---|---|---|---|
| RNF-01 | Domínio e aplicação independentes de interface e persistência | módulos separados; setas só para dentro | `verificar.ps1` etapas 3 e 4 |
| RNF-02 | Contratos únicos para consumidores | site e desktop falam a **mesma** API (E-09) | `verificar.ps1` etapa 5, `CadeiaDeDependenciaTest` |
| RNF-03 | Java 21 com build reprodutível | `maven.compiler.release=21` | `mvn verify` |
| RNF-04 | `schema.sql`, carga e teste de criação | `banco/` + `BancoDeTeste` roda o próprio `schema.sql` | `verificar.ps1` etapa 7 |
| RNF-05 | Senha com hash apropriado, nunca em texto | PBKDF2 (E-08); `Credencial` é agregado separado | `Pbkdf2ServicoDeSenhaTest` (10), `CredencialJdbcTest.textoDaSenhaNaoEstaNoBanco` |
| RNF-06 | Autorização aplicada no caso de uso/API | `SessaoDeUsuario.exigirPermissao` | `ApiTest.participanteNaoCriaEvento`, `…participanteNaoCorrige` |
| RNF-07 | Entradas inválidas com mensagem clara | exceções de domínio em português; `TradutorDeErros` | `ApiTest$MensagensDeErro` (4) |
| RNF-08 | Coleta mínima e política de avaliação respeitada | nenhuma rota devolve `autorId` | `RotasDeAvaliacao` |
| RNF-09 | Contratos executáveis sem conhecimento técnico | `010 - API - Endpoints.md` §9 traz roteiro `curl` completo | — |
| RNF-10 | Consultas testadas com 500 participantes e 100 atividades | `banco/carga-volumetrica.sql` | medido: todas as consultas < 0,25 ms |
| RNF-11 | Operações críticas não duplicam por repetição | `ControleDeVagas` idempotente por `IdInscricao`; `consumo_de_token` com PK (token, participante) — decisão D-05 | `ControleDeVagasTest`, `TokenDeFrequenciaJdbcTest.consumoEIdempotente`, `ApiTest.leituraRepetidaNaoDuplica` |
| RNF-12 | Regras centrais testadas sem interface | 286 testes de domínio, sem framework | `mvn -pl dominio test` |
| RNF-13 | Nomes expressivos e dependências justificadas | vocabulário do requisito em toda parte | `002`, `009` |
| RNF-14 | Falhas registradas sem segredo | 500 nunca traz mensagem do banco | `TradutorDeErros` |
| RNF-15 | README com pré-requisitos, configuração e dados | `README.md` | `verificar.ps1` etapa 6 |

---

## 4. Critérios de POO — a dimensão de maior peso (30% + 20%)

| ROO | Critério | Evidência mais direta | Situação |
|---|---|---|---|
| ROO-01 | Modelo de domínio | 94 classes com o vocabulário do requisito; nenhuma é recipiente de dados | **forte** |
| ROO-02 | Encapsulamento | sem setters públicos; validação antes de mutação; coleções imutáveis | **forte** |
| ROO-03 | Objetos de valor | 32 `record` imutáveis com validação no construtor | **forte** |
| ROO-04 | Composição e colaboração | `Questionario`→perguntas→submissões→respostas, em quatro tabelas | **forte** |
| ROO-05 | Polimorfismo | 14 pontos de variação por método abstrato, sem `if` por tipo | **forte** |
| ROO-06 | Herança | `Usuario` selada, `Pergunta`, `ResumoDaPergunta` | **forte** |
| ROO-07 | Interfaces | `AtividadeAvaliavel` (4 métodos), `AutorizacaoDeFrequencia` (1), 8 portas de repositório | **forte** |
| ROO-08 | SOLID | `infraestrutura` implementa contrato de `aplicacao` — a seta aponta para dentro | **forte** |
| ROO-09 | Arquitetura hexagonal | o sistema inteiro roda em memória trocando um construtor (`Contexto`, `ApiTest`) | **forte** |
| ROO-10 | Padrões de projeto | 8 padrões com problema, efeito e alternativa descartada | **forte** |
| ROO-11 | Erros do domínio | 13 exceções de domínio + 5 de aplicação, cada uma com um código HTTP | **forte** |
| ROO-12 | Testes e refatoração | 609 testes; refatorações registradas com antes e depois | **forte** |

**Doze de doze fortes.** ROO-09 era o único parcial em 10/09, por não existir
camada de aplicação. Ele fechou quando os adaptadores passaram a existir — e a evidência não é
o diagrama: é o fato de `ApiTest` subir a API inteira com adaptadores em memória, sem que
nenhuma rota perceba.

---

## 5. Cenários de aceitação

| CA | Cenário | Onde é exercitado | Situação |
|---|---|---|---|
| CA-01 | Publicação | `PercursoCompletoTest$Publicacao`, `ApiTest.catalogoPublico` | **demonstrável** |
| CA-02 | Inscrição | `ApiTest.inscricaoEAgenda` | **demonstrável** |
| CA-03 | Agenda e conflito | `PercursoCompletoTest.conflitoImpedeInscricao` | **demonstrável** |
| CA-04 | Frequência por QR Code | `ApiTest.frequenciaPorHttp` | **demonstrável** |
| CA-05 | Alternativa manual | `PercursoCompletoTest.correcaoManualPreservaHistorico` | **demonstrável** |
| CA-06 | Avaliação restrita | `ApiTest.avaliacaoPorHttp` | **demonstrável** |
| CA-07 | Relatórios e exportação | `ApiTest.relatoriosECsv` | **demonstrável** |
| CA-08 | Certificado | — | **fora de escopo** (desejável) |

---

## 6. O que esta matriz não esconde

Três coisas ficaram de fora, e é melhor que estejam escritas aqui do que descobertas na
apresentação:

1. **O repositório Git** (entregável 11.1 item 1) depende de ação humana — só a Rebeca pode
   transferir o repositório que já existe no GitHub. Nenhum agente deve executá-la.

2. ~~**O roteiro da demonstração** ao vivo não existe como documento.~~ **Fechado em
   13/09/2026:** `012 - Roteiros de Demonstracao.md`, com três alternativas e a cobertura dos
   cinco itens que a seção 11.2 do PDF exige.

3. ~~**O consumo do token de QR Code não é registrado.**~~ **Fechado em 13/09/2026** pela
   conclusão da decisão **D-05**. O token emitido passou a ser gravado, a validade vem da
   emissão — e não do cliente —, e o par (token, participante) é chave primária em
   `consumo_de_token`, o que torna a releitura operação sem efeito. Ver `docs/decisoes/D-05.md`.
