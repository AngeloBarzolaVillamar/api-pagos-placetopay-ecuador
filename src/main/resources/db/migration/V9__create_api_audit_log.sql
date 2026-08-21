CREATE TABLE api_audit_log (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    api_endpoint    VARCHAR(100) NOT NULL,
    http_method     VARCHAR(10) NOT NULL,
    request_body    JSONB,
    response_body   JSONB,
    http_status     INTEGER,
    duration_ms     INTEGER,
    correlation_id  VARCHAR(50),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_api_audit_log_endpoint ON api_audit_log(api_endpoint);
CREATE INDEX idx_api_audit_log_correlation ON api_audit_log(correlation_id);
CREATE INDEX idx_api_audit_log_created ON api_audit_log(created_at);
