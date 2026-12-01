CREATE TABLE users (
    id            UUID         PRIMARY KEY,
    name          VARCHAR(120) NOT NULL,
    email         VARCHAR(160) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('CLIENT', 'ANALYST', 'ADMIN')),
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE INDEX idx_users_role ON users (role);

-- UFs atendidas por cada analista (coverage)
CREATE TABLE user_coverage_ufs (
    user_id UUID    NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    uf      CHAR(2) NOT NULL,
    PRIMARY KEY (user_id, uf)
);
