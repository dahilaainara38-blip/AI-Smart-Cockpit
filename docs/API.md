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

Reusing a key with identical command parameters returns the original command.
Reusing it with different parameters returns HTTP 409 with code
`IDEMPOTENCY_KEY_REUSED`.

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

Additional white-listed command types:

| commandType | Parameters |
|---|---|
| `SET_CLIMATE_POWER` | `power` boolean |
| `SET_SEAT_VENTILATION` | `level` 0–3 |
| `SET_WINDOW_POSITION` | `position` and `percent` 0–100 |
| `SET_AMBIENT_LIGHT` | combination of `power`, hex `color`, `brightness` 0–100 |
| `SET_DOOR_LOCK` | `locked` boolean |
| `SET_CLIMATE_MODE` | `mode`: `AUTO`, `COOL`, `HEAT`, `DRY`, `FAN` |
| `SET_CLIMATE_FAN_LEVEL` | `level` 0–5 |
| `SET_AIR_CARE_MODE` | `mode`: `AUTO`, `HUMIDIFY`, `CLEAN`; optional `humidity` 20–80 and `ionizer` |
| `SET_VOLUME` | combination of `volume` 0–100 and `muted` boolean |
| `SET_MEDIA_PLAYBACK` | `playing`, mock `track`, mock `artist` |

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

## Vehicle realtime events

`WS /ws/v1/vehicles/{vehicleId}`

The client subscribes with a WebSocket connection:

```text
ws://localhost:5173/ws/v1/vehicles/CAR-001
```

The Vite development server proxies `/ws` to `ws://localhost:8080`.
For a separately deployed frontend, set `VITE_WS_BASE_URL` to the backend
WebSocket origin, for example `wss://cockpit.example.com`.

Event envelope:

```json
{
  "eventId": "EVT-...",
  "eventType": "DEVICE_STATE_CHANGED",
  "vehicleId": "CAR-001",
  "commandId": "CMD-...",
  "occurredAt": "2026-12-01T10:00:00Z",
  "payload": {
    "state": {},
    "stateVersion": 2
  }
}
```

Event types:

| eventType | Payload | Meaning |
|---|---|---|
| `COMMAND_STATUS_CHANGED` | `commandType`, `status`, `message` | Final command state |
| `DEVICE_STATE_CHANGED` | `state`, `stateVersion` | Actual device state after a successful command |

Events are emitted only after the database transaction commits. An idempotent
replay does not emit duplicate events.

Clients should ignore duplicate `eventId` values and must not replace a newer
state with an event whose `stateVersion` is lower. After reconnecting, clients
should call the REST status endpoint to restore the latest complete snapshot.

Browser origins are restricted by the backend
`WS_ALLOWED_ORIGIN_PATTERNS` setting. Local development defaults to
`http://localhost:*` and `http://127.0.0.1:*`.

## Assistant session

`POST /api/v1/assistant/sessions`

Creates an assistant session. Optional development headers:

```text
X-User-Id: demo-user
X-Vehicle-Id: CAR-001
```

When omitted, the backend falls back to `demo-user` / `CAR-001`. These headers are
request-scope inputs, not an authentication mechanism.

## Assistant turn

`POST /api/v1/assistant/turns`

The optional `Idempotency-Key` header is supported. `X-User-Id` and `X-Vehicle-Id`
can be supplied with the same development fallback rules as session creation.

Request:

```json
{
  "message": "把空调调到24度",
  "sessionId": "SES-..."
}
```

Omit `sessionId` on the first turn to let the backend create a session.

Response data:

```json
{
  "sessionId": "SES-...",
  "reply": "已把空调设置为24摄氏度",
  "spokenText": "已把空调设置为24摄氏度",
  "interpreter": "RULE_FAST",
  "intent": {
    "type": "EXECUTE_VEHICLE_ACTIONS",
    "targetTemperature": null,
    "relativeDelta": null,
    "actions": [
      {
        "tool": "set_climate_temperature",
        "parameters": {
          "temperature": 24
        }
      }
    ]
  },
  "toolName": "set_climate_temperature",
  "command": {},
  "commands": [],
  "cards": [],
  "sessionState": "IDLE"
}
```

The interpreter supports explicit and relative vehicle controls, implicit comfort
requests, deterministic domain workflows and long-term-memory operations. Every
vehicle-control path calls the same `VehicleControlService` used by the manual
control interface.

