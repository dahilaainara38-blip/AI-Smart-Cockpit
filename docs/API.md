# API V1

All responses use the following envelope:

```json
{
  "success": true,
  "code": "OK",
  "message": "operation result",
  "data": {},
  "occurredAt": "2026-11-30T10:00:00Z"
}
```

## Health

`GET /api/v1/health`

Returns the backend status.

## Vehicle state

`GET /api/v1/vehicles/{vehicleId}/status`

Returns the vehicle state and the current `stateVersion`.

Available demo vehicle: `CAR-001`.

## Execute vehicle command

`POST /api/v1/vehicles/{vehicleId}/commands`

Optional header:

```text
Idempotency-Key: unique-client-request-key
```

Request:

```json
{
  "commandType": "SET_CLIMATE_TEMPERATURE",
  "parameters": {
    "temperature": 24
  }
}
```

Supported temperature range: 16 to 30 degrees Celsius.

Successful response data:

```json
{
  "commandId": "CMD-...",
  "vehicleId": "CAR-001",
  "commandType": "SET_CLIMATE_TEMPERATURE",
  "status": "SUCCEEDED",
  "state": {},
  "stateVersion": 2,
  "message": "device command executed",
  "createdAt": "2026-11-30T10:00:00",
  "completedAt": "2026-11-30T10:00:00"
}
```

The returned state comes from the simulated device after execution.

## Command result

`GET /api/v1/commands/{commandId}`

Returns the stored command status and the actual device result.
