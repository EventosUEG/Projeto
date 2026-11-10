# 05 — Matriz de rastreabilidade: atividade, programação e agenda

Exigida pelo item 11.3: relaciona cada requisito ao critério de POO que ele evidencia, à
classe que o implementa e ao teste que o demonstra.

Esta matriz cobre **apenas a parte do Israell**. As linhas devem ser consolidadas em
`docs/rastreabilidade.md` na fase de integração.

**Status:** `pendente` · `implementado` · `testado` · `demonstrado`

`demonstrado` está reservado para os cenários integrados CA-01 a CA-07, que pertencem à
fase de aplicação.

---

## Requisitos funcionais

| RF | Requisito | Prio | ROO | Classe / método | Teste | Status |
|---|---|---|---|---|---|---|
| RF-05 | Cadastrar atividades de diferentes tipos, sem categoria fixa | M | ROO-03, ROO-09 | `TipoDeAtividade`, `Atividade` (construtor) | `tipoConfiguradoNaoDependeDeEnumFechado`, `tipoSemNomeEhRecusado` | demonstrável |
| RF-06 | Organizar por trilha, categoria ou espaço | M | ROO-03, ROO-01 | `Trilha`, `Categoria`, `Local`, `Atividade.categoria()` | `classificacoesNormalizamOEspacoEmBranco`, `categoriaEhClassificacaoOpcional`, `combinaDataTipoECategoria` | demonstrável |
| RF-07 | Horários e locais com detecção de conflito | M | ROO-03, ROO-02 | `HorarioDaAtividade.sobrepoe`, `Atividade.conflitaCom`, `Programacao.adicionar` | `horariosSobrepostosSaoDetectados`, `horariosEncostadosNaoSaoSobrepostos`, `mesmoLocalComHorariosSobrepostosConflita`, `mesmoLocalComHorarioSobrepostoEhBloqueado` | demonstrável |
| RF-08 | Vincular pessoas com papéis configurados | M | ROO-03, ROO-02 | `VinculoDePessoa`, `PapelNaAtividade`, `Atividade.vincular` | `pessoasSaoVinculadasPelosPapeisConfigurados`, `vinculoRepetidoDaMesmaPessoaNoMesmoPapelEhRecusado` | demonstrável |
| RF-09 | Consultar com ao menos três filtros combináveis | M | ROO-05, ROO-09 | `FiltroDeProgramacao`, `Programacao.consultar` | `combinaDataTrilhaETipo`, `combinaDataTipoECategoria`, `combinacaoSemResultadoDevolveListaVazia`, `filtroSemCriterioDevolveTudoEmOrdemCronologica` | demonstrável |
| RF-11 | Programação e pessoas em destaque no backend público | M | ROO-07 | `Programacao.consultar` fornece a projeção | `filtroSemCriterioDevolveTudoEmOrdemCronologica` | implementado (parcial) |
| RF-16 | Participante seleciona atividades de interesse | M | ROO-02 | `AgendaPessoal.adicionar` | `atividadeSelecionadaDuasVezesNaoDuplicaAgenda`, `selecaoSemConflitoNaoGeraAlerta` | demonstrável |
| RF-17 | Agenda em ordem cronológica | M | ROO-02, ROO-04 | `AgendaPessoal.itens` | `itensSaoCronologicosESomenteLeitura` | demonstrável |
| RF-18 | Alertar ou impedir atividades conflitantes | M | ROO-05, ROO-10 | `PoliticaDeConflito`, `ConflitoDeHorario` | `conflitoEhRecusadoESemAlterarAgenda`, `politicaDeAlertaMantemAAtividadeEDevolveOsConflitos` | demonstrável |

### O que falta em RF-11

O filtro e a ordenação existem e estão testados. Falta o recorte "somente atividade de
evento publicado", que exige consultar o `Evento` do Augusto — uma composição de caso de
uso, não uma regra de domínio. Entra como `ConsultarProgramacaoPublica` na fase de
aplicação.

---

## Regras de negócio

| RN | Regra | Classe / método | Teste | Status |
|---|---|---|---|---|
| RN-02 | pessoa sem fotografia continua válida | `VinculoDePessoa` (sem campo de fotografia) | `pessoasSaoVinculadasPelosPapeisConfigurados` | testado |
| RN-03 | evento pode ter atividades simultâneas | `Programacao.noMesmoLocal` restringe as candidatas ao local | `locaisDiferentesPodemOcorrerAoMesmoTempo`, `locaisDiferentesNoMesmoHorarioSaoAceitos` | testado |
| RN-07 | conflito segue uma única política documentada | `PoliticaDeConflito`, usada por `Programacao` e `AgendaPessoal` | `politicaDeAlertaAceitaEDevolveOsConflitosDetectados` | testado |
| RN-08 | agenda deriva somente de escolhas e inscrições válidas | `AgendaPessoal` recebe a atividade por parâmetro; não consulta repositório | `selecaoSemConflitoNaoGeraAlerta` | testado |
| RN-20 | horários respeitam o fuso do evento | `HorarioDaAtividade` (construtor compacto), `fuso()` | `horarioComZonasDiferentesEhRecusado` | testado |

