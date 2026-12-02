CREATE TABLE eval_turn (
    id VARCHAR(64) PRIMARY KEY,
    run_id VARCHAR(64) NOT NULL,
    session_id VARCHAR(64) NOT NULL,
    turn_index INT NOT NULL,
    query_text LONGTEXT NOT NULL,
    reply_text LONGTEXT NOT NULL,
    spoken_text LONGTEXT NOT NULL,
    status VARCHAR(32) NOT NULL,
    interpreter VARCHAR(64),
    faults_json LONGTEXT,
    tool_calls_json LONGTEXT,
    model_calls_json LONGTEXT,
    messages_json LONGTEXT,
    response_json LONGTEXT NOT NULL,
    llm_call_count INT NOT NULL,
    input_tokens INT NOT NULL,
    output_tokens INT NOT NULL,
    duration_ms BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL
);

CREATE INDEX idx_eval_turn_run_created
    ON eval_turn (run_id, created_at);

CREATE INDEX idx_eval_turn_session_created
    ON eval_turn (session_id, created_at);

CREATE TABLE eval_model_call (
    id VARCHAR(64) PRIMARY KEY,
    turn_id VARCHAR(64) NOT NULL,
    call_index INT NOT NULL,
    model_name VARCHAR(128) NOT NULL,
    messages_json LONGTEXT NOT NULL,
    input_tokens INT NOT NULL,
    output_tokens INT NOT NULL,
    status VARCHAR(32) NOT NULL,
    error_type VARCHAR(128),
    duration_ms BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_eval_model_call_turn
        FOREIGN KEY (turn_id) REFERENCES eval_turn (id)
);

CREATE INDEX idx_eval_model_call_turn
    ON eval_model_call (turn_id, call_index);
