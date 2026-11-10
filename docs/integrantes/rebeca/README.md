# Rebeca — Inscrição, vagas e frequência

Dossiê da parte da Rebeca no projeto `plataforma-eventos`. Tudo aqui aponta para código
e teste que existem hoje na pasta-alvo; nada é promessa.

---

## O que é meu

| Pacote | Caminho |
|---|---|
| `inscricao` | `dominio/src/main/java/br/ueg/eventos/dominio/inscricao/` |
| `frequencia` | `dominio/src/main/java/br/ueg/eventos/dominio/frequencia/` |

Sou responsável pelo **vínculo do participante com o evento e a atividade**: regras de
vagas e cancelamento, registro de frequência, QR Code, correção manual e cálculo da
situação de presença. Não crio usuários, não defino programação e não conheço perguntas
de avaliação.

## Requisitos sob minha responsabilidade direta

| RF | Obrigação | Situação no domínio |
|---|---|---|
| RF-12 | Concluir cadastro e inscrição a partir do backend público | **completo** — `Inscricao` + `RealizarInscricao`; `POST /api/inscricoes`; o visitante cria conta e se inscreve pelo site, sem sair dele |
| RF-13 | Configurar inscrição por evento e atividade | **completo** — a política é do **evento** e o organizador a define (**E-19**); `PoliticaDeInscricao.validarAlvo` recusa a combinação errada; o limite de vagas vem de `Atividade.limiteDeVagas` |
| RF-14 | Não confirmar acima do limite | **completo** — `ControleDeVagas`, idempotente por `IdInscricao` (RNF-11); exercitado por HTTP em `ApiTest.limiteDeVagasPelaApi` |
| RF-15 | Cancelar conforme prazo e liberar vaga | **completo** — `AntecedenciaDeCancelamento`, em horas antes do início, padrão 48 e **configurável** (**E-19**); o prazo é calculado pelo servidor (**E-13**); botão na agenda do site |
| RF-19 | Configurar critério de presença por atividade | **coberto** — `PoliticaDeFrequencia` com três implementações |
| RF-20 | Gerar QR Code sem segredo ou dado sensível | **coberto no domínio** — `TokenDeFrequencia` opaco com validade; a geração criptográfica é porta da aplicação |
| RF-21 | Registrar frequência por leitura do QR Code | **coberto** — `HistoricoDeFrequencia.registrar` e `RegistroDeFrequencia.porQrCode` |
| RF-22 | Permitir lançamento ou correção manual por autorizado | **coberto** — `corrigir` com `AutorizacaoDeFrequencia` |
| RF-23 | Calcular situação segundo regra vigente | **coberto** — `HistoricoDeFrequencia.calcularSituacao` |

## Como rodar a minha parte

```bash
cd "D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe"
mvn -pl dominio "-Dtest=ControleDeVagasTest,InscricaoTest,TokenDeFrequenciaTest,PoliticaDeFrequenciaTest,HistoricoDeFrequenciaTest" test
```

Resultado esperado: `BUILD SUCCESS` com **51 testes, 0 falhas, 0 erros** — 20 de
inscrição e 31 de frequência.

Para o projeto inteiro:

```bash
mvn verify
```

Resultado esperado: `BUILD SUCCESS` com **606 testes, 0 falhas, 0 erros**.

## Mapa das classes

### Pacote `inscricao`

| Tipo | Papel |
|---|---|
| `Inscricao` | agregado; protege situação, alvo, participante, instante e cancelamento |
| `IdInscricao` | identificador local, chave da reserva de vaga |
| `SituacaoDaInscricao` | `PENDENTE`, `CONFIRMADA`, `CANCELADA` |
| `PoliticaDeInscricao` | três configurações: `SOMENTE_EVENTO`, `EVENTO_COM_ESCOLHA_DE_ATIVIDADES`, `POR_ATIVIDADE` |
| `ControleDeVagas` | reserva e libera capacidade de forma **idempotente**; `limitadoA(n)` ou `ilimitado()` |
| `PrazoDeCancelamento` | decide se a transição é permitida em um instante |
| `SemVagaDisponivel`, `CancelamentoInvalido`, `InscricaoInvalida` | erros de domínio |

### Pacote `frequencia`

