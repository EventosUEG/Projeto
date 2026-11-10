# Israell — Atividade, programação e agenda

Dossiê da parte do Israell no projeto `plataforma-eventos`. Tudo aqui aponta para
código e teste que existem hoje na pasta-alvo; nada é promessa.

---

## O que é meu

| Pacote | Caminho |
|---|---|
| `programacao` | `dominio/src/main/java/br/ueg/eventos/dominio/programacao/` |

Sou responsável pelo que acontece **dentro** do evento: atividades, tipos configuráveis,
trilhas, categorias, locais, horários, pessoas vinculadas, consulta da programação e
agenda pessoal. Consulto identidade e evento por identificador; **não** autentico
usuário, não confirmo vagas, não registro presença e não avalio.

## Requisitos sob minha responsabilidade direta

| RF | Obrigação | Situação no domínio |
|---|---|---|
| RF-05 | Cadastrar atividades de diferentes tipos, sem categoria acadêmica fixa | **coberto** — `TipoDeAtividade` configurável por texto |
| RF-06 | Organizar atividades por trilha, categoria ou espaço | **coberto** — `Trilha`, `Categoria` (opcional) e `Local` |
| RF-07 | Cadastrar horários e locais detectando conflitos | **coberto** — `HorarioDaAtividade.sobrepoe`, `Atividade.conflitaCom`, `Programacao.adicionar` |
| RF-08 | Vincular pessoas com papéis configurados | **coberto** — `VinculoDePessoa` e `PapelNaAtividade` |
| RF-09 | Consultar programação com ao menos três filtros combináveis | **coberto** — `FiltroDeProgramacao` com cinco critérios |
| RF-11 | Exibir programação e pessoas em destaque no backend público | **completo** — `GerenciarProgramacao.consultarPublica` recorta por evento publicado; `GET /api/eventos/{id}/atividades` devolve as pessoas **com nome** (`nomesDasPessoas`), e o site as exibe. Há ainda `GET /api/meus-eventos/{id}/atividades`, que o organizador usa para ver rascunho |
| RF-16 | Participante seleciona atividades de interesse | **coberto** — `AgendaPessoal.adicionar`, sem duplicidade |
| RF-17 | Agenda pessoal em ordem cronológica | **coberto** — `AgendaPessoal.itens()` ordenada e imutável |
| RF-18 | Alertar ou impedir atividades conflitantes | **coberto** — `PoliticaDeConflito` com `BLOQUEAR` e `ALERTAR` |

## Como rodar a minha parte

```bash
cd "D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe"
mvn -pl dominio "-Dtest=AtividadeTest,ProgramacaoTest,AgendaPessoalTest" test
```

Resultado esperado: `BUILD SUCCESS` com **30 testes, 0 falhas, 0 erros** — 14 em
`AtividadeTest`, 10 em `ProgramacaoTest` e 6 em `AgendaPessoalTest`.

Para o projeto inteiro:

```bash
mvn verify
```

Resultado esperado: `BUILD SUCCESS` com **606 testes, 0 falhas, 0 erros**.

## Mapa das classes

### Objetos de valor

| Tipo | Papel |
|---|---|
| `TipoDeAtividade` | tipo configurável por texto: palestra, oficina ou o que a equipe inventar, sem subclasse |
| `Trilha` | classificação obrigatória da atividade |
| `Categoria` | classificação **opcional** |
| `Local` | espaço onde a atividade acontece; base da detecção de conflito |
| `HorarioDaAtividade` | intervalo com fuso único, expõe `sobrepoe(outro)` |
| `VinculoDePessoa` | liga um `IdUsuario` a um `PapelNaAtividade` |

### Enumerações

| Tipo | Valores |
|---|---|
| `PapelNaAtividade` | `PALESTRANTE`, `APRESENTADOR`, `RESPONSAVEL` |
| `PoliticaDeConflito` | `BLOQUEAR`, `ALERTAR` — a política única da plataforma (RN-07) |

### Agregados e consultas

| Tipo | Papel |
|---|---|
| `Atividade` | protege identificador, evento, título, tipo, horário, local, classificações e vínculos |
| `Programacao` | grade do evento; aplica a política sobre atividades do mesmo local e responde consultas |
| `FiltroDeProgramacao` | combina data, trilha, tipo, local e categoria como predicados compostos |
| `AgendaPessoal` | seleção do participante, sem duplicidade, cronológica e imutável |
| `ConflitoDeHorario` | erro de domínio do conflito |
| `AtividadeAvaliavel` | **contrato que eu publico** para o domínio de avaliação do Igor |

## Fronteiras

**O que eu publico:**

- `AtividadeAvaliavel` — quatro métodos: `id()`, `titulo()`, `estaInscrito(IdUsuario)` e
  `temPresencaValidada(IdUsuario)`. É tudo o que a avaliação do Igor precisa saber sobre
  uma atividade.
- `Programacao.consultar(FiltroDeProgramacao)` — a projeção usada por relatórios.
- `AgendaPessoal` — consumida pelo fluxo que decide o que entra na agenda.

**O que eu consumo:** cinco tipos, todos de `comum` — `IdAtividade`, `IdEvento`,
`IdUsuario`, `ErroDeDominio` e `ValorInvalido`. Nada mais. Meu pacote **não importa**
`usuario`, `evento`, `inscricao`, `frequencia` nem `avaliacao`.

**O que eu deliberadamente não faço:** não conto vagas, não sei se alguém está inscrito,
não calculo presença e não conheço perguntas de avaliação. Quem responde
`estaInscrito` e `temPresencaValidada` é um adaptador da camada de aplicação, que compõe
os domínios da Rebeca.

## Estrutura de arquivos

```
dominio/src/main/java/br/ueg/eventos/dominio/programacao/
├── TipoDeAtividade.java
├── Trilha.java
├── Categoria.java
├── Local.java
├── HorarioDaAtividade.java
├── PapelNaAtividade.java
├── VinculoDePessoa.java
├── Atividade.java
├── FiltroDeProgramacao.java
├── Programacao.java
├── PoliticaDeConflito.java
├── AgendaPessoal.java
├── ConflitoDeHorario.java
└── AtividadeAvaliavel.java        (contrato publicado para o Igor)

dominio/src/test/java/br/ueg/eventos/dominio/programacao/
├── AtividadeTest.java        (14 testes)
├── ProgramacaoTest.java      (10 testes)
├── AgendaPessoalTest.java    (6 testes)
└── Cenario.java
```

## Documentos deste dossiê

| Arquivo | Conteúdo |
|---|---|
| `01-recorte-de-requisitos.md` | os requisitos que me cabem e como eu os li |
| `02-modelagem-e-decisoes.md` | por que cada responsabilidade ficou onde ficou |
| `03-diagrama-programacao.puml` | diagrama de classes do meu pacote |
| `04-padroes-e-refatoracoes.md` | dois padrões e duas refatorações, com efeito observável |
| `05-rastreabilidade.md` | requisito → critério de POO → classe → teste → status |
| `06-roteiro-de-estudo.md` | ordem de leitura, perguntas e exercícios |
