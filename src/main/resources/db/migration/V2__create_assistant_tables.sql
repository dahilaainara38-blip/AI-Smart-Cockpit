CREATE TABLE assistant_session (
    id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    vehicle_id VARCHAR(32) NOT NULL,
    session_name VARCHAR(128) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_assistant_session_vehicle
        FOREIGN KEY (vehicle_id) REFERENCES vehicle (id)
);

CREATE TABLE assistant_message (
    id VARCHAR(64) PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL,
    message_role VARCHAR(16) NOT NULL,
    content LONGTEXT NOT NULL,
    message_type VARCHAR(32) NOT NULL,
    tool_name VARCHAR(64),
    command_id VARCHAR(64),
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_assistant_message_session
        FOREIGN KEY (session_id) REFERENCES assistant_session (id)
);

CREATE INDEX idx_assistant_message_session_created
    ON assistant_message (session_id, created_at);
