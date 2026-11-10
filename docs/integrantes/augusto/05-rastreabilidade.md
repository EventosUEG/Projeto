# 05 — Matriz de rastreabilidade: usuário, acesso e evento

Exigida pelo item 11.3: relaciona cada requisito ao critério de POO que ele evidencia, à
classe que o implementa e ao teste que o demonstra.

Esta matriz cobre **apenas a parte do Augusto**. As linhas devem ser consolidadas em
`docs/rastreabilidade.md` na fase de integração.

**Status:** `pendente` · `implementado` · `testado` · `demonstrado`

`demonstrado` está reservado para os cenários integrados CA-01 a CA-07, que pertencem à
fase de aplicação. Nenhuma linha desta matriz usa esse status ainda.

---

## Requisitos funcionais

| RF | Requisito | Prio | ROO | Classe / método | Teste | Status |
|---|---|---|---|---|---|---|
| RF-01 | Cadastrar usuário com nome, e-mail e senha; rejeitar e-mail duplicado | M | ROO-03, ROO-01 | `Usuario` (construtor), `NomeDePessoa`, `Email` | `ObjetosDeValorDeUsuarioTest` (8 testes) | demonstrável |
| RF-02 | Autenticar e aplicar permissões por perfil | M | ROO-05, ROO-06 | `Usuario.podeExecutar`, `Participante`, `Organizador`, `Administrador` | `AutorizacaoTest` (8 testes) | demonstrável |
| RF-03 | Participante consulta e atualiza dados básicos | M | ROO-02, ROO-11 | `Usuario.atualizarDados` | `UsuarioTest.atualizacaoControladaTrocaSomenteNomeEEmail` | demonstrável |
| RF-04 | Criar, editar, consultar e encerrar eventos | M | ROO-01, ROO-02 | `Evento` (construtor, `publicar`, `encerrar`, `situacao`), `SituacaoDoEvento` | `EventoTest` (28 testes) | demonstrável |
| RF-10 | Publicar eventos para consulta pública | M | ROO-02, ROO-11 | `Evento.estaVisivelPublicamente` | `EventoTest` (3 testes de visibilidade) | demonstrável |

### O que "parcial" significa em cada linha

| RF | O que está testado | O que falta e onde entra |
|---|---|---|
| RF-01 | validação e normalização de nome e e-mail; identidade obrigatória | `Credencial` com hash e unicidade entre cadastros — `UsuarioRepository`, fase de aplicação |
| RF-02 | a matriz de permissão dos três perfis | comparação de senha e sessão — fase de aplicação |
| RF-03 | quais campos podem mudar e que o identificador não muda | persistência e releitura — fase de aplicação |
| RF-10 | a regra de quais situações são públicas | o catálogo que varre a coleção — porta `CatalogoPublicoDeEventos`, fase de aplicação |

---

## Regras de negócio

| RN | Regra | Classe / método | Teste | Status |
|---|---|---|---|---|
| RN-01 | `Email` normalizado identifica uma única conta | `Email` (construtor compacto) | `emailNormalizaEspacosExternosEMaiusculas` | testado |
| RN-02 | fotografia é opcional e nunca bloqueia cadastro | `Usuario` não possui campo de fotografia | — (nada a bloquear) | implementado |
| RN-04 | o estado do evento controla visibilidade | `Evento.estaVisivelPublicamente`, `SituacaoDoEvento` | `eventoEmRascunhoNaoEhVisivelPublicamente`, `eventoPublicadoEhVisivelPublicamente`, `eventoEncerradoPermaneceVisivelPublicamente` | testado |
| RN-18 | somente autorizado altera dados operacionais | `podeExecutar`, `Evento.exigirOperador` + `OperadorDoEvento` (E-26) | `AutorizacaoTest` (8), `operadorDiferenteDoOrganizadorNaoPublicaEvento`, `operadorDiferenteDoOrganizadorNaoEncerraEvento` | testado |
| RN-20 | período usa o fuso configurado no evento | `PeriodoDoEvento.fuso` | `periodoPreservaOFusoConfiguradoNoInicio`, `zonasDiferentesSaoRecusadas` | testado |