---

## Requisitos não funcionais atendidos no domínio

| RNF | Exigência | Como é atendido | Evidência |
|---|---|---|---|
| RNF-12 | regras centrais com testes independentes da interface | os 30 testes rodam sem banco, sem HTTP e sem tela | `mvn -pl dominio -Dtest=AtividadeTest,ProgramacaoTest,AgendaPessoalTest test` |
| — | independência do relógio da máquina | nenhuma classe chama `now()`; todo instante chega por parâmetro | `Cenario` usa datas fixas de 2026-09-10 |
| — | coleções não escapam mutáveis | `unmodifiableList` e `Stream.toList()` | `vinculosSaoDevolvidosSomenteParaLeitura`, `consultaDevolveListaSomenteLeitura`, `itensSaoCronologicosESomenteLeitura` |

---

## Critérios de orientação a objetos

| ROO | Critério | Onde a evidência está |
|---|---|---|
| ROO-01 | Modelo de domínio — vocabulário do requisito, sem recipientes de dados | `Atividade` descreve a atividade; vagas, presença e QR foram para o dono certo |
| ROO-02 | Encapsulamento — invariantes protegidas, sem setters indiscriminados | sem setter; coleções saem imutáveis; validação antes da mutação |
| ROO-03 | Objetos de valor — imutabilidade com validação junto do conceito | `TipoDeAtividade`, `Trilha`, `Categoria`, `Local`, `HorarioDaAtividade`, `VinculoDePessoa` |
| ROO-04 | Composição e colaboração — `Atividade` compõe seis objetos de valor e os vínculos | `itens()` e `consultar()` ordenam a cada chamada, sem campo de cache |
| ROO-05 | Polimorfismo — ponto real de variação, sem cadeia de `if`/`switch` por tipo | `PoliticaDeConflito` com método abstrato por constante |
| ROO-07 | Interfaces — contrato pequeno em fronteira externa | `AtividadeAvaliavel`, quatro métodos |
| ROO-08 | SOLID — coesão, inversão de dependência e extensibilidade | cinco imports, todos de `comum` |
| ROO-09 | Arquitetura hexagonal — domínio independente de interface, framework e persistência | tipo novo de atividade e critério novo de filtro não alteram assinaturas |
| ROO-10 | Padrões de projeto — aplicados e justificados por efeito no código | `04-padroes-e-refatoracoes.md`, Parte I |
| ROO-11 | Erros do domínio — falhas e estados inválidos explícitos | `ConflitoDeHorario` cita os dois títulos em conflito — `conflitoDeHorarioEhErroDeDominioComMensagemEmPortugues` |
| ROO-12 | Testes e refatoração — comportamento testado sem interface | `04-padroes-e-refatoracoes.md`, Parte II |

---

## Contagem verificável

| Suíte | Testes |
|---|---|
| `AtividadeTest` | 23 |
| `ProgramacaoTest` | 10 |
| `AgendaPessoalTest` | 6 |
| **Total da parte do Israell** | **30** |

Reactor completo em 10/09/2026: `mvn verify` → `BUILD SUCCESS`, 523 testes, 0 falhas,
0 erros.

---

## Contrato publicado e quem o consome

| Contrato | Consumidor | Onde é exercitado hoje |
|---|---|---|
| `AtividadeAvaliavel` | `avaliacao.Questionario` (Igor) | `avaliacao.ContratoAtividadeAvaliavelTest` (6 testes), com `AtividadeIntegrada` compondo `Atividade`, `Inscricao` e `HistoricoDeFrequencia` reais |

`Atividade` **não** implementa esse contrato: ela não sabe quem está inscrito nem quem
tem presença validada. Quem implementa é o adaptador, e na fase de aplicação ele passa a
ser código de produção.

> **Vocabulário de situação, alinhado em 14/09/2026.** Esta matriz usava `testado`,
> `testado (parcial)` e `implementado` — palavras da fase em que o projeto era só domínio, e o
> último desses três nem é definido pela matriz consolidada. Desde a integração, os três estados
> que valem são os de `docs/rastreabilidade.md`: **testado** (há teste automatizado),
> **integrado** (passa por caso de uso, porta e banco reais) e **demonstrável** (executável ponta
> a ponta). Uma linha demonstrável implica as outras duas.
>
> As linhas abaixo passaram a **demonstrável**, que é o que elas são desde a integração e o que a
> matriz consolidada já dizia. A mesma defasagem já havia sido corrigida nos **dossiês**; as **matrizes** ficaram para trás.