Vehicle commands are registered through `VehicleCommandCatalog`. The catalog is the
single source for the accepted tool list, strict JSON parameter types, field-level
validation codes, device state transitions, confirmation metadata and Java receipt
text. Numeric strings such as `"24"` are rejected for integer fields; clients must
send JSON numbers.

Explicit high-frequency vehicle commands use `RULE_FAST` and skip the model while
still writing command audit and session memory.

When DeepSeek is configured for other natural-language requests, `interpreter`
is returned as `DEEPSEEK`.
Model failures automatically fall back to the rule-based interpreter, in which
case the response reports `RULE_BASED`.

For dynamic inspection requests, `interpreter` can also be:

- `DEEPSEEK_CONVERSATION`: a contextual advice or follow-up question was answered
  by DeepSeek before generic domain routing. The role and tone come from
  `ASSISTANT_PERSONA_PROMPT`; backend safety rules are always appended.
- `DEEPSEEK_TOOL_CALL`: read-only Spring AI tools were called before planning.
- `DEEPSEEK_DYNAMIC`: dynamic planning completed without a read-only tool call.
- `DEEPSEEK_TOOL_CONFIRMATION`: Spring AI paused write tool calls before execution.
- `DOMAIN_WORKFLOW`: Java queried a Mock domain and made any conditional decision
  without asking the language model to control the vehicle.
- `MEMORY_SERVICE`: Java retrieved or updated session/long-term memory without
  asking the model to execute a vehicle action.

Context-dependent requests such as “根据这个天气，你有什么建议？” use
`DEEPSEEK_CONVERSATION`. The response may recommend a setting but cannot execute it;
an actual vehicle change still requires an explicit command and the normal Java
validation and confirmation flow.

Assistant context keeps the latest 10 conversation turns. Older turns are folded
into a bounded structured summary. Working memory also tracks current card
options and recent commands for references such as “第二个” and
“刚才最后设置了什么”.

If the structured intent interpreter returns `UNSUPPORTED`, unsupported natural
language is passed to the conversation advisor instead of immediately returning
the generic capability prompt. This covers greetings, broad chat and requests
that need clarification without inventing a vehicle action.

Cross-domain requests can return business cards and ordered domain/vehicle tool
calls. For example:

```text
看看目的地天气，如果下雨就不放音乐了，空调开除湿
  → get_weather
  → set_media_playback(playing=false)
  → set_climate_mode(mode=DRY)
```

Weather and restaurant are read-only Mock services. Their outputs use the
structured `cards` field with `WEATHER`, `MUSIC` or `RESTAURANTS` card types.
Volume and media playback are real commands in the same vehicle audit,
idempotency and WebSocket synchronization chain as other vehicle controls.

An indirect request returns `PROPOSE_CLIMATE_TEMPERATURE` and
`sessionState=AWAITING_CONFIRMATION` without creating a vehicle command. Send
the next turn with the same `sessionId` and a message such as `可以` or `不用`.
Confirmation responses use `interpreter=CONFIRMATION`. Pending actions expire
after two minutes.

Multi-action requests return ordered actions and an independent command result
for each device operation:

```json
{
  "intent": {
    "type": "EXECUTE_VEHICLE_ACTIONS",
    "actions": [
      {
        "tool": "set_climate_temperature",
        "parameters": {
          "temperature": 24
        }
      },
      {
        "tool": "set_seat_ventilation",
        "parameters": {
          "level": 1
        }
      }
    ]
  },
  "toolName": "vehicle_workflow",
  "commands": [
    {
      "commandId": "CMD-...",
      "commandType": "SET_CLIMATE_TEMPERATURE",
      "status": "SUCCEEDED"
    },
    {
      "commandId": "CMD-...",
      "commandType": "SET_SEAT_VENTILATION",
      "status": "SUCCEEDED"
    }
  ]
}
```

## Speech transcription

`POST /api/v1/speech/transcriptions`

The backend selects its implementation with `SPEECH_PROVIDER=placeholder`
(default) or `SPEECH_PROVIDER=aliyun`.

Multipart request:

| Field | Required | Description |
|---|---|---|
| `audio` | Yes | Audio recording with an `audio/*` content type, up to 10 MB |
| `demoTranscript` | No | Demo text used by the placeholder ASR provider |

