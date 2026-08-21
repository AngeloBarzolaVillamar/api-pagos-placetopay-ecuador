CREATE TABLE webhook_log (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id          BIGINT,
    reference           VARCHAR(64),
    status              VARCHAR(20),
    status_reason       VARCHAR(10),
    status_message      VARCHAR(255),
    status_date         TIMESTAMPTZ,
    signature           VARCHAR(255),
    signature_valid     BOOLEAN NOT NULL DEFAULT false,
    signature_algorithm VARCHAR(10),
    processed           BOOLEAN NOT NULL DEFAULT false,
    processed_at        TIMESTAMPTZ,
    payload             JSONB NOT NULL,
    received_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_webhook_log_request_id ON webhook_log(request_id);
CREATE INDEX idx_webhook_log_processed ON webhook_log(processed);
