"""Runs Ledgerly's receipt pipeline over a SROIE sample and reports field accuracy and latency.

It drives the real API end to end: register a throwaway user, POST each image to /api/v1/receipts,
poll GET /api/v1/receipts/{id} until EXTRACTED or FAILED, and score the extracted fields against the
SROIE key file. Start the backend with the extractor you want to measure first (see README.md).
"""

from __future__ import annotations

import argparse
import json
import subprocess
import sys
import time
import urllib.error
import urllib.request
import uuid
from pathlib import Path

import metrics

HERE = Path(__file__).resolve().parent
DATA_DIR = HERE / "data"
RESULTS_DIR = HERE / "results"


class Api:
    def __init__(self, base_url: str):
        self.base_url = base_url.rstrip("/")
        self.token: str | None = None

    def _request(self, method: str, path: str, body: bytes | None = None,
                 content_type: str | None = None) -> dict:
        headers = {"Accept": "application/json"}
        if content_type:
            headers["Content-Type"] = content_type
        if self.token:
            headers["Authorization"] = f"Bearer {self.token}"
        request = urllib.request.Request(self.base_url + path, data=body, headers=headers, method=method)
        try:
            with urllib.request.urlopen(request, timeout=60) as response:
                return json.loads(response.read() or b"{}")
        except urllib.error.HTTPError as e:
            detail = e.read().decode("utf-8", "replace")
            if e.code == 429:
                sys.exit("Daily upload limit reached. Restart the backend with RECEIPT_DAILY_LIMIT=1000 for evals.")
            raise RuntimeError(f"{method} {path} -> HTTP {e.code}: {detail}") from e

    def register(self) -> None:
        body = json.dumps({"email": f"eval-{uuid.uuid4()}@example.com", "password": uuid.uuid4().hex,
                           "businessName": "Receipt eval"}).encode()
        self.token = self._request("POST", "/api/v1/auth/register", body, "application/json")["accessToken"]

    def upload(self, image: bytes, filename: str) -> int:
        boundary = uuid.uuid4().hex
        body = (f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"{filename}\"\r\n"
                f"Content-Type: image/jpeg\r\n\r\n").encode() + image + f"\r\n--{boundary}--\r\n".encode()
        return self._request("POST", "/api/v1/receipts", body, f"multipart/form-data; boundary={boundary}")["id"]

    def receipt(self, receipt_id: int) -> dict:
        return self._request("GET", f"/api/v1/receipts/{receipt_id}")

    def health(self) -> dict:
        return self._request("GET", "/api/v1/health")


def wait_for(api: Api, receipt_id: int, timeout_s: float, poll_s: float = 0.5) -> dict:
    deadline = time.monotonic() + timeout_s
    while time.monotonic() < deadline:
        receipt = api.receipt(receipt_id)
        if receipt["status"] != "PENDING":
            return receipt
        time.sleep(poll_s)
    return {"status": "TIMEOUT", "extracted": None, "failureReason": f"still PENDING after {timeout_s}s",
            "model": None, "latencyMs": None}


def git_commit() -> str:
    try:
        return subprocess.check_output(["git", "rev-parse", "--short", "HEAD"], cwd=HERE, text=True).strip()
    except (OSError, subprocess.CalledProcessError):
        return "unknown"


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--api", default="http://localhost:8080", help="backend base URL")
    parser.add_argument("--sample", required=True, help="sample file written by sroie.py, e.g. data/sample-n100-seed42.json")
    parser.add_argument("--timeout", type=float, default=300, help="seconds to wait per receipt")
    args = parser.parse_args()

    sample_path = Path(args.sample)
    if not sample_path.is_absolute():
        sample_path = HERE / sample_path
    ids = json.loads(sample_path.read_text())

    api = Api(args.api)
    api.health()
    api.register()

    rows = []
    for i, receipt_id in enumerate(ids, start=1):
        image = (DATA_DIR / "img" / f"{receipt_id}.jpg").read_bytes()
        expected = json.loads((DATA_DIR / "key" / f"{receipt_id}.json").read_text(encoding="utf-8"))
        started = time.monotonic()
        api_id = api.upload(image, f"{receipt_id}.jpg")
        result = wait_for(api, api_id, args.timeout)
        wall_ms = int((time.monotonic() - started) * 1000)
        scores = metrics.score(result.get("extracted"), expected)
        rows.append({"id": receipt_id, "status": result["status"], "scores": scores,
                     "latency_ms": result.get("latencyMs"), "wall_ms": wall_ms, "model": result.get("model"),
                     "failure_reason": result.get("failureReason"), "expected": expected,
                     "predicted": result.get("extracted")})
        marks = "".join("✓" if scores[f] else "✗" for f in ("vendor", "date", "total"))
        print(f"[{i}/{len(ids)}] {receipt_id} {result['status']:9} {marks} {wall_ms} ms", file=sys.stderr)

    models = sorted({r["model"] for r in rows if r["model"]})
    report = {
        "date": metrics.now_iso(),
        "git_commit": git_commit(),
        "command": " ".join(["python", "evaluate.py", *sys.argv[1:]]),
        "sample": sample_path.name,
        "models": models,
        "cost_per_receipt_usd": 0.0,
        "cost_note": "Local open-weight model via Ollama: no API charges, only local compute.",
        "summary": metrics.summarize(rows),
        "rows": rows,
    }
    RESULTS_DIR.mkdir(exist_ok=True)
    out = RESULTS_DIR / f"eval-{time.strftime('%Y%m%d-%H%M%S')}.json"
    out.write_text(json.dumps(report, indent=2, ensure_ascii=False))
    print(json.dumps({k: report[k] for k in ("date", "git_commit", "models", "summary")}, indent=2))
    print(f"Full report: {out}", file=sys.stderr)


if __name__ == "__main__":
    main()
