# 014 — Como publicamos o site on-line

Registro do que foi feito em **10/11/2026** para colocar a plataforma na internet, e por quê.
O passo a passo operacional (atualizar, ver logs, backup) fica em `deploy/README.md`.

**Endereço:** <https://20-220-15-244.sslip.io>. O site fica na raiz e a API em `/api/...`.

---

## 1. O que precisava ir para o ar

| Parte | Vai para o servidor? | Observação |
|---|---|---|
| `api` (Java 21 + Javalin) | Sim | Lê a porta e o banco de variáveis de ambiente (`API_PORTA`, `BANCO_*`). |
| `banco` (MariaDB) | Sim | O `schema.sql` usa o tipo nativo **UUID**, que exige **MariaDB 10.7+**. Isso descartou MySQL e Postgres gratuitos. |
| `site` (HTML/JS estático) | Sim | Chama a API por `fetch`. Lê `window.API_BASE`. |
| `desktop` (Swing) | **Não** | Roda na máquina de cada um e fala com a API por HTTP (`ClienteDaApi`, `API_BASE` / `-Dapi.base`). |

Nenhum código do sistema precisou mudar. A arquitetura hexagonal já isolava tudo o que depende
de ambiente.

## 2. A escolha da hospedagem

| Opção avaliada | Resultado |
|---|---|
| Túnel (Cloudflare) a partir de um PC | Grátis, mas só funciona com o PC ligado. Bom para apresentação, ruim para deixar no ar. |
| Render / Koyeb / Railway | A API "dorme", não há MariaDB 10.7+ grátis, ou o plano grátis é só de teste. |
| **Oracle Cloud Always Free** | Era a primeira escolha: VM grátis para sempre. **Travou no cadastro**: para o Brasil, o formulário só oferecia *Customer type: Corporate*, que exige CNPJ. |
| **Azure for Students** ✅ | Escolhida: sem cartão, só o e-mail acadêmico, com US$ 100 de crédito por ano. |

Duas armadilhas do Azure for Students que custaram tempo:

1. **Nenhum tamanho de VM aparecia no portal.** Os provedores `Microsoft.Compute`,
   `Microsoft.Network` e `Microsoft.Storage` não vinham registrados na assinatura. Registramos
   pela Azure CLI (`az provider register`).
2. **A assinatura tem uma política de regiões.** Só aceita `brazilsouth`, `canadacentral`,
   `francecentral`, `southafricanorth` e `spaincentral`. Consultando os tamanhos liberados, o que
   havia era a série ARM `B2p*_v2` em **Canada Central**.

> A conta do Igor também tem uma assinatura "Azure subscription 1" (avaliação com cartão).
> **Nada foi criado nela.** Tudo está na "Azure for Students".

## 3. O que foi criado

| Recurso | Valor |
|---|---|
| Grupo de recursos / VM | `eventos` / `eventos` |
| Região | Canada Central |
| Tamanho | `Standard_B2pts_v2`: ARM, 2 vCPU, 1 GB de RAM |
| Sistema | Ubuntu 24.04 ARM64 |
| Disco | 30 GB SSD padrão, mais **2 GB de swap** criados na VM |
| IP público | `20.220.15.244` (estático) |
| Portas abertas | 22 (SSH, com chave), 80 e 443 |
| Custo estimado | ~US$ 13/mês, contando VM, disco e IP. O crédito de US$ 100 dura ~7 meses. |

## 4. Como a aplicação roda na VM

Três containers Docker, descritos em `deploy/docker-compose.yml`:

```
Internet ──443/80──> site  (Caddy: HTTPS automático + páginas estáticas)
                      ├── /api/*  ──> api   (imagem de deploy/api.Dockerfile, porta 7070 interna)
                      │                 └──> banco (mariadb:11, porta 3306 interna)
                      └── resto   ──> index.html, app.js, gestao.js, estilo.css
```

As decisões e o motivo de cada uma:

- **Site e API no mesmo endereço.** O Caddy entrega as páginas e repassa `/api/*` para a API.
  Com a mesma origem, o cookie de sessão (decisão D-02) funciona sem ajuste de CORS ou SameSite.
  No build da imagem do site, um `sed` insere `window.API_BASE = location.origin` antes do
  `app.js`. O código-fonte do site continua igual.
