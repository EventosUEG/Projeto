# 010 — API: endpoints

**Entregável 11.1, item 6** — *coleção ou documentação dos endpoints da API*.

**Base:** `http://localhost:7070` (configurável por `API_PORTA` ou `-Dapi.porta`).
**Formato:** JSON em UTF-8, exceto as duas rotas `.csv`.
**Autenticação:** sessão HTTP por cookie (decisão D-02).

> Toda rota chama um caso de uso e devolve o que ele respondeu. Nenhuma regra de negócio
> vive aqui — se uma resposta parece errada, a causa está no domínio ou no caso de uso, não
> nesta camada.

---

## 1. Como as respostas de erro funcionam

Todo erro devolve `{"erro": "mensagem"}`. O código HTTP vem da **classe** da exceção, não da
mensagem — o que impede a tradução de quebrar quando alguém melhora um texto.

| Código | Significado | Exceção de origem |
|---|---|---|
| **400** | o pedido viola uma invariante do domínio, ou está malformado | `ErroDeDominio`, `IllegalArgumentException` |
| **401** | não sei quem é você | `AutenticacaoFalhou` |
| **403** | sei quem é, e o perfil não permite | `AcessoNegado` |
| **404** | não existe — ou não é seu | `RecursoNaoEncontrado` |
| **409** | colide com o que já existe | `ConflitoDeDados` |
| **500** | falha de infraestrutura | `ErroDePersistencia` |

**Duas escolhas que a tabela esconde.** A primeira: e-mail inexistente e senha errada devolvem
o **mesmo** 401 com o **mesmo** texto — respostas distintas transformariam o login num
verificador de e-mails cadastrados. A segunda: o 500 nunca traz a mensagem do banco, que pode
conter nome de tabela e trecho de SQL; o detalhe fica no log do servidor (RNF-14).

---

## 2. Identidade — RF-01, RF-02, RF-03

### `POST /api/usuarios` — cadastrar (público)

```json
{ "nome": "Ana Souza", "email": "ana@ueg.br", "senha": "…", "perfil": "PARTICIPANTE" }
```

`perfil` é opcional e assume `PARTICIPANTE` — é o cadastro público de RF-12, e continua aberto
a quem não tem sessão.

**Conceder qualquer outro perfil é operação administrativa.** Pedir `ORGANIZADOR` ou
`ADMINISTRADOR` exige sessão com `GERENCIAR_USUARIOS`, que só o administrador tem (seção 3 do
protocolo: *"gerencia usuários organizadores"*). Antes disso, um visitante anônimo se cadastrava
como administrador e recebia as quatro permissões.

O primeiro administrador não nasce por esta rota: ele vem do `INSERT` de
`banco/dados-demonstracao.sql`. Um sistema em que alguém se promove sozinho não teria a regra.

**201** `{ "id": "…" }` · **400** dado inválido · **403** perfil privilegiado sem
`GERENCIAR_USUARIOS`, com o motivo no corpo · **409** e-mail já cadastrado (RN-01)

### `POST /api/sessao` — entrar

```json
{ "email": "ana@ueg.br", "senha": "…" }
```

**200** retrato do usuário · **401** credenciais inválidas

O retrato traz `id`, `nome`, `email`, `perfil` e `permissoes` — um mapa de
`OperacaoProtegida` para booleano. **O mapa é informativo:** serve para a tela não oferecer o
que vai ser negado. A decisão que vale é a do servidor, em cada caso de uso.

### `GET /api/sessao` — quem sou eu
**200** retrato · **401** sem sessão

### `DELETE /api/sessao` — sair
**204**

### `PUT /api/usuarios/eu` — RF-03

```json
{ "nome": "Ana Souza Lima", "email": "ana.lima@ueg.br" }
```

**200** retrato atualizado · **409** e-mail de outra conta

> O caminho é `/eu`, não `/{id}`. **Não existe** rota para alterar a conta de outra pessoa,
> então não existe verificação para alguém esquecer de fazer.

---

## 3. Eventos — RF-04, RF-06, RF-10

