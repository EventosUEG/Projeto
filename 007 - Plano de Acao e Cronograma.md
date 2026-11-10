# 007 — Plano de Ação e Cronograma até a Entrega Final

> **Este plano foi escrito em 10/09/2026 e executado integralmente.** Os números citados
> ao longo dele — 79 classes, 203 testes — são a fotografia daquela data, e ficam como
> registro do ponto de partida. O estado atual está em `000 - Status do Projeto.md`, e o que
> ainda falta está lá, na mesma seção.

**Elaborado em:** 10 de setembro de 2026 (quinta-feira, dia de orientação)
**Entrega final:** primeira semana de outubro de 2026 — último encontro previsto em **01/10**
**Base:** seção 9 do PDF de requisitos e a conferência de `docs/rastreabilidade.md`

---

## 1. A restrição real

> **Recontagem em 12/09 (sábado):** restam **19 dias** e a primeira demonstração é em
> **3 dias (2 dias úteis)**. Nenhuma tarefa do caminho crítico começou — ver §11.

| Fato | Número (em 10/09) |
|---|---|
| Dias corridos até 01/10 | **21** |
| Semanas | **3** |
| Encontros restantes | **6** (3 demonstrações em terça, 3 orientações em quinta) |
| Pessoas | **4** |

**Só existem três demonstrações.** O ritmo do professor é: terça demonstra software
funcionando, quinta tira impedimento. As terças que restam são **15/09, 22/09 e 29/09**.
Em 01/10 é a entrega.

Isso muda a natureza do planejamento: não é uma lista de tarefas, é **o que precisa estar
rodando em cada uma das três terças**.

---

## 2. O que já está pronto — e por que isso importa

O domínio está completo, testado e integrado: 79 classes, 203 testes, 11 dos 12 critérios
de POO fortes. **Isso é a maior vantagem que a equipe tem.**

A camada de aplicação não precisa inventar regra nenhuma: ela só precisa **orquestrar** o
que já existe e ligá-lo a banco, API e tela. Casos de uso que apenas chamam o domínio são
rápidos de escrever — e os testes de domínio já garantem que a regra está certa.

O risco não é a complexidade. É o **número de peças novas**: banco, API, site, desktop.

---

## 3. Princípio de priorização

Duas frases do PDF governam este plano:

> *"Uma entrega pequena, integrada e testada vale mais como evidência do que muitas
> funcionalidades parcialmente conectadas."* (seção 9.1)

> *"Todos os requisitos classificados como obrigatórios devem estar presentes, ainda que
> com **interface ou automação simplificada**. A simplificação deve ser declarada e não
> pode eliminar regra central, persistência, integração ou autorização."* (seção 10.1)

**Tradução operacional:** interface pode ser feia. Banco, integração e autorização, não.
Onde faltar tempo, corta-se sofisticação de tela — nunca persistência ou cenário.

---

## 4. Bloqueios — TODOS RESOLVIDOS em 10/09/2026

> **As oito decisões foram tomadas na reunião de orientação de 10/09.** O registro
> completo, com problema, alternativa descartada e efeito, está em `docs/decisoes/`.
> A semana 6 começa sem impedimento.

| # | Decisão | Escolha | Registro |
|---|---|---|---|
| B-1 | Interface desktop | **Swing** — vem no JDK, zero setup | `docs/decisoes/D-01.md` |
| B-2 | API e autenticação | **Javalin + sessão HTTP** | `docs/decisoes/D-02.md` |
| B-3 | Banco relacional | **MariaDB 12.2** + `schema.sql` | `docs/decisoes/D-03.md` |
| B-4 | Site público | **HTML/CSS/JS puro** consumindo a API | `docs/decisoes/D-04.md` |
| B-5 | V-1 · agenda | **gerada pela inscrição**; participante não monta | `docs/decisoes/README.md` §E-02 |
| B-6 | V-2 · conflito | **impede a inscrição**, pelo caso de uso | `docs/decisoes/README.md` §E-03 |
| B-7 | V-4 · `AvaliacaoRepository` | **Igor** | `docs/decisoes/README.md` §E-04 |
| B-8 | Onde vive o frontend | **módulos no mesmo reactor** | `docs/decisoes/README.md` §E-01 |

