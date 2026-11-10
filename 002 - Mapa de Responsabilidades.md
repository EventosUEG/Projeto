# 002 — Mapa de Responsabilidades

Mapa das classes do módulo `dominio` do projeto `plataforma-eventos`, gerado a partir do
código real. **Revisado em 19 de setembro de 2026.** A revisão atual conferiu novamente os
94 arquivos Java, as contagens por pacote, os testes e as quatro travessias entre domínios.

Para cada classe: **o que ela sabe**, **o que ela faz**, **qual invariante protege**,
**quem ela conhece**, **quem é o dono** e **quais requisitos atende**.

Esta é a versão Markdown, que é a **fonte**. A versão `.docx` contém o mesmo conjunto de
entradas.

**Estado verificado:** `mvn verify` → `BUILD SUCCESS`, 609 testes, 0 falhas, 0 erros.

---

## Divisão por integrante

| Integrante | Pacotes | Classes | Testes |
|---|---|---|---|
| Augusto | `usuario`, `evento` | 21 | 86 |
| Israell | `programacao` | 14 | 39 |
| Rebeca | `inscricao`, `frequencia` | 25 | 60 |
| Igor | `avaliacao` | 29 | 87 |
| Compartilhado | `comum` | 5 | 2 |
| **Total** | 7 pacotes | **94** | **274** |

Os 274 são os testes dos pacotes com dono. Com os 12 de `ReconstituicaoTest`, que é da equipe e
fica na raiz de `dominio/src/test`, o módulo `dominio` fecha em **286**; o reactor inteiro, em
**609**, somando aplicação, infraestrutura, API, site e desktop.

Nenhuma classe tem dois donos. `comum` é compartilhado e não pertence a nenhum
integrante isoladamente: mudanças nele exigem acordo da equipe.

---

## Pacote `comum` — compartilhado

| Classe | Sabe | Faz | Invariante | Conhece | Requisitos |
|---|---|---|---|---|---|
| `IdUsuario` | um `UUID` que identifica uma pessoa | comparar identidades por valor | não pode ser nulo | `ValorInvalido` | base de RF-01 a RF-28 |
| `IdEvento` | um `UUID` que identifica um evento | comparar eventos por valor | não pode ser nulo | `ValorInvalido` | base de RF-04 a RF-15 |
| `IdAtividade` | um `UUID` que identifica uma atividade | comparar atividades por valor | não pode ser nulo | `ValorInvalido` | base de RF-05 a RF-28 |
| `ErroDeDominio` | uma mensagem em português | sinalizar violação de regra de negócio | — | — | ROO-11 |
| `ValorInvalido` | uma mensagem em português | sinalizar valor que não forma um objeto válido | — | `ErroDeDominio` | ROO-11 |

---

## Pacote `usuario` — Augusto

