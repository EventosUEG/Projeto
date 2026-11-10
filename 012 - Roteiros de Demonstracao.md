# 012 — Roteiros de Demonstração

**Criado em:** 13 de setembro de 2026
**Fecha:** item **11.2** do PDF — *roteiro sugerido para a apresentação final* — e o último
entregável que dependia de decisão da equipe.
**Base:** seção 11.2 do PDF (cinco itens obrigatórios) e seção 9.1 (protocolo da demonstração).

Três roteiros **alternativos**. Não são partes de um só: a equipe escolhe **um**. Os três
cobrem CA-01 a CA-07 e as quatro frentes; o que muda é a forma de contar, o risco e o que cada
um evidencia melhor.

---

## 0. O que o professor cobra, e onde cada roteiro entrega

O item 11.2 pede cinco coisas. Nenhuma é opcional:

| # | Exigência | Onde cada roteiro cumpre |
|---|---|---|
| 1 | Problema, recorte e escolhas tecnológicas, em **até dois minutos** | abertura, idêntica nos três |
| 2 | Demonstrar **CA-01 a CA-07** com base preparada | o corpo de cada roteiro |
| 3 | **Duas** decisões de modelagem, **dois** padrões e **uma** refatoração com evidência | marcado como **[11.2-3]** em cada passo |
| 4 | Executar testes selecionados e mostrar **tratamento de uma falha** | bloco final, antes do encerramento |
| 5 | Limitações, extensão implementada e próximos passos | encerramento, idêntico nos três |

E a seção 10.1 cobra o que **não** vale: *"Não serão aceitas telas isoladas, protótipos sem
persistência ou demonstrações baseadas apenas em slides."* Por isso os três roteiros rodam
sobre MariaDB real, e em nenhum momento se mostra código sem o sistema no ar.

---

## 1. Preparação — vale para os três

Trinta minutos antes, uma pessoa executa e **confere**:

```bash
mysql -u eventos -peventos -e "source banco/schema.sql"
mysql -u eventos -peventos plataforma_eventos -e "source banco/dados-demonstracao.sql"
mvn -q verify                      # 609 testes, 0 falhas
.\scripts\verificar.ps1            # 10 de 10 verde
```

Três janelas abertas e posicionadas **antes** de começar:

| Janela | Comando | Quem opera |
|---|---|---|
| API | `mvn -q -pl api -am exec:java` | fica só rodando |
| Site | `cd site/src/main/resources/static && python -m http.server 8080` → <http://localhost:8080> | participante **e** organizador |
| Desktop | `mvn -q -pl desktop -am exec:java` | organizador |

> **O site também administra** (decisão **E-21**): entrando como organizador ou administrador,
> aparece a aba **Gestão**, com as mesmas quatro frentes do desktop. Isso abre uma demonstração
> que antes não existia — ver o quadro logo abaixo.

### O cruzamento nos dois sentidos, que é o que o PDF pede

O quadro de aceitação da seção 7 diz: *"Dados inseridos no desktop devem aparecer no site **e
vice-versa** quando o fluxo permitir."* Um cliente só não prova compartilhamento; o cruzamento,
sim — e é a evidência viva de **RNF-02**, **RN-19** e da decisão **E-09**.

| Sentido | O que fazer | O que isso prova |
|---|---|---|
| desktop → site | criar e publicar o evento no desktop, atualizar o site | os três roteiros já fazem |
| **site → desktop** | inscrever-se pelo site e abrir o relatório de inscritos no desktop | **o "e vice-versa"**, que nenhum roteiro exercitava |

Custa trinta segundos e fecha a frase inteira do quadro de aceitação. Se houver tempo para só
um, prefira o segundo: o primeiro já aparece naturalmente no meio do roteiro.

**Contas** (`carlos.ferreira@ueg.br` / `carlos2026`, e assim por diante — o primeiro nome mais
`2026`):

