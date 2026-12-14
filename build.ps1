$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$env:JAVA_HOME=(Get-ChildItem D:\Android\Java -Directory | Select-Object -First 1).FullName
$env:Path="$env:JAVA_HOME\bin;$env:Path"
$bt="D:\Android\Sdk\build-tools\36.0.0"
$jar="D:\Android\Sdk\platforms\android-36\android.jar"
function run($exe){ & $exe @args; if($LASTEXITCODE){throw "$exe failed $LASTEXITCODE"} }
$tmp=Join-Path $(if($env:MCP_BUILD_TMP){$env:MCP_BUILD_TMP}else{[IO.Path]::GetTempPath()}) ([guid]::NewGuid().ToString())
mkdir $tmp | Out-Null
run javac --release 11 -encoding UTF-8 -cp $jar -d $tmp @((Get-ChildItem src/phone/mcp/*.java).FullName)
run jar "-J-Djava.io.tmpdir=$tmp" cf "$tmp/code.jar" -C $tmp phone
run "$bt/d8.bat" --min-api 30 --lib $jar --output $tmp "$tmp/code.jar"
run "$bt/aapt2.exe" compile --dir res -o "$tmp/res.zip"
run "$bt/aapt2.exe" link -I $jar --manifest AndroidManifest.xml -o "$tmp/base.apk" "$tmp/res.zip"
run jar "-J-Djava.io.tmpdir=$tmp" uf "$tmp/base.apk" -C $tmp classes.dex
run "$bt/zipalign.exe" -f 4 "$tmp/base.apk" "$tmp/aligned.apk"
if($env:WECHAT_TEST_KEY){Copy-Item -LiteralPath $env:WECHAT_TEST_KEY -Destination "$tmp/test.jks"}else{
run keytool -genkeypair -alias test -keystore "$tmp/test.jks" -storepass android -keypass android -keyalg RSA -validity 3650 -dname CN=LocalTest
}
run "$bt/apksigner.bat" sign --ks "$tmp/test.jks" --ks-pass pass:android --out Assistant.apk "$tmp/aligned.apk"
run "$bt/apksigner.bat" verify --verbose Assistant.apk