### Consequência de B-5 que precisa entrar na base de demonstração

A agenda passa a derivar só das inscrições. Para que **RF-16 continue atendido**, a
"seleção de atividades de interesse" acontece no momento da inscrição — o que só é verdade
se o evento usar `POR_ATIVIDADE` ou `EVENTO_COM_ESCOLHA_DE_ATIVIDADES`.

**Portanto:** a base de demonstração precisa de ao menos um evento com escolha de
atividades, e o roteiro de CA-03 deve mostrar o participante escolhendo. Num evento
`SOMENTE_EVENTO` não há escolha alguma e RF-16 ficaria descoberto.

### Consequência de B-6 no código

`AgendaPessoal` não muda. O caso de uso de inscrição passa a consultar a programação,
aplicar a mesma `PoliticaDeConflito` e só então confirmar. Quem cruza a fronteira entre
`programacao` e `inscricao` é a camada de aplicação — os pacotes de domínio continuam sem
se importar mutuamente.

---

## 5. A sequência — o que fazer, em ordem

O cronograma por demonstração vem logo abaixo. Esta seção é a **ordem de execução**: o que
destrava o quê.

### Caminho crítico

Estas cinco tarefas estão em série. Enquanto uma não termina, quem depende dela para.

| Ordem | Tarefa | Dono | Destrava |
|---|---|---|---|
| ~~1º~~ | **A-0** — criar os módulos `aplicacao`, `api`, `desktop` e `site` | Augusto | **PRONTA 12/09** |
| 2º | **A-1** — repositório da equipe com o domínio subido | todos | **AINDA ABERTA** — ação humana: só a Rebeca transfere o repositório |
| ~~3º~~ | **A-2 a A-5** — as seis portas de repositório | cada dono | **PRONTA 12/09** |
| ~~4º~~ | **A-6** — adaptador em memória | Rebeca | **PRONTA 12/09** |
| ~~5º~~ | **A-9** — `schema.sql` e `dados-demonstracao.sql` | Augusto | **PRONTA 12/09** |

> **A-6 é a tarefa que mais protege o cronograma.** Com o adaptador em memória pronto, os
> quatro escrevem e testam casos de uso enquanto o banco ainda está sendo montado. Sem ele,
> todo mundo fica esperando A-9.
>
> **Estado em 12/09/2026.** As ordens 1, 3, 4 e 5 foram executadas e verificadas — ver
> `000 - Status do Projeto.md` §10, que traz como cada uma foi conferida. A ordem 2 (A-1)
> continua aberta porque não é tarefa de código: depende de a Rebeca transferir o repositório
> que já existe no GitHub. **Ela não bloqueia mais o caminho crítico técnico**, que seguiu
> adiante nesta pasta; bloqueia o trabalho em paralelo dos quatro integrantes.
>
> Duas decisões saíram dessa execução — **E-06** (nome e identidade da porta de frequência) e
> **E-07** (`Evento` publica a própria identidade) —, ambas em `docs/decisoes/README.md`.

### O que roda em paralelo depois do 5º

A partir daí cada um segue no seu eixo, sem se bloquear:

| Augusto | Israell | Rebeca | Igor |
|---|---|---|---|
| A-7, A-8 → B-1t → B-6t, B-12t | A-3 → B-2t → B-7t | A-4 → B-3t → B-8t, B-10t | A-5 → B-4t → B-11t |
| → C-3, C-4, C-5 | → C-1, D-1 | → C-1, D-3, D-7 | → C-2, D-2 |

### Pontos de encontro obrigatórios

Três momentos em que ninguém avança sozinho:

