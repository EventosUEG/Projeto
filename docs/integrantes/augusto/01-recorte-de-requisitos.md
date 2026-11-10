# 01 — Recorte de requisitos: usuário, acesso e evento

O que a minha parte precisa atender. O texto da coluna "Obrigação" vem de
`001 - Mapa de Entregas por Integrante.md`, que consolidou o documento
`000 - Descrições do Projeto` v1.1. A coluna de interpretação é minha leitura, e é o
que virou código.

---

## Requisitos funcionais de responsabilidade direta

| ID | Obrigação | Prio | Critério mínimo |
|---|---|---|---|
| **RF-01** | Cadastrar usuário com nome, e-mail e senha; rejeitar e-mail duplicado claramente | M | cadastro válido, e-mail inválido, duplicidade e senha nunca exposta |
| **RF-02** | Autenticar e aplicar permissões por perfil | M | credencial válida inicia sessão; senha errada falha; participante não executa operação de organizador |
| **RF-03** | Participante consulta e atualiza dados básicos com persistência | M | consulta, atualização válida, rejeição de e-mail duplicado e nova consulta refletindo a alteração |
| **RF-04** | Criar, editar, consultar e encerrar eventos | M | ciclo rascunho–publicado–encerrado, período inválido, edição bloqueada quando incompatível |
| **RF-10** | Publicar eventos para consulta pública | M | somente evento publicado aparece; encerrado permanece consultável conforme regra documentada |

Os cinco são **M (obrigatórios)**. Nenhum foi adiado ou simplificado ao ponto de perder
a regra central.

---

## O que eu li em cada um

### RF-01 — a palavra que carrega o requisito é "claramente"

"Rejeitar e-mail duplicado **claramente**" tem duas metades, e elas moram em lugares
diferentes.

A primeira metade é *o que conta como o mesmo e-mail*. `ana@ueg.br`, `Ana@UEG.br` e
` ana@ueg.br ` são a mesma pessoa. Se essa decisão ficasse no repositório, cada consulta
teria de lembrar de normalizar — e bastaria esquecer uma vez para criar duas contas para
a mesma pessoa. Por isso `Email` normaliza no construtor: `trim()` e `toLowerCase()`.
Depois disso, comparar dois `Email` é comparar dois valores iguais (RN-01).

A segunda metade é *detectar que já existe*, e essa depende de olhar todos os usuários
cadastrados. Isso é responsabilidade de um repositório, que pertence à camada de
aplicação. O domínio garante a pré-condição: dois e-mails que representam a mesma conta
são iguais por `equals`.

**Sobre a senha.** O modelo mínimo do mapa 001 prevê uma `Credencial` que compara segredo
com hash sem devolver a senha. Ela **existe desde a fase de integração**, com
`SenhaProtegida` ao lado: o domínio guarda o hash e sabe compará-lo, e quem calcula é
`Pbkdf2ServicoDeSenha`, pela porta `ServicoDeSenha`. Enquanto não existiu, ficou declarada
como ausência em vez de virar classe vazia para preencher um quadrado — e é por isso que
`Usuario` continua sem método que devolva senha (RNF-05).

### RF-02 — permissão é comportamento, não decoração de tela

O risco de reprovação listado no mapa 001 é explícito: *"implementar permissão apenas
escondendo operação da interface"*. Uma tela que esconde um botão não impede uma
requisição direta.

Por isso a permissão é um método do próprio usuário: `podeExecutar(OperacaoProtegida)`.
Cada subtipo responde por si — `Organizador` com um `switch` exaustivo sobre o enum,
`Administrador` liberando tudo, `Participante` recusando tudo. Não existe um
`Autorizador` central com uma cadeia de `if (perfil == ...)`.

O `switch` exaustivo de `Organizador` tem um efeito prático que vale registrar: se
alguém acrescentar uma operação ao enum `OperacaoProtegida`, o código **não compila** até
que o organizador decida se pode ou não executá-la. O compilador impede o esquecimento.

**Isso deixou de ser hipótese.** Quando `REGISTRAR_FREQUENCIA` foi criada para atender
RF-22, a compilação parou exatamente aqui:

```text
Organizador.java:[18,16] the switch expression does not cover all possible input values
```

Só voltou a compilar depois que o organizador declarou que pode registrar frequência. Uma
operação nova não tem como entrar no sistema sem que alguém decida, por perfil, quem a
executa.

A autenticação em si — comparar senha informada com hash e abrir sessão — depende da
credencial pendente e da camada de aplicação.

### RF-03 — "campos permitidos" é uma invariante, não uma convenção

Atualizar dados básicos não pode virar um setter para cada campo. Com setters públicos,
nada impede trocar o `IdUsuario` ou o perfil de alguém.