| Rota | Sessão | Requisito |
|---|---|---|
| `GET /api/eventos` | não | RF-10 — catálogo público |
| `GET /api/eventos/{id}` | não | evento visível |
| `POST /api/eventos` | organizador | RF-04 |
| `POST /api/eventos/{id}/publicacao` | organizador dono (ou administrador) | RF-04 |
| `POST /api/eventos/{id}/encerramento` | organizador dono (ou administrador) | RF-04 |
| `GET /api/meus-eventos` | organizador (ou administrador) | RF-06 |
| `PUT /api/eventos/{id}` | organizador dono (ou administrador) | RF-04 |
| `GET /api/meus-eventos/{id}/atividades` | organizador dono (ou administrador) | RF-06, RF-09 |
| `PUT /api/atividades/{id}/vagas` | organizador dono (ou administrador) | RF-13 |

```json
POST /api/eventos
{ "titulo":    "Semana de Sistemas de Informação",
  "descricao": "Minicursos, palestras e mesas da graduação.",
  "inicio":    "2026-10-20T08:00:00-03:00[America/Sao_Paulo]",
  "fim":       "2026-10-22T18:00:00-03:00[America/Sao_Paulo]",
  "modalidade": "PRESENCIAL",
  "local":      "Campus Central",
  "politicaDeInscricao": "EVENTO_COM_ESCOLHA_DE_ATIVIDADES",
  "antecedenciaDeCancelamentoEmHoras": 48 }
```

**Dois níveis de autorização, e os dois importam.** O perfil precisa permitir gerenciar evento
(403 se não permitir), e o evento precisa estar ao **alcance** de quem pede — quem recusa a
segunda é o agregado `Evento`, que devolve 400. Sem a segunda, qualquer organizador encerraria o
evento alheio.

O alcance tem dois valores (decisão **E-26**): o organizador alcança **os seus** eventos; quem
tem `ALTERAR_QUALQUER_EVENTO` alcança **todos**, como **plano de contingência** para quando o
organizador não está disponível. Quem age fica registrado — o agregado recebe *quem* opera, e
não o identificador do dono. A RN-18 nomeia os dois: *"somente **administrador ou** organizador
autorizado altera dados operacionais do evento"*.

Rascunho não aparece no catálogo nem responde em `GET /api/eventos/{id}`: devolve **404**, e
não 403. Dizer "existe, mas você não pode ver" já entregaria a informação de que existe.

**O administrador consulta todos, e altera como contingência.** As duas rotas `meus-eventos`
devolvem a ele os eventos de **todos** os organizadores — seção 3: *"pode consultar dados de
todos os eventos"* (E-23). Publicar, editar e encerrar o evento alheio também passam, pela
E-26 — é o plano de contingência para quando o organizador não está disponível.

**São duas permissões distintas, de propósito.** `CONSULTAR_TODOS_OS_EVENTOS` e
`ALTERAR_QUALQUER_EVENTO`: enxergar e poder mexer são coisas diferentes, e mantê-las separadas
permite conceder uma sem a outra sem tocar em código.

> Antes da correção, `GET /api/meus-eventos` devolvia `[]` para o administrador — a
> permissão passava e o filtro por dono esvaziava a lista. E até a **E-26**, ele via os eventos
> e levava 400 ao tentar publicar qualquer um deles.

---

## 4. Programação — RF-05 a RF-09, RF-11

### `GET /api/eventos/{id}/atividades` — público, com filtros (RF-09, RF-11)

Parâmetros opcionais e **combináveis**: `data`, `trilha`, `tipo`, `local`, `categoria`.

```
GET /api/eventos/{id}/atividades?data=2026-10-20&trilha=Engenharia%20de%20Software&tipo=Minicurso
```

Parâmetro ausente não restringe. A combinação é decidida por `FiltroDeProgramacao`, no
domínio — não há `WHERE` equivalente no SQL, justamente para não existirem duas versões da
regra.

**404** se o evento não estiver publicado.

### `POST /api/eventos/{id}/atividades` — RF-05, RF-06, RF-07, RF-13, RF-19

```json
{ "titulo": "Arquitetura hexagonal na prática",
  "tipo": "Minicurso",
  "inicio": "2026-10-20T09:00:00-03:00[America/Sao_Paulo]",
  "fim":    "2026-10-20T11:00:00-03:00[America/Sao_Paulo]",
  "local": "Laboratório 3",
  "trilha": "Engenharia de Software",
  "categoria": "Intermediário",
  "criterioDePresenca": "CHECK_IN_UNICO" }
```

`categoria` é opcional. `criterioDePresenca` é RF-19 — `CHECK_IN_UNICO`, `ENTRADA_E_SAIDA` ou
`VALIDACAO_MANUAL`; ausente assume o primeiro.

