$ErrorActionPreference = 'Stop'
$source = Join-Path $PSScriptRoot 'target\release\astralauncher.exe'
$expectedHash = (Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash
$targets = @(
  'C:\Users\ratko\AppData\Local\Astra Launcher\astralauncher.exe',
  'C:\Program Files\Astra Launcher\astralauncher.exe'
)
foreach ($target in $targets) {
  if (-not (Test-Path -LiteralPath $target)) { continue }
  $running = Get-Process -Name astralauncher -ErrorAction SilentlyContinue |
    Where-Object { $_.Path -eq $target }
  if ($running) { throw "Zamknij launcher przed aktualizacją: $target" }
  Copy-Item -LiteralPath $target -Destination ($target + '.before-menu-fix.bak') -Force
  Copy-Item -LiteralPath $source -Destination $target -Force
  if ((Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash -ne $expectedHash) {
    throw "Nie udało się zweryfikować aktualizacji: $target"
  }
}
