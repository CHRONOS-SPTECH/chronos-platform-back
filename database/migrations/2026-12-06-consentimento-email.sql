ALTER TABLE pessoa
    ADD COLUMN aceita_email_automatico TINYINT(1) NOT NULL DEFAULT 0,
    ADD COLUMN data_consentimento_email DATETIME NULL;
