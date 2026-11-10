# 008 — Plano de Integração e Entrega

**Criado em:** 12 de setembro de 2026
**Escopo:** fechar tudo o que falta para a entrega, **contando apenas os requisitos
obrigatórios** — decisão de equipe **E-28**, em `docs/decisoes/README.md`.

Este plano cobre os itens 2, 3, 6 e 7 do levantamento de lacunas, mais a fatia vertical
A-7 → A-8 → B-1t → API. O que ele **não** cobre: A-1 (repositório Git), que depende de ação
humana, e RF-32 a RF-36, CA-08 e RN-16, que são desejáveis ou opcionais.

---

## 1. O que está fora, e por quê

| Fora | Motivo |
|---|---|
| RF-32 a RF-35 | desejáveis (D) — decisão de escopo do usuário |
| RF-36 | opcional (P) |
| CA-08 (certificado) | desejável |
| RN-16 (certificado) | desejável |
| A-1 — repositório Git | ação humana: só a Rebeca transfere o repositório existente |

---

## 2. Arquitetura alvo

O reactor ganha **um módulo**, `infraestrutura`, e o `desktop` muda de dependência.

```
dominio            Java puro. Não conhece ninguém.
   ^
aplicacao          Portas (o que o domínio precisa) + casos de uso (orquestração).
   ^                Não conhece JDBC, HTTP nem Swing.
infraestrutura     Adaptadores de saída: JDBC (persistencia/) e criptografia (seguranca/).
   ^
api                Javalin + sessão HTTP. Monta o grafo e expõe os endpoints.

desktop            Swing. Cliente HTTP da API — NÃO importa aplicacao nem dominio.
site               HTML/CSS/JS. Cliente HTTP da mesma API.
```

### Por que `desktop` deixa de depender de `aplicacao`

