# System One choice question limits

Type: research
Status: resolved

## Question

What limits does the `/v1/systemone` choice question (as called in `router.py` against the CPU Ollama with a 4096-token context) put on user-edited routes: allowed characters and length of choice names, maximum number of choices, and how much criteria text fits? These bound what the UI may accept.

## Answer

Evidence caveat: the sandbox firewall blocked `docs.ollama.com`, `ollama.com` and `github.com`, so the findings rest on web-search excerpts of Ollama's docs plus third-party guides. The Ollama source was not read. Treat the numbers as probable until the probes listed in the findings file have been run on the server.

- **Number of choices: 2 to 26** per choice question (Ollama docs excerpt); outside that range the server reportedly answers HTTP 400. Tev1 itself was reportedly trained on 2-24 options. A route table with one route cannot be sent as a choice question, so the router must skip classification below two routes.
- **Choice names:** no character or length rule was found. Options appear to be mapped to letters internally (hence 26), so names likely need not be single tokens and spaces, dashes, uppercase and unicode are probably accepted. Unconfirmed; also unknown whether the name is shown to the model. The naming rule is the app's to set; a slug like `[a-z][a-z0-9_-]{0,31}` is safe under every reading.
- **Text budget:** request body max 64 KiB; the whole input must fit the loaded context (4096 here, minus two scoring positions and an unknown template overhead) and **is never truncated**, so overflow is an error, not silent degradation. Exact status code and message not seen.
- **Overflow breaks requests:** `router.py` turns any System One error into HTTP 500 "Routing failed" rather than the default route, and only long prompts trigger it. `state` is capped at 2000 characters, which can be anywhere from about 500 to about 2000 tokens, leaving very roughly 1500-2000 tokens for the route table in the worst case. The 12000-character fallback in `extract_routing_text` can overflow on its own.
- **Response:** `probabilities` is keyed by the criteria names in the docs example; that it always carries the full key set is shown by example only. `confidence` is 0-1 concentration, not calibrated correctness. No abstain answer and no order-invariant mode reported, so route order may matter.
- **Limits depend on the router model**, so changing it in the UI changes the limits. Validating an edited table by a test call against the real server is more reliable than a character budget.

Findings: branch `research/system-one-choice-limits`, commit `2c06ee0bcc82e2557670473ad7e42657877fb257`, file `server/docs/2026-10-13-system-one-choice-limits.md` (not pushed).
