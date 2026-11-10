# Decisões do projeto

Atende ao **item 11.1.4** do PDF de requisitos: *"Registro curto das decisões D-01 a D-08
e das principais refatorações, com problema, alternativa e efeito no projeto."*

**As oito decisões do PDF foram tomadas em 10/09/2026**, na reunião de orientação, e
destravaram o início da fase de aplicação. Duas delas seguiram abertas depois disso e foram
fechadas na fase de integração — a coluna **Estado** descreve a situação de hoje, 15/09/2026,
não a da data em que a decisão foi tomada.

---

## Decisões arquiteturais exigidas pelo PDF (seção 8.2)

| ID | Decisão | Escolha | Estado |
|---|---|---|---|
| [D-01](D-01.md) | Framework de interface desktop | **Swing** | decidida |
| [D-02](D-02.md) | Framework da API e autenticação | **Javalin + sessão HTTP** | decidida |
| [D-03](D-03.md) | Banco relacional e migração do esquema | **MariaDB 12.2 + `schema.sql`** | decidida |
| [D-04](D-04.md) | Tecnologia do site e consumo da API | **HTML/CSS/JS puro** | decidida |
| [D-05](D-05.md) | QR Code: validade e prevenção de duplicidade | token opaco + emissão guardada no banco | **fechada em 13/09** — porta implementada, consumo registrado |
| [D-06](D-06.md) | Políticas configuráveis de inscrição, frequência e avaliação | cinco políticas polimórficas | decidida e implementada |
| [D-07](D-07.md) | Padrões de projeto aplicados | oito padrões, com efeito medido | decidida e implementada |
| [D-08](D-08.md) | Estratégia de testes, refatorações e dados de demonstração | TDD com RED preservado | **decidida e implementada** — dados de demonstração entregues em 13/09 |

---

## Decisões de equipe

Não têm numeração no PDF, mas mudam a arquitetura ou a divisão do trabalho.

| Quando | Decisões | Contexto |
|---|---|---|
| 10/09/2026 | E-01 a E-05 | reunião de orientação |
| 12/09/2026 | E-06, E-07 | tarefas A-2 a A-6 — portas e adaptador em memória |
| 12/09/2026 | E-08, E-09, E-10, E-11 | plano `008` — segurança, adaptadores, integração e conferência dos comandos |
| 12/09/2026 | E-12 a E-15 | cobertura das telas — três defeitos achados ao ligar as interfaces |
| 12/09/2026 | E-16, E-17 | a programação do organizador e o nome do palestrante |
| 13/09/2026 | **D-05 fechada** | token de frequência passa a ser guardado — ver `docs/decisoes/D-05.md` |
| 13/09/2026 | E-18, E-19, E-20 | os atributos que faltavam em RF-04, RF-13, RF-15 e RF-29 |
| 14/09/2026 | **adendo à E-11** | o `skip` do `exec:java` deixou de bastar |
| 14/09/2026 | E-21 a E-24 | gestão no site, autorização de perfil, acesso do administrador e RF-25 |
| 14/09/2026 | **E-25** | remoção da tolerância de marcação |
| 14/09/2026 | **E-26** | o administrador altera evento alheio — plano de contingência (RN-18) |
| 14/09/2026 | **E-27** | `gestao.js` ganha testes de comportamento; Node é opcional |
| 10/09/2026 | **E-28** | escopo da entrega: apenas os requisitos **obrigatórios** — tomada em 10/09, registrada em 14/09 |

### E-01 · Onde vive o frontend

**Problema.** A pasta `projetoAlvoEquipe` nasceu com a instrução "não criar frontend",
mas RNF-02 e o item 8.1 exigem desktop **e** site consumindo a mesma API.

**Alternativas.** Frontend em repositório separado — preservaria a instrução ao pé da
letra, mas duplicaria build e dificultaria evidenciar RNF-02. Entregar só o site,
declarando a simplificação do item 10.1 — mais barato, porém o item 8.1 lista a interface
desktop como adaptador esperado.

**Decisão.** `aplicacao`, `api`, `desktop` e `site` passam a ser **módulos Maven irmãos de
`dominio`**, no mesmo reactor. A instrução original valeu para a fase de domínio, que está
concluída.

**Efeito.** Um único `mvn verify` prova o conjunto, e RNF-02 fica demonstrável sem
artifício: os dois adaptadores de entrada chamam a mesma API.

---

### E-02 · A agenda é gerada pela inscrição

**Problema.** As anotações da equipe (13/08) determinam que *"o usuário NÃO MONTE
AGENDA"*. O RF-16, obrigatório, diz *"permitir ao participante selecionar atividades de
interesse"*. RN-08 diz que a agenda deriva das *"escolhas e inscrições válidas"*.

**Alternativas.** Aceitar as duas fontes — inscrição alimenta e o participante ainda
acrescenta. Manter só a seleção manual, como o domínio já implementa.

**Decisão.** A agenda é **gerada exclusivamente a partir das inscrições confirmadas**. O
participante não acrescenta itens à mão.

> **Condição para que RF-16 continue atendido.** A "seleção de atividades de interesse"
> passa a acontecer **no momento da inscrição**. Isso só é verdade se o evento usar
> `PoliticaDeInscricao.POR_ATIVIDADE` ou `EVENTO_COM_ESCOLHA_DE_ATIVIDADES`. Num evento
> configurado como `SOMENTE_EVENTO` não existe escolha alguma, e RF-16 ficaria descoberto.
>
> **Portanto:** a base de demonstração deve conter ao menos um evento com escolha de
> atividades, e o roteiro de CA-03 deve mostrar o participante escolhendo.

**Efeito.** `AgendaPessoal` não muda; muda quem a chama. O método `adicionar` deixa de ser
exposto ao participante e passa a ser invocado pelo caso de uso de inscrição. Os 6 testes
de `AgendaPessoalTest` continuam válidos.

---

### E-03 · O conflito de horário impede a inscrição

**Problema.** As anotações determinam que o conflito deve *"impedir a inscrição"*. A
implementação verifica conflito ao adicionar na agenda. Os pacotes `programacao` e
`inscricao` têm donos diferentes e não se importam mutuamente.

**Alternativas.** Verificar nos dois pontos. Manter apenas na agenda, como RF-18 permite.

**Decisão.** O **caso de uso de inscrição** consulta a programação, aplica a mesma
`PoliticaDeConflito` e só então confirma.

**Efeito.** Cumpre a decisão da equipe **sem acoplar os pacotes de domínio**: quem cruza a
fronteira é a camada de aplicação, que é o lugar certo para orquestração. A política
continua única, como RN-07 exige. A verificação já existente em `AgendaPessoal` permanece
como guarda defensiva.

---

### E-04 · Dono do `AvaliacaoRepository`

**Problema.** A divisão de 18/08 — feita com o Igor afastado — atribuía `Avaliacao` e
`AvaliacaoRepository` ao Israell. A readequação de 01/09 devolveu `Avaliacao` ao Igor, sem
mencionar o repositório.

**Decisão.** **Igor**, por ser o dono do pacote `avaliacao`.

**Efeito.** Nenhum retrabalho — a porta ainda não existia quando a decisão foi tomada. Ela
foi criada depois, na fase de aplicação: `AvaliacaoRepository` em `aplicacao/porta`, com
`AvaliacaoJdbc` em `infraestrutura`, ambos do Igor, como a decisão previa.

