#!/usr/bin/env python3
"""Read a text log and emit a compact JSON triage summary to stdout."""

import json
import re
import sys
from collections import Counter
from pathlib import Path

IPV4_RE = re.compile(r"\b(?:\d{1,3}\.){3}\d{1,3}\b")
SIGNALS = {
    "failed_login": re.compile(r"FAILED LOGIN", re.IGNORECASE),
    "warn": re.compile(r"\bWARN(?:ING)?\b", re.IGNORECASE),
    "error": re.compile(r"\bERROR\b", re.IGNORECASE),
}


def is_ipv4(value: str) -> bool:
    """Validate an IPv4 address with exactly four valid octets."""
    parts = value.split(".")

    if len(parts) != 4:
        return False

    try:
        return all(
            part.isdigit() and 0 <= int(part) <= 255
            for part in parts
        )
    except ValueError:
        return False


def analyze_log(log_path: Path) -> dict:
    if not log_path.is_file():
        raise FileNotFoundError(f"Log file does not exist: {log_path}")
    counts = Counter()
    ip_counts = Counter()
    total_lines = 0

    with log_path.open("r", encoding="utf-8", errors="replace") as stream:
        for line in stream:
            total_lines += 1
            for signal_name, pattern in SIGNALS.items():
                if pattern.search(line):
                    counts[signal_name] += 1
            for candidate in IPV4_RE.findall(line):
                if is_ipv4(candidate):
                    ip_counts[candidate] += 1

    return {
        "log_file": str(log_path),
        "total_lines": total_lines,
        "signals": {
            "failed_login": counts["failed_login"],
            "warn": counts["warn"],
            "error": counts["error"],
        },
        "suspicious_ips": [
            {"ip": ip, "count": count}
            for ip, count in sorted(ip_counts.items(), key=lambda item: (-item[1], item[0]))
            if count >= 2
        ],
        "unique_ip_count": len(ip_counts),
        "status": "ok",
    }


def main() -> int:
    if len(sys.argv) != 2:
        print("Usage: triage_worker.py <log_file>", file=sys.stderr)
        return 2

    try:
        result = analyze_log(Path(sys.argv[1]))
        print(json.dumps(result, separators=(",", ":"), ensure_ascii=False))
        return 0
    except Exception as exc:  # Convert expected file/encoding/runtime errors to stderr.
        print(f"triage_worker: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
