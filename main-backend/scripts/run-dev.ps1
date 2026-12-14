# Loads main-backend/.env into the current process and starts Spring Boot.
# Usage (from main-backend/):
#   powershell -ExecutionPolicy Bypass -File .\scripts\run-dev.ps1
#
# This is a development convenience only. In deployment, provide real
# environment variables through your platform's secret manager.

$ErrorActionPreference = 'Stop'
$envFile = Join-Path $PSScriptRoot '..\.env'

if (-not (Test-Path $envFile)) {
    Write-Error "No .env file found at $envFile. Copy .env.example to .env first."
}

Get-Content $envFile | ForEach-Object {
    $line = $_.Trim()
    if ($line -eq '' -or $line.StartsWith('#')) { return }
    $parts = $line -split '=', 2
    if ($parts.Count -ne 2) { return }
    $key = $parts[0].Trim()
    $value = $parts[1].Trim()
    [Environment]::SetEnvironmentVariable($key, $value, 'Process')
}

Write-Host "Loaded environment from $envFile"

# --- Validate the JDBC URL -------------------------------------------------
# Spring Boot needs a JDBC URL with credentials in separate variables.
# Pasting the postgresql:// URI (which embeds user:password@) yields a
# confusing UnknownHostException, so fail fast with a clear message.
if ($env:DATABASE_URL) {
    if (-not $env:DATABASE_URL.StartsWith('jdbc:postgresql://')) {
        Write-Error @"
DATABASE_URL must start with 'jdbc:postgresql://'.
Found: $($env:DATABASE_URL -replace ':[^:@/]+@', ':***@')
Use:   jdbc:postgresql://HOST:5432/postgres?sslmode=require
"@
    }
    if ($env:DATABASE_URL.Contains('@')) {
        Write-Error @"
DATABASE_URL must not contain 'user:password@'.
Found: $($env:DATABASE_URL -replace ':[^:@/]+@', ':***@')
Move the credentials to DATABASE_USERNAME and DATABASE_PASSWORD.
"@
    }
    if (-not $env:DATABASE_USERNAME -or -not $env:DATABASE_PASSWORD) {
        Write-Error "DATABASE_USERNAME and DATABASE_PASSWORD must both be set."
    }
}

# --- Require Java 21 -------------------------------------------------------
# The Maven wrapper uses JAVA_HOME, not the java.exe on PATH. Machines often
# have several JDKs installed with JAVA_HOME pointing at an older one, which
# fails with UnsupportedClassVersionError (class file 65 vs 61). Pick a
# Java 21 home explicitly instead of relying on the ambient JAVA_HOME.
$requiredMajor = 21

function Get-JavaMajorVersion([string]$javaExe) {
    if (-not (Test-Path $javaExe)) { return $null }
    # cmd /c keeps the JVM's stderr out of PowerShell's error stream.
    $output = & cmd /c "`"$javaExe`" -version 2>&1"
    $first = @($output)[0]
    if ($first -match 'version "(\d+)') { return [int]$Matches[1] }
    return $null
}

$candidateHomes = @()
if ($env:JAVA_HOME) { $candidateHomes += $env:JAVA_HOME.TrimEnd('\') }
$candidateHomes += Get-ChildItem -Path @(
    'C:\Program Files\Java',
    'C:\Program Files\Eclipse Adoptium',
    'C:\Program Files\Microsoft',
    'C:\Program Files\Amazon Corretto',
    "$env:LOCALAPPDATA\Programs\Eclipse Adoptium"
) -Directory -Filter 'jdk-21*' -ErrorAction SilentlyContinue |
    Select-Object -ExpandProperty FullName

$javaHome = $null
foreach ($candidate in ($candidateHomes | Select-Object -Unique)) {
    if ((Get-JavaMajorVersion (Join-Path $candidate 'bin\java.exe')) -eq $requiredMajor) {
        $javaHome = $candidate
        break
    }
}

if (-not $javaHome) {
    Write-Error @"
No Java $requiredMajor JDK found.
Current JAVA_HOME: $env:JAVA_HOME

Install a JDK 21 (https://adoptium.net/temurin/releases/?version=21) and either
set JAVA_HOME to it permanently:

  [Environment]::SetEnvironmentVariable('JAVA_HOME','C:\Program Files\Java\jdk-21.0.12.1','User')

or add its path to the candidate list in scripts\run-dev.ps1.
"@
}

$env:JAVA_HOME = $javaHome
$env:PATH = (Join-Path $javaHome 'bin') + ';' + $env:PATH
Write-Host "Using Java $requiredMajor from $javaHome"

Push-Location (Join-Path $PSScriptRoot '..')
try {
    & .\mvnw.cmd spring-boot:run
} finally {
    Pop-Location
}
