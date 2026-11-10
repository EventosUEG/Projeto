# 02 — Modelagem e decisões

Como cheguei de um requisito escrito em português a um conjunto de classes, e por que
cada responsabilidade ficou onde ficou. Este é o documento para levar à orientação de
quinta-feira: o item 9.1 do protocolo pede *"uma decisão de POO da semana: responsabilidade
movida, invariante protegida, abstração criada/removida ou acoplamento reduzido"*.

---

## 1. O ponto de partida: uma classe anêmica

O diagrama 003 da equipe trazia:

```
class Avaliacao {
  - conteudoResposta: String
  - dataSubmissao: Date
  + validarFormato()
  + verificarElegibilidade()
  + bloquearMultiplasTentativas()
}
```

Parece razoável até você tentar responder três perguntas com ela.

**Como um `conteudoResposta: String` guarda as respostas de um questionário de oito
perguntas?** Concatenando com ponto e vírgula? Serializando JSON dentro de uma string?
Qualquer resposta a essa pergunta é uma forma de esconder estrutura dentro de texto —
e a partir daí ninguém consegue contar quantas pessoas deram nota 5 sem reparsear.

**Como `validarFormato()` valida três tipos diferentes?** Só sabendo qual é o tipo, o
que exige um `switch` — e o RF-25 diz "ao menos" três tipos, então esse switch cresce.

**Como `bloquearMultiplasTentativas()` funciona?** Uma submissão isolada não conhece as
outras submissões do mesmo participante. Ela não tem a informação necessária para
decidir.

O documento de requisitos antecipa exatamente esse problema. Página 3, critério central:

> *"Uma solução visualmente completa, mas procedural, anêmica ou excessivamente
> concentrada em controladores e serviços, não demonstra o objetivo principal de POO II."*

E a página 12, no ROO-01, pede *"evitar classes que sejam apenas recipientes de dados"*.

---

## 2. O critério que usei para dividir

Uma regra só, aplicada consistentemente:

> **A responsabilidade mora no objeto que possui a informação necessária para
> decidi-la.**

Não é "o que parece mais organizado" nem "o que tem menos classes". É uma pergunta
verificável: *quem sabe o suficiente para responder isso?*

Aplicando às três responsabilidades da `Avaliacao` original:

| Responsabilidade | Quem tem a informação? | Para onde foi |
|---|---|---|
| Validar o formato da resposta | A **pergunta** define o formato que aceita. A submissão não sabe. | `Pergunta.validar` |
| Bloquear múltiplas tentativas | O **questionário** guarda todas as submissões. Uma submissão não conhece as outras. | `Questionario.verificarElegibilidade` |
| Verificar elegibilidade | Depende da **atividade** (inscrição e presença). O questionário é quem conhece a atividade. | `Questionario.verificarElegibilidade` |

O que sobra na `Avaliacao` é o que ela de fato é: **o registro do que alguém respondeu,
quando, sob qual política**. Uma classe pequena, mas não anêmica — ela garante que toda
obrigatória foi respondida, congela a política de identificação e controla a própria
transição de situação.

### O efeito colateral que justifica tudo

Antes, a `Avaliacao` precisaria conhecer `Inscricao` e `Presenca` para apurar
elegibilidade. Depois da reorganização, **o subdomínio inteiro tem uma única dependência
externa**: a interface `AtividadeAvaliavel`, com três métodos.

Isso não é elegância abstrata. É o que me permitiu escrever 83 testes e uma demonstração
funcionando sem que uma linha do código do Israell, da Rebeca ou do Augusto existisse.

---

## 3. As classes que apareceram

Quatro, onde o mapa 002 previa uma:

| Classe | O que é | Por que precisou existir |
|---|---|---|
| `Questionario` | O instrumento: título, perguntas, políticas, janela | RF-24 pede questionário **configurável** |
| `Pergunta` (abstrata) | Uma pergunta e o formato que ela aceita | RF-25 pede três tipos com validações distintas |
| `Avaliacao` | Uma submissão completa de um participante | O conceito original, agora com escopo definido |
| `Resposta` | O que foi respondido para **uma** pergunta | Sem ela, `Avaliacao` volta a ser uma string |

> **Como explicar isso à equipe.** A divisão de trabalho de 01/09 foi por subdomínio,
> não por arquivo — o Augusto ficou com quatro classes, a Rebeca com duas. "Igor →
> Avaliacao.java" era um apelido para "Igor → a parte de avaliação". Quatro classes não
> é ampliar escopo; é o que o escopo combinado exige para não sair anêmico.

---

## 4. Decisões registradas

### D-A1 — `Pergunta` como hierarquia, não como campo `tipo`

**Alternativa considerada:** um campo `String tipo` e um `switch` na validação.

**Por que foi descartada:** a validação não é o único lugar que depende do tipo. A
consolidação (RF-28) também: texto vira lista de comentários, escolha vira contagem por
opção, escala vira distribuição com média. Com `switch`, seriam **dois** switches, em
arquivos diferentes, com os mesmos casos. Acrescentar "múltipla escolha" exigiria achar
os dois. Um dia alguém acha só um.