1. **B-9t (agenda)** — Israell e Rebeca juntos, porque implementa E-02 e E-03.
2. **C-6 (ensaio dos cenários)** — os quatro, com a base de demonstração carregada.
3. **D-6 (ensaio da apresentação)** — os quatro, no roteiro do item 11.2.

### Regra de sequência que não pode ser quebrada

**Nenhuma tarefa de fase C começa antes de a fase B correspondente estar integrada.** Site
e desktop consomem a API; se a API do eixo não existir, a tela vira mock — e o PDF é
explícito: *"telas estáticas [...] não caracterizam incremento concluído"*.

---

## 6. Cronograma por demonstração

### Demonstração 1 — terça, 15/09 · "O domínio ganhou memória"

**5 dias.** Meta: um fluxo completo, persistido, rodando na frente do professor.

| ID | Tarefa | Dono | Depende de | Evidência de pronto |
|---|---|---|---|---|
| ~~A-0~~ | Criar os módulos `aplicacao`, `api`, `desktop` e `site` no reactor | Augusto | B-8 | **PRONTA 12/09** — `mvn verify` com 6 módulos em SUCCESS; 8 testes de estrutura |
| A-1 | Criar o repositório na organização e subir o domínio pelas trilhas `005` | todos | — | `git shortlog -sn` mostra os 4 nomes |
| ~~A-2~~ | `UsuarioRepository` e `EventoRepository` (portas) | Augusto | B-3 | **PRONTA 12/09** — 22 testes |
| ~~A-3~~ | `AtividadeRepository` (porta) | Israell | B-3 | **PRONTA 12/09** — 12 testes |
| ~~A-4~~ | `InscricaoRepository` e `HistoricoDeFrequenciaRepository` (portas) | Rebeca | B-3 | **PRONTA 12/09** — 25 testes; nome conforme decisão **E-06** |
| ~~A-5~~ | `AvaliacaoRepository` (porta) | Igor | B-3 | **PRONTA 12/09** — 13 testes |
| ~~A-6~~ | Adaptador **em memória** de todas as portas | Rebeca | A-2 a A-5 | **PRONTA 12/09** — 6 implementações, todas passando no mesmo teste de contrato |
| A-7 | `Credencial` com hash + unicidade de e-mail (RF-01, RN-01, RNF-05) | Augusto | A-2 | teste: senha nunca em texto; e-mail duplicado recusado |
| A-8 | Casos de uso `CadastrarUsuario` e `AutenticarUsuario` (RF-01, RF-02) | Augusto | A-6, A-7 | teste de caso de uso verde |
| ~~A-9~~ | `schema.sql` **completo** mais `dados-demonstracao.sql` | Augusto coordena | B-3 | **PRONTA 12/09** — 14 tabelas; ciclo completo rodado 2× em banco limpo no MariaDB 12.2.2 |
| ~~A-10~~ | ~~Registrar D-01 a D-08~~ | — | — | **FEITO em 10/09** — `docs/decisoes/`, 9 arquivos |
| A-11 | Completar o `README.md` inicial (item 11.1.2) | Igor | A-9 | outra pessoa executa o projeto inteiro seguindo só o README |

**O que mostrar em 15/09:** cadastrar um usuário e autenticar, com os dados vindo de banco
real. Um caminho válido e um erro (e-mail duplicado). É pequeno — e é exatamente o que o
PDF chama de evidência.

---

### Demonstração 2 — terça, 22/09 · "API e banco de verdade"

**7 dias.** Meta: o núcleo funcional acessível por API, com dados persistidos.

