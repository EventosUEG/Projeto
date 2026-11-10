# 04 — Padrões de projeto e refatorações

Este documento cobre, para a parte de Avaliação, o que as decisões **D-06**, **D-07** e
**D-08** do item 8.2 exigem, e produz a evidência dos critérios **ROO-10** (ao menos dois
padrões aplicados e justificados) e **ROO-12** (ao menos duas refatorações relevantes).

> **Regra de ouro do item 10:** *"Não se exige complexidade artificial: abstrações e
> padrões só recebem crédito quando resolvem um problema demonstrável."* E, no ROO-10:
> *"nomear padrão sem efeito no projeto não conta como evidência."* Por isso cada padrão
> abaixo vem com o problema concreto que ele resolveu e o que aconteceria sem ele.

---

# Parte I — Padrões de projeto (ROO-10, D-07)

## Padrão 1 — Template Method, em `Pergunta`

### O problema concreto

Todo tipo de pergunta precisa fazer duas coisas ao validar uma resposta:

1. tratar o caso "não respondeu" — nulo, string vazia, só espaços — recusando se a
   pergunta for obrigatória e aceitando se for opcional;
2. julgar o formato específico daquele tipo.

O passo 1 é **idêntico** nos três tipos. Se cada subclasse implementasse `validar`
inteiro, o passo 1 apareceria três vezes. Três cópias da mesma regra é uma que vai
divergir — e a que divergir provavelmente esquecerá o `null`, produzindo
`NullPointerException` em produção em vez de mensagem de erro.

### A solução

```java
public final void validar(String conteudo) {      // final: ninguém sobrescreve
    String texto = normalizar(conteudo);

    if (texto.isEmpty()) {
        if (obrigatoria) {
            throw new RespostaInvalida(this, "a resposta é obrigatória");
        }
        return;
    }

    validarConteudo(texto);                        // passo variável
}

protected abstract void validarConteudo(String conteudo);
```

O esqueleto invariante fica na superclasse; só o passo que varia é abstrato. `final`
impede que uma subclasse "melhore" o método e quebre a garantia.

### Efeito verificável

`PerguntaTest.Obrigatoriedade` roda os mesmos testes contra os três tipos. Os três
passam, e **nenhum deles implementa obrigatoriedade**. Um quarto tipo de pergunta herda o
comportamento correto sem escrever uma linha — o subtipo recebe `conteudo` já normalizado
e garantidamente não vazio.

### Alternativa descartada

Um método utilitário `ValidadorDeResposta.validar(pergunta, conteudo)` chamado por cada
subclasse. Funcionaria, mas depende de cada subclasse *lembrar* de chamá-lo. Template
Method torna impossível esquecer.

---

## Padrão 2 — Strategy, em `PoliticaDeEdicao` e `PoliticaDeIdentificacao`

### O problema concreto

O RF-27 descreve, no próprio critério de aceitação, dois comportamentos legítimos:
*"nova tentativa é bloqueada **ou** atualiza a resposta, conforme regra documentada"*.
O requisito **é** um ponto de variação.

Na anonimização o risco é maior. Sem Strategy, cada lugar que exibisse uma resposta
precisaria de:

```java
String autor = questionario.isAnonimo() ? "Anônimo" : avaliacao.autor().valor();
```

Cada lugar novo é uma chance de esquecer. Esquecer significa **vazar a identidade de
quem respondeu anonimamente** — RN-15 e RNF-08 violados, e uma quebra de confiança que
não se conserta com um patch.

### A solução

```java
public enum PoliticaDeIdentificacao {
    IDENTIFICADA { public String apresentarAutor(IdUsuario a) { return a.valor().toString(); } },
    ANONIMA      { public String apresentarAutor(IdUsuario a) { return "Anônimo"; } };

    public abstract String apresentarAutor(IdUsuario autor);
}
```

A política ANÔNIMA recebe o autor e o descarta. Isso é deliberado: quem chama não decide
nada, então não tem como decidir errado.

### Efeito verificável

`ConsolidacaoTest.anonimaNaoVazaIdentidadeEmLugarNenhum` gera o relatório completo e
verifica que nenhum dos e-mails aparece em lugar nenhum do texto. Note que o teste
inspeciona a saída inteira, não um campo — é a única forma de provar que não houve
vazamento.

### O reforço que o tipo dá

`RespostaConsolidavel` guarda `String autorApresentavel`, não `IdUsuario`. Quando a
consolidação começa, a anonimização **já aconteceu**. Não existe, no código de
consolidação, objeto do qual se pudesse extrair a identidade real. A privacidade não
depende de alguém lembrar de aplicá-la — depende do tipo.

### Por que enum e não interface

