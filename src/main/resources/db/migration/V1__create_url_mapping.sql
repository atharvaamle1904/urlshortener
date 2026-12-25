CREATE TABLE url_mapping (
                             id          BIGSERIAL PRIMARY KEY,
                             short_code  VARCHAR(32)  NOT NULL UNIQUE,
                             long_url    TEXT         NOT NULL,
                             created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
                             expires_at  TIMESTAMPTZ,
                             is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
                             owner_id    BIGINT
);