| ID | Tarefa | Dono | Depende de | Evidência de pronto |
|---|---|---|---|---|
| B-1t | Adaptador de persistência real de usuário e evento | Augusto | A-9 | mesmos testes de caso de uso passam contra o banco |
| B-2t | Adaptador de persistência de atividade e programação | Israell | A-9 | idem |
| B-3t | Adaptador de persistência de inscrição e frequência | Rebeca | A-9 | idem |
| B-4t | Adaptador de persistência de avaliação | Igor | A-9 | idem |
| B-5t | `dados-demonstracao.sql` com **500 participantes e 100 atividades** (RNF-10) | Augusto coordena; cada um popula seu domínio | A-9 | carga roda e consultas respondem |
| B-6t | API REST: endpoints de evento e catálogo público (RF-04, RF-10) | Augusto | B-1t, B-2 | chamada HTTP devolve JSON |
| B-7t | API REST: programação pública com filtros (RF-09, RF-11) | Israell | B-2t | filtros combinados por HTTP |
| B-8t | API REST + caso de uso `RealizarInscricaoPublica` (RF-12, RF-13, RF-14, RF-15) | Rebeca | B-3t, B-5 | inscrição confirmada e consultável |
| B-9t | Caso de uso de agenda, conforme B-5/B-6 | Israell + Rebeca | B-5, B-6 | agenda cronológica via API |
| B-10t | Porta de geração criptográfica do token + `RegistrarFrequenciaPorQrCode` (RF-20, RF-21, RF-22) | Rebeca | B-3t | QR válido registra; expirado falha |
| B-11t | Adaptador de produção de `AtividadeAvaliavel` + casos de uso de avaliação (RF-24 a RF-28) | Igor | B-2t, B-3t, B-4t | elegibilidade real, não `AtividadeFake` |
| B-12t | Autorização verificada na API, não só no domínio (RNF-06) | Augusto | A-8 | perfil sem permissão recebe 403 |
| B-13t | Revisar `docs/decisoes/D-05.md` com a porta de geração implementada | Rebeca | B-10t | decisão fecha de parcial para decidida |

**O que mostrar em 22/09:** visitante consulta programação, cadastra-se, inscreve-se e
registra frequência por QR — tudo por API, tudo persistido. É CA-02 e CA-04 de pé.

---

### Demonstração 3 — terça, 29/09 · "Cenários ponta a ponta"

**7 dias.** Meta: os sete cenários de aceitação funcionando de forma integrada.

| ID | Tarefa | Dono | Depende de | Evidência de pronto |
|---|---|---|---|---|
| C-1 | Site público: eventos, programação, cadastro e inscrição (RF-10, RF-11, RF-12) | Israell + Rebeca | B-6t, B-7t, B-8t | visitante completa o fluxo no navegador |
| C-2 | Desktop: fluxos do organizador — evento, atividade, frequência, relatório | Augusto + Igor | B-6t, B-10t | organizador opera sem tocar no banco |
| C-3 | Relatório de inscritos (RF-29) | Augusto | B-8t | totalizações conferem com o banco |
| C-4 | Relatório de frequência e participação (RF-30) | Augusto | B-10t | situação calculada por participante |
| C-5 | Exportação CSV UTF-8 (RF-31) | Augusto | C-3, C-4 | arquivo abre no Excel com acentuação correta |
| C-6 | **CA-01 a CA-07 ensaiados de ponta a ponta** | todos | C-1, C-2 | roteiro escrito, cada cenário em 2 min |
| C-7 | Testes de integração dos 7 cenários | todos | C-6 | suíte `integracao` verde |
| C-8 | Acrescentar a `docs/decisoes/D-08.md` as refatorações da fase de aplicação | equipe | — | antes/depois com efeito observável |

**O que mostrar em 29/09:** os sete cenários, seguidos, com a base de demonstração. É o
ensaio geral da apresentação final.

---

### Entrega — quinta, 01/10

