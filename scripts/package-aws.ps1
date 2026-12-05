[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$awsRoot = Join-Path $projectRoot 'aws'

Push-Location -LiteralPath $projectRoot
try {
    & (Join-Path $projectRoot 'gradlew.bat') :backend:installDist --no-daemon --console=plain --max-workers=2
    if ($LASTEXITCODE -ne 0) {
        throw 'No se pudo compilar la distribución del backend.'
    }

    $distribution = Join-Path $projectRoot 'backend/build/install/backend'
    if (!(Test-Path -LiteralPath (Join-Path $distribution 'bin/backend'))) {
        throw "No se encontró la distribución compilada en $distribution."
    }

    $releaseDirectory = Join-Path $projectRoot 'local/releases'
    New-Item -ItemType Directory -Path $releaseDirectory -Force | Out-Null
    $stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
    $suffix = [guid]::NewGuid().ToString('N').Substring(0, 6)
    $destination = Join-Path $releaseDirectory "nonno-aws-$stamp-$suffix.zip"

    Add-Type -AssemblyName System.IO.Compression
    $stream = [IO.File]::Open($destination, [IO.FileMode]::CreateNew)
    $archive = [IO.Compression.ZipArchive]::new($stream, [IO.Compression.ZipArchiveMode]::Create)
    try {
        $files = @()
        $files += @(Get-ChildItem -LiteralPath $distribution -Recurse -File)
        $files += @(Get-ChildItem -LiteralPath (Join-Path $projectRoot 'sql') -Filter '*.sql' -File)
        foreach ($name in @('compose.yaml', 'Caddyfile', 'Dockerfile', '.env.example', 'README.md', 'bootstrap-ubuntu.sh', 'backup.sh')) {
            $files += Get-Item -LiteralPath (Join-Path $awsRoot $name)
        }

        foreach ($file in $files) {
            if ($file.FullName.StartsWith($distribution, [StringComparison]::OrdinalIgnoreCase)) {
                $relative = 'backend/build/install/backend/' + $file.FullName.Substring($distribution.Length).TrimStart('\').Replace('\', '/')
            } elseif ($file.FullName.StartsWith((Join-Path $projectRoot 'sql'), [StringComparison]::OrdinalIgnoreCase)) {
                $relative = 'sql/' + $file.Name
            } else {
                $relative = $file.Name
            }
            $entry = $archive.CreateEntry("NonnoAWS/$relative", [IO.Compression.CompressionLevel]::Optimal)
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

    $hash = (Get-FileHash -LiteralPath $destination -Algorithm SHA256).Hash
    Write-Output "Paquete AWS: $destination"
    Write-Output "SHA-256: $hash"
} finally {
    Pop-Location
}
