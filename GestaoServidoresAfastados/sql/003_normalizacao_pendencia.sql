-- Migracao da versao com pendencia.id_relatorio para o vinculo separado em 3FN.
-- Pare a aplicacao e faca backup antes de executar. DDL no MySQL tem commit implicito.
USE gestao_servidores_afastados;
CREATE TABLE IF NOT EXISTS pendencia_relatorio (
    id_pendencia INT UNSIGNED NOT NULL,
    id_relatorio INT UNSIGNED NOT NULL,
    PRIMARY KEY (id_pendencia),
    CONSTRAINT fk_vinculo_pendencia FOREIGN KEY (id_pendencia)
        REFERENCES pendencia(id_pendencia) ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_vinculo_relatorio FOREIGN KEY (id_relatorio)
        REFERENCES relatorio_semestral(id_relatorio) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB;

DELIMITER $$
DROP PROCEDURE IF EXISTS migrar_pendencia_3fn$$
CREATE PROCEDURE migrar_pendencia_3fn()
BEGIN
    DECLARE nome_fk VARCHAR(64);
    DECLARE nome_indice VARCHAR(64);
    IF EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE()
        AND TABLE_NAME='pendencia' AND COLUMN_NAME='id_relatorio') THEN
        IF EXISTS (SELECT 1 FROM pendencia p JOIN relatorio_semestral r ON r.id_relatorio=p.id_relatorio
            WHERE p.id_afastamento<>r.id_afastamento) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Dados inconsistentes; migracao interrompida';
        END IF;
        INSERT INTO pendencia_relatorio(id_pendencia,id_relatorio)
            SELECT id_pendencia,id_relatorio FROM pendencia WHERE id_relatorio IS NOT NULL
            ON DUPLICATE KEY UPDATE id_relatorio=VALUES(id_relatorio);
        IF EXISTS (SELECT 1 FROM pendencia p LEFT JOIN pendencia_relatorio pr ON pr.id_pendencia=p.id_pendencia
            WHERE p.id_relatorio IS NOT NULL AND (pr.id_relatorio IS NULL OR pr.id_relatorio<>p.id_relatorio)) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Copia dos vinculos incompleta; migracao interrompida';
        END IF;
        SELECT MIN(CONSTRAINT_NAME) INTO nome_fk FROM information_schema.KEY_COLUMN_USAGE
            WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='pendencia' AND REFERENCED_TABLE_NAME='relatorio_semestral';
        IF nome_fk IS NOT NULL THEN
            SET @ddl=CONCAT('ALTER TABLE pendencia DROP FOREIGN KEY `',REPLACE(nome_fk,'`','``'),'`');
            PREPARE cmd FROM @ddl; EXECUTE cmd; DEALLOCATE PREPARE cmd;
        END IF;
        ALTER TABLE pendencia DROP COLUMN id_relatorio;
    END IF;
    SELECT MIN(INDEX_NAME) INTO nome_indice FROM (
        SELECT INDEX_NAME FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='relatorio_semestral' AND NON_UNIQUE=0
        GROUP BY INDEX_NAME HAVING GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX)='id_relatorio,id_afastamento'
    ) indices_antigos;
    IF nome_indice IS NOT NULL THEN
        SET @ddl=CONCAT('ALTER TABLE relatorio_semestral DROP INDEX `',REPLACE(nome_indice,'`','``'),'`');
        PREPARE cmd FROM @ddl; EXECUTE cmd; DEALLOCATE PREPARE cmd;
    END IF;
END$$
CALL migrar_pendencia_3fn()$$
DROP PROCEDURE migrar_pendencia_3fn$$
DELIMITER ;
-- A FK isolada não assegura a regra entre relatório, pendência e afastamento.
-- Os quatro gatilhos também protegem alterações posteriores dos pais.
DELIMITER $$
DROP TRIGGER IF EXISTS trg_vinculo_relatorio_inserir$$
CREATE TRIGGER trg_vinculo_relatorio_inserir BEFORE INSERT ON pendencia_relatorio
FOR EACH ROW BEGIN
    IF NOT EXISTS (SELECT 1 FROM pendencia p JOIN relatorio_semestral r
        ON p.id_afastamento=r.id_afastamento
        WHERE p.id_pendencia=NEW.id_pendencia AND r.id_relatorio=NEW.id_relatorio) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Relatorio e pendencia devem pertencer ao mesmo afastamento';
    END IF;
END$$
DROP TRIGGER IF EXISTS trg_vinculo_relatorio_alterar$$
CREATE TRIGGER trg_vinculo_relatorio_alterar BEFORE UPDATE ON pendencia_relatorio
FOR EACH ROW BEGIN
    IF NOT EXISTS (SELECT 1 FROM pendencia p JOIN relatorio_semestral r
        ON p.id_afastamento=r.id_afastamento
        WHERE p.id_pendencia=NEW.id_pendencia AND r.id_relatorio=NEW.id_relatorio) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Relatorio e pendencia devem pertencer ao mesmo afastamento';
    END IF;
END$$
DROP TRIGGER IF EXISTS trg_pendencia_afastamento_alterar$$
CREATE TRIGGER trg_pendencia_afastamento_alterar BEFORE UPDATE ON pendencia
FOR EACH ROW BEGIN
    IF NEW.id_afastamento <> OLD.id_afastamento AND EXISTS (
        SELECT 1 FROM pendencia_relatorio pr JOIN relatorio_semestral r ON r.id_relatorio=pr.id_relatorio
        WHERE pr.id_pendencia=OLD.id_pendencia AND r.id_afastamento<>NEW.id_afastamento) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Retire ou ajuste o vinculo do relatorio antes de mudar o afastamento';
    END IF;
END$$
DROP TRIGGER IF EXISTS trg_relatorio_afastamento_alterar$$
CREATE TRIGGER trg_relatorio_afastamento_alterar BEFORE UPDATE ON relatorio_semestral
FOR EACH ROW BEGIN
    IF NEW.id_afastamento <> OLD.id_afastamento AND EXISTS (
        SELECT 1 FROM pendencia_relatorio pr JOIN pendencia p ON p.id_pendencia=pr.id_pendencia
        WHERE pr.id_relatorio=OLD.id_relatorio AND p.id_afastamento<>NEW.id_afastamento) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Relatorio possui pendencias de outro afastamento';
    END IF;
END$$
DELIMITER ;
