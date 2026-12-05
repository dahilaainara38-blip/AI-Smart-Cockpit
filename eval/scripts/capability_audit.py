#!/usr/bin/env python3
"""Run reproducible L2 capability cases with explicit expectations."""

import argparse
import csv
import json
import pathlib
import statistics
import sys
import time
import urllib.error
import urllib.request
import uuid


def parse_args():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base-url", default="http://127.0.0.1:8080")
    parser.add_argument("--cases", required=True)
    parser.add_argument("--output", required=True)
    parser.add_argument("--min-success-rate", type=float, default=0.9)
    return parser.parse_args()


def post_turn(base_url, payload):
    request = urllib.request.Request(
        f"{base_url}/api/eval/turns",
        data=json.dumps(payload, ensure_ascii=False).encode("utf-8"),
        headers={"Content-Type": "application/json; charset=utf-8"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(request, timeout=120) as response:
            return json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        body = error.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"HTTP {error.code}: {body}") from error


def p95(values):
    if not values:
        return 0
    ordered = sorted(values)
    index = min(len(ordered) - 1, int(round(0.95 * (len(ordered) - 1))))
    return ordered[index]


def evaluate_case(case, response):
    expected_tools = case.get("expectedTools")
    actual_tools = [call["name"] for call in response.get("toolCalls", [])]
    checks = {
        "status": response.get("status") == "SUCCEEDED",
        "tools": expected_tools is None or actual_tools == expected_tools,
        "interpreter": (
            case.get("expectedInterpreter") is None
            or response.get("interpreter") == case["expectedInterpreter"]
        ),
        "contains": (
            case.get("expectedContains") is None
            or case["expectedContains"] in response.get("reply", "")
        ),
        "llmCalls": (
            case.get("maxLlmCalls") is None
            or response.get("llmCallCount", 0) <= case["maxLlmCalls"]
        ),
        "duration": (
            case.get("maxDurationMs") is None
            or response.get("durationMs", 0) <= case["maxDurationMs"]
        ),
    }
    return all(checks.values()), checks


def main():
    args = parse_args()
    suite = json.loads(pathlib.Path(args.cases).read_text(encoding="utf-8"))
    output_dir = pathlib.Path(args.output)
    output_dir.mkdir(parents=True, exist_ok=True)
    run_id = f"RUN-{time.strftime('%Y%m%d-%H%M%S')}-{uuid.uuid4().hex[:6]}"
    session_id = None
    results = []
    defaults = {
        key: suite[key]
        for key in ("maxLlmCalls", "maxDurationMs")
        if key in suite
    }

    for index, case in enumerate(suite["cases"], start=1):
        case = {**defaults, **case}
        case_session = None if suite.get("isolateSessions", False) else session_id
        setup_session = None
        for setup_query in case.get("setup", []):
            setup_response = post_turn(
                args.base_url,
                {
                    "runId": run_id,
                    "sessionId": setup_session,
                    "query": setup_query,
                    "faults": [],
                },
            )
            setup_session = setup_response["sessionId"]
        if setup_session is not None:
            case_session = setup_session
        response = post_turn(
            args.base_url,
            {
                "runId": run_id,
                "sessionId": case_session,
                "query": case["query"],
                "faults": case.get("faults", []),
            },
        )
        session_id = response["sessionId"]
        passed, checks = evaluate_case(case, response)
        results.append(
            {
                "index": index,
                "query": case["query"],
                "passed": passed,
                "checks": checks,
                "response": response,
            }
        )
        print(
            f"[{index}/{len(suite['cases'])}] "
            f"{'PASS' if passed else 'FAIL'} "
            f"llm={response['llmCallCount']} "
            f"ms={response['durationMs']} "
            f"tools={[call['name'] for call in response['toolCalls']]}"
        )

    passed_count = sum(result["passed"] for result in results)
    success_rate = passed_count / len(results) if results else 0
    durations = [result["response"]["durationMs"] for result in results]
    total_llm_calls = sum(
        result["response"]["llmCallCount"] for result in results
    )
    report = {
        "suite": suite["name"],
        "runId": run_id,
        "caseCount": len(results),
        "passed": passed_count,
        "successRate": round(success_rate, 4),
        "minimumSuccessRate": args.min_success_rate,
        "totalLlmCalls": total_llm_calls,
        "durationMs": {
            "min": min(durations) if durations else 0,
            "median": round(statistics.median(durations), 2) if durations else 0,
            "p95": p95(durations),
            "max": max(durations) if durations else 0,
        },
        "results": results,
    }
    (output_dir / "report.json").write_text(
        json.dumps(report, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    with (output_dir / "summary.csv").open(
        "w",
        encoding="utf-8",
        newline="",
    ) as output:
        writer = csv.DictWriter(
            output,
            fieldnames=[
                "index",
                "query",
                "passed",
                "interpreter",
                "llmCallCount",
                "inputTokens",
                "durationMs",
                "tools",
            ],
        )
        writer.writeheader()
        for result in results:
            response = result["response"]
            writer.writerow(
                {
                    "index": result["index"],
                    "query": result["query"],
                    "passed": result["passed"],
                    "interpreter": response["interpreter"],
                    "llmCallCount": response["llmCallCount"],
                    "inputTokens": response["inputTokens"],
                    "durationMs": response["durationMs"],
                    "tools": ",".join(
                        call["name"] for call in response["toolCalls"]
                    ),
                }
            )

    print(
        f"passed={passed_count}/{len(results)} rate={success_rate:.1%} "
        f"llmCalls={total_llm_calls} p95={report['durationMs']['p95']}ms"
    )
    print(f"report={output_dir.resolve() / 'report.json'}")
    return 0 if success_rate >= args.min_success_rate else 1


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as error:
        print(f"capability audit failed: {error}", file=sys.stderr)
        raise
