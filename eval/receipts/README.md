# Receipt extraction evaluation

Measures how well Ledgerly's receipt pipeline reads **vendor, date and total** from real receipt
images, plus latency and cost. It drives the running API end to end, so it measures exactly what
users get: upload → async extraction → validated fields.

Python 3.10+, standard library only (nothing to install).

## Dataset

[SROIE](https://rrc.cvc.uab.es/?ch=13) (ICDAR 2019, scanned receipts with company, date, address
and total annotations). We use the cleaned copy in
[zzzDavid/ICDAR-2019-SROIE](https://github.com/zzzDavid/ICDAR-2019-SROIE) (`data/img`,
`data/key`: 626 annotated receipts; that repo's README notes it fixes mistakes in the original).

- The model is used **zero-shot**: it was never trained or tuned on SROIE, so evaluating on a random
  sample of the annotated receipts has no train/test leakage.
- The sample is reproducible: `--n` receipts drawn with a fixed `--seed`.
- **Images and annotations are downloaded locally to `eval/receipts/data/` (git-ignored) and are
  never committed.** The repo's MIT license covers its code; the dataset itself is the ICDAR 2019
  SROIE competition data, intended for research use. Use it for evaluation only.

## Run

1. Start Postgres and the backend with the real extractor and a higher upload cap:

   ```bash
   ollama pull qwen3-vl:4b                       # ~3.3 GB, one time
   docker compose up -d
   cd backend
   RECEIPT_EXTRACTOR=ollama RECEIPT_DAILY_LIMIT=1000 ./mvnw spring-boot:run
   ```

2. Download a sample and evaluate:

   ```bash
   cd eval/receipts
   python sroie.py --n 100 --seed 42            # ~0.57 MB per receipt
   python evaluate.py --sample data/sample-n100-seed42.json
   ```

The report is written to `results/eval-<timestamp>.json` (git-ignored) with per-receipt
predictions; copy the summary, command, date and commit into the repo's `RESULTS.md`.

## Settings that mattered

Found while bringing the real model up (all now defaults, each covered by a test):

- **Thinking off** (`think: false`): `qwen3-vl:4b` reasons by default; one receipt took ~235 s on an
  RTX 4060 with thinking on and ~9 s with it off.
- **Downscale images** to 1600 px on the longest side: a 2481×3508 scan filled the default
  4096-token context with image tokens, so the model returned nothing (or HTTP 400).
- **Context window** `num_ctx` 8192.

## Metrics

| Field  | Counted correct when                                                              |
|--------|-----------------------------------------------------------------------------------|
| vendor | normalized (uppercase, punctuation removed) fuzzy similarity ≥ 0.9 to `company` |
| date   | same calendar date (SROIE day-first formats parsed; API returns ISO)             |
| total  | exact match after normalizing to 2 decimals                                      |

A FAILED or timed-out extraction counts as wrong on all three fields. Latency is reported as the
model call time recorded by the server (`latencyMs`) and the end-to-end time from upload to result
(includes 0.5 s polling granularity), both as p50/p95. Cost per receipt is $0 in API charges
because the model runs locally.

## Tests

```bash
cd eval/receipts && python -m unittest -v
```
