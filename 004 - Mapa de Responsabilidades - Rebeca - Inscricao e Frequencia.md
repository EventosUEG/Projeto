# 004 — Mapa de Responsabilidades: domínio de Inscrição e Frequência (Rebeca)

Complemento ao documento `002 - Mapa de Responsabilidades`. Substitui os blocos
"Inscricao" e "Presenca" do diagrama 003 original da equipe e recebe as regras de vagas,
presença e QR Code que estavam na "Atividade".

**Escopo do subdomínio:** o vínculo do participante com evento e atividade — regras de
vagas e cancelamento — e o registro de frequência, incluindo QR Code, correção manual
autorizada e cálculo da situação de presença.

**Requisitos cobertos:** RF-12 (parcial), RF-13, RF-14, RF-15, RF-19, RF-20 (parcial),
RF-21, RF-22, RF-23.
**Regras de negócio:** RN-05, RN-06, RN-09, RN-10, RN-11, RN-12, RN-17.
**Pacotes:** `br.ueg.eventos.dominio.inscricao` e `...dominio.frequencia`.

---

# Parte I — Inscrição e vagas

## INSCRICAO (raiz de agregado)

### O que a classe sabe?

- O seu identificador;
- O participante e o evento;
- A atividade, quando a política a admite;
- A política de inscrição vigente;
- O instante do pedido;
- A sua situação atual.

### O que a classe faz?

- Nasce `PENDENTE`, com o alvo já validado pela política.
- Confirma reservando a vaga; confirmar de novo é **idempotente** e não consome vaga
  extra.
- Cancela liberando a vaga, exigindo situação `CONFIRMADA` e prazo em aberto.
- Recusa confirmar uma inscrição já cancelada.
- Informa se está confirmada — é essa a fronteira que a agenda do Israell e a
  elegibilidade do Igor consultam.

### Invariante protegida

**Toda validação ocorre antes de qualquer mutação.** Em `cancelar`, situação e prazo são
verificados antes de liberar a vaga e antes de mudar a situação. Uma recusa fora do prazo
deixa a inscrição confirmada **e** a vaga ainda reservada — sem isso, o evento ficaria com
uma vaga fantasma.

Nenhum método consulta o relógio: o instante corrente chega por parâmetro.

### Quem ela conhece?

`IdInscricao`, `IdUsuario`, `IdEvento`, `IdAtividade`, `PoliticaDeInscricao`,
`SituacaoDaInscricao`, `ControleDeVagas` e `PrazoDeCancelamento`.

---

## POLITICA DE INSCRICAO

### O que sabe?

As três configurações que RF-13 e RN-05 exigem.

### O que faz?

Decide, por si própria, se a atividade é proibida, opcional ou obrigatória:

| Configuração | Atividade |
|---|---|
| `SOMENTE_EVENTO` | proibida |
| `EVENTO_COM_ESCOLHA_DE_ATIVIDADES` | opcional |
| `POR_ATIVIDADE` | obrigatória |

### Invariante protegida

A decisão fica **dentro do enum**, não em quem constrói a inscrição. Uma quarta
configuração é uma constante nova, e nenhum chamador muda.

O corpo vazio de `EVENTO_COM_ESCOLHA_DE_ATIVIDADES` é a regra, não um esquecimento: "a
atividade é opcional" significa literalmente que não há o que validar.

---

## CONTROLE DE VAGAS

### O que sabe?

O limite — opcional — e o **conjunto de reservas identificadas** por `IdInscricao`.

### O que faz?

- Reserva a vaga de uma inscrição, recusando com `SemVagaDisponivel` quando o limite foi
  atingido.
- Libera a vaga de uma inscrição; liberar o que não está reservado não altera nada.
- Informa quantas vagas restam e se o controle está ativo.

### Invariante protegida — a decisão central deste subdomínio

**Vaga não é quantidade, é conjunto de reservas com dono.** Reservar duas vezes com o
mesmo identificador é operação sem efeito: nem erro, nem consumo.

Um contador `int` atenderia "não confirmar acima do limite" e falharia na terceira parte
do critério de RF-14 — *"repetição não consome vaga extra"*. Com contador, um clique
duplo ou um retry de rede consome duas vagas, e o sistema não tem como descobrir, porque
o contador não guarda quem reservou.

A contagem é `reservas.size()`: não há duas fontes de verdade para sincronizar.

