# Plataforma de Gestão de Eventos

Sistema para organizar eventos acadêmicos: criar o evento e a programação, receber inscrições,
registrar frequência por QR Code, aplicar avaliações e emitir relatórios.

Trabalho da disciplina **Programação Orientada a Objetos II** — UEG, 2º período de Sistemas de
Informação.

---

## Equipe

| Integrante | Domínio | Também responsável por |
|---|---|---|
| **Augusto** | usuário, credencial e evento | persistência-base, API, relatórios e CSV |
| **Israell** | programação e atividades | site público — lado do participante, diagrama arquitetural |
| **Rebeca** | inscrição e frequência | adaptadores de persistência, QR Code |
| **Igor** | avaliação | **as duas interfaces de administração** — desktop e a aba Gestão do site —, README, matriz de rastreabilidade |

---

## Pré-requisitos

| Ferramenta | Versão | Como conferir |
|---|---|---|
| JDK | 21 ou superior | `java -version` |
| Maven | 3.9+ | `mvn -version` |
| MariaDB | 12.x | `mysql --version` |
| Node *(opcional)* | 18+ | `node --version` |

> O projeto **compila para Java 21** (`maven.compiler.release`), então JDK mais novo funciona.
> Não há dependência nativa: tudo o que não vem no JDK é baixado pelo Maven.
>
> **O Node é opcional e não baixa nada.** Ele roda os 22 testes de comportamento de `gestao.js`, escritos com `node:test`, que vem embutido — não existe `npm install` neste projeto (decisões **D-04** e **E-27**). Sem Node, esses testes são **pulados** com mensagem explícita, como os de MariaDB.

---

## Como executar, do zero

### 1. Criar o usuário do banco e os bancos

```bash
mysql -u root -p < banco/usuario-de-aplicacao.sql
```

Cria o usuário `eventos` (senha `eventos`) e os bancos `plataforma_eventos` e
`plataforma_eventos_teste`.

> **Por que não usar `root`.** Além da razão óbvia — aplicação não deve conectar como
> superusuário —, há uma concreta: em instalação padrão no Windows, o `root` do MariaDB
> costuma aceitar só conexão local pelo socket. O driver JDBC conecta por TCP, e a negociação
> termina em `GSS-API authentication exception`. O login funciona no cliente `mysql` e falha na
> aplicação, o que é um jeito especialmente confuso de quebrar.
>
> A senha está versionada de propósito, para que qualquer integrante suba o ambiente seguindo
> só este arquivo. Ela protege um banco local com dados inventados. Em implantação real,
> troque-a e mantenha-a fora do repositório.

### 2. Criar o esquema e carregar os dados de demonstração

```bash
mysql -u eventos -peventos < banco/schema.sql
mysql -u eventos -peventos plataforma_eventos < banco/dados-demonstracao.sql
```

O `schema.sql` é reexecutável: rodá-lo de novo recria tudo do zero, sem erro.

### 3. Rodar os testes

```bash
mvn verify
```

**609 testes**, distribuídos assim:

| Módulo | Testes | O que provam |
|---|---|---|
| `dominio` | 286 | as regras de negócio, isoladas |
| `aplicacao` | 134 | portas, casos de uso e o percurso completo em memória |
| `infraestrutura` | 98 | os adaptadores JDBC **contra MariaDB de verdade** |
| `api` | 64 | os endpoints, por HTTP real — e a cadeia inteira até o MariaDB |
| `desktop` | 6 | a cadeia de dependências (E-09) |
| `site` | 21 | empacotamento, gestão no site e ausência do domínio no classpath |

> As seis linhas somam o total acima, e a etapa 9 do `scripts/verificar.ps1` confere isso a cada
> build. Uma versão anterior desta tabela somava 570 e anunciava 571 — número editado à mão.

> Se o MariaDB não estiver no ar, os 85 testes que dependem dele são **pulados** com mensagem
> explícita, em vez de falharem — para que `mvn verify` continue sendo um sinal útil na máquina
> de quem acabou de clonar.

### 4. Subir a API

```bash
mvn -q -pl api -am exec:java
```

Ou, depois de `mvn package`:

```bash
java -cp "api/target/classes;aplicacao/target/classes;dominio/target/classes;infraestrutura/target/classes;$(cat api/target/classpath.txt)" br.ueg.eventos.api.Servidor
```

A API sobe em `http://localhost:7070`. Configurável por `API_PORTA`.

> A classe principal está fixada no `api/pom.xml`, e o pom raiz desliga o `exec:java` para que
> `-am` não tente executar o agregador. Ver decisão **E-11**.

