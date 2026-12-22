param([string]$SourcePath)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$vendor = Join-Path $root 'vendor'
$source = Join-Path $vendor 'FunPayCardinal'
$assets = Join-Path $root 'app/src/main/assets'
New-Item -ItemType Directory -Force -Path $vendor, $assets | Out-Null
$archive = Join-Path $assets 'cardinal-source.zip'
if ($SourcePath) {
    $source = (Resolve-Path -LiteralPath $SourcePath).Path
    if (-not (Test-Path -LiteralPath (Join-Path $source 'main.py'))) { throw 'В исходной папке нет main.py.' }
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $temporary = "$archive.tmp"
    if (Test-Path -LiteralPath $temporary) { Remove-Item -LiteralPath $temporary }
    $zip = [IO.Compression.ZipFile]::Open($temporary, [IO.Compression.ZipArchiveMode]::Create)
    try {
        $files = @()
        foreach ($name in @('main.py','cardinal.py','handlers.py','announcements.py','first_setup.py','setup_telegram_proxy.py','delete.json')) {
            $file = Join-Path $source $name
            if (Test-Path -LiteralPath $file -PathType Leaf) { $files += Get-Item -LiteralPath $file }
        }
        foreach ($name in @('FunPayAPI','Utils','locales','tg_bot')) {
            $folder = Join-Path $source $name
            if (Test-Path -LiteralPath $folder) {
                $files += Get-ChildItem -LiteralPath $folder -Recurse -File | Where-Object {
                    $_.Extension -in @('.py','.json','.txt','.ini','.png','.jpg','.ico') -and
                    $_.FullName -notmatch '[\\/]__pycache__[\\/]'
                }
            }
        }
        foreach ($file in $files) {
            $relative = $file.FullName.Substring($source.Length).TrimStart('\','/').Replace('\','/')
            [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, $file.FullName, $relative) | Out-Null
        }
    } finally { $zip.Dispose() }
    Move-Item -LiteralPath $temporary -Destination $archive -Force
    "Local source: $source" | Set-Content (Join-Path $vendor 'revision.txt')
    Write-Host "Исходники подготовлены: $archive"
    return
}
if (-not (Test-Path (Join-Path $source '.git'))) {
    & git clone --depth 1 https://github.com/sidor0912/FunPayCardinal.git $source
    if ($LASTEXITCODE -ne 0) { throw 'Не удалось получить исходники Cardinal.' }
}
& git -C $source archive --format=zip --output=$archive HEAD
if ($LASTEXITCODE -ne 0) { throw 'Не удалось создать архив исходников.' }
& git -C $source rev-parse HEAD | Set-Content (Join-Path $vendor 'revision.txt')
Write-Host "Исходники подготовлены: $archive"
