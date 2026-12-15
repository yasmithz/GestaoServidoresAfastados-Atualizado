param([switch]$CriarUsuario)
$ErrorActionPreference='Stop'
Set-Location -LiteralPath $PSScriptRoot
if (-not $env:JAVA_HOME) {
 if(Test-Path 'C:/Program Files/Java/jdk-21') { $env:JAVA_HOME='C:/Program Files/Java/jdk-21' }
 else { throw 'Defina JAVA_HOME apontando para um JDK 21 ou superior.' }
}
if(-not $env:DB_USER) { $env:DB_USER=Read-Host 'Usuário do MySQL' }
if(-not $env:DB_PASSWORD) {
 $segredo=Read-Host 'Senha do MySQL' -AsSecureString
 $env:DB_PASSWORD=[System.Net.NetworkCredential]::new('', $segredo).Password
}
try {
 New-Item -ItemType Directory -Force target/classes | Out-Null
 $fontes=Get-ChildItem -LiteralPath src/main/java -Filter *.java -Recurse | ForEach-Object { $_.FullName }
 & "$env:JAVA_HOME/bin/javac.exe" -encoding UTF-8 -cp 'lib/*' -d target/classes $fontes
 if($LASTEXITCODE -ne 0) { throw 'Falha na compilação.' }
 Copy-Item -Path src/main/resources/* -Destination target/classes -Recurse -Force
 if($CriarUsuario) { & "$env:JAVA_HOME/bin/java.exe" -cp 'target/classes;lib/*' org.example.CriarUsuario }
 else { & "$env:JAVA_HOME/bin/java.exe" -cp 'target/classes;lib/*' org.example.ServidorWeb }
} finally { Remove-Item Env:DB_PASSWORD -ErrorAction SilentlyContinue }
