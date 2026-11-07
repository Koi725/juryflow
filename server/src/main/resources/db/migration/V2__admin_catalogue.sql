-- Student number on users: required for students, unique when present.
ALTER TABLE users ADD COLUMN student_number VARCHAR(32);

ALTER TABLE users ADD CONSTRAINT uq_users_student_number UNIQUE (student_number);
ALTER TABLE users ADD CONSTRAINT ck_users_student_number_required
    CHECK (role <> 'STUDENT' OR (student_number IS NOT NULL AND length(trim(student_number)) > 0));

CREATE TABLE edition_students (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    edition_id BIGINT      NOT NULL REFERENCES editions (id),
    student_id BIGINT      NOT NULL REFERENCES users (id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_edition_students UNIQUE (edition_id, student_id)
);

CREATE INDEX ix_edition_students_student_id ON edition_students (student_id);

CREATE TABLE milestones (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    edition_id  BIGINT       NOT NULL REFERENCES editions (id),
    name        VARCHAR(200) NOT NULL,
    description VARCHAR(2000) NOT NULL DEFAULT '',
    deadline    TIMESTAMPTZ  NOT NULL,
    position    INTEGER      NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_milestones_edition_name UNIQUE (edition_id, name),
    CONSTRAINT ck_milestones_position CHECK (position >= 1)
);

CREATE TABLE criteria (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    edition_id BIGINT        NOT NULL REFERENCES editions (id),
    name       VARCHAR(200)  NOT NULL,
    weight     NUMERIC(5, 2) NOT NULL,
    scale_min  NUMERIC(6, 2) NOT NULL,
    scale_max  NUMERIC(6, 2) NOT NULL,
    position   INTEGER       NOT NULL,
    created_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_criteria_edition_name UNIQUE (edition_id, name),
    CONSTRAINT ck_criteria_weight CHECK (weight > 0 AND weight <= 100),
    CONSTRAINT ck_criteria_scale CHECK (scale_min < scale_max),
    CONSTRAINT ck_criteria_position CHECK (position >= 1)
);
