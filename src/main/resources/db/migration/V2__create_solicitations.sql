CREATE TABLE solicitations (
    id                 UUID          PRIMARY KEY,
    client_id          UUID          NOT NULL REFERENCES users (id),
    status             VARCHAR(20)   NOT NULL
                       CHECK (status IN ('DRAFT', 'SUBMITTED', 'IN_REVIEW', 'APPROVED', 'REJECTED')),
    -- Próxima etapa pendente do wizard (1..3); 4 = todas concluídas, pronta para submit
    current_step       SMALLINT      NOT NULL CHECK (current_step BETWEEN 1 AND 4),

    -- Etapa 1: dados básicos
    service_type       VARCHAR(20)   CHECK (service_type IN ('INSTALLATION', 'MAINTENANCE', 'INSPECTION')),
    title              VARCHAR(80),
    description        VARCHAR(1000),

    -- Etapa 2: endereço (rua/bairro/cidade/UF vêm do ViaCEP)
    cep                CHAR(8),
    street             VARCHAR(200),
    neighborhood       VARCHAR(120),
    city               VARCHAR(120),
    state              CHAR(2),
    address_number     VARCHAR(20),
    complement         VARCHAR(120),

    -- Etapa 3: confirmação
    priority           VARCHAR(10)   CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH')),
    preferred_date     DATE,
    estimated_value    NUMERIC(12, 2) CHECK (estimated_value >= 0),
    terms_accepted     BOOLEAN       NOT NULL DEFAULT FALSE,

    -- Fluxo de análise
    submitted_at       TIMESTAMPTZ,
    reviewer_id        UUID          REFERENCES users (id),
    review_started_at  TIMESTAMPTZ,
    decided_at         TIMESTAMPTZ,
    decision_comment   VARCHAR(1000),

    created_at         TIMESTAMPTZ   NOT NULL,
    updated_at         TIMESTAMPTZ   NOT NULL,
    version            BIGINT        NOT NULL DEFAULT 0
);

-- "Minhas solicitações" do cliente, mais recentes primeiro
CREATE INDEX idx_solicitations_client_created ON solicitations (client_id, created_at DESC);
