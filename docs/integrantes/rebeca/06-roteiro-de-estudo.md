# 06 — Roteiro de estudo: inscrição, vagas e frequência

Ordem de leitura da minha parte, com o que observar em cada parada e perguntas para
verificar se você entendeu. Sete etapas, entre 3 e 4 horas com os exercícios.

**Como usar:** leia na ordem; cada etapa depende da anterior. Responda às perguntas
*antes* de ler a resposta.

---

## Antes de começar

```bash
cd "D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe"
mvn -pl dominio "-Dtest=ControleDeVagasTest,InscricaoTest,TokenDeFrequenciaTest,PoliticaDeFrequenciaTest,HistoricoDeFrequenciaTest" test
```

Deve dar **51 testes, 0 falhas, 0 erros**. Se não der, pare aqui.

---

## Etapa 1 — Vagas: por que não é um contador (35 min)

**Leia:** `inscricao/ControleDeVagas.java`
**Depois:** `inscricao/ControleDeVagasTest.java` — leia os sete nomes antes dos corpos

**O que observar:** não existe campo `int vagasUsadas`. Existe `Set<IdInscricao> reservas`,
e a contagem é `reservas.size()`.

### Perguntas

1. Um contador `int` atende "não confirmar acima do limite". Qual parte do critério de
   RF-14 ele **não** atende?
2. `reservar` com um identificador já presente faz `return` em vez de lançar exceção. Por
   que não é erro?
3. `ilimitado()` devolve um `ControleDeVagas`, e não `null`. O que isso poupa a quem
   consome?

<details>
<summary>Respostas</summary>

1. *"Repetição não consome vaga extra."* Se a mesma requisição chegar duas vezes — clique
   duplo, retry de rede —, o contador sobe duas vezes e o evento perde uma vaga que ninguém
   ocupa. O contador não guarda *quem* reservou, então não há como descobrir depois.
2. Porque a vaga já é daquela inscrição. O resultado desejado — "esta inscrição tem uma
   vaga" — já é verdadeiro. Lançar exceção obrigaria todo chamador a distinguir "falhou" de
   "já estava feito", que é exatamente o que idempotência evita.
3. Poupa o teste `if (vagas != null)` em todo ponto de uso. O controle desativado responde
   às mesmas mensagens; `temVagaDisponivel()` simplesmente devolve sempre `true`.
</details>

### Exercício

Em `reservar`, apague a linha `if (reservas.contains(inscricaoId)) return;`. **Testes que
devem falhar:** `repetirMesmaReservaNaoConsomeOutraVaga` e, em `InscricaoTest`,
`repetirAConfirmacaoNaoConsomeVagaExtra`. Repare que `naoConfirmaAcimaDoLimite` continua
passando — a proteção do limite e a idempotência são regras diferentes, e só a segunda
quebra.

---

## Etapa 2 — Transições atômicas (35 min)

**Leia:** `inscricao/SituacaoDaInscricao.java`, `PrazoDeCancelamento.java`, `Inscricao.java`
**Depois:** `inscricao/InscricaoTest.java`

**O que observar:** em `cancelar`, as duas últimas linhas são as únicas que mudam alguma
coisa. Tudo antes é verificação.

### Perguntas

1. O que aconteceria se `vagas.liberar(id)` viesse **antes** da checagem de prazo?
2. `permite` usa `!agora.isAfter(limite)`. Cancelar exatamente no instante do prazo é
   permitido ou não?
3. Nenhuma classe minha chama `Instant.now()`. Que teste isso torna possível?

<details>
<summary>Respostas</summary>

1. Um cancelamento fora do prazo lançaria a exceção **com a vaga já devolvida**. A
   inscrição continuaria `CONFIRMADA`, mas a vaga estaria livre para outra pessoa — uma
   vaga fantasma. O teste `cancelamentoForaDoPrazoPreservaConfirmacao` verifica os dois
   lados: situação e `reservadas()`.
2. Permitido. `isAfter` é estrito, então o instante igual ao limite não é "depois". É o
   teste `prazoAceitaOInstanteLimiteERecusaODepois`.
3. Torna possível testar o minuto exato do limite. Com o relógio real, "agora é exatamente
   o instante do prazo" seria irreproduzível.
</details>

### Exercício

Em `cancelar`, mova `vagas.liberar(id);` para antes do `if (!prazo.permite(agora))`.
**Teste que deve falhar:** `cancelamentoForaDoPrazoPreservaConfirmacao`, na asserção
`assertEquals(1, vagas.reservadas())` — não na exceção, que continua sendo lançada. É a
prova de que o teste cobre o *estado após a recusa*.

---

## Etapa 3 — A política de inscrição (20 min)

