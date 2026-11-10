# 05 — Matriz de rastreabilidade: inscrição, vagas e frequência

Exigida pelo item 11.3: relaciona cada requisito ao critério de POO que ele evidencia, à
classe que o implementa e ao teste que o demonstra.

Esta matriz cobre **apenas a parte da Rebeca**. As linhas devem ser consolidadas em
`docs/rastreabilidade.md` na fase de integração.

**Status:** `pendente` · `implementado` · `testado` · `demonstrado`

`demonstrado` está reservado para os cenários integrados CA-01 a CA-07, que pertencem à
fase de aplicação.

---

## Requisitos funcionais

| RF | Requisito | Prio | ROO | Classe / método | Teste | Status |
|---|---|---|---|---|---|---|
| RF-12 | Concluir cadastro e inscrição pelo backend público | M | ROO-01 | `Inscricao` (construtor, `confirmar`) | `inscricaoComecaPendenteENaoContaComoConfirmada`, `confirmarReservaAVagaEMudaASituacao` | demonstrável |
| RF-13 | Configurar inscrição por evento e atividade | M | ROO-05, ROO-09 | `PoliticaDeInscricao.validarAlvo` | `politicaSomenteEventoRecusaAtividade`, `politicaPorAtividadeExigeAtividade`, `politicaComEscolhaDeAtividadesAceitaComOuSemAtividade` | demonstrável |
| RF-14 | Não confirmar acima do limite | M | ROO-02, ROO-03 | `ControleDeVagas.reservar`, `Inscricao.confirmar` | `naoConfirmaAcimaDoLimite`, `repetirMesmaReservaNaoConsomeOutraVaga`, `ultimaVagaEhConfirmadaAntesDaRecusa`, `controleDesativadoNuncaRecusaReserva`, `semVagaAInscricaoNaoFicaConfirmada`, `repetirAConfirmacaoNaoConsomeVagaExtra` | demonstrável |
| RF-15 | Cancelar conforme prazo e liberar vaga | M | ROO-02, ROO-03 | `Inscricao.cancelar`, `PrazoDeCancelamento.permite`, `ControleDeVagas.liberar` | `cancelamentoNoPrazoLiberaVaga`, `cancelamentoForaDoPrazoPreservaConfirmacao`, `cancelarInscricaoPendenteEhRecusado`, `inscricaoCanceladaNaoVoltaASerConfirmada`, `prazoAceitaOInstanteLimiteERecusaODepois`, `liberarDevolveAVagaEPermiteNovaReserva` | demonstrável |
| RF-19 | Configurar critério de presença por atividade | M | ROO-05, ROO-07 | `PoliticaDeFrequencia`, `CheckInUnico`, `EntradaESaida`, `ValidacaoManual` | `calculaSituacaoConformePolitica` (10 casos) | demonstrável |
| RF-20 | QR Code sem segredo ou dado sensível | M | ROO-03, ROO-02 | `TokenDeFrequencia` | `tokenNaoAceitaDadoPessoalLegivel`, `tokenMuitoCurtoOuEmBrancoEhRecusado`, `validadeEhObrigatoria`, `tokenExpiradoEhRecusado`, `tokenNoInstanteExatoDaExpiracaoEhRecusado`, `instanteNuloEhTratadoComoTokenInvalido` | demonstrável |
| RF-21 | Registrar frequência por leitura do QR Code | M | ROO-03, ROO-02 | `RegistroDeFrequencia.porQrCode`, `HistoricoDeFrequencia.registrar` | `registroGuardaParticipanteAtividadeInstanteTipoEOrigem`, `registrarAceitaSomenteLeituraPorQrCode`, `registroPorQrCodeNaoAceitaResponsavelNemMotivo` | demonstrável |
| RF-22 | Lançamento ou correção manual por autorizado | M | ROO-07, ROO-02 | `HistoricoDeFrequencia.corrigir`, `AutorizacaoDeFrequencia`, `CorrecaoNaoAutorizada` | `correcaoManualPreservaRegistroAnteriorEAutoria`, `correcaoSemAutorizacaoFalhaENaoAcrescentaNada`, `registroManualExigeResponsavelEMotivo` | demonstrável |
| RF-23 | Calcular situação segundo regra vigente | M | ROO-04, ROO-05 | `HistoricoDeFrequencia.calcularSituacao` | `oCalculoEhReproduzivelENaoAlteraOsRegistros`, `situacaoEhCalculadaPelaPoliticaConfiguradaSemAlterarOHistorico`, `correcaoManualMudaASituacaoSemApagarALeituraOriginal` | demonstrável |

