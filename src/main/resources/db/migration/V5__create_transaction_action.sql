CREATE TABLE transaction_action (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_transaction_id  UUID NOT NULL REFERENCES payment_transaction(id),
    internal_reference      BIGINT NOT NULL,
    action                  VARCHAR(20) NOT NULL,
    amount_currency         VARCHAR(3),
    amount_total            NUMERIC(14,2),
    status                  VARCHAR(20) NOT NULL,
    status_reason           VARCHAR(10),
    status_message          VARCHAR(255),
    status_date             TIMESTAMPTZ,
    "authorization"         VARCHAR(30),
    raw_request             JSONB NOT NULL,
    raw_response            JSONB NOT NULL,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_transaction_action_transaction ON transaction_action(payment_transaction_id);
CREATE INDEX idx_transaction_action_internal_ref ON transaction_action(internal_reference);
CREATE INDEX idx_transaction_action_action ON transaction_action(action);