**Decisão:** classe abstrata `Pergunta` com `validarConteudo` e `consolidar` abstratos.

**Efeito verificável:** `Questionario.consolidar()` não contém nenhum `if` sobre tipo, e
`ConsolidacaoTest.cadaTipoProduzOSeuResumo` prova que cada tipo produz o resumo certo
mesmo assim. Um quarto tipo de pergunta é uma classe nova e zero alterações.

---

### D-A2 — `verificarElegibilidade` devolve objeto, não `boolean`

**Alternativa considerada:** `boolean podeResponder(...)`.

**Por que foi descartada:** o critério de aceitação do RF-26 exige que **o motivo seja
apresentado**. Com `boolean`, a interface receberia `false` e teria que descobrir a causa
sozinha — reimplementando as verificações do lado de fora. A regra passaria a existir em
dois lugares, e um deles ficaria desatualizado.

**Decisão:** `ResultadoDeElegibilidade` com `elegivel()` e
`Optional<MotivoDeInelegibilidade> motivo()`.

**Detalhe importante — por que dois métodos e não só a exceção:** há um caso de uso
legítimo em que a inelegibilidade não é erro: a tela que decide se exibe o botão
"responder". *Perguntar* é diferente de *tentar*. `verificarElegibilidade` pergunta e
devolve; `responder` tenta e lança. As duas usam a mesma apuração, então não podem
divergir — e `QuestionarioElegibilidadeTest.verificarEResponderConcordam` verifica isso.

---

### D-A3 — A ordem das verificações de elegibilidade

Não é arbitrária: vai do impedimento mais permanente para o mais circunstancial.

1. `NAO_INSCRITO` — precisa se inscrever
2. `SEM_PRESENCA_VALIDADA` — precisa que validem sua presença
3. `FORA_DA_JANELA_DE_RESPOSTAS` — precisa esperar ou já perdeu o prazo
4. `JA_RESPONDIDO` — já fez o que podia

Um visitante não inscrito, tentando responder depois do prazo, recebe "você não está
inscrito" — e não "o questionário está fechado", que seria enganoso: mesmo aberto ele não
poderia responder. Testado em `informaOImpedimentoMaisRelevante`.

---

### D-A4 — Políticas como enum com comportamento (Strategy)

**Alternativa considerada:** `boolean permiteEdicao` e `boolean anonimo` no questionário,
com `if` onde fosse preciso.

**Por que foi descartada:** o `if` da anonimização apareceria em todo lugar que exibisse
uma resposta. Cada lugar novo é uma chance de esquecer, e esquecer significa **vazar a
identidade de quem respondeu anonimamente** — violação da RN-15 e do RNF-08.

**Decisão:** `PoliticaDeIdentificacao` e `PoliticaDeEdicao` como enums com método
abstrato.

**Por que enum e não interface com classes separadas:** as estratégias são um conjunto
fechado e sem estado próprio. Enum entrega isso com comparação, listagem e serialização
de graça. Se a equipe precisar de uma política parametrizada — *"permite edição até 24h
após o envio"* —, aí vale promover para interface. Registrar essa fronteira é parte do
que o ROO-10 exige: padrão aplicado onde resolve problema, não por ornamento.

---

### D-A5 — Construtores com visibilidade de pacote

`Avaliacao` e `Resposta` têm construtor **package-private**. Não existe
`new Avaliacao(...)` possível fora do domínio.

**Por quê:** a RN-13 só vale se não houver caminho alternativo. Se o construtor fosse
público, alguém — em três meses, com pressa, montando a tela — criaria uma avaliação
direto e furaria a regra sem perceber. Com visibilidade de pacote, **o compilador
recusa**.

É o que o documento 004 descreve: *"só se deixa criar após confirmar com o Questionário
que o participante é elegível"*. A garantia não é um comentário pedindo cuidado.

**Consequência aceita:** todas as classes do subdomínio ficam no mesmo pacote. Vinte e
poucos arquivos em `dominio.avaliacao`. É o preço de usar o pacote como fronteira de
encapsulamento, e vale — de fora, só existe o que é `public`, e o que é público é
exatamente o que faz sentido usar.

---

### D-A6 — A política de identificação é congelada na submissão

`Avaliacao.politicaVigente` é copiada do questionário no envio e nunca muda.

**Por quê (RN-17):** se o organizador trocasse o questionário de anônimo para
identificado depois de trinta pessoas terem respondido, aquelas trinta respostas —
enviadas sob promessa de anonimato — passariam a exibir os nomes. Alteração silenciosa de
registro histórico, mais quebra de confiança com quem respondeu.

**Honestidade sobre o estado atual:** hoje o campo do questionário é `final`, então a
política não *pode* ser trocada. O congelamento ainda vale por dois motivos. Primeiro, a
submissão fica autossuficiente: ela sabe se apresentar sem consultar ninguém. Segundo, se
a equipe decidir permitir edição do questionário, as submissões antigas já estão
protegidas. É o mesmo princípio de uma nota fiscal, que guarda a alíquota da data da
venda em vez de consultar a tabela atual.

---