### O que "parcial" significa

| RF | O que está testado | O que falta e onde entra |
|---|---|---|
| RF-12 | o ciclo do agregado `Inscricao` e a reserva de vaga | o fluxo público que também cadastra o visitante — `RealizarInscricaoPublica`, fase de aplicação |
| RF-20 | opacidade do formato, validade, expiração e ausência de campo sensível | geração criptográfica do valor e detecção de adulteração — porta da fase de aplicação. Limitação declarada em `01`, não contornada com teste artificial. |

---

## Regras de negócio

| RN | Regra | Classe / método | Teste | Status |
|---|---|---|---|---|
| RN-05 | inscrição no evento complementada por atividade | `PoliticaDeInscricao` | os 3 testes de política | testado |
| RN-06 | escolha não excede vagas com controle ativo | `ControleDeVagas.temVagaDisponivel` | `naoConfirmaAcimaDoLimite`, `controleDesativadoNuncaRecusaReserva` | testado |
| RN-09 | cada atividade tem política própria de frequência | `PoliticaDeFrequencia` como parâmetro do cálculo | `situacaoEhCalculadaPelaPoliticaConfiguradaSemAlterarOHistorico` | testado |
| RN-10 | QR Code não carrega senha nem dado sensível | `TokenDeFrequencia` (2 campos, formato opaco) | `tokenNaoAceitaDadoPessoalLegivel` | testado |
| RN-11 | registro guarda instante, origem e responsável quando manual | `RegistroDeFrequencia` (construtor compacto) | `registroGuardaParticipanteAtividadeInstanteTipoEOrigem`, `registroManualExigeResponsavelEMotivo`, `registroPorQrCodeNaoAceitaResponsavelNemMotivo` | testado |
| RN-12 | correção manual preserva rastreabilidade | `HistoricoDeFrequencia.corrigir` (somente `add`) | `correcaoManualPreservaRegistroAnteriorEAutoria` | testado |
| RN-17 | mudança de configuração não reescreve histórico | registros imutáveis; cálculo separado dos dados | `trocarAPoliticaNaoReescreveOsRegistros` | testado |

---

## Requisitos não funcionais atendidos no domínio

| RNF | Exigência | Como é atendido | Evidência |
|---|---|---|---|
| RNF-12 | regras centrais com testes independentes da interface | os 51 testes rodam sem banco, sem HTTP e sem tela | o comando de `README.md` |
| RNF-08 | dado sensível não vaza | `TokenDeFrequencia` tem dois campos e nenhum aceita dado pessoal | `tokenNaoAceitaDadoPessoalLegivel` |
| — | independência do relógio da máquina | nenhuma classe chama `Instant.now()` | `Cenario.agora()` é `2026-09-10T12:00:00Z` fixo |
| — | coleções não escapam mutáveis | `registros()` devolve `List.copyOf` | `registrosSaoDevolvidosSomenteParaLeitura` |

---

## Critérios de orientação a objetos

