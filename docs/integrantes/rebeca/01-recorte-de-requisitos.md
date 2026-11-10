# 01 — Recorte de requisitos: inscrição, vagas e frequência

O que a minha parte precisa atender. O texto da coluna "Obrigação" vem de
`001 - Mapa de Entregas por Integrante.md`, que consolidou o documento
`000 - Descrições do Projeto` v1.1. A coluna de interpretação é minha leitura, e é o
que virou código.

---

## Requisitos funcionais de responsabilidade direta

| ID | Obrigação | Prio | Critério mínimo |
|---|---|---|---|
| **RF-12** | Concluir cadastro e inscrição a partir do backend público | M | visitante cadastrado recebe confirmação consultável; falha não deixa cadastro/inscrição incoerentes |
| **RF-13** | Configurar inscrição por evento e atividade | M | suporta somente evento, escolha de atividades e controle de vagas configurável |
| **RF-14** | Não confirmar acima do limite | M | última vaga confirmada; próxima tentativa recusada claramente; repetição não consome vaga extra |
| **RF-15** | Cancelar conforme prazo e liberar vaga | M | cancelamento válido muda situação e libera vaga; fora do prazo preserva estado |
| **RF-19** | Configurar critério de presença por atividade | M | check-in único, entrada/saída e validação manual são selecionáveis |
| **RF-20** | Gerar QR Code da operação sem segredo ou dado sensível | M | token identifica operação, expira e não contém CPF, senha ou e-mail em texto aberto |
| **RF-21** | Registrar frequência por leitura do QR Code | M | guarda participante, atividade, instante e tipo; token inválido/expirado falha |
| **RF-22** | Permitir lançamento ou correção manual por autorizado | M | autoria, data/hora, origem e motivo preservados; não autorizado falha |
| **RF-23** | Calcular situação segundo regra vigente | M | cálculo reproduzível a partir de configuração e registros |

Os nove são **M (obrigatórios)**.

---

## O que eu li em cada um

### RF-14 — "repetição não consome vaga extra" é a frase que define o desenho

O critério mínimo tem três partes, e a terceira é a que muda tudo: *"repetição não consome
vaga extra"*.

O risco nomeado no mapa 001 é *"conferir vagas apenas contando linhas sem proteger
repetição"*. Um contador `int vagasUsadas` atende às duas primeiras partes e falha na
terceira: se a mesma requisição chegar duas vezes — usuário clicando duas vezes, rede
reenviando —, o contador sobe duas vezes e a plataforma perde uma vaga que ninguém ocupou.

A leitura que virou código: **vaga não é quantidade, é conjunto de reservas
identificadas.**

```java
private final Set<IdInscricao> reservas = new LinkedHashSet<>();

public void reservar(IdInscricao inscricaoId) {
    if (reservas.contains(inscricaoId)) return;      // idempotente
    if (!temVagaDisponivel()) throw new SemVagaDisponivel(...);
    reservas.add(inscricaoId);
}
```

Reservar duas vezes com o mesmo `IdInscricao` é uma operação sem efeito, não um erro e
não um consumo. Os testes são `repetirMesmaReservaNaoConsomeOutraVaga` e
`repetirAConfirmacaoNaoConsomeVagaExtra`.

**"última vaga confirmada".** `ultimaVagaEhConfirmadaAntesDaRecusa` fixa a fronteira: com
limite 2, a segunda reserva é aceita e só a terceira é recusada. Um erro de `>=` em vez de
`>` desperdiçaria a última vaga de todo evento da instituição.

**Controle desativado.** RF-13 pede "controle de vagas configurável", o que inclui
*desligado*. `ControleDeVagas.ilimitado()` nunca recusa. É um valor, não um `null` — quem
consome não precisa testar se o controle existe.

### RF-15 — "fora do prazo preserva estado" é sobre a ordem das linhas

O risco listado é explícito: *"permitir cancelamento que altera o estado antes de validar
o prazo"*.

```java
public void cancelar(Instant agora, PrazoDeCancelamento prazo, ControleDeVagas vagas) {
    // ... exige os três não nulos
    if (situacao != SituacaoDaInscricao.CONFIRMADA) throw new CancelamentoInvalido(...);
    if (!prazo.permite(agora)) throw new CancelamentoInvalido(...);
    vagas.liberar(id);                                  // só agora
    situacao = SituacaoDaInscricao.CANCELADA;           // e só agora
}
```

