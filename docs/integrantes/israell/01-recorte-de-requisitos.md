# 01 — Recorte de requisitos: atividade, programação e agenda

O que a minha parte precisa atender. O texto da coluna "Obrigação" vem de
`001 - Mapa de Entregas por Integrante.md`, que consolidou o documento
`000 - Descrições do Projeto` v1.1. A coluna de interpretação é minha leitura, e é o
que virou código.

---

## Requisitos funcionais de responsabilidade direta

| ID | Obrigação | Prio | Critério mínimo |
|---|---|---|---|
| **RF-05** | Cadastrar atividades de diferentes tipos, sem categoria acadêmica fixa | M | palestra, oficina e tipo criado pela equipe usam o mesmo fluxo, sem cadeia de `if` por tipo |
| **RF-06** | Organizar atividades por trilha, categoria ou espaço | M | agrupamento e filtro por classificação; categoria ausente tratada conforme decisão |
| **RF-07** | Cadastrar horários e locais detectando conflitos | M | conflito relevante bloqueado ou alertado de forma uniforme e documentada |
| **RF-08** | Vincular pessoas com papéis configurados | M | palestrante, apresentador e responsável; foto ausente não bloqueia |
| **RF-09** | Consultar programação com ao menos três filtros combináveis | M | filtros por data, trilha e tipo combinados, mais local/horário quando informado |
| **RF-11** | Exibir programação e pessoas em destaque no backend público | M | somente atividade de evento publicado; pessoa sem foto aparece normalmente |
| **RF-16** | Participante seleciona atividades de interesse | M | seleção válida entra na agenda sem duplicidade |
| **RF-17** | Agenda pessoal em ordem cronológica | M | somente atividades escolhidas ou inscritas, com data, horário e local |
| **RF-18** | Alertar ou impedir atividades conflitantes | M | conflito explicado; agenda permanece inalterada após rejeição |

Os nove são **M (obrigatórios)**.

---

## O que eu li em cada um

### RF-05 — "sem categoria acadêmica fixa" é uma proibição de desenho

O requisito não pede só que existam vários tipos: ele proíbe que a lista seja fechada. O
risco de reprovação é nomeado no mapa 001: *"criar uma subclasse sem comportamento para
cada tipo de atividade"*.

A leitura que virou código: se `PalestraAtividade` e `OficinaAtividade` só diferem pelo
texto do tipo, elas não são tipos diferentes — são o mesmo tipo com um valor diferente.
Por isso `TipoDeAtividade` é um objeto de valor sobre texto normalizado:

```java
new TipoDeAtividade("Palestra")
new TipoDeAtividade("Oficina")
new TipoDeAtividade("Mostra de Software")   // criado pela equipe, mesmo fluxo
```

O teste `tipoConfiguradoNaoDependeDeEnumFechado` cria um tipo que ninguém previu e o usa
sem nenhuma alteração de código. Se `TipoDeAtividade` fosse um `enum`, esse teste seria
impossível de escrever sem recompilar.

**Um enum teria sido mais seguro contra erro de digitação**, e essa é a troca aceita e
registrada: o requisito pede extensibilidade sem recompilação, e o preço é que
`"Oficna"` é um tipo válido. A normalização (`trim`) reduz o problema; a validação do
catálogo de tipos permitidos, se a equipe quiser uma, é assunto da camada de aplicação.

### RF-06 — "trilha, categoria **ou** espaço" e a categoria opcional

O critério mínimo diz "categoria ausente tratada conforme decisão". A decisão é:

> **Trilha é obrigatória; categoria é opcional; local é obrigatório.**

Toda atividade acontece em algum lugar e pertence a alguma trilha do evento. Categoria é
uma classificação secundária — nem todo evento a usa. `Atividade.categoria()` devolve
`Optional<Categoria>`, e não `null`: quem consome é obrigado pelo compilador a decidir o
que fazer com a ausência.

Consequência que virou teste: `atividadeSemCategoriaNaoEntraEmFiltroDeCategoria`. Filtrar
por categoria "Extensão" não traz atividades sem categoria — ausência não é
correspondência.

### RF-07 — o que exatamente é um "conflito relevante"

O requisito fala em "conflito relevante" sem definir. A definição adotada é:

> **Duas atividades conflitam quando ocupam o mesmo local com horários sobrepostos.**
> Locais diferentes no mesmo horário **não** conflitam.

A segunda metade é exigida por RN-03: um evento pode ter atividades simultâneas. Um
sistema que bloqueasse duas oficinas às 14h em laboratórios diferentes estaria errado.

Dois testes fixam as duas metades: `mesmoLocalComHorariosSobrepostosConflita` e
`locaisDiferentesPodemOcorrerAoMesmoTempo`.

**Sobre "encostado não é sobreposto":** uma atividade das 10h às 11h e outra das 11h às
12h não conflitam. `sobrepoe` usa `inicio.isBefore(outro.fim) && outro.inicio.isBefore(fim)`,
com comparações estritas. O teste é `horariosEncostadosNaoSaoSobrepostos`.