| ID | Tarefa | Dono | Evidência |
|---|---|---|---|
| D-1 | **Diagrama arquitetural** — camadas, portas e adaptadores (item 11.1.3) | Israell | PNG compilado; é a evidência direta de ROO-09 |
| D-2 | **Matriz RF × ROO consolidada** (item 11.1.8) | Igor | `docs/rastreabilidade.md` unindo as quatro individuais |
| D-3 | Documentação dos endpoints da API (item 11.1.6) | Rebeca | coleção ou página de endpoints |
| D-4 | README final revisado (item 11.1.2) | Augusto | pré-requisitos, configuração, execução, usuários de demonstração |
| D-5 | Promover para `demonstrado` as linhas cobertas por CA-01 a CA-07 | Igor | matriz atualizada |
| D-6 | Ensaio da apresentação no roteiro do item 11.2 | todos | 2 min de contexto + 7 cenários + 2 decisões + 2 padrões + 1 refatoração |
| D-7 | `scripts/verificar.ps1` | Rebeca | roda build, testes e carga do banco |

---

## 7. Divisão por integrante — carga estimada

Mantém a fronteira de pacotes já estabelecida. Ninguém aprende domínio novo.

Distribuição vigente, já com o rebalanceamento decidido em 10/09 (E-05): a **interface
desktop inteira é do Igor**, e o Augusto mantém o caminho crítico de persistência e API.

| Integrante | Eixo | Tarefas |
|---|---|---|
| **Augusto** | identidade, evento, persistência-base, API, relatórios | A-0, A-2, A-7, A-8, A-9, B-1t, B-5t, B-6t, B-12t, C-3, C-4, C-5, D-4 |
| **Israell** | programação, site público, diagrama arquitetural | A-3, B-2t, B-7t, B-9t, C-1, D-1 |
| **Rebeca** | inscrição, frequência, adaptadores, QR Code | A-4, A-6, B-3t, B-8t, B-10t, B-13t, C-1, D-3, D-7 |
| **Igor** | avaliação, **desktop Swing completo**, README, matriz | A-5, A-11, B-4t, B-11t, **C-2**, D-2, D-5 |

Todos participam de A-1 (subir o domínio), C-6 e C-7 (ensaiar e testar os cenários), C-8 e
D-6 (fechamento e apresentação).

---

## 8. Riscos e plano de corte

O plano é ambicioso para 21 dias. Se atrasar, **corte nesta ordem** — a sequência segue a
regra do PDF de nunca eliminar regra, persistência, integração ou autorização.

| Ordem | O que cortar | Por que é seguro | Como declarar |
|---|---|---|---|
| 1º | Sofisticação visual do site e do desktop | 10.1 permite interface simplificada | "interface simplificada, núcleo íntegro" |
| 2º | Desktop reduzido a um subconjunto do organizador | o site cobre o fluxo do visitante | declarar quais fluxos ficaram só no site |
| 3º | Relatórios em tela; manter só a exportação CSV | RF-31 exige um relatório portátil, não uma tela | "relatório entregue em CSV" |
| 4º | Base de demonstração menor que 500/100 | RNF-10 é de desempenho, não de regra | declarar o tamanho real usado |
| **nunca** | banco, autorização na API, cenários integrados, testes | são condição de pronto (10.2) e valem 20% | — |

### Riscos nomeados

| Risco | Probabilidade | Mitigação |
|---|---|---|
| Escolha de framework atrasa o início | **alta** | B-1 a B-4 decididos até 14/09, sem exceção |
| Duas interfaces (site + desktop) não cabem | **alta** | corte 2º da tabela acima; priorizar o site, que atende RF-10 a RF-12 |
| Integração só na última semana | **alta** | A-6 (adaptador em memória) permite testar caso de uso desde a semana 6 |
| Carga desbalanceada no Augusto | média | ajuste do §6 |
| Conflito de merge no repositório novo | média | trilhas `005` já preveem branch por pessoa e PR |

---

## 9. Definição de pronto por tarefa

Toda tarefa deste plano só conta como feita quando satisfaz as sete condições da seção
10.2 do PDF, nesta redução prática:

1. **Testado** — há teste automatizado quando envolve regra de domínio;
2. **Integrado** — usa a API e o banco reais, não um dublê;
3. **Validado** — o caminho principal e ao menos um erro foram verificados;
4. **Documentado** — o README ou a decisão correspondente foi atualizada;
5. **Demonstrável** — roda na frente do professor com a base de demonstração.

