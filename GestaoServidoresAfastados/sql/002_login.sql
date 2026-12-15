-- Migração aditiva: preserva as cinco tabelas e os registros existentes.
USE gestao_servidores_afastados;
CREATE TABLE IF NOT EXISTS usuario (
 id_usuario INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
 nome VARCHAR(150) NOT NULL,
 login VARCHAR(80) NOT NULL UNIQUE,
 senha_hash VARCHAR(255) NOT NULL,
 ativo BOOLEAN NOT NULL DEFAULT TRUE,
 criado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CHECK (CHAR_LENGTH(TRIM(nome)) > 0),
 CHECK (CHAR_LENGTH(TRIM(login)) > 0),
 CHECK (senha_hash LIKE 'pbkdf2_sha256$600000$%'),
 CHECK (ativo IN (0,1))
) ENGINE=InnoDB;
