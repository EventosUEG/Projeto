# Augusto — Usuário, acesso e ciclo de vida do evento

Dossiê da parte do Augusto no projeto `plataforma-eventos`. Tudo aqui aponta para
código e teste que existem hoje na pasta-alvo; nada é promessa.

---

## O que é meu

| Pacote | Caminho |
|---|---|
| `usuario` | `dominio/src/main/java/br/ueg/eventos/dominio/usuario/` |
| `evento` | `dominio/src/main/java/br/ueg/eventos/dominio/evento/` |

Sou responsável por **identidade, perfis, autorização básica e ciclo de vida do
evento**. Não decido vagas, conflito de atividade, frequência nem avaliação: forneço a
identidade (`IdUsuario`) e o contexto do evento (`IdEvento`) para quem decide.

## Requisitos sob minha responsabilidade direta

| RF | Obrigação | Situação |
|---|---|---|
| RF-01 | Cadastrar usuário com nome, e-mail e senha; rejeitar e-mail duplicado | **completo** — `Usuario`, `NomeDePessoa`, `Email` e `Credencial`; caso de uso `CadastrarUsuario`; `POST /api/usuarios`; cadastro pelo site. Unicidade de e-mail garantida no banco por `uq_usuario_email` e testada em `CadastrarUsuarioTest`. **Conceder perfil é operação administrativa** (E-22): a rota pública só cria `PARTICIPANTE`; `ORGANIZADOR` e `ADMINISTRADOR` exigem sessão com `GERENCIAR_USUARIOS` |
| RF-02 | Autenticar e aplicar permissões por perfil | **completo** — `podeExecutar` + `AutenticarUsuario` + sessão HTTP (D-02); `POST /api/sessao`; senha por PBKDF2 (E-08). `ApiTest$Identidade` prova que e-mail inexistente e senha errada dão a mesma resposta. O administrador exerce as duas responsabilidades que a seção 3 lhe dá: **cria organizadores** (E-22) e **consulta os eventos de todos** (E-23, via `CONSULTAR_TODOS_OS_EVENTOS`) |
| RF-03 | Participante consulta e atualiza dados básicos | **completo** — `Usuario.atualizarDados` + `AtualizarDadosDoParticipante`; `PUT /api/usuarios/eu`; tela "Meus dados" no site |
| RF-04 | Criar, editar, consultar e encerrar eventos | **completo** — `Evento` com título, descrição, período, modalidade, local e as regras gerais; `corrigirApresentacao` e `mudarRealizacao`; `PUT /api/eventos/{id}`; formulário na aba "Eventos e programação". Decisões **E-18** e **E-19** |
| RF-10 | Publicar eventos para consulta pública | **completo** — `Evento.estaVisivelPublicamente()`; `GET /api/eventos` chama `catalogoPublico()`, que só sabe devolver o visível; catálogo na página inicial do site |
| RF-29 | Relatório de inscritos por evento e atividade | **completo** — `Relatorios.RelatorioDeInscritos` com linhas **e** totalizações por situação; o CSV fica só com os dados (**E-20**) |
| RF-30 | Relatório de frequência e participação | **completo** — `Relatorios.frequencia`; `GET /api/relatorios/frequencia` e `.csv`; tabela e exportação no desktop |
| RF-31 | Exportar ao menos um relatório em formato portátil | **completo** — `ExportadorCsv`: UTF-8 com BOM, separador `;` e escape RFC 4180 |

São **oito** requisitos: RF-01 a RF-04, RF-10 e RF-29 a RF-31.

> **Esta tabela já foi de "parcial".** Enquanto o projeto era só domínio, RF-01, RF-02, RF-03 e
> RF-10 dependiam de uma camada de aplicação que não existia, e RF-29 a RF-31 não tinham
> código nenhum. Todas foram fechadas nas etapas E3 a E10 do plano `008`. A leitura antiga
> sobreviveu por dois dias e foi corrigida em 12/09.

## Como rodar a minha parte

```bash
cd "D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe"
mvn -pl dominio "-Dtest=ObjetosDeValorDeUsuarioTest,AutorizacaoTest,UsuarioTest,PeriodoDoEventoTest,EventoTest" test
```

Resultado esperado: `BUILD SUCCESS` com **37 testes, 0 falhas, 0 erros** — 14 do pacote
`usuario` e 20 do pacote `evento`.

Para o projeto inteiro:

