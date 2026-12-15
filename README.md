# Gestão de Servidores Afastados

Sistema acadêmico para centralizar o acompanhamento de servidores afastados, seus períodos de afastamento, relatórios semestrais, pendências e alertas de prazo. Desenvolvido para a disciplina de Autoria Web do IFPA Campus Tucuruí.

## Integrantes

- Alessandra Navegante Corrêa
- Aydêe Lauanda Costa Barroso
- Fernanda Carvalho Barradas
- Raiza da Costa Nunes
- Yasmin Smith Nogueira

## Funcionalidades implementadas

| Módulo | Recursos disponíveis |
| --- | --- |
| Acesso | Login, senha armazenada com hash, sessão com expiração e logout. |
| Servidores | Cadastro, listagem, busca na lista, edição e exclusão; matrícula e CPF únicos. |
| Afastamentos | CRUD, vínculo com servidor, tipo, datas, situação e observações. |
| Relatórios semestrais | CRUD, ano/semestre, prazo, referência do arquivo, situação e registro de entrega. |
| Pendências | CRUD, vínculo obrigatório com afastamento, relatório opcional, abertura e resolução. |
| Alertas de prazo | CRUD de avisos associados às pendências, antecedência, situação e data de envio registrada. |
| Painel | Indicadores, acompanhamento dos registros, relatórios atrasados e alertas pendentes. |

As operações persistem os dados no MySQL. O campo de arquivo do relatório guarda uma referência textual; não realiza upload. Os alertas registram avisos e seu estado; não há integração automática com e-mail ou SMS.

## Tecnologias e estrutura

- Java JDK 21.
- HTTP Server do JDK para o servidor web local.
- JDBC e MySQL Connector/J 9.6.0 para persistência.
- MySQL 8.0.16 ou superior, com suporte às restrições CHECK utilizadas.
- Gson 2.11.0 para JSON.
- HTML, CSS e JavaScript; Tailwind e ícones por CDN no painel.
- Maven para gerenciamento de dependências.

O projeto utiliza JDBC, sem JPA/Hibernate. Login e cadastros possuem estilos locais; o visual completo do painel depende de acesso à internet para carregar os recursos de CDN.

```text
GestaoServidoresAfastados-Atualizado/
├── README.md
├── imagens/                         # espaço para as figuras das modelagens
└── GestaoServidoresAfastados/
    ├── pom.xml
    ├── Executar.ps1
    ├── config/database.example.properties
    ├── sql/gestao.sql                # instalação e dados de exemplo
    ├── sql/002_login.sql             # migração para a base anterior compatível
    └── src/main/
        ├── java/                    # servidor, segurança, API, DAOs e modelos
        └── resources/static/        # login, painel e cadastros
```

## Modelagem do banco de dados

A versão executável usa sete tabelas: `servidor`, `afastamento`, `relatorio_semestral`, `pendencia`, `pendencia_relatorio`, `alerta_prazo` e `usuario`. As figuras a inserir abaixo devem corresponder ao script SQL e à implementação publicada.

### Modelo conceitual

> **Espaço reservado para a imagem do modelo conceitual exportada do brModelo.**

<!-- Após adicionar imagens/modelo-conceitual.png, substitua o aviso acima pela linha abaixo:
![Modelo conceitual](imagens/modelo-conceitual.png)
-->

### Modelo lógico

> **Espaço reservado para a imagem do modelo lógico exportada do brModelo.**

<!-- Após adicionar imagens/modelo-logico.png, substitua o aviso acima pela linha abaixo:
![Modelo lógico](imagens/modelo-logico.png)
-->

### Modelo físico e regras de integridade

O modelo físico está em [sql/gestao.sql](GestaoServidoresAfastados/sql/gestao.sql). Ele contém as tabelas, chaves primárias e estrangeiras, índices UNIQUE, restrições CHECK e cinco registros fictícios de exemplo para cada entidade do domínio.

- Cada afastamento pertence a um servidor e pode ter vários relatórios e pendências.
- Cada relatório identifica um afastamento, ano e semestre, combinação que não pode se repetir.
- Cada pendência pertence a um afastamento e pode apontar para um relatório desse mesmo afastamento. O vínculo opcional está em `pendencia_relatorio`; chaves estrangeiras e gatilhos preservam essa consistência também quando os registros são alterados.
- Cada alerta pertence a uma pendência.
- A conta de usuário representa quem opera o sistema e é independente do cadastro de servidores afastados.
- Exclusões de registros com dependências são recusadas, preservando os vínculos existentes.
- Datas, semestre e situações são verificados pelas restrições do banco. CPF exige 11 dígitos; não há validação dos dígitos verificadores neste escopo.

