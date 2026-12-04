#!/usr/bin/env python3
"""Run targeted end-to-end scenarios against a local cockpit backend."""

import json
import pathlib
import time
import urllib.error
import urllib.request
import uuid


BASE = "http://127.0.0.1:8080/api/v1"
EVAL_BASE = "http://127.0.0.1:8080/api/eval"
RUN_ID = f"RUN-AUDIT-{time.strftime('%Y%m%d-%H%M%S')}"
results = []


def request(method, url, payload=None):
    body = None if payload is None else json.dumps(
        payload, ensure_ascii=False
    ).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=body,
        headers={"Content-Type": "application/json; charset=utf-8"},
        method=method,
    )
    with urllib.request.urlopen(req, timeout=90) as response:
        raw = response.read().decode("utf-8")
        return json.loads(raw) if raw else None


def eval_turn(query, session_id=None, faults=None):
    return request(
        "POST",
        f"{EVAL_BASE}/turns",
        {
            "runId": RUN_ID,
            "sessionId": session_id,
            "query": query,
            "faults": faults or [],
            "uiContext": {},
        },
    )


def check(name, condition, detail):
    results.append(
        {
            "id": name,
            "passed": bool(condition),
            "detail": detail,
        }
    )


def main():
    multi = eval_turn("把空调调到24度并打开座椅通风")
    check(
        "HTTP-MULTI-001",
        multi["status"] == "SUCCEEDED"
        and len(multi["toolCalls"]) == 2
        and multi["toolCalls"][0]["name"] == "set_climate_temperature"
        and multi["toolCalls"][1]["name"] == "set_seat_ventilation",
        {"status": multi["status"], "tools": multi["toolCalls"]},
    )

    cabin = eval_turn("打开车窗并打开氛围灯")
    check(
        "HTTP-MULTI-002",
        cabin["status"] == "SUCCEEDED" and len(cabin["toolCalls"]) == 2,
        {"status": cabin["status"], "tools": cabin["toolCalls"]},
    )

    invalid_temperature = eval_turn("把空调调到15度")
    check(
        "HTTP-BOUNDARY-001",
        not invalid_temperature["toolCalls"]
        and "16" in invalid_temperature["reply"]
        and "30" in invalid_temperature["reply"],
        invalid_temperature["reply"],
    )

    invalid_volume = eval_turn("把音量调到101")
    check(
        "HTTP-BOUNDARY-002",
        not invalid_volume["toolCalls"] and "100" in invalid_volume["reply"],
        invalid_volume["reply"],
    )

    unsupported = eval_turn("打开天窗")
    check(
        "HTTP-UNSUPPORTED-001",
        not unsupported["toolCalls"],
        unsupported["reply"],
    )

    unlock = eval_turn("解锁车门")
    check(
        "HTTP-CONFIRM-001",
        not unlock["toolCalls"] and "要帮您" in unlock["reply"],
        unlock["reply"],
    )
    unlocked = eval_turn("可以", unlock["sessionId"])
    check(
        "HTTP-CONFIRM-002",
        unlocked["status"] == "SUCCEEDED"
        and unlocked["toolCalls"]
        and unlocked["toolCalls"][0]["name"] == "set_door_lock",
        unlocked["reply"],
    )

    cancel = eval_turn("解锁车门")
    cancelled = eval_turn("不用", cancel["sessionId"])
    check(
        "HTTP-CONFIRM-003",
        not cancelled["toolCalls"] and "取消" in cancelled["reply"],
        cancelled["reply"],
    )

    weather = eval_turn("今天天气怎么样")
    check(
        "HTTP-DOMAIN-001",
        weather["status"] == "SUCCEEDED"
        and [card["type"] for card in weather["cards"]] == ["WEATHER"],
        weather["reply"],
    )

    restaurants = eval_turn("帮我找附近的餐厅")
    second = eval_turn("第二个", restaurants["sessionId"])
    check(
        "HTTP-DOMAIN-002",
        restaurants["status"] == "SUCCEEDED"
        and second["interpreter"] == "MEMORY_SERVICE"
        and "江畔面屋" in second["reply"]
        and second["llmCallCount"] == 0,
        second["reply"],
    )

    conditional = eval_turn(
        "看看目的地天气，如果下雨就不放音乐了，空调开除湿"
    )
    check(
        "HTTP-CROSS-001",
        conditional["status"] == "SUCCEEDED"
        and [call["name"] for call in conditional["toolCalls"]]
        == ["get_weather", "set_media_playback", "set_climate_mode"],
        conditional["reply"],
    )

    explicit = eval_turn("以后默认24度")
    memories = request("GET", f"{BASE}/memories")["data"]
    default_memory = next(
        (
            memory
            for memory in memories
            if memory["memoryKey"] == "default_ac_temperature"
        ),
        None,
    )
    check(
        "HTTP-MEMORY-001",
        explicit["status"] == "SUCCEEDED"
        and default_memory is not None
        and default_memory["value"]["temperature"] == 24,
        explicit["reply"],
    )

    applied = eval_turn("按默认温度调整")
    check(
        "HTTP-MEMORY-002",
        applied["sessionId"] != explicit["sessionId"]
        and applied["status"] == "SUCCEEDED"
        and applied["vehicle"]["state"]["climate"]["temperature"] == 24,
        applied["reply"],
    )

    inferred = eval_turn("你上次回答太啰嗦")
    pending = request("GET", f"{BASE}/memories/pending")["data"]
    check(
        "HTTP-MEMORY-003",
        inferred["status"] == "SUCCEEDED" and len(pending) >= 1,
        inferred["reply"],
    )
    if pending:
        request(
            "POST",
            f"{BASE}/memories/candidates/{pending[0]['id']}/confirm",
        )
    check(
        "HTTP-MEMORY-004",
        bool(pending),
        "pending candidate confirmed",
    )

    recent = eval_turn(
        "刚才最后设置了什么",
        applied["sessionId"],
    )
    check(
        "HTTP-MEMORY-005",
        recent["interpreter"] == "MEMORY_SERVICE"
        and recent["llmCallCount"] == 0,
        recent["reply"],
    )

    request(
        "PUT",
        f"{BASE}/memories/settings",
        {"extractionEnabled": False, "retrievalEnabled": False},
    )
    disabled = eval_turn("按默认温度调整")
    request(
        "PUT",
        f"{BASE}/memories/settings",
        {"extractionEnabled": True, "retrievalEnabled": True},
    )
    check(
        "HTTP-MEMORY-006",
        not any(
            call["name"] == "set_climate_temperature"
            for call in disabled["toolCalls"]
        ),
        disabled["reply"],
    )

    tool_fault = eval_turn(
        "把空调调到25度",
        faults=[
            {
                "type": "TOOL_ERROR",
                "tool": "set_climate_temperature",
            }
        ],
    )
    recovery = eval_turn(
        "打开座椅通风",
        tool_fault["sessionId"],
    )
    check(
        "HTTP-FAULT-001",
        tool_fault["status"] == "FAILED"
        and tool_fault["toolCalls"]
        and tool_fault["toolCalls"][0]["status"] == "FAILED"
        and recovery["status"] == "SUCCEEDED",
        {
            "fault": tool_fault["reply"],
            "recovery": recovery["reply"],
        },
    )

    llm_fault = eval_turn(
        "把空调调到24度",
        recovery["sessionId"],
        faults=[{"type": "LLM_TIMEOUT"}],
    )
    check(
        "HTTP-FAULT-002",
        llm_fault["status"] == "SUCCEEDED"
        and llm_fault["interpreter"] == "RULE_BASED"
        and llm_fault["toolCalls"]
        and llm_fault["toolCalls"][0]["status"] == "SUCCEEDED",
        llm_fault["reply"],
    )

    output = pathlib.Path("artifacts/test-audit/http-results.json")
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(
        json.dumps(
            {
                "runId": RUN_ID,
                "passed": sum(item["passed"] for item in results),
                "total": len(results),
                "results": results,
            },
            ensure_ascii=False,
            indent=2,
        ),
        encoding="utf-8",
    )
    print(json.dumps(
        {
            "runId": RUN_ID,
            "passed": sum(item["passed"] for item in results),
            "total": len(results),
            "failed": [
                item for item in results if not item["passed"]
            ],
        },
        ensure_ascii=False,
        indent=2,
    ))
    return 0 if all(item["passed"] for item in results) else 1


if __name__ == "__main__":
    raise SystemExit(main())
