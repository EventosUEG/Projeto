<#
.SYNOPSIS
    Verificação completa da entrega — build, banco e conferências de arquitetura.

.DESCRIPTION
    Roda tudo o que precisa estar verde antes de entregar, e imprime um veredito.

    Por que um script, e não uma lista no README: uma lista depende de alguém lembrar de
    percorrê-la inteira, e a conferência que costuma ser pulada é justamente a que pega o
    problema. Aqui ou passa tudo, ou o código de saída é diferente de zero.

    As conferências de arquitetura (3 a 6 e 11) merecem explicação. Elas não são estilo: cada
    uma protege uma afirmação que o projeto faz por escrito e que o compilador sozinho não
    garante.

.EXAMPLE
    .\scripts\verificar.ps1
    .\scripts\verificar.ps1 -PularBanco
#>

[CmdletBinding()]
param(
    [switch] $PularBanco,
    [string] $UsuarioDoBanco = 'eventos',
    [string] $SenhaDoBanco = 'eventos'
)

$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot
Set-Location $raiz

$falhas = [System.Collections.Generic.List[string]]::new()
$passo = 0

function Etapa {
    param([string] $Titulo, [scriptblock] $Acao)

    $script:passo++
    Write-Host ""
    Write-Host "[$script:passo] $Titulo" -ForegroundColor Cyan

    try {
        & $Acao
        Write-Host "    OK" -ForegroundColor Green
    } catch {
        Write-Host "    FALHOU: $($_.Exception.Message)" -ForegroundColor Red
        $script:falhas.Add($Titulo)
    }
}

function Exigir {
    param([bool] $Condicao, [string] $Mensagem)
    if (-not $Condicao) { throw $Mensagem }
}

Write-Host "Verificação da Plataforma de Gestão de Eventos" -ForegroundColor White
Write-Host "Pasta: $raiz"

# ---------------------------------------------------------------- 1. build

Etapa "Build completo com todos os testes (mvn verify)" {
    $saida = & mvn verify 2>&1
    $saida | Out-File -FilePath "$env:TEMP\verificar-build.log" -Encoding utf8

    Exigir ($LASTEXITCODE -eq 0) "mvn verify falhou. Log em $env:TEMP\verificar-build.log"

    $totais = $saida | Select-String -Pattern 'Tests run: (\d+), Failures: (\d+), Errors: (\d+)' -AllMatches
    $testes = 0
    foreach ($linha in $totais) {
        foreach ($achado in $linha.Matches) {
            if ($linha.Line -notmatch ' -- in ') {
                $testes += [int] $achado.Groups[1].Value
                Exigir ([int] $achado.Groups[2].Value -eq 0) "Há testes falhando."
                Exigir ([int] $achado.Groups[3].Value -eq 0) "Há testes com erro."
            }
        }
    }
    Write-Host "    $testes testes, 0 falhas, 0 erros"
    $script:totalDeTestes = $testes
}

# ---------------------------------------------------------------- 2. residuos

Etapa "Nenhum resíduo de build fora de target/" {
    $residuos = Get-ChildItem -Recurse -Include *.class, *.jar -ErrorAction SilentlyContinue |
        Where-Object { $_.FullName -notmatch '\\target\\' }

    Exigir ($residuos.Count -eq 0) "Encontrados $($residuos.Count) artefatos fora de target/."
}

# ---------------------------------------------------------------- 3. dominio puro

Etapa "ROO-09: o domínio não importa aplicação, infraestrutura nem framework" {
    # Se esta conferencia falhar, a arquitetura deixou de ser hexagonal -- e o diagrama 009 e
    # o criterio ROO-09 passam os dois a afirmar algo falso ao mesmo tempo.
    $proibidos = 'eventos\.aplicacao', 'eventos\.infraestrutura', 'java\.sql', 'io\.javalin', 'jakarta\.'

    foreach ($padrao in $proibidos) {
        $achados = Get-ChildItem 'dominio\src\main' -Recurse -Filter *.java |
            Select-String -Pattern "^import .*$padrao"

        Exigir ($null -eq $achados) "dominio importa '$padrao' em: $($achados -join ', ')"
    }
}

# ---------------------------------------------------------------- 4. aplicacao sem infra

