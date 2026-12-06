ALTER TABLE evento
    ADD COLUMN google_form_id VARCHAR(255) NULL,
    ADD COLUMN google_form_url TEXT NULL;

CREATE TABLE inscricao_externa (
    id_inscricao INT AUTO_INCREMENT PRIMARY KEY,
    id_evento INT NOT NULL,
    id_pessoa INT NOT NULL,
    google_response_id VARCHAR(255) NOT NULL,
    data_resposta DATETIME NOT NULL,
    CONSTRAINT uq_inscricao_externa_google_response UNIQUE (google_response_id),
    CONSTRAINT uq_inscricao_externa_evento_pessoa UNIQUE (id_evento, id_pessoa),
    CONSTRAINT fk_inscricao_externa_evento FOREIGN KEY (id_evento)
        REFERENCES evento(id_evento) ON DELETE CASCADE,
    CONSTRAINT fk_inscricao_externa_pessoa FOREIGN KEY (id_pessoa)
        REFERENCES pessoa(id_pessoa)
) ENGINE=InnoDB;