As três primeiras a equipe já pratica desde a fase de domínio. As duas últimas são o que
muda agora.

---

## 10. O que este plano assume

- Que a estrutura decidida em E-01 se mantenha: `aplicacao`, `api`, `desktop` e `site`
  como módulos irmãos de `dominio`, num único `mvn verify`. Se o frontend for movido para
  outro repositório, C-1 e C-2 perdem cerca de um dia em setup e a evidência de RNF-02 fica
  mais trabalhosa de mostrar.
- Que a equipe **não introduza regra de negócio nova** na camada de aplicação. Tudo que é
  regra já está no domínio e testado; casos de uso apenas orquestram.
- Que as **três demonstrações sejam tratadas como prazo**, não como reunião de status. O
  PDF é explícito: *"Código não integrado, telas estáticas, trechos isolados e
  apresentações sem execução não caracterizam incremento concluído."*

---

## 11. Estado do plano

**As oito decisões foram tomadas em 10/09** e registradas em `docs/decisoes/` — o que já
fecha o entregável 11.1.4 do PDF. Não há mais bloqueio.

**Situação em 12/09:** nenhuma tarefa do caminho crítico começou. O reactor ainda tem um
módulo só, não existe repositório Git e não existe `banco/`. Faltam **2 dias úteis** para a
Demo 1.

A próxima ação é **A-1 e A-0**, nessa ordem: disparar já a criação da organização e a
transferência do repositório — que dependem de terceiros e não consomem tempo de
desenvolvimento — e criar os quatro módulos no reactor. A-9 pode correr em paralelo desde
o início.

**O escopo original da Demo 1 não cabe em 2 dias úteis.** A recomendação é estreitá-la a
uma fatia vertical de usuário: `schema` de usuário e credencial, `UsuarioRepository`,
adaptador JDBC dessa porta, `CadastrarUsuario` e `AutenticarUsuario`. Isso entrega o que o
PDF cobra como evidência — caminho válido, erro tratado e dados de banco real — e empurra o
restante da fase A para a semana da Demo 2.

| Entregável do item 11.1 | Antes de 10/09 | Agora |
|---|---|---|
| 4 · Decisões D-01 a D-08 | não existia | **completo** |
| 7 · Testes automatizados | completo | completo |
| demais seis | pendentes | pendentes |

---

---

---

## Anexo A — Caminho crítico: briefing e goals

Duas partes. **A.1** é o briefing de cada tarefa — as regras que o agente precisa e que não
cabem numa linha de tabela. **A.2** são os goals de uma linha, no formato que `/goal` aceita;
cada um aponta para o briefing correspondente.

**Ordem:** 3 depende do 1; 4 depende do 3. O 5 é independente e pode correr em paralelo
desde o início.

---

# A.1 — Briefing por tarefa

## A-0 · Criar os quatro módulos · Augusto

**Objetivo.** `aplicacao`, `api`, `desktop` e `site` como módulos Maven irmãos de `dominio`,
conforme a decisão E-01.

**Regras**

- Parent `br.ueg:plataforma-eventos`, Java 21, pacote base `br.ueg.eventos.<modulo>`.
- `aplicacao` depende de `dominio`; `api` e `desktop` dependem de `aplicacao`.
- `site` guarda apenas recursos estáticos e é servido pela `api` (decisão D-04).
- **Nenhuma regra de negócio nesta tarefa** — só a estrutura, com um teste trivial por
  módulo provando que compila e roda.

**Pronto quando** `mvn verify` terminar em BUILD SUCCESS com os 5 módulos, os 203 testes
existentes continuarem passando, nenhum `target` permanecer na pasta, e `000 - Status do
Projeto.md` e este plano estiverem atualizados com a nova estrutura.

---

## A-1 · Trilhas Git e checklist de pré-voo · todos

