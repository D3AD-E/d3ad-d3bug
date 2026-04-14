param(
    [Parameter(Mandatory = $true)]
    [string]$TargetPid,

    [switch]$Watch,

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

$fridaPath = Resolve-FridaExe -Requested $FridaExe

$templatePath = Join-Path $PSScriptRoot "frida\jvm-discovery-template.js"
if (-not (Test-Path $templatePath)) {
    throw "Discovery template not found: $templatePath"
}

$template = Get-Content -Path $templatePath -Raw
$scriptBody = $template.Replace("__WATCH_MODE__", $(if ($Watch) { "true" } else { "false" }))
$tempScript = Join-Path ([System.IO.Path]::GetTempPath()) ("deadd3bug-discovery-" + [System.Guid]::NewGuid().ToString("N") + ".js")

try {
    Set-Content -Path $tempScript -Value $scriptBody -Encoding ASCII
    if ($Watch) {
        & $fridaPath -q -p $TargetPid -l $tempScript --runtime=v8
    }
    else {
        & $fridaPath -q --exit-on-error -t 20 -p $TargetPid -l $tempScript --runtime=v8
    }
}
finally {
    if (Test-Path $tempScript) {
        Remove-Item $tempScript -Force
    }
}
