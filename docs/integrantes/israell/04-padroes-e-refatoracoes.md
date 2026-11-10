# 04 — Padrões e refatorações: atividade, programação e agenda

Evidência dos critérios **ROO-10** (ao menos dois padrões aplicados e justificados) e
**ROO-12** (ao menos duas refatorações relevantes) para a parte do Israell.

> **Regra do item 10:** *"Não se exige complexidade artificial: abstrações e padrões só
> recebem crédito quando resolvem um problema demonstrável."* Cada item abaixo traz o
> problema concreto, a mudança e o efeito observável em teste ou acoplamento.

---

# Parte I — Padrões aplicados (ROO-10)

## Padrão 1 — Strategy, em `PoliticaDeConflito`

### O problema concreto

RF-18 permite duas reações a um conflito: alertar **ou** impedir. RN-07 exige que a
plataforma siga *uma única política documentada*. O caminho ingênuo seria um parâmetro
booleano:

```java
public void adicionar(Atividade nova, boolean bloquear) {
    if (temConflito(nova)) {
        if (bloquear) throw new ConflitoDeHorario(...);
        // e se não bloquear, o quê? nada?
    }
    atividades.add(nova);
}
```

Três problemas. O `boolean` no ponto de chamada não diz o que significa
(`adicionar(a, true)` — verdadeiro o quê?). O ramo do "não bloquear" fica vazio, ou seja,
"alertar" vira "ignorar". E a decisão se repete em `Programacao` e `AgendaPessoal`, com
risco de divergirem.

### O que foi aplicado

`PoliticaDeConflito` é um enum com método abstrato — cada constante é uma estratégia:

```java
public enum PoliticaDeConflito {
    BLOQUEAR {
        @Override public List<Atividade> validar(List<Atividade> candidatas, Atividade nova) {
            List<Atividade> conflitos = conflitos(candidatas, nova);
            if (!conflitos.isEmpty()) throw new ConflitoDeHorario(...);
            return conflitos;
        }
    },
    ALERTAR {
        @Override public List<Atividade> validar(List<Atividade> candidatas, Atividade nova) {
            return conflitos(candidatas, nova);
        }
    };
    public abstract List<Atividade> validar(List<Atividade> candidatas, Atividade nova);
}
```

O detalhe que faz o padrão valer: `ALERTAR` **devolve os conflitos detectados**. Não é um
ramo vazio — é um resultado que quem chama pode exibir.

### Efeito observável

- **A mesma política serve os dois contextos.** `Programacao` passa as atividades do mesmo
  local; `AgendaPessoal` passa todos os itens do participante. O critério é sempre
  sobreposição de horário; nenhum dos dois reimplementa a decisão.
- **"Alertar" virou comportamento testável.** `politicaDeAlertaAceitaEDevolveOsConflitosDetectados`
  e `politicaDeAlertaMantemAAtividadeEDevolveOsConflitos` verificam **qual** conflito foi
  devolvido, não só que nada explodiu. Com o `boolean`, não haveria o que asserir.
- **Acrescentar uma terceira política** — digamos, `SUBSTITUIR` — é acrescentar uma
  constante, sem tocar em `Programacao` nem em `AgendaPessoal`.

**O que aconteceria sem o padrão:** o `if (bloquear)` estaria duplicado em dois arquivos,
e RN-07 ("política única documentada") seria uma afirmação sem sustentação no código.

---

## Padrão 2 — Especificação por predicados compostos, em `FiltroDeProgramacao`

### O problema concreto

RF-09 pede "ao menos três filtros combináveis". Feito com parâmetros:

```java
public List<Atividade> consultar(LocalDate data, Trilha trilha, TipoDeAtividade tipo) {
    for (Atividade a : atividades) {
        if (data != null && !a.horario().inicio().toLocalDate().equals(data)) continue;
        if (trilha != null && !a.trilha().equals(trilha)) continue;
        if (tipo != null && !a.tipo().equals(tipo)) continue;
        // ...
    }
}
```

Cada critério novo acrescenta um parâmetro à assinatura pública e um `continue` ao laço.
Com cinco critérios, a assinatura tem cinco parâmetros do mesmo formato — e trocar dois
de lugar na chamada compila e devolve resultado errado.

### O que foi aplicado

O filtro virou um objeto — um `record` — e cada campo vira um predicado por função
extratora:

```java
private static <T> Predicate<Atividade> criterio(T esperado, Function<Atividade, T> extrator) {
    if (esperado == null) return atividade -> true;
    return atividade -> esperado.equals(extrator.apply(atividade));
}

private List<Predicate<Atividade>> criterios() {
    return List.of(
        criterio(data, a -> a.horario().inicio().toLocalDate()),
        criterio(trilha, Atividade::trilha),
        criterio(tipo, Atividade::tipo),
        criterio(local, Atividade::local),
        criterio(categoria, a -> a.categoria().orElse(null)));
}
```

### Efeito observável

- **Nenhuma cadeia de `if` por tipo de atividade** — o risco nomeado em RF-05. A regra de
  cada critério é a mesma função genérica; só muda o extrator.
- **Critério novo é uma linha.** A assinatura de `consultar` nunca muda.
- **A combinação é testada como combinação.** `combinaDataTrilhaETipo` e
  `combinaDataTipoECategoria` verificam três critérios simultâneos sobre a mesma
  programação de quatro atividades, e `combinacaoSemResultadoDevolveListaVazia` verifica
  que uma combinação impossível devolve vazio em vez de erro.
- **A ausência tem semântica definida e testada.** Uma atividade sem categoria não entra
  num filtro por categoria — `atividadeSemCategoriaNaoEntraEmFiltroDeCategoria`.

