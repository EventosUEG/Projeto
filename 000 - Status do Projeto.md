# 000 — Status do Projeto

**Pasta:** `D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe`
**Projeto Maven:** `br.ueg:plataforma-eventos:1.0.0-SNAPSHOT`
**Pacote Java:** `br.ueg.eventos.dominio.<subdominio>`
**Última verificação:** 14 de setembro de 2026 — `scripts\verificar.ps1` verde nas onze
etapas; **609 testes** verdes
**Situação em uma frase:** os 31 requisitos obrigatórios estão implementados, integrados e
demonstráveis por API, site e desktop, sobre MariaDB real; o que falta é **uma única ação
humana**: a transferência do repositório Git, que só a Rebeca pode fazer.

> Este arquivo é o retrato do estado real. Tudo aqui foi medido por comando, não estimado.
>
> **Pendências de código:** nenhuma. Os 31 requisitos obrigatórios têm teste, e
> `docs/rastreabilidade.md` diz qual teste prova cada um. O único item aberto é humano: a
> transferência do repositório Git, tarefa A-1 de `007 - Plano de Acao e Cronograma.md`.
>
> **Conformidade com os requisitos oficiais:** `007 - Plano de Acao e Cronograma.md` §1 mapeia a
> rubrica de avaliação da seção 10 do PDF e a definição de pronto da seção 10.2;
> `docs/rastreabilidade.md` faz a conferência requisito a requisito.

---

## 1. Estado verificado

```text
mvn verify
```

```text
[INFO] plataforma-eventos ................................. SUCCESS
[INFO] dominio ............................................ SUCCESS
[INFO] aplicacao .......................................... SUCCESS
[INFO] infraestrutura ..................................... SUCCESS
[INFO] api ................................................ SUCCESS
[INFO] desktop ............................................ SUCCESS
[INFO] site ............................................... SUCCESS
[INFO] BUILD SUCCESS
```

| Indicador | Valor |
|---|---|
| Testes | **606**, 0 falhas, 0 erros, 0 ignorados |
| Módulos no reactor | 7 — agregador + `dominio`, `aplicacao`, `infraestrutura`, `api`, `desktop`, `site` |
| Requisitos obrigatórios cobertos | **31 de 31** (RF-01 a RF-31) |
| Critérios de POO fortes | **12 de 12** |
| Cenários de aceitação | **CA-01 a CA-07 demonstráveis**; CA-08 fora de escopo |
| Endpoints da API | 35 |
| Tabelas no banco | 15, em MariaDB 12.2.2 |
| Carga volumétrica (RNF-10) | 500 participantes, 100 atividades — consultas medidas < 0,25 ms |
| Java | 21 (compilação); JDK 25 na máquina |

**Distribuição dos testes:**

| Módulo | Testes | O que provam |
|---|---|---|
| `dominio` | 286 | as regras de negócio, isoladas |
| `aplicacao` | 134 | portas, casos de uso e o percurso completo em memória |
| `infraestrutura` | 98 | os adaptadores JDBC **contra MariaDB de verdade** |
| `api` | 64 | os 35 endpoints por HTTP real; 3 deles percorrem HTTP → caso de uso → JDBC → MariaDB |
| `site` | 21 | empacotamento, gestão no site e ausência do domínio no classpath |
| `desktop` | 6 | a cadeia de dependências (decisão E-09) |

> Os 85 testes que dependem do banco são **pulados** com mensagem explícita quando o MariaDB não
> está no ar, em vez de falharem — para que `mvn verify` continue sendo um sinal útil na
> máquina de quem acabou de clonar o projeto.

### Verificação completa

```powershell
.\scripts\verificar.ps1
```

Onze etapas: build, resíduos, três conferências de arquitetura, placeholders, duas de banco,
**duas de números publicados** — o total de testes e as contagens estruturais (classes, rotas,
tabelas, portas, adaptadores, pacotes, objetos de valor e classes por pacote) — e a das
**travessias entre pacotes** de integrante. As três últimas existem porque afirmação escrita à
mão se defasa em silêncio: corrigir à mão conserta a foto, não a câmera.
As conferências de arquitetura protegem afirmações que o compilador sozinho não garante — que
`dominio` não importa infraestrutura, que `aplicacao` não conhece JDBC nem HTTP, e que o
`desktop` continua sendo cliente HTTP (decisão E-09).

### O que cada interface cobre, hoje

A divisão não é "site × desktop": é **quem participa × quem administra**, e as duas interfaces
atendem os dois. Desde a decisão **E-21**, o site tem a aba **Gestão**, com as mesmas quatro
frentes do desktop — programação, frequência, avaliação e relatórios — sobre **as mesmas rotas**.
Nenhum endpoint foi criado para isso.