| Conta | Perfil | Papel na demonstração |
|---|---|---|
| `marina.alves@ueg.br` | Administrador | **consulta os eventos de todos** (E-23), **altera o evento alheio como contingência** (E-26) e é quem cria organizador (E-22) |
| `carlos.ferreira@ueg.br` | Organizador | opera o desktop |
| `ana.souza@ueg.br` | Participante | inscrita em *Arquitetura hexagonal* e *Carreira em dados* |
| `bruno.lima@ueg.br` | Participante | inscrito em *Modelagem de domínio com DDD* |
| `helena.prado@ueg.br` | Participante | tem uma inscrição **cancelada** — serve a RN-12 |

**O que a carga já tem, e por que importa:**

- **Duas atividades simultâneas às 09:00 em salas diferentes** — *Arquitetura hexagonal* (Lab 3)
  e *Modelagem de domínio com DDD* (Lab 4). É o que torna o conflito de **agenda** demonstrável
  sem ser conflito de **local**: dois conceitos diferentes, e a distinção já foi um defeito real.
- **Um evento em `RASCUNHO`** (`a0000000-…-0003`), para mostrar que rascunho não vaza.
- **As três políticas de inscrição**, uma em cada evento: a *Semana de Sistemas de Informação* é
  `EVENTO_COM_ESCOLHA_DE_ATIVIDADES`, o *Meetup de Software Livre* é `SOMENTE_EVENTO` e a
  *Jornada de Extensão 2027* (rascunho) é `POR_ATIVIDADE`. É o que torna RF-13 demonstrável: o
  organizador define, e cada evento se comporta diferente.
- **As três modalidades**: a Semana é presencial com local, o Meetup é on-line **sem local** — o
  que prova que a exigência vem de `ModalidadeDoEvento.exigeLocal()` e não de uma coluna
  `NOT NULL` — e a Jornada é híbrida.
- **Antecedências de cancelamento diferentes**: 48 h na Semana, 0 h no Meetup (vale até começar)
  e 24 h na Jornada.

### Três armadilhas conhecidas

**1. As avaliações da carga só abrem em 20/10.** Os dois questionários gravados abrem depois das
atividades que avaliam — está certo, não se avalia o que não aconteceu. Mas a entrega é na
primeira semana de outubro, então **responder qualquer um dos dois será recusado** com *"Este
questionário não está aberto para respostas neste momento"*.

> **Como contornar, e por que o contorno é melhor que o dado:** crie o questionário **ao vivo**
> pela aba *Avaliação* do desktop. Ela já vem com a janela começando agora e com uma pergunta de
> cada tipo preenchida — então o mesmo gesto cobre RF-24 e RF-25. Use a atividade *Modelagem de
> domínio com DDD*, que de propósito não tem questionário, e cujo inscrito é o Bruno.

**2. Abrir o `index.html` direto do disco não funciona.** O navegador trata `file://` como origem
nula e recusa o cookie de sessão; toda chamada autenticada volta 401. Tem de ser servido por
HTTP.

**3. Porta 7070 ocupada por uma execução anterior.** `Get-Process java | Stop-Process -Force`
antes de subir.

---

## 2. Roteiro A — "Um evento, do rascunho ao consolidado"

**Duração:** 18 a 20 minutos · **Risco: baixo** · **Melhor para:** uma apresentação que precisa
fluir sem depender de ninguém lembrar a própria deixa.

**A ideia.** Seguir **um** evento do nascimento ao relatório. As quatro frentes aparecem na ordem
em que o evento precisa delas, e quem assiste nunca precisa segurar contexto: cada passo é
consequência do anterior. É o roteiro que melhor esconde a costura entre os quatro domínios — o
que, aqui, é a qualidade: se a integração não estivesse pronta, a costura apareceria.

**Divisão de fala:** cada integrante fala quando o evento chega à sua parte. Uma pessoa (sugestão:
Augusto) fica no desktop o tempo todo operando, e os demais narram — **trocar de operador quatro
vezes é onde demonstrações quebram**.

