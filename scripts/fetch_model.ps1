# Downloads the real SOS model over the Git LFS pointer and verifies it.
$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"   # the progress bar makes large downloads very slow
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$dest = Join-Path (Split-Path $PSScriptRoot -Parent) "app\src\main\assets\model.onnx"
$url  = "https://media.githubusercontent.com/media/sinchanabm-ux/cycloneconnect/main/app/src/main/assets/model.onnx"
$sha  = "b0389075c398510ed6d2878e4ab48dcc0d3cca9b04b981e4448c28dafd3c8b4c"

if ((Test-Path -LiteralPath $dest) -and (Get-FileHash -LiteralPath $dest).Hash -eq $sha) {
    Write-Host "model.onnx is already correct."; exit 0
}
Write-Host "Downloading model.onnx (about 268 MB), please wait..."
$part = "$dest.part"
Invoke-WebRequest -Uri $url -OutFile $part -UseBasicParsing
if ((Get-FileHash -LiteralPath $part).Hash -ne $sha) {
    Remove-Item -LiteralPath $part
    throw "Checksum mismatch. Nothing was changed."
}
Move-Item -LiteralPath $part -Destination $dest -Force
Write-Host "Done."