**400** quando a atividade conflita com outra no **mesmo local e horário** (RN-07). Atividades
simultâneas em locais diferentes são permitidas — RN-03.

### `PUT /api/eventos/{id}` — RF-04

Mesmo corpo de `POST /api/eventos`. Substitui o conjunto inteiro dos dados do evento.

**204** salvo · **400** dado inválido, ou mudança que a situação não aceita · **403** não é seu

**O que pode mudar depende da situação**, e quem decide é o agregado:

| Situação | Título e descrição | Período, local, modalidade e regras gerais |
|---|---|---|
| `RASCUNHO` | sim | sim |
| `PUBLICADO` | **sim** | **não** |
| `ENCERRADO` | não | não |

> Erro de digitação num título não pode virar definitivo porque o evento foi ao ar. Já mudar a
> data, a modalidade ou a regra de inscrição altera aquilo a que as pessoas inscritas disseram
> sim — e o sistema não desfaz sozinho uma decisão que uma pessoa tomou. É o mesmo princípio de
> reduzir o limite de vagas não cancelar ninguém.
>
> Num evento publicado, a rota aceita o pedido inteiro e aplica **só** o que a situação permite:
> o título é corrigido e a data ignorada, sem erro. Quem quiser saber o que valeu consulta o
> retrato depois.

**Campos de RF-04 no retrato do evento:**

```json
{ "titulo": "…", "descricao": "…", "modalidade": "PRESENCIAL", "local": "Campus Central",
  "politicaDeInscricao": "EVENTO_COM_ESCOLHA_DE_ATIVIDADES",
  "antecedenciaDeCancelamentoEmHoras": 48,
  "prazoDeCancelamento": "2026-10-18T11:00:00Z" }
```

`modalidade`: `PRESENCIAL`, `ONLINE` ou `HIBRIDO`. As duas primeiras exigem `local`; `ONLINE`
não — quem decide é `ModalidadeDoEvento.exigeLocal()`.

`politicaDeInscricao` (RF-13): `SOMENTE_EVENTO` recusa escolher atividade;
`EVENTO_COM_ESCOLHA_DE_ATIVIDADES` deixa opcional; `POR_ATIVIDADE` exige.

`antecedenciaDeCancelamentoEmHoras` (RF-15): quantas horas antes do início o cancelamento vale.
Zero significa "até o início". `prazoDeCancelamento` já vem calculado, para a tela não refazer a
conta — e não errar.

### `GET /api/meus-eventos/{id}/atividades` — RF-06, RF-09

Exige sessão e ser **o organizador do evento**. Aceita os mesmos filtros da rota pública.

**200** as atividades, **inclusive de evento em `RASCUNHO`** · **403** o evento não é seu

> **Por que não é a rota pública "mostrando mais quando há sessão".** Assim a pública chama
> `consultarPublica()`, que só sabe devolver o que está visível: não existe caminho em que ela
> vaze rascunho, nem por engano. Com uma rota só e um `if`, o vazamento seria silencioso — nenhuma
> exceção, só uma resposta diferente. Decisão **E-16**.
>
> Sem esta rota, o desktop listava pela pública e o organizador recebia **404 sobre o próprio
> evento** logo depois de cadastrar a atividade.

### `PUT /api/atividades/{id}/vagas` — RF-13

```json
{ "limiteDeVagas": 30 }
```

**204** definido · **400** limite não positivo · **403** o evento não é seu

`limiteDeVagas` nulo **desliga** o controle, que é o padrão. É `PUT` porque substitui o valor
inteiro: mandar 30 duas vezes deixa 30, não 60. O mesmo campo é aceito, opcional, no corpo de
`POST /api/eventos/{id}/atividades`.

> Reduzir o limite abaixo do que já está confirmado **não** cancela ninguém: as inscrições
> permanecem e o controle apenas não aceita novas. Cancelar sozinho seria o sistema desfazer algo
> que uma pessoa fez.
>
> Sem esta rota e sem o campo no cadastro, RF-13 existia só em Java, e **RF-14 nunca agia**:
> toda atividade nascia ilimitada.

### `POST /api/atividades/{id}/vinculos` — RF-08

```json
{ "pessoaId": "…", "papel": "PALESTRANTE" }
```

