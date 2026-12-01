-- Trilha de auditoria das ações críticas (append-only: a aplicação só insere)
CREATE TABLE audit_logs (
    id             UUID          PRIMARY KEY,
    occurred_at    TIMESTAMPTZ   NOT NULL,
    actor_id       UUID,                       -- nulo em ações anônimas (cadastro, login)
    actor_role     VARCHAR(20),
    action         VARCHAR(60)   NOT NULL,
    resource_type  VARCHAR(40)   NOT NULL,
    resource_id    VARCHAR(64),
    outcome        VARCHAR(10)   NOT NULL CHECK (outcome IN ('SUCCESS', 'FAILURE')),
    error_code     VARCHAR(60),
    details        VARCHAR(500)
);

-- Histórico de um recurso ("quem mexeu nesta solicitação?")
CREATE INDEX idx_audit_resource ON audit_logs (resource_type, resource_id, occurred_at DESC);
-- Atividade de um usuário
CREATE INDEX idx_audit_actor ON audit_logs (actor_id, occurred_at DESC);
CREATE INDEX idx_audit_occurred ON audit_logs (occurred_at DESC);
