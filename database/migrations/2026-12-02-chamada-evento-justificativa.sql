ALTER TABLE chamada_aula
    ADD COLUMN justificativa VARCHAR(500) NULL;

ALTER TABLE participacao_evento
    MODIFY COLUMN compareceu TINYINT(1) NULL DEFAULT NULL,
    ADD COLUMN justificativa VARCHAR(500) NULL;
