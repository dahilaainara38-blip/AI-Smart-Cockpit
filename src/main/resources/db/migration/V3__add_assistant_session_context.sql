CREATE TABLE assistant_session_context (
    session_id VARCHAR(64) PRIMARY KEY,
    state VARCHAR(32) NOT NULL,
    pending_tool VARCHAR(64),
    pending_parameters_json LONGTEXT,
    pending_expires_at TIMESTAMP(6),
    last_command_id VARCHAR(64),
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_assistant_context_session
        FOREIGN KEY (session_id) REFERENCES assistant_session (id)
);

INSERT INTO assistant_session_context (
    session_id,
    state,
    pending_tool,
    pending_parameters_json,
    pending_expires_at,
    last_command_id,
    updated_at
)
SELECT
    id,
    'IDLE',
    NULL,
    NULL,
    NULL,
    NULL,
    CURRENT_TIMESTAMP
FROM assistant_session;
