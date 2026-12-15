# Provision another private room. Only the verifier goes to Vercel.
$ErrorActionPreference='Stop'
$private=New-Item -ItemType Directory -Force (Join-Path $PSScriptRoot '..\work\rooms')
$bytes=New-Object byte[] 16
$rng=[Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$rng.Dispose()
function Format-HexValue([byte[]]$value){[BitConverter]::ToString($value).Replace('-','').ToLowerInvariant()}
function Get-TextDigest([string]$value){
    $hash=[Security.Cryptography.SHA256]::Create()
    try{Format-HexValue ($hash.ComputeHash([Text.Encoding]::UTF8.GetBytes($value)))}finally{$hash.Dispose()}
}
$code=Format-HexValue $bytes
$verifier=Get-TextDigest (Get-TextDigest "room:$code")
$file=Join-Path $private "$($verifier.Substring(0,12)).txt"
[IO.File]::WriteAllText($file,$code)
Write-Output "Private code saved locally in $file"
Write-Output "Append this verifier to the server ROOMS list and redeploy"
Write-Output $verifier
