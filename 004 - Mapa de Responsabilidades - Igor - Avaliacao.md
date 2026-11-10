# 004 — Mapa de Responsabilidades: domínio de Avaliação (Igor)

Complemento ao documento `002 - Mapa de Responsabilidades`. Substitui o bloco "Avaliacao"
do diagrama 003 original da equipe, que era uma classe anêmica com três métodos.

Este mapa atualiza o `004 - Mapa de Responsabilidades - Avaliação.txt` de `Projeto01`,
que descrevia o subdomínio quando ele ainda vivia isolado em `projetoAlvo`. A diferença
está registrada na seção **"O que mudou na integração"**.

**Escopo do subdomínio:** coletar e consolidar feedback sobre uma atividade, desde a
montagem do questionário pelo organizador até a consolidação dos resultados.

**Requisitos cobertos:** RF-24, RF-25, RF-26, RF-27, RF-28.
**Regras de negócio:** RN-13, RN-14, RN-15, RN-17.
**Pacote:** `br.ueg.eventos.dominio.avaliacao`.

---

## QUESTIONARIO (raiz de agregado)

### O que a classe sabe?

- O seu título e as instruções de preenchimento;
- A política de identificação das respostas (identificada ou anônima);
- A política de edição — se bloqueia nova tentativa ou substitui a anterior;
- A janela em que aceita respostas;
- As suas perguntas, em ordem;
- A atividade que ele avalia, **pelo contrato `AtividadeAvaliavel`**;
- As submissões que já recebeu.

### O que a classe faz?

- Verifica se um participante é elegível, exigindo que esteja inscrito, tenha presença
  validada, esteja dentro da janela e não possua submissão válida anterior.
- **Informa qual condição falhou**, e não apenas que a operação foi recusada — é o que
  RF-26 pede ao exigir que o motivo seja apresentado.
- Trata a segunda tentativa bloqueando-a ou substituindo a anterior, conforme a sua
  configuração (RF-27).
- Consolida os resultados em quantidades, distribuições e comentários, omitindo a
  identificação dos autores quando a política for anônima (RF-28, RN-15).

### Quem ela conhece?

`AtividadeAvaliavel` (a fronteira), `Pergunta`, `Avaliacao`, `JanelaDeRespostas`,
`PoliticaDeEdicao`, `PoliticaDeIdentificacao`, `ResultadoDeElegibilidade` e
`ResultadoConsolidado`.

**Não conhece** `Atividade`, `Inscricao` nem `HistoricoDeFrequencia`.

---

## PERGUNTA (classe abstrata)

**Especializações:** `PerguntaTexto`, `PerguntaEscolhaUnica`, `PerguntaEscala`.

### O que a classe sabe?

O seu enunciado, se a resposta é obrigatória e os parâmetros do seu próprio tipo — as
opções válidas, no caso da escolha única; os limites, no caso da escala.

### O que a classe faz?

Valida a resposta em duas etapas: primeiro trata o caso "não respondeu", recusando quando
a pergunta é obrigatória; depois julga o formato específico do tipo.

A primeira etapa é comum a todos os tipos e mora na classe abstrata; a segunda é o ponto
de variação de cada especialização.

### Invariante protegida

Uma `Resposta` só existe se passou pela validação da pergunta que a originou.

---

## AVALIACAO

### O que sabe?

O participante, as respostas, o instante da submissão, a política de identificação
**vigente no momento do envio** e a sua situação.

### O que faz?

Apresenta-se de forma autossuficiente, sem precisar consultar o questionário.

### Invariante protegida

A política é **congelada no envio**. Se um dia a equipe permitir editar a política do
questionário, as submissões antigas continuarão respeitando o combinado no momento do
envio — que é o que RN-17 exige. As respostas saem imutáveis.

---

## POLITICA DE IDENTIFICACAO e POLITICA DE EDICAO

### O que fazem?

- `PoliticaDeIdentificacao` converte a identidade real do autor no texto apresentável. A
  variante anônima recebe o autor e simplesmente o descarta — quem chama não precisa
  decidir se pode passar a identidade, o que elimina a chance de acertar num lugar e
  errar em outro.
- `PoliticaDeEdicao` decide o que fazer com uma segunda submissão: bloquear ou substituir.
  É a "regra documentada" que RF-27 exige.

---

## RESULTADO DE ELEGIBILIDADE e MOTIVO DE INELEGIBILIDADE

### O que fazem?

Respondem à consulta de elegibilidade carregando, quando negativa, **o motivo**:
`NAO_INSCRITO`, `SEM_PRESENCA_VALIDADA` e demais motivos.

### Invariante protegida

Inelegível sempre traz motivo. Não existe recusa sem explicação.

---