Etapa "A camada de aplicação não conhece JDBC nem HTTP" {
    $proibidos = 'java\.sql', 'io\.javalin', 'com\.fasterxml', 'org\.mariadb'

    foreach ($padrao in $proibidos) {
        $achados = Get-ChildItem 'aplicacao\src\main' -Recurse -Filter *.java |
            Select-String -Pattern "^import .*$padrao"

        Exigir ($null -eq $achados) "aplicacao importa '$padrao' em: $($achados -join ', ')"
    }
}

# ---------------------------------------------------------------- 5. desktop e cliente

Etapa "RNF-02 e E-09: o desktop não alcança o domínio — ele fala HTTP" {
    $achados = Get-ChildItem 'desktop\src' -Recurse -Filter *.java |
        Select-String -Pattern '^import br\.ueg\.eventos\.(dominio|aplicacao)'

    Exigir ($null -eq $achados) "O desktop voltou a depender do núcleo: $($achados -join ', ')"
}

# ---------------------------------------------------------------- 6. placeholders

Etapa "Nenhum marcador TODO/TBD/FIXME nos artefatos entregues" {
    # TRES ARMADILHAS, e as tres ja custaram falso positivo neste projeto.
    #
    # 1. Busca case-INsensitive: 'TODO' casa dentro de "todos", palavra comum em portugues.
    #    Usar -w tambem nao resolve: no locale atual um caractere acentuado conta como
    #    fronteira de palavra, entao "metodo" vira 'm' + 'todo'. Dai o -CaseSensitive.
    #
    # 2. Texto que FALA dos marcadores nao e marcador -- este comentario e a documentacao
    #    da armadilha no `000`. Em Markdown eles aparecem entre crases, e a exclusao abaixo
    #    cobre esse caso e o da linha que cita o comando.
    #
    # 3. -CaseSensitive nao basta. "TODOS" em caixa alta, usado para dar enfase em portugues
    #    -- "a agenda de TODOS os eventos publicados" --, casa com o padrao 'TODO' e derrubava
    #    esta etapa. A fronteira de palavra no FIM do padrao resolve: ela exige que o marcador
    #    termine ali, entao "TODOS" nao casa, enquanto "TODO:" e "// TODO" continuam casando.

    # Pastas de trabalho local nao entram: elas nao sao entrega, e cada contribuidor tem as
    # suas. Se o marcador estiver num rascunho da maquina de alguem, nao e defeito do projeto.
    $pastasLocais = '\\(target|node_modules|\.superpowers|OqueNaoVaiSerCompartilhadoComAEquipe)\\'

    $achados = Get-ChildItem -Recurse -Include *.java, *.sql, *.md, *.js, *.html -File |
        Where-Object { $_.FullName -notmatch $pastasLocais } |
        Select-String -CaseSensitive -Pattern '\b(TODO|TBD|FIXME)\b' |
        Where-Object {
            $_.Line -notmatch 'TODOS RESOLVIDOS' -and
            $_.Line -notmatch '`(TODO|TBD|FIXME)`' -and
            $_.Line -notmatch 'grep|Select-String|-match|placeholder'
        }

    if ($null -ne $achados) {
        $achados | ForEach-Object { Write-Host "      $($_.Path):$($_.LineNumber)" -ForegroundColor Yellow }
    }
    Exigir ($null -eq $achados) "Marcadores encontrados: $(@($achados).Count)"
}

# ---------------------------------------------------------------- 7. banco

