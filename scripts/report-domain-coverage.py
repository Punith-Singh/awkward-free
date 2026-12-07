"""Print measured JaCoCo coverage for the domain classes configured in Gradle."""
from pathlib import Path
import os
import xml.etree.ElementTree as ET

report = Path("app/build/reports/jacoco/debugCoverage/debugCoverage.xml")
if not report.is_file():
    raise SystemExit(f"Missing coverage report: {report}")
root = ET.parse(report).getroot()
counter = root.find("./counter[@type='INSTRUCTION']")
if counter is None:
    raise SystemExit("Coverage report contains no aggregate instruction counter")
covered = int(counter.attrib["covered"])
missed = int(counter.attrib["missed"])
total = covered + missed
if total <= 0:
    raise SystemExit("No domain instructions measured")
percent = covered * 100 / total
summary = f"Domain instruction coverage: {percent:.2f}% ({covered}/{total})"
print(summary)
if os.getenv("GITHUB_STEP_SUMMARY"):
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as handle:
        handle.write(f"## Code coverage\n\n{summary}\n")
if covered * 100 < 70 * total:
    raise SystemExit("Domain coverage is below the 70% minimum")
