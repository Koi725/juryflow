-- Shared guard for tables that must never be changed once written.
CREATE FUNCTION forbid_row_change() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION '% is append-only', TG_TABLE_NAME;
END;
$$ LANGUAGE plpgsql;

-- ---------------------------------------------------------------------------------------------
-- Projects and their members
-- ---------------------------------------------------------------------------------------------
CREATE TABLE projects (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    edition_id     BIGINT        NOT NULL REFERENCES editions (id),
    theme          VARCHAR(120)  NOT NULL,
    summary        VARCHAR(1500) NOT NULL,
    state          VARCHAR(30)   NOT NULL,
    supervisor_id  BIGINT        REFERENCES users (id),
    review_comment VARCHAR(1000),
    created_by     BIGINT        NOT NULL REFERENCES users (id),
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_projects_state CHECK (state IN (
        'PROPOSED', 'UNDER_EVALUATION', 'CHANGES_REQUESTED', 'REJECTED', 'APPROVED', 'SUPERVISOR_ASSIGNED',
        'IN_PROGRESS', 'FINAL_SUBMITTED', 'DEFENCE_SCHEDULED', 'DEFENDED', 'GRADED', 'CLOSED')),
    CONSTRAINT ck_projects_theme CHECK (length(trim(theme)) > 0),
    CONSTRAINT ck_projects_summary CHECK (length(trim(summary)) > 0),
    CONSTRAINT ck_projects_supervisor_assigned CHECK (
        supervisor_id IS NOT NULL OR state IN (
            'PROPOSED', 'UNDER_EVALUATION', 'CHANGES_REQUESTED', 'REJECTED', 'APPROVED'))
);

CREATE INDEX ix_projects_edition_state ON projects (edition_id, state);
CREATE INDEX ix_projects_supervisor ON projects (supervisor_id);

-- "active" members occupy the student. The partial unique index is the database-level guarantee that a student
-- is in at most one active project per edition; rejecting a proposal sets active = false and frees the student.
CREATE TABLE project_members (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id BIGINT      NOT NULL REFERENCES projects (id),
    edition_id BIGINT      NOT NULL REFERENCES editions (id),
    student_id BIGINT      NOT NULL REFERENCES users (id),
    active     BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_project_members UNIQUE (project_id, student_id)
);

CREATE UNIQUE INDEX uq_project_members_active_student ON project_members (edition_id, student_id) WHERE active;
CREATE INDEX ix_project_members_student ON project_members (student_id);

-- Append-only audit trail of everything that happens to a project.
CREATE TABLE project_events (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id BIGINT       NOT NULL REFERENCES projects (id),
    actor_id   BIGINT       NOT NULL REFERENCES users (id),
    action     VARCHAR(200) NOT NULL,
    from_state VARCHAR(30),
    to_state   VARCHAR(30),
    comment    VARCHAR(1000),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_project_events_action CHECK (length(trim(action)) > 0),
    CONSTRAINT ck_project_events_states CHECK ((from_state IS NULL) OR (to_state IS NOT NULL))
);

CREATE INDEX ix_project_events_project ON project_events (project_id, created_at);

CREATE TRIGGER trg_project_events_append_only
    BEFORE UPDATE OR DELETE ON project_events
    FOR EACH ROW EXECUTE FUNCTION forbid_row_change();

-- ---------------------------------------------------------------------------------------------
-- Deliverables: every submission or replacement is a new version row; files are kept in the database.
-- ---------------------------------------------------------------------------------------------
CREATE TABLE deliverables (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id   BIGINT       NOT NULL REFERENCES projects (id),
    milestone_id BIGINT       REFERENCES milestones (id),
    kind         VARCHAR(12)  NOT NULL,
    version      INTEGER      NOT NULL,
    file_name    VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    size_bytes   BIGINT       NOT NULL,
    sha256       VARCHAR(64)  NOT NULL,
    content      BYTEA        NOT NULL,
    notes        VARCHAR(500) NOT NULL DEFAULT '',
    late         BOOLEAN      NOT NULL DEFAULT FALSE,
    submitted_by BIGINT       NOT NULL REFERENCES users (id),
    submitted_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_deliverables_version UNIQUE (project_id, milestone_id, version),
    CONSTRAINT ck_deliverables_kind CHECK (kind IN ('INTERMEDIATE', 'FINAL')),
    CONSTRAINT ck_deliverables_version CHECK (version >= 1),
    CONSTRAINT ck_deliverables_size CHECK (size_bytes > 0 AND size_bytes = octet_length(content)),
    CONSTRAINT ck_deliverables_sha256 CHECK (length(sha256) = 64),
    CONSTRAINT ck_deliverables_file_name CHECK (length(trim(file_name)) > 0)
);

CREATE INDEX ix_deliverables_project ON deliverables (project_id, milestone_id, version);

CREATE TABLE deliverable_reviews (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    deliverable_id BIGINT      NOT NULL REFERENCES deliverables (id),
    author_id      BIGINT      NOT NULL REFERENCES users (id),
    acknowledged   BOOLEAN     NOT NULL DEFAULT FALSE,
    comment        VARCHAR(1000),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_deliverable_reviews_content CHECK (acknowledged OR (comment IS NOT NULL AND length(trim(comment)) > 0))
);