---

### E-05 · Rebalanceamento de carga

**Problema.** A divisão estrita por pacote colocava o Augusto no caminho crítico inteiro —
persistência-base, API, os dois relatórios e a exportação CSV — enquanto o Igor ficava com
a carga mais leve.

**Decisão.** A **interface desktop inteira passa a ser do Igor**. Augusto mantém
persistência-base, API, relatórios e CSV.

**Efeito.** O trabalho de tela fica concentrado em uma pessoa, e o Igor assume um
adaptador de entrada completo — que é evidência direta de ROO-09. Ver `007 - Plano de Ação
e Cronograma.md` §6 para a distribuição atualizada.

---

### E-06 · Nome e identidade da porta de frequência

**Tomada em 12/09/2026, durante a execução das tarefas A-4 e A-6.**

**Problema.** As anotações da equipe previam `PresencaRepository`. O agregado realmente
implementado chama-se `frequencia.HistoricoDeFrequencia`, e — pior — **não tinha identidade
alguma**: o construtor recebia apenas a `AutorizacaoDeFrequencia`. Sem chave, não havia como
um repositório guardá-lo nem recuperá-lo.

**Alternativas.**

1. Manter o nome `PresencaRepository` das anotações. Rejeitada: no domínio, presença é
   `SituacaoDePresenca`, **resultado** de `calcularSituacao(politica)`. Ela muda quando a
   política muda, sem que nenhum registro seja reescrito. Uma porta com esse nome prometeria
   persistir o que é derivado, e convidaria alguém a gravar uma coluna `presente` que passaria
   a divergir dos registros — exatamente o defeito que RN-12 e RN-17 tentam impedir.
2. Definir a chave só na camada de aplicação, como um `record` em `porta`. Rejeitada: o
   adaptador receberia a chave por parâmetro em `guardar`, e nada impediria guardar o
   histórico de uma pessoa sob a chave de outra.
3. Dar identidade ao agregado. **Escolhida.**

**Decisão.** A porta chama-se **`HistoricoDeFrequenciaRepository`** e o domínio ganhou
`frequencia.ChaveDeFrequencia(participanteId, atividadeId)`, agora exigida pelo construtor de
`HistoricoDeFrequencia`. A chave é natural, não artificial: não existe segundo histórico da
mesma pessoa na mesma atividade.

**Efeito.** Além de tornar o agregado persistível, a mudança **corrigiu um defeito que já
existia**. O javadoc da classe dizia "histórico de frequência de um participante em uma
atividade", mas o agregado aceitava marcações de qualquer pessoa e de qualquer atividade — a
promessa dependia de quem chamasse. Agora `registrar` e `corrigir` recusam marcação fora da
chave. Quatro testes novos cobrem isso, mais cinco da própria chave. Os sete testes que já
existiam continuaram válidos; só os quatro pontos de construção nos testes mudaram.

> **Para quem for escrever o adaptador JDBC (B-3t).** A chave primária da tabela de
> frequência é o par `(participante_id, atividade_id)`, não um UUID gerado.

---

### E-07 · `Evento` passa a publicar a própria identidade

**Tomada em 12/09/2026, durante a execução da tarefa A-2.**

**Problema.** `Evento` guardava `id`, `organizadorId` e `periodo` em campos privados e não
expunha nenhum dos três. Só `situacao()` e `estaVisivelPublicamente()` eram públicos. Um
repositório não conseguia nem descobrir sob qual chave guardar o agregado, e RF-06 — o
organizador vê os seus eventos — não tinha como ser respondido.

**Alternativas.** Passar o `IdEvento` por parâmetro em `guardar(id, evento)`. Rejeitada pelo
mesmo motivo da alternativa 2 de [E-06]: permitiria guardar um agregado sob chave que não é a
dele.

**Decisão.** `Evento` publica `id()`, `organizadorId()` e `periodo()`.

**Efeito.** Nenhuma invariante afrouxou: os três campos continuam `final` e nada passou a ser
modificável de fora. Três testes novos. É o que permitiu `EventoRepository.listarDoOrganizador`
e `EventoEmMemoria` extrair a chave do próprio agregado, como as outras cinco portas.

---

### E-08 · PBKDF2 em vez de Argon2 ou bcrypt

**Tomada em 12/09/2026, na tarefa A-7.**

**Problema.** RNF-05 exige "senha com hash apropriado, nunca em texto puro". Três esquemas
atendem: Argon2id, bcrypt e PBKDF2.

**Alternativas.**

- **Argon2id.** É o mais resistente a ataque com GPU e a recomendação de primeira linha do
  OWASP. Em Java, exige `de.mkammerer:argon2-jvm`, que carrega uma **biblioteca nativa** via
  JNA. Rejeitada pelo custo de instalação: num projeto que precisa ser clonado e executado por
  outra pessoa seguindo só o README, cada dependência nativa é mais um jeito de a execução
  falhar na máquina do professor.
- **bcrypt.** Dependência Java pura, sem nativo. Rejeitada por um detalhe pouco conhecido:
  bcrypt trunca a senha em 72 bytes, silenciosamente. Não é problema prático aqui, mas é uma
  armadilha que teria de ser documentada e lembrada.
- **PBKDF2-HMAC-SHA256.** **Escolhida.**

**Decisão.** PBKDF2 com HMAC-SHA256, 210 mil iterações, sal de 16 bytes por senha, via
`javax.crypto.SecretKeyFactory` — que vem **no próprio JDK**.

**Efeito.** Zero dependências novas. O algoritmo é aprovado pelo NIST e satisfaz "apropriado"
no sentido do requisito: sal por senha e custo configurável. O número de iterações vai gravado
**dentro** do valor de cada credencial, o que permite aumentá-lo no futuro sem invalidar as
senhas já existentes — se o custo fosse lido de uma constante, subi-lo trancaria todo mundo
para fora de uma vez.

> A troca por Argon2 depois é barata: implementar `ServicoDeSenha` de novo, em
> `infraestrutura.seguranca`. Nenhum caso de uso muda, porque nenhum conhece o algoritmo.

---

### E-09 · O desktop é cliente HTTP, não um segundo caminho até o domínio

**Tomada em 12/09/2026, na etapa E1 do plano `008`.**

**Problema.** A tarefa A-0 criou o módulo `desktop` dependendo de `aplicacao`, alcançando o
domínio diretamente. Isso contraria a própria decisão [E-01], que diz: *"os dois adaptadores de
entrada chamam a mesma API"*.

**Por que a diferença importa.** RNF-02 pede *"contratos de backend únicos para consumidores,
mesma fonte de dados"*. Com acesso direto, nada impediria a tela de ler por um caminho e o site
por outro — e os dois divergirem no dia em que uma regra mudasse só de um lado. O requisito
seria uma afirmação de documento.

**Decisão.** `desktop` **não** depende de `aplicacao` nem de `dominio`. Ele fala HTTP com a
mesma API que o site consome, usando `java.net.http.HttpClient` e Jackson para ler o JSON.

**Efeito.** RNF-02 passa a ser verificável pelo grafo de dependências, e o teste
`CadeiaDeDependenciaTest` do módulo `desktop` afirma o contrário do que afirmava: que o domínio
**não** está no classpath. O custo é uma serialização a mais por chamada, irrelevante para uma
tela.