**Objetivo.** Deixar as quatro trilhas `005` executáveis e produzir um checklist de subida.

**Proibição acordada pela equipe**

> O repositório canônico da equipe é <https://github.com/EventosUEG/Projeto>, com remoto
> `https://github.com/EventosUEG/Projeto.git`. Não execute `git init`, `git remote` nem
> `git push` nesta árvore: ela não é um repositório Git, e transformá-la em um criaria um
> segundo histórico concorrente. Os comandos pertencem a uma cópia Git real de `Projeto`.

**Trabalho**

1. Conferir, arquivo por arquivo, que todo caminho citado nos `git add` das quatro trilhas
   existe na árvore atual — já com o pacote `br.ueg.eventos`.
2. Estender as trilhas para cobrir a fase de aplicação: módulos novos, portas, adaptadores,
   API, desktop, site e banco.
3. Produzir um checklist de pré-voo: o que cada integrante executa, em que ordem, e o que
   precisa estar decidido antes.

**Pronto quando** nenhum caminho citado estiver quebrado, as quatro trilhas cobrirem a fase
de aplicação e o checklist estiver salvo na raiz.

---

## A-2 a A-5 · As seis portas de repositório · cada dono

**Objetivo.** Criar por TDD as seis portas no módulo `aplicacao`.

| Porta | Dono |
|---|---|
| `UsuarioRepository`, `EventoRepository` | Augusto |
| `AtividadeRepository` | Israell |
| `InscricaoRepository`, porta de frequência | Rebeca |
| `AvaliacaoRepository` | Igor (decisão E-04) |

**Divergência a resolver e declarar.** As anotações da equipe preveem `PresencaRepository`,
mas o domínio implementado chama o agregado de `frequencia.HistoricoDeFrequencia`. Nomear a
porta conforme o agregado real e registrar a diferença em `docs/decisoes/`.

**Regras**

- Interfaces **pequenas, orientadas à necessidade do caso de uso** — não um CRUD genérico.
- Nenhuma anotação de framework.
- Nenhum tipo de infraestrutura na assinatura.
- O `dominio` **não pode** passar a importar `aplicacao`.

**Pronto quando** as seis interfaces existirem, `mvn verify` seguir em BUILD SUCCESS sem
reduzir a contagem de testes, o acoplamento dos pacotes de domínio continuar inalterado e a
decisão de nomenclatura estiver registrada.

---

## A-6 · Adaptador em memória · Rebeca

**Objetivo.** Implementar por TDD as seis portas em memória, em escopo de teste.

**Por que esta é a tarefa que mais protege o cronograma.** Com ela pronta, os quatro
integrantes escrevem e testam casos de uso **sem esperar o banco**. Sem ela, todo mundo
fica bloqueado em A-9.

**Regras**

- **Um teste de contrato por porta**, que qualquer implementação futura tenha de passar —
  o adaptador JDBC das tarefas B-1t a B-4t vai reusar exatamente esses testes.
- Operações de escrita idempotentes, no mesmo espírito de `ControleDeVagas`, atendendo
  RNF-11.
- Nenhuma regra de negócio no adaptador: ele só guarda e devolve.

**Pronto quando** as seis portas tiverem implementação em memória, existir um teste de
contrato por porta, `mvn verify` terminar em BUILD SUCCESS e a contagem total de testes
tiver subido.

---

## A-9 · Esquema do banco · Augusto coordena

**Objetivo.** `banco/schema.sql` para MariaDB 12.2, conforme a decisão D-03.

**O esquema deve refletir os agregados reais de `002 - Mapa de Responsabilidades.md`, não
inventar tabela.** Cobrir:

| Área | Conteúdo |
|---|---|
| Usuário | usuário e credencial |
| Evento | evento e período |
| Atividade | atividade com classificações e vínculos de pessoas |
| Inscrição | inscrição com controle de vagas |
| Frequência | registros e correções |
| Avaliação | questionário, perguntas e submissões |

