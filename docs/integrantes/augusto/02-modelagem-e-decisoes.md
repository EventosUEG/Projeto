# 02 — Modelagem e decisões: usuário, acesso e evento

Como cheguei de requisitos escritos em português a um conjunto de classes, e por que
cada responsabilidade ficou onde ficou.

---

## 1. O ponto de partida: um `Usuario` com um campo `tipo`

O desenho ingênuo seria:

```java
class Usuario {
    String nome;
    String email;
    String tipo;              // "PARTICIPANTE", "ORGANIZADOR", "ADMINISTRADOR"

    boolean podeExecutar(String operacao) {
        if (tipo.equals("ADMINISTRADOR")) return true;
        if (tipo.equals("ORGANIZADOR") && operacao.equals("GERENCIAR_EVENTO")) return true;
        return false;
    }
}
```

Parece razoável até você tentar responder três perguntas.

**Onde está escrito o que um organizador pode fazer?** Dentro de um `if`, misturado com
o que os outros perfis podem. Acrescentar um perfil significa editar esse método e
torcer para não quebrar os outros dois ramos.

**O que acontece se alguém escrever `"ORGANIZADO"`?** Nada. Compila, roda, e o usuário
silenciosamente não pode fazer nada. O erro só aparece em produção.

**O que impede alguém de fazer `usuario.tipo = "ADMINISTRADOR"`?** Nada.

As três respostas apontam para o mesmo problema: o tipo do usuário é um **dado**, quando
deveria ser um **comportamento**.

---

## 2. A decisão central: hierarquia selada em vez de campo de tipo

```java
public sealed abstract class Usuario permits Participante, Organizador, Administrador {
    public abstract Perfil perfil();
    public abstract boolean podeExecutar(OperacaoProtegida operacao);
}
```

Três consequências práticas:

**Cada perfil responde por si.** A permissão do organizador está dentro de
`Organizador`, e só lá. Ler o que um organizador pode fazer é abrir um arquivo de vinte
linhas — não caçar ramos de `if` espalhados.

**`sealed` fecha a hierarquia.** Ninguém cria um quarto perfil sem alterar a declaração
de `Usuario`. Isso é proposital: perfil é uma decisão do projeto, não uma extensão livre.
Em troca, quem lê o código sabe que existem exatamente três casos.

**`final` nos subtipos.** `Participante`, `Organizador` e `Administrador` são `final`.
Ninguém herda de `Organizador` para "ajustar" uma permissão.

> **Alternativa descartada:** um enum `Perfil` com o método `podeExecutar` dentro dele,
> sem subclasses de `Usuario`. Funcionaria para a permissão, mas o `Perfil` não teria
> onde guardar nome e e-mail, e a hierarquia seria necessária de qualquer forma quando
> os perfis passarem a ter dados próprios — o organizador tem eventos, o participante tem
> inscrições. O enum continua existindo, mas para **identificar** o perfil em consultas e
> relatórios, não para decidir permissão.

---

## 3. `podeExecutar` com `switch` exaustivo: o compilador como revisor

```java
@Override
public boolean podeExecutar(OperacaoProtegida operacao) {
    return switch (exigirOperacao(operacao)) {
        case GERENCIAR_EVENTO, ENCERRAR_EVENTO, REGISTRAR_FREQUENCIA -> true;
        case GERENCIAR_USUARIOS -> false;
    };
}
```

Repare que não há `default`. Isso é deliberado. Um `switch` sobre enum sem `default` só
compila se todos os casos estiverem cobertos.

Um `default -> false` seria mais curto e teria custo real: novas operações ficariam
proibidas por acidente, e a proibição seria invisível.

### O teste dessa decisão já aconteceu

`REGISTRAR_FREQUENCIA` não estava no enum original. Ela foi criada depois, para atender
RF-22, e a consequência foi imediata:

```text
Organizador.java:[18,16] the switch expression does not cover all possible input values
```

O projeto parou de compilar até alguém responder "o organizador pode registrar
frequência?". Com um `default -> false`, a resposta teria sido "não" — silenciosamente,
sem ninguém decidir, e o requisito teria falhado em produção com um erro de permissão que
ninguém saberia explicar.

É a diferença entre uma omissão que o compilador cobra e uma que o usuário descobre.

**Consequência para a equipe:** o domínio de frequência da Rebeca continua **sem importar
este pacote**. Ele publica o contrato `AutorizacaoDeFrequencia`, e a camada de aplicação o
preenche com `usuario -> usuario.podeExecutar(REGISTRAR_FREQUENCIA)`. O enum diz *o que*
pode ser autorizado; o contrato entrega *a resposta pronta* a quem não precisa conhecer
perfis. A decisão está registrada no dossiê dela.

---

## 4. Objetos de valor: `Email` e `NomeDePessoa`

Os dois são `record` com construtor compacto que valida e normaliza.

```java
public record Email(String valor) {
    public Email {
        if (valor == null) throw new ValorInvalido("O e-mail não pode ser nulo.");
        valor = valor.trim().toLowerCase(Locale.ROOT);
        if (!valor.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new ValorInvalido("O e-mail informado é inválido.");
        }
    }
}
```

**Por que não `String email` com validação no serviço?** Porque a validação escaparia.
Com `String`, todo ponto que recebe um e-mail precisa lembrar de validar. Com `Email`, é
impossível ter um `Email` inválido: o construtor é o único caminho.

