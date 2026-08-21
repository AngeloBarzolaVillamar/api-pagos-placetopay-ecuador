CREATE TABLE payment_session (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id          BIGINT UNIQUE,
    merchant_reference  VARCHAR(64) NOT NULL UNIQUE,
    session_type        VARCHAR(20) NOT NULL DEFAULT 'PAYMENT',
    process_url         TEXT,
    status              VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    status_reason       VARCHAR(10),
    status_message      VARCHAR(255),
    status_date         TIMESTAMPTZ,
    description         TEXT,
    currency            VARCHAR(3) NOT NULL,
    amount_total        NUMERIC(14,2) NOT NULL,
    allow_partial       BOOLEAN NOT NULL DEFAULT false,
    subscribe           BOOLEAN NOT NULL DEFAULT false,
    return_url          TEXT NOT NULL,
    cancel_url          TEXT,
    ip_address          VARCHAR(46) NOT NULL,
    user_agent          VARCHAR(255) NOT NULL,
    locale              VARCHAR(5),
    payment_method      VARCHAR(100),
    skip_result         BOOLEAN NOT NULL DEFAULT false,
    no_buyer_fill       BOOLEAN NOT NULL DEFAULT false,
    expiration_at       TIMESTAMPTZ NOT NULL,
    buyer_data          JSONB,
    payer_data          JSONB,
    payment_data        JSONB,
    subscription_data   JSONB,
    metadata            JSONB,
    fields              JSONB,
    raw_request         JSONB NOT NULL,
    raw_response        JSONB,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_payment_session_status ON payment_session(status);
CREATE INDEX idx_payment_session_type ON payment_session(session_type);
CREATE INDEX idx_payment_session_expiration ON payment_session(expiration_at);