**Regras**

- O script tem de ser **reexecutável em banco limpo**, com `DROP` condicional antes do
  `CREATE`.
- Chaves e restrições devem **espelhar as invariantes do domínio**, nunca contradizê-las.
- Identificadores são UUID, coerentes com `comum.IdUsuario`, `IdEvento` e `IdAtividade`.
- Nenhum dado pessoal em texto aberto no token de frequência, conforme RN-10.

**Também criar `banco/dados-demonstracao.sql`** com carga mínima executável, deixando
anotado que:

- RNF-10 exige **no mínimo 500 participantes e 100 atividades** na versão final (tarefa B-5t);
- a decisão E-02 exige **ao menos um evento configurado com escolha de atividades** — sem
  ele, RF-16 fica descoberto.

**Pronto quando** o schema rodar duas vezes seguidas num MariaDB descartável sem erro e a
carga mínima inserir sem violar restrição. **Se não houver credencial de MariaDB disponível
no ambiente, parar e perguntar ao usuário em vez de supor.**

---

# A.2 — Goals de uma linha

Formato que `/goal` aceita. Cada um nomeia a tarefa, o objetivo e a condição de pronto; o
briefing da A.1 traz o resto, e o goal manda lê-lo.

### Goal 1 · A-0

```
Executar a tarefa A-0 do 007 - Plano de Acao e Cronograma.md em D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe, seguindo o briefing do Anexo A.1: criar aplicacao, api, desktop e site como modulos Maven irmaos de dominio conforme a decisao E-01, sem escrever regra de negocio nenhuma; pronto quando mvn verify der BUILD SUCCESS com os 5 modulos, os 523 testes seguirem passando e o 000 - Status estiver atualizado.
```

### Goal 2 · A-1

```
Executar a tarefa A-1 do 007 - Plano de Acao e Cronograma.md em D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe, seguindo o briefing do Anexo A.1: conferir que todo caminho citado nas quatro trilhas 005 existe na arvore atual, direcionar as trilhas ao repositorio https://github.com/EventosUEG/Projeto, estende-las para cobrir a fase de aplicacao e salvar um checklist de pre-voo na raiz; NAO execute git init, git remote nem git push nesta arvore; pronto quando nenhum caminho estiver quebrado e o checklist existir.
```

### Goal 3 · A-2 a A-5

```
Executar as tarefas A-2 a A-5 do 007 - Plano de Acao e Cronograma.md em D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe, seguindo o briefing do Anexo A.1: criar por TDD as seis portas de repositorio no modulo aplicacao, com interfaces pequenas orientadas ao caso de uso, resolvendo e registrando a divergencia de nome entre PresencaRepository das anotacoes e o agregado HistoricoDeFrequencia do dominio; pronto quando as seis existirem, mvn verify seguir verde e o dominio continuar sem importar aplicacao.
```

### Goal 4 · A-6

```
Executar a tarefa A-6 do 007 - Plano de Acao e Cronograma.md em D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe, seguindo o briefing do Anexo A.1: implementar por TDD o adaptador em memoria das seis portas, em escopo de teste, com um teste de contrato por porta que o futuro adaptador JDBC tenha de passar e escrita idempotente conforme RNF-11; pronto quando as seis tiverem implementacao, existir um teste de contrato por porta e a contagem total de testes tiver subido.
```

### Goal 5 · A-9

```
Executar a tarefa A-9 do 007 - Plano de Acao e Cronograma.md em D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe, seguindo o briefing do Anexo A.1: criar banco/schema.sql para MariaDB 12.2 refletindo os agregados reais do 002 - Mapa de Responsabilidades, mais banco/dados-demonstracao.sql com carga minima contendo ao menos um evento com escolha de atividades conforme a decisao E-02; pronto quando o schema rodar duas vezes seguidas em banco limpo sem erro e a carga inserir sem violar restricao; se nao houver credencial de MariaDB, pare e pergunte em vez de supor.
```
