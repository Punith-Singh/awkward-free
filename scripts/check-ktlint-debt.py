#!/usr/bin/env python3
"""Fail on new formatting debt; keep the legacy baseline explicit and reviewable."""
import collections
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
APP = ROOT / "app"
BASELINE = ROOT / "config" / "ktlint-debt-baseline.json"
REPORT_ROOT = APP / "build" / "reports" / "ktlint"
EXPECTED = (
    "ktlintMainSourceSetCheck",
    "ktlintTestSourceSetCheck",
    "ktlintAndroidTestSourceSetCheck",
    "ktlintKotlinScriptCheck",
)
ANSI = re.compile(r"\x1b\[[0-9;]*m")
FINDING = re.compile(r"^(.*?\.kts?):\d+:\d+: .*\([^()]+\)$")


def read_findings():
    counts = collections.Counter()
    for task in EXPECTED:
        report = REPORT_ROOT / task / f"{task}.txt"
        if not report.is_file():
            raise ValueError(f"Missing ktlint report: {report}")
        for raw in report.read_text(encoding="utf-8").splitlines():
            line = ANSI.sub("", raw)
            match = FINDING.match(line)
            if not match:
                # Reject a report format change rather than silently counting zero.
                if re.match(r"^.*?\.kts?:\d+:\d+:", line):
                    raise ValueError(f"Unrecognized finding format in {report}")
                continue
            path = pathlib.Path(match.group(1))
            if not path.is_absolute():
                path = ROOT / path
            relative = path.resolve().relative_to(APP.resolve()).as_posix()
            counts[relative] += 1
    return counts


def main():
    baseline = json.loads(BASELINE.read_text(encoding="utf-8"))
    limits = baseline["files"]
    if sum(limits.values()) != baseline["total"]:
        raise ValueError("Inconsistent baseline total")
    current = read_findings()
    regressions = []
    for path, count in sorted(current.items()):
        limit = limits.get(path, 0)
        if count > limit:
            regressions.append(f"{path}: {count} findings (baseline {limit})")
    print(f"ktlint: {sum(current.values())} findings; baseline {baseline['total']}")
    if regressions:
        print("Formatting debt increased:", file=sys.stderr)
        print("\n".join(regressions), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (ValueError, OSError, KeyError) as failure:
        sys.exit(str(failure))
