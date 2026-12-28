#!/usr/bin/env python3
"""AegisAudit v2 可复现压测脚本（仅 Python 标准库）。

默认对本地 Python AI 服务 POST /api/ai/text-audit 发固定样本，记录每次耗时原始数组与分位统计。
输出 JSON 可通过 latencies_ms 数组按 nearest-rank 公式复算 p50/p95/p99。
"""
import argparse
import datetime
import hashlib
import json
import math
import platform
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path


def percentile_nearest_rank(sorted_values, percent):
    """nearest-rank 分位数：index = ceil(p/100 * n) - 1（0-based）。"""
    if not sorted_values:
        return None
    k = max(1, math.ceil(percent / 100.0 * len(sorted_values)))
    return sorted_values[min(k, len(sorted_values)) - 1]


def git_commit(repo_root):
    try:
        out = subprocess.check_output(
            ["git", "rev-parse", "HEAD"],
            cwd=str(repo_root),
            stderr=subprocess.DEVNULL,
            text=True,
        )
        return out.strip()
    except Exception:
        return "unknown"


def post_text(url, text, request_id, timeout=15.0):
    body = json.dumps({"text": text}, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=body,
        headers={
            "Content-Type": "application/json",
            "X-Request-Id": request_id,
        },
        method="POST",
    )
    start = time.perf_counter()
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        payload = resp.read()
        status = resp.status
    elapsed_ms = (time.perf_counter() - start) * 1000.0
    return status, elapsed_ms, payload


def summarize(latencies_ms, elapsed_s):
    sorted_values = sorted(latencies_ms)
    total = len(sorted_values)
    return {
        "min_ms": min(sorted_values),
        "p50_ms": percentile_nearest_rank(sorted_values, 50),
        "p95_ms": percentile_nearest_rank(sorted_values, 95),
        "p99_ms": percentile_nearest_rank(sorted_values, 99),
        "max_ms": max(sorted_values),
        "mean_ms": sum(sorted_values) / total,
        "latency_total_ms": sum(sorted_values),
        "elapsed_s": elapsed_s,
        "throughput_rps": total / elapsed_s if elapsed_s > 0 else None,
    }


def main():
    parser = argparse.ArgumentParser(description="AegisAudit Python text-audit benchmark")
    parser.add_argument("--url", default="http://127.0.0.1:8001/api/ai/text-audit")
    parser.add_argument("--requests", type=int, default=200)
    parser.add_argument("--warmup", type=int, default=20)
    parser.add_argument("--text", default="今天天气很好，适合散步")
    parser.add_argument("--out", default="")
    parser.add_argument("--timeout", type=float, default=15.0)
    args = parser.parse_args()

    if args.requests <= 0:
        print("--requests must be > 0", file=sys.stderr)
        return 2

    repo_root = Path(__file__).resolve().parents[2]
    warmup_errors = 0
    warmup_status = {}
    for i in range(max(0, args.warmup)):
        try:
            status, _, _ = post_text(args.url, args.text, f"bench-warmup-{i}", args.timeout)
            warmup_status[str(status)] = warmup_status.get(str(status), 0) + 1
        except Exception as exc:  # noqa: BLE001 - benchmark must report all network errors
            warmup_errors += 1
            print(f"warmup request failed: {exc}", file=sys.stderr)

    latencies_ms = []
    status_counts = {}
    errors = 0
    error_messages = []
    wall_start = time.perf_counter()
    for i in range(args.requests):
        try:
            status, elapsed_ms, _ = post_text(args.url, args.text, f"bench-{i}-{args.requests}", args.timeout)
            status_counts[str(status)] = status_counts.get(str(status), 0) + 1
            latencies_ms.append(elapsed_ms)
        except urllib.error.HTTPError as exc:
            errors += 1
            status_counts[str(exc.code)] = status_counts.get(str(exc.code), 0) + 1
            if len(error_messages) < 5:
                error_messages.append(f"HTTPError {exc.code}")
        except Exception as exc:  # noqa: BLE001
            errors += 1
            if len(error_messages) < 5:
                error_messages.append(str(exc))
    wall_elapsed_s = time.perf_counter() - wall_start

    if not latencies_ms:
        print(f"no successful requests; errors={errors}; {error_messages}", file=sys.stderr)
        return 1

    result = {
        "tool": "bench_text_audit.py",
        "version": "v2",
        "timestamp": datetime.datetime.now().astimezone().isoformat(timespec="seconds"),
        "git_commit": git_commit(repo_root),
        "environment": {
            "python": sys.version.split()[0],
            "platform": platform.platform(),
            "machine": platform.machine(),
            "processor": platform.processor(),
        },
        "endpoint": args.url,
        "method": "POST",
        "request_body": {"text": args.text},
        "text_len": len(args.text),
        "text_sha256": hashlib.sha256(args.text.encode("utf-8")).hexdigest(),
        "requests": args.requests,
        "warmup": args.warmup,
        "warmup_status_counts": warmup_status,
        "warmup_errors": warmup_errors,
        "status_counts": status_counts,
        "errors": errors,
        "error_messages": error_messages,
        "latencies_ms": latencies_ms,
        "summary": summarize(latencies_ms, wall_elapsed_s),
        "percentile_method": "nearest-rank: sorted[ceil(p/100*n)-1]",
    }

    text = json.dumps(result, ensure_ascii=False, indent=2)
    if args.out:
        out_path = Path(args.out)
        if not out_path.is_absolute():
            out_path = repo_root / out_path
        out_path.parent.mkdir(parents=True, exist_ok=True)
        out_path.write_text(text + "\n", encoding="utf-8")
        print(f"wrote {out_path}")

    print(text)
    if errors > 0 or warmup_errors > 0:
        print(f"benchmark finished with errors (warmup_errors={warmup_errors}, errors={errors})", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())