| Classe | Sabe | Faz | Invariante | Conhece | Requisitos |
|---|---|---|---|---|---|
| `Usuario` (selada, abstrata) | identificador, nome e e-mail | expor identidade, atualizar dados controladamente, delegar perfil e permissão | identificador nunca muda; nome e e-mail nunca são nulos; validação ocorre antes da atribuição | `IdUsuario`, `NomeDePessoa`, `Email`, `Perfil`, `OperacaoProtegida` | RF-01, RF-02, RF-03 |
| `Participante` | nada além do que `Usuario` guarda | declarar perfil `PARTICIPANTE` e recusar toda operação protegida | não executa operação protegida | `Perfil`, `OperacaoProtegida` | RF-02 |
| `Organizador` | nada além do que `Usuario` guarda | permitir `GERENCIAR_EVENTO`, `ENCERRAR_EVENTO` e `REGISTRAR_FREQUENCIA`, recusar `GERENCIAR_USUARIOS` | o `switch` é exaustivo: operação nova obriga decisão explícita | `Perfil`, `OperacaoProtegida` | RF-02, RF-22, RN-18 |
| `Administrador` | nada além do que `Usuario` guarda | permitir toda operação protegida | operação nula é recusada | `Perfil`, `OperacaoProtegida` | RF-02, RN-18 |
| `Perfil` | os três perfis existentes | identificar o perfil em consulta e relatório | conjunto fechado | — | RF-02 |
| `OperacaoProtegida` | as quatro operações que exigem permissão | nomear o que precisa de autorização | conjunto fechado; ampliar quebra o `switch` de `Organizador` e obriga decisão explícita | — | RF-02, RF-22, RN-18 |
| `NomeDePessoa` | um texto | validar e remover espaços das pontas | não é nulo nem vazio | `ValorInvalido` | RF-01 |
| `Email` | um texto | normalizar para minúsculas, remover espaços e validar formato | e-mails que representam a mesma conta são iguais por `equals` | `ValorInvalido` | RF-01, RN-01 |
| `Credencial` (raiz) | de quem é a senha, a senha protegida e quando mudou | trocar a senha e conferir se um hash confere | é agregado **separado** de `Usuario`: nenhum método de `Usuario` devolve senha, então a API não teria como vazá-la; recusa relógio andando para trás; `toString` esconde hash e dono | `IdUsuario`, `SenhaProtegida`, `ValorInvalido` | RF-01, RF-02, RNF-05 |
| `SenhaProtegida` | o algoritmo e o valor protegido | transportar a senha já protegida, nunca o texto | nunca guarda texto puro; `toString` é sobrescrito para não imprimir o hash | `ValorInvalido` | RNF-05 |

---

## Pacote `evento` — Augusto

| Classe | Sabe | Faz | Invariante | Conhece | Requisitos |
|---|---|---|---|---|---|
| `Evento` (raiz) | identificador, organizador, **título, descrição, período, modalidade, local**, as regras gerais (política de inscrição e antecedência de cancelamento) e a situação | publicar, encerrar, corrigir texto, mudar realização, definir regras gerais, calcular o prazo de cancelamento e informar visibilidade pública | nasce em `RASCUNHO`; só `RASCUNHO`→`PUBLICADO` e `PUBLICADO`→`ENCERRADO`; só o organizador transiciona; validação antes da mutação | `IdEvento`, `IdUsuario`, `TituloDoEvento`, `DescricaoDoEvento`, `PeriodoDoEvento`, `ModalidadeDoEvento`, `LocalDoEvento`, `AntecedenciaDeCancelamento`, `PoliticaDeInscricao`, `SituacaoDoEvento`, `EventoInvalido` | RF-04, RF-10, RF-13, RF-15, RN-04, RN-18 |
| `PeriodoDoEvento` | início e fim | informar o fuso configurado do evento | início e fim não nulos, no mesmo fuso, com fim não anterior ao início | `ValorInvalido` | RF-04, RN-20 |
| `SituacaoDoEvento` | os três estados do ciclo de vida | nomear o estado | conjunto fechado | — | RF-04, RN-04 |
| `TituloDoEvento` | um texto | validar e normalizar o nome do evento | não é vazio; no máximo 200 caracteres | `ValorInvalido` | RF-04, RF-10 |
| `DescricaoDoEvento` | um texto | guardar a explicação do evento | pode ser vazia, nunca nula; no máximo 2000 caracteres | `ValorInvalido` | RF-04 |
| `LocalDoEvento` | um texto | dizer onde o evento acontece | quando informado, não é vazio | `ValorInvalido` | RF-04 |
| `ModalidadeDoEvento` | presencial, on-line e híbrido | **responder se a modalidade exige local** | enum polimórfico: cada constante implementa `exigeLocal()`, então uma quarta obriga a decidir | — | RF-04 |
| `AntecedenciaDeCancelamento` | quantas horas antes do início | calcular o prazo-limite a partir do início do evento | não é negativa; zero significa "até o início" | `ValorInvalido` | RF-15 |
| `OperadorDoEvento` | quem opera o evento e com que alcance | levar ao agregado a decisão pronta sobre autorização, sem que ele conheça perfis | identificador e alcance não podem ser nulos | `AlcanceDoOperador`, `IdUsuario` | RN-18 |
| `AlcanceDoOperador` | próprio evento ou qualquer evento | nomear o alcance da ação; é o que separa organizador de acesso administrativo | conjunto fechado | — | RN-18 |
| `EventoInvalido` | uma mensagem em português | sinalizar transição ou operador inválidos | — | `ErroDeDominio` | RF-04, ROO-11 |

