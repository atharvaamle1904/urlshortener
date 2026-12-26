CREATE TABLE click_event (
                             id          BIGSERIAL PRIMARY KEY,
                             short_code  VARCHAR(32)  NOT NULL,
                             clicked_at  TIMESTAMPTZ  NOT NULL,
                             referrer    TEXT,
                             user_agent  TEXT
);

CREATE INDEX idx_click_code_time ON click_event (short_code, clicked_at);