`Usuario.atualizarDados(NomeDePessoa, Email)` é o único caminho de mutação e recebe
exatamente os dois campos que podem mudar. O identificador é `final`, e não há setter de
perfil: o perfil é decidido pelo subtipo, não guardado num campo. O teste
`atualizacaoControladaTrocaSomenteNomeEEmail` verifica que o identificador permanece o
mesmo depois da atualização.

O método valida os dois valores **antes** de atribuir qualquer um. Uma atualização com
nome válido e e-mail nulo não deixa o objeto com o nome novo e o e-mail antigo.

### RF-04 — o ciclo de vida é uma máquina de estados, não um campo de texto

"Criar, editar, consultar e encerrar" descreve transições. Um campo `String situacao`
aceitaria `"PUBLICAD0"` e ninguém notaria.

`SituacaoDoEvento` é um enum, e o `Evento` não tem setter de situação. As duas transições
são métodos com nome de ação — `publicar` e `encerrar` — e cada uma verifica de onde está
saindo:

- só `RASCUNHO` vira `PUBLICADO`;
- só `PUBLICADO` vira `ENCERRADO`;
- qualquer outra tentativa lança `EventoInvalido` com mensagem em português.

Além disso, as duas exigem que o operador seja o organizador do evento. Operador nulo ou
diferente é recusado — são quatro testes só para isso.

**Sobre o período.** `PeriodoDoEvento` recusa nulos, recusa fim anterior ao início e
recusa início e fim em fusos diferentes. A última regra é uma decisão nossa, registrada
no `02-modelagem-e-decisoes.md`: sem ela, comparar dois instantes de um mesmo evento
ficaria ambíguo. `fuso()` devolve o fuso configurado no início, e é ele que RN-20 manda
usar — nunca o fuso da máquina que roda o código.

### RF-10 — "encerrado permanece consultável conforme regra documentada"

O requisito deixa a regra em aberto e pede que ela seja documentada. A regra adotada é:

> Evento em `RASCUNHO` não é público. Evento `PUBLICADO` e evento `ENCERRADO` são
> públicos.

O motivo é que quem procura o que aconteceu num evento passado precisa encontrá-lo. Um
evento que some do catálogo ao encerrar apagaria a memória da instituição.
`estaVisivelPublicamente()` implementa exatamente isso, e três testes fixam as três
situações.

O catálogo em si — a consulta que devolve a lista de eventos públicos — é uma porta da
camada de aplicação. O domínio fornece o predicado; quem varre a coleção é o adaptador.

---

## Regras de negócio que eu protejo

| RN | Texto | Onde está |
|---|---|---|
| RN-01 | `Email` normalizado identifica uma única conta | `Email` (construtor compacto), `emailNormalizaEspacosExternosEMaiusculas` |
| RN-02 | fotografia é opcional e nunca bloqueia cadastro | `Usuario` não possui campo de fotografia; nada a bloquear |
| RN-04 | o estado do evento controla visibilidade e abertura de inscrições | `SituacaoDoEvento`, `Evento.estaVisivelPublicamente()` |
| RN-18 | somente administrador ou organizador autorizado altera dados operacionais | `podeExecutar`, `Evento.exigirOperador` + `OperadorDoEvento` (E-26) |
| RN-20 | período e horários usam o fuso configurado no evento | `PeriodoDoEvento.fuso()`, `zonasDiferentesSaoRecusadas` |

---

## O que fica fora do meu domínio, e onde foi parar

Este recorte cobre **só o módulo `dominio`** — é lá que vive regra de negócio. O que segue
precisou de orquestração, persistência ou criptografia, e mora noutra camada. **Nada aqui está
pendente:** a última coluna diz onde cada item ficou. O item 10.1 do protocolo exige que a
simplificação seja **declarada**; esta tabela é a declaração, e hoje ela declara o destino.

| Item | Por que não é domínio | Onde está hoje |
|---|---|---|
| Cálculo do hash da senha | algoritmo é infraestrutura | `Pbkdf2ServicoDeSenha`, pela porta `ServicoDeSenha` |
| Unicidade de e-mail entre usuários | exige consultar todos os cadastros | `UsuarioRepository` + `CadastrarUsuario`; RN-01 devolve 409 |
| Autenticação e sessão | dependem da credencial e do protocolo HTTP | `AutenticarUsuario` e `Sessoes`, na API |
| Catálogo público de eventos | é consulta, não regra | `GerenciarEvento` sobre `EventoRepository` |
| RF-29, RF-30, RF-31 (relatórios e CSV) | consomem projeções de Rebeca e Israell | `Relatorios` e `ExportadorCsv` |
Nenhum desses itens teve classe de fachada no domínio para simular o que ainda não existia —
registrar a ausência foi sempre melhor do que preencher um quadrado.
