# Deploy — Azure for Students

**No ar:** <https://20-220-15-244.sslip.io> · API em `https://20-220-15-244.sslip.io/api/...`

Uma VM roda três containers:

```
Internet ──443/80──> site (Caddy, HTTPS automático)
                      ├── /api/*  ──> api (Java, porta 7070, só rede interna)
                      │                 └──> banco (MariaDB 11, porta 3306, só rede interna)
                      └── resto   ──> páginas do site
```

O desktop e o site falam **só com o Caddy**. O banco nunca fica exposto.

## Onde está

| Item | Valor |
|---|---|
| Assinatura | **Azure for Students** (crédito de US$ 100, sem cartão) |
| Grupo de recursos / VM | `eventos` / `eventos` |
| Região | Canada Central (a política da assinatura só libera brazilsouth, canadacentral, francecentral, southafricanorth e spaincentral) |
| Tamanho | `Standard_B2pts_v2`: ARM, 2 vCPU, 1 GB + 2 GB de swap, ~US$ 13/mês com disco e IP |
| Sistema | Ubuntu 24.04 ARM64, usuário `azureuser` |
| IP público | `20.220.15.244` (estático) |
| Pasta do projeto na VM | `~/projeto` (senhas em `~/projeto/deploy/.env`, geradas na VM) |

Acesso SSH, a partir do PC que tem a chave:
```powershell
ssh -i $env:USERPROFILE\.ssh\oracle_eventos azureuser@20.220.15.244
```

## Usar no desktop
```powershell
$env:API_BASE = "https://20-220-15-244.sslip.io"
mvn -pl desktop exec:java
```

## Atualizar o servidor depois de um merge na `main`
A organização bloqueia *deploy keys*, então a VM não clona do GitHub. O código vai do PC por SSH. No PC, na raiz do projeto, com a `main` atualizada:
```bash
git archive --format=tar HEAD | ssh -i ~/.ssh/oracle_eventos azureuser@20.220.15.244 "tar -x -C ~/projeto"
ssh -i ~/.ssh/oracle_eventos azureuser@20.220.15.244 "cd ~/projeto/deploy && sudo docker compose up -d --build"
```
O `.env` da VM não é tocado: ele não está no Git.

## Dia a dia (dentro de `~/projeto/deploy` na VM)

| Tarefa | Comando |
|---|---|
| Logs da API | `sudo docker compose logs -f api` |
| Parar tudo (os dados **ficam**) | `sudo docker compose down` |
| Zerar o banco e recarregar a demonstração ⚠️ **apaga todos os dados** | `sudo docker compose down -v && sudo docker compose up -d` |
| Backup do banco | `sudo docker compose exec banco sh -c 'mariadb-dump -uroot -p"$MARIADB_ROOT_PASSWORD" plataforma_eventos' > backup.sql` |

**Economizar crédito:** no portal, use **Parar** na VM. "Desligar" pelo sistema continua cobrando. O IP é estático e não muda.

**Observações**
- Mudanças em `schema.sql` **não** são reaplicadas automaticamente. Os scripts só rodam com o volume do banco vazio.
- A memória é limitada no `docker-compose.yml` (buffer do InnoDB em 64 MB e `-Xmx256m` na API) porque a VM tem 1 GB. Para mais folga, redimensione para `Standard_B2pls_v2` (4 GB, ~US$ 27/mês) e retire esses limites.
- Testar localmente: `cp .env.exemplo .env` (deixe `DOMINIO=:80`) e `docker compose up -d --build`, depois abra <http://localhost>.