Toda validação vem antes de qualquer mutação. O teste
`cancelamentoForaDoPrazoPreservaConfirmacao` não verifica só que a exceção foi lançada:
verifica que a situação continua `CONFIRMADA` **e** que a vaga continua reservada. Se a
ordem estivesse invertida, a exceção seria lançada com a vaga já devolvida — e o evento
ficaria com uma vaga fantasma.

**O instante limite conta como dentro do prazo.** `permite` usa `!agora.isAfter(limite)`.
Cancelar exatamente no minuto do prazo é permitido — `prazoAceitaOInstanteLimiteERecusaODepois`.

**Nenhuma classe chama `Instant.now()`.** O instante corrente sempre chega por parâmetro.
É o que torna os testes reproduzíveis: eles usam `2026-09-10T12:00:00Z` fixo, e não
dependem de quando rodam.

### RF-13 — três configurações, uma decisão por configuração

"Somente evento e por atividade" mais "escolha de atividades" (RN-05) dão três casos:

| Configuração | Atividade |
|---|---|
| `SOMENTE_EVENTO` | proibida |
| `EVENTO_COM_ESCOLHA_DE_ATIVIDADES` | opcional |
| `POR_ATIVIDADE` | obrigatória |

O modelo mínimo pede `PoliticaDeInscricao` que varie "sem condicionais espalhadas". Por
isso a decisão mora dentro do enum, e não em quem constrói a inscrição:

```java
public abstract void validarAlvo(IdAtividade atividadeId);
```

Cada constante implementa a sua. `Inscricao` apenas chama. Três testes cobrem os três
casos.

### RF-20 e RN-10 — "sem segredo ou dado sensível" no nível do domínio

O risco nomeado é *"colocar CPF ou e-mail diretamente no QR Code"*.

Duas defesas, uma estrutural e uma de formato.

**Estrutural:** `TokenDeFrequencia` é um `record` com exatamente dois componentes —
`valor` e `expiraEm`. Não existe campo onde um CPF, um e-mail ou uma senha caibam.

**De formato:** o valor precisa casar com `[A-Za-z0-9_-]{8,}`. Isso recusa
`ana@exemplo.com` (tem `@` e `.`), `Ana Souza` (tem espaço) e `123.456.789-00` (tem
pontos), e recusa valores curtos demais para serem opacos. Os três casos estão em
`tokenNaoAceitaDadoPessoalLegivel`.

**O que o domínio não consegue fazer.** Detectar um token *adulterado* exige assinatura
criptográfica, que é infraestrutura. O plano deixa a geração do valor opaco como porta da
camada de aplicação. Aqui o teste verifica o que é verificável: um valor diferente não
corresponde ao token emitido (`tokenComValorDiferenteNaoCorrespondeAoEmitido`). A
limitação está declarada, não contornada com teste artificial.

**Expiração é exclusiva no limite.** `exigirValidoEm` exige `instante.isBefore(expiraEm)`,
então o instante exato da expiração já é recusado — `tokenNoInstanteExatoDaExpiracaoEhRecusado`.
Instante nulo também é tratado como token inválido, e não como sucesso silencioso.

### RF-22 e RN-12 — "correção" não pode significar "apagar"

O risco listado é direto: *"apagar uma frequência ao corrigi-la"*.

A leitura que virou código: **o histórico é somente acréscimo.** `corrigir` faz `add`,
nunca `set` nem `remove`. Depois de uma correção, a leitura original continua no índice 0
e a correção fica no índice 1, com autor, motivo e instante próprios.

`correcaoManualMudaASituacaoSemApagarALeituraOriginal` prova isso verificando os dois
registros e a mudança de situação ao mesmo tempo.

**"por autorizado".** RF-22 exige distinguir quem pode de quem não pode. O problema é que
o perfil do usuário é do Augusto, e eu não quero importar o pacote dele. A solução está no
`02-modelagem-e-decisoes.md`: publico um contrato de um método,
`AutorizacaoDeFrequencia`, e a camada de aplicação o preenche a partir de
`Usuario.podeExecutar`. `correcaoSemAutorizacaoFalhaENaoAcrescentaNada` verifica que a
recusa não deixa nada no histórico.

