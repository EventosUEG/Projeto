# 01 — Recorte de requisitos do subdomínio de Avaliação

Tudo o que a minha parte precisa atender, recortado do documento
`000 - Descrições do Projeto` v1.1 (10/08/2026). As citações são literais; a coluna de
interpretação é minha leitura, e é o que virou código.

---

## Requisitos funcionais (seção 4.6)

| ID | Requisito (texto do PDF) | Prio | Critério mínimo de aceitação (texto do PDF) |
|---|---|---|---|
| **RF-24** | Criar questionários configuráveis para atividades ou apresentações. | M | Organizador define título, perguntas e tipos de resposta. |
| **RF-25** | Suportar ao menos resposta textual, escolha única e escala numérica. | M | Cada tipo é exibido, validado e persistido corretamente. |
| **RF-26** | Restringir a avaliação a participante inscrito e com presença validada. | M | Usuário inelegível não envia avaliação; **motivo é apresentado**. |
| **RF-27** | Evitar múltiplas respostas do mesmo participante ao mesmo questionário. | M | Nova tentativa é bloqueada **ou** atualiza a resposta, conforme regra documentada. |
| **RF-28** | Consolidar resultados das avaliações. | M | Organizador consulta quantidades, distribuições simples e comentários, **preservando a identificação conforme política adotada**. |

Os quatro requisitos são **M (obrigatórios)**. Nenhum deles pode ser adiado ou
simplificado ao ponto de perder a regra central — o item 10.1 é explícito: *"a
simplificação deve ser declarada e não pode eliminar regra central"*.

### O que eu li em cada um

**RF-24 — "configuráveis"** é a palavra que carrega o requisito. Um questionário fixo,
com as mesmas cinco perguntas para toda atividade, não atende. O organizador precisa
montar o instrumento: título, instruções, quais perguntas, de quais tipos, em que ordem,
com qual política e em qual janela de tempo.

**RF-25 — "ao menos"** significa que três tipos são o mínimo, não o teto. O modelo
precisa aceitar um quarto tipo sem reescrita. Foi o que determinou a hierarquia de
`Pergunta` em vez de um campo `tipo`.

**RF-26 — "motivo é apresentado"** é a metade do requisito que costuma ser esquecida.
Não basta recusar: é preciso dizer *qual* condição falhou. Um método que devolvesse
`boolean` não teria como cumprir isso. Daí `ResultadoDeElegibilidade` e
`MotivoDeInelegibilidade`.

**RF-27 — "bloqueada ou atualiza"** é o próprio requisito descrevendo um ponto de
variação. Os dois comportamentos são aceitos; o que se exige é que a regra esteja
documentada. Virou `PoliticaDeEdicao`, com as duas constantes.

**RF-28 — "preservando a identificação conforme política adotada"** liga a consolidação
à RN-15. O relatório não pode vazar quem respondeu quando o questionário for anônimo.

---

## Regras de negócio (seção 5)

| ID | Regra (texto do PDF) | Onde está no código |
|---|---|---|
| **RN-13** | Somente participante inscrito e com presença validada pode avaliar a atividade. | `Questionario.verificarElegibilidade` |
| **RN-14** | Cada participante possui no máximo uma resposta válida por questionário, salvo edição explicitamente permitida. | `Questionario.submissaoValidaDe` + `PoliticaDeEdicao` |
| **RN-15** | A política de identificação ou anonimato das respostas deve ser informada antes do envio. | `PoliticaDeIdentificacao`, congelada em `Avaliacao` |
| **RN-17** | Mudanças de regra não podem alterar silenciosamente registros históricos já consolidados. | `Questionario.adicionarPergunta` + `SituacaoDaAvaliacao.SUBSTITUIDA` |

Duas outras regras tocam o subdomínio de fora:

- **RN-20** — *"horários e datas devem considerar o fuso definido para o evento"*. Ver a
  decisão sobre `LocalDateTime` em [02-modelagem-e-decisoes.md](02-modelagem-e-decisoes.md).
- **RN-18** — só administrador ou organizador autorizado altera dados operacionais. É
  autorização, verificada na API (RNF-06), não no domínio.

---

## Requisitos não funcionais que incidem aqui