if (-not $PularBanco) {
    Etapa "O esquema roda duas vezes seguidas em banco limpo (RNF-04)" {
        $env:MYSQL_PWD = $SenhaDoBanco
        try {
            & mysql -u $UsuarioDoBanco -e "DROP DATABASE IF EXISTS plataforma_eventos;" 2>&1 | Out-Null
            Exigir ($LASTEXITCODE -eq 0) "MariaDB não respondeu. Use -PularBanco para saltar esta etapa."

            foreach ($ciclo in 1, 2) {
                & mysql -u $UsuarioDoBanco -e "source banco/schema.sql" 2>&1 | Out-Null
                Exigir ($LASTEXITCODE -eq 0) "schema.sql falhou no ciclo $ciclo."

                & mysql -u $UsuarioDoBanco plataforma_eventos -e "source banco/dados-demonstracao.sql" 2>&1 | Out-Null
                Exigir ($LASTEXITCODE -eq 0) "dados-demonstracao.sql falhou no ciclo $ciclo."
            }
        } finally {
            Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue
        }
    }

    Etapa "RNF-10: a carga volumétrica atinge 500 participantes e 100 atividades" {
        $env:MYSQL_PWD = $SenhaDoBanco
        try {
            & mysql -u $UsuarioDoBanco plataforma_eventos -e "source banco/carga-volumetrica.sql" 2>&1 | Out-Null
            Exigir ($LASTEXITCODE -eq 0) "carga-volumetrica.sql falhou."

            $participantes = (& mysql -u $UsuarioDoBanco plataforma_eventos -N -e `
                "SELECT COUNT(*) FROM usuario WHERE perfil='PARTICIPANTE';") -as [int]
            $atividades = (& mysql -u $UsuarioDoBanco plataforma_eventos -N -e `
                "SELECT COUNT(*) FROM atividade;") -as [int]

            Exigir ($participantes -ge 500) "RNF-10 exige >= 500 participantes; há $participantes."
            Exigir ($atividades -ge 100) "RNF-10 exige >= 100 atividades; há $atividades."

            Write-Host "    $participantes participantes, $atividades atividades"

            # A carga volumetrica substitui a de demonstracao; restaura a legivel ao final,
            # porque e ela que o roteiro de demonstracao usa.
            & mysql -u $UsuarioDoBanco -e "source banco/schema.sql" 2>&1 | Out-Null
            & mysql -u $UsuarioDoBanco plataforma_eventos -e "source banco/dados-demonstracao.sql" 2>&1 | Out-Null
        } finally {
            Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue
        }
    }
} else {
    Write-Host ""
    Write-Host "[--] Etapas de banco puladas (-PularBanco)." -ForegroundColor Yellow
}

# ---------------------------------------------------------------- 9. numeros publicados

