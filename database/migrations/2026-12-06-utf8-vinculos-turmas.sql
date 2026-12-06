-- Execute uma vez em manutenção, com backup recente. Não apaga nem recria o banco.
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER DATABASE chronos_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- Normaliza o charset das tabelas que armazenam dados textuais.
ALTER TABLE tipo_vinculo CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE perfil_acesso CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE tela CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE nivel_formacao CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE secretaria CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE categoria_atividade CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE tipo_participacao CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE turma CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE pessoa CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE materia CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE tema_aula CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
ALTER TABLE evento CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- Reverte uma camada de UTF-8 lida como latin1 apenas nos padrões comuns de mojibake.
UPDATE tipo_vinculo SET nome_vinculo = CONVERT(CAST(CONVERT(nome_vinculo USING latin1) AS BINARY) USING utf8mb4) WHERE nome_vinculo LIKE '%Ã%' OR nome_vinculo LIKE '%Â%';
UPDATE tipo_vinculo SET descricao = CONVERT(CAST(CONVERT(descricao USING latin1) AS BINARY) USING utf8mb4) WHERE descricao LIKE '%Ã%' OR descricao LIKE '%Â%';
UPDATE perfil_acesso SET nome_perfil = CONVERT(CAST(CONVERT(nome_perfil USING latin1) AS BINARY) USING utf8mb4) WHERE nome_perfil LIKE '%Ã%' OR nome_perfil LIKE '%Â%';
UPDATE perfil_acesso SET descricao = CONVERT(CAST(CONVERT(descricao USING latin1) AS BINARY) USING utf8mb4) WHERE descricao LIKE '%Ã%' OR descricao LIKE '%Â%';
UPDATE tela SET nome_tela = CONVERT(CAST(CONVERT(nome_tela USING latin1) AS BINARY) USING utf8mb4) WHERE nome_tela LIKE '%Ã%' OR nome_tela LIKE '%Â%';
UPDATE tela SET grupo = CONVERT(CAST(CONVERT(grupo USING latin1) AS BINARY) USING utf8mb4) WHERE grupo LIKE '%Ã%' OR grupo LIKE '%Â%';
UPDATE nivel_formacao SET nome_nivel = CONVERT(CAST(CONVERT(nome_nivel USING latin1) AS BINARY) USING utf8mb4) WHERE nome_nivel LIKE '%Ã%' OR nome_nivel LIKE '%Â%';
UPDATE secretaria SET nome_secretaria = CONVERT(CAST(CONVERT(nome_secretaria USING latin1) AS BINARY) USING utf8mb4) WHERE nome_secretaria LIKE '%Ã%' OR nome_secretaria LIKE '%Â%';
UPDATE secretaria SET descricao_secretaria = CONVERT(CAST(CONVERT(descricao_secretaria USING latin1) AS BINARY) USING utf8mb4) WHERE descricao_secretaria LIKE '%Ã%' OR descricao_secretaria LIKE '%Â%';
UPDATE categoria_atividade SET nome = CONVERT(CAST(CONVERT(nome USING latin1) AS BINARY) USING utf8mb4) WHERE nome LIKE '%Ã%' OR nome LIKE '%Â%';
UPDATE categoria_atividade SET descricao = CONVERT(CAST(CONVERT(descricao USING latin1) AS BINARY) USING utf8mb4) WHERE descricao LIKE '%Ã%' OR descricao LIKE '%Â%';
UPDATE turma SET nome_turma = CONVERT(CAST(CONVERT(nome_turma USING latin1) AS BINARY) USING utf8mb4) WHERE nome_turma LIKE '%Ã%' OR nome_turma LIKE '%Â%';
UPDATE pessoa SET nome = CONVERT(CAST(CONVERT(nome USING latin1) AS BINARY) USING utf8mb4) WHERE nome LIKE '%Ã%' OR nome LIKE '%Â%';
UPDATE materia SET nome = CONVERT(CAST(CONVERT(nome USING latin1) AS BINARY) USING utf8mb4) WHERE nome LIKE '%Ã%' OR nome LIKE '%Â%';
UPDATE tema_aula SET titulo_tema = CONVERT(CAST(CONVERT(titulo_tema USING latin1) AS BINARY) USING utf8mb4) WHERE titulo_tema LIKE '%Ã%' OR titulo_tema LIKE '%Â%';
UPDATE evento SET titulo = CONVERT(CAST(CONVERT(titulo USING latin1) AS BINARY) USING utf8mb4) WHERE titulo LIKE '%Ã%' OR titulo LIKE '%Â%';
UPDATE evento SET descricao = CONVERT(CAST(CONVERT(descricao USING latin1) AS BINARY) USING utf8mb4) WHERE descricao LIKE '%Ã%' OR descricao LIKE '%Â%';
UPDATE evento SET local_evento = CONVERT(CAST(CONVERT(local_evento USING latin1) AS BINARY) USING utf8mb4) WHERE local_evento LIKE '%Ã%' OR local_evento LIKE '%Â%';

-- IDs semeados: 1 Público Externo, 2 Provacionista, 3 Membro e 4 Membro Força Viva.
DELETE FROM avaliacao_formacao_turma WHERE id_pessoa IN (SELECT id_pessoa FROM pessoa WHERE id_tipo_vinculo = 1);
DELETE FROM matricula_turma WHERE id_pessoa IN (SELECT id_pessoa FROM pessoa WHERE id_tipo_vinculo = 1);
UPDATE pessoa SET data_membro = NULL WHERE id_tipo_vinculo = 1 AND data_membro IS NOT NULL;

-- Preserva turmas duplicadas e referências; mantém a menor ID e renomeia as demais.
CREATE TEMPORARY TABLE chronos_turma_duplicada AS
 SELECT LOWER(TRIM(nome_turma)) AS chave, MIN(id_turma) AS id_preservado
 FROM turma GROUP BY LOWER(TRIM(nome_turma)) HAVING COUNT(*) > 1;
UPDATE turma t JOIN chronos_turma_duplicada d ON LOWER(TRIM(t.nome_turma)) = d.chave
 SET t.nome_turma = CONCAT(TRIM(t.nome_turma), ' (', t.id_turma, ')')
 WHERE t.id_turma <> d.id_preservado;
DROP TEMPORARY TABLE chronos_turma_duplicada;
ALTER TABLE turma ADD CONSTRAINT uk_turma_nome_turma UNIQUE (nome_turma);