The browser recorder produces a mono 16 kHz WAV file. Aliyun short sentence
recognition uses the project AppKey, a cached temporary NLS token, and the
`/stream/v1/asr` REST API.

Without `demoTranscript`, the placeholder provider returns the configured
`SPEECH_PLACEHOLDER_TRANSCRIPT`, which defaults to `把空调调到24度`.

```json
{
  "requestId": "ASR-...",
  "provider": "PLACEHOLDER",
  "status": "PLACEHOLDER",
  "transcript": "把空调调到24度",
  "confidence": null,
  "audioBytes": 18432
}
```

The placeholder does not claim to understand the uploaded audio, so
`confidence` is `null`. The frontend places the transcript in the assistant
input for user review before sending it to the Agent.

## Speech synthesis

`POST /api/v1/speech/syntheses`

Request:

```json
{
  "text": "空调已设置为24摄氏度"
}
```

Placeholder response:

```json
{
  "requestId": "TTS-...",
  "provider": "PLACEHOLDER",
  "status": "PLACEHOLDER",
  "text": "空调已设置为24摄氏度",
  "format": "audio/mpeg",
  "audioUrl": null,
  "audioBase64": null
}
```

The frontend uses the browser `speechSynthesis` API as a local demo fallback
when the provider returns no audio. Replacing the backend `SpeechProvider`
implementation will enable cloud audio without changing the UI contract.

With `SPEECH_PROVIDER=aliyun`, the backend calls `/stream/v1/tts`, returns the
generated MP3 or WAV as Base64, and reports `provider=ALIYUN`. Text longer than
300 characters is split at sentence boundaries and synthesized in segments.

Aliyun configuration:

```text
SPEECH_PROVIDER=aliyun
ALIYUN_ACCESS_KEY_ID=...
ALIYUN_ACCESS_KEY_SECRET=...
ALIYUN_NLS_APP_KEY=...
ALIYUN_NLS_REGION=cn-shanghai
ALIYUN_NLS_TOKEN_ENDPOINT=https://nls-meta.cn-shanghai.aliyuncs.com/
ALIYUN_NLS_GATEWAY_URL=https://nls-gateway-cn-shanghai.aliyuncs.com
ALIYUN_TTS_VOICE=siqi
ALIYUN_TTS_FORMAT=mp3
ALIYUN_SAMPLE_RATE=24000
ALIYUN_TTS_VOLUME=55
ALIYUN_TTS_SPEECH_RATE=-80
ALIYUN_TTS_PITCH_RATE=-20
```

Aliyun synthesizes `volume` in the range 0 to 100 and `speech_rate` /
`pitch_rate` in the range -500 to 500. The default `siqi` profile uses a gentler
24 kHz female voice, subtle lower pitch and a slightly slower speaking rate.
Available voices depend on the Aliyun account and AppKey.

Credentials are read only by the backend. Tokens and complete signed URLs must
not be logged or returned to the browser.

## Shadow interpretation audit

`GET /api/v1/assistant/audits`

Returns the latest 50 asynchronous semantic-review records. This is a technical
observability surface; the shadow critic never executes tools or changes the
authoritative session context.

Each record contains:

- latest user message and selected interpreter/intent;
- selected actions and executed command IDs;
- `LOW`, `MEDIUM` or `HIGH` risk;
- `PENDING`, `COMPLETED` or `FAILED` status;
- `MATCH`, `POSSIBLE_MISMATCH`, `UNSAFE` or `UNCERTAIN` verdict;
- confidence, reason, duration and Critic model name.

Configuration:

```text
ASSISTANT_SHADOW_AUDIT_ENABLED=true
ASSISTANT_SHADOW_AUDIT_SAMPLE_RATE=1.0
ASSISTANT_SHADOW_AUDIT_SKIP_RULE_FAST=true
```

`RULE_FAST` is skipped by default so A3 high-frequency commands retain
`llmCallCount=0`. A `POSSIBLE_MISMATCH` result is evidence for review; it does not
automatically issue an inverse command or rewrite the pending task.

The audit endpoint is a development and competition observability surface. It must
be protected by the formal user/administrator authorization layer before production
deployment.

## Realtime speech recognition

`WS /ws/v1/speech/realtime`