---

# Parte II — Refatorações relevantes (ROO-12)

## Refatoração 1 — Desmontar a `Atividade` do diagrama 003

### O problema anterior

```
class Atividade {
  - tipo: String
  - periodo: DateTime
  - local: String
  - capacidadeMaxima: int
  - regrasPresenca: String
  + calcularVagasDisponiveis()
  + calcularSituacaoPresenca()
  + calcularCargaHoraria()
  + calcularToleranciaAtraso()
  + gerarQRCode()
}
```

Uma classe com cinco métodos de três donos. `calcularVagasDisponiveis` é RF-14 (Rebeca);
`calcularSituacaoPresenca` é RF-23 (Rebeca); `gerarQRCode` é RF-20 (Rebeca). Além disso,
`periodo: DateTime` é um instante fingindo ser intervalo, e `regrasPresenca: String` é uma
regra guardada como texto livre.

### A alteração aplicada

Cada membro foi para o dono certo, e cada campo primitivo virou objeto de valor:

| Antes | Depois | Dono |
|---|---|---|
| `capacidadeMaxima`, `calcularVagasDisponiveis()` | `inscricao.ControleDeVagas` | Rebeca |
| `regrasPresenca: String`, `calcularSituacaoPresenca()` | `frequencia.PoliticaDeFrequencia` + 3 implementações | Rebeca |
| `gerarQRCode()` | `frequencia.TokenDeFrequencia` | Rebeca |
| `calcularToleranciaAtraso()` | **removido** — nenhum RF obrigatório o exige | — |
| `tipo: String` | `TipoDeAtividade` | Israell |
| `periodo: DateTime` | `HorarioDaAtividade` (início, fim, `sobrepoe`) | Israell |
| `local: String` | `Local` | Israell |

### Efeito observável

- **Acoplamento medido:** o pacote `programacao` importa hoje **cinco tipos, todos de
  `comum`** — `IdAtividade`, `IdEvento`, `IdUsuario`, `ErroDeDominio` e `ValorInvalido`.
  Zero imports de `usuario`, `evento`, `inscricao`, `frequencia` ou `avaliacao`. Verifique:

  ```bash
  grep -rh "import br.ueg.eventos.dominio" \
    dominio/src/main/java/br/ueg/eventos/dominio/programacao/ | sort -u
  ```

- **Comportamentos que antes não eram expressáveis passaram a ter teste.** `sobrepoe` só
  existe porque o período virou intervalo: `horariosSobrepostosSaoDetectados` e
  `horariosEncostadosNaoSaoSobrepostos` não teriam onde morar com um `DateTime`.
- **Efeito no histórico Git:** os arquivos que eu edito e os que a Rebeca edita passaram
  a ser disjuntos. Antes, `Atividade.java` seria o ponto de conflito permanente entre nós.

---

## Refatoração 2 — De verificação de conflito duplicada para candidatas escolhidas pelo chamador

### O problema anterior

A primeira versão implementada tinha duas verificações independentes:

```java
// em Programacao
if (atividades.stream().anyMatch(a -> a.conflitaCom(nova))) throw new ConflitoDeHorario(...);

// em AgendaPessoal
if (itens.stream().anyMatch(i -> i.horario().sobrepoe(nova.horario()))) throw ...;
```

Duas coisas erradas. Primeiro, RN-07 exige política única, e isso são duas. Segundo, e
mais sutil: os critérios são **legitimamente diferentes**. Na grade, o recurso disputado é
o local; na agenda, é a própria pessoa — que não pode estar em dois lugares ao mesmo
tempo, ainda que os locais sejam diferentes. Unificar ingenuamente quebraria um dos dois.

### A alteração aplicada

A política passou a receber as candidatas já selecionadas:

```java
public abstract List<Atividade> validar(List<Atividade> candidatas, Atividade nova);
```

```java
// Programacao: o recurso disputado é o espaço
politica.validar(noMesmoLocal(atividade), atividade);

// AgendaPessoal: o recurso disputado é a pessoa
politica.validar(List.copyOf(itens), atividade);
```

O critério — sobreposição de horário — ficou num único lugar. O que varia é *quem
concorre*, e essa escolha pertence a quem tem o contexto.

### Efeito observável

- **RN-07 passou a ter sustentação no código.** Existe exatamente um lugar que decide o
  que fazer com um conflito: `PoliticaDeConflito.validar`.
- **Os dois critérios continuam corretos e testados separadamente.**
  `locaisDiferentesNoMesmoHorarioSaoAceitos` prova que a grade permite simultaneidade
  (RN-03); `conflitoEhRecusadoESemAlterarAgenda` usa duas atividades em **locais
  diferentes** — `Laboratório 1` e `Auditório` — e mesmo assim a agenda recusa, porque ali
  o recurso é a pessoa.
- **`ALERTAR` ganhou significado nos dois contextos** com a mesma implementação.

---

## Resumo

| Item | Tipo | Evidência |
|---|---|---|
| Strategy (`PoliticaDeConflito`) | padrão | `politicaDeAlertaAceitaEDevolveOsConflitosDetectados`, `politicaDeAlertaMantemAAtividadeEDevolveOsConflitos` |
| Predicados compostos (`FiltroDeProgramacao`) | padrão | `combinaDataTrilhaETipo`, `combinaDataTipoECategoria`, `atividadeSemCategoriaNaoEntraEmFiltroDeCategoria` |
| Desmontar a `Atividade` do diagrama 003 | refatoração | 5 imports, todos de `comum`; `sobrepoe` testado em 2 casos |
| Unificar a política com candidatas do chamador | refatoração | um único ponto de decisão; os dois critérios testados separadamente |
