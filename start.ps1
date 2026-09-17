$ErrorActionPreference = 'Stop'

docker info *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host 'Docker Engine 未运行，请先启动或修复 Docker Desktop。' -ForegroundColor Red
    exit 1
}

$previousHttpProxy = $env:HTTP_PROXY
$previousHttpsProxy = $env:HTTPS_PROXY
try {
    # Docker's Windows build client does not automatically adopt the system proxy.
    # Reuse an already configured local proxy for this command only.
    $proxy = Get-ItemProperty -LiteralPath 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Internet Settings' -ErrorAction SilentlyContinue
    if ($proxy.ProxyEnable -eq 1 -and $proxy.ProxyServer -match '^(127\.0\.0\.1|localhost):\d+$') {
        if (-not $env:HTTP_PROXY) { $env:HTTP_PROXY = "http://$($proxy.ProxyServer)" }
        if (-not $env:HTTPS_PROXY) { $env:HTTPS_PROXY = "http://$($proxy.ProxyServer)" }
    }
    docker compose up --build
    $composeExitCode = $LASTEXITCODE
} finally {
    $env:HTTP_PROXY = $previousHttpProxy
    $env:HTTPS_PROXY = $previousHttpsProxy
}
exit $composeExitCode