---

## Pacote `programacao` — Israell

| Classe | Sabe | Faz | Invariante | Conhece | Requisitos |
|---|---|---|---|---|---|
| `Atividade` (raiz) | identificador, evento, título, tipo, horário, local, trilha, categoria e vínculos | vincular pessoas, informar classificações e detectar conflito com outra atividade | nenhum campo obrigatório é nulo; título não é vazio; vínculos saem somente para leitura; vínculo repetido é recusado | `IdAtividade`, `IdEvento`, `TipoDeAtividade`, `HorarioDaAtividade`, `Local`, `Trilha`, `Categoria`, `VinculoDePessoa`, `ControleDeVagas`, `CriterioDePresenca` | RF-05 a RF-08, RF-13, RF-19 |
| `TipoDeAtividade` | o nome do tipo | permitir tipo novo sem recompilar | nome não vazio, normalizado | `ValorInvalido` | RF-05 |
| `Trilha` | o nome da trilha | classificar a atividade | nome não vazio, normalizado | `ValorInvalido` | RF-06 |
| `Categoria` | o nome da categoria | classificar a atividade de forma **opcional** | nome não vazio quando presente | `ValorInvalido` | RF-06 |
| `Local` | o nome do espaço | identificar o espaço e servir de base ao conflito | nome não vazio, normalizado | `ValorInvalido` | RF-06, RF-07 |
| `HorarioDaAtividade` | início e fim | detectar sobreposição e informar o fuso | não nulos, mesmo fuso, fim estritamente após o início | `ValorInvalido` | RF-07, RN-20 |
| `PapelNaAtividade` | palestrante, apresentador e responsável | nomear o papel do vínculo | conjunto fechado | — | RF-08 |
| `VinculoDePessoa` | a pessoa e o papel | ligar uma identidade a uma atividade | pessoa e papel não nulos; não guarda fotografia | `IdUsuario`, `PapelNaAtividade`, `ValorInvalido` | RF-08, RN-02 |
| `PoliticaDeConflito` | as duas reações possíveis | detectar conflitos por sobreposição e bloquear ou alertar | é a única decisão de conflito da plataforma; `ALERTAR` devolve os conflitos detectados | `Atividade`, `ConflitoDeHorario`, `ValorInvalido` | RF-07, RF-18, RN-07 |
| `Programacao` | a grade do evento e a política vigente | adicionar atividade validando conflito de local e consultar por filtro | atividades do mesmo local não se sobrepõem sob `BLOQUEAR`; a consulta sai ordenada e imutável | `Atividade`, `PoliticaDeConflito`, `FiltroDeProgramacao` | RF-07, RF-09, RF-11, RN-03 |
| `FiltroDeProgramacao` | data, trilha, tipo, local e categoria | aceitar ou recusar uma atividade compondo predicados | campo nulo não restringe; ausência de categoria não corresponde a nenhuma categoria | `Atividade` | RF-09 |
| `AgendaPessoal` | os itens escolhidos e a política vigente | acrescentar atividade sem duplicidade e listar em ordem cronológica | duplicidade é verificada antes do conflito; recusa deixa a agenda inalterada; a lista sai imutável | `Atividade`, `PoliticaDeConflito` | RF-16, RF-17, RF-18, RN-08 |
| `ConflitoDeHorario` | uma mensagem em português com os dois títulos | sinalizar conflito bloqueado | — | `ErroDeDominio` | RF-07, RF-18, ROO-11 |
| `AtividadeAvaliavel` (interface) | nada — é contrato | publicar identificador, título e as duas consultas de elegibilidade | contrato mínimo: nada além do que a avaliação precisa | `IdAtividade`, `IdUsuario` | RF-26, RN-13, ROO-07 |

