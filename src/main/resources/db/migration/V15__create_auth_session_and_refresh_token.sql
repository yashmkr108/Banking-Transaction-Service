CREATE TABLE auth_session
(
    id           UUID PRIMARY KEY,
    user_id      BIGINT      NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL,
    last_used_at TIMESTAMPTZ NOT NULL,
    expired_at   TIMESTAMPTZ NOT NULL,
    revoked_at   TIMESTAMPTZ,

    CONSTRAINT fk_auth_session_user
        FOREIGN KEY (user_id) REFERENCES users (id),

    CONSTRAINT check_auth_session_expiry
        CHECK (created_at < expired_at)
);

CREATE INDEX idx_auth_session_user_id
    ON auth_session (user_id);

CREATE TABLE refresh_token
(
    id             UUID PRIMARY KEY,
    session_id     UUID        NOT NULL,
    token_hash     VARCHAR(64) NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL,
    expired_at     TIMESTAMPTZ NOT NULL,
    consumed_at    TIMESTAMPTZ,
    revoked_at     TIMESTAMPTZ,
    replaced_by_id UUID,

    CONSTRAINT unique_token_hash
        UNIQUE (token_hash),

    CONSTRAINT unique_replaced_by
        UNIQUE (replaced_by_id),

    CONSTRAINT fk_refresh_token_session
        FOREIGN KEY (session_id) REFERENCES auth_session (id),

    CONSTRAINT fk_self_pointing_replaced_by
        FOREIGN KEY (replaced_by_id) REFERENCES refresh_token (id),

    CONSTRAINT check_refresh_token_not_self_replaced
        CHECK (replaced_by_id IS NULL OR id <> replaced_by_id),

    CONSTRAINT check_refresh_token_expiry
        CHECK (created_at < expired_at)
);

CREATE INDEX idx_refresh_token_session_id
    ON refresh_token (session_id);
