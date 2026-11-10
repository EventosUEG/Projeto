# 06 — Roteiro de estudo

Ordem de leitura do projeto, com o que observar em cada parada e perguntas para
verificar se você entendeu. Sete etapas, entre 4 e 6 horas se você fizer os exercícios.

**Como usar:** leia na ordem. Cada etapa depende da anterior. Em cada uma, abra o
arquivo indicado ao lado deste roteiro e responda às perguntas *antes* de ler a resposta.

---

## Antes de começar

```bash
cd "D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe"
mvn verify
```

Deve terminar com `BUILD SUCCESS` e `Tests run: 203, Failures: 0`. Se não terminar, pare
aqui e resolva — estudar código que não roda é estudar suposições.

Depois, rode só a minha parte:

```bash
mvn -pl dominio "-Dtest=br.ueg.eventos.dominio.avaliacao.*Test" test
```

Deve dar **83 testes, 0 falhas**.

> No alvo isolado havia uma classe executável, `DemonstracaoAvaliacao`, que imprimia o
> cenário ponta a ponta antes de você abrir qualquer arquivo. Ela foi descartada — ver a
> nota no `01` — e a demonstração será refeita pela equipe, cobrindo os cenários
> integrados. O equivalente aqui é ler `ContratoAtividadeAvaliavelTest` primeiro: seis
> testes que mostram a elegibilidade funcionando contra os domínios reais dos colegas.


---

## Etapa 1 — De onde vêm as regras

**Leia:** [01-recorte-de-requisitos.md](01-recorte-de-requisitos.md)

Cinco requisitos funcionais e quatro regras de negócio. Todo o resto do projeto é
consequência deles.

**Observe:** os critérios de aceitação, não só os títulos. O RF-26 não diz apenas
"restringir" — diz *"motivo é apresentado"*. Metade das decisões de projeto vem dessa
segunda metade dos requisitos.

**Perguntas:**

1. Por que o RF-25 diz "ao menos" três tipos de resposta, e o que isso obriga no modelo?
2. O RF-27 aceita dois comportamentos opostos. Qual a consequência disso para o código?

<details>
<summary>Respostas</summary>

1. "Ao menos" significa que três é o piso, não o teto. O modelo precisa aceitar um quarto
   tipo sem reescrita — daí hierarquia de classes em vez de campo `tipo` com `switch`.
2. Dois comportamentos legítimos = ponto de variação = polimorfismo. Virou
   `PoliticaDeEdicao`, com duas constantes que implementam comportamentos diferentes.

</details>

---

## Etapa 2 — Os objetos de valor

**Leia, nesta ordem:** `IdUsuario.java` → `Opcao.java` → `EscalaNumerica.java` →
`JanelaDeRespostas.java`

São os arquivos mais simples do projeto e ensinam o padrão que se repete em todo o resto.

**Observe:** os quatro validam no construtor e não têm nenhum `set`. Depois de
construídos, é impossível que estejam errados. Repare que a validação **acompanha o
conceito**: quem sabe se uma escala é coerente é a própria escala.

**Rode:** `mvn -Dtest=ObjetosDeValorTest test`

**Perguntas:**

1. Por que `JanelaDeRespostas.contem()` existe, em vez de cada chamador comparar as datas?
2. Por que `IdUsuario` envolve uma `String` em vez de usar `String` direto?
3. `EscalaNumerica.contem(int)` é usado em dois lugares. Quais, e o que aconteceria se a
   comparação estivesse duplicada neles?

<details>
<summary>Respostas</summary>

1. Para que a comparação — com quatro negações e dois extremos inclusivos — exista num
   lugar só, testada uma vez. Duplicada, uma das cópias trocaria `isAfter` por
   `!isBefore` e excluiria quem responde no último minuto.
2. Por três motivos: valida (não aceita vazio), normaliza (remove espaços, evitando que o
   mesmo participante vire dois) e comunica intenção — `IdUsuario` diz o que é,
   `String` não diz nada.
3. Na validação (`PerguntaEscala.validarConteudo`) e na consolidação
   (`ResumoDeEscala`). Duplicada, um dia alguém mudaria a regra num lugar e o relatório
   passaria a contar valores que a validação rejeita.

</details>

---

## Etapa 3 — Polimorfismo e Template Method

**Leia, nesta ordem:** `Pergunta.java` → `PerguntaTexto.java` → `PerguntaEscala.java` →
`PerguntaEscolhaUnica.java`

Este é o coração do subdomínio. Se você entender só uma etapa deste roteiro, que seja
esta.

**Observe:**

- `validar` é `final` e **não** é abstrato. Ele trata nulo e obrigatoriedade, e só então
  chama `validarConteudo`, que é o abstrato. Esse é o Template Method.