The browser sends mono 16 kHz 16-bit PCM in binary WebSocket frames. JSON text
frames carry control commands and recognition events.

Server events:

| type | Meaning |
|---|---|
| `READY` | Aliyun `TranscriptionStarted`; binary audio may now be sent |
| `PARTIAL` | Interim recognition text |
| `SENTENCE` | VAD detected sentence end; `text` is the final sentence |
| `COMPLETED` | Aliyun processing completed |
| `ERROR` | Token, connection, protocol, or recognition error |

Control:

```text
STOP
```

Send `STOP` after the final binary audio frame. The frontend automatically sends
it when a `SENTENCE` event arrives, implementing silence-based submission.

Example event:

```json
{
  "type": "PARTIAL",
  "text": "把空调调到",
  "message": null,
  "taskId": "640bc797bb684bd69601856513070001",
  "confidence": null,
  "index": 1
}
```

The backend keeps the AccessKey and temporary NLS token. The browser never
connects directly to Alibaba Cloud.

## Memory service

Long-term memories use the server-side development user during the current
single-user demo. The browser never supplies `userId` or `vehicleId`.

### List active memories

```http
GET /api/v1/memories
```

Each item contains:

- `id`
- `memoryKey`
- structured `value`
- human-readable `displayValue`
- `source`: `EXPLICIT` or `INFERRED`
- `status`
- `confidence`
- source session and timestamps

Supported memory keys are:

- `default_ac_temperature`
- `preferred_seat_ventilation`
- `assistant_response_style`

### Pending candidates

```http
GET  /api/v1/memories/pending
POST /api/v1/memories/candidates/{id}/confirm
POST /api/v1/memories/candidates/{id}/reject
```

Inferred preferences are stored separately from active preferences. Confirming
a candidate creates or replaces the scoped `ACTIVE` memory.

### Edit or delete

```http
PUT    /api/v1/memories/{id}
DELETE /api/v1/memories/{id}
```

`PUT` body is the structured value, for example:

```json
{
  "temperature": 24,
  "unit": "C"
}
```

### Memory settings

```http
GET /api/v1/memories/settings
PUT /api/v1/memories/settings
```

Request:

```json
{
  "extractionEnabled": true,
  "retrievalEnabled": true
}
```

Disabling long-term memory does not disable the recent 10-turn session context,
working memory or pending vehicle confirmation.

### Context preview

```http
GET /api/v1/memories/context/{sessionId}
```

Returns the bounded summary, active preferences, recent operations and current
working-memory items used for that session. This endpoint is intended for
development evidence and report capture.

## Evaluation adapter

The contest evaluation entry uses the same `AssistantService` and vehicle
control chain as the normal UI.

### Run one evaluation turn

`POST /api/eval/turns`

Request:

```json
{
  "runId": "RUN-20261202-001",
  "sessionId": null,
  "query": "把空调调到24度",
  "faults": [],
  "uiContext": {}
}
```

Fault injection options:

```json
{
  "faults": [
    {
      "type": "TOOL_ERROR",
      "tool": "set_climate_temperature"
    },
    {
      "type": "LLM_TIMEOUT"
    }
  ]
}
```

Supported fault types:

- `TOOL_ERROR`
- `TOOL_TIMEOUT`
- `LLM_ERROR`
- `LLM_TIMEOUT`

Response fields include:

- `reply`
- `spokenText`
- ordered `toolCalls`
- `llmCallCount`
- actual input/output token counts
- every model call and its complete messages
- configured fault injection results
- structured `cards` for weather, music and restaurants
- current vehicle state
- total duration and `turnId`

### Query stored evidence

```http
GET /api/eval/turns/{turnId}
GET /api/eval/runs/{runId}
POST /api/eval/sessions/{sessionId}/reset
```

### Local runner

```bash
make eval
```

Optional:

```bash
EVAL_CASES=eval/cases/failures.json make eval
make eval-a1
make eval-a2
make eval-a3
```

`eval-a1` checks 10 memory references, `eval-a2` checks 50 ordered tool-selection
cases, and `eval-a3` checks high-frequency fast-path latency, zero LLM calls and
follow-up memory.

Evidence is written to:

```text
artifacts/eval/turns.jsonl
artifacts/eval/summary.csv
artifacts/eval/token-curve.svg
artifacts/eval/report.json
```