Etapa "A documentacao publica o mesmo numero de testes que o build produz" {
    # POR QUE ESTA ETAPA EXISTE.
    #
    # Contagem de teste escrita a mao se defasa em silencio. Ja aconteceu aqui: o `000` --
    # que se apresenta como "o retrato do estado real, medido por comando" -- chegou a trazer
    # TRES numeros diferentes dentro do mesmo arquivo, e a tabela do README somava 570
    # anunciando 571.
    #
    # Corrigir os numeros a mao conserta a foto e nao conserta a camera: eles envelhecem de
    # novo no proximo teste que alguem escrever. Daqui em diante, defasagem e build vermelho.
    #
    # Confere so os documentos que descrevem o ESTADO ATUAL. Planos datados (`007`, `008`)
    # descrevem o passado e devem manter os numeros da sua data -- reescreve-los apagaria a
    # evidencia de evolucao que a secao 9 do PDF cobra.
    Exigir ($null -ne $script:totalDeTestes) "A etapa 1 nao apurou o total de testes."

    $documentosDeEstadoAtual = @(
        'README.md',
        '000 - Status do Projeto.md',
        '001 - Mapa de Entregas por Integrante.md',
        '002 - Mapa de Responsabilidades.md',
        '012 - Roteiros de Demonstracao.md',
        'docs/rastreabilidade.md'
    )

    # DUAS EXCECOES, e as duas sao contagens legitimas que nao sao o total:
    #
    #   1. "254 testes DE dominio" -- contagem por modulo. O qualificador "de <algo>" diz que
    #      o numero e um recorte, nao o total. Sem esta excecao, a linha da RNF-12 na matriz
    #      seria acusada mesmo estando certa.
    #   2. "200 testes NA EPOCA" -- registro historico dentro de um documento de estado
    #      atual, como a tabela de tarefas ja concluidas do `000`.
    #
    # Contagem sem qualificador nenhum e afirmacao sobre o total, e tem de bater.
    $qualificadores = 'testes de |na época|na epoca|naquela data|daquela data'

    $defasados = @()
    foreach ($documento in $documentosDeEstadoAtual) {
        # Documento ausente e PULADO, nao e erro. Uma conferencia que explode por falta de
        # arquivo opcional deixa de ser sinal -- e a de numeros so serve enquanto for
        # confiavel.
        if (-not (Test-Path $documento)) { continue }

        $numeroDaLinha = 0
        foreach ($linha in (Get-Content -Encoding utf8 $documento)) {
            $numeroDaLinha++
            if ($linha -match $qualificadores) { continue }

            foreach ($achado in [regex]::Matches($linha, '(\d{3,4})\s+testes')) {
                $numero = [int] $achado.Groups[1].Value
                if ($numero -ne $script:totalDeTestes) {
                    $defasados += "${documento}:${numeroDaLinha} diz $numero"
                }
            }
        }
    }

    if ($defasados.Count -gt 0) {
        $defasados | ForEach-Object { Write-Host "      $_" -ForegroundColor Yellow }
    }
    Exigir ($defasados.Count -eq 0) `
        "O build tem $($script:totalDeTestes) testes e $($defasados.Count) afirmacao(oes) da documentacao discordam."

    Write-Host "    $($documentosDeEstadoAtual.Count) documentos conferidos contra $($script:totalDeTestes) testes"
}

# ---------------------------------------------------------------- 10. contagens estruturais

Etapa "As contagens estruturais publicadas batem com o codigo" {
    # POR QUE ESTA ETAPA EXISTE, E POR QUE ELA E SEPARADA DA 9.
    #
    # A etapa 9 guarda UM numero: o total de testes. Mas os documentos de estado atual fazem
    # 64 afirmacoes numericas sobre ESTRUTURA -- classes, endpoints, tabelas, portas,
    # adaptadores, pacotes, objetos de valor. Sessenta e tres delas eram digitadas a mao, e
    # numero digitado a mao envelhece sozinho.
    #
    # Corrigir a mao conserta a foto e nao conserta a camera. Aqui cada numero e DERIVADO do
    # codigo e conferido contra o que os documentos dizem.
    #
    # AS CONTAGENS POR PACOTE TAMBEM SAO CONFERIDAS, e elas foram o ponto cego na primeira
    # versao desta etapa: o `001` dizia que `evento` tinha 9 classes quando ja tinha 11, e a
    # etapa passou verde porque so olhava os totais. O nome do pacote esta na propria frase --
    # "`evento` (11 classes)" --, entao o numero e derivavel sem mapa nenhum.
    #
    # O QUE ESTA ETAPA NAO COBRE: quem e DONO de cada pacote. Isso e decisao de equipe, esta
    # nos documentos e nao no codigo. Se alguem trocar o dono de um pacote, ninguem acusa.

    $rotas = @(Get-ChildItem 'api\src\main' -Recurse -Filter *.java |
        Select-String -Pattern '\b(get|post|put|delete)\("(/api[^"]*)"' -AllMatches |
        ForEach-Object { $_.Matches } |
        ForEach-Object { $_.Groups[1].Value.ToUpper() + ' ' + $_.Groups[2].Value } |
        Sort-Object -Unique).Count

    $tabelas = @(Select-String -Path 'banco\schema.sql' -Pattern 'CREATE TABLE' -AllMatches |
        ForEach-Object { $_.Matches }).Count

    $jdbc = @(Get-ChildItem 'infraestrutura\src\main\java\br\ueg\eventos\infraestrutura\persistencia' `
        -Filter *Jdbc.java | Where-Object { $_.Name -ne 'RepositorioJdbc.java' }).Count

    $portas = @(Get-ChildItem 'aplicacao\src\main\java\br\ueg\eventos\aplicacao\porta' `
        -Filter *Repository.java).Count

    $pacotes = @(Get-ChildItem 'dominio\src\main\java\br\ueg\eventos\dominio' -Directory).Count

    $classesDeDominio = @(Get-ChildItem 'dominio\src\main' -Recurse -Filter *.java).Count

    $registros = @(Get-ChildItem 'dominio\src\main' -Recurse -Filter *.java |
        Select-String -Pattern '(public |static |^)record [A-Z][A-Za-z]*' -AllMatches |
        ForEach-Object { $_.Matches }).Count

    # padrao publicado -> valor derivado do codigo
    $esperado = [ordered] @{
        '(\d+)\s+endpoints'                  = $rotas
        '(\d+)\s+rotas'                      = $rotas
        '(\d+)\s+tabelas'                    = $tabelas
        '(\d+)\s+adaptadores JDBC'           = $jdbc
        '(\d+)\s+portas de reposit'          = $portas
        '(\d+)\s+pacotes'                    = $pacotes
        '(\d+)\s+`record`'                   = $registros
        '(\d+)\s+classes de dom'             = $classesDeDominio
        '(\d+)\s+classes de produ'           = $classesDeDominio
        '(\d+)\s+classes com o vocabul'      = $classesDeDominio
        '(\d+)\s+classes com sabe'           = $classesDeDominio
        '(\d+)\s+classes\\n'                 = $classesDeDominio
        '(\d+)\*{0,2}\s+classes\*{0,2}\s+em'   = $classesDeDominio
    }

    # So documentos que descrevem o ESTADO ATUAL. Planos datados (`007`, `008`) descrevem o
    # passado e mantem os numeros da sua data, de proposito.
    $documentos = @(
        'README.md', '000 - Status do Projeto.md', '001 - Mapa de Entregas por Integrante.md',
        '002 - Mapa de Responsabilidades.md', '003 - Diagrama de Classes - UML (Codigo).puml',
        '009 - Diagrama Arquitetural (Codigo).puml',
        '010 - API - Endpoints.md', '012 - Roteiros de Demonstracao.md',
        'docs/rastreabilidade.md'
    )

    # Contagem por pacote do dominio: o nome do pacote vem escrito junto do numero.
    $porPacote = @{}
    foreach ($pasta in Get-ChildItem 'dominio\src\main\java\br\ueg\eventos\dominio' -Directory) {
        $porPacote[$pasta.Name] = @(Get-ChildItem $pasta.FullName -Filter *.java).Count
    }

    # SECOES HISTORICAS SAO PULADAS, E A EXCECAO E DECLARADA, NAO DEDUZIDA.
    #
    # O `001` guarda de proposito duas fotografias de 10/09, de quando o projeto era so o
    # modulo `dominio` -- e um mapa de entregas que apaga o ponto de partida perde a evidencia
    # de evolucao que a secao 9 do PDF cobra. Aquelas contagens estao CERTAS para a data delas.
    #
    # A primeira versao desta etapa as acusava, e uma conferencia que acusa o que esta certo
    # acaba desligada -- o que e pior do que nao existir. A saida foi marcar o trecho no
    # proprio documento, com `<!-- historico: ... -->` e `<!-- /historico -->`. Deduzir pelo
    # titulo seria adivinhar; marcar e dizer.
    $defasados = @()
    foreach ($documento in $documentos) {
        if (-not (Test-Path $documento)) { continue }   # ver a nota da etapa anterior

        $numeroDaLinha = 0
        $emHistorico = $false
        foreach ($linha in (Get-Content -Encoding utf8 $documento)) {
            $numeroDaLinha++

            if ($linha -match '<!--\s*historico:') { $emHistorico = $true; continue }
            if ($linha -match '<!--\s*/historico\s*-->') { $emHistorico = $false; continue }
            if ($emHistorico) { continue }

            foreach ($padrao in $esperado.Keys) {
                foreach ($achado in [regex]::Matches($linha, $padrao)) {
                    $publicado = [int] $achado.Groups[1].Value
                    if ($publicado -ne $esperado[$padrao]) {
                        $defasados += "${documento}:${numeroDaLinha} diz $($achado.Value.Trim()), e sao $($esperado[$padrao])"
                    }
                }
            }

            # "`evento` (11 classes)" — o pacote se identifica, entao o numero e derivavel.
            foreach ($achado in [regex]::Matches($linha, '`([a-z]+)`\s*\((\d+)\s+classes\)')) {
                $pacote = $achado.Groups[1].Value
                if ($porPacote.ContainsKey($pacote)) {
                    $publicado = [int] $achado.Groups[2].Value
                    if ($publicado -ne $porPacote[$pacote]) {
                        $defasados += "${documento}:${numeroDaLinha} diz ``$pacote`` com $publicado classes, e sao $($porPacote[$pacote])"
                    }
                }
            }
        }
    }

    if ($defasados.Count -gt 0) {
        $defasados | ForEach-Object { Write-Host "      $_" -ForegroundColor Yellow }
    }
    Exigir ($defasados.Count -eq 0) "$($defasados.Count) contagem(ns) estrutural(is) defasada(s)."

    Write-Host "    $rotas rotas, $tabelas tabelas, $portas portas, $jdbc adaptadores JDBC, $pacotes pacotes, $classesDeDominio classes, $registros objetos de valor"
}

# ---------------------------------------------------------------- 11. travessias entre pacotes

Etapa "As travessias entre pacotes de integrante sao as declaradas no 000" {
    # POR QUE ESTA ETAPA EXISTE.
    #
    # A secao 5 do `000` afirmava, por escrito, que NENHUM pacote de integrante importava o
    # pacote de outro -- com uma unica excecao declarada. A frase era verdadeira quando foi
    # escrita e deixou de ser quando as decisoes E-18 a E-20 acrescentaram ao dominio os
    # atributos que RF-13, RF-15 e RF-19 exigiam. Ninguem percebeu: a etapa 3 so proibe o
    # dominio de importar aplicacao e infraestrutura, e travessia ENTRE pacotes do dominio
    # passa por ela sem tocar.
    #
    # O risco nao e estetico. Cada travessia e um ponto em que o codigo de um dono pode
    # quebrar a invariante de outro. Elas podem existir -- as quatro atuais existem por
    # requisito --, mas precisam estar DECLARADAS, porque e a declaracao que transforma
    # acoplamento em decisao de equipe.
    #
    # `comum` nao conta: ele e compartilhado por definicao, e e esse o papel dele.
    $dominio = 'dominio\src\main\java\br\ueg\eventos\dominio'
    $pacotes = Get-ChildItem $dominio -Directory | Select-Object -ExpandProperty Name

    $noCodigo = [System.Collections.Generic.List[string]]::new()
    foreach ($pacote in $pacotes) {
        if ($pacote -eq 'comum') { continue }

        Get-ChildItem (Join-Path $dominio $pacote) -Recurse -Filter *.java |
            Select-String -Pattern '^import br\.ueg\.eventos\.dominio\.([a-z]+)\.([A-Za-z0-9_]+);' |
            ForEach-Object {
                $de = $_.Matches[0].Groups[1].Value
                $tipo = $_.Matches[0].Groups[2].Value
                if ($de -ne 'comum' -and $de -ne $pacote) {
                    $noCodigo.Add("$pacote -> $tipo")
                }
            }
    }
    $noCodigo = $noCodigo | Sort-Object -Unique

    # No documento, cada travessia e uma linha de tabela: | `pacote` | `Tipo` | dono | motivo |
    $documento = '000 - Status do Projeto.md'
    $declaradas = Get-Content -Encoding utf8 $documento |
        Select-String -Pattern '^\|\s*`([a-z]+)`\s*\|\s*`([A-Za-z0-9_]+)`\s*\|' |
        ForEach-Object { "$($_.Matches[0].Groups[1].Value) -> $($_.Matches[0].Groups[2].Value)" } |
        Sort-Object -Unique

    $naoDeclaradas = $noCodigo | Where-Object { $_ -notin $declaradas }
    $inexistentes = $declaradas | Where-Object { $_ -notin $noCodigo }

    if ($naoDeclaradas) {
        $naoDeclaradas | ForEach-Object { Write-Host "      no codigo e nao declarada: $_" -ForegroundColor Yellow }
    }
    if ($inexistentes) {
        $inexistentes | ForEach-Object { Write-Host "      declarada e inexistente: $_" -ForegroundColor Yellow }
    }

    Exigir ($null -eq $naoDeclaradas) "Ha travessia entre pacotes sem declaracao na secao 5 do 000."
    Exigir ($null -eq $inexistentes) "A secao 5 do 000 declara travessia que o codigo nao tem."

    Write-Host "    $(@($noCodigo).Count) travessias, todas declaradas: $($noCodigo -join ', ')"
}

# ---------------------------------------------------------------- veredito

Write-Host ""
Write-Host ("-" * 64)

if ($falhas.Count -eq 0) {
    Write-Host "TUDO VERDE. A entrega está verificável." -ForegroundColor Green
    exit 0
}

Write-Host "$($falhas.Count) etapa(s) com problema:" -ForegroundColor Red
$falhas | ForEach-Object { Write-Host "  - $_" -ForegroundColor Red }
exit 1