Conjunto fechado, sem estado próprio. Enum dá comparação, listagem e serialização de
graça. Se surgir política parametrizada — *"edição permitida por 24h"* —, aí promove-se
para interface. Registrar a fronteira faz parte da justificativa.

---

## Padrão 3 — Factory Method, em `Questionario.responder`

### O problema concreto

A RN-13 — *"somente participante inscrito e com presença validada pode avaliar"* — só
vale se **não houver caminho alternativo** para criar uma submissão. Com construtor
público em `Avaliacao`, alguém montando a tela às pressas escreveria
`new Avaliacao(...)` e furaria a regra. O código compilaria, os testes existentes
passariam, e a falha só apareceria quando alguém reparasse em um dado estranho no
relatório.

### A solução

Construtor de `Avaliacao` com visibilidade de pacote. O único caminho público é:

```java
public Avaliacao responder(IdUsuario participante,
                           List<RespostaInformada> respostas,
                           LocalDateTime momento) {
    // ... verifica elegibilidade, lança se não for elegível ...
    Avaliacao nova = new Avaliacao(this, participante, respostas, momento);
    submissaoValidaDe(participante).ifPresent(politicaDeEdicao::aplicarSobre);
    submissoes.add(nova);
    return nova;
}
```

### Efeito verificável

Não há teste que "prove" isso — a evidência é que **o código não compila** se você tentar
criar uma `Avaliacao` de fora do pacote. É a forma mais forte de garantia que existe:
mais forte que um teste, porque não depende de alguém ter escrito o teste.

### A ordem das três linhas

Vale destacar porque é o tipo de detalhe que passa despercebido e vira bug.

A nova submissão é construída **antes** de a anterior ser marcada como substituída. A
construção valida as respostas e pode lançar. Se a anterior fosse aposentada primeiro,
uma submissão inválida deixaria o participante **sem nenhuma resposta válida**: a antiga
aposentada, a nova nunca criada.

Coberto por `QuestionarioSubmissaoTest.submissaoInvalidaNaoDerrubaAAnterior`.

---

## Resumo dos padrões

| Padrão | Onde | Problema que resolve | O que aconteceria sem ele |
|---|---|---|---|
| Template Method | `Pergunta.validar` | Regra comum repetida em 3 subclasses | Uma delas esqueceria o `null` |
| Strategy | `PoliticaDeEdicao`, `PoliticaDeIdentificacao` | Variação exigida pelo RF-27 e pela RN-15 | `if` espalhado; vazamento de identidade |
| Factory Method | `Questionario.responder` | Caminho alternativo furaria a RN-13 | Submissão criada sem verificar elegibilidade |

O mínimo exigido pelo ROO-10 é dois. São três, e nenhum foi acrescentado depois para
preencher o requisito — os três resolvem problemas que apareceram durante a modelagem.

---

# Parte II — Refatorações (ROO-12, D-08)

O ROO-12 pede *"ao menos duas refatorações relevantes"*, e o protocolo de quinta pede
*"comparar o problema do código anterior com o efeito observável da nova solução"*.

---

## Refatoração 1 — De `conteudoResposta: String` para composição

### Antes

```java
class Avaliacao {
  private String conteudoResposta;   // "5;Sim;Poderia ter mais tempo"
  private Date dataSubmissao;
}
```

### O problema observável

Com as respostas concatenadas numa string:

- **Consolidar é impossível sem reparsear.** Contar quantos deram nota 5 exige quebrar a
  string, saber que a nota é o campo 0 e converter. Se uma resposta de texto contiver
  ponto e vírgula, a quebra sai errada e ninguém percebe.
- **Não há validação por pergunta.** A string aceita `"9;Talvez;"` numa escala de 1 a 5.
- **Reordenar as perguntas corrompe o histórico inteiro**, porque a posição na string é o
  único vínculo com a pergunta.

### Depois

`Avaliacao` compõe uma lista de `Resposta`, e cada `Resposta` aponta para a sua
`Pergunta`.

### O efeito observável

| Antes | Depois |
|---|---|
| Contar notas exigia parsear string | `ResumoDeEscala` conta direto |
| `"9"` numa escala de 1 a 5 era aceito | `RespostaInvalida` com mensagem |
| Reordenar perguntas corrompia tudo | O vínculo é a referência, não a posição |

Testes que provam: `ConsolidacaoTest.escalaApuraDistribuicaoEMedia`,
`AvaliacaoTest.respostaInvalidaImpedeASubmissao`.

---

## Refatoração 2 — Extração de `JanelaDeRespostas`

### Antes

```java
class Questionario {
  private LocalDateTime inicioDasRespostas;
  private LocalDateTime fimDasRespostas;
}
```