Conferência rápida:

```bash
curl http://localhost:7070/api/eventos
```

### 5. Abrir o site

O site é HTML, CSS e JavaScript puros. Basta servi-lo:

```bash
cd site/src/main/resources/static
python -m http.server 8080
```

E abrir <http://localhost:8080>.

> Abrir o `index.html` direto do disco **não** funciona: o navegador trata `file://` como
> origem nula e recusa o cookie de sessão. Precisa ser servido por HTTP.

### 6. Abrir o desktop

```bash
mvn -q -pl desktop -am exec:java
```

Entre com `carlos.ferreira@ueg.br`. A senha dos dados de demonstração está na seção seguinte.

---

## Usuários de demonstração

Carregados por `banco/dados-demonstracao.sql`.

| E-mail | Perfil | O que ele demonstra |
|---|---|---|
| `marina.alves@ueg.br` | Administrador | permissões mais amplas |
| `carlos.ferreira@ueg.br` | Organizador | cria evento, publica, gera QR Code, corrige frequência |
| `ana.souza@ueg.br` | Participante | inscrita em duas atividades, responde avaliação |
| `bruno.lima@ueg.br` | Participante | inscrito num minicurso concorrente |
| `helena.prado@ueg.br` | Participante | tem inscrição cancelada e avaliação substituída |

A senha de cada um é o primeiro nome seguido de `2026`: `marina2026`, `carlos2026`,
`ana2026`, `bruno2026`, `helena2026`.

> **O banco guarda o hash, nunca o texto.** Os valores do `dados-demonstracao.sql` foram
> gerados pelo algoritmo real — PBKDF2-HMAC-SHA256, 210 mil iterações, sal próprio por senha
> (decisão E-08) — e conferidos programaticamente, então o login funciona de ponta a ponta.
> RNF-05 continua cumprido: o que está versionado é o hash, nunca a senha.
>
> Uma primeira versão deste arquivo trazia hashes inventados: formato certo, sem corresponder
> a senha nenhuma. Ficava bonito e não servia — nenhum login funcionava, e a demonstração
> parava na tela de entrada.
>
> As senhas acima protegem dados inventados num banco local. Em implantação real, nada disso
> vai para o repositório.

Se preferir criar a própria conta, o cadastro de **participante** está aberto (RF-01 / RF-12):

```bash
curl -X POST http://localhost:7070/api/usuarios -H 'Content-Type: application/json' \
  -d '{"nome":"Ana Demo","email":"ana.demo@ueg.br","senha":"segredo"}'
```

Criar **organizador** ou **administrador** exige sessão com `GERENCIAR_USUARIOS` — é
responsabilidade do administrador (seção 3 do protocolo), e entrar como a Marina é o caminho:

```bash
curl -c /tmp/sessao.txt -X POST http://localhost:7070/api/sessao \
  -H 'Content-Type: application/json' \
  -d '{"email":"marina.alves@ueg.br","senha":"marina2026"}'
curl -b /tmp/sessao.txt -X POST http://localhost:7070/api/usuarios \
  -H 'Content-Type: application/json' \
  -d '{"nome":"Carlos Demo","email":"carlos.demo@ueg.br","senha":"segredo","perfil":"ORGANIZADOR"}'
```

> Sem a permissão — com sessão ou sem — o pedido volta **403**, dizendo qual operação
> faltou. Antes da correção ele voltava 201, e qualquer visitante virava administrador.

---

## O que cada interface cobre

As duas tocam os **quatro** subdomínios da equipe — é decisão **E-12**, e
`CoberturaDosSubdominiosTest` (um em `site`, outro em `desktop`) falha se alguma deixar de
chamar a API do seu subdomínio.

**As duas também administram.** Desde a decisão **E-21**, o site tem as quatro abas de gestão, e
elas chamam **as mesmas rotas** que o desktop já usava — nenhum endpoint foi criado para isso. A
divisão não é "site × desktop": é **quem participa × quem administra**, e as duas interfaces
atendem os dois.

| Área | Quem participa | Quem administra |
|---|---|---|
| usuário e evento (Augusto) | catálogo, entrar, criar conta, **Meus dados** | criar, editar, publicar, encerrar, relatórios e CSV |
| programação (Israell) | atividades do evento com filtros combináveis | cadastrar atividade, vincular pessoas, vagas, critério de presença |
| inscrição e frequência (Rebeca) | inscrever, cancelar, agenda, marcar presença | gerar QR Code, correção manual, lista da sala |
| avaliação (Igor) | responder o questionário | montar o questionário, consolidar |

