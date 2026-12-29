# ARAM Database Backup Script
# Usage:
#   .\scripts\backup_database.ps1
# Optional env vars:
#   ARAM_BACKUP_DIR, DB_HOST, DB_PORT, DB_NAME, DB_USERNAME, DB_PASSWORD
#   ARAM_DOCKER_MYSQL_CONTAINER, ARAM_API_BASE_URL, ARAM_BACKUP_EMAIL, ARAM_BACKUP_PASSWORD
param(
    [string]$BackupDir = $(if ($env:ARAM_BACKUP_DIR) { $env:ARAM_BACKUP_DIR } else { Join-Path $PSScriptRoot "..\backups" }),
    [string]$DbHost = $(if ($env:DB_HOST) { $env:DB_HOST } else { "localhost" }),
    [int]$DbPort = $(if ($env:DB_PORT) { [int]$env:DB_PORT } else { 3307 }),
    [string]$DbName = $(if ($env:DB_NAME) { $env:DB_NAME } else { "aram_db" }),
    [string]$DbUser = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "root" }),
    [string]$DbPassword = $env:DB_PASSWORD,
    [string]$DockerContainer = $(if ($env:ARAM_DOCKER_MYSQL_CONTAINER) { $env:ARAM_DOCKER_MYSQL_CONTAINER } else { "aram-mysql" }),
    [string]$ApiBaseUrl = $(if ($env:ARAM_API_BASE_URL) { $env:ARAM_API_BASE_URL } else { "http://localhost:8082" })
)

$ErrorActionPreference = "Stop"

if (!(Test-Path $BackupDir)) {
    New-Item -ItemType Directory -Path $BackupDir -Force | Out-Null
}
$resolvedBackupDir = (Resolve-Path $BackupDir).Path

$timestamp = (Get-Date).ToString("yyyyMMdd_HHmmss")
$mysqlBackupFile = Join-Path $resolvedBackupDir "aram_db_backup_$timestamp.sql"

Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "  ARAM DATABASE BACKUP UTILITY ($timestamp) " -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan

# 1. Prefer local mysqldump if installed
$mysqldumpPath = (Get-Command mysqldump -ErrorAction SilentlyContinue).Source
if ($mysqldumpPath) {
    Write-Host "[1] Running local mysqldump ($DbHost`:$DbPort/$DbName)..." -ForegroundColor Yellow
    $argsList = @("-h", $DbHost, "-P", "$DbPort", "-u", $DbUser, "--single-transaction", "--routines", "--triggers", $DbName, "--result-file=$mysqlBackupFile")
    if ($DbPassword) {
        $env:MYSQL_PWD = $DbPassword
    }
    try {
        & $mysqldumpPath @argsList
        if ($LASTEXITCODE -eq 0 -and (Test-Path $mysqlBackupFile) -and (Get-Item $mysqlBackupFile).Length -gt 0) {
            Write-Host "    -> [SUCCESS] MySQL backup created: $mysqlBackupFile" -ForegroundColor Green
            exit 0
        }
        throw "mysqldump exited with code $LASTEXITCODE"
    } finally {
        Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
    }
}

# 2. Fallback to mysqldump inside running Docker MySQL container
$dockerPath = (Get-Command docker -ErrorAction SilentlyContinue).Source
if ($dockerPath) {
    $running = & $dockerPath ps --filter "name=^/$DockerContainer$" --format "{{.Names}}" 2>$null
    if ($running -eq $DockerContainer) {
        Write-Host "[2] Running mysqldump inside Docker container '$DockerContainer'..." -ForegroundColor Yellow
        $execArgs = @("exec")
        if ($DbPassword) {
            $execArgs += @("-e", "MYSQL_PWD=$DbPassword")
        }
        $execArgs += @($DockerContainer, "mysqldump", "-u", $DbUser, "--single-transaction", "--routines", "--triggers", $DbName)
        & $dockerPath @execArgs | Out-File -FilePath $mysqlBackupFile -Encoding utf8
        if ($LASTEXITCODE -eq 0 -and (Test-Path $mysqlBackupFile) -and (Get-Item $mysqlBackupFile).Length -gt 0) {
            Write-Host "    -> [SUCCESS] Docker MySQL backup created: $mysqlBackupFile" -ForegroundColor Green
            exit 0
        }
        Write-Warning "Docker mysqldump failed (exit code $LASTEXITCODE)."
    }
}

# 3. Optional authenticated REST snapshot (only when credentials are supplied via env vars)
$backupEmail = $env:ARAM_BACKUP_EMAIL
$backupPassword = $env:ARAM_BACKUP_PASSWORD
if ($backupEmail -and $backupPassword) {
    Write-Host "[3] Generating authenticated REST entity snapshot from $ApiBaseUrl..." -ForegroundColor Yellow
    $headers = @{ "Content-Type" = "application/json" }
    $adminLogin = @{ username = $backupEmail; password = $backupPassword } | ConvertTo-Json
    $authRes = Invoke-RestMethod -Uri "$ApiBaseUrl/api/auth/login" -Method Post -Headers $headers -Body $adminLogin
    $authHeader = @{ "Authorization" = "Bearer $($authRes.accessToken)" }

    $users = Invoke-RestMethod -Uri "$ApiBaseUrl/api/admin/users" -Method Get -Headers $authHeader
    $complaints = Invoke-RestMethod -Uri "$ApiBaseUrl/api/admin/complaints" -Method Get -Headers $authHeader
    $authorities = Invoke-RestMethod -Uri "$ApiBaseUrl/api/authorities" -Method Get -Headers $authHeader

    $snapshot = @{
        timestamp = $timestamp
        usersCount = @($users).Count
        complaintsCount = @($complaints).Count
        authoritiesCount = @($authorities).Count
        users = $users
        complaints = $complaints
        authorities = $authorities
    }

    $jsonBackup = Join-Path $resolvedBackupDir "aram_db_snapshot_$timestamp.json"
    $snapshot | ConvertTo-Json -Depth 10 | Out-File -FilePath $jsonBackup -Encoding utf8
    Write-Host "    -> [SUCCESS] REST Database Snapshot created: $jsonBackup" -ForegroundColor Green
    exit 0
}

Write-Error "No backup method available. Install mysqldump, start Docker container '$DockerContainer', or set ARAM_BACKUP_EMAIL and ARAM_BACKUP_PASSWORD."
exit 1
