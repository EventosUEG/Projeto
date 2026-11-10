# 005 — Comandos GitHub: trilha do Igor

Guia atual para manter as entregas de **avaliação e interfaces administrativas** no projeto
integrado.

## Estado atual — 19/09/2026

A organização `EventosUEG` existe, mas o repositório `EventosUEG/Projeto` ainda não está
disponível. Confirme antes de operar o remoto:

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

## Escopo atual do Igor

| Camada | Arquivos e responsabilidades |
|---|---|
| Domínio | `dominio/.../avaliacao/` |
| Aplicação | `GerenciarAvaliacao` e `AvaliacaoRepository` |
| Infraestrutura | `AvaliacaoJdbc` |
| API | `RotasDeAvaliacao` |
| Desktop | `ClienteDaApi` e `JanelaDoOrganizador`, conforme a decisão E-05 |
| Gestão web | `site/src/main/resources/static/gestao.js`, conforme a decisão E-21 |
| Documentação | mapa 004 do Igor e `docs/integrantes/igor/` |

As interfaces administrativas exibem capacidades dos quatro domínios, mas a propriedade das
regras não muda. Alterações em programação pedem revisão de Israell; inscrição e presença,
revisão de Rebeca; identidade e evento, revisão de Augusto.

## Incrementos históricos já integrados

Os cinco incrementos do roteiro anterior foram concluídos e não devem ser repetidos:

1. migração do subdomínio de avaliação sem tipos duplicados;
2. adaptação a `comum.IdUsuario` e `programacao.AtividadeAvaliavel`;
3. contrato com atividade, inscrição e presença reais;
4. atualização do mapa individual;
5. documentos numerados da equipe.

Depois deles foram adicionados `GerenciarAvaliacao`, `AvaliacaoJdbc`, rotas, reconstituição,
desktop e gestão web. A antiga instrução de copiar fontes de `projetoAlvo` não se aplica ao
projeto atual.

## Preparar uma cópia Git depois da transferência

Em uma pasta diferente da árvore de entrega:

```powershell
cd "D:\UEG\01 - SI\2P\POOII"
git clone https://github.com/EventosUEG/Projeto.git Projeto
cd Projeto
git remote get-url origin
git switch main
git pull --ff-only
git config user.name
git config user.email
```

O remoto deve imprimir `https://github.com/EventosUEG/Projeto.git`.

## Criar uma alteração atual

```powershell
git switch main
git pull --ff-only
git switch -c igor/corrige-avaliacao-gestao
git status --short
git diff --check
git diff
git add -p
git diff --cached
```

Os documentos numerados são compartilhados. Combine a autoria antes de incluí-los no mesmo PR
e evite `git add .` quando existirem mudanças de colegas.

## Verificação focal atual

```powershell
mvn -pl dominio "-Dtest=br.ueg.eventos.dominio.avaliacao.*Test" test
```

Resultado atual esperado: `Tests run: 87, Failures: 0, Errors: 0, Skipped: 0`.

Como avaliação atravessa aplicação, JDBC, API, desktop e site, execute também:

```powershell
mvn verify
```

Resultado atual esperado: **BUILD SUCCESS, 609 testes, 0 falhas e 0 erros**.

Com MariaDB disponível:

```powershell
.\scripts\verificar.ps1
```

Sem banco disponível, use `-PularBanco` e registre a verificação parcial no PR.

## Commit, envio e pull request

```powershell
git commit -m "Corrige avaliacao e interfaces de gestao"
git push -u origin igor/corrige-avaliacao-gestao
gh pr create --repo EventosUEG/Projeto --fill --base main
```

O PR deve explicar os RFs afetados, as decisões de interface e as fronteiras revisadas pelos
outros integrantes.

## Conferir autoria

```powershell
git log --author="Igor" --oneline
git shortlog -sn --all
gh api repos/EventosUEG/Projeto/contributors --jq '.[] | "\(.login): \(.contributions)"'
```

Se o e-mail estiver incorreto, ajuste os próximos commits e associe o endereço anterior à conta
do GitHub. Não reescreva o histórico publicado apenas para alterar a contagem de contribuição.
