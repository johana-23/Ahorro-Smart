#Requires -Version 5.1
param(
    [ValidateSet('Supervisor','Spring','Laravel')][string]$Mode = 'Supervisor',
    [string]$RunDir,
    [string]$PhpBin,
    [string]$BashBin
)
$ErrorActionPreference = 'Stop'
$RootDir = Split-Path -Parent $PSScriptRoot
$SpringDir = Join-Path $RootDir 'smart-ahorro-api'

# Workers do not create descendants until the supervisor assigns them to its job.
if ($Mode -ne 'Supervisor') {
    try {
        $deadline = [DateTime]::UtcNow.AddSeconds(30)
        $gate = Join-Path $RunDir ($Mode + '.go')
        while (-not (Test-Path -LiteralPath $gate)) {
            if ([DateTime]::UtcNow -ge $deadline) { throw 'Supervisor no autorizo el inicio.' }
            Start-Sleep -Milliseconds 100
        }
        if ($Mode -eq 'Spring') {
            Set-Location -LiteralPath $SpringDir
            $env:SA_PHP_BIN = $PhpBin
            Remove-Item Env:BASH_ENV -ErrorAction SilentlyContinue
            $runner = (Join-Path $PSScriptRoot 'run-spring-local.sh').Replace('\','/')
            & $BashBin --noprofile --norc $runner
        } else {
            Set-Location -LiteralPath $RootDir
            # Laravel keeps its own .env; do not leak Spring credentials from the parent.
            $vars = @('DB_URL','DB_USERNAME','DB_PASSWORD','DB_DATABASE','DB_HOST','DB_PORT','DB_CONNECTION','DB_SOCKET','SMART_AHORRO_JWT_PRIVATE_KEY','SMART_AHORRO_JWT_PUBLIC_KEY','SMART_AHORRO_WEB_URL','SMART_AHORRO_MAIL_FROM','SMART_AHORRO_ENV_FILE','SPRING_MAIL_HOST','SPRING_MAIL_PORT','SPRING_MAIL_USERNAME','SPRING_MAIL_PASSWORD','SPRING_DATASOURCE_URL','SPRING_DATASOURCE_USERNAME','SPRING_DATASOURCE_PASSWORD')
            foreach ($name in $vars) { Remove-Item "Env:$name" -ErrorAction SilentlyContinue }
            $env:SMART_AHORRO_API_URL = 'http://127.0.0.1:8080'
            $env:APP_URL = 'http://localhost:8000'
            & $PhpBin artisan serve --host=127.0.0.1 --port=8000
        }
        exit $LASTEXITCODE
    } catch { Write-Error $_.Exception.Message -ErrorAction Continue; exit 1 }
}

$RuntimeDir = Join-Path $RootDir '.runtime'
$ActiveFile = Join-Path $RuntimeDir 'active.json'
$Lock = $null
$Job = $null
$Workers = @()
$Readers = @()
$ExitCode = 0
$OwnState = $false
$RunDir = $null

function Find-GitBash {
    $git = Get-Command git.exe -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    $candidates = @()
    if ($git) {
        $base = Split-Path -Parent (Split-Path -Parent $git.Source)
        $candidates += Join-Path $base 'bin\bash.exe'
        $candidates += Join-Path $base 'usr\bin\bash.exe'
    }
    if ($env:ProgramFiles) { $candidates += Join-Path $env:ProgramFiles 'Git\bin\bash.exe' }
    if ($env:LOCALAPPDATA) { $candidates += Join-Path $env:LOCALAPPDATA 'Programs\Git\bin\bash.exe' }
    foreach ($candidate in $candidates) {
        if (Test-Path -LiteralPath $candidate -PathType Leaf) { return $candidate }
    }
    throw 'No se encontro Git Bash. Instala Git for Windows o configura Git en PATH.'
}
function Assert-PortFree([int]$Port) {
    $listeners = Get-NetTCPConnection -State Listen -ErrorAction Stop | Where-Object LocalPort -eq $Port
    if ($listeners) { throw "Puerto $Port ocupado. Deten manualmente el servicio correspondiente; no se cerrara ningun proceso ajeno." }
}
function Show-Logs {
    foreach ($entry in $Readers) {
        $entry.Reader.DiscardBufferedData()
        # Read only bytes appended since last poll, including output without a final newline.
        $chunk = $entry.Reader.ReadToEnd()
        if ($chunk) {
            foreach ($line in ($chunk -split '\r?\n')) {
                if ($line) { Write-Host "[$($entry.Tag)] $line" }
            }
        }
    }
}
function Start-Worker([string]$Kind) {
    $stdout = Join-Path $RunDir ($Kind + '.out.log')
    $stderr = Join-Path $RunDir ($Kind + '.err.log')
    $arguments = '-NoProfile -NonInteractive -ExecutionPolicy Bypass -File "{0}" -Mode {1} -RunDir "{2}" -PhpBin "{3}" -BashBin "{4}"' -f $PSCommandPath,$Kind,$RunDir,$PhpBin,$BashBin
    $proc = Start-Process -FilePath (Join-Path $PSHOME 'powershell.exe') -ArgumentList $arguments -WorkingDirectory $RootDir -NoNewWindow -RedirectStandardOutput $stdout -RedirectStandardError $stderr -PassThru
    try { $Job.Add($proc) } catch {
        # The gate is still closed; this worker has not launched any service.
        if (-not $proc.HasExited) { $proc.Kill() }
        throw
    }
    $script:Workers += $proc
    foreach ($path in @($stdout,$stderr)) {
        $stream = [IO.File]::Open($path,[IO.FileMode]::Open,[IO.FileAccess]::Read,[IO.FileShare]::ReadWrite)
        $reader = [IO.StreamReader]::new($stream,[Text.Encoding]::UTF8)
        $script:Readers += [pscustomobject]@{Tag=$Kind;Reader=$reader}
    }
    New-Item -ItemType File -Path (Join-Path $RunDir ($Kind + '.go')) | Out-Null
    return $proc
}
function Assert-Running {
    foreach ($worker in $Workers) {
        if ($worker.HasExited) { Show-Logs; throw "Un servicio finalizo (codigo $($worker.ExitCode)). Revisa sus logs." }
    }
}
function Test-StopRequested { return (Test-Path -LiteralPath (Join-Path $RunDir 'stop.request')) }
function Wait-Healthy([string]$Url,[int]$Seconds,[bool]$Spring) {
    $deadline = [DateTime]::UtcNow.AddSeconds($Seconds)
    while ([DateTime]::UtcNow -lt $deadline) {
        if (Test-StopRequested) { throw [OperationCanceledException]::new('Detencion solicitada.') }
        Show-Logs
        Assert-Running
        try {
            $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 3 -MaximumRedirection 0 -ErrorAction Stop
            if ($response.StatusCode -eq 200) {
                if (-not $Spring) { return }
                $body = $response.Content | ConvertFrom-Json
                if ($body.status -eq 'UP' -and $body.service -eq 'smart-ahorro-api') { return }
            }
        } catch { }
        Start-Sleep -Milliseconds 700
    }
    throw "No respondio la comprobacion HTTP $Url dentro del plazo."
}

try {
    Write-Host '=== SMART AHORRO | Laravel + Spring Boot ===' -ForegroundColor Cyan
    New-Item -ItemType Directory -Force -Path $RuntimeDir | Out-Null
    # Exclusive lock is released by Windows even if the supervisor crashes.
    try { $Lock = [IO.File]::Open((Join-Path $RuntimeDir 'orchestrator.lock'),[IO.FileMode]::OpenOrCreate,[IO.FileAccess]::ReadWrite,[IO.FileShare]::None) }
    catch { throw 'Ya existe un orquestador activo o no se pudo obtener el bloqueo local.' }
    $OwnState = $true
    Assert-PortFree 8000
    Assert-PortFree 8080
    foreach ($path in @('artisan','.env','vendor\autoload.php','smart-ahorro-api\pom.xml','smart-ahorro-api\mvnw','scripts\run-spring-local.sh')) {
        if (-not (Test-Path -LiteralPath (Join-Path $RootDir $path) -PathType Leaf)) { throw "Falta el archivo $path. Revisa la instalacion local." }
    }
    if (Test-Path -LiteralPath (Join-Path $RootDir 'bootstrap\cache\config.php')) { throw 'Configuracion Laravel en cache. Ejecuta php artisan config:clear y vuelve a iniciar.' }
    $envText = Get-Content -LiteralPath (Join-Path $RootDir '.env') -Raw
    $key = [regex]::Match($envText,'(?m)^[ \t]*APP_KEY[ \t]*=[ \t]*([^\r\n]*)').Groups[1].Value.Trim().Trim('"').Trim("'")
    if (-not $key -or $key.StartsWith('#')) { throw 'APP_KEY falta en .env de Laravel. No se generara ni reemplazara automaticamente.' }
    Remove-Variable envText,key
    $php = Get-Command php.exe -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($php) { $PhpBin = $php.Source }
    elseif (Test-Path 'C:\xampp\php\php.exe') { $PhpBin = 'C:\xampp\php\php.exe' }
    else { throw 'No se encontro php.exe. Configura PHP en PATH.' }
    $BashBin = Find-GitBash
    Write-Host '[OK] PHP, Git Bash, archivos del proyecto y puertos disponibles.' -ForegroundColor Green

    # A Windows Job Object owns ONLY the processes launched by this supervisor.
    # Closing its handle terminates the members, including descendants.
    Add-Type -TypeDefinition @'
using System;
using System.ComponentModel;
using System.Diagnostics;
using System.Runtime.InteropServices;
public sealed class SmartAhorroProcessJob : IDisposable {
    [StructLayout(LayoutKind.Sequential)] struct Basic {
        public long PerProcessUserTimeLimit, PerJobUserTimeLimit;
        public uint LimitFlags;
        public UIntPtr MinimumWorkingSetSize, MaximumWorkingSetSize;
        public uint ActiveProcessLimit;
        public UIntPtr Affinity;
        public uint PriorityClass, SchedulingClass;
    }
    [StructLayout(LayoutKind.Sequential)] struct Io {
        public ulong ReadOperationCount, WriteOperationCount, OtherOperationCount;
        public ulong ReadTransferCount, WriteTransferCount, OtherTransferCount;
    }
    [StructLayout(LayoutKind.Sequential)] struct Extended {
        public Basic BasicLimitInformation;
        public Io IoInfo;
        public UIntPtr ProcessMemoryLimit, JobMemoryLimit, PeakProcessMemoryUsed, PeakJobMemoryUsed;
    }
    [DllImport("kernel32.dll", CharSet=CharSet.Unicode, SetLastError=true)] static extern IntPtr CreateJobObject(IntPtr attributes, string name);
    [DllImport("kernel32.dll", SetLastError=true)] [return:MarshalAs(UnmanagedType.Bool)] static extern bool SetInformationJobObject(IntPtr job, int infoClass, ref Extended info, uint size);
    [DllImport("kernel32.dll", SetLastError=true)] [return:MarshalAs(UnmanagedType.Bool)] static extern bool AssignProcessToJobObject(IntPtr job, IntPtr process);
    [DllImport("kernel32.dll", SetLastError=true)] [return:MarshalAs(UnmanagedType.Bool)] static extern bool CloseHandle(IntPtr handle);
    IntPtr handle;
    public SmartAhorroProcessJob() {
        handle=CreateJobObject(IntPtr.Zero,null);
        if(handle==IntPtr.Zero) throw new Win32Exception(Marshal.GetLastWin32Error());
        Extended e=new Extended(); e.BasicLimitInformation.LimitFlags=0x2000;
        if(!SetInformationJobObject(handle,9,ref e,(uint)Marshal.SizeOf(typeof(Extended)))) {
            int error=Marshal.GetLastWin32Error(); CloseHandle(handle); handle=IntPtr.Zero; throw new Win32Exception(error);
        }
    }
    public void Add(Process p) { if(!AssignProcessToJobObject(handle,p.Handle)) throw new Win32Exception(Marshal.GetLastWin32Error()); }
    public void Dispose() { if(handle!=IntPtr.Zero) { if(!CloseHandle(handle)) throw new Win32Exception(Marshal.GetLastWin32Error()); handle=IntPtr.Zero; } }
}
'@
    $Job = New-Object SmartAhorroProcessJob
    $runId = [Guid]::NewGuid().ToString('N')
    $RunDir = Join-Path $RuntimeDir $runId
    New-Item -ItemType Directory -Path $RunDir | Out-Null
    $state = @{runId=$runId; supervisorPid=$PID; startTicks=(Get-Process -Id $PID).StartTime.ToUniversalTime().Ticks.ToString()}
    $temp = Join-Path $RunDir 'active.tmp'
    $state | ConvertTo-Json | Set-Content -LiteralPath $temp -Encoding UTF8
    if (Test-Path -LiteralPath $ActiveFile) { Remove-Item -LiteralPath $ActiveFile -Force }
    Move-Item -LiteralPath $temp -Destination $ActiveFile

    Write-Host '[INFO] Iniciando Spring Boot...' -ForegroundColor Cyan
    $spring = Start-Worker 'Spring'
    Wait-Healthy 'http://127.0.0.1:8080/api/v1/health' 180 $true
    Write-Host '[OK] Spring Boot responde correctamente.' -ForegroundColor Green
    Assert-PortFree 8000
    Write-Host '[INFO] Iniciando Laravel...' -ForegroundColor Cyan
    $laravel = Start-Worker 'Laravel'
    Wait-Healthy 'http://127.0.0.1:8000/up' 45 $false
    Write-Host '[OK] Laravel responde correctamente.' -ForegroundColor Green
    Write-Host 'Web: http://localhost:8000 | API: http://127.0.0.1:8080/api/v1/health' -ForegroundColor Green
    Write-Host 'Ctrl+C o stop.bat para detener solamente esta ejecucion.'
    while (-not (Test-StopRequested)) {
        Show-Logs
        Assert-Running
        Start-Sleep -Milliseconds 700
    }
} catch [OperationCanceledException] {
    Write-Host '[INFO] Detencion solicitada.'
} catch {
    Write-Host "[ERROR] $($_.Exception.Message)" -ForegroundColor Red
    $ExitCode = 1
} finally {
    if ($Job) {
        Write-Host '[CIERRE] Finalizando los procesos propios del entorno local...' -ForegroundColor Yellow
        try { $Job.Dispose() } catch { Write-Host '[ERROR] No se pudo cerrar el grupo de procesos.' -ForegroundColor Red; $ExitCode=1 }
    }
    foreach ($worker in $Workers) {
        try { if (-not $worker.WaitForExit(10000)) { $ExitCode=1; Write-Host '[ERROR] Un proceso no confirmo su cierre.' -ForegroundColor Red } } catch { $ExitCode=1 }
        $worker.Dispose()
    }
    try { Show-Logs } catch { }
    foreach ($entry in $Readers) { $entry.Reader.Dispose() }
    if ($OwnState -and (Test-Path -LiteralPath $ActiveFile)) { Remove-Item -LiteralPath $ActiveFile -Force -ErrorAction SilentlyContinue }
    if ($Lock) { $Lock.Dispose() }
    if ($RunDir) { Write-Host "Logs locales: $RunDir" }
}
exit $ExitCode