| | Participar | Administrar |
|---|---|---|
| **Site** | catálogo, inscrição, agenda, presença, avaliação | sim, pela aba Gestão |
| **Desktop** | — | sim |

`GestaoNoSiteTest` é o inventário do que o desktop faz, conferido contra `gestao.js`: se o site
perder uma capacidade, ele fica vermelho. `CoberturaDosSubdominiosTest`, um em cada módulo de
interface, garante que as duas continuam tocando os quatro subdomínios.

> **Por que manter o desktop.** É ele que torna RNF-02 e RN-19 demonstráveis — um cliente só não
> prova compartilhamento —, e o §8.1.3 do PDF o lista como adaptador de entrada esperado. A
> decisão **E-21** registra o que essa duplicação custa e o que ela ganha, inclusive que é
> **escopo além da E-28**.

## 2. O que está pronto

O plano de paridade dos domínios, acordado em 10/09/2026, foi **executado integralmente**. As
nove tasks estão concluídas e verificadas.

| Task | Escopo | Situação | Evidência |
|---|---|---|---|
| 1 | Reactor Maven e objetos compartilhados | complete | 2 testes; BUILD SUCCESS |
| 2 | Augusto — usuário e acesso | complete | 14 focais, 16 totais |
| 3 | Augusto — evento e publicação | complete | 20 focais, 36 totais |
| 4 | Israell — atividade, programação e agenda | complete | 30 focais, 66 totais |
| 5 | Rebeca — inscrição e vagas | complete | 20 focais, 86 totais |
| 6 | Rebeca — frequência, QR Code e correção manual | complete | 31 do pacote, 117 totais |
| 7 | Igor — integrar a avaliação ao módulo compartilhado | complete | 83 de avaliação, 200 totais |
| 8 | Documentação individual em paridade | complete | 24 arquivos em `docs/integrantes/` |
| 9 | Mapas numerados, trilhas Git e verificação | complete | 002, 003, quatro 004, quatro 005 |

A evidência RED/GREEN de cada task está nos próprios testes e nos 24 incrementos descritos em
`005 - Comandos GitHub - <nome>.md`, que trazem o comando do teste vermelho antes de cada commit.

---

## 3. Situação por integrante

| Integrante | Pacotes do domínio | Dossiê 01–06 | Diagrama compilado |
|---|---|---|---|
| **Augusto** | `usuario` (10 classes), `evento` (11 classes) | `docs/integrantes/augusto/` | sim (3532 × 928) |
| **Israell** | `programacao` (14 classes) | `docs/integrantes/israell/` | sim (2002 × 1420) |
| **Rebeca** | `inscricao` (9 classes), `frequencia` (16 classes) | `docs/integrantes/rebeca/` | sim (4387 × 1052) |
| **Igor** | `avaliacao` (29 classes) | `docs/integrantes/igor/` | sim (2407 × 1505) |
| Compartilhado | `comum` (5 classes) | — | — |

São **94 classes em 7 pacotes**, e o módulo `dominio` responde por
**286 testes de domínio** dos 606 do projeto.

> **Estes números não foram digitados: são conferidos.** A etapa 10 do `verificar.ps1` deriva
> a contagem de cada pacote do código e a compara com o que está escrito acima. Acrescentar
> uma classe sem corrigir a tabela deixa o script vermelho — foi assim que se descobriu que o
> `001` publicava nove classes em `evento` quando já eram onze.

**Nenhuma classe tem dois donos.** `comum` é compartilhado: mudanças nele exigem acordo da
equipe.

<!-- historico: os numeros do paragrafo abaixo sao de 10/09/2026 -->

> **De onde vieram os 94.** Ao fim da fase de paridade de domínio, em 10/09/2026, eram 79
> classes e 203 testes na época, distribuídos 12 / 14 / 22 / 26 / 5. O crescimento é rastreável:
> os atributos que RF-04, RF-13, RF-15 e RF-29 exigiam (decisões **E-18** a **E-20**), o alcance
> do operador (**E-26**) e a forma de resposta das perguntas (**E-24**).

---

## 4. Cobertura de requisitos funcionais

**Os 31 requisitos obrigatórios (RF-01 a RF-31) estão demonstráveis de ponta a ponta** — regra
no domínio, caso de uso, rota HTTP, tela nos dois clientes e teste. Quem quiser conferir um por
um tem a matriz em `docs/rastreabilidade.md`, que nomeia **o teste** que prova cada linha; ela é
o entregável 8 do item 11.1, e é a fonte desta afirmação.

RF-32 a RF-36 e CA-08 estão fora de escopo pela decisão de equipe **E-28**.

Este documento não repete aquela matriz de propósito: duas cópias da mesma tabela divergem, e
foi exatamente o que aconteceu com a versão anterior desta seção.

