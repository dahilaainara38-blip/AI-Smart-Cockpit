CREATE TABLE assistant_shadow_audit (
    audit_id VARCHAR(64) PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL,
    user_message LONGTEXT NOT NULL,
    interpreter VARCHAR(64),
    intent_type VARCHAR(64),
    selected_actions_json LONGTEXT,
    executed_command_ids_json LONGTEXT,
    risk_level VARCHAR(16) NOT NULL,
    status VARCHAR(32) NOT NULL,
    verdict VARCHAR(32),
    confidence DOUBLE,
    reason VARCHAR(1000),
    suggested_intent_json LONGTEXT,
    model_name VARCHAR(128),
    duration_ms BIGINT,
    error_message VARCHAR(512),
    created_at TIMESTAMP(6) NOT NULL,
    completed_at TIMESTAMP(6),
    CONSTRAINT fk_shadow_audit_session
        FOREIGN KEY (session_id) REFERENCES assistant_session (id)
);

CREATE INDEX idx_shadow_audit_session_created
    ON assistant_shadow_audit (session_id, created_at);

CREATE INDEX idx_shadow_audit_verdict_created
    ON assistant_shadow_audit (verdict, created_at);