### RF-18 e RN-07 — "uma única política documentada"

RF-18 permite "alertar **ou** impedir". RN-07 exige que a plataforma siga *uma única
política documentada*. As duas coisas juntas significam: a escolha é configurável, mas o
mecanismo é um só.

A política é o enum `PoliticaDeConflito`:

- `BLOQUEAR` lança `ConflitoDeHorario` e nada é incluído;
- `ALERTAR` inclui e **devolve a lista de conflitos detectados**.

O detalhe do `ALERTAR` importa: um ramo vazio (`case ALERTAR -> { }`) não seria um alerta,
seria a ausência de qualquer efeito. Devolvendo os conflitos, quem chama tem o que
mostrar ao usuário — e o comportamento é testável
(`politicaDeAlertaAceitaEDevolveOsConflitosDetectados`).

**O critério de conflito muda com o contexto, a ação não.** Na grade do evento, as
candidatas ao conflito são as atividades do **mesmo local**. Na agenda pessoal, são
**todos os itens do participante**, porque uma pessoa não pode estar em dois lugares ao
mesmo tempo, ainda que os locais sejam diferentes. Quem escolhe as candidatas é o
chamador; quem decide o que fazer é a política. Está no `02-modelagem-e-decisoes.md`.

### RF-09 — "ao menos três filtros combináveis"

O critério mínimo pede três; o filtro tem cinco: data, trilha, tipo, local e categoria.
Campo nulo não restringe.

O risco a evitar, nomeado no mapa 001, é *"consultar todos os dados e filtrar apenas na
interface"*. Por isso `Programacao.consultar` recebe o filtro e devolve o resultado já
recortado e ordenado — a interface recebe a lista pronta.

`combinacaoSemResultadoDevolveListaVazia` fixa que uma combinação impossível devolve
lista vazia, e não erro: não encontrar nada é uma resposta legítima.

### RF-16 a RF-18 — a agenda

Três leituras que viraram código:

**"sem duplicidade" (RF-16).** Selecionar a mesma atividade duas vezes não cria dois
itens. A verificação de duplicidade acontece **antes** da verificação de conflito — caso
contrário, a atividade conflitaria consigo mesma e a segunda seleção viraria um erro em
vez de uma repetição inofensiva.

**"ordem cronológica" (RF-17).** `itens()` ordena por início do horário a cada chamada e
devolve lista imutável. O risco listado é *"manter agenda como lista editável devolvida
ao chamador"*; `itensSaoCronologicosESomenteLeitura` prova que `clear()` lança
`UnsupportedOperationException`.

**"agenda permanece inalterada após rejeição" (RF-18).** Sob `BLOQUEAR`, a política é
consultada antes da inclusão. `conflitoEhRecusadoESemAlterarAgenda` verifica o tamanho e
o conteúdo da agenda **depois** da exceção.

---

## Regras de negócio que eu protejo

| RN | Texto | Onde está |
|---|---|---|
| RN-02 | pessoa sem fotografia continua válida | `VinculoDePessoa` não tem campo de fotografia — nada a bloquear |
| RN-03 | evento pode ter atividades simultâneas, trilhas, tipos e locais diversos | `Programacao` só considera conflito no mesmo local; `locaisDiferentesNoMesmoHorarioSaoAceitos` |
| RN-07 | conflito segue uma única política documentada | `PoliticaDeConflito`, usada por `Programacao` e `AgendaPessoal` |
| RN-08 | agenda deriva somente de escolhas e inscrições válidas | `AgendaPessoal` só recebe o que lhe passam; não consulta repositório |
| RN-20 | horários respeitam o fuso do evento | `HorarioDaAtividade` recusa fusos diferentes; nenhuma classe usa `now()` |

---

## O que fica fora do meu domínio, e onde foi parar

Este recorte cobre **só o módulo `dominio`** — é lá que vive regra de negócio. O que segue
precisou de orquestração, persistência ou criptografia, e mora noutra camada. **Nada aqui está
pendente:** a última coluna diz onde cada item ficou. O item 10.1 do protocolo exige que a
simplificação seja **declarada**; esta tabela é a declaração, e hoje ela declara o destino.

| Item | Por que não é domínio | Onde está hoje |
|---|---|---|
| RF-11 com recorte por evento publicado | depende do `Evento` do Augusto e é caso de uso, não regra | `GerenciarProgramacao`, que recusa evento não publicado com 404 |
| Implementação de `AtividadeAvaliavel` em produção | `estaInscrito` e `temPresencaValidada` exigem inscrição e frequência, que são da Rebeca | `GerenciarAvaliacao`, que compõe os três domínios |
| Catálogo de tipos permitidos | RF-05 pede o contrário: tipo livre, sem lista fechada | **não existe, e é decisão** — nenhuma camada valida tipo contra lista |
| Persistência da programação | infraestrutura | `AtividadeJdbc`, pela porta `AtividadeRepository` |
Nenhum desses itens teve classe de fachada no domínio para simular o que ainda não existia —
registrar a ausência foi sempre melhor do que preencher um quadrado.