CREATE INDEX ix_deliverable_reviews_deliverable ON deliverable_reviews (deliverable_id);
CREATE UNIQUE INDEX uq_deliverable_reviews_one_ack ON deliverable_reviews (deliverable_id) WHERE acknowledged;

-- ---------------------------------------------------------------------------------------------
-- Defence, jury and session record
-- ---------------------------------------------------------------------------------------------
CREATE TABLE defences (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id   BIGINT       NOT NULL REFERENCES projects (id),
    starts_at    TIMESTAMPTZ  NOT NULL,
    duration_min INTEGER      NOT NULL,
    room         VARCHAR(60)  NOT NULL,
    scheduled_by BIGINT       NOT NULL REFERENCES users (id),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_defences_project UNIQUE (project_id),
    CONSTRAINT ck_defences_duration CHECK (duration_min BETWEEN 15 AND 180),
    CONSTRAINT ck_defences_room CHECK (length(trim(room)) >= 2)
);

CREATE INDEX ix_defences_starts_at ON defences (starts_at);

CREATE TABLE defence_jury (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    defence_id   BIGINT      NOT NULL REFERENCES defences (id),
    professor_id BIGINT      NOT NULL REFERENCES users (id),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_defence_jury UNIQUE (defence_id, professor_id)
);

CREATE INDEX ix_defence_jury_professor ON defence_jury (professor_id);

CREATE TABLE defence_sessions (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    defence_id BIGINT      NOT NULL REFERENCES defences (id),
    closed     BOOLEAN     NOT NULL DEFAULT FALSE,
    closed_at  TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_defence_sessions_defence UNIQUE (defence_id),
    CONSTRAINT ck_defence_sessions_closed_at CHECK (closed = (closed_at IS NOT NULL))
);

CREATE TABLE session_attendance (
    session_id BIGINT      NOT NULL REFERENCES defence_sessions (id) ON DELETE CASCADE,
    person_id  BIGINT      NOT NULL REFERENCES users (id),
    role       VARCHAR(12) NOT NULL,
    present    BOOLEAN     NOT NULL,
    PRIMARY KEY (session_id, person_id),
    CONSTRAINT ck_session_attendance_role CHECK (role IN ('STUDENT', 'JURY', 'SUPERVISOR'))
);

CREATE TABLE session_times (
    session_id  BIGINT       NOT NULL REFERENCES defence_sessions (id) ON DELETE CASCADE,
    position    INTEGER      NOT NULL,
    party       VARCHAR(200) NOT NULL,
    planned_min INTEGER      NOT NULL,
    used_min    INTEGER      NOT NULL,
    PRIMARY KEY (session_id, position),
    CONSTRAINT ck_session_times_minutes CHECK (planned_min BETWEEN 0 AND 600 AND used_min BETWEEN 0 AND 600)
);

CREATE TABLE session_behaviour (
    session_id BIGINT        NOT NULL REFERENCES defence_sessions (id) ON DELETE CASCADE,
    student_id BIGINT        NOT NULL REFERENCES users (id),
    note       VARCHAR(1000) NOT NULL DEFAULT '',
    PRIMARY KEY (session_id, student_id)
);

-- ---------------------------------------------------------------------------------------------
-- Grading
-- ---------------------------------------------------------------------------------------------
CREATE TABLE grades (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    defence_id     BIGINT        NOT NULL REFERENCES defences (id),
    jury_member_id BIGINT        NOT NULL REFERENCES users (id),
    student_id     BIGINT        NOT NULL REFERENCES users (id),
    criterion_id   BIGINT        NOT NULL REFERENCES criteria (id),
    score          NUMERIC(6, 2) NOT NULL,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_grades_cell UNIQUE (defence_id, jury_member_id, student_id, criterion_id)
);

CREATE INDEX ix_grades_defence ON grades (defence_id);

-- A jury member's sheet is locked once it is submitted.
CREATE TABLE jury_submissions (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    defence_id     BIGINT      NOT NULL REFERENCES defences (id),
    jury_member_id BIGINT      NOT NULL REFERENCES users (id),
    submitted_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_jury_submissions UNIQUE (defence_id, jury_member_id)
);

-- Immutable record of the result, written once when the project becomes GRADED.
CREATE TABLE final_grades (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id  BIGINT        NOT NULL REFERENCES projects (id),
    defence_id  BIGINT        NOT NULL REFERENCES defences (id),
    student_id  BIGINT        NOT NULL REFERENCES users (id),
    final_grade NUMERIC(5, 2) NOT NULL,
    computed_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_final_grades_student UNIQUE (project_id, student_id),
    CONSTRAINT ck_final_grades_range CHECK (final_grade >= 0)
);

CREATE TABLE final_grade_members (
    final_grade_id BIGINT        NOT NULL REFERENCES final_grades (id),
    jury_member_id BIGINT        NOT NULL REFERENCES users (id),
    member_grade   NUMERIC(5, 2) NOT NULL,
    PRIMARY KEY (final_grade_id, jury_member_id)
);

CREATE TRIGGER trg_final_grades_immutable
    BEFORE UPDATE OR DELETE ON final_grades
    FOR EACH ROW EXECUTE FUNCTION forbid_row_change();

CREATE TRIGGER trg_final_grade_members_immutable
    BEFORE UPDATE OR DELETE ON final_grade_members
    FOR EACH ROW EXECUTE FUNCTION forbid_row_change();
