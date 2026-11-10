# 005 — Comandos GitHub: trilha do Israell

Guia atual para manter as entregas de **atividade, programação, agenda e experiência pública
do participante** no projeto integrado.

## Estado atual — 19/09/2026

A organização `EventosUEG` existe, mas o repositório `EventosUEG/Projeto` ainda não está
disponível. Confirme a situação antes de qualquer operação:

```powershell
gh repo view EventosUEG/Projeto --json nameWithOwner,defaultBranchRef,url
```

Enquanto o comando falhar, não execute `git clone`, `git pull`, `git push` nem `gh pr create`
para esse destino. A árvore `D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe` não possui `.git` e
não deve receber `git init`. A transferência do histórico está descrita no roteiro da Rebeca.

Depois da transferência, o remoto canônico será:

```text
https://github.com/EventosUEG/Projeto.git
```

## Escopo atual do Israell

| Camada | Arquivos e responsabilidades |
|---|---|
| Domínio | `dominio/.../programacao/` |
| Aplicação | `GerenciarProgramacao` e `AtividadeRepository` |
| Infraestrutura | `AtividadeJdbc` |
| API | rotas públicas e de gestão de atividades montadas por `RotasDeEvento` |
| Cliente | `site/src/main/resources/static/app.js`, lado de quem participa |
| Documentação | mapa 004 do Israell e `docs/integrantes/israell/` |

`AtividadeAvaliavel` é uma fronteira consumida por Igor. `ControleDeVagas` e
`CriterioDePresenca` são contratos de Rebeca usados como configuração da atividade. Mudanças
nessas fronteiras exigem revisão dos respectivos donos.

## Incrementos históricos já integrados

Os seis incrementos do roteiro anterior já estão no código e não devem ser recriados como
branches:

1. objetos de valor da atividade;
2. atividade, vínculos e conflito de local;
3. política de conflito e programação com filtros;
4. agenda pessoal;
5. contrato `AtividadeAvaliavel`;
6. dossiê individual.

Depois deles foram integrados o caso de uso, a porta, o adaptador JDBC, as rotas e o site
público. A trilha atual cobre todas essas camadas.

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

O remoto deve imprimir `https://github.com/EventosUEG/Projeto.git`. Confira a identidade usada
nos próximos commits:

```powershell
git config user.name
git config user.email
```

## Criar uma alteração atual

```powershell
git switch main
git pull --ff-only
git switch -c israell/corrige-programacao-agenda
```

Revise e selecione somente os arquivos do assunto:

```powershell
git status --short
git diff --check
git diff
git add -p
git diff --cached
```

Evite `git add .` quando a cópia contiver alterações de outro integrante.

## Verificação focal atual

```powershell
mvn -pl dominio "-Dtest=br.ueg.eventos.dominio.programacao.*Test" test
```

Resultado atual esperado: `Tests run: 39, Failures: 0, Errors: 0, Skipped: 0`.

Como programação atravessa aplicação, JDBC, API e site, execute também:

```powershell
mvn verify
```

Resultado atual esperado: **BUILD SUCCESS, 609 testes, 0 falhas e 0 erros**.

Com MariaDB disponível:

```powershell
.\scripts\verificar.ps1
```

Sem banco disponível, use `-PularBanco` e informe isso no PR.

## Commit, envio e pull request

```powershell
git commit -m "Corrige programacao e agenda do participante"
git push -u origin israell/corrige-programacao-agenda
gh pr create --repo EventosUEG/Projeto --fill --base main
```

O PR deve informar os RFs afetados e pedir revisão de Rebeca quando tocar vagas ou presença,
e de Igor quando alterar `AtividadeAvaliavel`.

## Conferir autoria

```powershell
git log --author="Israell" --oneline
git shortlog -sn --all
gh api repos/EventosUEG/Projeto/contributors --jq '.[] | "\(.login): \(.contributions)"'
```

Se o e-mail estiver incorreto, ajuste os próximos commits e associe o endereço antigo à conta
do GitHub. Não reescreva o histórico publicado apenas para mudar a contagem de contribuição.
