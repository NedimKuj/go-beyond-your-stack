CREATE TABLE IF NOT EXISTS profile (
    id                  UUID PRIMARY KEY,
    name                VARCHAR(80)        NOT NULL,
    years_of_experience INT                NOT NULL,
    goal                CHARACTER VARYING  NOT NULL,
    adjustments         CHARACTER VARYING  NOT NULL,
    hours_per_week      INT                NOT NULL
);

CREATE TABLE IF NOT EXISTS skill_level (
    profile_id UUID        NOT NULL REFERENCES profile (id) ON DELETE CASCADE,
    position   INT         NOT NULL,
    skill_id   INT         NOT NULL,
    level      VARCHAR(20) NOT NULL,
    years      INT         NOT NULL,
    PRIMARY KEY (profile_id, position)
);

CREATE TABLE IF NOT EXISTS learning_plan (
    id             UUID PRIMARY KEY,
    profile_id     UUID NOT NULL UNIQUE REFERENCES profile (id) ON DELETE CASCADE,
    hours_per_week INT  NOT NULL,
    last_change    CHARACTER VARYING,
    step_order     CHARACTER VARYING
);

-- Added after the first release: databases created before then get the column here.
ALTER TABLE learning_plan ADD COLUMN IF NOT EXISTS step_order CHARACTER VARYING;

CREATE TABLE IF NOT EXISTS path_step (
    plan_id         UUID         NOT NULL REFERENCES learning_plan (id) ON DELETE CASCADE,
    position        INT          NOT NULL,
    skill_id        INT          NOT NULL,
    skill_name      VARCHAR(100) NOT NULL,
    from_level      VARCHAR(20)  NOT NULL,
    target_level    VARCHAR(20)  NOT NULL,
    reason          VARCHAR(20)  NOT NULL,
    estimated_hours INT          NOT NULL,
    status          VARCHAR(10)  NOT NULL,
    completed_at    TIMESTAMP WITH TIME ZONE,
    head_start      CHARACTER VARYING,
    PRIMARY KEY (plan_id, position)
);

-- Added after the first release: databases created before then get the column here.
ALTER TABLE path_step ADD COLUMN IF NOT EXISTS head_start CHARACTER VARYING;

CREATE TABLE IF NOT EXISTS path_step_prerequisite (
    plan_id               UUID         NOT NULL,
    position              INT          NOT NULL,
    prerequisite_position INT          NOT NULL,
    id                    INT          NOT NULL,
    name                  VARCHAR(100) NOT NULL,
    PRIMARY KEY (plan_id, position, prerequisite_position),
    FOREIGN KEY (plan_id, position) REFERENCES path_step (plan_id, position) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS daily_routine (
    id                UUID PRIMARY KEY,
    profile_id        UUID NOT NULL UNIQUE REFERENCES profile (id) ON DELETE CASCADE,
    minutes_per_day   INT  NOT NULL,
    step_skill_id     INT  NOT NULL,
    minutes_into_step INT  NOT NULL,
    last_session_on   DATE,
    sessions_done     INT  NOT NULL
);