Papéis: `PALESTRANTE`, `APRESENTADOR`, `RESPONSAVEL`. A mesma pessoa pode ter papéis
diferentes na mesma atividade; o mesmo papel duas vezes é **400**.

---

## 5. Inscrição e agenda — RF-12 a RF-18

### `POST /api/inscricoes`

```json
{ "eventoId": "…", "atividadeId": "…" }
```

`atividadeId` ausente ou vazio inscreve **só no evento**. Informado, é a "seleção de atividades
de interesse" de RF-16 acontecendo no ato da inscrição — decisão E-02.

**201** `{ "id": "…" }`
**409** já inscrito (RN-05, RN-06)
**400** sem vaga (RF-14) ou conflito de horário na sua agenda (RN-07, decisão E-03)

> A capacidade **não** vem no corpo: ela é configuração da atividade (RF-13). Se viesse daqui,
> duas telas poderiam informar limites diferentes e confirmar números incompatíveis de
> inscritos.

### `GET /api/eventos/{id}/inscricoes` — RF-15

**200** as **suas** inscrições confirmadas neste evento:

```json
[ { "id": "...", "eventoId": "...", "atividadeId": "...", "situacao": "CONFIRMADA" } ]
```

> Existe porque `/agenda` devolve **atividade**, e atividade não carrega `IdInscricao`. Sem esta
> rota, uma tela só conseguiria cancelar a inscrição que ela mesma acabou de criar, e perderia
> essa possibilidade ao recarregar a página.
>
> Só devolve as confirmadas, que são exatamente as canceláveis — oferecer o botão sobre uma
> inscrição já cancelada seria oferecer uma ação que o domínio vai recusar.

### `DELETE /api/inscricoes/{id}` — RF-15

**Sem corpo.**

**204** cancelada, vaga liberada · **400** fora do prazo · **404** não é sua

> **O corpo foi removido, e isso é a correção de um defeito.** Esta rota lia
> `{"prazoLimite": ...}` do pedido, então quem estava sendo verificado é que informava o limite
> da verificação: bastava enviar uma data distante para cancelar inscrição de evento encerrado.
> O prazo agora é derivado do **início do evento**, no caso de uso. Decisão **E-13**.
>
> Um corpo enviado por engano é ignorado, em vez de mudar o resultado.

A linha permanece no banco com situação `CANCELADA` — RN-12 exige rastreabilidade. E a
unicidade de RN-05 vale só para confirmada, então reinscrever-se depois funciona.

### `GET /api/eventos/{id}/agenda` — RF-17

**200** as atividades escolhidas, em ordem cronológica. A agenda é **derivada** das inscrições
confirmadas; não há rota para acrescentar item a ela (decisão E-02).

---

## 6. Frequência — RF-20 a RF-23

### `POST /api/atividades/{id}/token` — RF-20

```json
{ "minutosDeValidade": 30 }
```

**201** `{ "valor": "…", "expiraEm": "…" }` — organizador apenas.

O valor é opaco: 128 bits de `SecureRandom` em Base64 URL-safe. Não deriva de participante,
atividade nem horário (RN-10).

### `POST /api/atividades/{id}/frequencia` — RF-21

```json
{ "valorDoToken": "…", "tipo": "CHECK_IN" }
```

Tipos: `CHECK_IN`, `ENTRADA`, `SAIDA`, `VALIDACAO_MANUAL`.
**204** · **400** token expirado · **403** sem inscrição confirmada na atividade

### `POST /api/atividades/{id}/frequencia/correcao` — RF-22

```json
{ "participanteId": "…", "tipo": "VALIDACAO_MANUAL", "motivo": "Leitor indisponível" }
```

**204** · **403** perfil sem `REGISTRAR_FREQUENCIA`

A marcação anterior **não** é apagada: a correção é linha nova, e o responsável e o motivo
ficam gravados (RN-12).

### `GET /api/atividades/{id}/frequencia` — RF-23

**200** `[{ "participanteId": "…", "situacao": "PRESENTE" }]`

A situação é **calculada** a cada chamada, com o critério da atividade (RF-19). Não existe
coluna "presente" no banco — trocar o critério muda a resposta sem reescrever marcação nenhuma.

Organizador apenas — é a lista da sala.

### `GET /api/atividades/{id}/minha-frequencia` — RF-23

A própria situação de quem pergunta. É o que o site usa para dizer, na tela de presença, se
ainda falta marcar.