| | Site | Desktop |
|---|---|---|
| participar | sim | — |
| administrar | sim (aba **Gestão**) | sim |

A aba Gestão aparece por `permissoes.GERENCIAR_EVENTO`, que vem da sessão — não por uma lista de
perfis escrita em JavaScript, que seria uma segunda cópia de `Usuario.podeExecutar`.

Nenhum dos dois decide regra: os dois perguntam à mesma API.

> **Por que manter o desktop, se o site faz tudo.** Porque é ele que torna RNF-02 e RN-19
> demonstráveis: um cliente só não prova compartilhamento. O §8.1.3 do PDF também o lista como
> adaptador de entrada esperado. Ver **E-21** para o que essa duplicação custa e o que ela ganha.

---

## Estrutura

```
dominio/           Java puro. Regras de negócio. Não depende de ninguém.
aplicacao/         Portas (o que o domínio precisa) e casos de uso (orquestração).
infraestrutura/    Adaptadores de saída: JDBC e criptografia.
api/               Javalin + sessão. Monta o grafo e expõe 35 endpoints.
desktop/           Swing. Cliente HTTP da API.
site/              HTML, CSS e JS. Cliente HTTP da mesma API.
banco/             schema.sql, dados de demonstração e carga volumétrica.
docs/              Decisões, dossiês por integrante e rastreabilidade.
scripts/           verificar.ps1 — a conferência completa da entrega.
```

**A regra que governa tudo:** as setas apontam para dentro. `dominio` não depende de nada, e
o script de verificação falha se isso deixar de ser verdade. Ver
`009 - Diagrama Arquitetural.png`.

---

## Como o time contribui

Esta pasta **não** é um repositório Git. O repositório da equipe está no GitHub, e as trilhas de
comandos de cada integrante estão em `005 - Comandos GitHub - <nome>.md`.

```bash
# fazer uma parte pequena e rodar os testes antes de commitar
mvn verify

# antes de abrir o pull request, a conferência completa
.\scripts\verificar.ps1
```

**Três regras que o `verificar.ps1` garante mecanicamente:**

1. `dominio` não importa `aplicacao`, `infraestrutura`, JDBC nem framework;
2. `aplicacao` não conhece JDBC nem HTTP;
3. `desktop` não alcança o núcleo — ele fala HTTP, como o site.

Se alguma delas quebrar, o script falha antes de a arquitetura silenciosamente deixar de ser o
que a documentação diz que é.

---

## Onde encontrar cada coisa

| Pergunta | Arquivo |
|---|---|
| Qual o estado real do projeto? | `000 - Status do Projeto.md` |
| O que cada integrante entrega? | `001 - Mapa de Entregas por Integrante.md` |
| O que cada classe faz? | `002 - Mapa de Responsabilidades.md` |
| Como as classes se relacionam? | `003 - Diagrama de Classes - UML.png` |
| Como os módulos se relacionam? | `009 - Diagrama Arquitetural.png` |
| O projeto atende ao PDF do professor? | `docs/rastreabilidade.md` liga cada requisito obrigatório ao teste que o prova; `007 - Plano de Acao e Cronograma.md` §1 mapeia a rubrica da seção 10 |
| O que ainda precisa ser corrigido, e por quem? | `000 - Status do Projeto.md` — sobra um item, e é a transferência do repositório Git (Rebeca) |
| Qual o plano até a entrega? | `007` e `008` |
| Quais são os endpoints? | `010 - API - Endpoints.md` |
| Como vamos demonstrar na apresentação? | `012 - Roteiros de Demonstracao.md` — três alternativas |
| Por que a decisão X foi tomada? | `docs/decisoes/README.md` |
| Qual teste prova o requisito Y? | `docs/rastreabilidade.md` |

> **A entrega está na raiz e em `docs/`.** Os oito entregáveis do item 11.1 são os documentos
> numerados — `000` a `005`, `007` a `010` e `012` — mais `docs/`. A numeração tem buracos
> porque ela veio do material de estudo da equipe, e nem todo número daquele material virou
> entregável. Qualquer arquivo fora dessa lista é apoio, e não conta como entrega.

---

## Escopo

As entregas sustentam **apenas os requisitos obrigatórios** — decisão de equipe **E-28**, em
`docs/decisoes/README.md`.

**Fora de escopo, por decisão:** RF-32 a RF-35 (desejáveis), RF-36 (opcional), RN-16 e CA-08
(certificado).
