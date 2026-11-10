# 005 — Comandos GitHub: trilha da Rebeca

Guia atual para transferir o histórico da equipe e manter as entregas de **inscrição, vagas,
frequência e QR Code** no projeto integrado.

## Estado atual — 19/09/2026

A organização `EventosUEG` existe, mas ainda não possui o repositório `Projeto`. A consulta
autenticada abaixo deve ser executada antes de qualquer outro comando deste roteiro:

```powershell
gh repo view EventosUEG/Projeto --json nameWithOwner,defaultBranchRef,url
```

Enquanto ela falhar, o remoto canônico ainda não existe. A árvore
`D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe` também não contém `.git` e não deve receber
`git init`, pois isso criaria um histórico novo em vez de preservar a autoria real.

## Transferir o repositório com o histórico

Esta etapa deve ser realizada pela proprietária do repositório GitHub que já contém os commits
da equipe. Ela é uma ação administrativa, não uma cópia dos arquivos desta pasta.

1. Abra no GitHub o repositório existente que contém o histórico real.
2. Acesse **Settings**, **General** e **Danger Zone**.
3. Escolha **Transfer ownership**.
4. Informe a organização `EventosUEG` e defina o nome final como `Projeto`.
5. Confirme a transferência conforme a validação solicitada pelo GitHub.
6. Em `EventosUEG/Projeto`, confira a branch padrão `main`, o acesso dos quatro integrantes e
   as regras de proteção aplicáveis.

Não crie um repositório vazio com o mesmo nome antes da transferência, porque o nome ocupado
impede a operação e incentiva a publicação de uma árvore sem o histórico correto.

Depois da transferência, valide:

```powershell
gh repo view EventosUEG/Projeto --json nameWithOwner,visibility,defaultBranchRef,url
git ls-remote --symref https://github.com/EventosUEG/Projeto.git HEAD
```

Somente após os dois comandos funcionarem, o remoto canônico será:

```text
https://github.com/EventosUEG/Projeto.git
```

## Escopo atual da Rebeca

| Camada | Arquivos e responsabilidades |
|---|---|
| Domínio | `dominio/.../inscricao/` e `frequencia/` |
| Aplicação | `RealizarInscricao`, `GerenciarFrequencia` e três portas de persistência |
| Infraestrutura | `InscricaoJdbc`, `HistoricoDeFrequenciaJdbc`, `TokenDeFrequenciaJdbc` e `GeradorDeTokenSeguro` |
| API | `RotasDeInscricao` e `RotasDeFrequencia` |
| Banco | tabelas e vínculos de inscrição, frequência e consumo de token |
| Documentação | mapa 004 da Rebeca e `docs/integrantes/rebeca/` |

`PoliticaDeInscricao`, `ControleDeVagas` e `CriterioDePresenca` são publicados para evento e
programação. Mudanças nessas fronteiras exigem revisão de Augusto ou Israell. Elegibilidade de
avaliação também exige revisão de Igor.

## Incrementos históricos já integrados

Os seis incrementos do roteiro anterior já estão no código:

1. controle de vagas idempotente;
2. inscrição, políticas e prazo de cancelamento;
3. token opaco de frequência;
4. registro imutável e políticas de presença;
5. histórico somente acréscimo e correção autorizada;
6. dossiê individual.

Depois dessa fase foram integrados casos de uso, portas, JDBC, emissão criptográfica, consumo
idempotente do token, rotas e testes com MariaDB. Não recrie as branches históricas.

## Preparar uma cópia Git depois da transferência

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
git switch -c rebeca/corrige-inscricao-frequencia
git status --short
git diff --check
git diff
git add -p
git diff --cached
```

Selecione apenas arquivos relacionados ao assunto e evite `git add .` em cópias com mudanças
de colegas.

## Verificação focal atual

```powershell
mvn -pl dominio "-Dtest=br.ueg.eventos.dominio.inscricao.*Test,br.ueg.eventos.dominio.frequencia.*Test" test
```

Resultado atual esperado: `Tests run: 60, Failures: 0, Errors: 0, Skipped: 0`.

Como inscrição e frequência atravessam aplicação, banco, API e clientes, execute também:

```powershell
mvn verify
```

Resultado atual esperado: **BUILD SUCCESS, 609 testes, 0 falhas e 0 erros**.

Com MariaDB disponível, a conferência de esquema e carga é obrigatória:

```powershell
.\scripts\verificar.ps1
```

Sem banco disponível, use `-PularBanco` apenas para uma verificação parcial e informe isso no
PR.

## Commit, envio e pull request

```powershell
git commit -m "Corrige inscricao e frequencia"
git push -u origin rebeca/corrige-inscricao-frequencia
gh pr create --repo EventosUEG/Projeto --fill --base main
```

O PR deve citar os RFs afetados, os testes executados e os revisores das fronteiras tocadas.

## Conferir autoria

```powershell
git log --author="Rebeca" --oneline
git shortlog -sn --all
gh api repos/EventosUEG/Projeto/contributors --jq '.[] | "\(.login): \(.contributions)"'
```

Commits antigos com outro e-mail não devem ser reescritos depois de publicados. Corrija a
configuração futura e associe o endereço anterior à conta do GitHub quando necessário.
