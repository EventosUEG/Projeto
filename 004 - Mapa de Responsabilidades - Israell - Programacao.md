# 004 — Mapa de Responsabilidades: domínio de Programação (Israell)

Complemento ao documento `002 - Mapa de Responsabilidades`. Substitui o bloco
"Atividade" do diagrama 003 original da equipe, que acumulava vagas, presença e QR Code.

**Escopo do subdomínio:** o que acontece dentro do evento — atividades de tipo
configurável, classificações, horários, locais, pessoas vinculadas, consulta da
programação e agenda pessoal do participante.

**Requisitos cobertos:** RF-05, RF-06, RF-07, RF-08, RF-09, RF-11 (parcial), RF-16,
RF-17, RF-18.
**Regras de negócio:** RN-02, RN-03, RN-07, RN-08, RN-20.
**Pacote:** `br.ueg.eventos.dominio.programacao`.

---

## ATIVIDADE (raiz de agregado)

### O que a classe sabe?

- O seu identificador e o identificador do evento a que pertence;
- O seu título;
- O seu tipo, como objeto de valor configurável;
- O seu horário, como intervalo com fuso único;
- O seu local;
- A sua trilha (obrigatória) e a sua categoria (opcional);
- As pessoas vinculadas a ela e o papel de cada uma.

### O que a classe faz?

- Nasce válida ou não nasce: o construtor recusa identificador, evento, título, tipo,
  horário, local ou trilha ausentes.
- Vincula uma pessoa a um papel, recusando o mesmo vínculo repetido.
- Devolve os vínculos **somente para leitura**.
- Informa a categoria como `Optional`, obrigando quem consome a tratar a ausência.
- Decide se conflita com outra atividade: conflita quando ocupam **o mesmo local** com
  horários sobrepostos.

### Invariante protegida

Nenhum campo obrigatório é nulo; o título não é vazio; a coleção de vínculos nunca escapa
mutável.

### Quem ela conhece?

`IdAtividade`, `IdEvento` (do comum), `TipoDeAtividade`, `HorarioDaAtividade`, `Local`,
`Trilha`, `Categoria` e `VinculoDePessoa`. Não conhece inscrição, frequência nem
avaliação.

---

## TIPO DE ATIVIDADE, TRILHA, CATEGORIA e LOCAL (objetos de valor)

### O que sabem?

Cada um sabe um nome, já validado e normalizado.

### O que fazem?

- `TipoDeAtividade` permite que a equipe crie um tipo novo — "Mostra de Software" — sem
  escrever classe nem recompilar. RF-05 proíbe categoria acadêmica fixa, e um `enum`
  fecharia a lista.
- `Trilha` e `Categoria` classificam a atividade para agrupamento e filtro. A trilha é
  obrigatória; a categoria é opcional, conforme a decisão registrada no documento 01 do
  dossiê.
- `Local` identifica o espaço e é a base da detecção de conflito de ocupação.

### Invariante protegida

Nome não vazio, com espaços das pontas removidos.

### Troca aceita e declarada

Tipo configurável por texto perde a proteção do `enum` contra erro de digitação:
`new TipoDeAtividade("Oficna")` é válido. O requisito pede extensibilidade sem
recompilação, e a validação de um catálogo de tipos permitidos, se a equipe quiser uma,
é assunto da camada de aplicação.

---

## HORARIO DA ATIVIDADE (objeto de valor)

### O que sabe?

Início e fim, ambos `ZonedDateTime`.

### O que faz?

Detecta sobreposição com outro horário e informa o fuso.

A comparação de sobreposição é **estrita** nas duas pontas: uma atividade das 10h às 11h
e outra das 11h às 12h **não** se sobrepõem. Sem isso, seria impossível emendar duas
atividades na mesma sala.

### Invariante protegida

Não nulos, **mesmo fuso** nas duas pontas e fim estritamente posterior ao início — uma
atividade de duração zero não faz sentido, porque ninguém participa dela.

---

## VINCULO DE PESSOA e PAPEL NA ATIVIDADE

### O que sabem?

O vínculo sabe o identificador da pessoa e o papel que ela exerce. O papel é um dos três:
palestrante, apresentador ou responsável.

### Invariante protegida

Pessoa e papel não nulos. **Não existe campo de fotografia** — é assim que RN-02 é
atendida: uma pessoa sem foto não tem como ser bloqueada, porque a foto não é um dado
deste domínio.

---

## POLITICA DE CONFLITO

### O que sabe?

As duas reações possíveis a um conflito: bloquear ou alertar.

### O que faz?

Detecta os conflitos por **sobreposição de horário** entre a atividade nova e as
candidatas que o chamador informou, e então:

- `BLOQUEAR` lança `ConflitoDeHorario` e nada é incluído;
- `ALERTAR` inclui e **devolve a lista de conflitos detectados**, para que quem chama
  tenha o que exibir.

### Invariante protegida — a política única de RN-07

Este é o **único** ponto da plataforma que decide o que fazer com um conflito. O critério
é sempre o mesmo; o que muda é quem concorre, e essa escolha pertence a quem tem o
contexto:

| Quem chama | Candidatas informadas | Recurso disputado |
|---|---|---|
| `Programacao` | atividades **do mesmo local** | o espaço |
| `AgendaPessoal` | **todos os itens** do participante | a própria pessoa |

`ALERTAR` não é um ramo vazio: um ramo vazio seria a ausência de comportamento, e não
haveria o que testar nem o que mostrar ao usuário.

---

## PROGRAMACAO

### O que sabe?

