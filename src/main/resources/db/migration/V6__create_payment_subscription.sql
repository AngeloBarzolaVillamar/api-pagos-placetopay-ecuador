CREATE TABLE payment_subscription (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_session_id  UUID NOT NULL REFERENCES payment_session(id),
    status              VARCHAR(20) NOT NULL,
    status_reason       VARCHAR(10),
    status_message      VARCHAR(255),
    status_date         TIMESTAMPTZ,
    type                VARCHAR(20) NOT NULL DEFAULT 'token',
    token               VARCHAR(255),
    subtoken            VARCHAR(50),
    franchise           VARCHAR(20),
    franchise_name      VARCHAR(50),
    issuer_name         VARCHAR(100),
    last_digits         VARCHAR(4),
    valid_until         DATE,
    installments        INTEGER,
    instrument_data     JSONB,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_payment_subscription_session ON payment_subscription(payment_session_id);
CREATE INDEX idx_payment_subscription_token ON payment_subscription(token);
