# Vendor MVP Regression

## Files
- `docs/vendor-mvp/vendor_regression_cases.json`: 20 regression prompts and expected checks.
- `scripts/run_vendor_mvp_regression.ps1`: batch validation script for `/api/multi-agent/chat`.

## Usage
```powershell
# default base url: http://localhost:8080
./scripts/run_vendor_mvp_regression.ps1

# with custom base url
./scripts/run_vendor_mvp_regression.ps1 -BaseUrl "http://127.0.0.1:8080"

# force vendor agentType for every case (recommended for MVP)
./scripts/run_vendor_mvp_regression.ps1 -ForceVendorAgent
```

## Output
- Report file: `docs/vendor-mvp/vendor_regression_report.json`
- Exit code:
  - `0`: all passed
  - `2`: one or more failed

## Validation Rules
1. HTTP request succeeds.
2. Business response `code == 200` and `data` exists.
3. `data.content` includes at least one keyword from `expected_keywords_any`.

## Notes
- This is an MVP smoke regression, not a strict NLP benchmark.
- For production-quality scoring, add semantic similarity and tool-level assertions.