```json
{ "situacao": "PARCIAL", "foraDoPrazo": false, "marcacoes": ["ENTRADA"] }
```

| Campo | O que é |
|---|---|
| `situacao` | calculada pelo critério da atividade, como na rota acima |
| `foraDoPrazo` | o relógio **do servidor** já passou do fim da atividade |
| `marcacoes` | os tipos já registrados — é o que permite dizer "falta a saída" numa atividade `ENTRADA_E_SAIDA`, em vez de só "parcial" |

**200** · **401** sem sessão

> **O participante não é parâmetro**, e essa é a garantia: não existe assinatura em que se peça a
> presença de outra pessoa, então não existe verificação para alguém esquecer de fazer. Mesma
> forma de `PUT /api/usuarios/eu`.
>
> **`foraDoPrazo` não é regra.** Nada nele recusa marcação: `POST .../frequencia` continua
> aceitando enquanto houver token válido, e quem fecha a janela é a validade do token. O campo
> existe só para a tela escolher entre "não marcado" e "fora do prazo".
>
> Ele já considerou o fim da atividade **mais 40 minutos** de tolerância. A constante foi
> removida em 14/09 — decisão **E-25** —, porque era global num ponto em que a RN-09 exige
> política por atividade. Hoje o prazo é o fim da atividade, e nada além dele.

---

## 7. Avaliação — RF-24 a RF-28

### `POST /api/atividades/{id}/questionario` — RF-24, RF-25

```json
{ "titulo": "Avaliação do minicurso",
  "instrucoes": "Leva dois minutos.",
  "politicaDeIdentificacao": "ANONIMA",
  "politicaDeEdicao": "SUBSTITUI_ANTERIOR",
  "janelaInicio": "2026-10-20T11:00:00",
  "janelaFim": "2026-10-22T23:59:00",
  "perguntas": [
    { "tipo": "ESCALA", "enunciado": "Como você avalia?", "obrigatoria": true,
      "escalaMinimo": 1, "escalaMaximo": 5 },
    { "tipo": "ESCOLHA_UNICA", "enunciado": "O ritmo foi adequado?", "obrigatoria": true,
      "opcoes": ["Rápido demais", "Adequado", "Lento demais"] },
    { "tipo": "TEXTO", "enunciado": "O que melhorar?", "obrigatoria": false,
      "tamanhoMaximo": 1000 }
  ] }
```

`politicaDeIdentificacao`: `IDENTIFICADA` ou `ANONIMA` (RN-15).
`politicaDeEdicao`: `BLOQUEIA_NOVA_TENTATIVA` ou `SUBSTITUI_ANTERIOR` (RF-27).

### `GET /api/atividades/{id}/questionario`

Público — quem vai responder precisa ver o questionário antes de saber se é elegível.

Cada pergunta traz **duas descrições do formato, com destinatários diferentes**:

```json
{ "enunciado": "Como você avalia?", "obrigatoria": true,
  "formato": "número inteiro de 1 a 5",
  "tipo": "ESCALA", "opcoes": [], "minimo": 1, "maximo": 5, "tamanhoMaximo": null }
```

| Campo | Para quem | O que faz |
|---|---|---|
| `formato` | a pessoa | a frase que orienta o preenchimento (RNF-07) |
| `tipo` | a tela | escolhe o controle: `TEXTO`, `ESCOLHA_UNICA` ou `ESCALA` |
| `opcoes` | a tela | os rótulos da lista; vazio nos outros tipos |
| `minimo`, `maximo` | a tela | os limites do campo numérico; nulos fora da escala |
| `tamanhoMaximo` | a tela | o limite de caracteres; nulo fora do texto |

Os campos que não se aplicam vêm com `null`, e não omitidos: dizer que existem e não se aplicam
é mais honesto do que sumir com eles.

> **Por que o `tipo` precisa vir.** Antes da correção, só `formato` atravessava — e o site,
> sem tipo nem opções, desenhava um campo de texto livre para os três. Quem respondia a uma
> escala de 1 a 5 recebia o mesmo campo de quem escrevia um comentário, e uma escolha única
> obrigava a digitar a opção. RF-25 pede que *"cada tipo é **exibido**, validado e persistido"*:
> as duas últimas estavam cumpridas; a primeira, não.
>
> A alternativa seria a tela deduzir o tipo lendo a frase. Isso reimplementaria em JavaScript a
> decisão que `PerguntaTexto`, `PerguntaEscolhaUnica` e `PerguntaEscala` já tomam — e quem
> responde aqui é `Pergunta.formaDeResposta()`, polimórfico, sem `instanceof` em rota nenhuma.

