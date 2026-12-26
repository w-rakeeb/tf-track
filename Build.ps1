param([string]$Sdk=$env:ANDROID_HOME,[string]$Jdk=$env:JAVA_HOME)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
if(!$Sdk){$Sdk=$env:ANDROID_SDK_ROOT}
if(!$Sdk){$Sdk=Join-Path $env:LOCALAPPDATA 'Android\Sdk'}
if(!$Jdk){$Jdk=Split-Path (Split-Path (Get-Command javac.exe -ErrorAction Stop).Source)}
$env:JAVA_HOME=$Jdk
$env:Path="$Jdk\bin;$env:Path"
$tools="$Sdk\build-tools\36.0.0"
$android="$Sdk\platforms\android-37.0\android.jar"
$work=New-Item -ItemType Directory -Force work
$env:TEMP=$env:TMP=$work.FullName
$out=New-Item -ItemType Directory -Force release
$build=New-Item -ItemType Directory -Path "$work\build-$([DateTime]::Now.Ticks)"
$gen=New-Item -ItemType Directory "$build\gen"
$classes=New-Item -ItemType Directory "$build\classes"
$test=New-Item -ItemType Directory "$build\test"
function Invoke-Checked($program,[string[]]$arguments){
    & $program @arguments
    if($LASTEXITCODE -ne 0){throw "$program exited with $LASTEXITCODE"}
}
Invoke-Checked "$tools\aapt2.exe" @('compile','--dir','source\res','-o',"$build\res.zip")
# The OCR engine and crop UI are identical offline assets on Android and web.
$bundle=New-Item -ItemType Directory "$build\assets"
Copy-Item -Path 'source\assets\*' -Destination $bundle.FullName
Invoke-Checked "$tools\aapt2.exe" @('link','-I',$android,'--manifest','source\AndroidManifest.xml','-A',$bundle.FullName,'--java',$gen.FullName,'-o',"$build\app.apk","$build\res.zip")
$sources=@(Get-ChildItem source\java,$gen.FullName -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName)
Invoke-Checked 'javac.exe' (@('--release','11','-encoding','UTF-8','-classpath',$android,'-d',$classes.FullName)+$sources)
Invoke-Checked 'javac.exe' @('--release','11','-encoding','UTF-8','-classpath',"$classes;$android",'-d',$test.FullName,'source\test\RosterTest.java')
$json="$work\json.jar"
if(!(Test-Path $json)){Invoke-Checked 'curl.exe' @('-fsSL','https://repo.maven.apache.org/maven2/org/json/json/20250517/json-20250517.jar','-o',$json)}
if((Get-FileHash $json).Hash -ne '3EA61B2A06E31EDF1C91134FE9106B0EBB16628BE169F3DB75BC7A2B06B45796'){throw 'Invalid JVM test dependency'}
Invoke-Checked 'java.exe' @('-ea','-classpath',"$test;$classes;$json;$android",'com.wrakeeb.tftrack.RosterTest')
$bytecode=@(Get-ChildItem $classes.FullName -Recurse -Filter '*.class' | Select-Object -ExpandProperty FullName)
Invoke-Checked "$tools\d8.bat" (@('--min-api','26','--lib',$android,'--output',$build.FullName)+$bytecode)
# aapt2 on Windows uses backslashes for nested assets. jar writes APK paths with forward slashes.
Copy-Item -Recurse -LiteralPath 'service\public\scan' -Destination $bundle.FullName
Push-Location $build.FullName
try {
    Invoke-Checked 'jar.exe' @('uf','app.apk','classes.dex','assets/scan')
    $entries = & jar.exe tf app.apk
    foreach($file in Get-ChildItem 'assets/scan' -File){
        if("assets/scan/$($file.Name)" -cnotin $entries){throw "Missing scanner file $($file.Name)"}
    }
} finally {Pop-Location}
Invoke-Checked "$tools\zipalign.exe" @('-f','4',"$build\app.apk","$build\aligned.apk")
$key="$work\install.p12"
$pass="$work\signing.txt"
if(!(Test-Path $key)){
    if(Test-Path $pass){throw 'Signing key is missing. Restore the original key before building an update.'}
    [IO.File]::WriteAllText($pass,[Guid]::NewGuid().ToString('N'))
    Invoke-Checked 'keytool.exe' @('-genkeypair','-keystore',$key,'-storepass:file',$pass,'-alias','local-install','-keyalg','RSA','-keysize','3072','-validity','10000','-dname','CN=TF-TRACK Local')
}
$apk="$out\TF-TRACK.apk"
Invoke-Checked "$tools\apksigner.bat" @('sign','--v4-signing-enabled','false','--ks',$key,'--ks-pass',"file:$pass",'--out',$apk,"$build\aligned.apk")
Invoke-Checked "$tools\apksigner.bat" @('verify','--verbose',$apk)
Get-Item $apk | Select-Object FullName,Length
