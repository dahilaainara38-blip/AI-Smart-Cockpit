CREATE TABLE vehicle (
    id VARCHAR(32) PRIMARY KEY,
    vehicle_name VARCHAR(128) NOT NULL,
    vehicle_type VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL
);

CREATE TABLE vehicle_state_snapshot (
    vehicle_id VARCHAR(32) PRIMARY KEY,
    state_json LONGTEXT NOT NULL,
    state_version BIGINT NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_vehicle_state_vehicle
        FOREIGN KEY (vehicle_id) REFERENCES vehicle (id)
);

CREATE TABLE vehicle_command (
    command_id VARCHAR(64) PRIMARY KEY,
    vehicle_id VARCHAR(32) NOT NULL,
    requested_by VARCHAR(64) NOT NULL,
    command_type VARCHAR(64) NOT NULL,
    parameters_json LONGTEXT NOT NULL,
    status VARCHAR(32) NOT NULL,
    result_json LONGTEXT,
    error_code VARCHAR(64),
    error_message VARCHAR(512),
    idempotency_key VARCHAR(128),
    created_at TIMESTAMP(6) NOT NULL,
    completed_at TIMESTAMP(6),
    CONSTRAINT fk_vehicle_command_vehicle
        FOREIGN KEY (vehicle_id) REFERENCES vehicle (id)
);

CREATE UNIQUE INDEX uk_vehicle_command_idempotency
    ON vehicle_command (vehicle_id, idempotency_key);

INSERT INTO vehicle (
    id,
    vehicle_name,
    vehicle_type,
    status,
    created_at,
    updated_at
) VALUES (
    'CAR-001',
    '虚拟智能座舱测试车',
    'SIMULATED',
    'ONLINE',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

INSERT INTO vehicle_state_snapshot (
    vehicle_id,
    state_json,
    state_version,
    updated_at
) VALUES (
    'CAR-001',
    '{"vehicleId":"CAR-001","online":true,"powerState":"OFF","parkingState":"PARKED","batteryLevel":78,"climate":{"power":true,"temperature":26,"fanLevel":2,"mode":"AUTO"},"seat":{"ventilation":0,"heating":0},"doors":{"locked":true}}',
    1,
    CURRENT_TIMESTAMP
);