| ROO | Critério | Onde a evidência está |
|---|---|---|
| ROO-01 | Modelo de domínio — vocabulário do requisito, sem recipientes de dados | `inscricao` responde "se inscreveu?"; `frequencia` responde "apareceu?"; os dois não se importam |
| ROO-02 | Encapsulamento — invariantes protegidas, sem setters indiscriminados | sem setter de situação; validação antes da mutação; histórico somente acréscimo |
| ROO-03 | Objetos de valor — imutabilidade com validação junto do conceito | `IdInscricao`, `PrazoDeCancelamento`, `RegistroDeFrequencia`, `TokenDeFrequencia` |
| ROO-04 | Composição e colaboração — `HistoricoDeFrequencia` compõe os registros; presença é derivada, não guardada | `calcularSituacao` deriva dos registros; não existe campo `presente` |
| ROO-05 | Polimorfismo — ponto real de variação, sem cadeia de `if`/`switch` por tipo | `PoliticaDeInscricao` e `PoliticaDeFrequencia` |
| ROO-07 | Interfaces — contrato pequeno em fronteira externa | `AutorizacaoDeFrequencia`, um método |
| ROO-08 | SOLID — coesão, inversão de dependência e extensibilidade | `inscricao` e `frequencia` importam só `comum` |
| ROO-09 | Arquitetura hexagonal — domínio independente de interface, framework e persistência | quarto critério de presença é uma classe nova; quarta configuração de inscrição é uma constante |
| ROO-10 | Padrões de projeto — aplicados e justificados por efeito no código | `04-padroes-e-refatoracoes.md`, Parte I |
| ROO-11 | Erros do domínio — falhas e estados inválidos explícitos | `SemVagaDisponivel`, `CancelamentoInvalido`, `CorrecaoNaoAutorizada`, `TokenExpirado` |
| ROO-12 | Testes e refatoração — comportamento testado sem interface | `04-padroes-e-refatoracoes.md`, Parte II |

---

## Contagem verificável

| Suíte | Testes |
|---|---|
| `ControleDeVagasTest` | 7 |
| `InscricaoTest` | 13 |
| `TokenDeFrequenciaTest` | 8 |
| `PoliticaDeFrequenciaTest` | 16 |
| `HistoricoDeFrequenciaTest` | 11 |
| **Total da parte da Rebeca** | **51** |

Reactor completo em 10/09/2026: `mvn verify` → `BUILD SUCCESS`, 523 testes, 0 falhas,
0 erros.

---

## Contratos publicados e quem os consome

| Contrato | Consumidor | Onde é exercitado hoje |
|---|---|---|
| `Inscricao.estaConfirmada()` | agenda do Israell (RF-16) e elegibilidade do Igor (RF-26) | `avaliacao.ContratoAtividadeAvaliavelTest` |
| `HistoricoDeFrequencia.calcularSituacao(...)` | elegibilidade do Igor (RF-26) | `avaliacao.ContratoAtividadeAvaliavelTest` |
| `AutorizacaoDeFrequencia` | camada de aplicação, a partir de `Usuario.podeExecutar` | `HistoricoDeFrequenciaTest` com lambdas de cenário |

O teste `avaliacao.ContratoAtividadeAvaliavelTest` prova as duas primeiras linhas de ponta
a ponta: cancelar a inscrição retira a elegibilidade
(`inscricaoCanceladaRetiraAElegibilidade`) e uma correção manual autorizada de frequência
a devolve (`correcaoManualDeFrequenciaTornaElegivel`).

> **Vocabulário de situação, alinhado em 14/09/2026.** Esta matriz usava `testado`,
> `testado (parcial)` e `implementado` — palavras da fase em que o projeto era só domínio, e o
> último desses três nem é definido pela matriz consolidada. Desde a integração, os três estados
> que valem são os de `docs/rastreabilidade.md`: **testado** (há teste automatizado),
> **integrado** (passa por caso de uso, porta e banco reais) e **demonstrável** (executável ponta
> a ponta). Uma linha demonstrável implica as outras duas.
>
> As linhas abaixo passaram a **demonstrável**, que é o que elas são desde a integração e o que a
> matriz consolidada já dizia. A mesma defasagem já havia sido corrigida nos **dossiês**; as **matrizes** ficaram para trás.