### D-A7 — `LocalDateTime` e a RN-20

A RN-20 exige considerar o fuso definido para o evento. O domínio usa `LocalDateTime` —
horário local do evento, já resolvido.

**Justificativa:** fuso é uma preocupação de **fronteira**. Quem recebe a requisição HTTP
sabe em que fuso o cliente está e em que fuso o evento acontece; converte ali e entrega
ao domínio um horário sem ambiguidade. Colocar `ZonedDateTime` no domínio espalharia a
conversão por todas as regras, e cada regra teria que lembrar de aplicá-la.

**Pendência a combinar:** quem define o fuso do evento é o Augusto (classe `Evento`).
Precisa estar acordado antes da integração.

---

### D-A8 — Exceções não verificadas

Todas as exceções herdam de `ErroDeDominio extends RuntimeException`.

**Alternativa considerada:** exceções verificadas (`extends Exception`).

**Por que foi descartada:** obrigaria toda assinatura do domínio a declarar `throws`,
empurrando o tratamento para lugares que não têm como decidir nada. Violação de
invariante não é situação para "tratar e continuar" — é a operação não podendo acontecer.

**Como a camada de aplicação usa:** `catch (ErroDeDominio e)` num ponto só, traduzindo
para resposta HTTP 4xx com `e.getMessage()`. As mensagens já estão em português e
prontas para exibição, o que é o RNF-07.

---

### D-A9 — `Pergunta` não guarda a própria ordem

O documento 004 diz que a pergunta sabe *"a sua ordem dentro do questionário"*. Não
implementei assim.

**Por quê:** um campo `int ordem` criaria duas fontes de verdade — o campo e a posição na
lista do `Questionario`. Elas divergiriam na primeira reordenação, e aí nenhuma das duas
seria confiável. **A lista é a ordem.**

---

### D-A10 — `Pergunta` não é objeto de valor

Duas perguntas com o mesmo enunciado, no mesmo questionário, são duas perguntas
diferentes, cada uma com as suas respostas. `equals` por conteúdo seria errado: a
comparação correta é por identidade, o padrão do Java.

Vale registrar porque o ROO-03 pede critério — *"quando identidade não for necessária"* —
e não uso indiscriminado de `record`. Saber onde **não** usar objeto de valor é parte da
evidência.

---

## 5. A fronteira com o subdomínio do Israell

Preciso de duas coisas da `Atividade`:

```java
public interface AtividadeAvaliavel {
    String titulo();
    boolean estaInscrito(IdUsuario participante);
    boolean temPresencaValidada(IdUsuario participante);
}
```

**O que o Israell faz:** `class Atividade implements AtividadeAvaliavel`, respondendo às
três a partir do que ele já tem. O vínculo `Atividade → Questionario` (0..1) fica do lado
dele.

**Por que a interface está do meu lado e não do dele:** eu declaro o contrato de que
preciso; ele o implementa. A dependência aponta para a abstração, não para a classe
concreta — é o "D" de SOLID aplicado a uma fronteira real entre duas pessoas da equipe.
O ganho prático é que nenhum de nós dois trava esperando o outro.

---

## 6. Pendências da equipe

Duas decisões que não são minhas e travam parte do comportamento:

### Presença PARCIAL habilita avaliar?

O RF-23 fala em "calcular a situação de presença conforme a regra da atividade", o que
sugere mais de dois estados. A RN-13 diz "presença validada", sem definir se parcial
conta.

**Como o código está preparado:** a decisão vive inteiramente em
`Atividade.temPresencaValidada`, do lado do Israell. Qualquer que seja a resposta,
**este subdomínio não muda**.

### Existe prazo para responder depois do fim da atividade?

Hoje a `JanelaDeRespostas` é definida livremente pelo organizador. Se a equipe decidir
uma regra geral — "até 7 dias após o encerramento" —, ela entra como valor padrão na
criação do questionário, não como nova regra no domínio.

---

## 7. O que eu levaria à orientação de quinta

Seguindo o protocolo do item 9.1, na ordem:

1. **Meta da semana e requisito:** RF-24 a RF-28, subdomínio de Avaliação.
2. **Incremento executando:** `ContratoAtividadeAvaliavelTest` — a elegibilidade de CA-06 contra `Atividade`, `Inscricao` e `HistoricoDeFrequencia` reais. (No alvo isolado este papel era da classe executável `DemonstracaoAvaliacao`, descartada por decisão da equipe — ver a nota no `01`.)
3. **Caminho válido e tratamento de erro:** a demonstração mostra os dois; são seis
   recusas diferentes, cada uma com a sua mensagem.
4. **Teste relevante:** `submissaoInvalidaNaoDerrubaAAnterior` — explica por que a ordem
   das três linhas em `Questionario.responder` importa.
5. **Decisão de POO da semana:** três responsabilidades movidas da `Avaliacao` (D-A1,
   D-A2), com o acoplamento externo caindo de três classes para uma interface.
6. **Comparação antes/depois:** o `conteudoResposta: String` do diagrama 003 versus a
   composição atual — ver [04-padroes-e-refatoracoes.md](04-padroes-e-refatoracoes.md).
