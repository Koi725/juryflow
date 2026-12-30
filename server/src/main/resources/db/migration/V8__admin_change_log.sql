-- One row per successful change made by an administrator. Append-only: UPDATE is always refused, and DELETE is refused
-- except inside the retention purge (same setting and trigger function as auth_events, see V7).
CREATE TABLE admin_changes (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actor_id       BIGINT        NOT NULL REFERENCES users (id),
    actor_username VARCHAR(100)  NOT NULL,
    kind           VARCHAR(40)   NOT NULL,
    target_type    VARCHAR(30)   NOT NULL,
    target_id      BIGINT,
    target_label   VARCHAR(200),
    summary        VARCHAR(500)  NOT NULL,
    occurred_at    TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX ix_admin_changes_occurred ON admin_changes (occurred_at DESC, id DESC);
CREATE INDEX ix_admin_changes_actor ON admin_changes (actor_id);
CREATE INDEX ix_admin_changes_kind ON admin_changes (kind);

CREATE TRIGGER trg_admin_changes_append_only
    BEFORE UPDATE OR DELETE ON admin_changes
    FOR EACH ROW EXECUTE FUNCTION forbid_auth_event_change();