---

### E-10 · A autorização de frequência é argumento do método, não estado do agregado

**Tomada em 12/09/2026, durante a tarefa B-3t.**

**Problema.** `HistoricoDeFrequencia` recebia a `AutorizacaoDeFrequencia` no construtor e a
guardava. Ao reler um histórico do banco, o adaptador de persistência não tem como saber quem
está autorizado — isso depende de **quem está operando agora**, e não de um fato gravado.

**Alternativas, todas ruins.**

1. O repositório injeta uma autorização que nega tudo. Tornaria a correção silenciosamente
   impossível sempre que o histórico viesse do banco — um defeito que passaria em todo teste
   que não relesse o agregado.
2. O repositório injeta uma que aceita tudo. Abriria RF-22 para qualquer pessoa.
3. A porta de persistência recebe o usuário corrente. Faria o repositório depender de sessão.

**Decisão.** O construtor passa a receber só a `ChaveDeFrequencia`, e `corrigir` recebe a
autorização como **segundo argumento**.

**Efeito.** O agregado voltou a ser dados e regras, sem dependência de contexto. Quem chama é
obrigado a dizer, naquela chamada, com que autoridade está corrigindo — o que torna a
verificação impossível de esquecer. A reconstituição a partir do banco não reexige autorização:
as marcações manuais gravadas **já foram** autorizadas quando aconteceram, e revalidar o
passado contra as permissões de hoje faria uma correção desaparecer do histórico se quem a fez
mudasse de perfil depois.

> A mesma pressão apareceu em `Evento`, `Inscricao` e `Questionario`, e a resposta foi a mesma
> família de solução: pontos de **reconstituição** explícitos, testados em
> `ReconstituicaoTest`, que trazem o estado gravado sem reexecutar regras já aplicadas.

---

### E-11 · O `exec:java` nasce desligado no pom agregador

**Tomada em 12/09/2026, ao conferir os comandos do README.**

**Problema.** O README mandava subir a API com
`mvn -pl api -am exec:java -Dexec.mainClass=br.ueg.eventos.api.Servidor`. O comando falhava:

```
Failed to execute goal exec-maven-plugin:java (default-cli)
on project plataforma-eventos: An exception occurred while executing the Java class.
```

`-am` traz para o reator todos os módulos dos quais `api` depende — e também o pom raiz.
`exec:java` chamado da linha de comando roda em **cada** módulo selecionado, e o raiz é um
agregador: não tem classes, então a execução morre antes de chegar em `api`.

**Por que não bastou `<pluginManagement>`.** A primeira tentativa pôs `<skip>true</skip>` ali.
Não funcionou: de um goal invocado direto da linha de comando, o Maven aproveita a **versão**
declarada em `pluginManagement`, mas não a `<configuration>`. O erro só mudou de forma —
passou a ser `The parameters 'mainClass' ... are missing or invalid`.

**Decisão.** O `exec-maven-plugin` é declarado em `<build><plugins>` do pom raiz com
`<skip>true</skip>`. Todos os módulos herdam desligado; `api` e `desktop` religam com
`<skip>false</skip>` e a classe principal fixada.

**Efeito.** Os dois comandos que o README documenta passaram a funcionar como estão escritos, e
`dominio`, `aplicacao` e `infraestrutura` deixam de tentar executar qualquer coisa. A classe
principal também deixou de ser obrigatória na linha de comando: `mvn -pl api -am exec:java`
sobe o servidor sozinho.

> O defeito era só de documentação, mas da espécie que corrói a confiança no resto: um README
> cujo primeiro comando não roda convida quem clona a não acreditar no segundo.

#### Adendo de 14/09/2026 — o `skip` sozinho parou de bastar

Esta decisão voltou a falhar, **com a mesma mensagem que o `pluginManagement` dava**:

```
[ERROR] ... on project plataforma-eventos: The parameters 'mainClass' for goal
        org.codehaus.mojo:exec-maven-plugin:3.6.4:java are missing or invalid
```

A partir da versão **3.6.4**, o plugin valida os parâmetros obrigatórios do mojo **antes** de
consultar o `skip`. Como `mainClass` é obrigatório e o agregador não o declarava, o comando
morria na validação — sem nunca chegar ao código que o desligaria. A decisão continuava escrita
e o comando continuava quebrado.

**O que mudou.** O pom raiz passou a declarar, junto do `<skip>true</skip>`, um `<mainClass>`
que **nunca é executado**: ele existe só para a validação passar. `api` e `desktop` seguem
sobrescrevendo os dois.

**O que impede a volta.** `ComandoDeExecucaoTest`, no módulo `api`, lê o pom raiz e exige as
duas linhas juntas. Nenhum outro teste percorre a linha de comando, então sem ele o defeito só
apareceria na hora de demonstrar.

> **A lição que esta decisão ensina duas vezes.** Ela já registrava que `pluginManagement` não
> alcança goal chamado da linha de comando — e não registrava nada sobre ordem de validação,
> porque na versão da época isso não importava. Uma decisão de build é verdadeira *para a versão
> em que foi tomada*: o que a mantém verdadeira é um teste, não o texto.

---

### E-12 · As duas interfaces cobrem os quatro subdomínios, e um teste garante isso

**Tomada em 12/09/2026, ao conferir a cobertura das telas.**

**Problema.** O mapeamento dos 30 endpoints de então — hoje são 35 — contra o que cada
interface chamava mostrou nove
requisitos obrigatórios implementados, testados e integrados — e sem botão em lugar nenhum:
RF-03, RF-08, RF-15, RF-21 e RF-24 a RF-28. O último grupo é o subdomínio de avaliação inteiro.

O item 10.1 permite interface simplificada. Ele **não** permite que a simplificação seja
silenciosa, e a regra §6 do plano `008` repete isso com as nossas palavras. A declaração não
existia: quem lesse a documentação suporia cobertura total.

**Alternativas.**

1. *Declarar a lacuna numa tabela.* Barato e suficiente para a exigência formal. Envelheceria em
   silêncio: nada ligaria a tabela ao código.
2. *Fechar as telas.* Mais caro, e torna a declaração desnecessária — não há o que declarar.

**Decisão.** Fechar as nove, distribuídas de modo que **cada interface toque os quatro
subdomínios**:

| Área | Site (participante) | Desktop (organizador) |
|---|---|---|
| usuário e evento — Augusto | RF-01, RF-02, RF-10 + **RF-03** | RF-04, RF-29 a RF-31 |
| programação — Israell | RF-09, RF-11 | RF-05 a RF-07 + **RF-08** |
| inscrição e frequência — Rebeca | RF-12, RF-16, RF-17 + **RF-15, RF-21** | RF-19 a RF-23 |
| avaliação — Igor | **RF-26, RF-27** | **RF-24, RF-25, RF-28** |

E travar a cobertura com `CoberturaDosSubdominiosTest`, um em cada módulo de interface. Eles
verificam **endpoint chamado**, não elemento de tela: o endpoint é o que prova integração, e um
formulário que não chama a API passaria em qualquer asserção sobre HTML.

**Efeito.** A simplificação deixou de existir, então não há o que declarar — e se alguém remover
uma das telas, a suíte fica vermelha em vez de a documentação ficar mentindo.

#### Adendo de 14/09/2026 — a tabela acima não vale mais