## RESULTADO CONSOLIDADO e os RESUMOS

### O que fazem?

`ResultadoConsolidado` guarda o título do questionário, o título da atividade, a política,
o total de submissões válidas e os resumos por pergunta. `ResumoDaPergunta` tem uma
especialização por tipo: texto, escolha única e escala.

### Invariante protegida

Os resumos saem imutáveis, e **nenhuma identidade real aparece sob política anônima** —
verificado por um teste que varre o relatório inteiro.

---

## Fronteiras deste subdomínio

### Entradas — o que este domínio consome

| Entrada | De onde vem | Forma |
|---|---|---|
| `IdUsuario` | `dominio.comum`, compartilhado | objeto de valor |
| `ErroDeDominio`, `ValorInvalido` | `dominio.comum`, compartilhado | exceção base |
| Identificador e título da atividade | Israell, via `AtividadeAvaliavel` | interface |
| Veredito de inscrição | Rebeca, via `AtividadeAvaliavel.estaInscrito` | booleano |
| Veredito de presença | Rebeca, via `AtividadeAvaliavel.temPresencaValidada` | booleano |

**Este é o único pacote que depende do domínio do Israell**, e depende de
exatamente um tipo:

```bash
grep -rh "import br.ueg.eventos.dominio" \
  dominio/src/main/java/br/ueg/eventos/dominio/avaliacao/ | sort -u
```

devolve `comum.ErroDeDominio`, `comum.IdUsuario`, `comum.ValorInvalido` e
`programacao.AtividadeAvaliavel`.

Essa dependência é a inversão de dependência funcionando: a avaliação depende de uma
interface de quatro métodos, não das classes que a satisfazem.

### Saídas — o que este domínio publica

| Saída | Quem consome | Para quê |
|---|---|---|
| `Questionario.verificarElegibilidade(...)` | camada de aplicação | responder ao participante antes de ele preencher |
| `Questionario.responder(...)` | camada de aplicação | receber a submissão |
| `Questionario.consolidar()` | camada de aplicação | relatório do organizador (RF-28) |
| `ResultadoConsolidado` | camada de aplicação | projeção imutável do resultado |

### O que este subdomínio deliberadamente não faz

Não cadastra usuários, não define a programação, não confirma inscrição e não registra
presença. Ele consulta os vereditos por uma interface e não sabe como foram produzidos.

---

## O que mudou na integração

O subdomínio veio de `projetoAlvo`, onde vivia isolado. Três mudanças:

| Antes, no alvo isolado | Depois, no módulo compartilhado | Por quê |
|---|---|---|
| `avaliacao.IdParticipante` (texto próprio) | `comum.IdUsuario` (UUID compartilhado) | eliminar identificador duplicado |
| `avaliacao.AtividadeAvaliavel` (interface local, 3 métodos) | `programacao.AtividadeAvaliavel` (4 métodos, publicada por Israell) | o contrato passa a ser publicado por quem é dono da atividade |
| `PoliticaDeIdentificacao.IDENTIFICADA` devolvia o texto do identificador | devolve o UUID em texto | `IdUsuario` não guarda texto; o nome legível é resolvido na camada de aplicação |

O comportamento não regrediu: a suíte foi de 78 testes no alvo isolado para **83** no
módulo compartilhado. A variação está explicada item a item no relatório da Task 7 —
três testes que exercitavam o `IdParticipante` removido deram lugar a dois testes de
identidade do participante, e seis testes de contrato foram acrescentados.

---

## O que fica fora deste mapa, e onde foi parar

Este mapa cobre **só o módulo `dominio`** — é lá que vive regra de negócio. O que segue
precisou de orquestração, persistência ou criptografia, e por isso mora noutra camada. Nada
aqui está pendente: a coluna diz o arquivo onde cada item ficou. O item 10.1 exige que a
simplificação seja declarada; esta tabela é a declaração, e hoje ela declara também o destino.

| Item | Por que não é domínio | Onde está hoje |
|---|---|---|
| Implementação de produção de `AtividadeAvaliavel` | exige compor `Atividade`, `Inscricao` e `HistoricoDeFrequencia` | `GerenciarAvaliacao`, que monta o contrato a partir dos três repositórios |
| Persistência de questionário e submissões | infraestrutura | `AvaliacaoJdbc`, pela porta `AvaliacaoRepository` |
| Resolução do nome legível do autor | depende do `Usuario` do Augusto | `GerenciarAvaliacao`, sobre `UsuarioRepository`; o domínio guarda `IdUsuario` |

---

## Verificação

```bash
mvn -pl dominio "-Dtest=br.ueg.eventos.dominio.avaliacao.*Test" test
```

`BUILD SUCCESS`, **83 testes**, 0 falhas, 0 erros.
