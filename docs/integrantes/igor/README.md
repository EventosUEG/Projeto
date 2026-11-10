# Igor — Avaliação

Dossiê da parte do Igor no projeto `plataforma-eventos`. Tudo aqui aponta para código e
teste que existem hoje na pasta-alvo; nada é promessa.

> **Origem deste dossiê.** O subdomínio de Avaliação nasceu isolado em
> `D:\UEG\01 - SI\2P\POOII\projetoAlvo`, com 78 testes próprios, e foi integrado ao módulo
> compartilhado. Os documentos 01 a 06 vieram de lá e foram **atualizados** para o estado
> integrado — não apenas copiados. O que mudou está na seção
> [O que mudou na integração](#o-que-mudou-na-integração). O projeto de origem continua
> intacto e serve de histórico.

---

## O que é meu

| Parte | Caminho | Decisão |
|---|---|---|
| domínio `avaliacao` | `dominio/src/main/java/br/ueg/eventos/dominio/avaliacao/` | divisão de 01/09 |
| interface desktop | `desktop/src/main/java/br/ueg/eventos/desktop/` | **E-05** |
| gestão no site | `site/src/main/resources/static/gestao.js` | **E-21** |

**No domínio**, sou responsável por coletar e consolidar feedback sobre uma atividade: montagem
do questionário, tipos de pergunta, elegibilidade, resposta única e consolidação dos resultados.
Não cadastro usuários, não defino a programação, não confirmo inscrição e não registro presença.

**Nas interfaces**, sou responsável pelas duas telas de **quem administra** — o desktop Swing e as
quatro abas de gestão do site. As duas chamam as mesmas rotas; separá-las por pessoa criaria duas
versões da mesma tela com donos diferentes. O lado do participante no site (`app.js`) é do
Israell.

> **O que essa segunda responsabilidade significa, e não é pequena.** As abas atravessam os
> quatro subdomínios: a de Frequência é minha **como tela**, mas RF-20, RF-22 e RF-23 continuam
> sendo da Rebeca **como regra**. Na apresentação, o item 10.1.5 exige explicar as decisões do
> código *"inclusive trechos produzidos com apoio de IA"* — e as que eu preciso saber defender
> são três:
>
> 1. a aba de gestão aparece por `permissoes.GERENCIAR_EVENTO`, que vem da sessão, e **não** por
>    uma lista de perfis escrita em JavaScript — que seria uma segunda cópia de
>    `Usuario.podeExecutar`, livre para divergir dela. `GestaoNoSiteTest` proíbe essa lista;
> 2. a programação do organizador usa `GET /api/meus-eventos/{id}/atividades`, e não a rota
>    pública — que recusa rascunho, e por isso devolvia **404 sobre o próprio evento**;
> 3. os dois links de CSV são `<a href>` comuns, e não `fetch`: a API já manda
>    `Content-Disposition`, então o navegador nomeia o arquivo sozinho. Reconstruir isso em
>    JavaScript seria uma segunda verdade sobre o nome do arquivo.

## Requisitos sob minha responsabilidade direta

| RF | Obrigação | Situação no domínio |
|---|---|---|
| RF-24 | Criar questionários configuráveis para atividades ou apresentações | **coberto** |
| RF-25 | Suportar ao menos resposta textual, escolha única e escala numérica | **coberto** |
| RF-26 | Restringir a avaliação a participante inscrito e com presença validada | **coberto** |
| RF-27 | Evitar múltiplas respostas do mesmo participante ao mesmo questionário | **coberto** |
| RF-28 | Consolidar resultados das avaliações | **coberto** |

Os cinco estão cobertos no domínio. O que falta para o subdomínio funcionar de ponta a
ponta — persistência, API e a implementação de produção de `AtividadeAvaliavel` — pertence
à camada de aplicação, como nos demais integrantes.

## Como rodar a minha parte

```bash
cd "D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe"
mvn -pl dominio "-Dtest=br.ueg.eventos.dominio.avaliacao.*Test" test
```

Resultado esperado: `BUILD SUCCESS` com **83 testes, 0 falhas, 0 erros**.

Para o projeto inteiro:

```bash
mvn verify
```

Resultado esperado: `BUILD SUCCESS` com **606 testes, 0 falhas, 0 erros**.

## Mapa das classes

### Raiz e perguntas

| Tipo | Papel |
|---|---|
| `Questionario` | raiz do agregado; verifica elegibilidade, recebe resposta e consolida |
| `Pergunta` (abstrata) | valida em duas etapas: ausência e formato |
| `PerguntaTexto`, `PerguntaEscolhaUnica`, `PerguntaEscala` | os três tipos exigidos por RF-25 |
| `EscalaNumerica`, `Opcao` | parâmetros dos tipos, como objetos de valor |

### Submissão

| Tipo | Papel |
|---|---|
| `Avaliacao` | a submissão: participante, respostas, instante, política congelada e situação |
| `Resposta`, `RespostaInformada`, `RespostaConsolidavel` | o conteúdo antes, durante e depois da validação |
| `SituacaoDaAvaliacao` | `VALIDA` ou `SUBSTITUIDA` |
| `JanelaDeRespostas` | período em que o questionário aceita resposta |

### Políticas

| Tipo | Papel |
|---|---|
| `PoliticaDeEdicao` | bloqueia nova tentativa ou substitui a anterior (RF-27) |
| `PoliticaDeIdentificacao` | identificada ou anônima (RF-28, RN-15) |

### Elegibilidade e consolidação

| Tipo | Papel |
|---|---|
| `ResultadoDeElegibilidade`, `MotivoDeInelegibilidade` | respondem **e explicam** a recusa |
| `ResultadoConsolidado` | o relatório do organizador |
| `ResumoDaPergunta` + `ResumoDeTexto`, `ResumoDeEscolhaUnica`, `ResumoDeEscala` | um resumo por tipo de pergunta |

### Erros de domínio

`ParticipanteInelegivel`, `QuestionarioBloqueado`, `RespostaInvalida`, `SubmissaoInvalida`.

## Fronteiras

**O que eu consumo:** quatro tipos. Três de `comum` — `IdUsuario`, `ErroDeDominio` e
`ValorInvalido` — e **um** de outro integrante: `programacao.AtividadeAvaliavel`, publicado
pelo Israell.

```bash
grep -rh "import br.ueg.eventos.dominio" \
  dominio/src/main/java/br/ueg/eventos/dominio/avaliacao/ | sort -u
```

Este é o **único** pacote que depende do domínio do Israell, e depende de exatamente uma
interface de quatro métodos. Não conheço `Atividade`, `Inscricao` nem `HistoricoDeFrequencia`.

> Existem outras três travessias entre pacotes no domínio — `Evento` e `Atividade` importam
> tipos da Rebeca, por RF-13 e RF-19. As quatro estão nomeadas na seção 5 do `000`. A minha é
> a única que atravessa por **interface**, e não por enum ou objeto de valor.

**O que eu publico:** `Questionario.verificarElegibilidade`, `Questionario.responder`,
`Questionario.consolidar` e a projeção imutável `ResultadoConsolidado`.

**O que eu deliberadamente não faço:** não decido quem está inscrito nem quem tem
presença. Consulto os vereditos pela interface e não sei como foram produzidos.

## O que mudou na integração

| Antes, no alvo isolado | Depois, no módulo compartilhado | Por quê |
|---|---|---|
| `avaliacao.IdParticipante` (texto próprio) | `comum.IdUsuario` (UUID compartilhado) | eliminar identificador duplicado |
| `avaliacao.AtividadeAvaliavel` (interface local, 3 métodos) | `programacao.AtividadeAvaliavel` (4 métodos, publicada por Israell) | o contrato passa a ser publicado por quem é dono da atividade |
| `PoliticaDeIdentificacao.IDENTIFICADA` devolvia o texto do identificador | devolve o UUID em texto | `IdUsuario` não guarda texto; o nome legível é resolvido na camada de aplicação |
| 78 testes | **83 testes** | 3 testes do `IdParticipante` removidos, 2 de identidade acrescentados, 6 de contrato acrescentados |
| `DemonstracaoAvaliacao` executável e status `demonstrado` | classe **descartada**; nenhum status `demonstrado` | decisão da equipe em 10/09/2026: a demonstração será refeita em conjunto, sobre os cenários integrados CA-01 a CA-07 |

A contagem 78 → 83 está explicada item a item na tabela acima. Nenhum comportamento foi
perdido: as três remoções são de testes cujo objeto — o tipo `IdParticipante` — deixou de
existir.

## Estrutura de arquivos

```
dominio/src/main/java/br/ueg/eventos/dominio/avaliacao/
├── Questionario.java                    (raiz)
├── Pergunta.java  PerguntaTexto.java  PerguntaEscolhaUnica.java  PerguntaEscala.java
├── EscalaNumerica.java  Opcao.java
├── Avaliacao.java  Resposta.java  RespostaInformada.java  RespostaConsolidavel.java
├── SituacaoDaAvaliacao.java  JanelaDeRespostas.java
├── PoliticaDeEdicao.java  PoliticaDeIdentificacao.java
├── ResultadoDeElegibilidade.java  MotivoDeInelegibilidade.java
├── ResultadoConsolidado.java  ResumoDaPergunta.java
├── ResumoDeTexto.java  ResumoDeEscolhaUnica.java  ResumoDeEscala.java
└── ParticipanteInelegivel.java  QuestionarioBloqueado.java
    RespostaInvalida.java  SubmissaoInvalida.java          (26 classes)

dominio/src/test/java/br/ueg/eventos/dominio/avaliacao/
├── QuestionarioConfiguracaoTest.java     (7 testes)
├── PerguntaTest.java                     (14 testes, aninhados por tipo)
├── QuestionarioElegibilidadeTest.java    (9 testes)
├── QuestionarioSubmissaoTest.java        (8 testes)
├── AvaliacaoTest.java                    (12 testes)
├── ConsolidacaoTest.java                 (12 testes)
├── ObjetosDeValorTest.java               (15 testes, aninhados por valor)
├── ContratoAtividadeAvaliavelTest.java   (6 testes)
├── AtividadeFake.java                    (dublê de unidade)
├── AtividadeIntegrada.java               (adaptador com os domínios reais)
└── Cenario.java                                            (83 testes)
```

## Documentos deste dossiê

| Arquivo | Conteúdo |
|---|---|
| `01-recorte-de-requisitos.md` | os requisitos que me cabem e como eu os li |
| `02-modelagem-e-decisoes.md` | por que cada responsabilidade ficou onde ficou |
| `03-diagrama-avaliacao.puml` | diagrama de classes do meu pacote |
| `04-padroes-e-refatoracoes.md` | padrões e refatorações, com efeito observável |
| `05-rastreabilidade.md` | requisito → critério de POO → classe → teste → status |
| `06-roteiro-de-estudo.md` | ordem de leitura, perguntas e exercícios |

O mapa individual no padrão numerado da equipe está na raiz:
`004 - Mapa de Responsabilidades - Igor - Avaliacao.md`.