| Tipo | Papel |
|---|---|
| `RegistroDeFrequencia` | marcação imutável: participante, atividade, instante, tipo, origem, responsável e motivo |
| `TipoDeMarcacao` | `CHECK_IN`, `ENTRADA`, `SAIDA`, `VALIDACAO_MANUAL` |
| `OrigemDaMarcacao` | `QR_CODE`, `MANUAL` |
| `TokenDeFrequencia` | conteúdo opaco do QR Code, com validade |
| `PoliticaDeFrequencia` | Strategy do cálculo de presença |
| `CheckInUnico`, `EntradaESaida`, `ValidacaoManual` | as três políticas |
| `SituacaoDePresenca` | `PRESENTE`, `PARCIAL`, `AUSENTE` |
| `HistoricoDeFrequencia` | agregado **somente acréscimo**; registra, corrige e calcula |
| `AutorizacaoDeFrequencia` | contrato de permissão preenchido pela camada de aplicação |
| `TokenExpirado`, `CorrecaoNaoAutorizada` | erros de domínio |

## Fronteiras

**O que eu publico:**

- `Inscricao.estaConfirmada()` — usado pela agenda do Israell (RF-16) e pela elegibilidade
  do Igor (RF-26).
- `HistoricoDeFrequencia.calcularSituacao(PoliticaDeFrequencia)` — o veredito de presença.
- `AutorizacaoDeFrequencia` — contrato que a camada de aplicação preenche a partir de
  `Usuario.podeExecutar`, do Augusto.

**O que eu consumo:** `inscricao` importa cinco tipos de `comum`; `frequencia` importa
quatro. Nenhum dos dois importa `usuario`, `evento`, `programacao` ou `avaliacao`.

**O que eu deliberadamente não faço:** não crio usuários, não defino a programação e não
sei o que é uma pergunta de avaliação. Meus dois pacotes também não se importam
mutuamente — `inscricao` e `frequencia` são independentes, e quem os compõe é o adaptador
da camada de aplicação.

## Estrutura de arquivos

```
dominio/src/main/java/br/ueg/eventos/dominio/
├── inscricao/
│   ├── Inscricao.java
│   ├── IdInscricao.java
│   ├── SituacaoDaInscricao.java
│   ├── PoliticaDeInscricao.java
│   ├── ControleDeVagas.java
│   ├── PrazoDeCancelamento.java
│   ├── SemVagaDisponivel.java
│   ├── CancelamentoInvalido.java
│   └── InscricaoInvalida.java
└── frequencia/
    ├── RegistroDeFrequencia.java
    ├── TipoDeMarcacao.java
    ├── OrigemDaMarcacao.java
    ├── TokenDeFrequencia.java
    ├── PoliticaDeFrequencia.java
    ├── CheckInUnico.java
    ├── EntradaESaida.java
    ├── ValidacaoManual.java
    ├── SituacaoDePresenca.java
    ├── HistoricoDeFrequencia.java
    ├── AutorizacaoDeFrequencia.java
    ├── TokenExpirado.java
    └── CorrecaoNaoAutorizada.java

dominio/src/test/java/br/ueg/eventos/dominio/
├── inscricao/
│   ├── ControleDeVagasTest.java        (7 testes)
│   ├── InscricaoTest.java              (13 testes)
│   └── Cenario.java
└── frequencia/
    ├── TokenDeFrequenciaTest.java      (8 testes)
    ├── PoliticaDeFrequenciaTest.java   (16 testes, 10 deles parametrizados)
    ├── HistoricoDeFrequenciaTest.java  (7 testes)
    └── Cenario.java
```

## Documentos deste dossiê

| Arquivo | Conteúdo |
|---|---|
| `01-recorte-de-requisitos.md` | os requisitos que me cabem e como eu os li |
| `02-modelagem-e-decisoes.md` | por que cada responsabilidade ficou onde ficou |
| `03-diagrama-inscricao-frequencia.puml` | diagrama de classes dos meus dois pacotes |
| `04-padroes-e-refatoracoes.md` | dois padrões e duas refatorações, com efeito observável |
| `05-rastreabilidade.md` | requisito → critério de POO → classe → teste → status |
| `06-roteiro-de-estudo.md` | ordem de leitura, perguntas e exercícios |