### Como a cobertura estava em 10/09/2026

<!-- historico: a tabela desta subsecao e de 10/09/2026; verificar.ps1 nao a confere -->

O que segue é a fotografia do fim da fase de paridade de domínio, quando existia **só** o
módulo `dominio` — sem aplicação, sem API, sem banco e sem interface. Ela fica porque a
seção 9 do PDF cobra evolução, e porque mostra que nada foi declarado pronto antes de estar.

Legenda daquela data: **coberto** = a regra está no domínio e testada · **parcial** = a regra
está no domínio e testada, mas o requisito só fecha com a camada de aplicação · **não iniciado**.

| RF | Dono | Situação | O que falta, quando parcial |
|---|---|---|---|
| RF-01 cadastrar usuário | Augusto | parcial | `Credencial` com hash e unicidade de e-mail (repositório) |
| RF-02 autenticar e permitir por perfil | Augusto | parcial | comparação de senha e sessão |
| RF-03 consultar e atualizar dados | Augusto | parcial | persistência e releitura |
| RF-04 criar, editar, consultar e encerrar evento | Augusto | **coberto** | — |
| RF-05 atividades de tipos diversos | Israell | **coberto** | — |
| RF-06 organizar por trilha, categoria ou espaço | Israell | **coberto** | — |
| RF-07 horários e locais com conflito | Israell | **coberto** | — |
| RF-08 vincular pessoas com papéis | Israell | **coberto** | — |
| RF-09 consultar com filtros combináveis | Israell | **coberto** | — |
| RF-10 publicar página web com eventos disponíveis | Augusto | **fora do recorte** | o PDF exige site; a pasta entrega só a regra de visibilidade |
| RF-11 exibir programação e pessoas em destaque no site | Israell | **fora do recorte** | o PDF exige site; a pasta entrega a consulta filtrável |
| RF-12 cadastro e inscrição a partir do site público | Rebeca | **fora do recorte** | o PDF exige site; a pasta entrega o agregado `Inscricao` |
| RF-13 configurar inscrição por evento e atividade | Rebeca | **coberto** | — |
| RF-14 não confirmar acima do limite | Rebeca | **coberto** | — |
| RF-15 cancelar por prazo e liberar vaga | Rebeca | **coberto** | — |
| RF-16 selecionar atividades de interesse | Israell | **coberto** | — |
| RF-17 agenda em ordem cronológica | Israell | **coberto** | — |
| RF-18 alertar ou impedir conflito | Israell | **coberto** | — |
| RF-19 critério de presença por atividade | Rebeca | **coberto** | — |
| RF-20 QR Code sem dado sensível | Rebeca | parcial | geração criptográfica do valor e detecção de adulteração |
| RF-21 registrar frequência por QR Code | Rebeca | **coberto** | — |
| RF-22 lançamento/correção manual autorizada | Rebeca | **coberto** | — |
| RF-23 calcular situação de presença | Rebeca | **coberto** | — |
| RF-24 a RF-28 avaliação | Igor | **coberto** | — |
| RF-29 relatório de inscritos | Augusto | não iniciado | camada de aplicação |
| RF-30 relatório de frequência | Augusto | não iniciado | camada de aplicação |
| RF-31 exportação CSV UTF-8 | Augusto | não iniciado | camada de aplicação |
| RF-32 a RF-35 (desejáveis) | — | fora de escopo | as entregas sustentam apenas os obrigatórios |
| RF-36 (opcional) | — | fora de escopo | idem |

**Resumo daquela data:** dos 31 requisitos obrigatórios, **21 cobertos** no domínio, **4
parciais** com o que faltava declarado, **3 fora do recorte de então** (RF-10, RF-11 e RF-12,
que exigem site público) e **3 não iniciados**. Contagem: 21 + 4 + 3 + 3 = 31.

> **O que era "fora do recorte", e por que deixou de ser.** A pasta nasceu com a instrução de
> não criar frontend, e RF-10, RF-11 e RF-12 nomeiam o site. A decisão **E-01** encerrou isso:
> RNF-02 e o item 8.1 exigem desktop **e** site sobre a mesma API, então o site passou a fazer
> parte da entrega. Os três fecharam quando ele começou a consumir a API.

Nenhum requisito parcial teve, em momento algum, classe de fachada criada para simular o que
não existia.

---

## 5. Fronteiras e acoplamento (medido)

```bash
grep -rh "import br.ueg.eventos.dominio" \
  dominio/src/main/java/br/ueg/eventos/dominio/<pacote>/ | sort -u
```

