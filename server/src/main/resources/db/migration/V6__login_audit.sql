-- One row per login attempt (successful, failed or blocked by the rate limiter). Append-only.
CREATE TABLE auth_events (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id        BIGINT       REFERENCES users (id),
    username       VARCHAR(100) NOT NULL,
    success        BOOLEAN      NOT NULL,
    failure_reason VARCHAR(30),
    address        VARCHAR(45)  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_auth_events_reason CHECK (
        (success AND failure_reason IS NULL) OR (NOT success AND failure_reason IS NOT NULL))
);

CREATE INDEX ix_auth_events_created ON auth_events (created_at DESC, id DESC);
CREATE INDEX ix_auth_events_user ON auth_events (user_id);

CREATE TRIGGER trg_auth_events_append_only
    BEFORE UPDATE OR DELETE ON auth_events
    FOR EACH ROW EXECUTE FUNCTION forbid_row_change();
