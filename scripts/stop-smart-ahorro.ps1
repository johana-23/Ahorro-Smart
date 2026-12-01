#Requires -Version 5.1
$ErrorActionPreference = 'Stop'
$RootDir = Split-Path -Parent $PSScriptRoot
$RuntimeDir = Join-Path $RootDir '.runtime'
$ActiveFile = Join-Path $RuntimeDir 'active.json'
function Test-Supervisor($State) {
    $p = Get-Process -Id ([int]$State.supervisorPid) -ErrorAction SilentlyContinue
    if (-not $p) { return $false }
    try { return ($p.StartTime.ToUniversalTime().Ticks.ToString() -eq [string]$State.startTicks) }
    catch { return $false }
}
try {
    if (-not (Test-Path -LiteralPath $ActiveFile)) {
        Write-Host '[INFO] No hay una ejecucion registrada del nuevo orquestador. No se cerrara ningun proceso por puerto.'
        exit 0
    }
    $state = Get-Content -LiteralPath $ActiveFile -Raw | ConvertFrom-Json
    if ([string]$state.runId -notmatch '^[a-f0-9]{32}$') { throw 'Registro local invalido.' }
    if (-not (Test-Supervisor $state)) {
        Write-Host '[INFO] El supervisor registrado ya no esta activo. No se cerrara ningun proceso.'
        exit 0
    }
    $dir = Join-Path $RuntimeDir ([string]$state.runId)
    if (-not (Test-Path -LiteralPath $dir -PathType Container)) { throw 'No existe el directorio de ejecucion registrado.' }
    New-Item -ItemType File -Path (Join-Path $dir 'stop.request') -Force | Out-Null
    Write-Host '[INFO] Solicitud de detencion enviada al supervisor.'
    $deadline = [DateTime]::UtcNow.AddSeconds(30)
    while ([DateTime]::UtcNow -lt $deadline) {
        if (-not (Test-Supervisor $state)) { Write-Host '[OK] Supervisor finalizado.' -ForegroundColor Green; exit 0 }
        Start-Sleep -Milliseconds 300
    }
    throw 'El supervisor aun no confirma el cierre. Revisa la terminal de inicio. No se forzara el cierre de procesos ajenos.'
} catch {
    Write-Host "[ERROR] $($_.Exception.Message)" -ForegroundColor Red
    exit 1
}