| Pacote | Importa de | Quais |
|---|---|---|
| `usuario` | só `comum` | `IdUsuario`, `ValorInvalido` |
| `evento` | `comum` + `inscricao` | `IdEvento`, `IdUsuario`, `ErroDeDominio`, `ValorInvalido`, **`PoliticaDeInscricao`** |
| `programacao` | `comum` + `inscricao` + `frequencia` | os três identificadores, as duas exceções, **`ControleDeVagas`**, **`CriterioDePresenca`** |
| `inscricao` | só `comum` | os três identificadores + as duas exceções |
| `frequencia` | só `comum` | `IdAtividade`, `IdUsuario` + as duas exceções |
| `avaliacao` | `comum` + `programacao` | `IdUsuario`, `ErroDeDominio`, `ValorInvalido`, **`AtividadeAvaliavel`** |

### As quatro travessias entre donos, e por que cada uma existe

| Quem importa | O quê | De quem | Requisito que obriga |
|---|---|---|---|
| `evento` | `PoliticaDeInscricao` | Rebeca | RF-13 — a política de inscrição é **regra geral do evento**, e o agregado a guarda |
| `programacao` | `ControleDeVagas` | Rebeca | RF-13, RF-14 — o limite de vagas é **por atividade** |
| `programacao` | `CriterioDePresenca` | Rebeca | RF-19 — o critério de presença é **por atividade** |
| `avaliacao` | `AtividadeAvaliavel` | Israell | a interface publicada exatamente para essa fronteira |

**O que as quatro têm em comum, e é o que torna a fronteira defensável:** todas apontam para
enum, objeto de valor ou interface — **nenhum pacote alcança a raiz de agregado de outro**.
`Evento` conhece a política, não a `Inscricao`; `Atividade` conhece o controle de vagas, não
quem reservou. Se uma dessas setas passasse a apontar para um agregado, dois donos passariam a
poder quebrar a invariante um do outro.

> **Esta seção já afirmou o contrário.** Até 13/09/2026 ela dizia *"nenhum pacote de integrante
> importa o pacote de outro, com a única exceção de `avaliacao`"* — e era verdade quando foi
> escrita. As três primeiras travessias nasceram das decisões **E-18** a **E-20**, que
> acrescentaram ao domínio os atributos que RF-13, RF-15 e RF-19 exigiam, e a frase envelheceu
> sem que ninguém a corrigisse. A etapa 11 do `verificar.ps1` passou a derivar esta lista do
> código: acrescentar uma travessia sem declará-la aqui deixa o script vermelho.

### Contratos entre integrantes

| Contrato | Publica | Consome | Forma |
|---|---|---|---|
| `comum.IdUsuario` | Augusto | Israell, Rebeca, Igor | objeto de valor |
| `comum.IdEvento` | Augusto | Israell, Rebeca | objeto de valor |
| `Usuario.podeExecutar` | Augusto | camada de aplicação → `AutorizacaoDeFrequencia` | método |
| `Evento.estaVisivelPublicamente` | Augusto | camada de aplicação | método |
| `programacao.AtividadeAvaliavel` | Israell | Igor | interface de 4 métodos |
| `Inscricao.estaConfirmada` | Rebeca | Israell, Igor (via adaptador) | método |
| `HistoricoDeFrequencia.calcularSituacao` | Rebeca | Igor (via adaptador) | método |
| `frequencia.AutorizacaoDeFrequencia` | Rebeca | camada de aplicação | interface de 1 método |
| `inscricao.PoliticaDeInscricao` | Rebeca | Augusto (`Evento`) | enum polimórfico |
| `inscricao.ControleDeVagas` | Rebeca | Israell (`Atividade`) | objeto de valor |
| `frequencia.CriterioDePresenca` | Rebeca | Israell (`Atividade`) | enum polimórfico |

A fronteira dos quatro domínios está provada por `ContratoAtividadeAvaliavelTest`
(6 testes), que usa `AtividadeIntegrada` compondo `Atividade` (Israell), `Inscricao` e
`HistoricoDeFrequencia` (Rebeca) reais — nenhuma resposta é configurada diretamente.

---

## 6. Inventário de artefatos

Os arquivos entregues estão organizados abaixo. O total atual pode ser conferido com:

```bash
find . -type f -not -path "./*/target/*" | wc -l
```

### Raiz — documentos numerados