- Cada subclasse tem dois métodos abstratos implementados: `validarConteudo` e
  `consolidar`. **O mesmo tipo varia em dois comportamentos diferentes** — é por isso que
  a hierarquia paga o seu custo. Com um campo `tipo`, seriam dois `switch` em arquivos
  distintos.
- `PerguntaEscala.validarConteudo` distingue "não é número" de "fora da faixa". Duas
  falhas diferentes precisam de mensagens diferentes.

**Exercício.** Acrescente um quarto tipo: `PerguntaSimNao`, com validação que aceite
apenas "Sim" ou "Não". Antes de escrever, responda: **quantos arquivos existentes você
vai precisar alterar?**

<details>
<summary>Resposta</summary>

Zero. Você cria `PerguntaSimNao extends Pergunta`, implementa os três métodos abstratos
e reaproveita `ResumoDeEscolhaUnica` para consolidar. Nem `Questionario`, nem `Avaliacao`,
nem `ResultadoConsolidado` mudam. Faça o exercício de verdade e confirme rodando
`mvn test` — os 83 testes continuam passando.

Esse número, zero, é a resposta concreta para "por que polimorfismo e não `switch`". Com
`switch`, seriam dois arquivos alterados, e o risco de achar um e esquecer o outro.

</details>

---

## Etapa 4 — Encapsulamento por visibilidade

**Leia, nesta ordem:** `Resposta.java` → `Avaliacao.java`

**Observe:** os construtores das duas classes **não têm modificador de acesso**. São
package-private. Isso significa que fora do pacote `dominio.avaliacao` é impossível
escrever `new Avaliacao(...)`.

Repare também em `Avaliacao.autor()`, que é package-private, enquanto
`autorApresentavel()` é público. A identidade real existe para a regra da RN-14 usar, mas
não é alcançável de fora.

**Perguntas:**

1. Se o construtor de `Avaliacao` fosse público, qual regra de negócio poderia ser
   furada, e como?
2. Por que `montarRespostas` é `static private` e roda antes de os campos serem
   atribuídos?
3. `Avaliacao` guarda `politicaVigente` copiada do questionário. Por quê, se poderia
   perguntar ao questionário quando precisasse?

<details>
<summary>Respostas</summary>

1. A RN-13. Alguém montando a tela escreveria `new Avaliacao(...)` direto e criaria uma
   submissão sem passar pela verificação de elegibilidade. Compilaria, os testes
   existentes passariam, e a falha só apareceria num dado estranho no relatório meses
   depois.
2. Porque se alguma resposta for inválida, a exceção sobe **antes** de o objeto existir.
   Não há estado parcialmente montado circulando. É a mesma ideia dos objetos de valor,
   aplicada a uma entidade.
3. RN-17. Se o questionário trocasse de anônimo para identificado, as submissões antigas
   — enviadas sob promessa de anonimato — passariam a exibir nomes. Congelando, uma
   mudança futura afeta só as submissões futuras. Ver D-A6 em
   [02-modelagem-e-decisoes.md](02-modelagem-e-decisoes.md).

</details>

---

## Etapa 5 — A raiz e a inversão de dependência

**Leia, nesta ordem:** `AtividadeAvaliavel.java` → `Questionario.java` →
`AtividadeFake.java` (em `src/test`)

**Observe:**

- `AtividadeAvaliavel` tem três métodos. Não tem `getPeriodo`, `getCapacidade`,
  `getLocal` — não porque a atividade não os tenha, mas porque a avaliação não precisa.
- **A interface está no meu pacote, não no do Israell.** Eu declaro o contrato de que
  preciso; ele o implementa. Isso inverte quem depende de quem.
- `AtividadeFake` tem vinte linhas e é o motivo de existirem 83 testes sem uma linha do
  código do Israell.
- Em `Questionario.responder`, leia o comentário sobre a ordem das três linhas.

**Perguntas:**

1. Se `Questionario` dependesse da classe `Atividade` diretamente, quantas classes de
   outros integrantes entrariam no subdomínio por transitividade?
2. Por que `verificarElegibilidade` devolve um objeto em vez de `boolean`?
3. Por que `perguntas()` devolve `Collections.unmodifiableList` em vez da lista?

<details>
<summary>Respostas</summary>

1. Pelo menos três: `Atividade`, e através dela `Inscricao` e `Presenca`. Provavelmente
   também `Evento` e `Participante`. O subdomínio deixaria de ser independente e não
   compilaria antes de os colegas terminarem.
2. RF-26: o motivo precisa ser apresentado. Com `boolean`, a interface teria que
   reimplementar as verificações para descobrir a causa, e a regra passaria a existir em
   dois lugares.
3. Porque devolver a lista real permitiria `questionario.perguntas().add(...)`, furando a
   RN-17 sem passar por `adicionarPergunta`, que é onde a regra é verificada. Testado em
   `listaDePerguntasEhSomenteLeitura`.

</details>

---