### `POST /api/atividades/{id}/avaliacoes` — RF-26, RF-27

```json
{ "conteudos": ["5", "Adequado", ""] }
```

As respostas vão **na ordem das perguntas**. Pergunta opcional em branco aceita `""`.

**201** `{ "situacao", "autor", "dataHora" }` · **400** inelegível, com o motivo (RN-13)

> `autor` é `autorApresentavel()` — a política aplicada. Em questionário anônimo vem
> `"Anônimo"`. **Nenhuma rota devolve o identificador do autor**, nem quando o questionário é
> identificado: deixar isso a cargo de cada tela exigiria que nenhuma esquecesse.

> **Por que texto, e não pergunta mais resposta.** A rota manda só os conteúdos; quem liga cada
> um à sua pergunta é o caso de uso, usando a leitura que ele mesmo fez. Enquanto a borda montava
> esse par a partir de uma consulta anterior, RF-26 funcionava com o adaptador em memória e
> falhava contra o banco — `Pergunta` compara por identidade, e duas leituras do JDBC produzem
> objetos diferentes. Decisão **E-14**.

### `GET /api/atividades/{id}/consolidacao` e `GET /api/eventos/{id}/consolidacao` — RF-28
Organizador apenas. Resume as submissões válidas por pergunta.

O campo `atividade` traz o título da **atividade**, não o do questionário — o que já foi defeito,
e está em **E-15**.

---

## 8. Relatórios — RF-29, RF-30, RF-31

| Rota | Parâmetros | Requisito |
|---|---|---|
| `GET /api/relatorios/inscritos` | `evento` (obrigatório), `atividade` | RF-29 |
| `GET /api/relatorios/inscritos.csv` | idem | RF-29 + RF-31 |
| `GET /api/relatorios/frequencia` | `atividade` (obrigatório) | RF-30 |
| `GET /api/relatorios/frequencia.csv` | idem | RF-30 + RF-31 |

`GET /api/relatorios/inscritos` devolve linhas **e** totalizações — RF-29 pede "identificação,
situação e **totalizações básicas**":

```json
{ "total": 42,
  "porSituacao": { "PENDENTE": 0, "CONFIRMADA": 40, "CANCELADA": 2 },
  "linhas": [ { "participante": "…", "email": "…", "atividade": "…", "situacao": "CONFIRMADA" } ] }
```

> Situação sem ninguém aparece com **zero**, e não some do mapa: ausência de chave seria lida
> como "não sei", e o que se quer dizer é "nenhuma". E é mapa, não campos fixos, porque
> `SituacaoDaInscricao` pode ganhar um valor — com campos, o valor novo apareceria nas linhas e
> sumiria do total, sem erro nenhum.

As rotas `.csv` chamam o **mesmo** caso de uso das de JSON — nenhum número é calculado duas
vezes, então o arquivo não tem como discordar da tela.

**O `.csv` não leva a linha de total.** Ele é dado, não relatório formatado: um total no meio
quebraria quem abrisse o arquivo numa tabela dinâmica, e RF-31 pede um arquivo **portátil**. Há
um teste afirmando isso, para que a intenção não se perca.

**O CSV sai com três cuidados que decidem se ele abre do outro lado:**

- **BOM de UTF-8** no início — sem ele o Excel em português abre "Avaliação" como "AvaliaÃ§Ã£o";
- **`;` como separador** — na configuração regional brasileira, vírgula é separador decimal, e
  com ela o arquivo abriria com tudo numa coluna só;
- **aspas e escape** conforme RFC 4180 — um título com `;` deslocaria todas as colunas
  seguintes, silenciosamente.

`Content-Type: text/csv; charset=utf-8` e `Content-Disposition: attachment`.

---

## 9. Um roteiro completo, em ordem

Serve como teste de fumaça depois de subir o ambiente. Cada passo depende do anterior.