---

## Pacote `inscricao` — Rebeca

| Classe | Sabe | Faz | Invariante | Conhece | Requisitos |
|---|---|---|---|---|---|
| `Inscricao` (raiz) | identificador, participante, evento, atividade opcional, política, instante e situação | confirmar reservando vaga e cancelar liberando vaga | nasce `PENDENTE`; confirmar é idempotente; cancelada não volta a confirmada; toda validação ocorre antes de qualquer mutação | `IdInscricao`, `IdUsuario`, `IdEvento`, `IdAtividade`, `PoliticaDeInscricao`, `SituacaoDaInscricao`, `ControleDeVagas`, `PrazoDeCancelamento` | RF-12 a RF-15, RN-05, RN-06 |
| `IdInscricao` | um `UUID` | identificar a reserva de vaga | não pode ser nulo | `ValorInvalido` | RF-14 |
| `SituacaoDaInscricao` | pendente, confirmada e cancelada | nomear o estado da inscrição | conjunto fechado | — | RF-12, RF-15 |
| `PoliticaDeInscricao` | as três configurações | decidir se a atividade é proibida, opcional ou obrigatória | a decisão fica dentro do enum, não no chamador | `IdAtividade`, `ValorInvalido` | RF-13, RN-05 |
| `ControleDeVagas` | o limite opcional e o conjunto de reservas | reservar e liberar capacidade | reservar é idempotente por `IdInscricao`; nunca ultrapassa o limite; `ilimitado()` nunca recusa | `IdInscricao`, `SemVagaDisponivel`, `ValorInvalido` | RF-14, RN-06 |
| `PrazoDeCancelamento` | o instante limite | decidir se o cancelamento é permitido | o instante igual ao limite ainda é permitido; não consulta o relógio | `ValorInvalido` | RF-15 |
| `SemVagaDisponivel` | uma mensagem em português | sinalizar limite atingido | — | `ErroDeDominio` | RF-14, ROO-11 |
| `CancelamentoInvalido` | uma mensagem em português | sinalizar situação ou prazo inválidos | — | `ErroDeDominio` | RF-15, ROO-11 |
| `InscricaoInvalida` | uma mensagem em português | sinalizar confirmação de inscrição cancelada | — | `ErroDeDominio` | RF-12, ROO-11 |

---

## Pacote `frequencia` — Rebeca

