#!/usr/bin/env python3
"""Collect and compare deterministic soak performance metrics for CI quality gates."""

from __future__ import annotations

import argparse
import json
from pathlib import Path
from typing import Any


def _parse_properties(path: Path) -> dict[str, str]:
    props: dict[str, str] = {}
    for raw_line in path.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#") or line.startswith("!"):
            continue
        if "=" in line:
            key, value = line.split("=", 1)
        elif ":" in line:
            key, value = line.split(":", 1)
        else:
            continue
        props[key.strip()] = value.strip()
    return props


def _to_int(props: dict[str, str], key: str, default: int = 0) -> int:
    raw = props.get(key)
    if raw is None or raw == "":
        return default
    try:
        return int(raw)
    except ValueError as exc:
        raise ValueError(f"Invalid integer for '{key}': {raw}") from exc


def _to_float(props: dict[str, str], key: str, default: float = 0.0) -> float:
    raw = props.get(key)
    if raw is None or raw == "":
        return default
    try:
        return float(raw)
    except ValueError as exc:
        raise ValueError(f"Invalid numeric value for '{key}': {raw}") from exc


def _collect_metrics(metrics_path: Path) -> dict[str, Any]:
    props = _parse_properties(metrics_path)

    start_pulse = _to_int(props, "start.pulse")
    final_pulse = _to_int(props, "final.pulse")
    target_pulse = _to_int(props, "target.pulse")
    duration_millis = max(0, _to_int(props, "duration.millis"))
    pulses_completed = _to_int(props, "pulses.completed", final_pulse - start_pulse)
    if pulses_completed < 0:
        pulses_completed = 0

    throughput_pulses_per_second = _to_float(props, "throughput.pulses.per.second")
    if (throughput_pulses_per_second <= 0.0) and (duration_millis > 0) and (pulses_completed > 0):
        throughput_pulses_per_second = pulses_completed / (duration_millis / 1000.0)

    gc_pause_millis = _to_float(props, "gc.pause.millis")
    gc_collection_count = _to_int(props, "gc.collection.count")

    return {
        "source": str(metrics_path.resolve()),
        "seed": _to_int(props, "seed", -1),
        "start_pulse": start_pulse,
        "target_pulse": target_pulse,
        "final_pulse": final_pulse,
        "pulses_completed": pulses_completed,
        "duration_millis": duration_millis,
        "throughput_pulses_per_second": throughput_pulses_per_second,
        "gc_pause_millis": gc_pause_millis,
        "gc_collection_count": gc_collection_count,
        "has_gc_pause_metric": "gc.pause.millis" in props,
    }