**Por que normalizar dentro do construtor, e não na comparação?** Porque `record` gera
`equals` sobre os campos. Se a normalização acontecesse fora, `new Email("Ana@ueg.br")` e
`new Email("ana@ueg.br")` seriam objetos diferentes — e a detecção de duplicidade de
RN-01 falharia silenciosamente. Normalizando no construtor, `equals` já compara contas, e
não textos.

`Locale.ROOT` no `toLowerCase` evita a armadilha do idioma turco, em que `I` minúsculo
não é `i`. Custa uma palavra e elimina um bug que só apareceria numa máquina configurada
em outro idioma.

**`NomeDePessoa`** faz o mesmo em escala menor: recusa nulo, remove espaços das pontas e
recusa o que sobra vazio. Não valida formato — nome de pessoa não tem formato.

---

## 5. `Evento`: invariantes dentro do agregado

```java
public Evento(IdEvento id, IdUsuario organizadorId, PeriodoDoEvento periodo) {
    // ... valida os três, sem nenhum nulo
    this.situacao = SituacaoDoEvento.RASCUNHO;
}
```

Três decisões aqui.

**O evento nasce válido.** Não existe `Evento` com período nulo esperando alguém chamar
`setPeriodo`. Se os dados não formam um evento, o construtor lança.

**O evento nasce em `RASCUNHO`.** A situação inicial não é parâmetro. Ninguém cria um
evento já publicado pulando a etapa de rascunho.

**O organizador é um `IdUsuario`, não um `Organizador`.** Esta é a decisão de acoplamento
mais importante do pacote. Se `Evento` guardasse um `Organizador`, o pacote `evento`
dependeria da hierarquia inteira de usuário — e, por transitividade, de tudo que ela
venha a depender. O que o evento precisa saber é apenas *quem* é o organizador, para
comparar com o operador de uma transição. Um identificador basta.

> **Alternativa descartada:** guardar o `Organizador` para poder chamar
> `organizador.podeExecutar(ENCERRAR_EVENTO)` dentro de `encerrar`. Rejeitada porque
> misturaria duas perguntas diferentes: *"esta pessoa tem perfil de organizador?"* —
> que é do pacote `usuario` — e *"esta pessoa é a organizadora deste evento?"* — que é do
> pacote `evento`. A camada de aplicação faz as duas, em ordem.

---

## 6. A máquina de estados e a ordem das validações

```java
public void encerrar(OperadorDoEvento operador) {
    exigirOperador(operador);
    if (situacao != SituacaoDoEvento.PUBLICADO) {
        throw new EventoInvalido("Somente evento publicado pode ser encerrado.");
    }
    situacao = SituacaoDoEvento.ENCERRADO;
}
```

A atribuição é a **última** linha. Toda validação acontece antes. Isso não é estilo: é o
que garante que uma tentativa recusada deixe o evento exatamente como estava. Os testes
`operadorDiferenteDoOrganizadorNaoEncerraEvento` e `eventoEmRascunhoNaoPodeSerEncerrado`
verificam a situação depois da exceção, não só a exceção.

`SituacaoDoEvento` não tem setter público. As únicas duas portas são `publicar` e
`encerrar`, e as duas têm nome de ação — quem lê o código de quem chama vê a intenção,
não a mecânica.

---

## 7. `PeriodoDoEvento` e a decisão sobre fuso

```java
if (!inicio.getZone().equals(fim.getZone())) {
    throw new ValorInvalido("O início e o fim do evento devem usar o mesmo fuso horário.");
}
```

Esta regra não estava no requisito. Foi uma decisão nossa, e vale explicar o porquê.

`ZonedDateTime` permite `2026-09-10T10:00-03:00[America/Sao_Paulo]` como início e
`2026-09-10T12:00-04:00[America/La_Paz]` como fim. Isso é um período válido em tempo
absoluto — mas `fuso()` teria de escolher um dos dois para responder, e qualquer escolha
seria arbitrária. Pior: RN-20 manda que todos os horários do evento usem "o fuso
configurado no evento", e um evento com dois fusos não tem *o* fuso.

Recusar a construção elimina a ambiguidade na origem. O custo, registrado como decisão:
um evento genuinamente multizona exigiria rever este objeto de valor e seus testes.

`fim.isBefore(inicio)` é recusado, mas `fim.equals(inicio)` é permitido — um evento
instantâneo é estranho, não impossível, e não há regra que o proíba.

---

## 8. Resumo das decisões

| # | Decisão | Alternativa descartada | Por quê |
|---|---|---|---|
| 1 | Hierarquia selada `Usuario` | campo `String tipo` com `if` | permissão vira comportamento de cada perfil; compilador impede tipo inválido |
| 2 | `switch` exaustivo sem `default` | `default -> false` | nova operação obriga decisão explícita, em vez de virar proibição invisível |
| 3 | `Email` e `NomeDePessoa` como `record` | `String` validada no serviço | impossível existir valor inválido; `equals` compara contas, não textos |
| 4 | `Evento` guarda `IdUsuario` | guardar `Organizador` | separa "tem perfil de organizador" de "é o organizador deste evento" |
| 5 | Situação sem setter, transições nomeadas | `setSituacao(...)` | impede pular etapa e torna a intenção visível em quem chama |
| 6 | Validar antes de mutar | validar depois | recusa preserva o estado anterior, e o teste verifica isso |
| 7 | Período recusa fusos diferentes | aceitar e escolher um | elimina ambiguidade que RN-20 não resolveria |
