# 06 — Roteiro de estudo: atividade, programação e agenda

Ordem de leitura da minha parte, com o que observar em cada parada e perguntas para
verificar se você entendeu. Seis etapas, entre 2 e 3 horas com os exercícios.

**Como usar:** leia na ordem; cada etapa depende da anterior. Responda às perguntas
*antes* de ler a resposta.

---

## Antes de começar

```bash
cd "D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe"
mvn -pl dominio "-Dtest=AtividadeTest,ProgramacaoTest,AgendaPessoalTest" test
```

Deve dar **30 testes, 0 falhas, 0 erros**. Se não der, pare aqui.

---

## Etapa 1 — Os objetos de valor (25 min)

**Leia:** `TipoDeAtividade.java`, `Trilha.java`, `Categoria.java`, `Local.java`,
`HorarioDaAtividade.java`
**Depois:** os sete primeiros testes de `AtividadeTest.java`

**O que observar:** os quatro primeiros são quase idênticos — validam e normalizam um
nome. `HorarioDaAtividade` é o único com comportamento próprio: `sobrepoe`.

### Perguntas

1. Por que `TipoDeAtividade` é um `record` sobre texto e não um `enum`?
2. `sobrepoe` usa `inicio.isBefore(outro.fim) && outro.inicio.isBefore(fim)`. Por que as
   duas comparações são estritas, e o que mudaria com `!isAfter`?
3. `HorarioDaAtividade` recusa início e fim em fusos diferentes. Que problema isso evita?

<details>
<summary>Respostas</summary>

1. Porque RF-05 pede tipos "sem categoria acadêmica fixa": a equipe precisa criar
   "Mostra de Software" sem recompilar. Um `enum` fecharia a lista. A troca aceita é
   perder a proteção contra erro de digitação — está registrada no `01`.
2. Comparação estrita faz com que atividades **encostadas** não conflitem: 10h–11h e
   11h–12h são compatíveis. Com `!isAfter`, as duas passariam a conflitar no instante
   exato das 11h, e ninguém conseguiria emendar duas atividades na mesma sala. O teste é
   `horariosEncostadosNaoSaoSobrepostos`.
3. Evita que `fuso()` tenha de escolher arbitrariamente entre dois fusos. RN-20 fala em
   *o* fuso do evento, e um horário com dois fusos não tem um.
</details>

### Exercício

Troque `!fim.isAfter(inicio)` por `fim.isBefore(inicio)` no construtor de
`HorarioDaAtividade`. **Teste que deve falhar:**
`horarioComFimAnteriorOuIgualAoInicioEhRecusado` — porque uma atividade de duração zero
passa a ser aceita. Diferente do `PeriodoDoEvento` do Augusto, que aceita início igual ao
fim, aqui uma atividade instantânea não faz sentido: ninguém participa dela.

---

## Etapa 2 — O agregado `Atividade` (30 min)

**Leia:** `Atividade.java`, `VinculoDePessoa.java`, `PapelNaAtividade.java`
**Depois:** o restante de `AtividadeTest.java`

**O que observar:** o construtor valida tudo antes de atribuir; `categoria()` devolve
`Optional`; `vinculos()` devolve lista imutável.

### Perguntas

1. Por que `categoria()` devolve `Optional<Categoria>` em vez de poder devolver `null`?
2. `conflitaCom` compara local **e** horário. Por que não só o horário?
3. `Atividade` guarda `IdEvento`, e não `Evento`. Que dependência isso evita?

<details>
<summary>Respostas</summary>

1. Porque o compilador passa a obrigar quem consome a decidir o que fazer com a ausência.
   Com `null`, o esquecimento vira `NullPointerException` em produção; com `Optional`, vira
   erro de compilação.
2. Porque RN-03 permite atividades simultâneas em locais diferentes. Comparar só o horário
   bloquearia duas oficinas às 14h em laboratórios distintos — o teste
   `locaisDiferentesPodemOcorrerAoMesmoTempo` fixa isso.
3. Evita que o pacote `programacao` dependa do pacote `evento` e, por transitividade, de
   `usuario`. O que a atividade precisa do evento é apenas saber a qual pertence.
</details>

### Exercício

Em `Atividade.vinculos()`, troque `Collections.unmodifiableList(vinculos)` por
`vinculos`. **Teste que deve falhar:** `vinculosSaoDevolvidosSomenteParaLeitura`, porque
`clear()` deixa de lançar `UnsupportedOperationException` — e passa a apagar os vínculos
de dentro do agregado.

---

## Etapa 3 — A política única de conflito (30 min)

**Leia:** `PoliticaDeConflito.java`, depois `Programacao.adicionar` e
`AgendaPessoal.adicionar`

**O que observar:** os dois chamam `politica.validar(...)`, mas passam candidatas
diferentes.

### Perguntas

1. `Programacao` passa `noMesmoLocal(atividade)` e `AgendaPessoal` passa
   `List.copyOf(itens)`. Por que a diferença não viola RN-07 ("política única")?
2. Por que `ALERTAR` devolve a lista de conflitos em vez de simplesmente não fazer nada?
3. Em `AgendaPessoal.adicionar`, a verificação de duplicidade vem **antes** da política.
   O que aconteceria se viesse depois?

<details>
<summary>Respostas</summary>

