# 04 — Padrões e refatorações: inscrição, vagas e frequência

Evidência dos critérios **ROO-10** (ao menos dois padrões aplicados e justificados) e
**ROO-12** (ao menos duas refatorações relevantes) para a parte da Rebeca.

> **Regra do item 10:** *"Não se exige complexidade artificial: abstrações e padrões só
> recebem crédito quando resolvem um problema demonstrável."* Cada item abaixo traz o
> problema concreto, a mudança e o efeito observável em teste ou acoplamento.

---

# Parte I — Padrões aplicados (ROO-10)

## Padrão 1 — Strategy, em `PoliticaDeFrequencia`

### O problema concreto

RF-19 exige que o critério de presença seja **configurável por atividade**: check-in
único, entrada/saída ou validação manual. RN-09 reforça que cada atividade tem a sua.

O diagrama 003 resolvia isso com `regrasPresenca: String` dentro da `Atividade` e um
`calcularSituacaoPresenca()`. Na prática, esse método seria:

```java
public String calcularSituacaoPresenca() {
    if (regrasPresenca.equals("CHECKIN")) { ... }
    else if (regrasPresenca.equals("ENTRADA_SAIDA")) { ... }
    else if (regrasPresenca.equals("MANUAL")) { ... }
    return "AUSENTE";
}
```

Três problemas: a regra fica dentro da classe de outro integrante; acrescentar um critério
significa editar esse método; e `"CHECKIN"` escrito errado devolve `AUSENTE` para todo
mundo, silenciosamente.

### O que foi aplicado

Um contrato e três implementações:

```java
public interface PoliticaDeFrequencia {
    SituacaoDePresenca calcular(List<RegistroDeFrequencia> registros);
}
```

```java
public final class EntradaESaida implements PoliticaDeFrequencia {
    @Override
    public SituacaoDePresenca calcular(List<RegistroDeFrequencia> registros) {
        List<RegistroDeFrequencia> validados = exigirRegistros(registros);
        boolean entrou = contem(validados, TipoDeMarcacao.ENTRADA);
        boolean saiu = contem(validados, TipoDeMarcacao.SAIDA);
        if (entrou && saiu) return SituacaoDePresenca.PRESENTE;
        if (entrou || saiu) return SituacaoDePresenca.PARCIAL;
        return SituacaoDePresenca.AUSENTE;
    }
}
```

A política é **parâmetro** do cálculo, não estado global:
`historico.calcularSituacao(new CheckInUnico())`.

### Efeito observável

- **Dez combinações testadas de uma vez.** `calculaSituacaoConformePolitica` é
  parametrizado com dez pares (política, registros) e o resultado esperado. Com a cadeia de
  `if`, cada caso exigiria um teste separado montando uma `Atividade` inteira.
- **`PARCIAL` passou a ser expressável.** Com `String`, o retorno seria mais um texto
  livre. Com o enum `SituacaoDePresenca`, "entrou e não registrou saída" tem um nome, e
  dois testes o cobrem — entrada sem saída e saída sem entrada.
- **Acrescentar um quarto critério** é escrever uma classe nova, sem tocar em
  `HistoricoDeFrequencia`.
- **A política não pode corromper os dados.** `calcular` recebe uma cópia imutável
  (`registros()` devolve `List.copyOf`), e `trocarAPoliticaNaoReescreveOsRegistros`
  verifica que a lista continua idêntica depois de dois cálculos diferentes (RN-17).

---

## Padrão 2 — Porta (inversão de dependência), em `AutorizacaoDeFrequencia`

### O problema concreto

RF-22 exige distinguir lançamento manual **autorizado** de **não autorizado**. Quem sabe
se alguém é organizador ou administrador é o pacote `usuario`, do Augusto.

O requisito tem duas metades, e elas pertencem a lugares diferentes.

**A primeira metade é nomear a operação.** Uma plataforma cujo vocabulário de permissão
não inclui "registrar frequência" tem um buraco: existe algo protegido que a identidade não
sabe nomear. Por isso `OperacaoProtegida.REGISTRAR_FREQUENCIA` **existe** no pacote do
Augusto. Criá-la teve o efeito que o `switch` exaustivo promete:

