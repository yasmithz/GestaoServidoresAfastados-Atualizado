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
 $mysqlLocal=Get-ChildItem -Path 'lib/mysql-connector-j-*.jar' -ErrorAction SilentlyContinue
 $gsonLocal=Get-ChildItem -Path 'lib/gson-*.jar' -ErrorAction SilentlyContinue
 if(-not ($mysqlLocal -and $gsonLocal)) {
  if(-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
   throw 'Instale o Maven e adicione mvn ao PATH para baixar as dependências do projeto.'
  }
  & mvn dependency:copy-dependencies
  if($LASTEXITCODE -ne 0) { throw 'Não foi possível obter as dependências pelo Maven.' }
 }
 $fontes=Get-ChildItem -LiteralPath src/main/java -Filter *.java -Recurse | ForEach-Object { $_.FullName }
 & "$env:JAVA_HOME/bin/javac.exe" -encoding UTF-8 -cp 'lib/*;target/dependency/*' -d target/classes $fontes
 if($LASTEXITCODE -ne 0) { throw 'Falha na compilação.' }
 Copy-Item -Path src/main/resources/* -Destination target/classes -Recurse -Force
 if($CriarUsuario) { & "$env:JAVA_HOME/bin/java.exe" -cp 'target/classes;lib/*;target/dependency/*' org.example.CriarUsuario }
 else { & "$env:JAVA_HOME/bin/java.exe" -cp 'target/classes;lib/*;target/dependency/*' org.example.ServidorWeb }
} finally { Remove-Item Env:DB_PASSWORD -ErrorAction SilentlyContinue }
