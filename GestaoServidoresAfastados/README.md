# Gestão de Servidores Afastados

Aplicação acadêmica IFPA: Java 21, HTTP Server do JDK, JDBC, MySQL 8.0.16 ou superior e HTML/JavaScript.
O sistema usa JDBC; não usa JPA/Hibernate. O painel mantém Tailwind e ícones por CDN (internet necessária para essa aparência). As telas de login e CRUD funcionam sem CDN.

## Banco de dados

- Instalação nova: executar `sql/gestao.sql` no MySQL Workbench, em uma base vazia. Inclui as seis tabelas, restrições e cinco exemplos fictícios por entidade de domínio. Os CPFs de exemplo são apenas cadeias de teste; não são validados por dígito verificador.
- Base existente desta versão: executar apenas `sql/002_login.sql`. Migração aditiva; não elimina tabelas nem registros. Não executar o script de instalação por cima de uma base preenchida.
- Não há senha de usuário padrão no repositório. Criar uma conta com o utilitário descrito abaixo. A conta local criada na revisão existe apenas no computador da equipe.

## Executar no IntelliJ

1. Abrir esta pasta pelo `pom.xml`, configurar JDK 21 e carregar o Maven.
2. Em Run > Edit Configurations, definir `DB_URL=jdbc:mysql://localhost:3306/gestao_servidores_afastados`, `DB_USER` e `DB_PASSWORD` com as credenciais locais. Não salvar senhas no GitHub.
3. Executar `org.example.ServidorWeb` (ou `org.example.api.ApiServidor`, que encaminha para o mesmo servidor).
4. Abrir http://127.0.0.1:8080 e entrar. `PORT` permite configurar outra porta.

## Executar por terminal PowerShell

Com Java 21 e Maven no PATH:

```powershell
$env:DB_URL='jdbc:mysql://localhost:3306/gestao_servidores_afastados'
$env:DB_USER='seu_usuario_mysql'
$env:DB_PASSWORD='sua_senha_mysql'
mvn compile dependency:copy-dependencies
java -cp 'target/classes;target/dependency/*' org.example.CriarUsuario
java -cp 'target/classes;target/dependency/*' org.example.ServidorWeb
```

`CriarUsuario` solicita nome, login e senha de pelo menos 12 caracteres no terminal, sem exibir a senha. Execute-o também para adicionar outras contas. Para desativar uma conta, atualizar `usuario.ativo=FALSE` no banco; sessões já abertas expiram em até 30 minutos. Uma reinicialização invalida todas as sessões.

## Segurança

Senha protegida por PBKDF2-HMAC-SHA256, 600.000 iterações, salt aleatório por senha; comparação com MessageDigest.isEqual. Referência: https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html
Sessões aleatórias em memória, cookie HttpOnly/SameSite=Strict, expiração de 30 minutos, logout e CSRF em alterações. Login limitado a dez tentativas por minuto por endereço. Todos os dados SQL usam PreparedStatement; nomes de tabela e coluna vêm de listas fixas no código. Não existem endpoints públicos de cadastro ou consulta.
Este é um servidor local de demonstração. Uma publicação em rede precisa de HTTPS e configuração de cookie Secure, gestão de contas e infraestrutura apropriada.

## Documentação e entrega

Em `docs/`: requisitos, regras, comparação, manual, dicionário e modelos SVG/PNG/PDF. Os SVG são editáveis; não são arquivos nativos do brModelo. Para o critério que especifica brModelo, reproduzir o DER nessa ferramenta, conferir as cardinalidades e exportar o resultado antes da entrega.
Publicar somente código-fonte, `pom.xml`, scripts e documentação no GitHub. Excluir `target`, `.idea`, credenciais e backups. Criar o repositório na conta correta da equipe; o endereço ainda deve ser incluído nesta documentação. A publicação e o envio por e-mail não foram feitos pela revisão.
Gravar vídeo com todos os integrantes mostrando modelagem, login, cinco cadastros, edição, exclusão, prazos e persistência no MySQL. Ver roteiro em `docs/Roteiro-apresentacao.md`.

## Atalho local sem Maven

O pacote ZIP contém os drivers em `lib/`. Com JDK 21 instalado, executar no PowerShell `./Executar.ps1 -CriarUsuario` para criar a conta ou `./Executar.ps1` para compilar e iniciar. O script solicita usuário e senha do MySQL caso não estejam no ambiente. A senha não é exibida nem gravada em arquivo. Se a política do PowerShell impedir scripts, utilizar os comandos Java/Maven acima; não é preciso alterar a política do computador.
