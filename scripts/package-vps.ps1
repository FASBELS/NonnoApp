[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot

Push-Location -LiteralPath $projectRoot
try {
    & (Join-Path $projectRoot 'gradlew.bat') :backend:installDist --console=plain --max-workers=2
    if ($LASTEXITCODE -ne 0) {
        throw 'No se pudo compilar la distribución del backend.'
    }

    $distribution = Join-Path $projectRoot 'backend/build/install/backend'
    $files = @(Get-ChildItem -LiteralPath $distribution -Recurse -File)
    $files += @(Get-ChildItem -LiteralPath (Join-Path $projectRoot 'sql') -Filter '*.sql' -File)
    foreach ($name in @('compose.yaml', 'Dockerfile', 'nginx.conf', 'env.example', 'README.md', 'backup.sh', 'restore-check.sh')) {
        $files += Get-Item -LiteralPath (Join-Path $projectRoot "backend/deploy/$name")
    }
    $files += Get-Item -LiteralPath (Join-Path $projectRoot '.dockerignore')

    $releaseDirectory = Join-Path $projectRoot 'local/releases'
    New-Item -ItemType Directory -Path $releaseDirectory -Force | Out-Null
    $stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
    $suffix = [guid]::NewGuid().ToString('N').Substring(0, 6)
    $destination = Join-Path $releaseDirectory "nonno-vps-$stamp-$suffix.zip"

    Add-Type -AssemblyName System.IO.Compression
    $stream = [IO.File]::Open($destination, [IO.FileMode]::CreateNew)
    $archive = [IO.Compression.ZipArchive]::new($stream, [IO.Compression.ZipArchiveMode]::Create)
    try {
        foreach ($file in $files) {
            $relative = $file.FullName.Substring($projectRoot.TrimEnd('\').Length + 1).Replace('\', '/')
            $entry = $archive.CreateEntry("NonnoApp/$relative", [IO.Compression.CompressionLevel]::Optimal)
            $inputStream = $file.OpenRead()
            $outputStream = $entry.Open()
            try {
                $inputStream.CopyTo($outputStream)
            } finally {
                $outputStream.Dispose()
                $inputStream.Dispose()
            }
        }
    } finally {
        $archive.Dispose()
        $stream.Dispose()
    }
    Write-Output "Paquete VPS: $destination"
} finally {
    Pop-Location
}
