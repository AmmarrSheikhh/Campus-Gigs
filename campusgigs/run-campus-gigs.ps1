$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$appUrl = 'http://localhost:7070'

$listener = Get-NetTCPConnection -LocalPort 7070 -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
if ($listener) {
    $process = Get-Process -Id $listener.OwningProcess -ErrorAction SilentlyContinue
    $processName = if ($process) { $process.ProcessName } else { 'unknown process' }
    try {
        $response = Invoke-WebRequest -Uri $appUrl -UseBasicParsing -TimeoutSec 3
        if ($response.StatusCode -eq 200) {
            Write-Host "Campus Gigs is already running (PID $($listener.OwningProcess)). Opening $appUrl"
            Start-Process $appUrl
            exit 0
        }
        $listenerError = "HTTP $($response.StatusCode)"
    }
    catch {
        $listenerError = $_.Exception.Message
    }
    # An old Campus Gigs copy breaks when its jar is rebuilt underneath it; replace it automatically.
    $commandLine = (Get-CimInstance Win32_Process -Filter "ProcessId=$($listener.OwningProcess)" -ErrorAction SilentlyContinue).CommandLine
    if ($processName -eq 'java' -and $commandLine -like '*campus-gigs.jar*') {
        Write-Host "Stopping an old, unhealthy Campus Gigs (PID $($listener.OwningProcess): $listenerError)..."
        Stop-Process -Id $listener.OwningProcess -Force
        Start-Sleep -Seconds 1
    }
    else {
        Write-Error "Port 7070 is occupied by PID $($listener.OwningProcess) ($processName), but it isn't Campus Gigs or isn't healthy ($listenerError). Stop that program, then run this launcher again."
        exit 1
    }
}

# Windows only hands saved (User/Machine) variables to programs started after they were saved,
# so a terminal opened earlier (e.g. inside VS Code) may not see them. Read them directly.
foreach ($name in 'CAMPUS_GIGS_DB_URL', 'CAMPUS_GIGS_DB_USER', 'CAMPUS_GIGS_DB_PASSWORD') {
    if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($name, 'Process'))) {
        foreach ($scope in 'User', 'Machine') {
            $saved = [Environment]::GetEnvironmentVariable($name, $scope)
            if (-not [string]::IsNullOrWhiteSpace($saved)) {
                [Environment]::SetEnvironmentVariable($name, $saved, 'Process')
                break
            }
        }
    }
}

if ([string]::IsNullOrWhiteSpace($env:CAMPUS_GIGS_DB_URL)) {
    $env:CAMPUS_GIGS_DB_URL = 'jdbc:postgresql://localhost:5432/campusgigs'
}
if ([string]::IsNullOrWhiteSpace($env:CAMPUS_GIGS_DB_USER)) {
    $env:CAMPUS_GIGS_DB_USER = 'campusgigs'
}
if ([string]::IsNullOrWhiteSpace($env:CAMPUS_GIGS_DB_PASSWORD)) {
    $securePassword = Read-Host 'PostgreSQL password' -AsSecureString
    $passwordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
    try {
        $env:CAMPUS_GIGS_DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPointer)
    }
    finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPointer)
    }
}

Write-Host 'Building Campus Gigs...'
# Tests are skipped here to keep startup fast; run them with: mvnw.cmd clean verify
& .\mvnw.cmd -q -DskipTests package
if ($LASTEXITCODE -ne 0) {
    Write-Error "Build failed with exit code $LASTEXITCODE."
    exit $LASTEXITCODE
}

Write-Host "Starting Campus Gigs at $appUrl"
$jarPath = Join-Path $PSScriptRoot 'target\campus-gigs.jar'
$javaArguments = '-jar "' + $jarPath + '"'
$javaProcess = Start-Process -FilePath 'java' -ArgumentList $javaArguments -WorkingDirectory $PSScriptRoot -NoNewWindow -PassThru
$startupDeadline = (Get-Date).AddSeconds(45)
$lastCheck = 'The server did not respond yet.'
$ready = $false

while ((Get-Date) -lt $startupDeadline) {
    $javaProcess.Refresh()
    if ($javaProcess.HasExited) {
        Write-Error ("Campus Gigs exited during startup (code $($javaProcess.ExitCode)). Check the PostgreSQL login and startup output above. " +
            "If it says 'password authentication failed', the password is for the 'campusgigs' database user " +
            "(saved as CAMPUS_GIGS_DB_PASSWORD), not the 'postgres' superuser.")
        exit $javaProcess.ExitCode
    }

    try {
        $response = Invoke-WebRequest -Uri $appUrl -UseBasicParsing -TimeoutSec 2
        if ($response.StatusCode -eq 200) {
            $ready = $true
            break
        }
        $lastCheck = "HTTP $($response.StatusCode)"
    }
    catch {
        $lastCheck = $_.Exception.Message
    }
    Start-Sleep -Seconds 1
}

if (-not $ready) {
    Write-Error "Campus Gigs did not become ready within 45 seconds. Last check: $lastCheck"
    exit 1
}

Write-Host "Campus Gigs is ready. Opening $appUrl"
Start-Process $appUrl
$javaProcess.WaitForExit()
exit $javaProcess.ExitCode
