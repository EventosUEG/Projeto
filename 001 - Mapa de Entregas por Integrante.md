# 001 — Mapa de Entregas por Integrante

## Objetivo e fonte de verdade

Este documento registra o que cada integrante entrega no projeto integrado da Plataforma de
Gestão de Eventos. A divisão preserva as atribuições definidas pela equipe em 01/09/2026:

| Integrante | Domínio principal |
|---|---|
| Augusto | usuário, identidade, autorização, evento e relatórios |
| Israell | atividade, programação e agenda |
| Rebeca | inscrição, vagas, frequência e QR Code |
| Igor | avaliação e interfaces administrativas |

O código em `dominio/src/main`, os casos de uso, os adaptadores, as rotas e os testes são a
fonte de verdade. Um requisito compartilhado possui um dono de fluxo e colaboradores
explícitos; isso não autoriza centralizar regras de outros pacotes em uma classe genérica.

**Revisado em 19/09/2026.** A verificação executada nesta revisão foi
`scripts/verificar.ps1 -PularBanco`: **BUILD SUCCESS, 609 testes, 0 falhas e 0 erros**.
As etapas de banco não foram necessárias para conferir este mapa; a verificação integral com
MariaDB continua sendo `scripts/verificar.ps1`.

## Estado atual do projeto integrado

O reactor possui seis módulos (`dominio`, `aplicacao`, `infraestrutura`, `api`, `desktop` e
`site`) mais o POM agregador. A API Javalin expõe 35 rotas; a persistência possui oito
adaptadores JDBC; site e desktop consomem a mesma API.

| Área | Evidência atual | Situação |
|---|---|---|
| Domínio | 94 classes em 7 pacotes; 286 testes de domínio | completo |
| Aplicação | 11 casos de uso e 8 portas de repositório | completo |
| Infraestrutura | 8 adaptadores JDBC, senha PBKDF2 e token seguro | completo |
| API | 35 rotas HTTP sobre os mesmos casos de uso | completo |
| Clientes | site público, gestão web e desktop Swing | completo |
| Banco | 15 tabelas, dados de demonstração e carga volumétrica | completo |
| Integração | CA-01 a CA-07 automatizados | completo |

### Contagem atual dos testes de domínio por responsável

| Responsável | Pacotes | Classes | Testes |
|---|---|---:|---:|
| Augusto | `usuario`, `evento` | 21 | 86 |
| Israell | `programacao` | 14 | 39 |
| Rebeca | `inscricao`, `frequencia` | 25 | 60 |
| Igor | `avaliacao` | 29 | 87 |
| Compartilhado | `comum` | 5 | 2 |
| Equipe | testes de reconstituição na raiz do módulo | — | 12 |
| **Total do módulo `dominio`** | 7 pacotes | **94** | **286** |

Os outros módulos somam 323 testes de aplicação e adaptadores: aplicação 134,
infraestrutura 98, API 64, desktop 6 e
site 21. O total do reactor é **609**.

<!-- historico: as duas subsecoes seguintes registram o ponto de partida e a paridade de dominio; nao descrevem pendencias atuais -->

## Histórico — situação encontrada em 10/09/2026

| Área | Evidência naquela data | Avaliação naquela data |
|---|---|---|
| Projeto da equipe | `Projeto01/plataforma-eventos` possuía POMs, README e decisões iniciais | estrutura criada; requisitos funcionais pendentes |
| Augusto | não havia classes nem testes em `usuario` e `evento` | implementação completa pendente |
| Israell | não havia classes nem testes em `programacao` | implementação completa pendente |
| Rebeca | não havia classes nem testes em `inscricao` e `frequencia` | implementação completa pendente |
| Igor | `projetoAlvo` possuía avaliação isolada e 78 testes registrados | integração com os contratos compartilhados pendente |
| Integração | não havia API executável, banco reproduzível nem CA-01 a CA-07 integrados | integração pendente |

## Histórico — paridade de domínio em 10/09/2026

Naquela fase existia apenas o módulo de domínio compartilhado. O build fechava em **203 testes naquela data**: Augusto 37, Israell 30, Rebeca 51, Igor 83 e 2 no pacote `comum`.

| Integrante | Resultado daquela fase |
|---|---|
| Augusto | `usuario` e `evento` integrados ao domínio compartilhado |
| Israell | `programacao` e o contrato `AtividadeAvaliavel` integrados |
| Rebeca | `inscricao` e `frequencia` integrados |
| Igor | avaliação adaptada para `comum.IdUsuario` e `programacao.AtividadeAvaliavel` |

Aplicação, JDBC, API e clientes ainda não existiam nessa fotografia histórica. Essas camadas
foram concluídas depois e estão relacionadas nas seções atuais deste documento.

<!-- /historico -->

## Critério de pronto comprovado

Cada RF marcado como completo possui:

