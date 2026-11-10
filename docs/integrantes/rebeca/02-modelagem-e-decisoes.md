# 02 — Modelagem e decisões: inscrição, vagas e frequência

Como cheguei de requisitos escritos em português a um conjunto de classes, e por que
cada responsabilidade ficou onde ficou.

---

## 1. O ponto de partida: duas classes anêmicas e uma regra na classe errada

O diagrama 003 da equipe trazia:

```
class Inscricao {
  - dataRealizacao: Date
  - situacao: int
  + validarPeriodo()
  + confirmar()
}

class Presenca {
  - dataHora: Date
  - tipoMarcacao: String
  - origemOperacao: String
  - idResponsavel: String
  + garantirImutabilidade()
  + validarInscrito()
}

class Atividade {
  - capacidadeMaxima: int
  - regrasPresenca: String
  + calcularVagasDisponiveis()
  + calcularSituacaoPresenca()
  + gerarQRCode()
}
```

Quatro problemas, e o quarto é o mais grave.

**`situacao: int`.** Um inteiro aceita `7`. Ninguém sabe o que `2` significa sem abrir
outro arquivo.

**`garantirImutabilidade()` como método.** Imutabilidade não é algo que se garante em
tempo de execução chamando um método — ou o objeto é imutável por construção, ou não é.
Um método com esse nome é a confissão de que a classe é mutável.

**`validarInscrito()` dentro de `Presenca`.** Isso faz a presença conhecer a inscrição, e
uma delas passa a depender da outra sem necessidade.

**As três regras que são minhas moravam na `Atividade` do Israell.**
`calcularVagasDisponiveis` é RF-14, `calcularSituacaoPresenca` é RF-23 e `gerarQRCode` é
RF-20 — todas minhas, todas na classe dele. Toda mudança em regra de vaga seria um commit
meu no arquivo que ele precisa evoluir.

---

## 2. A decisão central de vagas: conjunto de reservas, não contador

Esta é a decisão que mais afeta a corretude do sistema.

O caminho óbvio:

```java
private int vagasUsadas;
public void reservar() {
    if (vagasUsadas >= limite) throw new SemVagaDisponivel(...);
    vagasUsadas++;
}
```

Funciona até a mesma requisição chegar duas vezes — o usuário clicou duas vezes, a rede
reenviou, o cliente fez retry. O contador sobe duas vezes, e o evento perde uma vaga que
ninguém está ocupando. Não há como o sistema descobrir isso depois: o contador não guarda
*quem* reservou.

O que ficou:

```java
private final Set<IdInscricao> reservas = new LinkedHashSet<>();

public void reservar(IdInscricao inscricaoId) {
    exigirIdentificador(inscricaoId);
    if (reservas.contains(inscricaoId)) return;          // já é minha, nada a fazer
    if (!temVagaDisponivel()) throw new SemVagaDisponivel(...);
    reservas.add(inscricaoId);
}
```

A vaga passa a ter dono. Reservar de novo com o mesmo identificador é uma operação sem
efeito — nem erro, nem consumo. `liberar` remove pelo mesmo identificador, e liberar algo
que não está reservado também não faz nada
(`liberarReservaInexistenteNaoAlteraAContagem`).

`Inscricao.confirmar` herda a idempotência de graça: como ela sempre reserva com o próprio
`id`, confirmar duas vezes mantém uma reserva
(`repetirAConfirmacaoNaoConsomeVagaExtra`).

> **Alternativa descartada:** contador com uma lista separada de "requisições já vistas".
> Rejeitada porque seriam duas estruturas para manter em sincronia — e a fonte da verdade
> ficaria ambígua. O conjunto de reservas *é* a contagem: `reservas.size()`.

**Controle desativado é um valor.** `ControleDeVagas.ilimitado()` usa
`OptionalInt.empty()` internamente e nunca recusa. Quem consome não precisa testar se o
controle existe — o polimorfismo do próprio objeto resolve. `disponiveis()` devolve
`Integer.MAX_VALUE` nesse modo, e `estaAtivo()` distingue os dois. É uma decisão
registrada: manteve a assinatura `int` prevista no plano, ao custo de um valor sentinela
documentado no próprio método.

---

## 3. Transições atômicas: validar antes de mutar

```java
public void cancelar(Instant agora, PrazoDeCancelamento prazo, ControleDeVagas vagas) {
    exigirValor(agora, ...);  exigirValor(prazo, ...);  exigirValor(vagas, ...);
    if (situacao != SituacaoDaInscricao.CONFIRMADA) throw new CancelamentoInvalido(...);
    if (!prazo.permite(agora))                        throw new CancelamentoInvalido(...);
    vagas.liberar(id);
    situacao = SituacaoDaInscricao.CANCELADA;
}
```

As duas últimas linhas são as únicas que mudam alguma coisa. Tudo antes delas é
verificação.

Isso não é estilo. Se `vagas.liberar(id)` viesse antes da checagem de prazo, um
cancelamento fora do prazo lançaria a exceção **com a vaga já devolvida** — e o evento
ficaria com uma vaga fantasma, disponível para outra pessoa embora a inscrição continue
confirmada. O teste `cancelamentoForaDoPrazoPreservaConfirmacao` verifica os dois lados:
`situacao` continua `CONFIRMADA` e `vagas.reservadas()` continua `1`.