- **HTTPS sem comprar domínio.** O `sslip.io` transforma `20-220-15-244.sslip.io` no IP
  `20.220.15.244`, e o Caddy obtém sozinho um certificado Let's Encrypt para esse nome.
- **Banco e API invisíveis de fora.** Só o Caddy publica portas. O MariaDB e a API ficam na rede
  interna do Docker.
- **Carga inicial automática.** Na primeira subida, com o volume vazio, o MariaDB executa
  `banco/schema.sql` e depois `banco/dados-demonstracao.sql`.
- **Dados persistentes.** O banco fica num volume Docker e sobrevive a reinícios e atualizações.
- **Cabe em 1 GB.** MariaDB com `innodb-buffer-pool-size=64M` e sem `performance_schema`, API
  com `-Xmx256m`. Em uso, os três containers ficam em torno de 220 MB.
- **Senhas.** O `deploy/.env` foi gerado **na própria VM** com `openssl rand`. Ele não está no
  Git (`.gitignore`) e não passou por nenhum PC.
- **Build da API sem mexer nos `pom.xml`.** O Dockerfile compila com
  `mvn -pl api -am -DskipTests package dependency:copy-dependencies` e roda
  `java -cp "lib/*" br.ueg.eventos.api.Servidor`. Os testes ficam de fora porque precisam de
  MariaDB, mas os `test-jar` ainda são gerados.

Antes de ir para a nuvem, a pilha inteira foi testada localmente com Docker: carga do banco,
`GET /api/eventos`, cadastro, login e sessão através do proxy. Depois foi testada de novo pela
internet: HTTPS, eventos e login do organizador.

## 5. O repositório

- Foi criado **github.com/EventosUEG/Projeto** (privado). O primeiro commit publica a árvore
  `projetoAlvoEquipe` inteira.
- **Isso diverge do plano dos guias 005**, que previam *transferir* o repositório com o histórico
  real. A decisão foi tomada pelo Igor para destravar o deploy. O histórico anterior de autoria
  não está neste repositório.
- A organização **bloqueia deploy keys**, então a VM não clona do GitHub. Para atualizar o
  servidor, o código vai do PC por SSH (`git archive HEAD | ssh ... tar -x`) e depois roda
  `docker compose up -d --build`. Os comandos estão em `deploy/README.md`.
- A chave SSH da VM está no PC do Igor (`~/.ssh/oracle_eventos`). Para outra pessoa operar o
  servidor, a chave pública dela precisa ser adicionada à VM.

## 6. Arquivos envolvidos

| Arquivo | Papel |
|---|---|
| `deploy/docker-compose.yml` | Os três serviços, volumes e limites de memória |
| `deploy/api.Dockerfile` | Compila e roda a API (imagem multi-arquitetura, funciona em ARM) |
| `deploy/site.Dockerfile` + `deploy/Caddyfile` | Site estático + proxy `/api` + HTTPS |
| `deploy/.env.exemplo` | Modelo de `DOMINIO`, `BANCO_SENHA` e `BANCO_SENHA_ROOT` |
| `deploy/README.md` | Operação: atualizar, logs, backup, zerar banco, economizar crédito |
| `.gitignore` | Passou a ignorar `deploy/.env` |

## 7. Limites conhecidos

- **Usuários de demonstração com senhas públicas.** As senhas do README valem no servidor
  on-line. Qualquer pessoa com o link pode entrar como administradora. Serve para apresentação.
  Se o site for divulgado fora da equipe, troque essas senhas.
- **Banco compartilhado.** Todos os testes no servidor mexem nos mesmos dados.
  `docker compose down -v && docker compose up -d` recarrega a demonstração, **apagando tudo**.
- **`schema.sql` não é reaplicado sozinho.** Mudanças no esquema exigem rodar o SQL à mão ou
  zerar o banco.
- **Crédito.** Quando os US$ 100 acabarem, a VM para; não há cobrança. Para economizar, use
  **Parar** no portal quando não houver uso. O IP é estático e não muda.
- **RNF-10.** A VM de 1 GB não foi dimensionada para a carga volumétrica (500 participantes e
  100 atividades). Para medir desempenho, redimensione para `Standard_B2pls_v2` (4 GB).
