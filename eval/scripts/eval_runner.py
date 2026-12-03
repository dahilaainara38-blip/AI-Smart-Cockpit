#!/usr/bin/env python3
"""Run cockpit evaluation cases and export reproducible evidence."""

import argparse
import csv
import json
import pathlib
import sys
import time
import urllib.error
import urllib.request
import uuid


def parse_args():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base-url", default="http://127.0.0.1:8080")
    parser.add_argument("--cases", default="eval/cases/smoke.json")
    parser.add_argument("--output", default="artifacts/eval")
    return parser.parse_args()


def post_turn(base_url, payload):
    request = urllib.request.Request(
        f"{base_url}/api/eval/turns",
        data=json.dumps(payload, ensure_ascii=False).encode("utf-8"),
        headers={"Content-Type": "application/json; charset=utf-8"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(request, timeout=90) as response:
            return json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        body = error.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"HTTP {error.code}: {body}") from error


def write_jsonl(path, values):
    with path.open("w", encoding="utf-8") as output:
        for value in values:
            output.write(json.dumps(value, ensure_ascii=False) + "\n")


def write_csv(path, turns):
    fields = [
        "turn",
        "query",
        "status",
        "interpreter",
        "llmCallCount",
        "inputTokens",
        "outputTokens",
        "toolCallCount",
        "durationMs",
    ]
    with path.open("w", encoding="utf-8", newline="") as output:
        writer = csv.DictWriter(output, fieldnames=fields)
        writer.writeheader()
        for turn in turns:
            writer.writerow(
                {
                    "turn": turn["turn"],
                    "query": turn["query"],
                    "status": turn["status"],
                    "interpreter": turn["interpreter"],
                    "llmCallCount": turn["llmCallCount"],
                    "inputTokens": turn["inputTokens"],
                    "outputTokens": turn["outputTokens"],
                    "toolCallCount": len(turn["toolCalls"]),
                    "durationMs": turn["durationMs"],
                }
            )


def detect_plateau(turns, minimum_turn=10, window=5, tolerance=0.15):
    llm_turns = [
        turn for turn in turns if turn.get("llmCallCount", 0) > 0
    ]
    for index in range(minimum_turn - 1, len(llm_turns) - window + 1):
        values = [
            turn["inputTokens"]
            for turn in llm_turns[index:]
        ]
        mean = sum(values) / len(values)
        if mean <= 0:
            continue
        spread = max(values) - min(values)
        if spread / mean <= tolerance:
            return {
                "reached": True,
                "startTurn": llm_turns[index]["turn"],
                "window": window,
                "tolerance": tolerance,
                "windowMinTokens": min(values),
                "windowMaxTokens": max(values),
                "windowMeanTokens": round(mean, 2),
            }
    return {
        "reached": False,
        "startTurn": None,
        "window": window,
        "tolerance": tolerance,
        "reason": "no later token window stayed within the configured range",
    }


def write_token_curve(path, turns, plateau):
    width, height = 760, 340
    left, right, top, bottom = 60, 24, 28, 52
    values = [turn["inputTokens"] for turn in turns]
    maximum = max(values + [1])
    plot_width = width - left - right
    plot_height = height - top - bottom
    step = plot_width / max(len(values) - 1, 1)
    points = []
    for index, value in enumerate(values):
        x = left + index * step
        y = top + plot_height - (value / maximum) * plot_height
        points.append((x, y, value, index + 1))

    polyline = " ".join(f"{x:.1f},{y:.1f}" for x, y, _, _ in points)
    circles = "\n".join(
        f'<circle cx="{x:.1f}" cy="{y:.1f}" r="4" fill="#dc955d">'
        f"<title>turn {index}: {value} tokens</title></circle>"
        for x, y, value, index in points
    )
    if plateau["reached"]:
        plateau_start_index = plateau["startTurn"] - 1
        plateau_x = left + plateau_start_index * step
        plateau_marker = f"""
<rect x="{plateau_x:.1f}" y="{top}" width="{width - right - plateau_x:.1f}" height="{plot_height}" fill="#83c7c1" opacity="0.08"/>
<line x1="{plateau_x:.1f}" y1="{top}" x2="{plateau_x:.1f}" y2="{top + plot_height}" stroke="#83c7c1" stroke-dasharray="4 4"/>
<text x="{plateau_x + 8:.1f}" y="{top + 18}" fill="#83c7c1" font-size="11" font-family="monospace">PLATEAU FROM TURN {plateau['startTurn']}</text>
"""
    else:
        plateau_marker = (
            f'<text x="{width - right - 150}" y="{top + 18}" '
            'fill="#dc955d" font-size="11" font-family="monospace">'
            "PLATEAU NOT REACHED</text>"
        )
    svg = f"""<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}">
<rect width="100%" height="100%" fill="#071113"/>
<line x1="{left}" y1="{top + plot_height}" x2="{width - right}" y2="{top + plot_height}" stroke="#64817e"/>
<line x1="{left}" y1="{top}" x2="{left}" y2="{top + plot_height}" stroke="#64817e"/>
<text x="{left}" y="20" fill="#edf4ef" font-size="14" font-family="monospace">Input tokens by turn</text>
<text x="8" y="{top + 10}" fill="#829b97" font-size="11" font-family="monospace">{maximum}</text>
<text x="{left - 8}" y="{top + plot_height + 20}" fill="#829b97" font-size="11" font-family="monospace">1</text>
<polyline points="{polyline}" fill="none" stroke="#83c7c1" stroke-width="2"/>
{circles}
{plateau_marker}
</svg>
"""
    path.write_text(svg, encoding="utf-8")


def main():
    args = parse_args()
    case_file = pathlib.Path(args.cases)
    output_dir = pathlib.Path(args.output)
    output_dir.mkdir(parents=True, exist_ok=True)
    suite = json.loads(case_file.read_text(encoding="utf-8"))
    run_id = f"RUN-{time.strftime('%Y%m%d-%H%M%S')}-{uuid.uuid4().hex[:6]}"
    session_id = None
    turns = []

    for case in suite["cases"]:
        response = post_turn(
            args.base_url,
            {
                "runId": run_id,
                "sessionId": session_id,
                "query": case["query"],
                "faults": case.get("faults", []),
            },
        )
        session_id = response["sessionId"]
        turns.append(response)
        print(
            f"[{response['turn']}] {response['status']} "
            f"llm={response['llmCallCount']} "
            f"in={response['inputTokens']} out={response['outputTokens']} "
            f"tools={len(response['toolCalls'])}"
        )

    write_jsonl(output_dir / "turns.jsonl", turns)
    write_csv(output_dir / "summary.csv", turns)
    plateau = detect_plateau(turns)
    write_token_curve(output_dir / "token-curve.svg", turns, plateau)
    report = {
        "suite": suite["name"],
        "runId": run_id,
        "sessionId": session_id,
        "caseCount": len(turns),
        "successCount": sum(turn["status"] == "SUCCEEDED" for turn in turns),
        "totalInputTokens": sum(turn["inputTokens"] for turn in turns),
        "totalOutputTokens": sum(turn["outputTokens"] for turn in turns),
        "totalLlmCalls": sum(turn["llmCallCount"] for turn in turns),
        "plateau": plateau,
        "turns": turns,
    }
    (output_dir / "report.json").write_text(
        json.dumps(report, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    print(f"runId: {run_id}")
    print(f"artifacts: {output_dir.resolve()}")
    print(f"plateau: {json.dumps(plateau, ensure_ascii=False)}")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as error:
        print(f"evaluation failed: {error}", file=sys.stderr)
        raise
