$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

$listener = Get-NetTCPConnection -LocalPort 7070 -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
if ($listener) {
    $process = Get-Process -Id $listener.OwningProcess -ErrorAction SilentlyContinue
    $processName = if ($process) { $process.ProcessName } else { 'unknown process' }
    Write-Error "Port 7070 is already in use by PID $($listener.OwningProcess) ($processName). Stop the existing app with Ctrl+C, then run this launcher again."
    exit 1
}

if ([string]::IsNullOrWhiteSpace($env:CAMPUS_GIGS_DB_URL)) {
    $env:CAMPUS_GIGS_DB_URL = 'jdbc:sqlserver://localhost:1433;databaseName=CampusGigs;encrypt=true;trustServerCertificate=true'
}
if ([string]::IsNullOrWhiteSpace($env:CAMPUS_GIGS_DB_USER)) {
    $env:CAMPUS_GIGS_DB_USER = 'campusgigs'
}
if ([string]::IsNullOrWhiteSpace($env:CAMPUS_GIGS_DB_PASSWORD)) {
    $securePassword = Read-Host 'SQL Server password' -AsSecureString
    $passwordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
    try {
        $env:CAMPUS_GIGS_DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPointer)
    }
    finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPointer)
    }
}

Write-Host 'Building Campus Gigs...'
& .\mvnw.cmd -q package
if ($LASTEXITCODE -ne 0) {
    Write-Error "Build failed with exit code $LASTEXITCODE."
    exit $LASTEXITCODE
}

Write-Host 'Starting Campus Gigs at http://localhost:7070'
& java -jar .\target\campus-gigs.jar
exit $LASTEXITCODE