def collect_command(args: argparse.Namespace) -> int:
    metrics_path = Path(args.metrics).resolve()
    output_path = Path(args.output).resolve()

    if not metrics_path.exists():
        raise FileNotFoundError(f"Metrics file not found: {metrics_path}")

    payload = _collect_metrics(metrics_path)
    output_path.write_text(json.dumps(payload, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    print(f"Collected performance metrics: {output_path}")
    return 0


def _pct(value: float) -> str:
    return f"{value * 100.0:.2f}%"


def compare_command(args: argparse.Namespace) -> int:
    baseline_path = Path(args.baseline).resolve()
    current_path = Path(args.current).resolve()
    output_path = Path(args.output).resolve()

    baseline = json.loads(baseline_path.read_text(encoding="utf-8"))
    current = json.loads(current_path.read_text(encoding="utf-8"))

    violations: list[str] = []

    base_seed = baseline.get("seed")
    current_seed = current.get("seed")
    if (base_seed is not None) and (current_seed is not None) and (base_seed != current_seed):
        violations.append(f"Seed mismatch: baseline={base_seed}, current={current_seed}.")

    base_pulses = float(baseline.get("pulses_completed", 0.0))
    current_pulses = float(current.get("pulses_completed", 0.0))
    if abs(base_pulses - current_pulses) > 0.001:
        violations.append(
            "Pulse budget mismatch: "
            + f"baseline={base_pulses:.0f}, current={current_pulses:.0f}."
        )

    base_throughput = float(baseline.get("throughput_pulses_per_second", 0.0))
    current_throughput = float(current.get("throughput_pulses_per_second", 0.0))
    throughput_drop_ratio = 0.0
    if base_throughput <= 0.0:
        violations.append(f"Baseline throughput must be > 0, was {base_throughput:.6f}.")
    else:
        throughput_drop_ratio = (base_throughput - current_throughput) / base_throughput
        if throughput_drop_ratio > args.max_throughput_drop_ratio:
            violations.append(
                "Throughput regressed by "
                + _pct(throughput_drop_ratio)
                + f" (baseline {base_throughput:.3f} p/s, current {current_throughput:.3f} p/s, "
                + f"allowed drop {_pct(args.max_throughput_drop_ratio)})."
            )

    base_gc_pause = float(baseline.get("gc_pause_millis", 0.0))
    current_gc_pause = float(current.get("gc_pause_millis", 0.0))
    base_has_gc_pause_metric = bool(baseline.get("has_gc_pause_metric", False))
    current_has_gc_pause_metric = bool(current.get("has_gc_pause_metric", False))
    gc_pause_delta = current_gc_pause - base_gc_pause
    gc_pause_increase_ratio = 0.0

    if base_has_gc_pause_metric and current_has_gc_pause_metric:
        if base_gc_pause <= 0.0:
            if gc_pause_delta > args.max_gc_pause_increase_ms:
                violations.append(
                    "GC pause increased by "
                    + f"{gc_pause_delta:.3f} ms from a zero/near-zero baseline, "
                    + f"exceeding allowed absolute increase {args.max_gc_pause_increase_ms:.3f} ms."
                )
        else:
            gc_pause_increase_ratio = gc_pause_delta / base_gc_pause
            if (
                gc_pause_delta > args.max_gc_pause_increase_ms
                and gc_pause_increase_ratio > args.max_gc_pause_increase_ratio
            ):
                violations.append(
                    "GC pause regressed by "
                    + f"{gc_pause_delta:.3f} ms ({_pct(gc_pause_increase_ratio)}) "
                    + f"(baseline {base_gc_pause:.3f} ms, current {current_gc_pause:.3f} ms, "
                    + "allowed increase <= "
                    + f"{args.max_gc_pause_increase_ms:.3f} ms or {_pct(args.max_gc_pause_increase_ratio)})."
                )

    result = {
        "baseline": baseline,
        "current": current,
        "thresholds": {
            "max_throughput_drop_ratio": args.max_throughput_drop_ratio,
            "max_gc_pause_increase_ratio": args.max_gc_pause_increase_ratio,
            "max_gc_pause_increase_ms": args.max_gc_pause_increase_ms,
        },
        "deltas": {
            "throughput_drop_ratio": throughput_drop_ratio,
            "gc_pause_increase_ratio": gc_pause_increase_ratio,
            "gc_pause_delta_millis": gc_pause_delta,
        },
        "passed": len(violations) == 0,
        "violations": violations,
    }

    output_path.write_text(json.dumps(result, indent=2, sort_keys=True) + "\n", encoding="utf-8")

    print("Performance budget gate:")
    print(
        "  throughput (p/s): "
        + f"{base_throughput:.3f} -> {current_throughput:.3f} "
        + f"(drop {_pct(throughput_drop_ratio)})"
    )
    if base_has_gc_pause_metric and current_has_gc_pause_metric:
        print(
            "  gc pause (ms)   : "
            + f"{base_gc_pause:.3f} -> {current_gc_pause:.3f} "
            + f"(delta {gc_pause_delta:.3f} ms)"
        )
    else:
        print("  gc pause (ms)   : skipped (gc.pause.millis not available in baseline/current metrics)")
    print(
        "  thresholds      : throughput drop <= "
        + _pct(args.max_throughput_drop_ratio)
        + ", gc pause increase <= "
        + f"{args.max_gc_pause_increase_ms:.3f} ms or {_pct(args.max_gc_pause_increase_ratio)}"
    )

    if violations:
        print("  result          : FAIL")
        for issue in violations:
            print(f"    - {issue}")
        if args.fail_on_regression:
            return 2
    else:
        print("  result          : PASS")

    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="Performance budget gate helper")
    subparsers = parser.add_subparsers(dest="command", required=True)

    collect = subparsers.add_parser("collect", help="Collect soak metrics into JSON")
    collect.add_argument("--metrics", required=True, help="Input .metrics.properties path")
    collect.add_argument("--output", required=True, help="Output JSON path")
    collect.set_defaults(handler=collect_command)

    compare = subparsers.add_parser("compare", help="Compare baseline/current JSON metrics")
    compare.add_argument("--baseline", required=True, help="Baseline metrics JSON")
    compare.add_argument("--current", required=True, help="Current metrics JSON")
    compare.add_argument("--output", required=True, help="Summary JSON output path")
    compare.add_argument(
        "--max-throughput-drop-ratio",
        type=float,
        default=0.10,
        help="Allowed throughput drop ratio before failing.",
    )
    compare.add_argument(
        "--max-gc-pause-increase-ratio",
        type=float,
        default=0.35,
        help="Allowed GC pause increase ratio before failing.",
    )
    compare.add_argument(
        "--max-gc-pause-increase-ms",
        type=float,
        default=120.0,
        help="Allowed GC pause absolute increase in milliseconds before failing.",
    )
    compare.add_argument(
        "--fail-on-regression",
        action="store_true",
        help="Exit non-zero when regressions exceed thresholds.",
    )
    compare.set_defaults(handler=compare_command)

    return parser


def main() -> int:
    parser = build_parser()
    args = parser.parse_args()
    return args.handler(args)


if __name__ == "__main__":
    raise SystemExit(main())
