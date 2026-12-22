$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$archive = Join-Path $root 'app/src/main/assets/cardinal-source.zip'
if (-not (Test-Path -LiteralPath $archive)) {
    & (Join-Path $root 'prepare-source.ps1')
}
$gradle = Get-Command gradle -ErrorAction SilentlyContinue
if (-not $gradle) {
    throw 'Gradle не найден. Для сборки нужны Gradle 8.9 и Android SDK API 35. Можно использовать workflow Build Android APK.'
}
& $gradle.Source -p $root :app:assembleDebug
if ($LASTEXITCODE -ne 0) { throw 'Сборка APK завершилась с ошибкой.' }
Write-Host (Join-Path $root 'app/build/outputs/apk/debug/app-debug.apk')