A divisão *Site (participante) / Desktop (organizador)* **foi superada pela E-21**: o site passou
a ter as quatro abas de gestão, sobre as mesmas rotas do desktop. A coluna da direita hoje também
está no site.

**O princípio sobreviveu; a tabela, não.** Cada interface continua tocando os quatro subdomínios,
e `CoberturaDosSubdominiosTest` continua travando isso. O que mudou é que a cobertura do site
deixou de ser um recorte e passou a ser um superconjunto.

> **E a frase final desta decisão ficou datada de um jeito instrutivo.** Ela dizia: *"se alguém
> remover uma das telas, a suíte fica vermelha em vez de a documentação ficar mentindo"*. Ninguém
> removeu nada — **acrescentou-se** —, a suíte seguiu verde, e a documentação ficou mentindo do
> mesmo jeito, por um dia inteiro. Um teste protege contra perda; não
> protege contra a documentação envelhecer por ganho. Foi o que motivou `GestaoNoSiteTest`, que
> é inventário e não só guarda.

---

### E-13 · O prazo de cancelamento é decidido pelo servidor

**Tomada em 12/09/2026, ao ligar RF-15 ao site.**

**Problema.** `RealizarInscricao.cancelar` recebia o `prazoLimite` como parâmetro, e
`DELETE /api/inscricoes/{id}` o lia do corpo do pedido. Ou seja: **o cancelamento não tinha
prazo**. Quem estava sendo verificado é que informava o limite da verificação.

O teste que expôs isso cancela uma inscrição de um evento que começou seis semanas antes,
enviando `{"prazoLimite": "2099-12-31T00:00:00Z"}`. A resposta era **204**.

O contrário também acontecia: um cliente que enviasse uma data passada receberia recusa num
cancelamento perfeitamente legítimo.

**Por que ninguém tinha visto.** Nenhum teste exercia `DELETE /api/inscricoes/{id}` por HTTP. O
teste de caso de uso passava o prazo direto, como um chamador bem-comportado — e chamador
bem-comportado é exatamente o que uma regra de autorização não pode pressupor.

**Decisão.** O limite passou a ser o **início do evento**, derivado no caso de uso a partir do
próprio `Evento`. A rota não aceita mais corpo.

**Por que o início do evento.** É um fato que o agregado já carrega, sem coluna nova e sem
configuração. E é a razão de o prazo existir: depois que a programação começa, a vaga devolvida
não tem mais a quem servir.

**Efeito.** RF-15 passou a ser uma regra de verdade. A tela ficou mais simples de escrever: ela
não calcula prazo nenhum, só oferece o botão e mostra a recusa que vier.

---

### E-14 · `responder` recebe texto, não perguntas já ligadas

**Tomada em 12/09/2026, ao ligar RF-26 ao site — e foi o defeito mais grave da rodada.**

**Problema.** `GerenciarAvaliacao.responder` recebia `List<RespostaInformada>`, cada uma já
ligada a um objeto `Pergunta`. Quem montava essa lista era a borda HTTP, a partir de uma consulta
**anterior** ao questionário:

```java
List<Pergunta> perguntas = avaliacao.consultar(atividadeId).perguntas();   // leitura 1
...
avaliacao.responder(sessao, atividadeId, informadas);                      // leitura 2, dentro
```

`Pergunta` compara por **identidade**, de propósito e com a razão registrada no seu próprio
javadoc: duas perguntas de mesmo enunciado, no mesmo questionário, são perguntas diferentes.

Com o adaptador **em memória**, as duas leituras devolvem a mesma instância, e tudo passa. Com
**JDBC**, a segunda leitura reconstitui objetos novos. Resultado: **toda** resposta em produção
era recusada com *"a pergunta não pertence ao questionário"* — e a suíte inteira ficava verde,
inclusive o teste de API que exercia RF-26 por HTTP.

Foi descoberto rodando o sistema real contra o MariaDB, não por teste.

**É a terceira ocorrência da mesma armadilha.** As anteriores: o teste de contrato dos
repositórios, que passava só porque o dublê devolvia a mesma instância; e `ON DUPLICATE KEY`, que
só se manifestava contra o banco de verdade. O padrão vale ser lembrado: **o dublê em memória é
mais generoso que o adaptador real, e o que ele perdoa é justamente o que quebra na entrega.**

**Decisão.** `responder` passou a receber `List<String>` — os conteúdos, na ordem das perguntas —
e casa cada um com a pergunta da **própria** leitura, em `casarComAsPerguntas`.

**Efeito.** A borda não tem mais como trazer perguntas de outra leitura: a oportunidade de errar
deixou de existir. Conteúdo ausente vira `null` e chega ao domínio, para que uma pergunta
obrigatória sem resposta seja recusada lá — descartá-la na borda transformaria formulário
incompleto em submissão válida.

**E ficou um teste onde faltava.** `CasoDeUsoDeAvaliacaoJdbcTest`, em `infraestrutura`, monta o
caso de uso real sobre adaptadores JDBC reais e reproduz o percurso da tela: consultar, depois
responder. É o lugar certo para esta classe de defeito, porque é o único onde as duas leituras
são de verdade duas.

---

### E-15 · A consolidação nomeia a atividade, e quem sabe o nome é o caso de uso

**Tomada em 12/09/2026, na mesma verificação que expôs E-14.**

**Problema.** O consolidado de RF-28 traz o título da atividade. `AvaliacaoJdbc` só tem as
colunas da tabela `questionario`, e preenchia esse campo com o título **do questionário**. No
relatório do evento inteiro, todos os blocos saíam rotulados igual; duas atividades avaliadas
ficavam indistinguíveis.

O javadoc do adaptador descrevia isso como se fosse intencional — *"identidade e título vêm do
próprio questionário"* —, o que é o pior jeito de um defeito se esconder: documentado como
decisão.

**Alternativas.**

1. *O adaptador faz `JOIN` com `atividade`.* Resolveria, e faria o repositório de avaliação
   depender do esquema da programação, que é outro subdomínio.
2. *O caso de uso religa.* `GerenciarAvaliacao.religar` já montava uma `AtividadeAvaliavel`
   completa, com o título verdadeiro, para poder **receber resposta**. Faltava usar o mesmo
   caminho para consolidar.

**Decisão.** A segunda. `consolidar` e `consolidarEvento` passam pelo `religar`.

**Efeito.** O adaptador continua sabendo só da sua tabela, e o javadoc passou a dizer a verdade:
o título que ele coloca é marcador, substituído antes de qualquer leitura que o exiba.

---

### E-16 · Rota do organizador separada da rota pública

**Tomada em 12/09/2026**, ao descobrir que o organizador recebia 404 sobre o próprio evento.

**Problema.** O desktop listava a programação por `GET /api/eventos/{id}/atividades` — a rota do
site. Ela chama `consultarPublica`, que recusa evento não publicado. O organizador criava o
evento, cadastrava a atividade com sucesso e recebia **404 "Evento não encontrado"** sobre o
próprio evento ao tentar conferi-la. Quebrava o meio do CA-01.

**Alternativas.**

1. *A mesma rota mostra mais quando há sessão.* Tentador, e perigoso: a rota passaria a ter dois
   comportamentos, e qualquer engano no `if` vaza rascunho para o site. O vazamento seria
   silencioso — não há erro, só uma resposta diferente.