| Classe | Sabe | Faz | Invariante | Conhece | Requisitos |
|---|---|---|---|---|---|
| `HistoricoDeFrequencia` (raiz) | os registros e a autorização vigente | registrar leitura de QR Code, corrigir manualmente e calcular a situação | é **somente acréscimo**: corrigir nunca apaga nem substitui; `registrar` só aceita `QR_CODE`; correção exige autorização; os registros saem imutáveis | `RegistroDeFrequencia`, `AutorizacaoDeFrequencia`, `PoliticaDeFrequencia`, `CorrecaoNaoAutorizada`, `ValorInvalido` | RF-21, RF-22, RF-23, RN-12, RN-17 |
| `RegistroDeFrequencia` | participante, atividade, instante, tipo, origem, responsável e motivo | representar uma marcação imutável | `MANUAL` exige responsável e motivo; `QR_CODE` proíbe os dois | `IdUsuario`, `IdAtividade`, `TipoDeMarcacao`, `OrigemDaMarcacao`, `ValorInvalido` | RF-21, RF-22, RN-11 |
| `TipoDeMarcacao` | check-in, entrada, saída e validação manual | nomear o tipo da marcação | conjunto fechado | — | RF-19, RF-21 |
| `ChaveDeFrequencia` | o participante e a atividade | identificar um histórico | os dois são obrigatórios; é a identidade do agregado, e `exigirRegistro` recusa marcação que não pertença a ela | `IdUsuario`, `IdAtividade`, `ValorInvalido` | RF-21, RF-23 |
| `CriterioDePresenca` | os três critérios de RF-19 | **escolher a política** de presença da atividade | enum polimórfico: cada constante responde `politica()`, então acrescentar critério não abre `switch` em lugar nenhum | `PoliticaDeFrequencia` | RF-19, RN-09 |
| `TokenNaoReconhecido` | uma mensagem em português | sinalizar código que não foi emitido para esta atividade | — | `ErroDeDominio` | RF-20, D-05, ROO-11 |
| `OrigemDaMarcacao` | QR Code e manual | distinguir leitura automática de intervenção humana | conjunto fechado | — | RF-21, RF-22, RN-11 |
| `TokenDeFrequencia` | um valor opaco e a validade | recusar uso fora da validade | o valor casa com `[A-Za-z0-9_-]{8,}`; não há campo onde caiba dado pessoal; o instante da expiração já é inválido | `TokenExpirado`, `ValorInvalido` | RF-20, RN-10 |
| `PoliticaDeFrequencia` (interface) | nada — é contrato | calcular a situação a partir dos registros | não altera a lista recebida | `RegistroDeFrequencia`, `SituacaoDePresenca` | RF-19, RF-23, RN-09 |
| `CheckInUnico` | nada | declarar presente quem tem um check-in | sem check-in, ausente | `RegistroDeFrequencia`, `SituacaoDePresenca` | RF-19, RF-23 |
| `EntradaESaida` | nada | declarar presente com entrada e saída, parcial com uma só | uma marcação isolada é parcial, nunca ausente | `RegistroDeFrequencia`, `SituacaoDePresenca` | RF-19, RF-23 |
| `ValidacaoManual` | nada | declarar presente quem tem validação manual de origem `MANUAL` | leitura automática não substitui validação manual | `RegistroDeFrequencia`, `SituacaoDePresenca` | RF-19, RF-23 |
| `SituacaoDePresenca` | presente, parcial e ausente | nomear o resultado do cálculo | conjunto fechado | — | RF-23 |
| `AutorizacaoDeFrequencia` (interface) | nada — é contrato | responder se o responsável pode lançar ou corrigir | contrato de um método; não conhece perfis de usuário | `IdUsuario` | RF-22, ROO-07 |
| `TokenExpirado` | uma mensagem em português | sinalizar token fora da validade | — | `ErroDeDominio` | RF-20, ROO-11 |
| `CorrecaoNaoAutorizada` | uma mensagem em português | sinalizar correção sem permissão | — | `ErroDeDominio` | RF-22, ROO-11 |

---

## Pacote `avaliacao` — Igor