A revisão de normalização foi implementada: `pendencia` mantém os dados próprios e seu afastamento; `pendencia_relatorio` mantém somente a associação opcional com o relatório. `id_pendencia` é a PK e também FK da associação, limitando cada pendência a no máximo um relatório. As operações de gravação usam transações; quatro gatilhos do MySQL impedem vínculos entre afastamentos diferentes, inclusive após alterações dos pais. As figuras devem mostrar essa estrutura de sete tabelas.

## Preparar o banco

1. Instalar e iniciar o **MySQL Server**. O MySQL Workbench é uma interface para acessar o servidor; instalar somente o Workbench não substitui o servidor.
2. Conectar no Workbench com as credenciais do MySQL daquele computador.
3. Para uma instalação nova, abrir e executar o script completo [gestao.sql](GestaoServidoresAfastados/sql/gestao.sql) em uma base vazia. Ele cria `gestao_servidores_afastados` e os dados de exemplo.
4. Para uma base anterior compatível, que já possui as cinco tabelas do domínio, aplicar [002_login.sql](GestaoServidoresAfastados/sql/002_login.sql), que acrescenta a tabela de usuários. Depois executar [003_normalizacao_pendencia.sql](GestaoServidoresAfastados/sql/003_normalizacao_pendencia.sql) para migrar o vínculo de relatórios. Se a tabela de usuários já existe, executar somente a migração 003. Parar a aplicação e fazer backup antes da migração; o script confere a cópia dos vínculos antes de retirar a coluna antiga, mas comandos DDL do MySQL possuem commit implícito.

O script de instalação não deve ser executado novamente sobre uma base preenchida. Cada computador usa sua própria base; os dados acrescentados em outro computador não são sincronizados. Não existe conta de acesso ao sistema com senha padrão no repositório.

## Configurar a conexão local

Na pasta `GestaoServidoresAfastados/config`, copiar `database.example.properties` para `database.local.properties` e preencher:

```properties
DB_URL=jdbc:mysql://127.0.0.1:3306/gestao_servidores_afastados
DB_USER=seu_usuario_mysql
DB_PASSWORD=sua_senha_mysql
```

Essas são as credenciais do **MySQL**, e não o login do sistema web. `database.local.properties` fica somente no computador e é ignorado pelo Git. O arquivo de exemplo contém apenas valores ilustrativos.

Também é possível definir `DB_URL`, `DB_USER` e `DB_PASSWORD` no ambiente; quando definidas, essas variáveis têm prioridade sobre o arquivo local. A conexão procura a configuração tanto ao iniciar pela raiz do repositório quanto pela pasta do módulo no IntelliJ. Se houver erro de autenticação do MySQL, conferir também variáveis antigas na configuração de execução.

## Executar no IntelliJ

1. Abrir `GestaoServidoresAfastados/pom.xml` como projeto Maven.
2. Selecionar o **JDK 21** e carregar as dependências do Maven.
3. Preparar o banco e a configuração local conforme as seções anteriores.
4. Criar uma conta do sistema pelo terminal, conforme a próxima seção.
5. Executar a classe **`org.example.ServidorWeb`**.
6. Abrir **http://127.0.0.1:8080** e entrar com a conta criada.

A classe `org.example.api.ApiServidor` também encaminha para o mesmo servidor protegido. A classe `Main` é uma rotina de consulta de console, não a entrada da interface web. A variável opcional `PORT` permite escolher outra porta. Reiniciar o servidor depois de recompilar alterações no código.

## Criar a conta do sistema e executar pelo terminal

No terminal PowerShell, entrar na pasta do módulo, que contém `pom.xml`:

```powershell
cd GestaoServidoresAfastados
mvn compile dependency:copy-dependencies
java -cp 'target/classes;target/dependency/*' org.example.CriarUsuario
```

O utilitário solicita login, nome e uma senha de 12 a 128 caracteres sem exibi-la no terminal. Ele armazena somente o hash da senha. Não executar esse utilitário no console de saída comum do IntelliJ, pois ele requer um terminal interativo.

Depois, iniciar o sistema:

```powershell
java -cp 'target/classes;target/dependency/*' org.example.ServidorWeb
```

Os comandos acima usam a configuração local. Alternativamente, configurar as variáveis de ambiente antes de executar. É necessário ter JDK 21 e Maven disponíveis no terminal para compilar e obter as dependências.

### Atalho PowerShell

Dentro da pasta do módulo:

