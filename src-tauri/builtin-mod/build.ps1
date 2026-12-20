param(
  [string]$MinecraftJar = "$env:APPDATA\.minecraft\versions\1.21.11\1.21.11.jar",
  [string]$MixinJar = "$env:APPDATA\AstraLauncher\game\libraries\net\fabricmc\sponge-mixin\0.17.4+mixin.0.8.7\sponge-mixin-0.17.4+mixin.0.8.7.jar",
  [string]$OutputJar = ""
)

$ErrorActionPreference = 'Stop'

# Ten sam skrypt dziala w dwoch miejscach:
#  - w repo launchera (src-tauri/builtin-mod) -> jar do src-tauri/resources
#  - w repo moda (v3nn7/astrabuiltin, root)   -> jar do ./resources
if (-not $OutputJar) {
  $parent = Split-Path -Parent $PSScriptRoot
  if (Test-Path -LiteralPath (Join-Path $parent 'tauri.conf.json')) {
    $OutputJar = Join-Path $PSScriptRoot '../resources/astra-client-multiversion.jar'
  } else {
    $OutputJar = Join-Path $PSScriptRoot 'resources/astra-client-multiversion.jar'
  }
}
$OutputJar = [IO.Path]::GetFullPath($OutputJar)
$buildRoot = Join-Path $PSScriptRoot '.build'
$classes = Join-Path $buildRoot 'classes'
$resources = Join-Path $buildRoot 'resources'
$sourceRoot = Join-Path $PSScriptRoot 'src/main/java'
$resourceRoot = Join-Path $PSScriptRoot 'src/main/resources'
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
Copy-Item -Path (Join-Path $PSScriptRoot 'assets\*') -Destination (Join-Path $resources 'assets') -Recurse -Force
Copy-Item -Path (Join-Path $PSScriptRoot 'multiversion') -Destination (Join-Path $resources 'multiversion') -Recurse -Force

$libsRoot = Join-Path $PSScriptRoot 'libs'
$lwjglBase = Join-Path $env:APPDATA 'AstraLauncher\game\libraries\org\lwjgl'
$javaFiles = @(Get-ChildItem -Path $sourceRoot -Filter '*.java' -Recurse | Select-Object -ExpandProperty FullName)
$stubFiles = @(Get-ChildItem -Path $stubRoot -Filter '*.java' -Recurse | Select-Object -ExpandProperty FullName)
$classpathEntries = @()
foreach ($entry in @(
  $MinecraftJar,
  $MixinJar,
  (Join-Path $libsRoot 'lwjgl-nanovg-3.3.3.jar'),
  (Join-Path $lwjglBase 'lwjgl\3.3.3\lwjgl-3.3.3.jar'),
  (Join-Path $lwjglBase 'lwjgl-opengl\3.3.3\lwjgl-opengl-3.3.3.jar')
)) {
  if (Test-Path -LiteralPath $entry) { $classpathEntries += $entry }
}
$classpath = ($classpathEntries -join ';')
Write-Output ("Compiling {0} sources ({1} classpath entries)..." -f $javaFiles.Count, $classpathEntries.Count)
javac -proc:none -encoding UTF-8 -source 21 -target 21 -cp $classpath -d $classes ($javaFiles + $stubFiles)
if ($LASTEXITCODE -ne 0) {
  throw "Nie udalo sie skompilowac wbudowanego moda Fabric (kod $LASTEXITCODE)."
}
Remove-Item -LiteralPath (Join-Path $classes 'net') -Recurse -Force -ErrorAction SilentlyContinue

# Bundle lwjgl-nanovg classes and Windows x64 natives inside the mod JAR.
Add-Type -AssemblyName System.IO.Compression.FileSystem
foreach ($nvgJar in @(
  (Join-Path $libsRoot 'lwjgl-nanovg-3.3.3.jar'),
  (Join-Path $libsRoot 'lwjgl-nanovg-3.3.3-natives-windows.jar')
)) {
  if (Test-Path -LiteralPath $nvgJar) {
    $zip = [System.IO.Compression.ZipFile]::OpenRead($nvgJar)
    foreach ($entry in $zip.Entries) {
      if ($entry.FullName -like 'META-INF/*' -or $entry.FullName.EndsWith('/')) { continue }
      $dest = Join-Path $classes $entry.FullName
      $destDir = Split-Path -Parent $dest
      New-Item -ItemType Directory -Force -Path $destDir | Out-Null
      [System.IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $dest, $true)
    }
    $zip.Dispose()
  }
}

$jarParent = Split-Path -Parent $OutputJar
New-Item -ItemType Directory -Force -Path $jarParent | Out-Null
Remove-Item -LiteralPath $OutputJar -Force -ErrorAction SilentlyContinue
jar --create --file $OutputJar -C $classes . -C $resources .
Write-Output "Built $OutputJar"
