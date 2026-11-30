"""Posts Playwright page snapshots and backend log errors as GitHub annotations after an e2e failure.

Annotations are visible through the public API without a login, unlike raw job logs.
Run from the frontend/ directory.
"""

from pathlib import Path


def escape(text: str) -> str:
    return text.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")


for context in Path("test-results").rglob("error-context.md"):
    content = context.read_text(encoding="utf-8", errors="replace")
    snapshot = content[content.find("# Page snapshot"):] if "# Page snapshot" in content else content
    print(f"::error title=Page snapshot {context.parent.name}::{escape(snapshot[:4000])}")

log = Path("../backend/backend.log")
if log.exists():
    lines = [line for line in log.read_text(encoding="utf-8", errors="replace").splitlines()
             if "ERROR" in line or "Exception" in line]
    if lines:
        print(f"::warning title=Backend log errors::{escape(chr(10).join(lines[-30:])[:4000])}")