**Leia:** `inscricao/PoliticaDeInscricao.java`, depois o construtor de `Inscricao`

**O que observar:** `EVENTO_COM_ESCOLHA_DE_ATIVIDADES.validarAlvo` tem corpo vazio, com
um comentário explicando.

### Perguntas

1. Por que a validação do alvo fica dentro do enum, e não no construtor de `Inscricao`?
2. Aqui o corpo vazio é correto. No `ALERTAR` da `PoliticaDeConflito` do Israell, um corpo
   vazio seria errado. Qual é a diferença?
3. `validarAlvo` recebe só a atividade, não o evento. Por quê?

<details>
<summary>Respostas</summary>

1. Porque senão o bloco `if (politica == SOMENTE_EVENTO && ...)` teria de ser repetido em
   todo lugar que constrói uma inscrição. Dentro do enum, uma quarta configuração é uma
   constante nova e nada mais muda.
2. Aqui, "a atividade é opcional" significa literalmente que não há nada a validar — o
   vazio é a regra. Lá, "alertar" precisa produzir alguma coisa que quem chama possa
   exibir; um vazio transformaria "alertar" em "ignorar". Por isso o `ALERTAR` dele devolve
   a lista de conflitos.
3. Porque o evento é sempre obrigatório e já é validado pelo construtor de `Inscricao`.
   Passar o evento ao enum não acrescentaria decisão alguma.
</details>

---

## Etapa 4 — O token opaco (25 min)

**Leia:** `frequencia/TokenDeFrequencia.java`
**Depois:** `frequencia/TokenDeFrequenciaTest.java`

**O que observar:** o `record` tem **dois** componentes. E o padrão é
`[A-Za-z0-9_-]{8,}`.

### Perguntas

1. Há duas defesas contra RN-10 ("QR Code não carrega dado sensível"). Quais são, e qual
   é a mais forte?
2. Por que `ana@exemplo.com`, `Ana Souza` e `123.456.789-00` são todos recusados?
3. O que este domínio **não** consegue detectar, e por que a limitação está declarada em
   vez de contornada?

<details>
<summary>Respostas</summary>

1. A estrutural — o `record` só tem `valor` e `expiraEm`, então não existe campo onde um
   CPF caiba — e a de formato, que recusa textos legíveis. A estrutural é mais forte:
   formato se contorna, ausência de campo não.
2. O primeiro tem `@` e `.`; o segundo tem espaço; o terceiro tem pontos e hífen em
   posição inválida para o padrão. Nenhum casa com `[A-Za-z0-9_-]{8,}`.
3. Adulteração. Distinguir um token forjado de um legítimo exige assinatura criptográfica,
   que é infraestrutura — o plano a define como porta da camada de aplicação. Fingir que o
   domínio detecta isso seria pior do que declarar: o teste
   `tokenComValorDiferenteNaoCorrespondeAoEmitido` verifica só o que é verificável aqui.
</details>

### Exercício

Troque `!instante.isBefore(expiraEm)` por `instante.isAfter(expiraEm)` em
`exigirValidoEm`. **Teste que deve falhar:** `tokenNoInstanteExatoDaExpiracaoEhRecusado` —
o token passa a ser aceito no instante exato da expiração. Repare também que
`instanteNuloEhTratadoComoTokenInvalido` continua passando: as duas regras estão na mesma
linha, mas são independentes.

---

## Etapa 5 — O registro imutável (30 min)

**Leia:** `frequencia/TipoDeMarcacao.java`, `OrigemDaMarcacao.java`,
`RegistroDeFrequencia.java`
**Depois:** os três últimos testes de `PoliticaDeFrequenciaTest.java`

**O que observar:** o construtor compacto tem dois ramos — `MANUAL` **exige** responsável
e motivo; `QR_CODE` **proíbe** os dois.

### Perguntas

1. O diagrama 003 tinha `Presenca.garantirImutabilidade()`. Por que esse método é uma
   contradição?
2. Por que `QR_CODE` **proíbe** responsável, em vez de simplesmente ignorá-lo?
3. Para que servem as fábricas `porQrCode` e `manual`, se o construtor canônico já existe?

<details>
<summary>Respostas</summary>

1. Se a classe fosse imutável, não haveria o que garantir em tempo de execução. O método
   só existe porque a classe é mutável — e alguém precisa lembrar de chamá-lo, o que
   ninguém faz sempre. Com `record`, a imutabilidade é do tipo, não de uma chamada.
2. Porque aceitar e ignorar permitiria gravar uma leitura automática com um responsável
   inventado. A distinção entre marcação automática e intervenção humana é o coração de
   RN-11 e RN-12; se ela puder ser falsificada, a rastreabilidade some.
