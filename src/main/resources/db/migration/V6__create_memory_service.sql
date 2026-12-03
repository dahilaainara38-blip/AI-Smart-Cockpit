CREATE TABLE assistant_session_summary (
    session_id VARCHAR(64) PRIMARY KEY,
    summary_json LONGTEXT NOT NULL,
    through_message_id VARCHAR(64),
    through_turn INT NOT NULL,
    summary_tokens INT NOT NULL,
    version BIGINT NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_session_summary_session
        FOREIGN KEY (session_id) REFERENCES assistant_session (id)
);

CREATE TABLE user_memory (
    id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    vehicle_id VARCHAR(32) NOT NULL,
    memory_type VARCHAR(32) NOT NULL,
    memory_key VARCHAR(128) NOT NULL,
    memory_value_json LONGTEXT NOT NULL,
    source VARCHAR(32) NOT NULL,
    confidence DECIMAL(5,4) NOT NULL,
    status VARCHAR(32) NOT NULL,
    source_session_id VARCHAR(64),
    source_message_id VARCHAR(64),
    version BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    expires_at TIMESTAMP(6)
);

CREATE UNIQUE INDEX uk_user_memory_scope_key
    ON user_memory (user_id, vehicle_id, memory_key);

CREATE INDEX idx_user_memory_status
    ON user_memory (user_id, status, updated_at);

CREATE TABLE memory_candidate (
    id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    vehicle_id VARCHAR(32) NOT NULL,
    memory_key VARCHAR(128) NOT NULL,
    memory_value_json LONGTEXT NOT NULL,
    source VARCHAR(32) NOT NULL,
    confidence DECIMAL(5,4) NOT NULL,
    status VARCHAR(32) NOT NULL,
    source_session_id VARCHAR(64),
    source_message_id VARCHAR(64),
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL
);

CREATE INDEX idx_memory_candidate_status
    ON memory_candidate (user_id, status, updated_at);

CREATE TABLE memory_change_log (
    id VARCHAR(64) PRIMARY KEY,
    memory_id VARCHAR(64) NOT NULL,
    user_id VARCHAR(64) NOT NULL,
    action VARCHAR(32) NOT NULL,
    before_json LONGTEXT,
    after_json LONGTEXT,
    actor VARCHAR(64) NOT NULL,
    reason VARCHAR(512),
    created_at TIMESTAMP(6) NOT NULL
);

CREATE INDEX idx_memory_change_user_time
    ON memory_change_log (user_id, created_at);

CREATE TABLE user_memory_settings (
    user_id VARCHAR(64) PRIMARY KEY,
    extraction_enabled BOOLEAN NOT NULL,
    retrieval_enabled BOOLEAN NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL
);

ALTER TABLE assistant_session_context
    ADD COLUMN active_item_type VARCHAR(32);

ALTER TABLE assistant_session_context
    ADD COLUMN active_items_json LONGTEXT;

ALTER TABLE assistant_session_context
    ADD COLUMN active_index INT;

ALTER TABLE assistant_session_context
    ADD COLUMN last_successful_command_id VARCHAR(64);