| Tempo | Quem narra | O que acontece na tela | Cobre |
|---|---|---|---|
| 0:00 | todos | Abertura de dois minutos (§5) | 11.2-1 |
| 2:00 | Augusto | Desktop: cria evento com **título, descrição, modalidade e local**. Nasce em `RASCUNHO`. Alterna para o site e **atualiza**: não está lá | RF-04, RN-04 |
| 3:00 | Augusto | Ainda no desktop, a programação do evento em rascunho **aparece** — rota do organizador, separada da pública | RF-06, **E-16** |
| 4:00 | Israell | Cadastra *Oficina de testes* no Lab 3, 09:00–11:00. Tenta cadastrar outra **no mesmo local e horário** → recusada | RF-05, RF-07, RN-07, CA-01 |
| 5:30 | Israell | Vincula a Marina como `PALESTRANTE`; define **limite de vagas = 1** | RF-08, **RF-13** |
| 6:30 | Augusto | **Publica.** Atualiza o site: o evento aparece **com nome, descrição e modalidade**, a atividade e **o nome da palestrante** — não identificadores | RF-04, RF-10, RF-11, CA-01 |
| 7:00 | Augusto | Ainda publicado, corrige o **título** (aceito) e tenta mudar a **data** (recusado: há gente inscrita) | RF-04, **E-18** |
| 7:30 | Rebeca | Site, como Ana: inscreve-se em *Arquitetura hexagonal*. A agenda aparece | RF-12, RF-16, RF-17, CA-02, CA-03 |
| 8:30 | Rebeca | Ana tenta *Modelagem de domínio com DDD* — **mesmo horário, outra sala** → recusada por conflito de **agenda** | RF-18, **E-03** · **[11.2-3 decisão 1]** |
| 9:30 | Rebeca | Bruno tenta a *Oficina de testes*, que tem 1 vaga e já foi ocupada → *"Não há vaga disponível"* | RF-14, CA-02 |
| 10:30 | Rebeca | Desktop: Carlos gera o QR Code. Site: Ana marca presença → **PRESENTE**. Ana repete a leitura → **aceito, e a marcação continua uma** | RF-20, RF-21, RNF-11, CA-04 |
| 12:00 | Rebeca | Ana tenta com um código inventado → recusado | **D-05** · **[11.2-3 refatoração]** |
| 13:00 | Igor | Desktop, aba *Avaliação*: cria o questionário de *Modelagem de domínio com DDD* — uma pergunta de cada tipo | RF-24, RF-25 |
| 14:00 | Igor | Site, como Bruno (presente): responde — **cada tipo tem o seu controle**: lista para escolha única, campo numérico com limites para escala. Como Ana (não inscrita): **recusada, com o motivo** | RF-25, RF-26, RF-27, CA-06 · **[11.2-3 decisão 2]** |
| 15:30 | Igor | Consolida — pelo desktop ou pela aba *Avaliação* do site, à escolha. Médias, distribuição e comentários, com o autor conforme a política | RF-28 |
| 16:30 | Augusto | Relatório de inscritos e de frequência na tela; exporta CSV e **abre no Excel** com acento certo | RF-29, RF-30, RF-31, CA-07 |
| 17:30 | — | Bloco de testes (§4) | 11.2-4 |
| 19:00 | — | Encerramento (§5) | 11.2-5 |

**CA-05** (correção manual) entra no bloco de testes, para não alongar o corpo.

**Se algo falhar:** o passo 4 (conflito de local) e o passo 9 (vaga) são independentes do resto —
se um não sair, siga adiante e retome no bloco de testes, onde os dois têm teste automatizado.

---

## 3. Roteiro B — "Quatro donos, quatro entregas"

**Duração:** 20 a 22 minutos · **Risco: médio** · **Melhor para:** deixar visível **quem fez o
quê** — e "contribuição dos integrantes" está dentro dos 15% de *processo e participação*.

**A ideia.** Cada integrante conduz **quatro minutos** do seu subdomínio, e conduz de verdade:
opera a tela, mostra a regra no objeto que a protege e roda o teste que a prova. A pergunta que
este roteiro responde antes de ser feita é *"cada um sabe explicar a própria parte?"* — que a
seção 10.1, item 5, cobra literalmente.

**O preço:** quatro trocas de operador e quatro handoffs de estado. Ensaiar a **ordem das contas
logadas** é o que decide se funciona. Quem entrega passa a bola dizendo em voz alta o estado em
que deixou o sistema.