1. comportamento acessível por caso de uso;
2. regra central protegida no objeto de domínio apropriado;
3. porta de persistência e adaptador JDBC quando o fluxo grava estado;
4. caminho válido e erros relevantes testados;
5. integração com os domínios vizinhos quando necessária;
6. rastreabilidade entre RF, RN, ROO, classe, teste e cenário;
7. documentação de execução e das decisões;
8. caminho de demonstração pelo site, desktop ou API.

## Augusto — usuário, evento e relatórios

### Requisitos sob responsabilidade

RF-01 a RF-04, RF-10 e RF-29 a RF-31. Augusto também mantém a estrutura compartilhada de
identificadores em `comum` mediante revisão da equipe.

### Entregas existentes

| Camada | Artefatos principais |
|---|---|
| Domínio | `usuario` (10 classes), `evento` (11 classes) e identificadores de `comum` |
| Aplicação | `CadastrarUsuario`, `AutenticarUsuario`, `AtualizarDadosDoParticipante`, `GerenciarEvento`, `Relatorios`, `ExportadorCsv` e `SessaoDeUsuario` |
| Portas | `UsuarioRepository`, `CredencialRepository`, `EventoRepository`, `ServicoDeSenha` e `GeradorDeToken` |
| Infraestrutura | `UsuarioJdbc`, `CredencialJdbc`, `EventoJdbc` e `Pbkdf2ServicoDeSenha` |
| API | `RotasDeIdentidade`, `RotasDeEvento` e `RotasDeRelatorio` |
| Testes de domínio | 86, nos pacotes `usuario` e `evento` |
| Documentação | `004 - ... Augusto ...` e `docs/integrantes/augusto/` |

### Fronteiras

- fornece `IdUsuario` aos outros três domínios;
- fornece `IdEvento` a programação e inscrição;
- fornece autorização por `Usuario.podeExecutar` à aplicação;
- consome projeções de Rebeca e Israell nos relatórios;
- não decide vagas, conflitos de agenda, presença ou avaliação.

## Israell — atividade, programação e agenda

### Requisitos sob responsabilidade

RF-05 a RF-09, RF-11 e RF-16 a RF-18.

### Entregas existentes

| Camada | Artefatos principais |
|---|---|
| Domínio | `programacao` (14 classes), incluindo `Atividade`, `Programacao`, `AgendaPessoal` e `AtividadeAvaliavel` |
| Aplicação | `GerenciarProgramacao` |
| Portas | `AtividadeRepository` |
| Infraestrutura | `AtividadeJdbc` |
| API | rotas públicas e de gestão de atividades montadas por `RotasDeEvento` |
| Cliente | `site/src/main/resources/static/app.js`, lado de quem participa |
| Testes de domínio | 39 no pacote `programacao` |
| Documentação | `004 - ... Israell ...` e `docs/integrantes/israell/` |

### Fronteiras

- publica `AtividadeAvaliavel` para avaliação;
- recebe `IdUsuario` e `IdEvento` sem importar agregados de Augusto;
- usa `ControleDeVagas` e `CriterioDePresenca`, de Rebeca, como objetos de configuração;
- não autentica usuários, confirma inscrições nem calcula presença.

## Rebeca — inscrição, vagas e frequência

### Requisitos sob responsabilidade

RF-12 a RF-15 e RF-19 a RF-23.

### Entregas existentes

| Camada | Artefatos principais |
|---|---|
| Domínio | `inscricao` (9 classes) e `frequencia` (16 classes) |
| Aplicação | `RealizarInscricao` e `GerenciarFrequencia` |
| Portas | `InscricaoRepository`, `HistoricoDeFrequenciaRepository` e `TokenDeFrequenciaRepository` |
| Infraestrutura | `InscricaoJdbc`, `HistoricoDeFrequenciaJdbc`, `TokenDeFrequenciaJdbc` e `GeradorDeTokenSeguro` |
| API | `RotasDeInscricao` e `RotasDeFrequencia` |
| Testes de domínio | 60 nos pacotes `inscricao` e `frequencia` |
| Documentação | `004 - ... Rebeca ...` e `docs/integrantes/rebeca/` |

### Fronteiras

- recebe identidades e contexto do evento sem importar agregados de Augusto;
- publica `PoliticaDeInscricao`, `ControleDeVagas` e `CriterioDePresenca` para configuração de evento e atividade;
- fornece confirmação de inscrição e situação de presença à avaliação por adaptador;
- não define programação nem conhece perguntas de avaliação.

## Igor — avaliação e interfaces administrativas

### Requisitos sob responsabilidade

RF-24 a RF-28. Pela decisão E-05, Igor também responde pela interface administrativa; a
decisão E-21 estende essa responsabilidade à gestão web.

### Entregas existentes