**Dois caminhos de entrada separados.** `registrar` aceita **somente** origem `QR_CODE`;
todo lançamento manual passa por `corrigir`, que exige autorização, responsável e motivo.
Isso impede que uma marcação manual entre no histórico sem rastreabilidade —
`registrarAceitaSomenteLeituraPorQrCode`.

### RF-19 e RF-23 — presença é calculada, não guardada

O risco listado é *"criar um booleano `presente` sem registros que reproduzam o cálculo"*.

Não existe campo `presente` em lugar nenhum. A situação é derivada dos registros a cada
chamada:

```java
public SituacaoDePresenca calcularSituacao(PoliticaDeFrequencia politica) {
    return politica.calcular(registros());
}
```

As três políticas exigidas por RF-19:

| Política | `PRESENTE` | `PARCIAL` | `AUSENTE` |
|---|---|---|---|
| `CheckInUnico` | há um `CHECK_IN` | — | não há |
| `EntradaESaida` | há `ENTRADA` e `SAIDA` | só uma das duas | nenhuma |
| `ValidacaoManual` | há `VALIDACAO_MANUAL` de origem `MANUAL` | — | não há |

Dez combinações de política e registros estão num teste parametrizado
(`calculaSituacaoConformePolitica`).

**RN-17 — "mudança de configuração não reescreve registros históricos".** Trocar a
política muda o resultado do cálculo e **não toca no histórico**.
`trocarAPoliticaNaoReescreveOsRegistros` calcula com duas políticas sobre a mesma lista e
verifica que a lista continua idêntica.

---

## Regras de negócio que eu protejo

| RN | Texto | Onde está |
|---|---|---|
| RN-05 | regra de inscrição no evento pode ser complementada por atividade | `PoliticaDeInscricao` com três configurações |
| RN-06 | escolha não excede vagas quando o controle está ativo | `ControleDeVagas.temVagaDisponivel` |
| RN-09 | cada atividade possui política própria de frequência | `PoliticaDeFrequencia` é parâmetro do cálculo, não estado global |
| RN-10 | QR Code não carrega senha nem dado sensível aberto | `TokenDeFrequencia` (dois campos, formato opaco) |
| RN-11 | registro guarda instante, origem e responsável quando manual | `RegistroDeFrequencia` (construtor compacto) |
| RN-12 | correção manual preserva rastreabilidade | `HistoricoDeFrequencia` somente acréscimo |
| RN-17 | mudança de configuração não reescreve registros históricos | registros imutáveis; cálculo separado dos dados |

---

## O que fica fora do meu domínio, e onde foi parar

Este recorte cobre **só o módulo `dominio`** — é lá que vive regra de negócio. O que segue
precisou de orquestração, persistência ou criptografia, e mora noutra camada. **Nada aqui está
pendente:** a última coluna diz onde cada item ficou. O item 10.1 do protocolo exige que a
simplificação seja **declarada**; esta tabela é a declaração, e hoje ela declara o destino.

| Item | Por que não é domínio | Onde está hoje |
|---|---|---|
| RF-12 completo | depende do cadastro do Augusto e é orquestração | `CadastrarUsuario` + `RealizarInscricao`, chamados pelo site |
| Geração criptográfica do valor do token | é infraestrutura; o plano a definia como porta | `GeradorDeTokenSeguro`, pela porta `GeradorDeToken` |
| Detecção de token adulterado | exige guardar o token emitido | `TokenDeFrequenciaJdbc`: o emitido vive no banco, e valor inventado não é reconhecido (**D-05**) |
| Registro de frequência por QR Code | orquestração entre token, inscrição e histórico | `GerenciarFrequencia`; a releitura não tem efeito (RNF-11) |
| Projeções de RF-29 e RF-30 | consomem dados persistidos | `Relatorios`, do Augusto, sobre os repositórios desta parte |
Nenhum desses itens teve classe de fachada no domínio para simular o que ainda não existia —
registrar a ausência foi sempre melhor do que preencher um quadrado.