2. *Duas rotas.* `GET /api/eventos/{id}/atividades` continua pública e ignorante do que é
   rascunho; `GET /api/meus-eventos/{id}/atividades` exige sessão e dono.

**Decisão.** A segunda, seguindo o que `GET /api/meus-eventos` já fazia para eventos.

**Efeito.** A rota pública chama um método que **não sabe** devolver rascunho — não existe
caminho em que ela vaze, nem por engano. O teste afirma as duas metades juntas: o organizador
recebe 200 e o público recebe 404, no mesmo cenário.

---

### E-17 · O nome de quem palestra é resolvido, não copiado

**Tomada em 12/09/2026**, ao ver que a programação exibia uma contagem em vez dos palestrantes.

**Problema.** RF-11 exige que *"atividades e palestrantes sejam exibidos"*. A API devolvia
`pessoaId` (um UUID) e `papel`; o site, sem nome para mostrar, exibia "N pessoa(s) em destaque".

**Alternativas.**

1. *Guardar o nome em `VinculoDePessoa`.* Resolveria numa linha, e criaria uma cópia que
   envelhece: a pessoa troca o nome por RF-03 e a programação continua anunciando o antigo. O
   identificador é estável; o nome não é.
2. *O adaptador faz `JOIN` com `usuario`.* Faria `AtividadeJdbc` depender do esquema de outro
   subdomínio.
3. *O caso de uso resolve.* `GerenciarProgramacao.nomesDasPessoas` consulta `UsuarioRepository` e
   devolve um mapa; a borda monta o JSON.

**Decisão.** A terceira. Juntar dois agregados é orquestração, e orquestração é trabalho de caso
de uso — a mesma razão que levou a consolidação de avaliação a passar pelo `religar` (E-15).

**Efeito.** `Atividade` continua sem conhecer `Usuario`. Uma consulta resolve todos os vínculos
de uma vez, em vez de uma por vínculo. Pessoa que saiu do repositório simplesmente não aparece no
mapa, e a borda decide o que mostrar — inventar "(desconhecido)" na aplicação seria a camada de
aplicação escolhendo texto de tela.

---

### E-18 · O evento ganha identidade própria

**Tomada em 13/09/2026, depois de olhar o site.**

**Problema.** O cartão de cada evento no site dizia **"Evento de 20/10/2026"**. Não era escolha
de tela: `Evento` tinha `id`, `organizadorId`, `periodo` e `situacao`, e a data era tudo o que
havia para exibir.

O critério de RF-04 é uma lista: *"Organizador mantém **título, descrição, período,
local/modalidade, estado** e regras gerais"*. Existiam dois dos seis. E RF-04 também diz
*"Criar, **editar**, consultar e encerrar"* — não havia editar: uma vez criado, nada mudava além
da situação.

**Por que demorou a aparecer.** As conferências anteriores olhavam se existia classe, caso de
uso, rota e teste para RF-04, e **nenhuma comparou o requisito com a lista de atributos do
critério**. Conferiram o continente, não o conteúdo. Quem achou foi o usuário, olhando a tela —
que é onde esse tipo de falta aparece.

**Decisão.** `TituloDoEvento`, `DescricaoDoEvento`, `LocalDoEvento` (texto livre) e
`ModalidadeDoEvento` (enum), mais `corrigirApresentacao` e `mudarRealizacao`.

**Por que o local não reaproveita `programacao.Local`.** Aquele é a **sala** de uma atividade, e
é sobre ele que `PoliticaDeConflito` decide colisão. Este é o lugar do evento inteiro, em outra
granularidade. Compartilhar o tipo uniria conceitos que só têm o nome em comum, e a primeira
regra que valesse para um passaria a valer para o outro por acidente.

**Por que a modalidade é enum com método abstrato.** Texto livre faria "on-line", "Online" e
"ONLINE" serem três modalidades, e nenhum relatório fecharia. Mas enum que é só rótulo não ganha
o seu lugar: este responde `exigeLocal()`, e o agregado **pergunta** em vez de decidir num
`switch` que precisaria ser reencontrado quando existisse uma quarta.

**A regra de edição.** Título e descrição em rascunho **e publicado**; período, local e
modalidade só em rascunho; encerrado não muda nada.

Erro de digitação num título não pode virar definitivo porque o evento foi ao ar. Já mudar a data
depois de publicado altera aquilo a que as pessoas inscritas disseram sim — e o sistema não
desfaz sozinho uma decisão que uma pessoa tomou. Quem responde é `SituacaoDoEvento`, com
`aceitaCorrigirTexto()` e `aceitaMudarRealizacao()`; acrescentar uma situação obriga a decidir as
duas.

---

### E-19 · As "regras gerais" do evento são duas, e fecham RF-13 e RF-15

**Tomada em 13/09/2026**, ao conferir atributo por atributo o que cada critério de aceitação nomeia.

**Problema — RF-13.** O critério diz *"**Organizador define** se basta inscrição no evento, se há
escolha de atividades e se vagas são controladas"*. A `PoliticaDeInscricao` morava na
**`Inscricao`** e era deduzida do que o participante fazia:

```java
return atividadeId == null ? SOMENTE_EVENTO : EVENTO_COM_ESCOLHA_DE_ATIVIDADES;
```

Quem decidia a regra era quem estava sujeito a ela. O sintoma que denunciava: **`POR_ATIVIDADE`
nunca era produzida em produção** — existia, tinha comportamento próprio e seis testes, e nenhum
caminho do sistema a criava.

**Problema — RF-15.** O texto é *"cancelamento conforme **regra configurada**"*. O prazo era
derivado do início do evento e fixo. Derivado não é configurado: um evento que aceitasse
cancelamento até 48 h antes não tinha como dizer isso.

**Decisão.** As duas passam a ser configuração do **evento**, aplicadas por `definirRegrasGerais`
e restritas a rascunho — pela mesma razão que período e modalidade.

- `Evento.politicaDeInscricao()`, lida por `RealizarInscricao` em vez de deduzida. Quem recusa a
  combinação errada é `validarAlvo`, que já era polimórfico.
- `AntecedenciaDeCancelamento`, em **horas antes do início**, padrão **48**.

**Por que horas antes, e não uma data.** Uma data absoluta envelhece: mudar o período do evento
deixaria o prazo apontando para o calendário antigo, sem ninguém ser avisado. A antecedência é
relativa, então acompanha a data sem que alguém precise lembrar de ajustá-la. Zero é válido —
significa "até o início", que era a regra fixa anterior. Negativo não: seria cancelar depois de
começar.

**Por que o cálculo mora no `Evento`.** Ele tem as duas metades — o início e a antecedência.
Fazer a conta no caso de uso o obrigaria a conhecer a fórmula, e o dia em que a regra mudasse a
alteração seria longe de onde a regra vive.

**Efeito.** `evento → inscricao` é uma dependência nova entre pacotes de integrantes. Não cria
ciclo (`inscricao` não importa `evento`) e é consistente com `programacao`, que já importa
`inscricao` e `frequencia`.

---

### E-20 · O CSV é dado; a totalização é do relatório

**Tomada em 13/09/2026, ao fechar RF-29.**

**Problema.** O critério pede *"identificação, situação e **totalizações básicas**"*. Saíam só as
linhas — quem quisesse saber quantos confirmaram contava na mão.

