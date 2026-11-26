# eval

Evaluation harnesses live here. The first one (Sprint 3) is `eval/receipts/`: it runs the
`ReceiptExtractor` over the SROIE receipt test split and reports field accuracy and latency into
`RESULTS.md` (see SPEC §7).

Rules:
- Datasets are downloaded by a script; images and annotations are never committed.
- Check the dataset license before use and record it here.
- Every number reported in `RESULTS.md` records the command, date and git commit that produced it.
