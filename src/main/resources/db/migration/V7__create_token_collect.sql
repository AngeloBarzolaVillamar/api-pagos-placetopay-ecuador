CREATE TABLE token_collect (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_subscription_id UUID REFERENCES payment_subscription(id),
    reference               VARCHAR(64) NOT NULL,
    description             TEXT,
    currency                VARCHAR(3) NOT NULL,
    amount_total            NUMERIC(14,2) NOT NULL,
    status                  VARCHAR(20) NOT NULL,
    status_reason           VARCHAR(10),
    status_message          VARCHAR(255),
    status_date             TIMESTAMPTZ,
    internal_reference      BIGINT,
    "authorization"         VARCHAR(30),
    receipt                 VARCHAR(30),
    franchise               VARCHAR(20),
    payment_method          VARCHAR(20),
    payer_data              JSONB,
    raw_request             JSONB NOT NULL,
    raw_response            JSONB NOT NULL,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_token_collect_subscription ON token_collect(payment_subscription_id);
CREATE INDEX idx_token_collect_reference ON token_collect(reference);
CREATE INDEX idx_token_collect_status ON token_collect(status);
