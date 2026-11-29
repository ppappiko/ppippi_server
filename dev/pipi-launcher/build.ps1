# 삐삐서버 런처 빌드 스크립트 (PowerShell 5.1)
#   powershell -ExecutionPolicy Bypass -File build.ps1            -> dist\PipiLauncher.exe
#   powershell -ExecutionPolicy Bypass -File build.ps1 -Desktop   -> 바탕화면에도 복사
param([switch]$Desktop)

$ErrorActionPreference = 'Stop'
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $here

# 아이콘이 없으면 node 로 생성 (node 가 없으면 아이콘 없이 빌드)
if (-not (Test-Path "$here\assets\icon.ico")) {
    if (Get-Command node -ErrorAction SilentlyContinue) {
        & node "$here\tools\make-icon.mjs"
        if ($LASTEXITCODE -ne 0) { Write-Warning "아이콘 생성 실패 - 아이콘 없이 빌드합니다." }
    }
}

& dotnet build "$here\PipiLauncher.csproj" -c Release -nologo -v minimal
if ($LASTEXITCODE -ne 0) { throw "빌드 실패 (dotnet build exit $LASTEXITCODE)" }

$exe = "$here\bin\Release\net48\PipiLauncher.exe"
if (-not (Test-Path $exe)) { throw "빌드 결과물이 없습니다: $exe" }

$dist = "$here\dist"
New-Item -ItemType Directory -Force $dist | Out-Null
Copy-Item $exe "$dist\PipiLauncher.exe" -Force   # dist\manifest.json 등 다른 파일은 그대로 둔다

$size = [math]::Round((Get-Item "$dist\PipiLauncher.exe").Length / 1KB, 1)
Write-Host "완료: $dist\PipiLauncher.exe ($size KB)"

if ($Desktop) {
    $d = Join-Path ([Environment]::GetFolderPath('Desktop')) 'PipiLauncher.exe'
    Copy-Item "$dist\PipiLauncher.exe" $d -Force
    Write-Host "바탕화면에 복사: $d"
}
