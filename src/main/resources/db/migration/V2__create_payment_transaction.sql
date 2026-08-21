CREATE TABLE payment_transaction (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_session_id      UUID NOT NULL REFERENCES payment_session(id),
    internal_reference      BIGINT,
    reference               VARCHAR(64),
    status                  VARCHAR(20) NOT NULL,
    status_reason           VARCHAR(10),
    status_message          VARCHAR(255),
    status_date             TIMESTAMPTZ,
    payment_method          VARCHAR(20),
    payment_method_name     VARCHAR(50),
    issuer_name             VARCHAR(100),
    franchise               VARCHAR(20),
    authorization_code      VARCHAR(30),
    receipt                 VARCHAR(30),
    refunded                BOOLEAN NOT NULL DEFAULT false,
    amount_from_currency    VARCHAR(3),
    amount_from_total       NUMERIC(14,2),
    amount_to_currency      VARCHAR(3),
    amount_to_total         NUMERIC(14,2),
    amount_factor           NUMERIC(10,4),
    processor_fields        JSONB,
    dispersion              JSONB,
    agreement               VARCHAR(50),
    agreement_type          VARCHAR(20),
    discount                JSONB,
    raw_response            JSONB NOT NULL,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_payment_transaction_session ON payment_transaction(payment_session_id);
CREATE INDEX idx_payment_transaction_internal_ref ON payment_transaction(internal_reference);
CREATE INDEX idx_payment_transaction_status ON payment_transaction(status);