A decisão **E-01** já dizia: *"RNF-02 fica demonstrável sem artifício: os dois adaptadores de
entrada chamam a mesma API"*. O módulo criado em A-0 contrariava isso — ele alcançava o
domínio direto, e nesse arranjo RNF-02 (*"contratos de backend únicos para consumidores;
mesma fonte de dados"*) seria afirmado, não demonstrado. Com desktop e site falando o mesmo
HTTP, a evidência é o próprio código. Registrado como decisão **E-09**.

### Por que o módulo se chama `infraestrutura` e não `persistencia`

Ele guarda mais do que JDBC: guarda também o serviço de senha e o gerador de token, que são
igualmente adaptadores de saída — implementações de portas que o domínio não pode conhecer.
Chamá-lo de `persistencia` obrigaria a inventar um segundo módulo para a criptografia, ou a
pôr a criptografia dentro de `aplicacao`, que é onde ela não pode estar.

---

## 3. Portas novas

Além das seis de repositório, três portas de serviço:

| Porta | Para quê | Requisito |
|---|---|---|
| `ServicoDeSenha` | proteger e conferir senha sem que a camada de aplicação saiba o algoritmo | RNF-05 |
| `GeradorDeToken` | produzir o valor opaco do QR Code | RF-20, D-05 |
| `Relogio` | "agora" injetável, para que caso de uso com prazo seja testável | RF-15, RF-19 |

`SenhaProtegida` é objeto de valor **do domínio**: guarda algoritmo, sal e hash, nunca o
texto. O algoritmo em si é infraestrutura.

---

## 4. Casos de uso — 20, cobrindo RF-01 a RF-31

| # | Caso de uso | RF | Dono |
|---|---|---|---|
| 1 | `CadastrarUsuario` | RF-01, RN-01 | Augusto |
| 2 | `AutenticarUsuario` | RF-02 | Augusto |
| 3 | `AtualizarDadosDoParticipante` | RF-03 | Augusto |
| 4 | `CriarEvento` | RF-04 | Augusto |
| 5 | `PublicarEvento` / `EncerrarEvento` | RF-04 | Augusto |
| 6 | `CatalogoPublicoDeEventos` | RF-10 | Augusto |
| 7 | `CadastrarAtividade` | RF-05, RF-06, RF-07 | Israell |
| 8 | `VincularPessoaNaAtividade` | RF-08 | Israell |
| 9 | `ConsultarProgramacao` | RF-09 | Israell |
| 10 | `ConsultarProgramacaoPublica` | RF-11 | Israell |
| 11 | `RealizarInscricaoPublica` | RF-12, RF-13, RF-14, RF-16, RF-18 | Rebeca |
| 12 | `CancelarInscricao` | RF-15 | Rebeca |
| 13 | `ConsultarAgendaPessoal` | RF-17 | Israell |
| 14 | `GerarTokenDeFrequencia` | RF-19, RF-20 | Rebeca |
| 15 | `RegistrarFrequenciaPorQrCode` | RF-21 | Rebeca |
| 16 | `CorrigirFrequencia` | RF-22 | Rebeca |
| 17 | `ConsultarFrequenciaDaAtividade` | RF-23 | Rebeca |
| 18 | `CriarQuestionario` | RF-24, RF-25 | Igor |
| 19 | `ResponderAvaliacao` | RF-26, RF-27 | Igor |
| 20 | `ConsolidarAvaliacao` | RF-28 | Igor |
| 21 | `RelatorioDeInscritos` / `RelatorioDeFrequencia` / `ExportarCsv` | RF-29, RF-30, RF-31 | Augusto |

---

## 5. Ordem de execução

Cada etapa termina com `mvn verify` verde. Nenhuma começa antes da anterior fechar.

**Todas as treze etapas foram executadas em 12/09/2026.** A coluna de estado registra o que
cada uma entregou; o relato dos defeitos que apareceram no caminho está em
`000 - Status do Projeto.md` §10.

| Etapa | Conteúdo | Fecha | Estado |
|---|---|---|---|
| **E1** | Módulo `infraestrutura`; `desktop` vira cliente HTTP | estrutura | **feita** — 7 módulos no reactor; decisão E-09 |
| **E2** | `SenhaProtegida`, `ServicoDeSenha`, `CredencialRepository`, PBKDF2 | **A-7**, RNF-05 | **feita** — PBKDF2 sem dependência nativa; decisão E-08 |
| **E3** | `CadastrarUsuario`, `AutenticarUsuario`, `Sessao`, `Autorizador` | **A-8**, RF-01, RF-02 | **feita** — e-mail inexistente e senha errada dão a mesma resposta |
| **E4** | Adaptadores JDBC de usuário, credencial e evento | **B-1t**, RNF-04 | **feita** — 35 testes contra MariaDB real |
| **E5** | API Javalin: sessão, cadastro, login, catálogo público | **API**, RF-10 | **feita** — 22 testes por HTTP real |
| **E6** | Casos de uso de evento e programação + JDBC + endpoints | RF-03 a RF-09, RF-11 | **feita** — `GerenciarEvento`, `GerenciarProgramacao` |
| **E7** | Inscrição, agenda e conflito + JDBC + endpoints | RF-12 a RF-18 | **feita** — **defeito de conflito corrigido** — ver §10 do `000` |
| **E8** | Frequência, token e QR Code + JDBC + endpoints | RF-19 a RF-23 | **feita** — `GeradorDeTokenSeguro`; RF-19 virou coluna |
| **E9** | Avaliação + JDBC + endpoints | RF-24 a RF-28 | **feita** — 4 tabelas, RN-15 preservada na releitura |
| **E10** | Relatórios e CSV UTF-8 | RF-29 a RF-31 | **feita** — BOM, separador `;` e escape RFC 4180 |
| **E11** | Site público (HTML/CSS/JS) e desktop Swing | RNF-02, RF-10 a RF-12 | **feita** — os dois falam a **mesma** API |
| **E12** | Carga de 500 participantes e 100 atividades | RNF-10 | **feita** — consultas medidas < 0,25 ms |
| **E13** | Documentação: diagrama arquitetural, endpoints, matriz, README, `scripts/verificar.ps1` | item 11.1 | **feita** — 7 dos 8 entregáveis fechados |

---

## 6. Regras que valem em todas as etapas

- **TDD com RED preservado.** Nenhuma classe de produção antes de um teste falhando pelo
  motivo certo. É a decisão D-08 e a evidência de ROO-12.
- **O domínio não muda sem necessidade demonstrada.** Onde mudar, vira decisão registrada em
  `docs/decisoes/`, como foi com E-06 e E-07.
- **Nenhuma regra de negócio migra para caso de uso.** Caso de uso orquestra: carrega, chama o
  agregado, guarda. Se uma decisão couber num objeto do domínio, é lá que ela fica — é o que a
  seção 8.4 chama de ROO-01 e vale 30% da nota.
- **Nenhuma anotação de framework em `dominio` ou `aplicacao`.**
- **Simplificação é declarada, nunca silenciosa** — seção 10.1 do PDF permite interface
  simplificada, mas não permite eliminar regra, persistência, integração ou autorização.

---

## 7. Critério de pronto da entrega

Das sete condições da seção 10.2, quatro já estão atendidas. Este plano fecha as três
restantes:

| Condição | Como fecha |
|---|---|
| **Implementado** | os 20 casos de uso cobrem RF-01 a RF-31 |
| **Integrado** | E4 a E10 — todo fluxo passa por API e banco reais |
| **Demonstrável** | E11 e E12 — interfaces rodando sobre carga controlada |

E os oito entregáveis do item 11.1 fecham em E13, exceto o primeiro, que depende do Git.