**Por que `Instant` chega por parâmetro.** Nenhuma classe minha chama `Instant.now()`. O
risco listado no mapa 001 para o Augusto — *"usar `LocalDateTime.now()` diretamente,
tornando testes dependentes da máquina"* — vale igualmente aqui. Recebendo o instante,
`prazoAceitaOInstanteLimiteERecusaODepois` pode testar o minuto exato do limite, o que
seria impossível com o relógio real.

---

## 4. `PoliticaDeInscricao`: a variação dentro do enum

O modelo mínimo pede variação "sem condicionais espalhadas". O caminho ruim seria:

```java
if (politica == SOMENTE_EVENTO && atividadeId != null) throw ...;
if (politica == POR_ATIVIDADE && atividadeId == null) throw ...;
```

Esse bloco teria de ser repetido em todo lugar que constrói uma inscrição.

O que ficou: cada constante decide sozinha.

```java
public enum PoliticaDeInscricao {
    SOMENTE_EVENTO { public void validarAlvo(IdAtividade a) { if (a != null) throw ...; } },
    EVENTO_COM_ESCOLHA_DE_ATIVIDADES { public void validarAlvo(IdAtividade a) { } },
    POR_ATIVIDADE { public void validarAlvo(IdAtividade a) { if (a == null) throw ...; } };
    public abstract void validarAlvo(IdAtividade atividadeId);
}
```

`Inscricao` apenas chama `politica.validarAlvo(atividadeId)` no construtor. Uma quarta
configuração seria uma constante nova, sem tocar em `Inscricao`.

Repare que `EVENTO_COM_ESCOLHA_DE_ATIVIDADES` tem corpo vazio — e aqui isso é correto, ao
contrário do que seria num `ALERTAR` vazio: "a atividade é opcional" significa literalmente
que não há nada a validar. O comentário no código diz isso, para que o vazio não pareça
esquecimento.

---

## 5. `RegistroDeFrequencia`: imutável por construção, não por método

O diagrama 003 tinha `garantirImutabilidade()`. A imutabilidade virou o próprio tipo:

```java
public record RegistroDeFrequencia(
        IdUsuario participanteId, IdAtividade atividadeId, Instant instante,
        TipoDeMarcacao tipo, OrigemDaMarcacao origem,
        IdUsuario responsavelId, String motivo) { ... }
```

Um `record` não tem setter. Não há método a chamar, e não há como esquecer de chamá-lo.

A regra interessante está no construtor compacto: **origem determina quais campos são
obrigatórios**.

| Origem | `responsavelId` | `motivo` |
|---|---|---|
| `MANUAL` | obrigatório | obrigatório, não vazio |
| `QR_CODE` | **proibido** | **proibido** |

A segunda linha é a que costuma faltar. Se `QR_CODE` aceitasse responsável, seria possível
gravar uma leitura automática com um responsável inventado, e a distinção entre marcação
automática e intervenção humana — que é o coração de RN-11 e RN-12 — deixaria de existir.
Dois testes cobrem as duas proibições, em `registroPorQrCodeNaoAceitaResponsavelNemMotivo`.

As fábricas `porQrCode` e `manual` tornam o caminho certo o mais curto de escrever.

---

## 6. `HistoricoDeFrequencia`: somente acréscimo, e dois caminhos de entrada

```java
public void registrar(RegistroDeFrequencia registro) {
    // aceita SOMENTE origem QR_CODE
    registros.add(registro);
}

public void corrigir(RegistroDeFrequencia correcao) {
    // exige origem MANUAL, responsável autorizado, motivo
    registros.add(correcao);
}
```

Os dois fazem `add`. Nenhum faz `set` ou `remove`. É isso que torna "corrigir" diferente
de "apagar".

**Por que dois métodos e não um.** Se houvesse só `registrar`, uma marcação manual poderia
entrar sem autorização, sem responsável e sem motivo — bastaria construir o registro. Com
`registrar` recusando origem `MANUAL`, o único caminho para uma intervenção humana passa
pela verificação de autorização.

**Por que a autorização entra pelo construtor.** RF-22 exige distinguir autorizado de não
autorizado, e quem sabe o perfil de alguém é o pacote `usuario`, do Augusto.

A operação existe lá: `OperacaoProtegida.REGISTRAR_FREQUENCIA`. Ela foi acrescentada ao
enum justamente para que o vocabulário de permissão da plataforma fique completo — não faz
sentido a identidade não saber nomear uma operação que o sistema protege. Criá-la quebrou a
compilação do `Organizador` até ele declarar que pode registrar frequência, que é o efeito
pretendido do `switch` exaustivo.

**O que isso não resolve:** de onde a minha classe tira a resposta. Se
`HistoricoDeFrequencia` importasse `usuario` para chamar `podeExecutar`, o pacote
`frequencia` herdaria a hierarquia inteira de usuário — e, por transitividade, tudo que ela
venha a depender — só para obter um booleano.