## Etapa 6 — Consolidação e privacidade

**Leia, nesta ordem:** `RespostaConsolidavel.java` → `ResumoDaPergunta.java` →
`ResumoDeEscala.java` → `Questionario.consolidar()` (o método)

**Observe:** o laço de `consolidar()` percorre as perguntas e chama
`pergunta.consolidar(...)`. Não existe um `if` sobre tipo, e mesmo assim cada pergunta
produz um resumo diferente.

Repare que `RespostaConsolidavel` guarda `String autorApresentavel`, não
`IdUsuario`. Quando a consolidação começa, a anonimização já aconteceu.

**Perguntas:**

1. Por que `ResumoDeEscala.media()` devolve `OptionalDouble` em vez de `double`?
2. Por que a contagem de `ResumoDeEscolhaUnica` inclui opções com zero votos?
3. Como o tipo de `RespostaConsolidavel.autorApresentavel` ajuda a cumprir a RN-15?

<details>
<summary>Respostas</summary>

1. Porque zero não é um valor possível numa escala de 1 a 5. Um relatório mostrando
   "média 0,00" levaria o organizador a concluir que a atividade foi péssima quando na
   verdade ninguém respondeu. Estado ausente modelado explicitamente — ROO-11.
2. Porque "ninguém marcou Ruim" é um resultado, não uma ausência de resultado. Omitir a
   linha esconde informação relevante.
3. Sendo `String` em vez de `IdUsuario`, a identidade real **não entra** no fluxo de
   consolidação. Não existe objeto do qual alguém pudesse extraí-la por engano. A
   privacidade não depende de alguém lembrar de aplicá-la; depende do tipo.

</details>

---

## Etapa 7 — Padrões, refatorações e a defesa oral

**Leia:** [04-padroes-e-refatoracoes.md](04-padroes-e-refatoracoes.md) e
[02-modelagem-e-decisoes.md](02-modelagem-e-decisoes.md)

O item 10.1 do documento de requisitos diz: *"a equipe deve conseguir explicar as
próprias decisões, inclusive trechos produzidos com apoio de IA ou bibliotecas"*. Esta
etapa é o treino para isso.

**Responda em voz alta, sem consultar:**

1. Por que a `Avaliacao` do diagrama 003 não funcionava?
2. Onde está o polimorfismo do projeto, e que problema ele resolveu?
3. Cite dois padrões de projeto usados e o que aconteceria sem cada um.
4. Cite duas refatorações e o efeito observável de cada uma.
5. Por que existe a interface `AtividadeAvaliavel`?
6. Como o projeto garante que uma avaliação não é criada sem verificar elegibilidade?

Se travar em alguma, volte à etapa correspondente. A pergunta 1 é a mais provável de cair
na banca, porque é a que liga o código ao critério central da disciplina.

---

## Etapa extra — Quebre o código de propósito

A melhor forma de confirmar que os testes valem alguma coisa é quebrá-los.

Faça **uma** alteração por vez, rode `mvn test`, veja qual teste falha e desfaça.

| Alteração | Teste que deve falhar |
|---|---|
| Em `Questionario.verificarElegibilidade`, troque a ordem: verifique a janela antes da inscrição | `informaOImpedimentoMaisRelevante` |
| Em `Questionario.responder`, mova a linha `submissaoValidaDe(...).ifPresent(...)` para antes do `new Avaliacao(...)` | `submissaoInvalidaNaoDerrubaAAnterior` |
| Em `Questionario.perguntas()`, devolva `perguntas` em vez de `unmodifiableList` | `listaDePerguntasEhSomenteLeitura` |
| Em `PoliticaDeIdentificacao.ANONIMA`, devolva `autor.valor()` | `anonimaNaoVazaIdentidadeEmLugarNenhum` |
| Em `ResumoDeEscala.formatar`, remova o `Locale.ROOT` | `formatacaoNaoDependeDaMaquina` (pode passar na sua máquina — pense por quê) |
| Em `Pergunta.validar`, remova a verificação de obrigatoriedade | `obrigatoriaRecusaVazio`, nos três tipos |

A última linha da tabela é a mais instrutiva: **um** teste quebrado revela **três** tipos
protegidos por **uma** implementação. É o Template Method mostrando o seu valor.

> A penúltima também ensina algo desconfortável: se a sua máquina estiver configurada em
> inglês, remover o `Locale.ROOT` pode não quebrar teste nenhum **para você**, e quebrar
> para o colega. Testes que dependem do ambiente são piores que testes ausentes, porque
> dão falsa confiança.

---

## Depois do roteiro

Quando terminar, o código está pronto para ser integrado ao repositório da equipe. O passo a
passo de git — branch, commit do teste vermelho, `push` e pull request — está em
`005 - Comandos GitHub - Igor.md`, na raiz, com os cinco incrementos na ordem em que devem
subir.
