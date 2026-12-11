# Levanta MariaDB + backend + frontend en Docker.
# La primera vez crea .env a partir de .env.example con claves aleatorias.
# Uso:  .\iniciar.ps1        (desde la carpeta del proyecto)

$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

function New-ClaveAleatoria([int]$bytes) {
    $buffer = New-Object byte[] $bytes
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($buffer)
    ($buffer | ForEach-Object { $_.ToString('x2') }) -join ''
}

if (-not (Test-Path '.env')) {
    $texto = Get-Content '.env.example' -Raw -Encoding UTF8
    $texto = $texto -replace '(?m)^DB_CLAVE=.*$',      "DB_CLAVE=$(New-ClaveAleatoria 16)"
    $texto = $texto -replace '(?m)^DB_CLAVE_ROOT=.*$', "DB_CLAVE_ROOT=$(New-ClaveAleatoria 16)"
    $texto = $texto -replace '(?m)^JWT_SECRET=.*$',    "JWT_SECRET=$(New-ClaveAleatoria 32)"
    [IO.File]::WriteAllText((Join-Path $PSScriptRoot '.env'), $texto, (New-Object Text.UTF8Encoding $false))
    Write-Host 'Se creó .env con claves aleatorias.'
}

docker compose --profile app up -d --build
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$puerto = ((Get-Content '.env' | Where-Object { $_ -match '^WEB_PUERTO=' }) -replace '^WEB_PUERTO=', '')
if (-not $puerto) { $puerto = '8081' }
Write-Host ""
Write-Host "Listo. Abre http://localhost:$puerto y crea tu usuario en 'Registro'."