### Augusto — identidade e ciclo de vida do evento (4 min)

1. Site: cria uma conta nova, entra, abre **Meus dados** e muda o próprio nome — RF-01, RF-02, RF-03.
2. Mostra no MariaDB que a coluna guarda **hash PBKDF2**, nunca a senha — RNF-05, **E-08**.
3. Desktop: cria o evento, mostra que o rascunho não aparece no site, publica — RF-04, RF-10, CA-01.
4. **[11.2-3 padrão 1]** Abre `Usuario`: `sealed`, com `podeExecutar` abstrato nas três subclasses.
   *"Nenhum `if (perfil == …)` no sistema inteiro — a decisão está no objeto."* — ROO-05, ROO-06.
5. Deixa: evento publicado, com atividades. **Diz em voz alta.**

### Israell — programação e agenda (4 min)

1. Desktop: cadastra atividade; tenta o mesmo local e horário → recusada — RF-05, RF-07, RN-07.
2. Vincula a palestrante e mostra no site que aparece **o nome** — RF-08, RF-11.
3. Site: filtra a programação por trilha e por tipo, combinados — RF-09.
4. **[11.2-3 padrão 2]** Abre `PoliticaDeConflito`: **Strategy** com `BLOQUEAR` e `ALERTAR`.
   *"Cadastrar bloqueia, consultar alerta — e isso é uma linha de configuração, não um `if`
   espalhado."* Conta que **ler chegou a revalidar**: consultar uma programação com conflito
   devolvia 400. — ROO-05, D-07.
5. Deixa: duas atividades simultâneas em salas diferentes. **Diz em voz alta.**

### Rebeca — inscrição, vagas e frequência (5 min)

1. Site, como Ana: inscreve-se; tenta a simultânea → conflito de **agenda**, não de local — RF-12, RF-18.
2. Define vaga 1 no desktop; Bruno é recusado — RF-13, RF-14.
3. Cancela uma inscrição e mostra no banco que a linha continua, com `CANCELADA` — RF-15, RN-12.
4. QR Code: gera, marca, **repete a leitura** (aceito, sem duplicar), tenta um código inventado
   (recusado) — RF-20, RF-21, RNF-11, **D-05**.
5. **[11.2-3 refatoração]** *"O prazo de cancelamento vinha no corpo do pedido — quem estava sendo
   verificado é que informava o limite. Hoje o servidor o deriva do início do evento."* Mostra o
   teste `prazoEncerradoNaoSeDestrava`. — **E-13**, ROO-12.
6. Deixa: Ana presente em *Arquitetura hexagonal*, Bruno presente em *Modelagem DDD*.

### Igor — avaliação (5 min)

1. Desktop: cria o questionário com uma pergunta de cada tipo — RF-24, RF-25.
2. Site, como Bruno: responde — a escolha única vem como **lista** e a escala como **campo
   numérico com mínimo e máximo**, porque a pergunta diz como quer ser exibida (E-24). Como Ana:
   **recusada com o motivo** — RF-25, RF-26, CA-06.
3. Responde de novo e mostra a política de edição agindo — RF-27, RN-14.
4. Desktop: consolida; mostra que em questionário anônimo o autor sai como *Anônimo* — RF-28, RN-15.
5. **[11.2-3 decisões 1 e 2]** *"`Pergunta` é **Template Method**: o passo 'não respondeu' é
   tratado uma vez na superclasse, e cada tipo só implementa o que varia — inclusive **como
   quer ser exibido**, o que fez o formulário deixar de ser três campos de texto iguais."* E: *"`Pergunta`
   compara por **identidade**, de propósito — duas perguntas de mesmo enunciado são perguntas
   diferentes. Isso escondeu um defeito que só aparecia contra o banco."* — ROO-03, ROO-10, **E-14**.

Fecha com o bloco de testes (§4) e o encerramento (§5).

---

## 4. Roteiro C — "O sistema pelo que ele recusa"

**Duração:** 15 a 17 minutos · **Risco: alto** · **Melhor para:** uma banca que já entendeu que o
sistema funciona e vai avaliar **modelagem**, que vale 30% sozinha.

