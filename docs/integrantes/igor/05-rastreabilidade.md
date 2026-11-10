# 05 — Matriz de rastreabilidade do subdomínio de Avaliação

Exigida pelo item 11.3: relaciona cada requisito ao critério de POO que ele evidencia, à
classe que o implementa e ao teste que o demonstra.

Esta matriz cobre **apenas a parte do Igor**. As linhas correspondentes devem ser
copiadas para `plataforma-eventos/docs/rastreabilidade.md` quando o código for integrado.

**Status:** `testado` · `integrado` · `demonstrável` — o mesmo vocabulário que
`docs/rastreabilidade.md` define. Uma linha **demonstrável** implica as outras duas.

RF-24 a RF-28 estão em **demonstrável** desde a integração: o percurso inteiro roda por HTTP
real, e as duas interfaces de administração — desktop e a aba *Avaliação* do site — montam o
questionário e consultam o consolidado.

> **Esta nota já disse o contrário, e por bastante tempo.** Ela afirmava que *"todas as linhas
> abaixo estão em testado"* e que *"nenhuma usa `demonstrado`"*, enquanto cinco linhas da tabela
> diziam `demonstrado`. O `000` repetia a mesma afirmação falsa. Corrigido em 14/09: o status é
> `demonstrável`, que é a palavra da matriz consolidada e o que essas linhas de fato são.
>
> A origem da confusão: no alvo isolado as linhas eram `demonstrado` porque a classe executável
> `DemonstracaoAvaliacao` rodava o cenário. Ela foi descartada por decisão da equipe — ver a nota
> no `01` —, mas as linhas nunca voltaram para `testado` como o texto dizia.

---

## Requisitos funcionais

| RF | Requisito | Prio | ROO | Classe / método | Teste | Status |
|---|---|---|---|---|---|---|
| RF-24 | Criar questionários configuráveis | M | ROO-01, ROO-02 | `Questionario` (construtor, `adicionarPergunta`) | `QuestionarioConfiguracaoTest` (7 testes) | demonstrável |
| RF-25 | Texto, escolha única e escala numérica | M | ROO-05, ROO-06 | `Pergunta` + `PerguntaTexto`, `PerguntaEscolhaUnica`, `PerguntaEscala`; `formaDeResposta()` e `FormaDeResposta` fazem cada tipo dizer **como quer ser exibido** (E-24) | `PerguntaTest` (18 testes), `ApiTest.questionarioPublicaAFormaDeCadaPergunta`, `RecursosEstaticosTest.cadaTipoDePerguntaTemOSeuControle` | demonstrável |
| RF-26 | Restringir a inscrito com presença validada, apresentando o motivo | M | ROO-11, ROO-07 | `Questionario.verificarElegibilidade`, `ResultadoDeElegibilidade`, `MotivoDeInelegibilidade` | `QuestionarioElegibilidadeTest` (9 testes) | demonstrável |
| RF-27 | Evitar múltiplas respostas ao mesmo questionário | M | ROO-05, ROO-10 | `PoliticaDeEdicao`, `Questionario.submissaoValidaDe` | `QuestionarioSubmissaoTest` (8 testes) | demonstrável |
| RF-28 | Consolidar resultados | M | ROO-05, ROO-04 | `Questionario.consolidar`, `ResumoDaPergunta` e as 3 especializações | `ConsolidacaoTest` (12 testes) | demonstrável |

## Regras de negócio

| RN | Regra | Onde é garantida | Teste |
|---|---|---|---|
| RN-13 | Só inscrito com presença validada avalia | `Questionario.verificarElegibilidade` | `naoInscritoEhRecusado`, `inscritoSemPresencaEhRecusado` |
| RN-14 | No máximo uma resposta válida por questionário | `Questionario.submissaoValidaDe` + `PoliticaDeEdicao` | `segundaTentativaBloqueada`, `segundaTentativaSubstitui` |
| RN-15 | Política de identificação informada antes do envio | `Questionario` (construtor exige), `Avaliacao.politicaVigente` | `anonimaEscondeOAutor`, `anonimaNaoVazaIdentidadeEmLugarNenhum` |
| RN-17 | Mudanças não alteram silenciosamente registros consolidados | `Questionario.adicionarPergunta`, `SituacaoDaAvaliacao.SUBSTITUIDA` | `bloqueiaAlteracaoAposPrimeiraSubmissao`, `substituidaPermaneceNoHistorico` |

## Requisitos não funcionais

| RNF | Exigência | Evidência |
|---|---|---|
| RNF-01 | Domínio separado de interface e persistência | `pom.xml` com `maven-enforcer-plugin` recusando dependência de compile/runtime |
| RNF-07 | Mensagens compreensíveis, sem corromper dados | `RespostaInvalida` cita pergunta, causa e formato esperado; `recusaValorForaDaEscala` verifica |
| RNF-08 | Dados de avaliação seguem a política declarada | `RespostaConsolidavel` carrega o autor já anonimizado; `anonimaNaoVazaIdentidadeEmLugarNenhum` |
| RNF-12 | Testes independentes da interface | 83 testes; `AtividadeFake` substitui a Atividade real nos testes de unidade, e `AtividadeIntegrada` a compõe de verdade no teste de contrato |
| RNF-13 | Nomes expressivos, dependências justificáveis | Uma dependência externa: `AtividadeAvaliavel`, com 3 métodos |

## Cenário ponta a ponta