```bash
mvn verify
```

Resultado esperado: `BUILD SUCCESS` com **606 testes, 0 falhas, 0 erros**.

## Mapa das classes

### Pacote `usuario`

| Tipo | Papel |
|---|---|
| `Usuario` | classe **selada** e abstrata; guarda identidade, nome e e-mail e define o contrato `perfil()` e `podeExecutar(OperacaoProtegida)` |
| `Participante` | perfil que participa dos fluxos; não executa operação protegida |
| `Organizador` | opera eventos: `GERENCIAR_EVENTO` e `ENCERRAR_EVENTO` |
| `Administrador` | executa toda operação protegida, inclusive `GERENCIAR_USUARIOS` |
| `Perfil` | enum de identificação do perfil, para consulta e relatório |
| `OperacaoProtegida` | enum das quatro operações que exigem permissão, incluindo `REGISTRAR_FREQUENCIA` (RF-22) |
| `NomeDePessoa` | objeto de valor: recusa nulo e vazio, remove espaços das pontas |
| `Email` | objeto de valor: normaliza para minúsculas, remove espaços e valida o formato |

### Pacote `evento`

| Tipo | Papel |
|---|---|
| `Evento` | agregado; guarda identificador, organizador e período, e controla a máquina de estados |
| `PeriodoDoEvento` | objeto de valor: início anterior ou igual ao fim, mesmo fuso nas duas pontas, expõe `fuso()` |
| `SituacaoDoEvento` | enum `RASCUNHO`, `PUBLICADO`, `ENCERRADO` |
| `EventoInvalido` | erro de domínio para transição ou operador inválidos |

## Fronteiras

**O que eu publico para os outros:**

- `IdUsuario` — identidade de qualquer pessoa, consumida por `programacao`, `inscricao`, `frequencia` e `avaliacao`.
- `IdEvento` — contexto do evento, consumido por `programacao` e `inscricao`.
- `Usuario.podeExecutar(OperacaoProtegida)` — a decisão de permissão. A camada de aplicação usa isso para preencher contratos como `frequencia.AutorizacaoDeFrequencia`.
- `Evento.estaVisivelPublicamente()` — a regra de visibilidade pública.

**O que eu consumo:** quatro tipos, todos de `comum` — `IdUsuario`, `IdEvento`,
`ErroDeDominio` e `ValorInvalido`. Dentro deles, `usuario` importa só `IdUsuario` e
`ValorInvalido`; `evento` importa os quatro. Meus pacotes não importam `programacao`,
`inscricao`, `frequencia` nem `avaliacao`.

**O que eu deliberadamente não faço:** não conto vagas, não detecto conflito de horário,
não calculo presença e não sei o que é um questionário.

## Estrutura de arquivos

```
dominio/src/main/java/br/ueg/eventos/dominio/
├── usuario/
│   ├── Usuario.java            (selada, abstrata)
│   ├── Participante.java
│   ├── Organizador.java
│   ├── Administrador.java
│   ├── Perfil.java
│   ├── OperacaoProtegida.java
│   ├── NomeDePessoa.java
│   └── Email.java
└── evento/
    ├── Evento.java
    ├── PeriodoDoEvento.java
    ├── SituacaoDoEvento.java
    └── EventoInvalido.java

dominio/src/test/java/br/ueg/eventos/dominio/
├── usuario/
│   ├── UsuarioTest.java                    (2 testes)
│   ├── AutorizacaoTest.java                (7 testes)
│   ├── ObjetosDeValorDeUsuarioTest.java    (8 testes)
│   └── Cenario.java
└── evento/
    ├── EventoTest.java                     (16 testes)
    ├── PeriodoDoEventoTest.java            (4 testes)
    └── Cenario.java
```

## Documentos deste dossiê

| Arquivo | Conteúdo |
|---|---|
| `01-recorte-de-requisitos.md` | os requisitos que me cabem e como eu os li |
| `02-modelagem-e-decisoes.md` | por que cada responsabilidade ficou onde ficou |
| `03-diagrama-usuario-evento.puml` | diagrama de classes dos meus dois pacotes |
| `04-padroes-e-refatoracoes.md` | dois padrões e duas refatorações, com efeito observável |
| `05-rastreabilidade.md` | requisito → critério de POO → classe → teste → status |
| `06-roteiro-de-estudo.md` | ordem de leitura, perguntas e exercícios |
