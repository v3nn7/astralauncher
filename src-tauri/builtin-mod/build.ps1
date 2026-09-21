param(
  [string]$MinecraftJar = "$env:APPDATA\.minecraft\versions\1.21.11\1.21.11.jar",
  [string]$MixinJar = "$env:APPDATA\AstraLauncher\game\libraries\net\fabricmc\sponge-mixin\0.17.4+mixin.0.8.7\sponge-mixin-0.17.4+mixin.0.8.7.jar",
  [string]$OutputJar = "$PSScriptRoot\..\resources\astra-client-multiversion.jar"
)

$ErrorActionPreference = 'Stop'
$buildRoot = Join-Path $PSScriptRoot '.build'
$classes = Join-Path $buildRoot 'classes'
$resources = Join-Path $buildRoot 'resources'
$sourceRoot = Join-Path $PSScriptRoot 'src\main\java'
$resourceRoot = Join-Path $PSScriptRoot 'src\main\resources'
$stubRoot = Join-Path $PSScriptRoot 'dev-stubs'

New-Item -ItemType Directory -Force -Path $classes, $resources | Out-Null
foreach ($target in @($classes, $resources)) {
  $resolved = [IO.Path]::GetFullPath($target)
  $expectedRoot = [IO.Path]::GetFullPath($buildRoot) + [IO.Path]::DirectorySeparatorChar
  if (-not $resolved.StartsWith($expectedRoot, [StringComparison]::OrdinalIgnoreCase)) {
    throw "Build cleanup target is outside .build: $resolved"
  }
}
Remove-Item -Path (Join-Path $classes '*') -Recurse -Force -ErrorAction SilentlyContinue
Remove-Item -Path (Join-Path $resources '*') -Recurse -Force -ErrorAction SilentlyContinue
Copy-Item -Path (Join-Path $resourceRoot '*') -Destination $resources -Recurse -Force
Copy-Item -Path (Join-Path $PSScriptRoot 'assets') -Destination (Join-Path $resources 'assets') -Recurse -Force
Copy-Item -Path (Join-Path $PSScriptRoot 'multiversion') -Destination (Join-Path $resources 'multiversion') -Recurse -Force

$javaFiles = @(Get-ChildItem -Path $sourceRoot -Filter '*.java' -Recurse | Select-Object -ExpandProperty FullName)
$stubFiles = @(Get-ChildItem -Path $stubRoot -Filter '*.java' -Recurse | Select-Object -ExpandProperty FullName)
javac -proc:none -encoding UTF-8 -source 21 -target 21 -cp "$MinecraftJar;$MixinJar" -d $classes ($javaFiles + $stubFiles)
if ($LASTEXITCODE -ne 0) {
  throw "Nie udało się skompilować wbudowanego moda Fabric (kod $LASTEXITCODE)."
}
Remove-Item -LiteralPath (Join-Path $classes 'net') -Recurse -Force -ErrorAction SilentlyContinue

$jarParent = Split-Path -Parent $OutputJar
New-Item -ItemType Directory -Force -Path $jarParent | Out-Null
Remove-Item -LiteralPath $OutputJar -Force -ErrorAction SilentlyContinue
jar --create --file $OutputJar -C $classes . -C $resources .
Write-Output "Built $OutputJar"
