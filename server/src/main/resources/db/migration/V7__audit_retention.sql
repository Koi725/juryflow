-- Login audit retention. auth_events stays append-only: UPDATE is always refused, and DELETE is refused too, except
-- inside a transaction that switched on the setting juryflow.audit_purge (the scheduled purge job does that, with
-- set_config(..., true), so the setting ends with its transaction).
CREATE FUNCTION forbid_auth_event_change() RETURNS trigger AS $$
BEGIN
    IF TG_OP = 'DELETE' AND current_setting('juryflow.audit_purge', true) = 'on' THEN
        RETURN OLD;
    END IF;
    RAISE EXCEPTION '% is append-only', TG_TABLE_NAME;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER trg_auth_events_append_only ON auth_events;

CREATE TRIGGER trg_auth_events_append_only
    BEFORE UPDATE OR DELETE ON auth_events
    FOR EACH ROW EXECUTE FUNCTION forbid_auth_event_change();
