# 06 — Roteiro de estudo: usuário, acesso e evento

Ordem de leitura da minha parte, com o que observar em cada parada e perguntas para
verificar se você entendeu. Seis etapas, entre 2 e 3 horas se você fizer os exercícios.

**Como usar:** leia na ordem; cada etapa depende da anterior. Responda às perguntas
*antes* de ler a resposta.

---

## Antes de começar

```bash
cd "D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe"
mvn verify
```

Deve terminar com `BUILD SUCCESS` e `Tests run: 203, Failures: 0, Errors: 0`. Se não
terminar, pare aqui e resolva — estudar código que não roda é estudar suposições.

Depois, rode só a minha parte:

```bash
mvn -pl dominio "-Dtest=ObjetosDeValorDeUsuarioTest,AutorizacaoTest,UsuarioTest,PeriodoDoEventoTest,EventoTest" test
```

Deve dar **37 testes, 0 falhas**.

---

## Etapa 1 — Os objetos de valor (30 min)

**Leia:** `usuario/NomeDePessoa.java`, `usuario/Email.java`, `evento/PeriodoDoEvento.java`
**Depois:** `usuario/ObjetosDeValorDeUsuarioTest.java`, `evento/PeriodoDoEventoTest.java`

**O que observar:** os três são `record`, e toda a lógica está no construtor compacto.
Não há método `validar()` público que alguém possa esquecer de chamar.

### Perguntas

1. Por que a normalização do `Email` acontece **dentro** do construtor, e não no momento
   de comparar dois e-mails?
2. `PeriodoDoEvento` aceita `fim` igual a `inicio`, mas recusa `fim` anterior. Onde no
   código está essa diferença, e por que ela não é um descuido?
3. O que `Locale.ROOT` está fazendo no `toLowerCase` do `Email`?

<details>
<summary>Respostas</summary>

1. Porque `record` gera `equals` sobre os campos já atribuídos. Se a normalização fosse
   feita só na comparação, `new Email("Ana@ueg.br")` e `new Email("ana@ueg.br")` seriam
   objetos diferentes, e a detecção de duplicidade de RN-01 falharia sem ninguém notar.
2. Em `if (fim.isBefore(inicio))`. Não é descuido: um evento instantâneo é estranho, mas
   nenhuma regra o proíbe; um evento que termina antes de começar é impossível.
3. Evita a armadilha do idioma turco, em que o minúsculo de `I` não é `i`. Sem ele, a
   normalização mudaria conforme o idioma da máquina.
</details>

### Exercício

Apague a linha `valor = valor.trim().toLowerCase(Locale.ROOT);` de `Email` e rode a
suíte. **Teste que deve falhar:** `emailNormalizaEspacosExternosEMaiusculas`. Repare que
o teste de formato continua passando — a normalização e a validação são regras diferentes,
e o teste que quebra é exatamente o da regra que você removeu.

---

## Etapa 2 — A hierarquia selada (30 min)

**Leia:** `usuario/Usuario.java`, depois `Participante`, `Organizador`, `Administrador`
**Depois:** `usuario/UsuarioTest.java`

**O que observar:** `Usuario` é `sealed abstract`, os três subtipos são `final`, e o
campo `id` é `final`. `perfil()` não lê um campo: cada subtipo devolve uma constante.

### Perguntas

1. Por que `perfil()` é um método abstrato em vez de um campo `Perfil perfil`?
2. `atualizarDados` valida os dois parâmetros antes de atribuir qualquer um. O que
   aconteceria se ele atribuísse o nome primeiro e validasse o e-mail depois?
3. O que `sealed` impede, na prática?

<details>
<summary>Respostas</summary>

1. Porque um campo poderia ser trocado, e um `Participante` com `perfil = ADMINISTRADOR`
   seria representável. Sendo método, o perfil é consequência do tipo, e não há como
   divergir.
2. Uma chamada com nome válido e e-mail nulo deixaria o objeto com o nome novo e o e-mail
   antigo — um estado que ninguém pediu. Validar antes torna a operação tudo-ou-nada.
3. Impede criar um quarto perfil sem alterar a declaração de `Usuario`. Em troca, quem lê
   o código sabe que existem exatamente três casos.
</details>

---

## Etapa 3 — A matriz de permissão (25 min)

**Leia:** `usuario/OperacaoProtegida.java`, o `podeExecutar` dos três subtipos
**Depois:** `usuario/AutorizacaoTest.java`

**O que observar:** o `switch` de `Organizador` não tem `default`.

### Perguntas

1. Por que a ausência de `default` é uma decisão, e não um esquecimento?
2. Onde estaria a permissão se ela fosse implementada como uma classe `Autorizador` com
   `if (perfil == ORGANIZADOR)`? O que pioraria?
3. `REGISTRAR_FREQUENCIA` é a operação mais nova do enum, e quem precisava dela era a
   Rebeca. Por que o pacote `frequencia` continua sem importar `usuario`?

<details>
<summary>Respostas</summary>

1. Sem `default`, um `switch` sobre enum só compila se cobrir todos os casos. Quando
   alguém acrescenta uma operação, este arquivo deixa de compilar e obriga uma decisão
   explícita — em vez de a nova operação cair num `default -> false` invisível. Foi
   exatamente o que aconteceu quando `REGISTRAR_FREQUENCIA` foi criada.
2. A regra dos três perfis ficaria num único método, e acrescentar um perfil significaria
   editar código compartilhado. Além disso, a permissão deixaria de ser comportamento do
   usuário e viraria dado consultado por terceiros.
