# 004 — Mapa de Responsabilidades: domínio de Usuário e Evento (Augusto)

Complemento ao documento `002 - Mapa de Responsabilidades`. Substitui os blocos
"Usuario" e "Evento" do diagrama 003 original da equipe.

**Escopo do subdomínio:** identidade das pessoas, perfis, autorização básica e ciclo de
vida do evento — do cadastro à publicação e ao encerramento.

**Requisitos cobertos:** RF-01, RF-02, RF-03, RF-04, RF-10.
**Regras de negócio:** RN-01, RN-02, RN-04, RN-18, RN-20.
**Pacotes:** `br.ueg.eventos.dominio.usuario` e `...dominio.evento`.

---

## USUARIO (classe selada e abstrata)

**Especializações:** `Participante`, `Organizador`, `Administrador` — as três `final`.

### O que a classe sabe?

- O seu identificador, que nunca muda depois da construção;
- O seu nome, como objeto de valor `NomeDePessoa`;
- O seu e-mail, como objeto de valor `Email`.

Não sabe a sua própria senha: a credencial ficará fora do agregado, na camada de
aplicação, para que nenhum caminho de leitura devolva hash em resposta pública.

### O que a classe faz?

- Expõe identidade, nome e e-mail sem permitir troca de identificador.
- Atualiza nome e e-mail em uma única operação, validando os dois **antes** de atribuir
  qualquer um — uma atualização recusada não deixa o objeto pela metade.
- Delega ao subtipo a resposta de qual é o seu perfil.
- Delega ao subtipo a decisão de permissão sobre uma operação protegida, em vez de
  consultar um campo de tipo.

### Quem ela conhece?

`IdUsuario` (do pacote comum), `NomeDePessoa`, `Email`, `Perfil` e `OperacaoProtegida`.
Não conhece evento, atividade, inscrição, frequência nem avaliação.

---

## PARTICIPANTE, ORGANIZADOR e ADMINISTRADOR

### O que cada uma faz?

| Subtipo | Perfil declarado | Operações permitidas |
|---|---|---|
| `Participante` | `PARTICIPANTE` | nenhuma operação protegida |
| `Organizador` | `ORGANIZADOR` | `GERENCIAR_EVENTO`, `ENCERRAR_EVENTO`, `REGISTRAR_FREQUENCIA` |
| `Administrador` | `ADMINISTRADOR` | todas |

O `switch` de `Organizador` é exaustivo e não tem `default`. Isso é uma invariante de
projeto: acrescentar uma constante a `OperacaoProtegida` **quebra a compilação** deste
arquivo e obriga uma decisão explícita, em vez de a operação nova virar uma proibição
silenciosa.

Foi assim que `REGISTRAR_FREQUENCIA` entrou: a constante foi criada para atender RF-22, a
compilação parou em `Organizador.java:[18,16] the switch expression does not cover all
possible input values`, e só voltou depois da decisão de que o organizador pode registrar
frequência. A camada de aplicação usa essa operação para preencher o contrato
`frequencia.AutorizacaoDeFrequencia`, sem que o domínio de frequência precise importar
este pacote.

---

## NOME DE PESSOA e EMAIL (objetos de valor)

### O que sabem?

Cada um sabe um texto, já validado e normalizado.

### O que fazem?

- `NomeDePessoa` recusa nulo e vazio e remove espaços das pontas. Não valida formato —
  nome de pessoa não tem formato.
- `Email` remove espaços, converte para minúsculas com `Locale.ROOT` e valida o formato.
  A normalização acontece no construtor, e não na comparação: por isso dois `Email` que
  representam a mesma conta são iguais por `equals`, que é o que RN-01 exige.

### Invariante protegida

**É impossível existir um `Email` inválido.** O construtor é o único caminho de criação.

---

## EVENTO (raiz de agregado)

### O que a classe sabe?

- O seu identificador;
- O identificador do organizador responsável;
- O seu período, como objeto de valor `PeriodoDoEvento`;
- A sua situação atual no ciclo de vida.

Guarda o **identificador** do organizador, e não o objeto `Organizador`. Isso mantém o
pacote `evento` independente da hierarquia de usuário.

### O que a classe faz?

- Nasce em `RASCUNHO`: a situação inicial é regra, não parâmetro do construtor.
- Publica, exigindo que a situação atual seja `RASCUNHO` e que o operador seja o
  organizador do evento.
- Encerra, exigindo que a situação atual seja `PUBLICADO` e que o operador seja o
  organizador.
- Informa se está visível publicamente: falso em rascunho, verdadeiro em publicado e em
  encerrado — para que um evento passado continue consultável.
