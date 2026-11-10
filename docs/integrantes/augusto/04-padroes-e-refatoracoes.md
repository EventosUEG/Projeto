# 04 — Padrões e refatorações: usuário, acesso e evento

Evidência dos critérios **ROO-10** (ao menos dois padrões aplicados e justificados) e
**ROO-12** (ao menos duas refatorações relevantes) para a parte do Augusto.

> **Regra do item 10:** *"Não se exige complexidade artificial: abstrações e padrões só
> recebem crédito quando resolvem um problema demonstrável."* E, no ROO-10: *"nomear
> padrão sem efeito no projeto não conta como evidência."* Por isso cada item abaixo traz
> o problema concreto, a mudança e o efeito observável em teste ou acoplamento.

---

# Parte I — Padrões aplicados (ROO-10)

## Padrão 1 — Objeto de Valor, em `Email`, `NomeDePessoa` e `PeriodoDoEvento`

### O problema concreto

O diagrama 003 da equipe declarava:

```
abstract class Usuario {
  - nomeCompleto: String
  - email: String
  - senhaHash: String
}

class Evento {
  - periodo: DateTime
}
```

Com `String email`, três coisas ficam sem dono:

1. **quem valida o formato** — todo ponto que recebe um e-mail precisa lembrar;
2. **quem normaliza** — sem normalização, `Ana@ueg.br` e `ana@ueg.br` viram duas contas,
   e a RN-01 quebra silenciosamente;
3. **o que significa "igual"** — comparar `String` compara texto, não conta.

Com `DateTime periodo`, um único instante tenta representar um intervalo, e não há onde
guardar a regra "início antes do fim".

### O que foi aplicado

Cada conceito virou um `record` com construtor compacto que valida e normaliza:

```java
public record Email(String valor) {
    public Email {
        if (valor == null) throw new ValorInvalido("O e-mail não pode ser nulo.");
        valor = valor.trim().toLowerCase(Locale.ROOT);
        if (!valor.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new ValorInvalido("O e-mail informado é inválido.");
        }
    }
}
```

### Efeito observável

- **É impossível existir um `Email` inválido.** O construtor é o único caminho, e ele
  lança. Nenhum serviço precisa lembrar de validar.
- **`equals` compara contas, não textos.** Como a normalização acontece antes da
  atribuição, `new Email(" Ana@UEG.br ").equals(new Email("ana@ueg.br"))` é verdadeiro.
  Isso é a pré-condição de RN-01, e é o teste `emailNormalizaEspacosExternosEMaiusculas`.
- **O intervalo ganhou invariantes.** `PeriodoDoEvento` recusa fim anterior ao início e
  recusa fusos diferentes — `fimAnteriorAoInicioEhRecusado` e `zonasDiferentesSaoRecusadas`.

**O que aconteceria sem o padrão:** a validação viveria num `UsuarioService`, e o
primeiro caminho que esquecesse de chamá-la criaria dados inválidos no banco.

---

## Padrão 2 — Agregado com raiz, em `Evento`

### O problema concreto

No diagrama 003, `Evento` era:

```
class Evento {
  - estado: String
  - limiteVagas: int
  - modalidade: int
  + alterarStatus()
  + aceitarInscricao()
  + adicionarAtividade()
}
```

Isso é um objeto que decide quatro coisas de três donos diferentes: estado do evento
(meu), vagas (da Rebeca), atividades (do Israell) e inscrição (da Rebeca). Qualquer
mudança na regra de vagas obrigaria a mexer na classe de outra pessoa.

### O que foi aplicado

`Evento` virou a raiz de um agregado pequeno, responsável por exatamente três coisas:
identificação, período e ciclo de vida.

```java
public class Evento {
    private final IdEvento id;
    private final IdUsuario organizadorId;
    private final PeriodoDoEvento periodo;
    private SituacaoDoEvento situacao;

    public void publicar(OperadorDoEvento operador) { ... }
    public void encerrar(OperadorDoEvento operador) { ... }
    public boolean estaVisivelPublicamente() { ... }
}
```

Tudo o que muda o estado passa por um método da raiz, e todo método valida antes de
mutar. Não existe setter público.

### Efeito observável

- **Nenhuma transição inválida é representável.** `eventoEmRascunhoNaoPodeSerEncerrado`,
  `eventoPublicadoNaoPodeSerPublicadoNovamente` e
  `eventoEncerradoNaoPodeSerPublicadoNovamente` fixam as três recusas.
- **Uma recusa não corrompe o estado.** Como a atribuição é a última linha, os testes
  verificam a situação *depois* da exceção, e ela é a anterior.
- **O acoplamento caiu para o pacote comum.** O pacote `evento` importa exatamente quatro
  tipos, todos de `comum`: `IdEvento`, `IdUsuario`, `ErroDeDominio` e `ValorInvalido`. Não
  conhece atividade, inscrição, frequência nem avaliação.

**O que aconteceria sem o padrão:** o `Evento` continuaria sendo o ponto onde os quatro
integrantes se atropelam, e o histórico Git mostraria conflitos permanentes no mesmo
arquivo.

