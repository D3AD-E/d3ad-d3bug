param(
    [Parameter(Mandatory = $true)]
    [string]$TargetPid,

    [string]$RuntimeJar,

    [string]$FridaExe
)

$ErrorActionPreference = "Stop"

function Resolve-FridaExe {
    param([string]$Requested)

    if ($Requested) {
        return $Requested
    }

    $command = Get-Command "frida.exe" -ErrorAction SilentlyContinue
    if ($command) {
        return $command.Source
    }

    $fallback = "C:\Users\qwert\AppData\Local\Packages\PythonSoftwareFoundation.Python.3.10_qbz5n2kfra8p0\LocalCache\local-packages\Python310\Scripts\frida.exe"
    if (Test-Path $fallback) {
        return $fallback
    }

    throw "Could not find frida.exe. Pass -FridaExe explicitly."
}

function Get-DefaultRuntimeJar {
    $libsDir = Join-Path $PSScriptRoot "build\libs"
    if (-not (Test-Path $libsDir)) {
        return $null
    }

    Get-ChildItem -Path $libsDir -Filter "*.jar" |
        Where-Object { $_.Name -notlike "*-agent.jar" -and $_.Name -notlike "*-injector.jar" } |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1 -ExpandProperty FullName
}

if (-not $RuntimeJar) {
    $RuntimeJar = Get-DefaultRuntimeJar
}

if (-not $RuntimeJar) {
    throw "Could not resolve the runtime jar. Build `jar` first or pass -RuntimeJar explicitly."
}

$RuntimeJar = [System.IO.Path]::GetFullPath($RuntimeJar)
if (-not (Test-Path $RuntimeJar)) {
    throw "Runtime jar not found: $RuntimeJar"
}

$FridaExe = Resolve-FridaExe -Requested $FridaExe

$templatePath = Join-Path $PSScriptRoot "frida\deadd3bug-bootstrap-template.js"
if (-not (Test-Path $templatePath)) {
    throw "Frida template not found: $templatePath"
}

$template = Get-Content -Path $templatePath -Raw
$escapedJarPath = ($RuntimeJar -replace "\\", "\\\\")
$scriptBody = $template.Replace("__RUNTIME_JAR__", $escapedJarPath)

$tempScript = Join-Path ([System.IO.Path]::GetTempPath()) ("deadd3bug-frida-" + [System.Guid]::NewGuid().ToString("N") + ".js")

try {
    Set-Content -Path $tempScript -Value $scriptBody -Encoding ASCII
    & $FridaExe -p $TargetPid -l $tempScript --runtime=v8
}
finally {
    if (Test-Path $tempScript) {
        Remove-Item $tempScript -Force
    }
}