---

## Requisitos não funcionais atendidos no domínio

| RNF | Exigência | Como é atendido | Evidência |
|---|---|---|---|
| RNF-12 | regras centrais com testes independentes da interface | os 37 testes rodam sem banco, sem HTTP e sem tela | `mvn -pl dominio -Dtest=...` |
| RNF-08 | dado sensível não vaza | `Usuario` não guarda senha em texto; a credencial ficará fora do agregado | ausência de campo, declarada em `01` |
| — | independência do relógio da máquina | nenhuma classe chama `now()`; o instante chega por parâmetro | `PeriodoDoEventoTest` usa datas fixas |

---

## Critérios de orientação a objetos

| ROO | Critério | Onde a evidência está |
|---|---|---|
| ROO-01 | Modelo de domínio — vocabulário do requisito, sem recipientes de dados | `Evento` só faz ciclo de vida; `Email` só faz e-mail |
| ROO-02 | Encapsulamento — invariantes protegidas, sem setters indiscriminados | sem setter de situação nem de identificador; validação antes da mutação |
| ROO-03 | Objetos de valor — imutabilidade com validação junto do conceito | `Email`, `NomeDePessoa`, `PeriodoDoEvento` como `record` imutável |
| ROO-04 | Composição e colaboração — `Usuario` compõe nome e e-mail; `Evento` compõe o período | `Usuario`, `Evento`, `PeriodoDoEvento` |
| ROO-05 | Polimorfismo — ponto real de variação, sem cadeia de `if`/`switch` por tipo | `podeExecutar` implementado por subtipo, sem `if (perfil == ...)` |
| ROO-06 | Herança — relação conceitual substituível | `sealed abstract class Usuario` com três subtipos `final` |
| ROO-08 | SOLID — coesão, inversão de dependência e extensibilidade | `evento` e `usuario` importam apenas `comum` |
| ROO-09 | Arquitetura hexagonal — domínio independente de interface, framework e persistência | `usuario` e `evento` importam apenas `comum`; nenhuma dependência de banco ou tela |
| ROO-10 | Padrões de projeto — aplicados e justificados por efeito no código | `04-padroes-e-refatoracoes.md`, Parte I |
| ROO-11 | Erros do domínio — falhas e estados inválidos explícitos | `EventoInvalido`, `ValorInvalido` com texto explicativo |
| ROO-12 | Testes e refatoração — comportamento testado sem interface | `04-padroes-e-refatoracoes.md`, Parte II |

---

## Contagem verificável

| Suíte | Testes |
|---|---|
| `ObjetosDeValorDeUsuarioTest` | 8 |
| `AutorizacaoTest` | 8 |
| `UsuarioTest` | 4 |
| `EventoTest` | 28 |
| `PeriodoDoEventoTest` | 4 |
| **Total da parte do Augusto** | **37** |

Reactor completo em 10/09/2026: `mvn verify` → `BUILD SUCCESS`, 523 testes, 0 falhas,
0 erros.

> **Vocabulário de situação, alinhado em 14/09/2026.** Esta matriz usava `testado`,
> `testado (parcial)` e `implementado` — palavras da fase em que o projeto era só domínio, e o
> último desses três nem é definido pela matriz consolidada. Desde a integração, os três estados
> que valem são os de `docs/rastreabilidade.md`: **testado** (há teste automatizado),
> **integrado** (passa por caso de uso, porta e banco reais) e **demonstrável** (executável ponta
> a ponta). Uma linha demonstrável implica as outras duas.
>
> As linhas abaixo passaram a **demonstrável**, que é o que elas são desde a integração e o que a
> matriz consolidada já dizia. A mesma defasagem já havia sido corrigida nos **dossiês**; as **matrizes** ficaram para trás.

