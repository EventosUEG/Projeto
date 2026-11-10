# 013 — Roteiro: baixar o projeto e usar o app desktop

Para **Augusto, Israell e Rebeca**. São uns 15 minutos na primeira vez e 1 comando depois.

O desktop **não precisa de banco nem de API na sua máquina**: ele conversa com o servidor que já
está no ar em **https://20-220-15-244.sslip.io**. Para entender como esse servidor foi montado,
veja o documento `014 - Como Publicamos o Site On-line.md`.

---

## 1. Instalar as ferramentas (uma vez só)

Você precisa de **Git**, **JDK 21 ou mais novo** e **Maven 3.9+**. Primeiro, confira o que já
tem. No PowerShell:

```powershell
git --version
java -version      # precisa mostrar 21 ou mais
mvn -version
```

Instale **só o que faltar** (feche e abra o PowerShell depois de instalar):

```powershell
winget install -e --id Git.Git
winget install -e --id EclipseAdoptium.Temurin.21.JDK
winget install -e --id Apache.Maven
```

> Se o `winget install Apache.Maven` não encontrar o pacote, baixe o zip em
> <https://maven.apache.org/download.cgi>, extraia (ex.: `C:\maven`) e adicione `C:\maven\bin`
> ao **Path** em *Variáveis de ambiente*.

## 2. Ter acesso ao repositório

O repositório é **privado**: <https://github.com/EventosUEG/Projeto>. Todos os quatro já são
membros da organização `EventosUEG`. Se a página der 404, aceite o convite em
<https://github.com/orgs/EventosUEG/invitation> ou avise o Igor.

## 3. Baixar o projeto

Escolha uma pasta **fora** de `projetoAlvoEquipe` (não clone por cima da árvore de entrega):

```powershell
cd "D:\UEG\01 - SI\2P\POOII"
git clone https://github.com/EventosUEG/Projeto.git Projeto
cd Projeto
```

Na primeira vez o Git abre o navegador para você entrar no GitHub. Isso é normal.

## 4. Abrir o desktop apontando para o servidor on-line

Dentro da pasta `Projeto`:

```powershell
mvn -q -pl desktop -am compile exec:java "-Dapi.base=https://20-220-15-244.sslip.io"
```

A primeira execução baixa as dependências e leva 1 a 2 minutos. Depois abre a **janela do
organizador**.

> Sem o `-Dapi.base=...`, o desktop procura uma API em `http://localhost:7070`. Isso só serve se
> você estiver rodando a API na sua máquina (README, seção 5).
>
> Outra forma de apontar para o servidor: `$env:API_BASE = "https://20-220-15-244.sslip.io"`
> no PowerShell antes do `mvn`, válida até fechar o terminal.

## 5. Entrar

Use os usuários de demonstração que já estão no banco on-line:

| Perfil | E-mail | Senha |
|---|---|---|
| Organizador | `carlos.ferreira@ueg.br` | `carlos2026` |
| Administradora | `marina.alves@ueg.br` | `marina2026` |
| Participante | `ana.souza@ueg.br` | `ana2026` |

O desktop é a interface de **organizador/administrador**. Participante usa o site:
<https://20-220-15-244.sslip.io>.

> ⚠️ O banco on-line é **compartilhado pela equipe**. O que você cadastrar ou apagar, os outros
> veem. Para testar sem medo, rode tudo localmente (README, seções 3 a 6).

## 6. No dia a dia

Antes de abrir, atualize o código:

```powershell
cd "D:\UEG\01 - SI\2P\POOII\Projeto"
git switch main
git pull --ff-only
mvn -q -pl desktop -am compile exec:java "-Dapi.base=https://20-220-15-244.sslip.io"
```

Para contribuir com código, siga o seu guia `005 - Comandos GitHub - <seu nome>.md`: branch
própria, `git add -p`, PR para `main`.

---

## Problemas comuns

| Sintoma | Causa provável | O que fazer |
|---|---|---|
| `'mvn' não é reconhecido` | Maven fora do Path | Feche e reabra o terminal. Se continuar, refaça o passo 1. |
| `release version 21 not supported` | Maven usando um JDK antigo | `mvn -version` mostra o Java em uso. Ajuste `JAVA_HOME` para o JDK 21. |
| `Repository not found` no clone | Sem acesso ao repositório privado | Confira o passo 2 e se o GitHub logado é o seu. |
| A janela abre, mas o login diz que a API não respondeu | Faltou o `-Dapi.base`, ou o servidor está parado | Confira o comando. Abra <https://20-220-15-244.sslip.io/api/eventos> no navegador: se não carregar, avise o Igor. |
| Login recusado com a senha certa | Alguém alterou ou zerou o banco on-line | Avise no grupo. Dá para recarregar os dados de demonstração (ver o 014). |
| Erro de certificado / `PKIX path building failed` | JDK muito antigo ou modificado | Use o Temurin 21 do passo 1. |