3. Para tornar o caminho certo o mais curto de escrever. `porQrCode(...)` tem quatro
   parâmetros e não deixa passar nenhum campo indevido; o construtor canônico tem sete e
   exige lembrar de passar `null` nos dois últimos.
</details>

---

## Etapa 6 — Presença calculada, histórico preservado (40 min)

**Leia:** `PoliticaDeFrequencia.java`, `CheckInUnico`, `EntradaESaida`, `ValidacaoManual`,
depois `HistoricoDeFrequencia.java`
**Depois:** `HistoricoDeFrequenciaTest.java` inteiro

**O que observar:** não existe campo `presente` em lugar nenhum. E `corrigir` faz `add`,
nunca `set` nem `remove`.

### Perguntas

1. Por que `EntradaESaida` devolve `PARCIAL` quando há só uma das duas marcações?
2. `registrar` recusa origem `MANUAL`. Que buraco isso fecha?
3. Como o código garante RN-17 ("mudança de configuração não reescreve registros
   históricos") sem nenhuma linha escrita especificamente para isso?

<details>
<summary>Respostas</summary>

1. Porque quem entrou e não registrou saída esteve presente em parte da atividade. Tratar
   como `AUSENTE` apagaria a participação; como `PRESENTE`, ignoraria o critério. `PARCIAL`
   é a resposta honesta, e quem decide o que fazer com ela é a regra do evento.
2. Fecha o caminho pelo qual uma marcação manual entraria no histórico sem autorização,
   sem responsável e sem motivo. Com a recusa, toda intervenção humana passa por
   `corrigir`, que verifica os três.
3. Porque a situação nunca é gravada — é derivada dos registros a cada chamada de
   `calcularSituacao`. Trocar a política muda o cálculo e não tem como tocar em nada
   gravado. `trocarAPoliticaNaoReescreveOsRegistros` verifica exatamente isso.
</details>

### Exercício

Em `HistoricoDeFrequencia.corrigir`, troque `registros.add(correcao)` por
`registros.set(registros.size() - 1, correcao)`. **Testes que devem falhar:**
`correcaoManualPreservaRegistroAnteriorEAutoria` (esperava 2 registros, encontra 1) e
`correcaoManualMudaASituacaoSemApagarALeituraOriginal` (a leitura `CHECK_IN` original
desaparece, e `CheckInUnico` passa a devolver `AUSENTE`). É a diferença entre corrigir e
apagar, medida por dois testes.

---

## Etapa 7 — Onde os meus dois pacotes se encontram (25 min)

**Leia:** `avaliacao/AtividadeIntegrada.java` e `avaliacao/ContratoAtividadeAvaliavelTest.java`

**O que observar:** `inscricao` e `frequencia` não se importam. Quem os junta é este
adaptador.

### Perguntas

1. Por que `inscricao` não importa `frequencia`, se as duas respostas quase sempre são
   consultadas juntas?
2. Em `AtividadeIntegrada`, nem `estaInscrito` nem `temPresencaValidada` são configurados
   diretamente. De onde vem cada resposta?
3. Rode o comando abaixo. O que ele prova?

   ```bash
   grep -rh "import br.ueg.eventos.dominio" \
     dominio/src/main/java/br/ueg/eventos/dominio/frequencia/ | sort -u
   ```

<details>
<summary>Respostas</summary>

1. Porque são perguntas independentes: *"esta pessoa se inscreveu?"* e *"esta pessoa
   apareceu?"*. Quem precisa das duas ao mesmo tempo é a elegibilidade do Igor, e juntar
   duas coisas é trabalho de quem as usa, não de quem as fornece. Se `frequencia`
   importasse `inscricao`, eu não conseguiria calcular presença de uma atividade sem
   inscrição obrigatória.
2. `estaInscrito` vem de `Inscricao.estaConfirmada()`; `temPresencaValidada` vem de
   `HistoricoDeFrequencia.calcularSituacao(new CheckInUnico()) == PRESENTE`. Cada uma é a
   conclusão de uma regra minha, e é isso que separa este teste de um dublê.
3. Que o pacote `frequencia` importa quatro tipos, todos de `comum`: `IdAtividade`,
   `IdUsuario`, `ErroDeDominio` e `ValorInvalido`. Prova que ele não conhece `usuario`
   — nem para autorizar —, `evento`, `programacao`, `inscricao` nem `avaliacao`.
</details>

---

## Ordem sugerida para a próxima leitura

Siga para `projetoAlvo/docs/06-roteiro-de-estudo.md`, do Igor. O subdomínio de avaliação
é o único que consome uma fronteira das minhas duas regras ao mesmo tempo, e o roteiro
dele mostra o outro lado do `ContratoAtividadeAvaliavelTest`.