Então a divisão é: **o enum diz o que pode ser autorizado; o contrato entrega a resposta
pronta.** O que ficou aqui é um contrato de um método, no meu pacote.

```java
@FunctionalInterface
public interface AutorizacaoDeFrequencia {
    boolean podeLancarOuCorrigir(IdUsuario responsavelId);
}
```

A camada de aplicação o preenche com `usuario -> usuario.podeExecutar(REGISTRAR_FREQUENCIA)`. Nos
testes, `Cenario.autorizacaoDoOrganizador()` e `Cenario.autorizacaoNegada()` cobrem os dois
lados. A assinatura `corrigir(RegistroDeFrequencia)` prevista no plano foi preservada.

---

## 7. Presença é cálculo, não campo

```java
public SituacaoDePresenca calcularSituacao(PoliticaDeFrequencia politica) {
    return politica.calcular(registros());
}
```

Não existe campo `presente` em lugar nenhum dos dois pacotes. A situação é derivada a cada
chamada, a partir de registros imutáveis.

Três consequências:

**RF-23 fica reproduzível por construção.** Mesmos registros, mesma política, mesmo
resultado — `oCalculoEhReproduzivelENaoAlteraOsRegistros`.

**RN-17 fica satisfeita sem esforço.** Trocar a política muda o resultado do cálculo e não
toca em nada gravado. `trocarAPoliticaNaoReescreveOsRegistros` calcula com `EntradaESaida`
e `CheckInUnico` sobre a mesma lista e verifica que a lista continua idêntica.

**Uma correção manual muda a resposta sem reescrever o passado.**
`correcaoManualMudaASituacaoSemApagarALeituraOriginal` mostra `ValidacaoManual` devolvendo
`AUSENTE`, depois a correção sendo acrescentada, depois `PRESENTE` — com os dois registros
ainda no histórico.

> **Por que `EntradaESaida` devolve `PARCIAL` com só uma marcação.** Quem entrou e não
> registrou saída esteve presente em parte da atividade. Tratar isso como `AUSENTE`
> apagaria a participação; tratar como `PRESENTE` ignoraria o critério. `PARCIAL` é a
> resposta honesta, e quem decide o que fazer com ela é a regra do evento. Dois testes
> parametrizados cobrem entrada sem saída e saída sem entrada.

---

## 8. Os dois pacotes não se conhecem

`inscricao` não importa `frequencia`, e `frequencia` não importa `inscricao`. Isso é
proposital: são duas perguntas independentes — *"esta pessoa se inscreveu?"* e *"esta
pessoa apareceu?"*.

Quem precisa das duas ao mesmo tempo é a elegibilidade de avaliação do Igor (RF-26,
RN-13), e quem as compõe é um adaptador. Hoje ele vive em
`avaliacao/AtividadeIntegrada.java`, na árvore de testes:

```java
public boolean estaInscrito(IdUsuario participanteId) {
    Inscricao inscricao = inscricoes.get(participanteId);
    return inscricao != null && inscricao.estaConfirmada();
}

public boolean temPresencaValidada(IdUsuario participanteId) {
    HistoricoDeFrequencia historico = frequencias.get(participanteId);
    return historico != null
        && historico.calcularSituacao(politicaDeFrequencia) == SituacaoDePresenca.PRESENTE;
}
```

Repare que nenhuma das duas respostas é configurada: cada uma é a conclusão de uma regra
minha. Na fase de aplicação, o mesmo papel será desempenhado por um adaptador de produção.

---

## 9. Resumo das decisões

| # | Decisão | Alternativa descartada | Por quê |
|---|---|---|---|
| 1 | Vaga é `Set<IdInscricao>` | contador `int` | repetição da mesma requisição não pode consumir vaga extra (RF-14) |
| 2 | `ilimitado()` como valor | `null` ou limite infinito por convenção | quem consome não precisa testar se o controle existe |
| 3 | Validar antes de mutar em `cancelar` | liberar vaga e depois checar prazo | recusa fora do prazo deixaria vaga fantasma (RF-15) |
| 4 | `Instant` por parâmetro | `Instant.now()` | permite testar o minuto exato do prazo |
| 5 | `PoliticaDeInscricao` decide dentro do enum | `if (politica == ...)` em quem constrói | condicional não se espalha; quarta configuração é uma constante |
| 6 | `RegistroDeFrequencia` como `record` | `garantirImutabilidade()` | imutável por construção, não por chamada |
| 7 | `QR_CODE` proíbe responsável e motivo | aceitar e ignorar | preserva a distinção entre marcação automática e intervenção humana |
| 8 | `registrar` e `corrigir` separados | um método só | todo lançamento manual passa pela autorização |
| 9 | `AutorizacaoDeFrequencia` como contrato | `frequencia` importar `usuario` e chamar `podeExecutar` | o enum do Augusto nomeia a operação (`REGISTRAR_FREQUENCIA`); o contrato evita que este pacote herde a hierarquia de usuário para obter um booleano |
| 10 | Presença calculada a cada chamada | campo booleano `presente` | RF-23 reproduzível e RN-17 satisfeita por construção |
