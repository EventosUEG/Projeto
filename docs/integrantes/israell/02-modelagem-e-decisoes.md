# 02 — Modelagem e decisões: atividade, programação e agenda

Como cheguei de requisitos escritos em português a um conjunto de classes, e por que
cada responsabilidade ficou onde ficou.

---

## 1. O ponto de partida: uma `Atividade` que fazia o trabalho de três pessoas

O diagrama 003 da equipe trazia:

```
class Atividade {
  - titulo: String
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

Cinco métodos, três donos. `calcularVagasDisponiveis` é regra de inscrição (Rebeca).
`calcularSituacaoPresenca` e `gerarQRCode` são regras de frequência (Rebeca). Só
`calcularCargaHoraria` seria realmente minha — e nem ela sobreviveu, porque nenhum RF
obrigatório a pede.

Além disso, `periodo: DateTime` é um instante tentando representar um intervalo, e
`regrasPresenca: String` é uma regra guardada como texto.

Se essa classe tivesse sido implementada como estava, três pessoas editariam o mesmo
arquivo o tempo todo — e qualquer mudança na regra de vagas quebraria a compilação da
programação.

---

## 2. A decisão central: a atividade guarda o que ela é, não o que acontece nela

`Atividade` ficou com exatamente o que descreve a atividade:

```java
public class Atividade {
    private final IdAtividade id;
    private final IdEvento eventoId;
    private final String titulo;
    private final TipoDeAtividade tipo;
    private final HorarioDaAtividade horario;
    private final Local local;
    private final Trilha trilha;
    private final Categoria categoria;          // opcional
    private final List<VinculoDePessoa> vinculos = new ArrayList<>();
}
```

Tudo o que acontece *durante* a atividade — quem se inscreveu, quem apareceu, quem
avaliou — saiu para os pacotes de quem é dono.

| Membro do diagrama 003 | Para onde foi |
|---|---|
| `capacidadeMaxima`, `calcularVagasDisponiveis()` | `inscricao.ControleDeVagas` (Rebeca) |
| `regrasPresenca`, `calcularSituacaoPresenca()` | `frequencia.PoliticaDeFrequencia` (Rebeca) |
| `gerarQRCode()` | `frequencia.TokenDeFrequencia` + porta da aplicação (Rebeca) |
| `calcularToleranciaAtraso()` | removido — nenhum RF obrigatório o exige |
| `tipo: String` | `TipoDeAtividade` (objeto de valor) |
| `periodo: DateTime` | `HorarioDaAtividade` (intervalo com invariantes) |
| `local: String` | `Local` (objeto de valor, base do conflito) |

**Efeito medível:** o pacote `programacao` importa hoje cinco tipos, todos de `comum` —
`IdAtividade`, `IdEvento`, `IdUsuario`, `ErroDeDominio` e `ValorInvalido`. Zero imports de
`usuario`, `evento`, `inscricao`, `frequencia` ou `avaliacao`.

---

## 3. `TipoDeAtividade` como valor, não como hierarquia

A alternativa óbvia seria:

```java
abstract class Atividade { }
class Palestra extends Atividade { }
class Oficina extends Atividade { }
class MesaRedonda extends Atividade { }
```

Rejeitada por dois motivos.

**O requisito proíbe.** RF-05 pede tipos "sem categoria acadêmica fixa". Com subclasses,
criar um tipo novo exige escrever uma classe e recompilar — exatamente o que o requisito
quer evitar.

**As subclasses seriam vazias.** Palestra e oficina não se comportam de forma diferente
em nada que o domínio faça: têm horário, local, trilha e pessoas vinculadas do mesmo
jeito. Uma hierarquia sem diferença de comportamento é hierarquia decorativa, e o ROO-10
é explícito ao dizer que padrão sem efeito não conta como evidência.

> **O que se perde:** a segurança do enum contra erro de digitação. `new
> TipoDeAtividade("Oficna")` é válido. A troca foi aceita conscientemente porque o
> requisito pede extensibilidade sem recompilação. Se a equipe quiser um catálogo de
> tipos permitidos, ele é uma validação de aplicação, não uma restrição de domínio.

---

## 4. `PoliticaDeConflito`: uma política, dois critérios de candidatas

Esta foi a decisão que mais mudou de forma durante a implementação.

**Primeira ideia:** `Programacao` verifica conflito de local, `AgendaPessoal` verifica
conflito de horário. Duas verificações, dois lugares. Rejeitada porque RN-07 exige *uma
única política documentada*, e duas implementações independentes divergem no primeiro
ajuste.

**Segunda ideia:** uma política que recebe as duas atividades e decide. Rejeitada porque
a política precisaria saber *em que contexto* está sendo chamada — e voltaria o `if`.

**O que ficou:** a política recebe as candidatas já selecionadas pelo chamador.

```java
public abstract List<Atividade> validar(List<Atividade> candidatas, Atividade nova);
```

- `Programacao` passa as atividades **do mesmo local** — porque o recurso disputado é o
  espaço (RF-07, RN-03).
- `AgendaPessoal` passa **todos os itens do participante** — porque o recurso disputado é
  a própria pessoa (RF-18).

O critério de conflito é sempre o mesmo: sobreposição de horário. O que muda é *quem
concorre*, e essa escolha pertence a quem tem o contexto. A política decide apenas a
ação: bloquear ou alertar.

**Por que `ALERTAR` devolve a lista em vez de não fazer nada:**

```java
ALERTAR {
    @Override
    public List<Atividade> validar(List<Atividade> candidatas, Atividade nova) {
        return conflitos(candidatas, nova);
    }
}
```

Um `case ALERTAR -> { }` seria a ausência de comportamento, não um alerta — e não haveria
como testá-lo. Devolvendo os conflitos, a camada acima tem o que exibir, e o teste
`politicaDeAlertaAceitaEDevolveOsConflitosDetectados` verifica exatamente o conteúdo da
lista.

---

## 5. `FiltroDeProgramacao`: predicados compostos, não cadeia de `if`

O caminho ingênuo:

```java
public List<Atividade> consultar(LocalDate data, Trilha trilha, TipoDeAtividade tipo) {
    List<Atividade> r = new ArrayList<>();
    for (Atividade a : atividades) {
        if (data != null && !a.horario().inicio().toLocalDate().equals(data)) continue;
        if (trilha != null && !a.trilha().equals(trilha)) continue;
        // ... um continue por critério, e um parâmetro novo a cada requisito
    }
    return r;
}
```

Cada critério novo acrescenta um parâmetro à assinatura e um `continue` ao laço.

O que ficou: o filtro é um `record`, e cada campo vira um predicado por uma função
extratora.

```java
private static <T> Predicate<Atividade> criterio(T esperado, Function<Atividade, T> extrator) {
    if (esperado == null) {
        return atividade -> true;                       // campo ausente não restringe
    }
    return atividade -> esperado.equals(extrator.apply(atividade));
}
```

Os cinco critérios são construídos da mesma forma e combinados com `allMatch`.
Acrescentar um sexto é acrescentar uma linha à lista — não editar um laço.

O caso da categoria opcional é o único com nuance:

```java
criterio(categoria, atividade -> atividade.categoria().orElse(null))
```

Uma atividade sem categoria extrai `null`, e `esperado.equals(null)` é falso: ausência
não corresponde a nenhuma categoria. É o teste
`atividadeSemCategoriaNaoEntraEmFiltroDeCategoria`.

---

## 6. `AtividadeAvaliavel`: eu publico o contrato, mas não o implemento

O Igor precisa saber duas coisas sobre uma atividade: se a pessoa está inscrita e se tem
presença validada. Nenhuma das duas está no meu pacote — são da Rebeca.

Poderia ter sido resolvido de dois jeitos ruins:

- **A avaliação depender de `inscricao` e `frequencia` diretamente.** Aí o subdomínio de
  avaliação herdaria, por transitividade, todas as dependências desses dois.
- **A `Atividade` guardar as inscrições e as presenças.** Voltaríamos à classe do
  diagrama 003.

O que ficou: eu publico uma interface de quatro métodos, e quem a implementa é um
adaptador que compõe os domínios reais.

```java
public interface AtividadeAvaliavel {
    IdAtividade id();
    String titulo();
    boolean estaInscrito(IdUsuario participanteId);
    boolean temPresencaValidada(IdUsuario participanteId);
}
```

Note o que **não** está aqui: `horario()`, `local()`, `trilha()`, `vinculos()`. A
avaliação não precisa deles, e interface pequena é interface que não trava a evolução dos
dois lados.

`Atividade` **não** implementa essa interface — ela não tem como responder às duas
consultas de elegibilidade. Quem implementa é `avaliacao.AtividadeIntegrada`, hoje na
árvore de testes, compondo `Atividade` (minha), `Inscricao` e `HistoricoDeFrequencia` (da
Rebeca). Na fase de aplicação, um adaptador de produção fará o mesmo papel.

> **`titulo()` foi acrescentado durante a integração.** O contrato tinha três métodos até
> a Task 7, quando o `Questionario.consolidar` do Igor precisou identificar o relatório
> pela atividade avaliada. Acrescentar um método de leitura ao contrato foi mais barato do
> que remover comportamento já testado do lado dele.

---

## 7. Coleções que saem do agregado saem imutáveis

Três pontos devolvem coleção, e os três devolvem cópia imutável:

| Método | Como | Teste |
|---|---|---|
| `Atividade.vinculos()` | `Collections.unmodifiableList` | `vinculosSaoDevolvidosSomenteParaLeitura` |
| `Programacao.consultar(...)` | `Stream.toList()` | `consultaDevolveListaSomenteLeitura` |
| `AgendaPessoal.itens()` | `Stream.toList()` após ordenar | `itensSaoCronologicosESomenteLeitura` |

Os três testes esperam `UnsupportedOperationException`. Sem eles, um chamador poderia
fazer `agenda.itens().add(...)` e a agenda mudaria pelas costas do agregado — o risco
nomeado no mapa 001 como *"manter agenda como lista editável devolvida ao chamador"*.

---

## 8. Resumo das decisões

| # | Decisão | Alternativa descartada | Por quê |
|---|---|---|---|
| 1 | `Atividade` só descreve a atividade | classe do diagrama 003 com vagas, presença e QR | três donos no mesmo arquivo; zero imports externos hoje |
| 2 | `TipoDeAtividade` como valor de texto | subclasse por tipo | RF-05 pede tipo novo sem recompilar; subclasses seriam vazias |
| 3 | `Categoria` opcional via `Optional` | campo que pode ser `null` | o compilador obriga quem consome a tratar a ausência |
| 4 | Uma política, candidatas escolhidas pelo chamador | duas verificações independentes | RN-07 exige política única; o contexto sabe quem concorre |
| 5 | `ALERTAR` devolve os conflitos | ramo vazio | um ramo vazio não é alerta e não é testável |
| 6 | Filtro por predicados compostos | parâmetros e `continue` no laço | critério novo é uma linha, não uma assinatura nova |
| 7 | `AtividadeAvaliavel` publicada, não implementada por `Atividade` | avaliação depender de inscrição e frequência | inversão de dependência com contrato de quatro métodos |
| 8 | Toda coleção sai imutável | devolver a lista interna | impede mutação pelas costas do agregado |