| Arquivo | Conteúdo |
|---|---|
| `000 - Status do Projeto.md` | este arquivo |
| `001 - Mapa de Entregas por Integrante.md` | distribuição dos requisitos; traz a situação antes e depois da fase |
| `002 - Mapa de Responsabilidades.md` | as 94 classes com sabe / faz / invariante / conhece / dono / requisitos |
| `002 - Mapa de Responsabilidades.docx` | gerado do `.md` por `pandoc`, A4 paisagem |
| `003 - Diagrama de Classes - UML (Codigo).puml` | diagrama global dos 7 pacotes |
| `003 - Diagrama de Classes - UML.png` | compilado, 7919 × 2228 |
| `004 - ... - Augusto - Usuario e Evento.md` | mapa individual, com entradas e saídas |
| `004 - ... - Israell - Programacao.md` | idem |
| `004 - ... - Rebeca - Inscricao e Frequencia.md` | idem |
| `004 - ... - Igor - Avaliacao.md` | idem, com a seção "O que mudou na integração" |
| `005 - Comandos GitHub - Augusto.md` | 7 incrementos TDD |
| `005 - Comandos GitHub - Israell.md` | 6 incrementos |
| `005 - Comandos GitHub - Rebeca.md` | 6 incrementos |
| `005 - Comandos GitHub - Igor.md` | 5 incrementos |
| `README.md` | apresentação simples, estado atual e primeiros comandos para os alunos |
| `pom.xml`, `.gitignore` | reactor e exclusões |

Os 24 incrementos de 005 seguem o mesmo formato: `git switch main` → `git pull --ff-only`
→ `git switch -c pessoa/assunto` → comando do teste vermelho → `git add` com caminhos
específicos → commit no imperativo → `git push -u origin` → `gh pr create` → verificação
de autoria.

### `docs/`

| Caminho | Conteúdo |
|---|---|
| `docs/integrantes/<nome>/` | README + 01 a 06 + `.puml` + `.png`, para Augusto, Israell e Rebeca |
| `docs/decisoes/` | D-01 a D-08 (PDF) e E-01 a E-28 (equipe) |
| `docs/rastreabilidade.md` | requisito → classe → teste |

### `dominio/`

Módulo Java puro: 94 classes de produção e 35 arquivos de teste, sem framework, banco ou
biblioteca de infraestrutura.

---

## 7. Pendências e divergências conhecidas

Nada aqui está escondido; tudo tem motivo e destino.

**Hoje sobra uma, e não é código:** a transferência do repositório Git para a organização da
equipe, tarefa A-1 de `007 - Plano de Acao e Cronograma.md`. Só a Rebeca pode executá-la, e o
roteiro está em `005 - Comandos GitHub - Rebeca.md`. A seção 10 detalha o que ela exige.

### Como a lista estava em 10/09/2026 — e os treze itens estão fechados

<!-- historico: a tabela desta subsecao e de 10/09/2026; verificar.ps1 nao a confere -->

Ela fica porque mostra o caminho, e porque a seção 9 do PDF cobra evolução. Todos os itens
foram entregues: a camada de aplicação existe com onze casos de uso, `Credencial` guarda hash,
o token de frequência é gravado e conferido (**D-05**), `banco/` traz esquema e carga,
`docs/rastreabilidade.md` está consolidada, `scripts/verificar.ps1` roda dez etapas, os CA-01 a
CA-07 são demonstráveis, o site existe (**E-01**) e o diagrama arquitetural é o `009`.

| # | Item | Motivo na época | Destino declarado |
|---|---|---|---|
| 1 | Camada de aplicação inteira | a fase entregue era paridade de domínio | próximo plano |
| 2 | `Credencial` com hash de senha | depende de algoritmo de hash (infraestrutura) | próximo plano |
| 3 | Unicidade de e-mail entre cadastros | exige repositório | próximo plano |
| 4 | Geração criptográfica do token de frequência | infraestrutura; o plano já a definia como porta | próximo plano |
| 5 | Detecção de token adulterado | exige assinatura criptográfica | próximo plano |
| 6 | `banco/schema.sql` e `banco/dados-demonstracao.sql` | RNF-04, exige a camada de persistência | próximo plano |
| ~~7~~ | ~~`docs/decisoes/D-01` a `D-08`~~ | **resolvido em 10/09/2026**: as oito decisões foram tomadas e registradas | — |
| 8 | `docs/rastreabilidade.md` consolidada | as quatro matrizes individuais existem; falta unir | próximo plano |
| 9 | Revisão final do `README.md` | versão inicial criada em 11/09/2026; faltam configuração do banco, execução da aplicação e usuários de demonstração | D-4, depois da aplicação e do banco |
| 10 | `scripts/verificar.ps1` | idem | próximo plano |
| 11 | Cenários CA-01 a CA-07 | são integrados por definição; o PDF exige que funcionem **de forma integrada** na entrega final | próximo plano |
| 13 | Site público (RF-10, RF-11, RF-12) | esta pasta é backend; o PDF exige site consumindo a mesma API | fora do recorte desta pasta, pendente no projeto |
| 14 | Diagrama arquitetural (item 11.1.3) | existe diagrama de classes, não de camadas/portas/adaptadores | próximo plano; é a evidência direta de ROO-09 |
| ~~12~~ | ~~Dossiê do Igor em `projetoAlvo/docs/`~~ | **resolvido em 10/09/2026**: migrado e adaptado para `docs/integrantes/igor/` | — |

