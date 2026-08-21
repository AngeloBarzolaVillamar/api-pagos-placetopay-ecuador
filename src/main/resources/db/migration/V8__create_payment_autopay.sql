CREATE TABLE payment_autopay (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_session_id  UUID NOT NULL REFERENCES payment_session(id),
    autopay_id          VARCHAR(255),
    site_id             VARCHAR(50),
    status              VARCHAR(20) NOT NULL,
    status_reason       VARCHAR(10),
    status_message      VARCHAR(255),
    status_date         TIMESTAMPTZ,
    reference           VARCHAR(64),
    description         TEXT,
    action              VARCHAR(10),
    due_day             INTEGER,
    recurring_type      VARCHAR(20),
    periodicity         VARCHAR(5),
    interval            INTEGER,
    max_periods         INTEGER,
    start_date          DATE,
    next_payment        DATE,
    due_date            DATE,
    notification_url    TEXT,
    currency            VARCHAR(3),
    amount_total        NUMERIC(14,2),
    payer_data          JSONB,
    instrument_data     JSONB,
    additional_data     JSONB,
    accepted_at         TIMESTAMPTZ,
    raw_response        JSONB,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_payment_autopay_session ON payment_autopay(payment_session_id);
CREATE INDEX idx_payment_autopay_id ON payment_autopay(autopay_id);
CREATE INDEX idx_payment_autopay_reference ON payment_autopay(reference);
CREATE INDEX idx_payment_autopay_status ON payment_autopay(status);