**A ideia.** Um sistema que só mostra caminho feliz não prova nada sobre invariante: qualquer
protótipo faz o caminho feliz. Este roteiro mostra **oito recusas**, e em cada uma responde *qual
objeto recusou e por quê*. É o formato que mais evidencia ROO-01, ROO-02 e ROO-05 — e o que
menos perdoa despreparo.

**Regra de ouro:** **sempre mostre o sucesso antes da recusa.** Uma sequência só de erros parece
sistema quebrado. Um sucesso seguido da recusa parece regra funcionando — que é o que é.

| # | Sucesso | Depois, a recusa | Quem recusa | Frente |
|---|---|---|---|---|
| 1 | Evento publicado aparece no site | Rascunho **não** aparece — e aparece para o dono | `Evento.estaVisivelPublicamente()` | Augusto |
| 2 | Atividade cadastrada | Mesma sala, mesmo horário → recusada | `Programacao` + `PoliticaDeConflito.BLOQUEAR` | Israell |
| 3 | Ana se inscreve às 09:00 | Outra atividade **às 09:00, sala diferente** → recusada | `AgendaPessoal` — conflito de agenda, não de local | Rebeca |
| 4 | Ana ocupa a única vaga | Bruno é recusado | `ControleDeVagas` | Rebeca |
| 5 | Ana marca presença pelo QR | Código **inventado** → recusado | `TokenDeFrequenciaRepository` | Rebeca |
| 6 | Ana lê o código | Lê **de novo** → aceito, sem duplicar | chave `(token, participante)` | Rebeca |
| 7 | Bruno, presente, avalia | Ana, não inscrita, → recusada **com o motivo** | `Questionario` + `AtividadeAvaliavel` | Igor |
| 8 | Participante vê a própria agenda | Participante tenta criar evento → **403** | `Usuario.podeExecutar` | Augusto |

**O fecho do roteiro** — e é ele que faz este formato valer o risco:

> "As oito recusas que vocês viram estão em oito objetos diferentes. Nenhuma está numa tela,
> e nenhuma está num `if` de caso de uso. As telas só mostram a mensagem que veio do domínio."

Em seguida, **demonstre** isso: abra o site com o DevTools, apague pelo inspetor o botão
desabilitado — ou chame a rota direto por `curl` — e mostre que **o servidor recusa igual**. É a
prova de RNF-06 que nenhum slide dá.

**[11.2-3]** Encaixa naturalmente: na recusa 3 a decisão **E-03**; na 5 a refatoração **D-05**; na
2 e na 7, os padrões **Strategy** e **Template Method**.

**Cobertura dos CA:** 1 → CA-01; 3 → CA-02 e CA-03; 5 e 6 → CA-04; 7 → CA-06. Faltam **CA-05** e
**CA-07**, que entram como um apêndice de dois minutos: correção manual no desktop (preservando a
marcação original) e exportação do CSV.

---

## 5. Blocos comuns aos três

### Abertura — dois minutos, cronometrados

> "Uma plataforma para eventos acadêmicos: criar o evento e a programação, receber inscrições,
> registrar frequência por QR Code, aplicar avaliações e emitir relatórios.
>
> **O recorte:** os 31 requisitos obrigatórios, todos. Certificado e mural ficaram fora, por
> decisão registrada — são desejáveis, e a seção 10.1 diz que desejável só agrega depois do
> núcleo estabilizado.
>
> **As escolhas:** Java 21 e arquitetura hexagonal, com o domínio sem saber que existe banco ou
> HTTP. Javalin na API porque precisávamos de rota e sessão, não de um framework que decidisse
> a modelagem por nós. MariaDB. Swing no desktop e HTML puro no site — e os dois falam **a mesma
> API**, que é o que RNF-02 pede. Isso não é afirmação nossa: o módulo do desktop não tem o
> domínio no classpath, e um teste falha se alguém puser."

### Bloco de testes — item 11.2-4