**A pergunta que a correção abriu:** o total entra no CSV?

**Decisão.** Não. O JSON e a tela do desktop trazem `total` e `porSituacao`; o `.csv` continua
sendo **só dados**.

**Por quê.** RF-31 pede um arquivo **portátil**, e portátil quer dizer que abre do outro lado e
serve para trabalhar. Uma linha de total no meio de um arquivo de dados quebra ordenação, filtro
e tabela dinâmica — justamente o que alguém faz depois de exportar. Relatório formatado e conjunto
de dados são coisas diferentes, e o CSV é o segundo.

**Como o total é modelado.** `Map<String, Integer>` por situação, e não campos fixos:
`SituacaoDaInscricao` pode ganhar um valor, e com campos ele apareceria nas linhas e sumiria do
total, sem erro nenhum. Situação sem ninguém sai com **zero** — ausência de chave seria lida como
"não sei", e o que se quer dizer é "nenhuma".

---

### E-21 · A gestão também acontece pelo site

**Tomada em 13/09/2026, a pedido do usuário; registrada em 14/09.**

**Problema.** A **E-12** dividiu as telas em *Site (participante)* e *Desktop (organizador)*, e
essa divisão nunca foi exigência do PDF: nenhum requisito nomeia o desktop, e apenas RF-10,
RF-11 e RF-12 nomeiam o site. A separação era escolha nossa. Na prática ela obrigava o
organizador a estar na máquina com o desktop instalado para qualquer operação — inclusive as que
ele faria do celular, como gerar o QR Code no começo da atividade.

**Alternativas.**

1. *Manter a divisão da E-12.* Mais barato, e é o que o item 10.1 permite — interface
   simplificada. Mas deixa o site incapaz de operar, o que contraria a própria frase do quadro
   de aceitação do PDF: *"Dados inseridos no desktop devem aparecer no site **e vice-versa**"*.
2. *Migrar a gestão para o site e aposentar o desktop.* O §8.1.3 lista a *"interface desktop"*
   como adaptador de entrada esperado — aposentá-la contraria o PDF.
3. *Ter as duas.* Mais código de interface, nenhum requisito novo.

**Decisão.** A terceira: o site ganha as quatro abas de gestão — programação, frequência,
avaliação e relatórios — em `site/src/main/resources/static/gestao.js`, sobre **as mesmas rotas
que o desktop já usava**. Nenhum endpoint foi criado para isso.

**O que isso custa, dito com franqueza.** Nada nesta decisão soma aos 60% que são o núcleo da
disciplina — modelagem, arquitetura e testes. A seção 10 do PDF avisa que *"interface
sofisticada, grande quantidade de funcionalidades ou uso de frameworks não compensam um projeto
procedural"*. É funcionalidade duplicada: o mesmo requisito, por uma segunda porta.

**O que isso ganha.** A evidência de RNF-02 e RN-19 fica demonstrável **nos dois sentidos**.
Antes só se podia mostrar desktop → site; agora também site → desktop, que é o *"e vice-versa"*
do quadro de aceitação. Verificado ao vivo em 14/09: evento criado por `POST /api/eventos` (rota
do desktop) apareceu em `GET /api/eventos` (rota do site), e inscrição feita por
`POST /api/inscricoes` (rota do site) apareceu em `/api/relatorios/inscritos.csv` (rota dos dois).

**Efeito sobre a E-12.** A tabela dela **deixou de valer**. O que sobrevive é o princípio — cada
interface toca os quatro subdomínios — e o `CoberturaDosSubdominiosTest` que o trava. O que a
substitui é `GestaoNoSiteTest`, no módulo `site`: um inventário do que o desktop faz, conferido
contra `gestao.js`. Se o site perder uma capacidade, ele fica vermelho.

**Efeito sobre a E-28.** A **E-28** decidiu que as entregas sustentam **apenas requisitos
obrigatórios**. Esta decisão não implementa requisito novo — duplica interface para requisitos já
atendidos. **É escopo além da E-28**, e fica registrado como tal em vez de aparecer como se sempre
tivesse sido previsto.

**A autorização não foi duplicada.** A aba aparece por `permissoes.GERENCIAR_EVENTO`, que vem da
sessão — e não por uma lista de nomes de perfil escrita em JavaScript, que seria uma segunda
cópia de `Usuario.podeExecutar`. `GestaoNoSiteTest` proíbe nominalmente essa lista.

**Quem assina: o Igor**, decidido em 14/09. É a mesma razão da **E-05**, que já lhe deu a
interface desktop inteira: ele é o dono das telas de **quem administra**, e `gestao.js` é essa
mesma interface no outro cliente. As duas chamam as mesmas rotas; separá-las por pessoa criaria
duas versões da mesma tela com donos diferentes.

> **Os requisitos continuam com seus donos.** A aba de Frequência é do Igor *como tela*; RF-20,
> RF-22 e RF-23 continuam da Rebeca *como regra*. É por isso que `GestaoNoSiteTest` está
> organizado por integrante — os nomes ali dizem de quem é o **requisito**, não de quem é o
> **código**.

---

### E-22 · Conceder perfil é operação administrativa

**Tomada em 14/09/2026.**

**Problema.** `POST /api/usuarios` aceitava o perfil informado no corpo, sem sessão. Um visitante
anônimo cadastrava-se como `ADMINISTRADOR` e recebia as quatro permissões — reproduzido contra o
MariaDB. O código **declarava** isso como simplificação de escopo, e o item 10.1.2 não a cobre:
*"a simplificação não pode eliminar regra central, persistência, integração ou **autorização**"*.

**Alternativas.** *Criar sempre `PARTICIPANTE`, ignorando o perfil pedido* — esconderia o erro de
quem integra, que pediu uma coisa e receberia outra sem aviso.

**Decisão.** Recusar, com o motivo. `CadastrarUsuario` tem duas entradas: a pública, que só cria
`PARTICIPANTE` (RF-12 segue aberto), e a administrativa, que exige `GERENCIAR_USUARIOS`. Perfil
privilegiado sem a permissão devolve **403** dizendo qual operação faltou.

**Efeito.** Resolve junto um segundo problema: `GERENCIAR_USUARIOS` existia no enum, era concedida ao
administrador, negada ao organizador, testada nas duas — e nenhum caminho do sistema a exigia.
Agora existe caminho para criar um organizador sem `INSERT` no script.

**O bootstrap fica fora do sistema, de propósito.** O primeiro administrador vem do
`banco/dados-demonstracao.sql`. Um sistema em que alguém se promove sozinho não teria a regra.

---

### E-23 · O administrador consulta todos os eventos; alterar continua com o dono

**Tomada em 14/09/2026.**

**Problema.** A seção 3 do PDF dá ao administrador *"pode consultar dados de **todos** os
eventos"*. `meusEventos` exigia `GERENCIAR_EVENTO` — que ele tem — e depois filtrava por dono.
Resultado reproduzido ao vivo: a administradora entrava e `GET /api/meus-eventos` devolvia `[]`.

**Decisão.** Nasceu `OperacaoProtegida.CONSULTAR_TODOS_OS_EVENTOS`, concedida ao administrador e
negada aos demais. `meusEventos` decide pela **permissão**, não pelo identificador. Em
`GerenciarProgramacao`, **ler** e **alterar** deixaram de ter a mesma guarda: consultar a
programação aceita o administrador; alterá-la continua exigindo ser o dono.

