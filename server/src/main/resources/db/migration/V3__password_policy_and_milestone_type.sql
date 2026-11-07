-- Accounts created by someone else must pick their own password at first login.
ALTER TABLE users ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE;

-- A milestone is either an intermediate deliverable or the final submission (at most one final per edition).
ALTER TABLE milestones ADD COLUMN type VARCHAR(12) NOT NULL DEFAULT 'INTERMEDIATE';
ALTER TABLE milestones ADD CONSTRAINT ck_milestones_type CHECK (type IN ('INTERMEDIATE', 'FINAL'));
CREATE UNIQUE INDEX uq_milestones_one_final_per_edition ON milestones (edition_id) WHERE type = 'FINAL';