| Cenário | Demonstração esperada | Onde | Status |
|---|---|---|---|
| CA-06 | Inscrito e presente responde; inelegível é impedido | `QuestionarioElegibilidadeTest` (9 testes) e `ContratoAtividadeAvaliavelTest` (6 testes) | testado |

---

## Critérios de POO (item 8.4)

Todos os doze, com a evidência apontável que o item exige. Os marcados com ★ são os que
este subdomínio evidencia com mais força.

| ROO | Aspecto | Evidência neste subdomínio |
|---|---|---|
| ROO-01 | Modelo de domínio | Vocabulário idêntico ao dos requisitos: `Questionario`, `Pergunta`, `Avaliacao`, `Resposta`, `SituacaoDaAvaliacao.VALIDA`. Nenhuma classe é recipiente de dados — todas têm comportamento. |
| ROO-02 | Encapsulamento | Construtores de `Avaliacao` e `Resposta` com visibilidade de pacote; `perguntas()` devolve `unmodifiableList`; `respostas()` é `List.copyOf`; nenhum setter público. Testes `listaDePerguntasEhSomenteLeitura`, `respostasSaoImutaveis`. |
| ROO-03 ★ | Objetos de valor | `JanelaDeRespostas`, `EscalaNumerica`, `Opcao`, `IdUsuario`, `RespostaConsolidavel` — imutáveis, validados na construção. E `Pergunta` **não** é VO, com justificativa (D-A10). |
| ROO-04 | Composição e colaboração | `Questionario` compõe `Pergunta` e `Avaliacao`; `Avaliacao` compõe `Resposta`. Colaboração em vez de herança: a `Resposta` pergunta à `Pergunta` se serve. |
| ROO-05 ★ | Polimorfismo | Três pontos reais: `Pergunta.validarConteudo`, `Pergunta.consolidar` e os dois enums-estratégia. `Questionario.consolidar()` não tem um `if` sobre tipo. Teste `cadaTipoProduzOSeuResumo`. |
| ROO-06 | Herança | Usada onde há relação conceitual substituível: `PerguntaTexto` **é uma** `Pergunta`. Não usada onde composição serve melhor — `Questionario` não herda de nada. |
| ROO-07 ★ | Interfaces | `AtividadeAvaliavel`: contrato de 3 métodos, na fronteira com o subdomínio do Israell, definido pela necessidade do cliente (ISP). |
| ROO-08 | SOLID | **S**: cada classe tem uma razão para mudar (ver a tabela de responsabilidades em 02). **O**: novo tipo de pergunta não altera código existente. **D**: `Questionario` depende da interface, não da `Atividade`. Refatoração motivada por SOLID: as três responsabilidades movidas da `Avaliacao`. |
| ROO-09 | Arquitetura hexagonal | Domínio puro, verificado pelo build: o `maven-enforcer-plugin` falha se alguém adicionar dependência de compile ou runtime. |
| ROO-10 ★ | Padrões de projeto | Três, justificados em [04](04-padroes-e-refatoracoes.md): Template Method, Strategy, Factory Method. Mínimo exigido: dois. |
| ROO-11 ★ | Erros do domínio | `ErroDeDominio` como raiz; 5 exceções específicas; `MotivoDeInelegibilidade` com 4 explicações em português; `OptionalDouble` para média inexistente em vez de zero enganoso. |
| ROO-12 | Testes e refatoração | 83 testes de comportamento; três refatorações com antes/depois em [04](04-padroes-e-refatoracoes.md). Mínimo exigido: duas. |

---

## Contagem de testes por arquivo

Números conferidos na execução de `mvn clean verify`.

| Arquivo | Testes | Cobre |
|---|---|---|
| `ObjetosDeValorTest` | 15 | ROO-03: as quatro classes de valor |
| `PerguntaTest` | 18 | RF-25, Template Method |
| `QuestionarioConfiguracaoTest` | 7 | RF-24, RN-17 |
| `QuestionarioElegibilidadeTest` | 9 | RF-26, RN-13, CA-06 |
| `QuestionarioSubmissaoTest` | 8 | RF-27, RN-14 |
| `AvaliacaoTest` | 12 | RN-15, composição, imutabilidade |
| `ConsolidacaoTest` | 12 | RF-28, RNF-08 |
| **Total** | **78** | |

> Os testes escritos no corpo da classe externa (`ObjetosDeValorTest.janelaDoCenarioEhCoerente`
> e `PerguntaTest.recusaEnunciadoVazio`) são executados normalmente, mas o Surefire os
> arquiva no relatório XML da última classe aninhada. Se você contar pelo console e achar
> que faltam dois, é isso — não há teste sendo pulado. Verificável com:
> `grep -o 'testcase name="[^"]*"' target/surefire-reports/*.xml | wc -l`

---

## O que falta para a integração

| Pendência | De quem depende | Bloqueia |
|---|---|---|
| `Atividade implements AtividadeAvaliavel` | Israell | Substituir `AtividadeFake` pela atividade real |
| Vínculo `Atividade → Questionario` (0..1) | Israell | RF-24 na interface do organizador |
| Persistência do questionário e das submissões | adaptador (D-03) | RF-25 "persistido corretamente" |
| Tela de resposta e tela de resultado | adaptadores (D-01, D-02) | CA-06 ponta a ponta na entrega final |
| Fuso do evento | Augusto (`Evento`) | RN-20 |
| Presença PARCIAL habilita avaliar? | decisão da equipe | Nada — a decisão vive do lado do Israell |