| Classe | Sabe | Faz | Invariante | Conhece | Requisitos |
|---|---|---|---|---|---|
| `Questionario` (raiz) | título, instruções, atividade, políticas, janela, perguntas e submissões | adicionar pergunta, verificar elegibilidade, receber resposta e consolidar | elegível é quem está inscrito e tem presença validada; resposta única por participante conforme a política de edição; fora da janela ninguém responde | `AtividadeAvaliavel`, `Pergunta`, `Avaliacao`, `JanelaDeRespostas`, `PoliticaDeEdicao`, `PoliticaDeIdentificacao`, `ResultadoConsolidado`, `ResultadoDeElegibilidade` | RF-24 a RF-28, RN-13, RN-14 |
| `Pergunta` (abstrata) | enunciado e obrigatoriedade | validar a resposta em duas etapas (ausência e formato) | pergunta obrigatória recusa resposta vazia | `RespostaInvalida`, `Resposta` | RF-24, RF-25 |
| `PerguntaTexto` | além do enunciado, nada | julgar o formato de texto livre | — | `Pergunta` | RF-25 |
| `PerguntaEscolhaUnica` | as opções válidas | julgar se a resposta é uma das opções | resposta fora das opções é recusada | `Opcao`, `Pergunta` | RF-25 |
| `PerguntaEscala` | os limites da escala | julgar se o número está na faixa | valor fora da faixa é recusado | `EscalaNumerica`, `Pergunta` | RF-25 |
| `EscalaNumerica` | mínimo e máximo | validar um valor numérico | mínimo menor que máximo | `ValorInvalido` | RF-25 |
| `Opcao` | um rótulo | identificar uma escolha | rótulo não vazio; opções iguais por valor | `ValorInvalido` | RF-25 |
| `Resposta` | pergunta e conteúdo validado | representar uma resposta aceita | só existe se passou pela validação da pergunta | `Pergunta` | RF-25 |
| `RespostaInformada` | pergunta e conteúdo bruto | carregar o que o participante enviou até a validação | — | `Pergunta` | RF-25 |
| `RespostaConsolidavel` | conteúdo e autor apresentável | alimentar o resumo sem expor identidade real | o autor já vem apresentado conforme a política | `PoliticaDeIdentificacao` | RF-28, RN-15 |
| `FormaDeResposta` | tipo, opções, limites da escala e tamanho máximo | dizer à tela **como** a pergunta quer ser exibida, sem que ela adivinhe | a lista de opções é congelada na construção | `TipoDePergunta` | RF-25 |
| `TipoDePergunta` | TEXTO, ESCOLHA_UNICA, ESCALA | **nomear** a forma na fronteira, onde uma classe não atravessa | conjunto fechado; mesmo vocabulário do discriminador da coluna `pergunta.tipo` | — | RF-25 |
| `Avaliacao` | participante, respostas, instante, política vigente e situação | apresentar-se de forma autossuficiente | a política é congelada no envio; as respostas saem imutáveis | `IdUsuario`, `Resposta`, `PoliticaDeIdentificacao`, `SituacaoDaAvaliacao`, `SubmissaoInvalida` | RF-27, RN-14, RN-15 |
| `SituacaoDaAvaliacao` | válida e substituída | nomear o estado da submissão | conjunto fechado | — | RF-27 |
| `SubmissaoReconstituida` | os dados de uma submissão já gravada | transportar do banco para o agregado sem reexecutar regra | é só transporte: reidratar **não** revalida elegibilidade, porque a submissão já foi aceita quando aconteceu; revalidar contra as permissões de hoje faria uma resposta desaparecer do histórico | `IdUsuario`, `SituacaoDaAvaliacao` | RF-26, RF-27, RN-17 |
| `PoliticaDeEdicao` | bloquear nova tentativa ou substituir a anterior | decidir o que fazer com uma segunda submissão | é a regra documentada exigida por RF-27 | `Avaliacao`, `QuestionarioBloqueado` | RF-27 |
| `PoliticaDeIdentificacao` | identificada e anônima | converter a identidade real no texto apresentável | a política anônima recebe o autor e o descarta | `IdUsuario` | RF-28, RN-15 |
| `JanelaDeRespostas` | abertura e fechamento | decidir se um instante está dentro da janela | abertura anterior ao fechamento | `ValorInvalido` | RF-24 |
| `ResultadoDeElegibilidade` | se é elegível e o motivo quando não é | responder à consulta de elegibilidade com explicação | inelegível sempre traz motivo | `MotivoDeInelegibilidade` | RF-26, RN-13 |
| `MotivoDeInelegibilidade` | não inscrito, sem presença validada e demais motivos | nomear a razão da recusa | conjunto fechado | — | RF-26 |
| `ResultadoConsolidado` | títulos, política, total de submissões e resumos | apresentar o relatório em texto | os resumos saem imutáveis; nenhuma identidade real aparece sob política anônima | `ResumoDaPergunta`, `PoliticaDeIdentificacao` | RF-28, RN-15 |
| `ResumoDaPergunta` (abstrata) | a pergunta resumida | acumular respostas e apresentar-se | — | `Pergunta`, `RespostaConsolidavel` | RF-28 |
| `ResumoDeTexto` | os comentários | listar comentários com autor apresentável | — | `ResumoDaPergunta` | RF-28 |
| `ResumoDeEscolhaUnica` | a contagem por opção | apresentar a distribuição | — | `ResumoDaPergunta`, `Opcao` | RF-28 |
| `ResumoDeEscala` | a distribuição e a média | apresentar as quantidades por valor | — | `ResumoDaPergunta` | RF-28 |
| `ParticipanteInelegivel` | o motivo da recusa | sinalizar tentativa de responder sem elegibilidade | carrega sempre um motivo | `MotivoDeInelegibilidade`, `ErroDeDominio` | RF-26, ROO-11 |
| `QuestionarioBloqueado` | uma mensagem em português | sinalizar segunda tentativa bloqueada | — | `ErroDeDominio` | RF-27, ROO-11 |
| `RespostaInvalida` | uma mensagem em português | sinalizar resposta que não passa na validação | — | `ErroDeDominio` | RF-25, ROO-11 |
| `SubmissaoInvalida` | uma mensagem em português | sinalizar submissão malformada | — | `ErroDeDominio` | RF-27, ROO-11 |