**Por que uma operação nova, e não reaproveitar `GERENCIAR_EVENTO`.** Se fossem a mesma, todo
organizador passaria a enxergar a agenda inteira da instituição para poder administrar a própria,
e separá-las de novo exigiria mexer em código.

**O que ficou de fora desta decisão, e foi decidido no mesmo dia.** A RN-18 diz *"somente
**administrador ou** organizador autorizado altera dados operacionais do evento"* — o PDF
**permite** que o administrador altere, e aqui ele só consultava. Isso virou a decisão **E-26**,
que mudou a invariante do agregado.

---

### E-24 · A pergunta diz como quer ser exibida

**Tomada em 14/09/2026.**

**Problema.** RF-25 exige que *"cada tipo é **exibido**, validado e persistido corretamente"*. As
duas últimas palavras estavam cumpridas por polimorfismo; a primeira, não. A API publicava por
pergunta apenas `descricaoDoFormato()` — uma frase em português —, e o site desenhava
`<input type="text">` para os três tipos. Quem respondia a uma escala de 1 a 5 recebia o mesmo
campo de quem escrevia um comentário; uma escolha única obrigava a digitar a opção.

**Alternativas.**

1. *Declarar a simplificação na matriz*, como a RN-02 declara a ausência de foto. Legítimo pelo
   item 10.1, e barato.
2. *A tela deduzir o tipo lendo a frase.* Reimplementaria em JavaScript a decisão que as três
   subclasses já tomam — duas versões da mesma regra, a segunda intestável pelo domínio.

**Decisão.** Cumprir. `Pergunta` ganhou `formaDeResposta()`, **abstrato**: cada subclasse responde
por si, e um quarto tipo não compila sem dizer como quer ser desenhado — que é o que o *"ao
menos"* do RF-25 antecipa. A API publica `tipo`, `opcoes`, `minimo`, `maximo` e `tamanhoMaximo`
ao lado da frase, que continua indo porque é ela que orienta quem preenche (RNF-07).

**Efeito.** Nenhum `instanceof` entrou em rota alguma. O enum `TipoDePergunta` usa o mesmo
vocabulário do discriminador da coluna `pergunta.tipo`, para não haver dois nomes da mesma
distinção.

> **O defeito que a correção quase introduziu.** `enviarAvaliacao` recolhia as respostas com
> `querySelectorAll('… input')`. Com a escolha única virando `<select>`, o seletor deixaria a
> resposta dela de fora — e como a API casa resposta e pergunta **por posição**, faltar uma no
> meio deslocaria todas as seguintes, sem erro nenhum, gravando respostas trocadas de lugar.

---

### E-25 · A tolerância de marcação foi removida

**Tomada em 14/09/2026.**

**Problema.** `GerenciarFrequencia` tinha `TOLERANCIA_DE_MARCACAO = Duration.ofMinutes(40)`. O
campo `foraDoPrazo` considerava o fim da atividade **mais 40 minutos**, para que uma sala que
atrasa não fizesse a tela dizer "fora do prazo" com gente ainda presente. O efeito era apenas de
rótulo: nada ali recusava marcação, e quem fecha a janela é a validade do token.

**Por que foi removida, ainda sendo inofensiva.** Era uma **constante global** num ponto em que a
RN-09 exige o contrário: *"cada atividade possui sua própria política de frequência"*. Quarenta
minutos valiam igual para prova, minicurso e mesa-redonda. Enquanto fosse só rótulo, ficava fora
do alcance da regra — mas bastaria uma linha para passar a recusar marcação, e nesse dia seria
uma política de frequência global, contra a RN-09. O risco não era o que ela fazia: era o que ela
convidava a fazer.

**Alternativas.** *Torná-la configurável por atividade*, o que respeitaria a RN-09 — mas nenhum
requisito obrigatório pede tolerância, e o item 10.1.3 diz que funcionalidade além do núcleo só
agrega depois dele estabilizado.

**Decisão.** Remover. `foraDoPrazo` passa a ser simplesmente *o relógio do servidor já passou do
fim da atividade* — um dado que já é por atividade, sem constante nenhuma. Se a tolerância voltar
a ser desejada, o lugar dela é `CriterioDePresenca` ou o horário da atividade.

**Efeito.** O teste `foraDoPrazoTemTolerancia` virou `foraDoPrazoSegueOFimDaAtividade` e afirma o
comportamento novo: dentro às 13:59Z, fora às 14:01Z, para uma atividade que termina às 14:00Z.
599 testes verdes.

---

### E-26 · O administrador altera evento alheio, como plano de contingência

**Tomada em 14/09/2026**, fechando a pendência que a **E-23** tinha deixado aberta.

**Problema.** A RN-18 diz: *"Somente **administrador ou** organizador autorizado altera dados
operacionais do evento."* O agregado `Evento` cumpria só a metade que **exclui** — comparava o
identificador de quem pedia com o `organizadorId` e recusava qualquer outro. O administrador,
que a regra nomeia **primeiro**, era recusado junto com o intruso.

Na prática: se o organizador de um evento ficasse indisponível às vésperas, ninguém publicava,
corrigia ou encerrava aquele evento. Não havia caminho — nem pelo site, nem pelo desktop, nem
pela API.

**Alternativas.**

1. *Deixar como estava.* Defensável: a seção 3 dá ao administrador o verbo **consultar**, e a
   RN-18 pode ser lida como regra de exclusão — ela diz quem **não** pode, não obriga a oferecer
   a operação ao administrador. Nenhum requisito ficava descumprido.
2. *A camada de aplicação passar o identificador do **dono** quando quem opera é o
   administrador.* Funcionaria sem tocar no agregado, e seria **mentir para ele**: a ação
   ficaria registrada como se o organizador a tivesse feito. Numa operação de contingência,
   saber quem agiu é o ponto inteiro.
3. *O agregado receber quem opera, e com que alcance.* **Escolhida.**

**Decisão.** `Evento` deixou de receber `IdUsuario` nos cinco métodos que alteram estado e passou
a receber `OperadorDoEvento` — um objeto com **quem** age e **qual o seu alcance**
(`PROPRIO_EVENTO` ou `QUALQUER_EVENTO`). Nasceu a operação
`OperacaoProtegida.ALTERAR_QUALQUER_EVENTO`, concedida ao administrador e negada aos demais.

**Por que não há `if` por perfil em lugar nenhum.** É o mesmo formato de
`frequencia.AutorizacaoDeFrequencia`: o domínio recebe a **decisão pronta** e continua sem
conhecer perfis. Quem traduz `Usuario.podeExecutar` em alcance é `GerenciarEvento.operador`, na
camada de aplicação — e a pergunta que ela faz não é *"é administrador?"*, é *"pode alterar
qualquer evento?"*. Um quarto perfil com essa atribuição passa sem que a linha mude.

**Por que um enum, e não um booleano.** `new OperadorDoEvento(id, true)` não diz o que é "true".
Com `AlcanceDoOperador`, a chamada se lê sozinha.

**Alcance não atropela ciclo de vida.** O operador administrativo responde **quem** pode agir, e
nada além disso: encerrar um rascunho continua recusado para todo mundo, porque quem decide isso
é `SituacaoDoEvento`. Há teste afirmando exatamente essa separação.