```bash
BASE=http://localhost:7070
COOKIE=/tmp/sessao.txt

# 1. RF-01 - o participante se cadastra sozinho; o organizador, nao
curl -s -X POST $BASE/api/usuarios -H 'Content-Type: application/json' \
  -d '{"nome":"Ana Souza","email":"ana@ueg.br","senha":"segredo"}'

# 1b. criar organizador exige a sessao da administradora que o banco ja semeia
curl -s -c $COOKIE -X POST $BASE/api/sessao -H 'Content-Type: application/json' \
  -d '{"email":"marina.alves@ueg.br","senha":"marina2026"}'
curl -s -b $COOKIE -X POST $BASE/api/usuarios -H 'Content-Type: application/json' \
  -d '{"nome":"Carlos Ferreira","email":"carlos@ueg.br","senha":"segredo","perfil":"ORGANIZADOR"}'

# 2. RF-02 - entrar como organizador (o cookie guarda a sessao)
curl -s -c $COOKIE -X POST $BASE/api/sessao -H 'Content-Type: application/json' \
  -d '{"email":"carlos@ueg.br","senha":"segredo"}'

# 3. RF-04 - criar e publicar o evento
EVENTO=$(curl -s -b $COOKIE -X POST $BASE/api/eventos -H 'Content-Type: application/json' \
  -d '{"inicio":"2026-10-20T08:00:00-03:00[America/Sao_Paulo]","fim":"2026-10-22T18:00:00-03:00[America/Sao_Paulo]"}' \
  | sed 's/.*"id":"\([^"]*\)".*/\1/')
curl -s -b $COOKIE -X POST $BASE/api/eventos/$EVENTO/publicacao

# 4. RF-05 a RF-07 - cadastrar atividade
ATIVIDADE=$(curl -s -b $COOKIE -X POST $BASE/api/eventos/$EVENTO/atividades \
  -H 'Content-Type: application/json' \
  -d '{"titulo":"Arquitetura hexagonal","tipo":"Minicurso","inicio":"2026-10-20T09:00:00-03:00[America/Sao_Paulo]","fim":"2026-10-20T11:00:00-03:00[America/Sao_Paulo]","local":"Lab 3","trilha":"Engenharia","categoria":"Intermediário"}' \
  | sed 's/.*"id":"\([^"]*\)".*/\1/')

# 5. RF-10 - o catalogo publico ja mostra o evento (sem sessao)
curl -s $BASE/api/eventos

# 6. RF-16 - a participante entra e se inscreve na atividade
curl -s -c $COOKIE -X POST $BASE/api/sessao -H 'Content-Type: application/json' \
  -d '{"email":"ana@ueg.br","senha":"segredo"}'
curl -s -b $COOKIE -X POST $BASE/api/inscricoes -H 'Content-Type: application/json' \
  -d "{\"eventoId\":\"$EVENTO\",\"atividadeId\":\"$ATIVIDADE\"}"

# 7. RF-17 - a agenda ja reflete a escolha
curl -s -b $COOKIE $BASE/api/eventos/$EVENTO/agenda

# 8. RN-06 - a segunda tentativa devolve 409
curl -s -o /dev/null -w '%{http_code}\n' -b $COOKIE -X POST $BASE/api/inscricoes \
  -H 'Content-Type: application/json' -d "{\"eventoId\":\"$EVENTO\",\"atividadeId\":\"$ATIVIDADE\"}"

# 9. RF-29 e RF-31 - o organizador exporta o CSV
curl -s -c $COOKIE -X POST $BASE/api/sessao -H 'Content-Type: application/json' \
  -d '{"email":"carlos@ueg.br","senha":"segredo"}'
curl -s -b $COOKIE "$BASE/api/relatorios/inscritos.csv?evento=$EVENTO" -o inscritos.csv
```

---

## 10. O que a API deliberadamente não tem

| Ausência | Motivo |
|---|---|
| Rota para alterar a conta de outra pessoa | `PUT /api/usuarios/eu` é o único caminho: não há verificação a esquecer |
| Rota que devolva senha ou hash | `Usuario` não tem método que devolva senha — a credencial é outro agregado (RNF-05) |
| Rota que devolva o `autorId` de uma submissão | RN-15 seria contornável por qualquer tela |
| `DELETE` de evento, atividade ou marcação | nenhum requisito obrigatório apaga; RN-12 e RN-17 exigem preservar |
| Paginação | RNF-10 fala de 500 participantes e 100 atividades, e a medição sob essa carga ficou abaixo de 0,25 ms por consulta. Paginação sem número que a justifique seria complexidade especulativa |