---

## Fronteiras entre integrantes

| Fronteira | Quem publica | Quem consome | Forma |
|---|---|---|---|
| Identidade da pessoa | Augusto (`comum.IdUsuario`) | Israell, Rebeca, Igor | objeto de valor |
| Contexto do evento | Augusto (`comum.IdEvento`) | Israell, Rebeca | objeto de valor |
| Permissão por perfil | Augusto (`Usuario.podeExecutar`) | camada de aplicação → `AutorizacaoDeFrequencia` | método |
| Visibilidade pública do evento | Augusto (`Evento.estaVisivelPublicamente`) | camada de aplicação | método |
| Elegibilidade para avaliar | Israell (`AtividadeAvaliavel`) | Igor (`Questionario`) | interface de 4 métodos |
| Inscrição confirmada | Rebeca (`Inscricao.estaConfirmada`) | Israell (agenda), Igor (via adaptador) | método |
| Situação de presença | Rebeca (`HistoricoDeFrequencia.calcularSituacao`) | Igor (via adaptador) | método |
| Política de inscrição | Rebeca (`PoliticaDeInscricao`) | Augusto (`Evento`) | enum polimórfico |
| Limite de vagas | Rebeca (`ControleDeVagas`) | Israell (`Atividade`) | objeto de valor |
| Critério de presença | Rebeca (`CriterioDePresenca`) | Israell (`Atividade`) | enum polimórfico |

**Regra de acoplamento verificada por `grep`:**

| Pacote | Importa de |
|---|---|
| `usuario` | só `comum` |
| `evento` | `comum` e `inscricao.PoliticaDeInscricao` |
| `programacao` | `comum`, `inscricao.ControleDeVagas` e `frequencia.CriterioDePresenca` |
| `inscricao` | só `comum` |
| `frequencia` | só `comum` |
| `avaliacao` | `comum` e `programacao.AtividadeAvaliavel` |

São **quatro** travessias entre pacotes de donos diferentes, e todas apontam para enum,
objeto de valor ou interface: **nenhum pacote alcança a raiz de agregado de outro**. `Evento`
conhece a política de inscrição (RF-13), não a `Inscricao`; `Atividade` conhece o limite de
vagas (RF-13, RF-14) e o critério de presença (RF-19), não quem reservou nem quem esteve
presente. A seção 5 do `000` nomeia as quatro uma a uma, e a etapa 11 do `verificar.ps1`
confere que o código tem exatamente essas.

---

## O que este mapa não cobre

Nenhuma classe daqui pertence à camada de aplicação, a adaptador, à API ou à persistência —
e isso é recorte, não ausência. **Essas camadas existem:** onze casos de uso em `aplicacao`,
oito adaptadores JDBC em `infraestrutura`, 35 rotas em `api` e os dois clientes. O mapa delas
é o `009 - Diagrama Arquitetural`, e as rotas estão em `010 - API - Endpoints.md`.

O recorte é o que dá utilidade a este documento: ele responde *"de quem é esta regra, e qual
invariante ela protege"*, e regra de negócio só vive no `dominio`.
