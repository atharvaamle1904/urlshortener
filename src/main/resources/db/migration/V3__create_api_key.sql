CREATE TABLE api_key (
                         id          BIGSERIAL PRIMARY KEY,
                         name        VARCHAR(100) NOT NULL,
                         key_hash    CHAR(64)     NOT NULL UNIQUE,
                         created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
                         revoked     BOOLEAN      NOT NULL DEFAULT FALSE
);

ALTER TABLE url_mapping
    ADD CONSTRAINT fk_url_owner FOREIGN KEY (owner_id) REFERENCES api_key (id);