```text
Organizador.java:[18,16] the switch expression does not cover all possible input values
```

A compilação só voltou depois que o organizador declarou que pode registrar frequência.

**A segunda metade é obter a resposta aqui dentro.** E é aqui que importar `usuario`
seria ruim: o pacote `frequencia` passaria a depender da hierarquia inteira de usuário —
e, por transitividade, de tudo que ela venha a depender — para responder um booleano. Uma
mudança em `Perfil` recompilaria a frequência sem nenhuma razão de negócio.

### O que foi aplicado

Declaro no **meu** pacote o contrato mínimo de que preciso, e deixo que outra camada o
satisfaça:

```java
@FunctionalInterface
public interface AutorizacaoDeFrequencia {
    boolean podeLancarOuCorrigir(IdUsuario responsavelId);
}
```

`HistoricoDeFrequencia` o recebe no construtor e consulta antes de aceitar uma correção.

### Efeito observável

- **Zero acoplamento.** O pacote `frequencia` importa quatro tipos, todos de `comum`.
  Verifique:

  ```bash
  grep -rh "import br.ueg.eventos.dominio" \
    dominio/src/main/java/br/ueg/eventos/dominio/frequencia/ | sort -u
  ```

- **Os dois lados de RF-22 ficaram testáveis sem montar um usuário.**
  `Cenario.autorizacaoDoOrganizador()` e `Cenario.autorizacaoNegada()` são lambdas de uma
  linha. `correcaoSemAutorizacaoFalhaENaoAcrescentaNada` verifica que a recusa não deixa
  nada no histórico.
- **A ligação com o perfil é explícita e fica fora daqui.** A camada de aplicação preenche
  o contrato com `usuario -> usuario.podeExecutar(REGISTRAR_FREQUENCIA)`. O enum nomeia a
  operação; o contrato entrega a resposta.
- **A assinatura prevista no plano foi preservada:** `corrigir(RegistroDeFrequencia)`
  continua recebendo um argumento; a autorização entra por composição, não por parâmetro.

---

# Parte II — Refatorações relevantes (ROO-12)

## Refatoração 1 — De contador de vagas para conjunto de reservas identificadas

### O problema anterior

O diagrama 003 tinha `capacidadeMaxima: int` e `calcularVagasDisponiveis()` na
`Atividade`. A implementação natural é um contador:

```java
private int vagasUsadas;
public void reservar() {
    if (vagasUsadas >= capacidadeMaxima) throw new SemVagaDisponivel(...);
    vagasUsadas++;
}
```

Isso atende "não confirmar acima do limite" e **falha** em "repetição não consome vaga
extra", que é a terceira parte do critério mínimo de RF-14. A mesma requisição chegando
duas vezes — clique duplo, retry de rede — consome duas vagas, e o sistema não tem como
descobrir: o contador não guarda quem reservou.

### A alteração aplicada

A vaga passou a ter dono:

```java
private final Set<IdInscricao> reservas = new LinkedHashSet<>();

public void reservar(IdInscricao inscricaoId) {
    exigirIdentificador(inscricaoId);
    if (reservas.contains(inscricaoId)) return;
    if (!temVagaDisponivel()) throw new SemVagaDisponivel(...);
    reservas.add(inscricaoId);
}
```

A contagem deixou de ser um campo e passou a ser `reservas.size()` — não há duas fontes de
verdade para sincronizar.

### Efeito observável

- **Três testes que o contador não passaria:** `repetirMesmaReservaNaoConsomeOutraVaga`,
  `repetirAConfirmacaoNaoConsomeVagaExtra` e `liberarReservaInexistenteNaoAlteraAContagem`.
- **A fronteira do limite ficou explícita.** `ultimaVagaEhConfirmadaAntesDaRecusa` fixa que
  com limite 2 a segunda reserva é aceita e só a terceira é recusada — protege contra o
  erro de `>=` que desperdiçaria a última vaga de todo evento.