### Cenários de aceitação: CA-08 existe e está fora de escopo

O PDF define **oito** cenários. CA-01 a CA-07 formam o núcleo de aceitação obrigatório;
**CA-08 (certificado) é desejável** e fica fora, coerente com a decisão de sustentar apenas
os requisitos obrigatórios. Os documentos citam "CA-01 a CA-07" por esse motivo.

### O vocabulário de status das matrizes

A matriz consolidada (`docs/rastreabilidade.md`) define **três** situações, e a distinção
importa porque misturá-las esconderia o que falta: **testado** (há teste automatizado),
**integrado** (passa por caso de uso, porta e banco reais) e **demonstrável** (executável ponta
a ponta pela API ou pela interface). Uma linha marcada demonstrável implica as outras duas.

As matrizes por integrante usam o mesmo vocabulário.

> **Correção de 14/09/2026.** Esta seção afirmava que *"nenhuma linha das quatro matrizes usa o
> status `demonstrado`"*, e o `05` do Igor tinha **cinco** linhas assim — RF-24 a RF-28. Não era
> só a palavra estar errada: o texto dizia que aquelas linhas *"voltaram para `testado`"*, e elas
> não tinham voltado. As cinco passaram a `demonstrável`, que é o que de fato são desde a
> integração, e é a palavra que a matriz consolidada define.

O `05` do Igor usava `demonstrado` no alvo isolado, apoiado na classe executável
`DemonstracaoAvaliacao`. Em 10/09/2026 a equipe **descartou** essa classe: a demonstração
será refeita em conjunto, sobre os cenários integrados, e não herdada de um subdomínio
isolado. A versão original permanece em `projetoAlvo/docs/` como histórico.

**Consequência para a próxima fase:** a demonstração é uma entrega de equipe, não de um
integrante. Nenhum agente deve criá-la por conta própria — ela depende de acordo sobre
quais cenários mostrar e em que ordem.

### Desvios do plano aplicados durante a execução

Todos registrados com o custo que tiveram:

1. `Categoria` acrescentada ao pacote `programacao` — RF-06 exige classificação por
   categoria e o plano não a listava.
2. `InscricaoInvalida` acrescentada — o plano não previa exceção para confirmar inscrição
   cancelada.
3. `String titulo()` acrescentado a `AtividadeAvaliavel` — `Questionario.consolidar`
   identifica o relatório pelo título, comportamento já testado no alvo isolado.
4. `AutorizacaoDeFrequencia` e `CorrecaoNaoAutorizada` acrescentadas — RF-22 exige
   distinguir autorizado de não autorizado sem que o pacote `frequencia` importe `usuario`.
5. `PoliticaDeConflito` antecipada do passo 6 para o passo 4 — RN-07 exige política única,
   e a programação precisava dela.

### Ajustes pedidos pelo usuário depois do encerramento da fase

Executados em 10/09/2026:

| # | Ajuste | Efeito |
|---|---|---|
| 1 | Remoção de `poo2` do pacote e das referências | pacote passou a `br.ueg.eventos.<subdominio>`; `groupId` Maven passou a `br.ueg`; 109 arquivos `.java`, 2 POMs e 13 documentos atualizados |
| 2 | Operação de frequência acrescentada ao enum do Augusto | `OperacaoProtegida.REGISTRAR_FREQUENCIA` criada; `Organizador` e `Administrador` a permitem, `Participante` não; 3 testes novos (200 → 203) |
| 3 | Dossiê do Igor unificado com o dos demais | `docs/integrantes/igor/` com o mesmo padrão dos outros três |

**Sobre o ajuste 2.** A decisão original resolvia RF-22 só com o contrato
`AutorizacaoDeFrequencia`, deixando o enum de identidade sem nomear a operação. O usuário
determinou que a ausência fosse corrigida. A operação agora existe no pacote `usuario`, e o
contrato **permanece**: ele nunca existiu para contornar a ausência, e sim para impedir que
`frequencia` importe `usuario` só para obter um booleano. A camada de aplicação liga os
dois com `usuario -> usuario.podeExecutar(REGISTRAR_FREQUENCIA)`, e o acoplamento medido
dos pacotes não mudou.

Efeito colateral positivo: criar a constante **de fato** quebrou a compilação do
`Organizador.java`, o que transformou o argumento do `switch` exaustivo de hipótese em
evidência observada — registrada em `docs/integrantes/augusto/02-modelagem-e-decisoes.md`.

---

## 8. Como verificar

### Projeto inteiro

```bash
cd "D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe"
mvn verify
```

