param(
  [string]$Repository = "v3nn7/astrabuiltin",
  [string]$Token = "",
  [switch]$SkipBuild,
  [switch]$Draft,
  [switch]$SkipIfExists
)

$ErrorActionPreference = 'Stop'
$assetName = 'astra-client-multiversion.jar'

function Get-GitHubToken {
  param([string]$Explicit)
  if ($Explicit) { return $Explicit }
  if ($env:GITHUB_TOKEN) { return $env:GITHUB_TOKEN }
  if ($env:GH_TOKEN) { return $env:GH_TOKEN }
  $gh = Get-Command gh -ErrorAction SilentlyContinue
  if ($gh) {
    try {
      $value = (& gh auth token 2>$null)
      if ($value) { return $value.Trim() }
    } catch { }
  }
  # Fallback: token stored by Git Credential Manager (never printed).
  try {
    $credentialInput = "protocol=https`nhost=github.com`n`n"
    $out = ($credentialInput | git credential fill 2>$null)
    $passwordLine = $out | Where-Object { $_ -like 'password=*' } | Select-Object -First 1
    if ($passwordLine) { return $passwordLine.Substring(9) }
  } catch { }
  return ''
}

function Get-Headers {
  param([string]$AuthToken)
  return @{
    Authorization          = "token $AuthToken"
    Accept                 = 'application/vnd.github+json'
    'User-Agent'           = 'AstraLauncher-Publish'
    'X-GitHub-Api-Version' = '2022-11-28'
  }
}

function Get-Status {
  param($ErrorRecord)
  try { return [int]$ErrorRecord.Exception.Response.StatusCode } catch { return 0 }
}

if (-not $SkipBuild) {
  & (Join-Path $PSScriptRoot 'build.ps1')
  if ($LASTEXITCODE -ne 0) { throw "Nie udalo sie zbudowac moda (kod $LASTEXITCODE)." }
}

$manifest = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot 'src/main/resources/fabric.mod.json') | ConvertFrom-Json
$version = $manifest.version
$tag = "v$version"

# Ta sama logika co w build.ps1: repo launchera vs repo moda.
$parent = Split-Path -Parent $PSScriptRoot
if (Test-Path -LiteralPath (Join-Path $parent 'tauri.conf.json')) {
  $jar = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot "../resources/$assetName"))
} else {
  $jar = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot "resources/$assetName"))
}
if (-not (Test-Path -LiteralPath $jar)) { throw "Brak pliku $jar - uruchom build.ps1." }
$size = (Get-Item -LiteralPath $jar).Length

$token = Get-GitHubToken -Explicit $Token
if (-not $token) {
  throw 'Brak tokenu GitHub. Zaloguj sie przez gh auth login, ustaw $env:GITHUB_TOKEN albo podaj -Token.'
}
$headers = Get-Headers -AuthToken $token
$api = "https://api.github.com/repos/$Repository"

Write-Output ("Publikuje Astra Client {0} ({1:N2} MB) -> {2}" -f $version, ($size / 1MB), $Repository)

$release = $null
try {
  $release = Invoke-RestMethod -Uri "$api/releases/tags/$tag" -Headers $headers -Method Get
  $existingAsset = $release.assets | Where-Object { $_.name -eq $assetName } | Select-Object -First 1
  if ($SkipIfExists -and $existingAsset) {
    Write-Output "Wydanie $tag ma juz plik $assetName - pomijam (tryb CI)."
    Write-Output "Wydanie: $($release.html_url)"
    exit 0
  }
  Write-Output "Wydanie $tag juz istnieje (id $($release.id)) - podmieniam plik."
} catch {
  if ((Get-Status $_) -ne 404) { throw }
}

if (-not $release) {
  $body = @{
    tag_name   = $tag
    name       = "Astra Client $version"
    body       = "Wbudowany mod Astra Launcher $version. Launcher pobiera ten plik automatycznie (auto-aktualizacja)."
    draft      = [bool]$Draft
    prerelease = $false
  } | ConvertTo-Json
  $release = Invoke-RestMethod -Uri "$api/releases" -Headers $headers -Method Post -Body $body -ContentType 'application/json'
  Write-Output "Utworzono wydanie $tag (id $($release.id))."
}

$assets = Invoke-RestMethod -Uri "$api/releases/$($release.id)/assets" -Headers $headers -Method Get
foreach ($existing in $assets) {
  if ($existing.name -eq $assetName) {
    Invoke-RestMethod -Uri "$api/releases/assets/$($existing.id)" -Headers $headers -Method Delete | Out-Null
    Write-Output "Usunieto poprzedni plik $assetName."
  }
}

$upload = "https://uploads.github.com/repos/$Repository/releases/$($release.id)/assets?name=$assetName"
$result = Invoke-RestMethod -Uri $upload -Headers $headers -Method Post -ContentType 'application/java-archive' -InFile $jar
Write-Output "Wgrano: $($result.browser_download_url)"
Write-Output "Wydanie: $($release.html_url)"