1. Porque o que a política decide é a **ação** — bloquear ou alertar — e essa é uma só. O
   que muda é *quem concorre*: na grade, o recurso disputado é o espaço; na agenda, é a
   própria pessoa, que não pode estar em dois lugares ao mesmo tempo. Quem tem o contexto
   escolhe as candidatas.
2. Porque um ramo vazio não é um alerta, é a ausência de comportamento — e não haveria o
   que testar nem o que exibir ao usuário. Devolvendo os conflitos, quem chama tem a
   informação e o teste tem o que asserir.
3. A atividade conflitaria consigo mesma — seu horário se sobrepõe ao dela própria — e a
   segunda seleção viraria `ConflitoDeHorario` em vez de uma repetição inofensiva. RF-16
   pede "sem duplicidade", não "erro na repetição".
</details>

### Exercício

Em `AgendaPessoal.adicionar`, mova o bloco `if (jaSelecionada(atividade)) return List.of();`
para **depois** da chamada a `politica.validar(...)`. **Teste que deve falhar:**
`atividadeSelecionadaDuasVezesNaoDuplicaAgenda`, com `ConflitoDeHorario` — exatamente o
sintoma descrito na resposta 3.

---

## Etapa 4 — O filtro composto (25 min)

**Leia:** `FiltroDeProgramacao.java`, depois `Programacao.consultar`
**Depois:** `ProgramacaoTest.java`

**O que observar:** o método `criterio` é genérico e serve aos cinco campos; o único caso
com nuance é a categoria.

### Perguntas

1. O que `criterio(null, extrator)` devolve, e por que isso é o comportamento certo para
   um campo não informado?
2. Por que a categoria usa `a -> a.categoria().orElse(null)` em vez de
   `Atividade::categoria`?
3. `consultar` devolve `Stream.toList()`. Que garantia isso dá além da ordenação?

<details>
<summary>Respostas</summary>

1. Devolve `atividade -> true`: um critério que aceita tudo. Um campo não informado não
   deve restringir a consulta — filtrar por "trilha nenhuma" traria zero resultados, que
   não é o que o usuário quer ao deixar o campo vazio.
2. Porque `Atividade::categoria` devolve `Optional<Categoria>`, e o esperado é uma
   `Categoria`. Extraindo com `orElse(null)`, uma atividade sem categoria produz `null`, e
   `esperado.equals(null)` é falso — ausência não corresponde a nenhuma categoria. É o
   teste `atividadeSemCategoriaNaoEntraEmFiltroDeCategoria`.
3. Devolve lista imutável. Sem isso, quem consulta poderia fazer
   `programacao.consultar(f).add(...)` ou `.clear()` e mexer numa cópia achando que mexe
   na grade — ou pior, se fosse a lista interna, mexeria mesmo.
</details>

---

## Etapa 5 — O contrato que eu publico (25 min)

**Leia:** `AtividadeAvaliavel.java`
**Depois:** `avaliacao/AtividadeIntegrada.java` e `avaliacao/ContratoAtividadeAvaliavelTest.java`

**O que observar:** `Atividade` **não** implementa `AtividadeAvaliavel`. Quem implementa é
um adaptador que compõe três domínios.

### Perguntas

1. Por que a interface tem quatro métodos e não expõe `horario()`, `local()` ou
   `vinculos()`?
2. Por que a `Atividade` não implementa a interface que o próprio pacote dela declara?
3. Em que sentido isso é inversão de dependência?

<details>
<summary>Respostas</summary>

1. Porque a avaliação não precisa deles. Interface pequena é interface que não trava a
   evolução dos dois lados: eu posso acrescentar campos à `Atividade` sem obrigar o Igor a
   recompilar nada.
2. Porque `estaInscrito` e `temPresencaValidada` dependem de inscrição e frequência, que
   são da Rebeca. Se a `Atividade` respondesse a elas, meu pacote passaria a importar
   `inscricao` e `frequencia` — e voltaríamos à classe do diagrama 003.
3. Porque quem declara o contrato é o **cliente** (a avaliação precisava dele) e quem o
   satisfaz é um adaptador externo. A avaliação não depende de `Atividade`, `Inscricao` ou
   `HistoricoDeFrequencia`: depende de uma interface de quatro métodos. Verifique:

   ```bash
   grep -rh "import br.ueg.eventos.dominio" \
     dominio/src/main/java/br/ueg/eventos/dominio/avaliacao/ | sort -u
   ```

   O único import externo a `comum` é `programacao.AtividadeAvaliavel`.
</details>

---

## Etapa 6 — A fronteira medida (15 min)

Rode:

```bash
grep -rh "import br.ueg.eventos.dominio" \
  dominio/src/main/java/br/ueg/eventos/dominio/programacao/ | sort -u
```

### Pergunta

Quantos tipos aparecem, de quais pacotes, e o que isso prova sobre o diagrama 003
original?

<details>
<summary>Resposta</summary>

Cinco tipos, todos de `comum`: `IdAtividade`, `IdEvento`, `IdUsuario`, `ErroDeDominio` e
`ValorInvalido`. Prova que a `Atividade` do diagrama 003 — que calculava vagas, presença e
gerava QR Code — foi realmente desmontada: se aqueles métodos tivessem ficado, este
comando listaria imports de `inscricao` e `frequencia`.
</details>

---

## Ordem sugerida para a próxima leitura

Siga para `docs/integrantes/rebeca/06-roteiro-de-estudo.md`. Metade do que saiu da minha
`Atividade` foi parar lá, e é onde você vê o outro lado da refatoração.