---

# Parte II — Refatorações relevantes (ROO-12)

## Refatoração 1 — De `estado: String` com `alterarStatus()` para máquina de estados

### O problema anterior

```
class Evento {
  - estado: String
  + alterarStatus()
}
```

`alterarStatus()` não diz para onde. `String estado` aceita `"PUBLICAD0"`, `"publicado"`
e `"em análise"` sem reclamar. E qualquer chamador pode pular etapas: um evento poderia
ir de rascunho direto para encerrado sem nunca ter sido público.

### A alteração aplicada

1. `String estado` virou o enum `SituacaoDoEvento` com três constantes.
2. `alterarStatus()` foi substituído por dois métodos com nome de ação — `publicar` e
   `encerrar` — cada um com a guarda da transição de origem.
3. O campo perdeu qualquer setter; o construtor fixa `RASCUNHO`.

```java
public void publicar(OperadorDoEvento operador) {
    exigirOperador(operador);
    if (situacao != SituacaoDoEvento.RASCUNHO) {
        throw new EventoInvalido("Somente evento em rascunho pode ser publicado.");
    }
    situacao = SituacaoDoEvento.PUBLICADO;
}
```

> **O parâmetro mudou depois, e a mudança conta a mesma história.** Este método recebia
> `IdUsuario operador` e comparava com o dono. Em 14/09/2026 passou a receber
> `OperadorDoEvento` — **quem** age e com que **alcance** —, porque a RN-18 diz *"somente
> administrador **ou** organizador autorizado"* e o agregado só conhecia o segundo. A
> alternativa barata seria a camada de aplicação passar o id do dono quando quem opera é o
> administrador: funcionaria, e registraria a ação como se o organizador a tivesse feito.
> Decisão **E-26**.

### Efeito observável

`EventoTest` tem **28 testes**, e seis deles só existem por causa desta refatoração:
`novoEventoComecaEmRascunho`, `organizadorPublicaEventoEmRascunho`,
`organizadorEncerraEventoPublicado`, `eventoPublicadoNaoPodeSerPublicadoNovamente`,
`eventoEmRascunhoNaoPodeSerEncerrado` e `eventoEncerradoNaoPodeSerPublicadoNovamente`.

Antes da refatoração, nenhum desses comportamentos era sequer expressável: um teste sobre
`alterarStatus()` só poderia verificar que o campo mudou, não que a transição era legítima.

---

## Refatoração 2 — Mover vagas e inscrição para fora do `Evento`

### O problema anterior

```
class Evento {
  - limiteVagas: int
  + aceitarInscricao()
  + calcularVagasDisponiveis()   // via Atividade, no mesmo desenho
}
```

O evento contava vagas e aceitava inscrição. Isso significa que a regra RF-14 ("não
confirmar acima do limite") moraria no meu pacote, embora a dona dela seja a Rebeca. Na
prática: toda mudança de regra de vaga viraria um commit meu num arquivo que ela precisa
evoluir.

### A alteração aplicada

Os dois membros foram **removidos** do `Evento` e a responsabilidade foi para o pacote
`inscricao`:

| Antes, no `Evento` | Depois, no pacote de quem é dono |
|---|---|
| `limiteVagas: int` | `ControleDeVagas.limitadoA(int)` / `ilimitado()` |
| `aceitarInscricao()` | `Inscricao.confirmar(ControleDeVagas)` |
| contagem de vagas | `Set<IdInscricao>` dentro de `ControleDeVagas` |

O `Evento` passou a fornecer apenas o `IdEvento`, que a `Inscricao` referencia.

### Efeito observável

- **Acoplamento medido:** o pacote `evento` tem hoje 4 classes e importa 4 tipos de
  `comum`. Nenhum import de `inscricao`. A dependência inverteu de sentido: é a
  `Inscricao` que referencia `IdEvento`, não o `Evento` que conhece inscrições.
- **Regra ganhou testes que antes não existiam.** `ControleDeVagasTest` (7 testes) e
  `InscricaoTest` (13 testes) cobrem limite, idempotência, prazo e liberação. Enquanto a
  contagem fosse um `int` dentro do `Evento`, a idempotência de RF-14 — repetir a mesma
  requisição sem consumir vaga extra — nem tinha onde ser implementada.
- **Efeito no histórico Git:** os arquivos que a Rebeca edita e os que eu edito passaram a
  ser disjuntos.

---

## Resumo

| Item | Tipo | Evidência |
|---|---|---|
| Objeto de Valor (`Email`, `NomeDePessoa`, `PeriodoDoEvento`) | padrão | `ObjetosDeValorDeUsuarioTest` (8), `PeriodoDoEventoTest` (4) |
| Agregado com raiz (`Evento`) | padrão | `EventoTest` (28) |
| `estado: String` → `SituacaoDoEvento` + transições nomeadas | refatoração | 6 testes de ciclo de vida que antes não eram expressáveis |
| vagas e inscrição movidas para o pacote `inscricao` | refatoração | `evento` sem nenhum import de `inscricao`; 20 testes no novo dono |
