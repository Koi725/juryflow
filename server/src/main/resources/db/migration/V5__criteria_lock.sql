-- Once any jury sheet of an edition is submitted, its criteria are frozen: the minutes and the
-- final grades are read against them. The service answers 409 CRITERIA_LOCKED; this trigger is the backstop.
CREATE FUNCTION forbid_criteria_change_after_grading() RETURNS trigger AS $$
DECLARE
    target_edition BIGINT;
BEGIN
    IF TG_OP = 'INSERT' THEN
        target_edition := NEW.edition_id;
    ELSE
        target_edition := OLD.edition_id;
    END IF;

    IF EXISTS (SELECT 1
               FROM jury_submissions s
                        JOIN defences d ON d.id = s.defence_id
                        JOIN projects p ON p.id = d.project_id
               WHERE p.edition_id = target_edition) THEN
        RAISE EXCEPTION 'criteria of edition % are locked: grades were already submitted', target_edition;
    END IF;

    IF TG_OP = 'DELETE' THEN
        RETURN OLD;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_criteria_locked_after_grading
    BEFORE INSERT OR UPDATE OR DELETE ON criteria
    FOR EACH ROW EXECUTE FUNCTION forbid_criteria_change_after_grading();
