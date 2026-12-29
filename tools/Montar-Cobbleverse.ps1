# Windows PowerShell 5.1+ or PowerShell 7. No launcher or world paths are used.
[CmdletBinding()]
param([string] $Original)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$Info = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'perfil.json') -Raw | ConvertFrom-Json
$Jar = Join-Path $PSScriptRoot $Info.jar
$Destino = Join-Path $PSScriptRoot $Info.output
if (Test-Path -LiteralPath $Destino) { throw "O perfil ja existe. Use uma pasta nova." }
if ((Get-FileHash -LiteralPath $Jar -Algorithm SHA256).Hash -ne $Info.sha256) {
    throw "SHA-256 do Companions incorreto."
}
$Temp = Join-Path $PSScriptRoot ([Guid]::NewGuid().ToString() + '.part')
try {
    if ($Original) {
        [IO.File]::Copy((Resolve-Path -LiteralPath $Original).Path, $Temp, $false)
    } else {
        Write-Host "Baixando COBBLEVERSE 1.8.1 do Modrinth..."
        Invoke-WebRequest -UseBasicParsing -Uri $Info.upstream.url -OutFile $Temp
    }
    if ((Get-FileHash -LiteralPath $Temp -Algorithm SHA512).Hash -ne $Info.upstream.sha512) {
        throw "O pacote nao corresponde ao COBBLEVERSE 1.8.1 de referencia."
    }
    $Zip = [IO.Compression.ZipFile]::Open($Temp, [IO.Compression.ZipArchiveMode]::Update)
    try {
        $Reader = [IO.StreamReader]::new($Zip.GetEntry('modrinth.index.json').Open())
        try { $Index = $Reader.ReadToEnd() | ConvertFrom-Json } finally { $Reader.Dispose() }
        if ($Index.versionId -ne '1.8.1' -or $Index.files.Count -ne 164 -or
            $Index.dependencies.minecraft -ne '1.21.1' -or $Index.dependencies.'fabric-loader' -ne '0.19.5') {
            throw "Manifesto incorreto."
        }
        $Entry = 'overrides/mods/' + $Info.jar
        [void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile($Zip, $Jar, $Entry)
    } finally { $Zip.Dispose() }
    [IO.File]::Move($Temp, $Destino)
    Write-Host "Importe o arquivo abaixo em uma NOVA instancia do Prism. Nao redistribua a copia local."
    Write-Host $Destino
} finally {
    if (Test-Path -LiteralPath $Temp) { Remove-Item -LiteralPath $Temp }
}
