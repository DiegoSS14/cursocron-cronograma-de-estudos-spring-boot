CREATE TABLE study_plans (
    id          UUID PRIMARY KEY,
    title       VARCHAR(160) NOT NULL CHECK (LENGTH(TRIM(title)) > 0),
    target_exam VARCHAR(160) NOT NULL CHECK (LENGTH(TRIM(target_exam)) > 0),
    status      VARCHAR(20)  NOT NULL CHECK (status IN ('ATIVO', 'ARQUIVADO')),
    origin      VARCHAR(20)  NOT NULL CHECK (origin IN ('MANUAL', 'AI_GENERATED')),
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL
);

CREATE TABLE study_topics (
    id                 UUID PRIMARY KEY,
    plan_id            UUID         NOT NULL REFERENCES study_plans(id) ON DELETE CASCADE,
    block              VARCHAR(20)  NOT NULL CHECK (block IN ('PRINCIPAL', 'BAIXO_RISCO')),
    subject            VARCHAR(120) NOT NULL CHECK (LENGTH(TRIM(subject)) > 0),
    title              VARCHAR(240) NOT NULL CHECK (LENGTH(TRIM(title)) > 0),
    priority           VARCHAR(10)  NOT NULL CHECK (priority IN ('ALTA', 'MEDIA', 'BAIXA')),
    display_order      INTEGER      NOT NULL CHECK (display_order >= 0),
    recommended_action TEXT         NOT NULL CHECK (LENGTH(TRIM(recommended_action)) > 0),
    question_goal      INTEGER      NOT NULL CHECK (question_goal >= 0),
    status             VARCHAR(20)  NOT NULL CHECK (status IN ('NAO_INICIADO', 'EM_ANDAMENTO', 'DOMINADO')),
    archived           BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at         TIMESTAMPTZ  NOT NULL,
    updated_at         TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_study_topics_plan_block_order
    ON study_topics (plan_id, block, archived, display_order);

