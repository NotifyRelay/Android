# 生成本地测试签名证书（与 Visual Studio 的临时证书同口径）。
#
# 只在首次准备开发环境时运行一次：之后所有本地构建都用同一份证书，
# 已安装的 MSIX 才能被新构建覆盖升级。Subject 必须与清单的 Publisher 一致。
#
# 用法：pwsh -File generate-test-cert.ps1 [-Force]
param(
    [switch]$Force
)

$ErrorActionPreference = 'Stop'
$targetDir = 'C:\Users\Public\NotifyRelay'
$pfxPath = Join-Path $targetDir 'NotifyRelayTest.pfx'
$cerPath = Join-Path $targetDir 'NotifyRelayTest.cer'
$password = 'NotifyRelayTest'

if ((Test-Path $pfxPath) -and -not $Force) {
    Write-Host "[跳过] 测试证书已存在: $pfxPath"
    exit 0
}

New-Item -ItemType Directory -Force -Path $targetDir | Out-Null

$cert = New-SelfSignedCertificate `
    -Type CodeSigningCert `
    -Subject 'CN=NotifyRelay' `
    -KeyUsage DigitalSignature `
    -KeyExportPolicy Exportable `
    -FriendlyName 'NotifyRelay MSIX Test' `
    -CertStoreLocation 'Cert:\CurrentUser\My' `
    -TextExtension @('2.5.29.37={text}1.3.6.1.5.5.7.3.3') `
    -NotAfter (Get-Date).AddYears(5)

$secure = ConvertTo-SecureString -String $password -Force -AsPlainText
Export-PfxCertificate -Cert $cert -FilePath $pfxPath -Password $secure | Out-Null
Export-Certificate -Cert $cert -FilePath $cerPath | Out-Null

Write-Host "[完成] PFX: $pfxPath"
Write-Host "[完成] CER: $cerPath"
Write-Host ''
Write-Host '安装 MSIX 前需把 CER 导入「受信任的根证书颁发机构」（当前用户）：'
Write-Host "  Import-Certificate -FilePath '$cerPath' -CertStoreLocation 'Cert:\CurrentUser\Root'"
