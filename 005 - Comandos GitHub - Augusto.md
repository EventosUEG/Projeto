# 005 — Comandos GitHub: trilha do Augusto

Guia atual para manter as entregas de **usuário, identidade, autorização, evento e
relatórios** no projeto integrado.

## Estado atual — 19/09/2026

A organização `EventosUEG` existe, mas o repositório `EventosUEG/Projeto` ainda não está
disponível. O comando abaixo é a trava de segurança:

```powershell
gh repo view EventosUEG/Projeto --json nameWithOwner,defaultBranchRef,url
```

Enquanto ele falhar, não execute `git clone`, `git pull`, `git push` nem `gh pr create` para
esse destino. A árvore `D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe` não possui `.git` e não
deve receber `git init`. A transferência do histórico está descrita no roteiro da Rebeca.

Depois da transferência, o remoto canônico será:

```text
https://github.com/EventosUEG/Projeto.git
```

## Escopo atual do Augusto

| Camada | Arquivos e responsabilidades |
|---|---|
| Domínio | `dominio/.../comum/`, `usuario/` e `evento/` |
| Aplicação | cadastro, autenticação, atualização do participante, evento, relatórios, CSV e sessão |
| Portas | usuário, credencial, evento, senha e token de sessão |
| Infraestrutura | `UsuarioJdbc`, `CredencialJdbc`, `EventoJdbc` e `Pbkdf2ServicoDeSenha` |
| API | `RotasDeIdentidade`, `RotasDeEvento` e `RotasDeRelatorio` |
| Documentação | mapa 004 do Augusto e `docs/integrantes/augusto/` |

Mudanças em `comum`, POMs, banco ou contratos compartilhados exigem revisão dos integrantes
afetados. Augusto não assume regras de vagas, agenda, presença ou avaliação.

## Incrementos históricos já integrados

Os sete incrementos do roteiro anterior já estão no código. Eles permanecem registrados aqui
como evolução, não como branches que devam ser recriadas:

1. reactor Maven e identificadores compartilhados;
2. nome e e-mail como objetos de valor;
3. hierarquia selada de usuário;
4. matriz de permissão por perfil;
5. período do evento com fuso;
6. ciclo de vida do evento;
7. dossiê individual.

Depois dessa fase foram acrescentados credencial separada, apresentação e regras gerais do
evento, casos de uso, JDBC, rotas e relatórios. Esses artefatos também pertencem à trilha atual.

## Preparar uma cópia Git depois da transferência

Em uma pasta diferente da árvore de entrega:

```powershell
cd "D:\UEG\01 - SI\2P\POOII"
git clone https://github.com/EventosUEG/Projeto.git Projeto
cd Projeto
git remote get-url origin
git switch main
git pull --ff-only
```

O remoto deve imprimir `https://github.com/EventosUEG/Projeto.git`. Confira a identidade que
será usada nos commits, sem reescrever histórico publicado:

```powershell
git config user.name
git config user.email
```

## Criar uma alteração atual

Use uma branch por assunto. O exemplo abaixo é apenas um nome válido para uma correção na área:

```powershell
git switch main
git pull --ff-only
git switch -c augusto/corrige-identidade-evento
```

Antes de selecionar arquivos, examine a alteração:

```powershell
git status --short
git diff --check
git diff
```

Selecione apenas o que pertence ao assunto. `git add -p` evita incluir mudanças de colegas:

```powershell
git add -p
git status --short
git diff --cached
```

## Verificação focal atual

```powershell
mvn -pl dominio "-Dtest=br.ueg.eventos.dominio.usuario.*Test,br.ueg.eventos.dominio.evento.*Test" test
```

Resultado atual esperado: `Tests run: 86, Failures: 0, Errors: 0, Skipped: 0`.

Como as entregas atravessam aplicação, JDBC e API, a validação focal não substitui o reactor:

```powershell
mvn verify
```

Resultado atual esperado: **BUILD SUCCESS, 609 testes, 0 falhas e 0 erros**.

Quando houver MariaDB configurado, execute também:

```powershell
.\scripts\verificar.ps1
```

Sem banco disponível, use `-PularBanco` e registre essa limitação no PR.

## Commit, envio e pull request

```powershell
git commit -m "Corrige fluxo de identidade e evento"
git push -u origin augusto/corrige-identidade-evento
gh pr create --repo EventosUEG/Projeto --fill --base main
```

O PR deve indicar os RFs afetados, testes executados, decisões alteradas e revisores das
fronteiras tocadas. Não abra PR enquanto a verificação completa estiver vermelha.

## Conferir autoria

```powershell
git log --author="Augusto" --oneline
git shortlog -sn --all
gh api repos/EventosUEG/Projeto/contributors --jq '.[] | "\(.login): \(.contributions)"'
```

Se o e-mail estiver incorreto, ajuste os próximos commits e associe o endereço antigo à conta
do GitHub. Não reescreva commits publicados apenas para alterar a contagem de contribuição.
