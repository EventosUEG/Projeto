# Deploy na Oracle Cloud (Always Free)

Uma VM grátis roda três containers:

```
Internet ──443/80──> site (Caddy, HTTPS)
                      ├── /api/*  ──> api (Java, porta 7070, só rede interna)
                      │                 └──> banco (MariaDB 11, porta 3306, só rede interna)
                      └── resto   ──> páginas do site
```

O desktop e o site falam **só com o Caddy**. O banco nunca fica exposto.

---

## 1. Criar a conta
1. Acesse <https://signup.oracle.com>. Escolha a região **Brazil East (São Paulo)**, que não pode ser mudada depois.
2. O cartão serve só para verificação. Sem fazer upgrade, nada é cobrado.

## 2. Criar a VM
Menu **Compute → Instances → Create instance**:
- **Image:** Canonical Ubuntu 24.04
- **Shape:** *Change shape* → **Ampere** → `VM.Standard.A1.Flex`, 2 OCPU e 12 GB (dentro do grátis)
  - Se aparecer *"Out of capacity"*, tente outro *Availability Domain* ou tente mais tarde.
- **Networking:** deixe criar a VCN nova, com **"Assign a public IPv4 address"** marcado.
- **SSH keys:** *Generate a key pair* e **baixe a chave privada** (`.key`).

Anote o **IP público** da instância.

## 3. Abrir as portas 80 e 443
**No painel:** Instância → *Subnet* → *Security List* (Default) → **Add Ingress Rules**:

| Source CIDR | Protocol | Destination port |
|---|---|---|
| `0.0.0.0/0` | TCP | `80` |
| `0.0.0.0/0` | TCP | `443` |

**Na VM:** o Ubuntu da Oracle também tem firewall próprio. Isso é feito no passo 4.

## 4. Preparar a VM
No PowerShell do seu PC:
```powershell
ssh -i C:\caminho\da\chave.key ubuntu@IP_DA_VM
```
Já dentro da VM:
```bash
# firewall interno da imagem Oracle
sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 80 -j ACCEPT
sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 443 -j ACCEPT
sudo netfilter-persistent save

# Docker
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker ubuntu
exit   # saia e entre de novo pelo ssh para o grupo docker valer
```

## 5. Subir o projeto
```bash
git clone URL_DO_REPOSITORIO_DA_EQUIPE projeto
cd projeto/deploy
cp .env.exemplo .env
nano .env
```
No `.env`:
- `DOMINIO`: o IP com **hifens** + `.sslip.io`. Exemplo: o IP `129.146.10.20` vira `129-146-10-20.sslip.io`. Isso dá um endereço com HTTPS de graça, sem comprar domínio.
- `BANCO_SENHA` e `BANCO_SENHA_ROOT`: senhas fortes.

```bash
docker compose up -d --build
docker compose logs -f        # Ctrl+C para sair
```
O primeiro build leva alguns minutos, por causa do download das dependências Maven. Na primeira subida o banco roda `schema.sql` e `dados-demonstracao.sql` sozinho.

Para testar, abra `https://129-146-10-20.sslip.io` no navegador. Para ver a API: `.../api/eventos`.

## 6. Usar no desktop
Em qualquer PC da equipe:
```powershell
$env:API_BASE = "https://129-146-10-20.sslip.io"
mvn -pl desktop exec:java
```

---

## Dia a dia

| Tarefa | Comando (dentro de `deploy/` na VM) |
|---|---|
| Atualizar após `git pull` | `git pull && docker compose up -d --build` |
| Ver logs da API | `docker compose logs -f api` |
| Parar tudo | `docker compose down` (os dados **ficam**) |
| Zerar o banco e recarregar a demonstração | `docker compose down -v && docker compose up -d` ⚠️ **apaga todos os dados** |
| Backup do banco | `docker compose exec banco sh -c 'mariadb-dump -uroot -p"$MARIADB_ROOT_PASSWORD" plataforma_eventos' > backup.sql` |

**Ver o banco pelo DBeaver ou HeidiSQL:** a porta 3306 não é publicada de propósito. Para isso, adicione temporariamente `ports: ["127.0.0.1:3306:3306"]` ao serviço `banco` e use túnel SSH:
`ssh -i chave.key -L 3306:localhost:3306 ubuntu@IP_DA_VM`.

**Observações**
- Mudanças em `schema.sql` **não** são reaplicadas automaticamente. Os scripts só rodam com o volume vazio. Para aplicar, rode o SQL à mão ou zere o banco.
- O `.env` está no `.gitignore`. Nunca suba as senhas para o repositório.
- A Oracle pode recuperar VMs Always Free que ficam ociosas por 7 dias (CPU muito baixa). Se a conta for convertida para *Pay As You Go*, isso não acontece, e o que está no limite grátis continua sem custo.