A grade de atividades do evento e a política de conflito vigente.

### O que faz?

- Adiciona uma atividade aplicando a política sobre as atividades do mesmo local. Locais
  diferentes no mesmo horário são aceitos, como RN-03 exige.
- Consulta por filtro, devolvendo lista **ordenada pelo início e imutável**.

### Quem ela conhece?

`Atividade`, `PoliticaDeConflito` e `FiltroDeProgramacao`.

---

## FILTRO DE PROGRAMACAO (objeto de valor)

### O que sabe?

Data, trilha, tipo, local e categoria — cinco critérios, onde RF-09 exige ao menos três.

### O que faz?

Aceita ou recusa uma atividade compondo predicados por função extratora. Campo nulo não
restringe a consulta.

### Invariante protegida

Não há cadeia de `if` por tipo de atividade: o mesmo método genérico serve aos cinco
critérios, mudando apenas o extrator. Acrescentar um sexto critério é acrescentar uma
linha, sem alterar a assinatura de `consultar`.

Uma atividade **sem** categoria não entra num filtro por categoria: ausência não é
correspondência.

---

## AGENDA PESSOAL

### O que sabe?

Os itens que o participante escolheu e a política de conflito vigente.

### O que faz?

- Acrescenta uma atividade, verificando **primeiro** a duplicidade e só depois o conflito.
  A ordem importa: invertida, a atividade conflitaria consigo mesma e a segunda seleção
  viraria erro em vez de repetição inofensiva.
- Devolve os itens em ordem cronológica e em lista imutável.
- Sob `BLOQUEAR`, uma recusa deixa a agenda **inalterada**.

### Invariante protegida

Sem duplicidade (RF-16); cronológica e somente leitura (RF-17); estado preservado após
recusa (RF-18); só recebe o que lhe passam, nunca consulta repositório (RN-08).

---

## ATIVIDADE AVALIAVEL (interface publicada)

### O que é?

O contrato que este subdomínio publica para o domínio de avaliação do Igor. Quatro
métodos: identificador, título e as duas consultas de elegibilidade.

### Por que a `Atividade` não o implementa?

Porque `estaInscrito` e `temPresencaValidada` dependem de inscrição e frequência, que são
da Rebeca. Se a `Atividade` respondesse a elas, este pacote passaria a importar
`inscricao` e `frequencia` — e voltaríamos à classe do diagrama 003.

Quem implementa o contrato é um adaptador que compõe os domínios reais. Hoje ele é
`avaliacao.AtividadeIntegrada`, na árvore de testes; na camada de aplicação passa a ser
código de produção.

### O que **não** está no contrato

`horario()`, `local()`, `trilha()`, `vinculos()`. A avaliação não precisa deles, e
interface pequena é interface que não trava a evolução dos dois lados.

---

## Fronteiras deste subdomínio

### Entradas — o que este domínio consome

| Entrada | De onde vem | Forma |
|---|---|---|
| `IdAtividade`, `IdEvento`, `IdUsuario` | `dominio.comum`, compartilhado | objeto de valor |
| `ErroDeDominio`, `ValorInvalido` | `dominio.comum`, compartilhado | exceção base |
| Fuso do evento | Augusto, via `PeriodoDoEvento.fuso()` na camada de aplicação | `ZonedDateTime` já no fuso certo |
| Veredito de inscrição e presença | Rebeca, via adaptador que implementa `AtividadeAvaliavel` | booleano |

O pacote importa **cinco tipos, todos de `comum`**:

```bash
grep -rh "import br.ueg.eventos.dominio" \
  dominio/src/main/java/br/ueg/eventos/dominio/programacao/ | sort -u
```

### Saídas — o que este domínio publica

| Saída | Quem consome | Para quê |
|---|---|---|
| `AtividadeAvaliavel` | Igor (`Questionario`) | elegibilidade para avaliar (RF-26, RN-13) |
| `Programacao.consultar(FiltroDeProgramacao)` | camada de aplicação | programação pública (RF-11) e relatórios (RF-30) |
| `AgendaPessoal` | camada de aplicação | agenda do participante (RF-16, RF-17) |
| `Atividade.id()` e `titulo()` | Rebeca e Igor | identificar a atividade em registro e relatório |

### O que este subdomínio deliberadamente não faz

Não conta vagas, não sabe quem está inscrito, não calcula presença, não gera QR Code e
não conhece perguntas de avaliação.

---

## O que fica fora deste mapa, e onde foi parar

Este mapa cobre **só o módulo `dominio`** — é lá que vive regra de negócio. O que segue
precisou de orquestração, persistência ou criptografia, e por isso mora noutra camada. Nada
aqui está pendente: a coluna diz o arquivo onde cada item ficou. O item 10.1 exige que a
simplificação seja declarada; esta tabela é a declaração, e hoje ela declara também o destino.

| Item | Por que não é domínio | Onde está hoje |
|---|---|---|
| RF-11 com recorte por evento publicado | depende do `Evento` do Augusto; é composição | `GerenciarProgramacao`, que recusa evento não publicado com 404 |
| Implementação de produção de `AtividadeAvaliavel` | precisa de inscrição e frequência | `GerenciarAvaliacao`, que compõe os três domínios |
| Persistência da programação | infraestrutura | `AtividadeJdbc`, pela porta `AtividadeRepository` |

---

## Verificação

```bash
mvn -pl dominio "-Dtest=AtividadeTest,ProgramacaoTest,AgendaPessoalTest" test
```

`BUILD SUCCESS`, **30 testes**, 0 falhas, 0 erros.