**Vale também para a programação.** `GerenciarProgramacao` separou **ler** de **alterar**:
consultar a grade alheia exige `CONSULTAR_TODOS_OS_EVENTOS` (E-23); alterá-la exige
`ALTERAR_QUALQUER_EVENTO`. Publicar o evento sem poder acertar a grade seria meia contingência.

**Efeito.** Cinco testes novos. No domínio, `EventoTest$OperacaoAdministrativa` prova que o
alcance administrativo publica e encerra o evento alheio, que o organizador alheio continua
recusado e que a situação do evento continua mandando. Por HTTP,
`ApiTest.administradoraOperaEventoAlheioComoContingencia` percorre publicar → editar → cadastrar
atividade → encerrar como a Marina, e `organizadorAlheioNaoOperaEventoDeOutro` fecha o outro
lado. **604 testes verdes.**

> **O compilador cobrou a decisão, e isso é o desenho funcionando.** Trocar a assinatura dos
> cinco métodos quebrou 64 pontos de compilação — cada um um lugar que precisava dizer com que
> alcance estava agindo. Um parâmetro opcional, ou uma sobrecarga que aceitasse `IdUsuario` e
> assumisse "dono", teria evitado a churn e deixado passar silenciosamente o dia em que alguém
> chamasse a versão errada e o administrador perdesse a contingência.

---

### E-27 · `gestao.js` ganha testes de comportamento, com Node opcional

**Tomada em 14/09/2026.**

**Problema.** `GestaoNoSiteTest` garantia que o site chamava as rotas certas — por **inspeção de
texto**: ele lê `gestao.js` como string. Isso pega o desaparecimento de uma capacidade e **não
pega defeito nenhum dentro de uma função**. Eram 873 linhas em que um sinal invertido, um campo
lido com o nome errado ou um `padStart` faltando passavam verde.

O risco não era teórico. `comFuso` monta o texto que o servidor recebe para **toda** data do
sistema; inverter o sinal do deslocamento faz o evento nascer seis horas fora do lugar, e nenhum
teste existente percebia.

**Alternativas.**

1. *Jest ou Vitest.* É o caminho usual, e contradiz a decisão **D-04** — HTML, CSS e JS puros,
   sem framework e sem CDN. Traria `node_modules`, um arquivo de configuração e uma árvore de
   dependências para testar 873 linhas sem dependência nenhuma.
2. *Um motor JS dentro da JVM* (GraalJS, Rhino). Manteria tudo em `mvn verify` sem
   pré-requisito novo, ao custo de uma dependência Maven pesada — e o Rhino não suporta
   `async/await`, que `gestao.js` usa.
3. *Não testar, e declarar a simplificação.* O item 10.1 permite — mas declarar não protege
   ninguém na apresentação.

**Decisão.** `node:test` e `node:assert`, que vêm **dentro** do Node — nenhum pacote é baixado,
nenhum `npm install` existe. Os testes ficam em `site/src/test/javascript/gestao.test.js`, e
`GestaoComportamentoTest` os executa a partir do `mvn verify`.

**O Node é opcional, e essa é a parte que importa.** Exigi-lo acrescentaria um pré-requisito ao
projeto, e a RNF-15 cobra que ele rode em outra máquina. Sem Node, o teste é **pulado com
mensagem explícita** — exatamente a disciplina que `BancoDeTeste` já usa para o MariaDB. Uma
suíte que fica vermelha por ausência de ferramenta opcional deixa de ser sinal.

**Por que `vm`, e não `import`.** `gestao.js` é script clássico: conta com `estado`, `chamar`,
`avisar` e `elemento` já existirem no escopo global, postos por `app.js`. Carregá-lo num contexto
de `vm` com dublês reproduz esse arranjo — e o teste *"o arranjo com app.js é o documentado"*
passa a afirmar que o acoplamento entre os dois arquivos é o que está escrito, nem mais nem
menos.

**O fuso é fixado pelo executor.** `comFuso` depende do fuso da máquina — é essa a função dele.
`GestaoComportamentoTest` põe `TZ=America/Sao_Paulo` no ambiente do processo antes de subir o
Node, para que as asserções sejam exatas em qualquer lugar. Sem isso, o teste passaria em Goiânia
e falharia num servidor em UTC.

**Efeito.** 22 testes de comportamento, cobrindo o que tem lógica e pode quebrar em silêncio:
`comFuso` (RN-20), `semFuso`, `paraCampoDeData`, `texto`, `inteiro` e `podeAdministrar`. Provado
por sabotagem: inverter o sinal em `comFuso` deixa o `mvn verify` vermelho, com a asserção do
teste JS na mensagem.

> **Um teste meu estava errado, e o código certo.** A primeira versão exigia que
> `paraCampoDeData(comFuso(x))` devolvesse `x`. Não devolve, e não deve: `comFuso` produz o
> formato do **pedido** — `...-03:00[America/Sao_Paulo]`, que `ZonedDateTime.parse` exige para
> cumprir a RN-20 — e `paraCampoDeData` consome o formato da **resposta**, `ISO_OFFSET_DATE_TIME`
> sem colchete, porque o colchete não é ISO-8601 e faz `new Date()` devolver *Invalid Date*.
> A assimetria é deliberada e está explicada em `RotasDeEvento.iso`; o teste virou a afirmação
> dela, para que ninguém a "conserte".

---

### E-28 · O escopo da entrega são os requisitos obrigatórios

**Tomada em 10/09/2026, na reunião de orientação; registrada por escrito em 14/09.**

**Problema.** O PDF lista requisitos em três faixas: os **obrigatórios**, os **desejáveis**
(RF-32 a RF-36, CA-08) e os **opcionais** (RN-16). Sem uma linha declarada, cada integrante
decidiria sozinho onde parar — e a entrega chegaria com partes desejáveis pela metade e partes
obrigatórias sem teste.

**Alternativas.**

1. *Tentar tudo.* Cobre mais requisitos no papel. Espalha o esforço numa equipe de quatro
   pessoas com prazo de duas semanas, e a seção 10 do PDF pesa **modelagem, arquitetura e
   testes em 60%** — não a quantidade de funcionalidades.
2. *Escolher os desejáveis mais baratos.* Sem critério, vira preferência pessoal, e o que
   entra depende de quem teve tempo.
3. *Fechar os obrigatórios, com teste, e parar.*

**Decisão.** A terceira. Toda entrega — documento, código, teste — sustenta **apenas os
requisitos obrigatórios**. O que é desejável ou opcional fica de fora e aparece nomeado como
fora de escopo, nunca como pendência esquecida: RF-32 a RF-36, CA-08 e RN-16.

**O que isso proíbe, e é a parte que importa.** Nenhum requisito obrigatório pode ficar
*parcial* para dar lugar a um desejável. `docs/rastreabilidade.md` existe para tornar isso
conferível: se uma linha obrigatória perder a coluna de teste, a decisão foi violada.

**O que ela não proíbe.** Acréscimo que **não** implementa requisito novo — a **E-21** duplica
interface para requisitos já atendidos, e a **E-26** dá ao administrador um alcance que a RN-18
já nomeava. Os dois são escopo **além** desta decisão, e por isso estão registrados aqui como
decisão, em vez de aparecerem como se sempre tivessem sido previstos.