Esperado: `BUILD SUCCESS`, `Tests run: 203, Failures: 0, Errors: 0, Skipped: 0`.

### Por integrante

```bash
# Augusto — 37 testes
mvn -pl dominio "-Dtest=ObjetosDeValorDeUsuarioTest,AutorizacaoTest,UsuarioTest,PeriodoDoEventoTest,EventoTest" test

# Israell — 30 testes
mvn -pl dominio "-Dtest=AtividadeTest,ProgramacaoTest,AgendaPessoalTest" test

# Rebeca — 51 testes
mvn -pl dominio "-Dtest=ControleDeVagasTest,InscricaoTest,TokenDeFrequenciaTest,PoliticaDeFrequenciaTest,HistoricoDeFrequenciaTest" test

# Igor — 83 testes
mvn -pl dominio "-Dtest=br.ueg.eventos.dominio.avaliacao.*Test" test
```

### Diagramas

```bash
JAR="D:\UEG\01 - SI\2P\POOII\tmp\m2\net\sourceforge\plantuml\plantuml\1.2025.0\plantuml-1.2025.0.jar"
java -DPLANTUML_LIMIT_SIZE=32768 -jar "$JAR" -tpng "003 - Diagrama de Classes - UML (Codigo).puml"
```

### Acoplamento

```bash
grep -rh "import br.ueg.eventos.dominio" \
  dominio/src/main/java/br/ueg/eventos/dominio/frequencia/ | sort -u
```

Deve listar apenas tipos de `comum`.

---

## 9. Ambiente e ferramentas confirmadas

| Ferramenta | Situação |
|---|---|
| Maven | 3.9.16 |
| JDK | 25.0.2 (projeto compila com `maven.compiler.release=21`) |
| JUnit Jupiter | 5.11.3 |
| Repositório Maven local | `D:\UEG\01 - SI\2P\POOII\tmp\m2` |
| PlantUML | 1.2025.0, em `tmp/m2/net/sourceforge/plantuml/plantuml/1.2025.0/` |
| Graphviz (`dot`) | não está no PATH, mas o PlantUML traz um funcional |
| pandoc | disponível |
| python-docx | 1.2.0 |
| Word (COM) | 16.0 — usado para DOCX → PDF |
| pdftoppm | via MiKTeX — usado para PDF → PNG |
| LibreOffice / pymupdf | **não disponíveis** |

### Armadilhas registradas

1. **PlantUML trunca em 4096 px** por padrão, sem avisar. Use
   `-DPLANTUML_LIMIT_SIZE=32768`. O diagrama da Rebeca foi cortado na primeira
   compilação por causa disso.
2. **Busca por `TODO` em texto em português dá falso positivo** de duas formas: com `-i`,
   `TODO` casa dentro de "todos"; com `-w`, o acento de "método" vira fronteira de palavra
   e `todo` casa como palavra inteira. Use busca case-sensitive por maiúsculas:
   `grep -rnE "TODO|TBD|FIXME"`.
3. **Surefire e `@Nested`:** o teste declarado na classe externa às vezes é reportado
   dentro da última classe aninhada, e a externa aparece com `Tests run: 0`. O total por
   arquivo continua correto — confira contra a contagem de `@Test` no fonte se houver
   dúvida.
4. **A árvore `D:\UEG\01 - SI\2P\POOII` não é um repositório Git** e não possui `.git`.
   O repositório canônico da equipe é <https://github.com/EventosUEG/Projeto>, com remoto
   `https://github.com/EventosUEG/Projeto.git`. Não execute `git init`, configure `origin`
   nem publique alterações nesta árvore sem autorização; os arquivos `005` descrevem como
   trabalhar numa cópia Git real desse repositório.

---

## 10. Próximo passo

> **Situação em 12/09/2026.** A fase de integração inteira foi executada: módulo
> `infraestrutura`, sete adaptadores JDBC, onze casos de uso, trinta endpoints, site público,
> desktop Swing, carga volumétrica e a documentação de entrega. **609 testes verdes.**

### O que está fechado

| Entregável (item 11.1) | Estado | Onde |
|---|---|---|
| 2 — README com pré-requisitos, configuração, execução e usuários | **pronto** | `README.md` |
| 3 — modelo, mapa e **diagrama arquitetural** | **pronto** | `002`, `003`, `009` |
| 4 — registro das decisões | **pronto** | `docs/decisoes/` — D-01 a D-08, E-01 a E-28 |
| 5 — script do banco e dados de demonstração | **pronto** | `banco/` |
| 6 — documentação dos endpoints | **pronto** | `010 - API - Endpoints.md` |
| 7 — testes automatizados e instruções | **pronto** | `mvn verify`, `scripts/verificar.ps1` |
| 8 — matriz RF × ROO consolidada | **pronto** | `docs/rastreabilidade.md` |
| **1 — código versionado e histórico de contribuições** | **aberto** | depende de ação humana |
| *(11.2)* — roteiro da apresentação final | **pronto** | `012 - Roteiros de Demonstracao.md` |

