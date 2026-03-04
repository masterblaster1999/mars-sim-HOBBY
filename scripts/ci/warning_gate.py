#!/usr/bin/env python3
"""Collect and compare static-analysis warnings for CI quality gates."""

from __future__ import annotations

import argparse
import json
import re
import sys
import xml.etree.ElementTree as et
from pathlib import Path


XLINT_LINE = re.compile(r"^\[WARNING\]\s+(.+?\.java):\[(\d+)(?:,\d+)?\]\s+(.*)$")


def _local_name(tag: str) -> str:
    if "}" in tag:
        return tag.rsplit("}", 1)[1]
    return tag


def _iter_descendants_by_name(root: et.Element, local_name: str):
    for node in root.iter():
        if _local_name(node.tag) == local_name:
            yield node


def _normalize_path(raw: str, workspace: Path) -> str:
    text = raw.strip().replace("\\", "/")
    ws = str(workspace.resolve()).replace("\\", "/")
    if text.lower().startswith((ws + "/").lower()):
        return text[len(ws) + 1 :]
    return text


def _is_test_source(path: str) -> bool:
    normalized = path.replace("\\", "/").lower()
    return "/src/test/java/" in f"/{normalized}/"


def _collect_xlint(workspace: Path, log_path: Path, test_sources_only: bool) -> set[str]:
    issues: set[str] = set()
    if not log_path.exists():
        return issues

    with log_path.open("r", encoding="utf-8", errors="replace") as handle:
        for line in handle:
            match = XLINT_LINE.match(line.strip())
            if not match:
                continue
            source_path = _normalize_path(match.group(1), workspace)
            if test_sources_only and not _is_test_source(source_path):
                continue
            message = " ".join(match.group(3).split())
            issues.add(f"{source_path}|{message}")
    return issues


def _collect_spotbugs(workspace: Path) -> set[str]:
    issues: set[str] = set()
    for report in workspace.glob("**/target/spotbugsXml.xml"):
        try:
            root = et.parse(report).getroot()
        except et.ParseError:
            continue

        for bug in _iter_descendants_by_name(root, "BugInstance"):
            bug_type = bug.get("type", "UNKNOWN")
            category = bug.get("category", "")
            priority = bug.get("priority", "")

            source_line = next(_iter_descendants_by_name(bug, "SourceLine"), None)
            if source_line is not None:
                source_path = source_line.get("sourcepath")
                class_name = source_line.get("classname", "")
                start_line = source_line.get("start", "")
            else:
                source_path = ""
                class_name = ""
                start_line = ""

            if not source_path and class_name:
                source_path = class_name.replace(".", "/")

            source_path = _normalize_path(source_path or "UNKNOWN", workspace)
            issues.add(f"{source_path}|{start_line}|{bug_type}|{category}|{priority}")
    return issues


def _collect_pmd(workspace: Path, test_sources_only: bool) -> set[str]:
    issues: set[str] = set()
    for report in workspace.glob("**/target/pmd.xml"):
        try:
            root = et.parse(report).getroot()
        except et.ParseError:
            continue

        for file_node in _iter_descendants_by_name(root, "file"):
            file_name = _normalize_path(file_node.get("name", "UNKNOWN"), workspace)
            if test_sources_only and not _is_test_source(file_name):
                continue
            for violation in _iter_descendants_by_name(file_node, "violation"):
                rule = violation.get("rule", "UNKNOWN")
                ruleset = violation.get("ruleset", "")
                line = violation.get("beginline", "")
                message = " ".join((violation.text or "").split())
                issues.add(f"{file_name}|{line}|{rule}|{ruleset}|{message}")
    return issues


def _write_json(path: Path, payload: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8") as handle:
        json.dump(payload, handle, indent=2, sort_keys=True)
        handle.write("\n")


def cmd_collect(args: argparse.Namespace) -> int:
    workspace = Path(args.workspace).resolve()
    log_path = Path(args.maven_log).resolve()
    output = Path(args.output).resolve()
    test_sources_only = args.scope == "test"

    xlint = _collect_xlint(workspace, log_path, test_sources_only)
    spotbugs = set() if test_sources_only else _collect_spotbugs(workspace)
    pmd = _collect_pmd(workspace, test_sources_only)

    payload = {
        "counts": {
            "xlint": len(xlint),
            "spotbugs": len(spotbugs),
            "pmd": len(pmd),
        },
        "issues": {
            "xlint": sorted(xlint),
            "spotbugs": sorted(spotbugs),
            "pmd": sorted(pmd),
        },
    }
    _write_json(output, payload)

    print(
        "Collected issues:"
        f" xlint={payload['counts']['xlint']},"
        f" spotbugs={payload['counts']['spotbugs']},"
        f" pmd={payload['counts']['pmd']}"
    )
    return 0


def _load_issue_set(payload: dict, analyzer: str) -> set[str]:
    return set(payload.get("issues", {}).get(analyzer, []))


def cmd_compare(args: argparse.Namespace) -> int:
    baseline_path = Path(args.baseline).resolve()
    current_path = Path(args.current).resolve()

    baseline = json.loads(baseline_path.read_text(encoding="utf-8"))
    current = json.loads(current_path.read_text(encoding="utf-8"))

    analyzers = ("xlint", "spotbugs", "pmd")
    any_new = False
    summary: dict[str, dict[str, object]] = {}

    for analyzer in analyzers:
        base_set = _load_issue_set(baseline, analyzer)
        cur_set = _load_issue_set(current, analyzer)
        new_items = sorted(cur_set - base_set)
        fixed_items = sorted(base_set - cur_set)
        any_new = any_new or bool(new_items)

        summary[analyzer] = {
            "baseline": len(base_set),
            "current": len(cur_set),
            "new": len(new_items),
            "fixed": len(fixed_items),
            "new_items": new_items,
        }

        print(
            f"{analyzer}: baseline={len(base_set)} current={len(cur_set)} "
            f"new={len(new_items)} fixed={len(fixed_items)}"
        )

        if new_items:
            limit = args.max_print
            print(f"  New {analyzer} issues (showing up to {limit}):")
            for item in new_items[:limit]:
                print(f"    - {item}")

    if args.output:
        _write_json(Path(args.output).resolve(), {"summary": summary})

    if args.fail_on_new and any_new:
        print("Quality gate failed: new warnings were introduced.")
        return 1
    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="Warning quality gate helper")
    sub = parser.add_subparsers(dest="command", required=True)

    collect = sub.add_parser("collect", help="Collect warning reports")
    collect.add_argument("--workspace", required=True, help="Repository root")
    collect.add_argument("--maven-log", required=True, help="Maven output log")
    collect.add_argument("--output", required=True, help="Output JSON path")
    collect.add_argument(
        "--scope",
        choices=("all", "test"),
        default="all",
        help="Collect warnings from all sources (default) or only src/test/java sources",
    )
    collect.set_defaults(func=cmd_collect)

    compare = sub.add_parser("compare", help="Compare two warning snapshots")
    compare.add_argument("--baseline", required=True, help="Baseline JSON")
    compare.add_argument("--current", required=True, help="Current JSON")
    compare.add_argument("--output", help="Optional summary JSON")
    compare.add_argument("--max-print", type=int, default=50)
    compare.add_argument("--fail-on-new", action="store_true")
    compare.set_defaults(func=cmd_compare)

    return parser


def main(argv: list[str]) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    return args.func(args)


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