```powershell
.\Executar.ps1 -CriarUsuario
.\Executar.ps1
```

O primeiro comando cria uma conta; o segundo compila e inicia o servidor. O script solicita credenciais do MySQL caso elas não estejam no ambiente. No pacote ZIP, as bibliotecas podem estar em `lib`; ao baixar do GitHub, o script obtém as dependências pelo Maven quando necessário. A senha do MySQL não é salva pelo script.

Se o PowerShell impedir a execução de scripts, usar os comandos Maven/Java anteriores. Para outros sistemas operacionais, substituir o separador `;` do classpath por `:`.

## Segurança implementada

- Hash de senha PBKDF2-HMAC-SHA256 com 600.000 iterações e salt aleatório por senha.
- Comparação de hashes com `MessageDigest.isEqual`.
- Sessões com identificador aleatório, expiração em 30 minutos e invalidação no logout.
- Cookie `HttpOnly` e `SameSite=Strict`.
- Verificação de sessão nas consultas e nas alterações; token CSRF nas operações de alteração.
- Limitação de tentativas de login por endereço.
- `PreparedStatement` para os valores SQL e listas fixas de tabelas e colunas.
- Respostas de erro controladas na interface e limites de tamanho das requisições.
- Credenciais locais separadas do código versionado.

O servidor escuta somente no endereço local. Uma implantação acessível pela rede exige configurar HTTPS, cookie Secure e a infraestrutura de publicação correspondente. As sessões ficam em memória e são invalidadas ao reiniciar. Todas as contas ativas têm as mesmas operações nesta versão.

## Uso das telas

1. Entrar no sistema e consultar os indicadores no painel.
2. Abrir **Gerenciar cadastros** e selecionar uma das cinco entidades.
3. Usar **Novo registro**, **Editar**, a busca e **Excluir**. Os seletores mostram registros vinculáveis.
4. Criar os vínculos na ordem: servidor, afastamento, relatório quando aplicável, pendência e alerta.
5. Para entregar um relatório, informar data de entrega e referência do arquivo. Para resolver uma pendência, informar data de resolução. Para concluir um afastamento, informar término efetivo.
6. Excluir somente registros sem dependências; quando necessário, retirar os registros dependentes primeiro.
7. Usar **Sair** para encerrar a sessão.

## Correções e validação realizadas

- Implementação do login com hash, sessão, logout e proteção das rotas existentes, incluindo as duas classes de inicialização do servidor.
- Inclusão das telas de CRUD das cinco entidades, mantendo o painel de acompanhamento.
- Correção da conversão de datas/horas dos alertas para JSON no Java 21.
- Configuração de conexão local por arquivo privado, com variáveis de ambiente opcionais, corrigindo a falha de conexão ao iniciar pelo IntelliJ sem `DB_PASSWORD` no ambiente.
- Preparação de script de migração de usuários, instruções de instalação e utilitário de criação de contas.
- Preservação dos dados de exemplo e das regras de integridade do SQL.
- Normalização do vínculo opcional em `pendencia_relatorio`, migração dos dados existentes e adaptação da API, DAO e ações do painel.
- Correção do indicador de atrasos para excluir afastamentos cancelados, em concordância com a consulta SQL.
- Validação de campos numéricos inteiros antes da conversão e retorno explícito dos campos opcionais em JSON.

Na revisão de integração, **56 verificações passaram em um banco separado**: autenticação, tentativa de SQL injection no login, CSRF, painel, CRUD das cinco entidades, restrições de unicidade e semestre, integridade do vínculo separado e rollback transacional, recusa de exclusões com dependências, ID malformado e logout. A migração passou por **9 verificações adicionais**, incluindo preservação de dados, preservação dos vínculos, reexecução sem duplicação e proteção por gatilhos. A contagem de relatórios atrasados do painel também foi comparada com a consulta SQL, excluindo afastamentos cancelados. Depois da correção de conexão, o login e o carregamento do painel foram confirmados também no navegador usando a execução do IntelliJ.

Também foram conferidos no navegador, em banco descartável separado, o login, a criação e edição das cinco entidades, a busca, a persistência após recarregar e o logout. Ainda é necessário instalar em outro computador da equipe e preparar a demonstração final.

## Arquivos mantidos fora do repositório

A pasta `docs` permanece somente no computador, conforme a organização da equipe. Também ficam fora do Git as credenciais locais, a senha de acesso local, os arquivos de compilação e as configurações pessoais do IntelliJ. Os espaços acima permitem acrescentar as imagens de modelagem em `imagens`, sem publicar `docs`.