| ID | Exigência | Consequência no código |
|---|---|---|
| **RNF-07** | Entradas inválidas rejeitadas com mensagens compreensíveis e sem corromper dados. | Toda exceção diz qual pergunta, o que houve e o que se esperava. |
| **RNF-08** | Coletar apenas dados necessários; dados de avaliação seguem a política declarada. | `RespostaConsolidavel` carrega o autor já anonimizado — a identidade real não entra no fluxo de consolidação. |
| **RNF-12** | Regras centrais com testes automatizados independentes da interface. | 83 testes de domínio, sem banco, sem tela, sem framework. |
| **RNF-13** | Nomes expressivos, responsabilidades delimitadas, dependências justificáveis. | Uma única dependência externa: `AtividadeAvaliavel`. |
| **RNF-01** | Domínio separado de interface, persistência e integrações. | O `pom.xml` recusa qualquer dependência que não seja JUnit de teste. |

---

## Cenário ponta a ponta

**CA-06 — Avaliação:** *"Participante inscrito e presente responde questionário; outro
usuário inelegível é impedido."*

Os testes em `QuestionarioElegibilidadeTest` cobrem as duas metades do cenário, e
`ContratoAtividadeAvaliavelTest` as exercita contra uma atividade montada com os domínios
reais de Israell e Rebeca.

> **O que mudou com a integração.** No alvo isolado havia uma classe executável,
> `DemonstracaoAvaliacao`, que rodava o cenário CA-06 ponta a ponta no console. Ela foi
> **descartada por decisão da equipe** em 10/09/2026: a demonstração será refeita em
> conjunto, cobrindo os cenários integrados, e não herdada de um subdomínio isolado.
>
> Dois motivos pesaram. Ela é adaptador de entrada, não domínio — o próprio javadoc dela
> dizia isso — e a pasta-alvo ainda não tem essa camada. E ela dependia de um dublê
> (`AtividadeDeDemonstracao`) que existia "porque a `Atividade` do Israell ainda não está
> pronta"; agora está, e o dublê perdeu a razão de ser.
>
> CA-06 continua coberto por testes. O status `demonstrado` só será usado quando a
> demonstração conjunta de CA-01 a CA-07 existir. A classe original permanece em
> `projetoAlvo` como histórico.

---

## Critérios de POO que este subdomínio evidencia (seção 8.4)

A parte de Avaliação é onde três dos ROO mais difíceis aparecem naturalmente. Isso não
é coincidência: o próprio documento, na página 13, sugere para questionários
*"composição ou hierarquia de perguntas e validação polimórfica de respostas"*.

| ROO | Aspecto | Evidência aqui |
|---|---|---|
| ROO-03 | Objetos de valor | `JanelaDeRespostas`, `EscalaNumerica`, `Opcao`, `IdUsuario` |
| ROO-05 | Polimorfismo | `Pergunta` valida **e** consolida polimorficamente; `PoliticaDeEdicao`; `PoliticaDeIdentificacao` |
| ROO-11 | Erros do domínio | `MotivoDeInelegibilidade` + 5 exceções de domínio com informação |

E, além desses três, o subdomínio também sustenta ROO-01, ROO-02, ROO-04, ROO-06,
ROO-07, ROO-08, ROO-10 e ROO-12 — a tabela completa está em
[05-rastreabilidade.md](05-rastreabilidade.md).

---

## O que **não** é deste subdomínio

Registrar a fronteira evita retrabalho e discussão na reunião de quinta.

| Fora do escopo | De quem é | Por quê |
|---|---|---|
| Calcular situação de presença (RF-23) | Israell | É regra da Atividade. Aqui só se consulta o veredito. |
| Inscrição e vagas (RF-13, RF-14) | Rebeca | A avaliação nunca fala com `Inscricao` diretamente. |
| Certificado (RF-32 a RF-35) | equipe | Prioridade **D**; elegibilidade de certificado é a RN-16, não a RN-13. |
| Autorização do organizador (RN-18) | equipe / API | RNF-06 exige verificação no servidor, não no domínio. |
| Persistir o questionário | adaptador | O domínio não conhece banco. |

> **Atenção ao conflito documentado.** As anotações da equipe de 18/08 modelavam
> `Avaliador` como perfil e `Trabalho` como entidade com nota e recurso. O PDF v1.1
> contradiz isso na seção 3: *"'Avaliador' não é um perfil separado. Avaliar é uma
> capacidade temporária do participante que esteja inscrito e tenha presença validada
> na atividade."* Este subdomínio segue o PDF. Não existe classe `Avaliador` nem
> `Trabalho`.