`ilimitado()` representa o controle desativado como **valor**, não como `null` — quem
consome não precisa testar se o controle existe.

---

## PRAZO DE CANCELAMENTO (objeto de valor)

### O que sabe?

O instante limite.

### O que faz?

Decide se o cancelamento é permitido em um instante informado. O instante **igual** ao
limite ainda é permitido.

### Invariante protegida

Não consulta o relógio da máquina; o instante vem por parâmetro. É isso que torna
possível testar o minuto exato do prazo.

---

# Parte II — Frequência

## HISTORICO DE FREQUENCIA (raiz de agregado)

### O que a classe sabe?

Os registros de frequência de um participante em uma atividade e a autorização vigente
para lançamento manual.

### O que a classe faz?

- Registra a leitura automática do QR Code — e aceita **somente** origem `QR_CODE`.
- Corrige ou lança manualmente, exigindo origem `MANUAL`, responsável **autorizado** e
  motivo.
- Devolve os registros em cópia imutável.
- Calcula a situação de presença aplicando a política informada.

### Invariante protegida — somente acréscimo

`corrigir` faz `add`, **nunca** `set` nem `remove`. Depois de uma correção, a marcação
original continua no histórico, com o seu instante e a sua origem; a correção fica ao
lado, com autor e motivo próprios. É assim que RN-12 é atendida, e é a diferença entre
corrigir e apagar.

Os dois caminhos de entrada são separados de propósito: se houvesse só `registrar`, uma
marcação manual poderia entrar sem autorização, sem responsável e sem motivo.

### Quem ela conhece?

`RegistroDeFrequencia`, `AutorizacaoDeFrequencia`, `PoliticaDeFrequencia` e as suas
exceções. Não conhece inscrição, usuário, evento nem programação.

---

## REGISTRO DE FREQUENCIA (objeto de valor)

### O que sabe?

Participante, atividade, instante, tipo de marcação, origem e — quando manual —
responsável e motivo.

### O que faz?

Representa uma marcação **imutável por construção**. O diagrama 003 tinha um método
`garantirImutabilidade()`; imutabilidade não é algo que se garante chamando um método —
ou o objeto é imutável, ou não é.

### Invariante protegida

| Origem | Responsável | Motivo |
|---|---|---|
| `MANUAL` | obrigatório | obrigatório, não vazio |
| `QR_CODE` | **proibido** | **proibido** |

A segunda linha é a que costuma faltar. Se `QR_CODE` aceitasse responsável, seria possível
gravar uma leitura automática com um responsável inventado — e a distinção entre marcação
automática e intervenção humana, que é o coração de RN-11 e RN-12, deixaria de existir.

As fábricas `porQrCode` e `manual` tornam o caminho certo o mais curto de escrever.

---

## TOKEN DE FREQUENCIA (objeto de valor)

### O que sabe?

Um valor opaco e a sua validade. **Dois campos, e nada mais.**

### O que faz?

Recusa o uso fora da validade, lançando `TokenExpirado`. O instante exato da expiração já
é recusado, e instante nulo é tratado como token inválido — não como sucesso silencioso.

### Invariante protegida — RN-10

Duas defesas:

1. **Estrutural:** não existe campo onde caibam CPF, e-mail ou senha.
2. **De formato:** o valor casa com `[A-Za-z0-9_-]{8,}`, o que recusa `ana@exemplo.com`,
   `Ana Souza` e `123.456.789-00`.

A estrutural é a mais forte: formato se contorna, ausência de campo não.

### Limitação declarada

Detectar um token **adulterado** exige assinatura criptográfica, que é infraestrutura. A
geração do valor opaco é uma porta da camada de aplicação. Este domínio verifica o que é
verificável: um valor diferente não corresponde ao token emitido.

---

## POLITICA DE FREQUENCIA e as três implementações

### O que sabem?

Nada — são estratégias sem estado.

### O que fazem?

Calculam a situação de presença a partir dos registros:

| Política | `PRESENTE` | `PARCIAL` | `AUSENTE` |
|---|---|---|---|
| `CheckInUnico` | há um `CHECK_IN` | — | não há |
| `EntradaESaida` | há `ENTRADA` e `SAIDA` | só uma das duas | nenhuma |
| `ValidacaoManual` | há `VALIDACAO_MANUAL` de origem `MANUAL` | — | não há |