| Camada | Artefatos principais |
|---|---|
| Domínio | `avaliacao` (29 classes), incluindo questionário, perguntas, submissão, elegibilidade e consolidação |
| Aplicação | `GerenciarAvaliacao` |
| Portas | `AvaliacaoRepository` |
| Infraestrutura | `AvaliacaoJdbc` |
| API | `RotasDeAvaliacao` |
| Clientes | `desktop/.../JanelaDoOrganizador.java` e `site/.../gestao.js` |
| Testes de domínio | 87 no pacote `avaliacao` |
| Documentação | `004 - ... Igor ...` e `docs/integrantes/igor/` |

### Integração concluída

- `IdParticipante` foi substituído por `comum.IdUsuario`;
- avaliação consome `programacao.AtividadeAvaliavel`;
- `GerenciarAvaliacao` compõe atividade, inscrição e frequência reais;
- `AvaliacaoJdbc` persiste questionários, perguntas e submissões;
- CA-06 cobre inscrito presente, inelegibilidade, janela e consolidação;
- reconstituição preserva histórico e anonimato.

## Propriedade das interfaces

| Arquivo | Dono do código da interface | Responsabilidade |
|---|---|---|
| `site/src/main/resources/static/app.js` | Israell | catálogo, inscrição, agenda, presença e avaliação no lado participante |
| `site/src/main/resources/static/gestao.js` | Igor | quatro abas administrativas |
| `desktop/src/main/java/br/ueg/eventos/desktop/JanelaDoOrganizador.java` | Igor | administração no cliente Swing |

A propriedade da tela não muda o dono da regra. Por exemplo, Igor mantém a aba de frequência
como interface; RF-20, RF-22 e RF-23 continuam pertencendo a Rebeca.

## Requisitos compartilhados

| RF | Dono do fluxo | Colaboração comprovada |
|---|---|---|
| RF-11 | Israell | Augusto fornece a visibilidade pública do evento |
| RF-12 | Rebeca | Augusto fornece cadastro e identidade autenticada |
| RF-16 a RF-18 | Israell | Rebeca fornece inscrição válida e vagas |
| RF-24 a RF-28 | Igor | Israell publica a atividade; Rebeca fornece inscrição e presença |
| RF-29 | Augusto | Rebeca fornece inscritos; Israell identifica atividades |
| RF-30 | Augusto | Rebeca fornece registros e situação; Israell fornece programação |
| RF-31 | Augusto | os relatórios compartilhados alimentam o CSV UTF-8 |

## Cenários integrados

| Cenário | Dono | Colaboradores | Evidência |
|---|---|---|---|
| CA-01 cadastro e acesso | Augusto | — | aplicação e API |
| CA-02 inscrição | Rebeca | Augusto | cadastro, inscrição e persistência |
| CA-03 agenda | Israell | Rebeca | escolha, conflito e ordem cronológica |
| CA-04 frequência por QR | Rebeca | Israell | token emitido, consumo idempotente e situação |
| CA-05 correção manual | Rebeca | Augusto e Israell | autorização e histórico somente acréscimo |
| CA-06 avaliação | Igor | Israell e Rebeca | inscrição, presença, resposta e consolidação |
| CA-07 relatório | Augusto | Israell e Rebeca | consulta e CSV coerentes com o banco |

## Arquivos compartilhados e revisão

| Área | Regra |
|---|---|
| `dominio.comum` | mudança exige acordo da equipe |
| POMs e build | mudança exige revisão de quem tiver módulo afetado |
| `banco/schema.sql` | chave estrangeira exige revisão dos dois donos envolvidos |
| API | rota acompanha o caso de uso ou recebe revisão do dono do fluxo |
| rastreabilidade | cada dono atualiza suas linhas junto da mudança funcional |
| diagramas 003 e 009 | relações externas recebem revisão do outro domínio |
| testes integrados | dono do cenário escreve; colaboradores revisam os contratos consumidos |

## Situação do repositório GitHub

Em 19/09/2026, a organização `EventosUEG` existe, mas `EventosUEG/Projeto` ainda não está
disponível. Esta árvore local não contém `.git` e não deve receber `git init`. Os quatro
arquivos `005 - Comandos GitHub - <nome>.md` descrevem o bloqueio, a transferência do histórico
pela responsável e o fluxo de contribuição depois que o repositório canônico estiver acessível.

## Conferência antes da entrega

- `mvn verify` termina com 609 testes, 0 falhas e 0 erros;
- `scripts/verificar.ps1` passa com o MariaDB disponível;
- RF-01 a RF-31 possuem código, teste e linha de rastreabilidade;
- CA-01 a CA-07 exercitam os mesmos módulos e a mesma fonte de dados;
- os mapas 002 e 004 coincidem com as classes atuais;
- os diagramas PlantUML correspondem aos pacotes;
- cada integrante explica as decisões dos arquivos que assina;
- autoria, branches e PRs são conferidos no repositório canônico depois da transferência.