- **A regra saiu do pacote do Israell.** `programacao` não importa `inscricao`, e
  `inscricao` não importa `programacao`.

---

## Refatoração 2 — De `garantirImutabilidade()` para histórico somente acréscimo

### O problema anterior

```
class Presenca {
  - dataHora: Date
  - tipoMarcacao: String
  - origemOperacao: String
  - idResponsavel: String
  + garantirImutabilidade()
  + validarInscrito()
}
```

`garantirImutabilidade()` é uma contradição: se a classe fosse imutável, não haveria o que
garantir em tempo de execução. O método existe porque a classe é mutável e alguém precisa
lembrar de chamá-lo. E, sendo mutável, "corrigir uma presença" naturalmente vira
"sobrescrever os campos" — apagando o registro anterior, exatamente o risco listado no
mapa 001.

Além disso, `validarInscrito()` fazia a presença conhecer a inscrição.

### A alteração aplicada

Três mudanças ligadas:

1. **`Presenca` virou `RegistroDeFrequencia`, um `record`.** Imutável por construção; não
   há setter e não há método a esquecer de chamar.
2. **Surgiu o `HistoricoDeFrequencia`, somente acréscimo.** `corrigir` faz `add`, nunca
   `set` nem `remove`. Uma correção é um novo registro com autor, motivo e instante
   próprios; a marcação original permanece.
3. **`validarInscrito()` foi removido.** A pergunta "está inscrito?" é do pacote
   `inscricao`, e quem junta as duas respostas é o adaptador da camada de aplicação.

```java
public void corrigir(RegistroDeFrequencia correcao) {
    exigirRegistro(correcao);
    if (correcao.origem() != OrigemDaMarcacao.MANUAL) throw new ValorInvalido(...);
    if (!autorizacao.podeLancarOuCorrigir(correcao.responsavelId())) {
        throw new CorrecaoNaoAutorizada(...);
    }
    registros.add(correcao);
}
```

### Efeito observável

- **RN-12 ficou provada, não afirmada.**
  `correcaoManualPreservaRegistroAnteriorEAutoria` verifica que, depois da correção, o
  índice 0 continua sendo a leitura `QR_CODE` original e o índice 1 é a correção `MANUAL`,
  com responsável e motivo.
- **A correção muda a resposta sem reescrever o passado.**
  `correcaoManualMudaASituacaoSemApagarALeituraOriginal` mostra `ValidacaoManual`
  devolvendo `AUSENTE`, depois `PRESENTE`, com os dois registros ainda no histórico.
- **O histórico não vaza.** `registros()` devolve `List.copyOf`, e
  `registrosSaoDevolvidosSomenteParaLeitura` verifica que `clear()` lança
  `UnsupportedOperationException`.
- **`frequencia` não importa `inscricao`.** A remoção de `validarInscrito()` está medida
  pelo mesmo `grep` do padrão 2.

---

## Resumo

| Item | Tipo | Evidência |
|---|---|---|
| Strategy (`PoliticaDeFrequencia` + 3 implementações) | padrão | `calculaSituacaoConformePolitica` (10 casos parametrizados), `trocarAPoliticaNaoReescreveOsRegistros` |
| Porta (`AutorizacaoDeFrequencia`) | padrão | `correcaoSemAutorizacaoFalhaENaoAcrescentaNada`; 4 imports, todos de `comum`; enum do Augusto intocado |
| Contador de vagas → `Set<IdInscricao>` | refatoração | `repetirMesmaReservaNaoConsomeOutraVaga`, `repetirAConfirmacaoNaoConsomeVagaExtra`, `ultimaVagaEhConfirmadaAntesDaRecusa` |
| `garantirImutabilidade()` → `record` + histórico somente acréscimo | refatoração | `correcaoManualPreservaRegistroAnteriorEAutoria`, `correcaoManualMudaASituacaoSemApagarALeituraOriginal` |