`PARCIAL` existe porque quem entrou e não registrou saída esteve presente em parte da
atividade: tratar como ausente apagaria a participação; como presente, ignoraria o
critério.

### Invariante protegida

O cálculo **não altera** a lista recebida. A política é parâmetro do cálculo, não estado
global — é assim que RN-09 ("cada atividade possui política própria") é atendida.

---

## AUTORIZACAO DE FREQUENCIA (interface publicada)

### O que é?

Um contrato de um método: *este responsável pode lançar ou corrigir frequência?*

### Por que existe?

RF-22 exige distinguir autorizado de não autorizado, e o requisito tem duas metades.

**Nomear a operação** é do Augusto: `OperacaoProtegida.REGISTRAR_FREQUENCIA` existe no
pacote `usuario`. Criá-la quebrou a compilação do `Organizador.java` até ele declarar que
pode registrar frequência — que é exatamente o efeito pretendido pelo `switch` exaustivo.

**Obter a resposta aqui dentro** é meu, e importar `usuario` faria este pacote depender da
hierarquia inteira de usuário para devolver um booleano. Por isso o contrato.

A camada de aplicação liga os dois com
`usuario -> usuario.podeExecutar(REGISTRAR_FREQUENCIA)`.

---

## Fronteiras deste subdomínio

### Entradas — o que este domínio consome

| Entrada | De onde vem | Forma |
|---|---|---|
| `IdUsuario`, `IdEvento`, `IdAtividade` | `dominio.comum`, compartilhado | objeto de valor |
| `ErroDeDominio`, `ValorInvalido` | `dominio.comum`, compartilhado | exceção base |
| Permissão do responsável | Augusto, via camada de aplicação | `AutorizacaoDeFrequencia` |
| Instante corrente | quem chama | `Instant` por parâmetro |

`inscricao` importa cinco tipos e `frequencia` importa quatro — **todos de `comum`**.
Os dois pacotes **não se importam mutuamente**: são perguntas independentes.

### Saídas — o que este domínio publica

| Saída | Quem consome | Para quê |
|---|---|---|
| `Inscricao.estaConfirmada()` | Israell (agenda, RF-16), Igor (elegibilidade, RF-26) | saber se o vínculo é válido |
| `HistoricoDeFrequencia.calcularSituacao(...)` | Igor (elegibilidade, RF-26) | saber se houve presença |
| `HistoricoDeFrequencia.registros()` | camada de aplicação | relatório de frequência (RF-30) |
| `ControleDeVagas.reservadas()` | camada de aplicação | relatório de inscritos (RF-29) |
| `AutorizacaoDeFrequencia` | camada de aplicação | ponto de ligação com o perfil do usuário |

### O que este subdomínio deliberadamente não faz

Não cria usuários, não define programação, não decide qual atividade existe e não conhece
perguntas de avaliação.

---

## O que fica fora deste mapa, e onde foi parar

Este mapa cobre **só o módulo `dominio`** — é lá que vive regra de negócio. O que segue
precisou de orquestração, persistência ou criptografia, e por isso mora noutra camada. Nada
aqui está pendente: a coluna diz o arquivo onde cada item ficou. O item 10.1 exige que a
simplificação seja declarada; esta tabela é a declaração, e hoje ela declara também o destino.

| Item | Por que não é domínio | Onde está hoje |
|---|---|---|
| RF-12 completo | depende do cadastro do Augusto; é orquestração | `CadastrarUsuario` + `RealizarInscricao`, chamados pelo site |
| Geração criptográfica do valor do token | infraestrutura | `GeradorDeTokenSeguro`, pela porta `GeradorDeToken` |
| Detecção de token adulterado | exige guardar o emitido | `TokenDeFrequenciaJdbc`: o token vive no banco, e valor inventado não é reconhecido (**D-05**) |
| Registro de frequência por QR Code | orquestra token, inscrição e histórico | `GerenciarFrequencia`; a releitura não tem efeito (RNF-11) |
| Projeções de RF-29 e RF-30 | consomem dados persistidos | `Relatorios`, do Augusto, sobre os repositórios desta parte |

---

## Verificação

```bash
mvn -pl dominio "-Dtest=ControleDeVagasTest,InscricaoTest,TokenDeFrequenciaTest,PoliticaDeFrequenciaTest,HistoricoDeFrequenciaTest" test
```

`BUILD SUCCESS`, **51 testes**, 0 falhas, 0 erros — 20 de inscrição e 31 de frequência.
