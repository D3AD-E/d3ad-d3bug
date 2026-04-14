param(
    [Parameter(Mandatory = $true)]
    [string]$TargetPid,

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

$FridaExe = Resolve-FridaExe -Requested $FridaExe
$scriptPath = Join-Path $PSScriptRoot "frida\force-open-template.js"
if (-not (Test-Path $scriptPath)) {
    throw "Force-open script not found: $scriptPath"
}

& $FridaExe -q --exit-on-error -t 20 -p $TargetPid -l $scriptPath --runtime=v8