E, em cada lugar que precisasse saber se estava aberto:

```java
if (!momento.isBefore(inicioDasRespostas) && !momento.isAfter(fimDasRespostas)) { ... }
```

### O problema observável

- **Nada impedia `fim` anterior a `inicio`.** Um questionário assim nunca aceitaria
  resposta, e o organizador não receberia aviso nenhum na criação — descobriria pelo
  silêncio dos participantes.
- **A comparação com quatro negações aparecia em vários lugares.** É fácil escrever
  `isBefore` onde deveria ser `!isAfter` e excluir o instante de fechamento sem
  perceber — um erro que só aparece para quem responde no último minuto.

### Depois

```java
public record JanelaDeRespostas(LocalDateTime inicio, LocalDateTime fim) {
    public JanelaDeRespostas {
        if (!fim.isAfter(inicio)) {
            throw new ValorInvalido("O fim da janela deve ser posterior ao início...");
        }
    }
    public boolean contem(LocalDateTime momento) { ... }
}
```

### O efeito observável

| Antes | Depois |
|---|---|
| Janela invertida era criada em silêncio | `ValorInvalido` na construção |
| Comparação repetida, sujeita a erro | Um método, testado uma vez |
| Extremos ambíguos | `incluiExtremos` documenta e garante |

Testes: `ObjetosDeValorTest.JanelaDeRespostasTest`, seis casos.

O mesmo raciocínio produziu `EscalaNumerica` — dois inteiros soltos permitiriam uma
escala de 5 a 1.

---

## Refatoração 3 — De `boolean` para `ResultadoDeElegibilidade`

### Antes

```java
public boolean podeResponder(IdUsuario participante, LocalDateTime momento)
```

### O problema observável

O RF-26 exige que o motivo seja apresentado. Com `boolean`, a única saída seria a
interface reimplementar as verificações para descobrir a causa — a regra passaria a
existir em dois lugares, e um deles ficaria para trás na primeira mudança.

### Depois

`ResultadoDeElegibilidade` com `elegivel()` e `Optional<MotivoDeInelegibilidade>`, mais
`MotivoDeInelegibilidade` com a explicação em português pronta para exibição.

### O efeito observável

Antes, a tela mostraria "não foi possível enviar". Agora mostra *"Sua presença nesta
atividade ainda não foi validada."* — e a demonstração exibe **quatro** recusas
diferentes, cada uma com a sua orientação.

Testes: `QuestionarioElegibilidadeTest`, nove casos.

---

## Resumo das refatorações

| # | Refatoração | Problema anterior | Efeito observável |
|---|---|---|---|
| 1 | String → composição de `Resposta` | Consolidação exigia parsear texto | Contagem direta, validação por pergunta |
| 2 | Dois campos → `JanelaDeRespostas` | Janela invertida passava batido | Recusa na construção; comparação num lugar só |
| 3 | `boolean` → `ResultadoDeElegibilidade` | Motivo da recusa se perdia | RF-26 atendido com quatro mensagens distintas |

O mínimo exigido são duas. São três, todas com antes/depois demonstrável.

---

# Parte III — Contribuição para a decisão D-06

A D-06 pede a *"modelagem das políticas configuráveis de inscrição, frequência, avaliação
e certificado, com alternativas consideradas"*. A parte de **avaliação** dessa decisão:

**Alternativas consideradas:**

| Alternativa | A favor | Contra |
|---|---|---|
| Campos booleanos no questionário (`anonimo`, `permiteEdicao`) | Simples de escrever e persistir | `if` espalhado; risco de vazar identidade; RF-27 vira condicional |
| Enum com comportamento (**escolhida**) | Decisão num lugar só; sem `if` no chamador; extensível | Uma política parametrizada exigiria promover para interface |
| Interface + classes de estratégia | Máxima flexibilidade | Complexidade sem problema que a justifique hoje — o item 10 desaconselha |

**Decisão:** enum com método abstrato, para as duas políticas de avaliação.

**Impacto nas frentes exigidas pelo item 6.1:**

- **Modelagem:** o ponto de variação fica explícito no modelo, não escondido em
  condicional.
- **Integração:** persistir é gravar o nome da constante; nenhum mapeamento especial.
- **Testes:** cada política é testável isoladamente; `QuestionarioSubmissaoTest` cobre as
  duas de `PoliticaDeEdicao`.
- **Execução:** custo zero — despacho de método comum.

**Consequência:** se a equipe adotar o mesmo formato para as políticas de inscrição
(Rebeca) e de frequência (Israell), o projeto ganha uma linguagem uniforme para
configurabilidade, e a D-06 vira uma decisão só em vez de quatro soluções diferentes.
Vale propor na orientação de quinta.
