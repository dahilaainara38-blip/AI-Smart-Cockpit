ALTER TABLE vehicle_command
    ADD COLUMN idempotency_payload_hash VARCHAR(64);