- Recusa qualquer transição inválida com `EventoInvalido` e mensagem em português.

### Invariante protegida

**Toda validação ocorre antes de qualquer mutação.** A atribuição da situação é sempre a
última linha do método, de modo que uma recusa deixa o evento exatamente como estava.

Não existe setter de situação. As únicas portas são `publicar` e `encerrar`.

### Quem ela conhece?

`IdEvento`, `IdUsuario`, `PeriodoDoEvento`, `SituacaoDoEvento` e `EventoInvalido`.

---

## PERIODO DO EVENTO (objeto de valor)

### O que sabe?

Início e fim, ambos como `ZonedDateTime`.

### O que faz?

Informa o fuso configurado no evento, que é o fuso do início. É esse fuso que RN-20 manda
usar em todos os horários — nunca o fuso da máquina que executa o código.

### Invariante protegida

Início e fim não são nulos, estão **no mesmo fuso** e o fim não é anterior ao início.

A regra do fuso único é uma decisão da equipe: sem ela, `fuso()` teria de escolher
arbitrariamente entre dois fusos, e RN-20 fala em *o* fuso do evento.

Fim igual ao início é permitido — um evento instantâneo é estranho, não impossível.

---

## Fronteiras deste subdomínio

### Entradas — o que este domínio consome

| Entrada | De onde vem | Forma |
|---|---|---|
| `IdUsuario`, `IdEvento` | `dominio.comum`, compartilhado | objeto de valor |
| `ErroDeDominio`, `ValorInvalido` | `dominio.comum`, compartilhado | exceção base |

Nenhuma outra. Os dois pacotes deste subdomínio importam **somente** `comum` — verificável
com:

```bash
grep -rh "import br.ueg.eventos.dominio" \
  dominio/src/main/java/br/ueg/eventos/dominio/usuario/ \
  dominio/src/main/java/br/ueg/eventos/dominio/evento/ | sort -u
```

### Saídas — o que este domínio publica

| Saída | Quem consome | Para quê |
|---|---|---|
| `IdUsuario` | Israell, Rebeca, Igor | identificar a pessoa sem arrastar a hierarquia de usuário |
| `IdEvento` | Israell, Rebeca | situar atividade e inscrição no evento |
| `Usuario.podeExecutar(OperacaoProtegida)` | camada de aplicação | preencher contratos como `frequencia.AutorizacaoDeFrequencia` (RF-22) |
| `Evento.estaVisivelPublicamente()` | camada de aplicação | montar o catálogo público (RF-10) |
| `PeriodoDoEvento.fuso()` | camada de aplicação | fornecer o fuso do evento aos horários de atividade (RN-20) |

### O que este subdomínio deliberadamente não faz

Não conta vagas, não detecta conflito de horário de atividade, não registra presença e
não conhece questionário. Cada uma dessas regras tem outro dono, declarado no
documento 002.

---

## O que fica fora deste mapa, e onde foi parar

Este mapa cobre **só o módulo `dominio`** — é lá que vive regra de negócio. O que segue
precisou de orquestração, persistência ou criptografia, e por isso mora noutra camada. Nada
aqui está pendente: a coluna diz o arquivo onde cada item ficou. O item 10.1 exige que a
simplificação seja declarada; esta tabela é a declaração, e hoje ela declara também o destino.

| Item | Por que não é domínio | Onde está hoje |
|---|---|---|
| Hash da senha | algoritmo é infraestrutura | `Pbkdf2ServicoDeSenha`, pela porta `ServicoDeSenha`; `Credencial` e `SenhaProtegida` ficam no domínio |
| Unicidade de e-mail entre cadastros | exige consultar todos os usuários | `UsuarioRepository` + `CadastrarUsuario`; RN-01 devolve 409 |
| Autenticação e sessão | dependem da credencial e do protocolo HTTP | `AutenticarUsuario` e `Sessoes`, na API |
| Catálogo público de eventos | é consulta, não regra | `GerenciarEvento` sobre `EventoRepository`; `Evento.estaVisivelPublicamente` continua sendo a regra |
| RF-29, RF-30 e RF-31 | consomem projeções de Rebeca e Israell | `Relatorios` e `ExportadorCsv` |

Nenhum desses itens teve classe de fachada no domínio para simular o que não existia.

---

## Verificação

```bash
mvn -pl dominio "-Dtest=ObjetosDeValorDeUsuarioTest,AutorizacaoTest,UsuarioTest,PeriodoDoEventoTest,EventoTest" test
```

`BUILD SUCCESS`, **37 testes**, 0 falhas, 0 erros.
