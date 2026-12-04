DELETE FROM assistant_message;
DELETE FROM assistant_session_context;
DELETE FROM assistant_session_summary;
DELETE FROM assistant_session;
DELETE FROM vehicle_command;
DELETE FROM memory_change_log;
DELETE FROM memory_candidate;
DELETE FROM user_memory;
DELETE FROM user_memory_settings;

UPDATE vehicle_state_snapshot
SET state_json = '{"vehicleId":"CAR-001","online":true,"powerState":"OFF","parkingState":"PARKED","batteryLevel":78,"climate":{"power":true,"temperature":26,"fanLevel":2,"mode":"AUTO"},"seat":{"ventilation":0,"heating":0},"doors":{"locked":true},"windows":{"positions":{"FRONT_LEFT":0,"FRONT_RIGHT":0,"REAR_LEFT":0,"REAR_RIGHT":0}},"ambientLight":{"power":false,"color":"#83C7C1","brightness":40},"audio":{"volume":35,"muted":false,"playing":false,"track":"","artist":""},"airCare":{"mode":"AUTO","humidity":45,"ionizer":false}}',
    state_version = 1,
    updated_at = CURRENT_TIMESTAMP
WHERE vehicle_id = 'CAR-001';
