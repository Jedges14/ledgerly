"""Downloads a reproducible random sample of annotated SROIE receipts (stdlib only).

Source: the cleaned SROIE copy in https://github.com/zzzDavid/ICDAR-2019-SROIE (data/img/*.jpg and
data/key/*.json, 626 annotated receipts). Files go to eval/receipts/data/, which is git-ignored:
receipt images are never committed. See README.md for license notes.
"""

from __future__ import annotations

import argparse
import json
import random
import sys
import urllib.request
from pathlib import Path

REPO = "zzzDavid/ICDAR-2019-SROIE"
BRANCH = "master"
TREE_URL = f"https://api.github.com/repos/{REPO}/git/trees/{BRANCH}?recursive=1"
RAW = f"https://raw.githubusercontent.com/{REPO}/{BRANCH}"
DATA_DIR = Path(__file__).resolve().parent / "data"
USER_AGENT = "ledgerly-eval"


def _get(url: str) -> bytes:
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=60) as response:
        return response.read()


def annotated_ids() -> list[str]:
    """IDs that have both an image and a key file, e.g. ['000', '001', ...]."""
    tree = json.loads(_get(TREE_URL))["tree"]
    paths = {e["path"] for e in tree if e["type"] == "blob"}
    images = {p.split("/")[-1][:-4] for p in paths if p.startswith("data/img/") and p.endswith(".jpg")}
    keys = {p.split("/")[-1][:-5] for p in paths if p.startswith("data/key/") and p.endswith(".json")}
    return sorted(images & keys)


def sample_ids(all_ids: list[str], n: int, seed: int) -> list[str]:
    rng = random.Random(seed)
    return sorted(rng.sample(all_ids, min(n, len(all_ids))))


def download(ids: list[str], data_dir: Path = DATA_DIR) -> None:
    (data_dir / "img").mkdir(parents=True, exist_ok=True)
    (data_dir / "key").mkdir(parents=True, exist_ok=True)
    for i, receipt_id in enumerate(ids, start=1):
        img = data_dir / "img" / f"{receipt_id}.jpg"
        key = data_dir / "key" / f"{receipt_id}.json"
        if not img.exists():
            img.write_bytes(_get(f"{RAW}/data/img/{receipt_id}.jpg"))
        if not key.exists():
            key.write_bytes(_get(f"{RAW}/data/key/{receipt_id}.json"))
        print(f"[{i}/{len(ids)}] {receipt_id}", file=sys.stderr)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--n", type=int, default=100, help="number of receipts to sample (default 100)")
    parser.add_argument("--seed", type=int, default=42, help="sampling seed (default 42)")
    args = parser.parse_args()

    ids = sample_ids(annotated_ids(), args.n, args.seed)
    download(ids)
    (DATA_DIR / f"sample-n{args.n}-seed{args.seed}.json").write_text(json.dumps(ids))
    print(f"Downloaded {len(ids)} receipts to {DATA_DIR}")


if __name__ == "__main__":
    main()