**Sete de oito**, mais o roteiro do item 11.2. O que falta não é código.

### As coisas que ainda faltam, e o que cada uma exige

**1. O repositório Git — ação humana, e nenhum agente deve executá-la.**
O repositório da equipe já existe no GitHub. Só a Rebeca pode transferi-lo para a organização
(ver `005 - Comandos GitHub - Rebeca.md`). Esta pasta **não** é um repositório Git, e não deve
ser
inicializada como um: a equipe pretende trabalhar no mesmo remoto.

**2. ~~O roteiro da demonstração ao vivo.~~ Fechado em 13/09/2026.**
`012 - Roteiros de Demonstracao.md` traz **três roteiros alternativos** — a equipe escolhe um.
Os três cobrem CA-01 a CA-07 e as quatro frentes; o que muda é a forma de contar, o risco e o
que cada um evidencia melhor. O documento também registra as armadilhas da carga: a principal é
que as duas avaliações gravadas só abrem em 20/10, depois da data de entrega — o contorno é
criar o questionário ao vivo, o que cobre RF-24 e RF-25 no mesmo gesto.

**3. ~~O consumo do token de QR Code não é registrado.~~ Fechado em 13/09/2026.**
A decisão **D-05** foi concluída, e o que se achou ao fechá-la era maior do que esta linha
dizia: o servidor não guardava o token emitido, então valor e validade iam e voltavam pelo
cliente. Um participante inscrito enviava um valor inventado com validade no ano 2099 e ficava
**PRESENTE** sem ler QR Code nenhum — e RF-26, que exige presença validada, herdava o furo.
Hoje o emitido é gravado em `token_frequencia`, a validade vem de lá, e `consumo_de_token`
torna a releitura operação sem efeito (RNF-11). Dez testes novos, seis deles contra MariaDB.

### Três defeitos que a integração revelou

Vale registrá-los, porque os três só apareceram quando o sistema passou a rodar de verdade —
e é esse o argumento de por que "integrado" é uma condição separada de "testado" na seção 10.2.

| Defeito | Como apareceu | Correção |
|---|---|---|
| O contrato de repositório dependia de igualdade por **referência** | o adaptador em memória devolvia a mesma instância; o JDBC monta uma nova, e dois testes quebraram | o contrato passou a comparar identidade e um traço observável do estado — ficou mais forte |
| `ON DUPLICATE KEY UPDATE` dispara em **qualquer** chave única | violação de RN-05 virava sobrescrita silenciosa da linha de outra pessoa, com HTTP 201 | `RepositorioJdbc.gravar` faz UPDATE por chave primária e INSERT se não houver |
| A inscrição usava o conflito **da programação** (mesmo local) em vez do **da agenda** (mesmo horário) | a decisão E-03 nunca disparava; o teste que a cobria afirmava o comportamento errado | `RealizarInscricao` passou a usar `AgendaPessoal`; o teste foi reescrito antes da correção |

O terceiro é o mais instrutivo: o teste tinha sido escrito **olhando a implementação**, então
concordava com o defeito. Ele só foi pego ao exercitar a API contra o banco de demonstração.

---

## 11. Onde encontrar cada coisa

| Pergunta | Arquivo |
|---|---|
| O que cada integrante entrega e por quê? | `001 - Mapa de Entregas por Integrante.md` |
| O que cada classe faz? | `002 - Mapa de Responsabilidades.md` |
| Como as classes se relacionam? | `003 - Diagrama de Classes - UML.png` |
| Qual é o meu domínio e minhas fronteiras? | `004 - ... - <meu nome> - ....md` |
| Como subo minha parte para o GitHub? | `005 - Comandos GitHub - <meu nome>.md` |
| Por que a decisão X foi tomada? | `docs/decisoes/README.md` (D-01 a D-08, E-01 a E-28) e `docs/integrantes/<nome>/02-modelagem-e-decisoes.md` |
| Como crio o banco e a carga de demonstração? | `banco/schema.sql` e `banco/dados-demonstracao.sql` |
| Que contrato o meu adaptador de persistência tem de cumprir? | `aplicacao/src/test/java/br/ueg/eventos/aplicacao/porta/ContratoDeRepositorioTest.java` |
| Qual teste prova o requisito Y? | `docs/integrantes/<nome>/05-rastreabilidade.md` |
| Por onde começo a estudar o código? | `docs/integrantes/<nome>/06-roteiro-de-estudo.md` |