```bash
mvn -q -Dtest=PoliticaDeFrequenciaTest test     # 16 testes: as três políticas de RF-19
mvn -q -Dtest=TokenDeFrequenciaJdbcTest test    # 6 testes contra MariaDB real
```

Depois, **o tratamento de uma falha** — derrube o MariaDB e rode `mvn verify`:

> "Os testes de persistência são **pulados com mensagem explícita**, não quebrados. Isso é
> deliberado: quem acabou de clonar o projeto e ainda não subiu o banco recebe um sinal útil, e
> não um vermelho que não diz nada."

E mostre uma falha de verdade na tela: qualquer uma das recusas do roteiro C serve — o erro chega
em português, vindo do domínio, e nenhuma tela o reescreve (RNF-07).

### Encerramento — item 11.2-5

**Limitações conhecidas, ditas antes de perguntarem:**

1. O QR Code é **por atividade e projetado para a sala**. Nada impede alguém repassar o código
   por mensagem a quem não veio — nem guardar o token, nem assiná-lo. Contra isso existem a
   validade curta e a exigência de inscrição confirmada. Fechar esse caso seria token por pessoa,
   e é mudança de escopo.
2. **O primeiro administrador não nasce pelo sistema** — ele vem do `INSERT` do script de
   demonstração. É deliberado: conceder perfil exige `GERENCIAR_USUARIOS` (E-22), e um sistema em
   que alguém se promove sozinho não teria a regra. Daí em diante o administrador cria os
   organizadores pela própria API.
3. **O administrador altera evento alheio, e isso é deliberado** (E-26). A RN-18 nomeia os dois
   — *"somente administrador ou organizador autorizado"* —, e a operação existe como **plano de
   contingência**, para quando o organizador não está disponível. Quem age fica registrado: o
   agregado recebe **quem** opera, não o identificador do dono. Um organizador alheio continua
   recusado.

> **Se perguntarem sobre o cadastro aberto:** até 14/09 esta lista trazia, como limitação
> declarada, que *"o cadastro aceita o perfil informado, inclusive ORGANIZADOR"*. Era pior do que
> uma limitação — um visitante anônimo se cadastrava como `ADMINISTRADOR` e recebia as quatro
> permissões. O item 10.1.2 permite simplificação declarada e proíbe, nessa palavra, eliminar
> **autorização**, então a declaração não cobria o que estava sendo feito. Foi corrigido; vale
> contar, porque é uma refatoração com efeito observável e cai direto no item 11.2-3.

**A extensão implementada:** as duas interfaces cobrem **os quatro subdomínios** — e, desde a
decisão **E-21**, o site também **administra**, com as mesmas quatro frentes do desktop sobre as
mesmas rotas. Há um teste em cada módulo que falha se uma interface deixar de chamar a API do seu
subdomínio, e `GestaoNoSiteTest` falha se o site perder uma capacidade do desktop — a cobertura é
verificada, não prometida.

**Próximos passos:** certificado (RF-32 a RF-35, com RN-16), o mural de RF-36, e token por pessoa
se a frequência precisar valer contra repasse.

---

## 6. Como escolher

| | A — o evento | B — os donos | C — as recusas |
|---|---|---|---|
| Duração | 18–20 min | 20–22 min | 15–17 min |
| Risco | **baixo** | médio | **alto** |
| Ensaio necessário | uma passada | **duas** — os handoffs | duas — as respostas |
| Evidencia melhor | integração ponta a ponta | contribuição individual (15%) | modelagem (30%) |
| Ponto fraco | individual fica difuso | quebra se um handoff falhar | parece defeito se mal conduzido |

**Recomendação:** **A**, se a equipe ensaiar uma vez só. **B**, se houver duas passadas e a
preocupação for o professor saber quem fez o quê. **C**, só com a equipe confortável para
responder *"e por que essa regra está nesse objeto?"* sem consultar nada — porque é exatamente
essa pergunta que ele convida.

> Os três terminam no mesmo lugar: `mvn verify` com **609 testes** verdes e `verificar.ps1` com
> as oito conferências. Deixe as duas saídas numa janela já rolada até o fim, para o caso de
> sobrar tempo — ou de faltar.