3. Porque são duas coisas diferentes. O enum diz **o que** pode ser autorizado — isso é
   vocabulário de identidade, e é meu. O contrato `frequencia.AutorizacaoDeFrequencia`
   entrega **a resposta pronta** a quem não precisa conhecer perfis. A camada de aplicação
   liga os dois com `usuario -> usuario.podeExecutar(REGISTRAR_FREQUENCIA)`. Se o pacote
   dela importasse o meu, herdaria toda a hierarquia de usuário para responder um booleano.
   Veja `docs/integrantes/rebeca/02-modelagem-e-decisoes.md`.
</details>

### Exercício

Acrescente uma constante nova e hipotética ao enum — `EMITIR_CERTIFICADO`, por exemplo — e
tente compilar:

```bash
mvn -pl dominio test-compile
```

**O que deve acontecer:** erro de compilação em `Organizador.java`, dizendo que o `switch`
não cobre todos os casos. Desfaça depois.

> Use uma constante **hipotética**: `REGISTRAR_FREQUENCIA` já existe no enum desde que
> RF-22 foi atendido, e acrescentá-la de novo não quebraria nada. O histórico dessa quebra
> real está em `02-modelagem-e-decisoes.md`, seção 3.

---

## Etapa 4 — O agregado `Evento` (35 min)

**Leia:** `evento/SituacaoDoEvento.java`, `evento/Evento.java`, `evento/EventoInvalido.java`
**Depois:** `evento/EventoTest.java` — 16 testes, leia todos os nomes antes do corpo

**O que observar:** a atribuição de `situacao` é sempre a **última** linha do método.

### Perguntas

1. Por que o construtor não recebe a situação como parâmetro?
2. `Evento` guarda `IdUsuario organizadorId`, e não um `Organizador`. Que dependência isso
   evita, e o que se perde?
3. Quais duas perguntas diferentes estão embutidas em "esta pessoa pode encerrar este
   evento"?

<details>
<summary>Respostas</summary>

1. Para que ninguém crie um evento já publicado pulando a etapa de rascunho. A situação
   inicial é uma regra, não uma escolha do chamador.
2. Evita que o pacote `evento` dependa da hierarquia inteira de usuário e, por
   transitividade, de tudo que ela venha a depender. Perde-se a possibilidade de chamar
   `organizador.podeExecutar(...)` de dentro do `Evento` — e isso é proposital, veja a
   pergunta 3.
3. *"Esta pessoa tem perfil de organizador?"*, que é do pacote `usuario`, e *"esta pessoa
   é a organizadora deste evento?"*, que é do pacote `evento`. A camada de aplicação faz
   as duas, em ordem.
</details>

### Exercício

Em `Evento.encerrar`, mova a linha `situacao = SituacaoDoEvento.ENCERRADO;` para **antes**
da verificação de situação. **Testes que devem falhar:**
`eventoEmRascunhoNaoPodeSerEncerrado` e `operadorDiferenteDoOrganizadorNaoEncerraEvento`
— não porque a exceção deixou de ser lançada, mas porque a asserção que verifica a
situação depois da exceção passa a encontrar `ENCERRADO`. É a prova de que os testes
cobrem o *estado após a recusa*, e não só a exceção.

---

## Etapa 5 — A fronteira com os outros pacotes (20 min)

**Leia:** `docs/integrantes/augusto/03-diagrama-usuario-evento.puml` e o PNG ao lado

**O que observar:** as setas que saem dos outros pacotes apontam para `IdUsuario` e
`IdEvento` — nunca para `Usuario` ou `Evento`.

### Pergunta

Rode:

```bash
grep -rn "import br.ueg.eventos.dominio" \
  dominio/src/main/java/br/ueg/eventos/dominio/evento/
```

Quais pacotes aparecem? O que isso prova?

<details>
<summary>Resposta</summary>

Só `comum`. Prova que o pacote `evento` não conhece programação, inscrição, frequência
nem avaliação — e que qualquer um desses pode mudar sem me obrigar a recompilar uma regra.
</details>

---

## Etapa 6 — O que fica fora do domínio (15 min)

**Leia:** a seção final de `01-recorte-de-requisitos.md` e a nota de vocabulário ao pé de
`05-rastreabilidade.md`.

### Pergunta

Enquanto `Credencial` não existia, por que ela não foi criada como classe vazia, só para o
diagrama ficar completo?

<details>
<summary>Resposta</summary>

Porque o item 10.1 exige que a simplificação seja **declarada**, e uma classe sem
comportamento declara o oposto: sugere que a regra existe. Uma tabela dizendo "não existe
ainda, porque depende de hash" é informação; uma classe vazia é ruído que ainda precisa ser
mantido — e que passa no diagrama sem passar em teste nenhum.

`Credencial` existe hoje, com `SenhaProtegida` ao lado, e o hash é calculado fora do domínio
por `Pbkdf2ServicoDeSenha`. A tabela que declarava a ausência virou a tabela que diz onde cada
item foi parar — e é essa continuidade que torna a declaração útil em vez de burocrática.
</details>

---

## Ordem sugerida para a próxima leitura

Depois desta parte, siga para `docs/integrantes/israell/06-roteiro-de-estudo.md`. O
pacote `programacao` consome `IdEvento` e `IdUsuario` daqui, e é o primeiro lugar onde
você vê a fronteira funcionando.
