# System One choice question limits

Date: 2026-10-13
Question: what limits does the `/v1/systemone` choice question put on user-edited routes (choice names, number of choices, criteria text, anything else in the contract)?

## Read this first: how far the evidence goes

`/v1/systemone` and `tev1` are real and public: Ollama documents the endpoint and lists the model in its library. But **none of the primary pages could be opened from the research sandbox.** Every direct request to `docs.ollama.com`, `ollama.com`, `github.com`, `raw.githubusercontent.com` and `api.github.com` was refused by the sandbox firewall (`Approval required for <host>`), for both `curl` and the fetch tool. The Ollama source code was therefore **not read at all**.

Everything external below comes from web-search excerpts of those pages. Each claim is tagged:

- **[docs-excerpt]** search excerpt quoting Ollama's own docs, blog or library pages. Probably right, but the page text was not read in full, so surrounding conditions may be missing.
- **[secondary]** third-party guide, blog or issue. Unverified.
- **[inferred]** my reasoning from the above.
- **[unknown]** not established; needs a live probe or a read of the source.

No claim here is "inferred from source", because no source was read. Before the spec relies on any number, either run the probes in the last section or have someone open the two docs pages.

## Background

- `/v1/systemone` shipped in Ollama **v0.35.0**, modelled on TypeSafe's Jev API. Decision models return choices, probabilities and scores instead of text. [docs-excerpt: release notes, blog]
- Launch models: Nimble (9B, Bespoke Labs), Tev1 4B and Tev1 0.8B (experimental, Together AI). `ollama pull tev1:4b` is the tag the repo uses. [docs-excerpt: blog, library page]
- Tev1 is a supervised fine-tune of Qwen3.5 (the 4B is a rank-8 LoRA of Qwen3.5-4B) that keeps the standard next-token head. [secondary excerpt of the Hugging Face model card]
- Three question types: `choice`, `noul` (yes/no) and `score`. [docs-excerpt]

## 1. Choice names (the keys of `criteria`)

- **Documented:** only that a choice has "2-26 named options with descriptions", and that the response `probabilities` object is keyed by those names (docs example: `{"billing": 0.0125, "bug": 0.9781, "account": 0.0093}`). [docs-excerpt]
- **No character set or length rule was found** for the names in any excerpt. [unknown]
- **Names are probably not what the model scores.** A model-card repackaging describes Tev1's input as a state, a question and "2-24 labeled options", with the model emitting "a single option letter". A cap of exactly 26 matches A-Z. If so, the server maps each name to a letter and back, and a name does **not** need to be a single token; spaces, dashes, uppercase and unicode would be mechanically fine. [inferred from secondary; not confirmed]
- **Whether the name is shown to the model** next to its description is unknown. If it is, a rename changes classification behaviour, not just a label. [unknown]
- JSON object keys must be unique, so duplicate names cannot be expressed. Case-sensitive near-duplicates (`Fast` / `fast`) and the empty string are untested. [unknown]
- Only `noul` restricts keys, to `"true"` and `"false"`. [secondary]

Practical reading: the API very likely does not constrain names, so the rule for names is the app's to make (ticket 03). A conservative slug such as `[a-z][a-z0-9_-]{0,31}` is safe under every reading above.

## 2. Number of choices

- **Minimum 2, maximum 26** per choice question. [docs-excerpt, repeated on several library pages]
- Outside that range the server answers **HTTP 400**. [secondary: llmconfigurator guide, judgevet issue #296]
- **Tev1 was trained on 2-24 options**, so 25 and 26 are accepted by the server but outside what this model saw in training. [secondary]
- Consequence for the UI: a route table with a single route cannot be sent as a choice question. The router must skip classification when fewer than two routes exist. [inferred]
- Up to **64 questions** per request. [docs-excerpt from the Laya library page; secondary guide says 1-64]. The router sends one.
- Ollama's build is said to have no order-invariant mode and no abstain answer, so the order of routes may influence the result and the model always picks one. [secondary: a community model page]

## 3. How much text fits, and what happens on overflow

- **Hard cap: the request body may not exceed 64 KiB** (32 MiB with images). Error text: `request body must not exceed 64 KiB without images`. [docs-excerpt]
- **The whole input must fit the loaded context window. Input is never truncated.** Nimble and Tev additionally need two token positions for scoring. [docs-excerpt]
- So an oversized request **fails with an error**; it is neither truncated nor silently degraded. The exact status code and message were not seen; 400 is likely by analogy with the other validation errors. [inferred / unknown]
- With `OLLAMA_CONTEXT_LENGTH=4096` the budget is roughly 4094 tokens for the server's prompt template + instructions + all names and criteria + state. The template overhead is unknown.
- No per-field length limit (instructions, one criterion) was found. [unknown]
- Rough sizing, my estimate only: today's instruction and four criteria are about 150 tokens. `state` is cut to 2000 **characters**, typically 500-700 tokens, but characters are not tokens: dense code, symbols or CJK can approach one token per character, i.e. up to about 2000 tokens. That leaves on the order of 1500-2000 tokens for the route table in the worst case, e.g. 24 routes at about 60-80 tokens each.
- One secondary source gives Tev1 a "practical context of about 2,000 tokens". If true, quality drops well before the 4096 hard limit. [secondary, unverified]

Two consequences for the design:

1. A user can save a route table that makes classification fail. In `router.py` a non-2xx answer raises, and the request gets **HTTP 500 "Routing failed"**, not the default route. Long criteria therefore break inference requests outright, and only for long prompts, which makes the failure intermittent.
2. The fallback path of `extract_routing_text` returns up to 12000 characters when no user text is found. That can overflow 4096 tokens on its own, independent of the route table.

A character budget in the UI is only a proxy. The reliable check is to send the edited table with a worst-case `state` to the real server before accepting it.

## 4. Other contract points

- **Response shape:** `answers.<question>.choice`, `.probabilities`, `.confidence`. `confidence` is 0-1 and measures how concentrated the probability is, not calibrated correctness. [docs-excerpt]
- **`probabilities` keys:** the docs example has exactly the criteria names. That they *always* equal the full criteria key set (no omitted low-probability options, original spelling preserved) is shown by example only. [docs-excerpt, by example]
- **Required fields:** every docs example carries `instructions` on each question; whether it is optional is not stated. Whether `state` may be empty is not stated. [unknown]
- `criteria` values must be text; non-text criteria are refused with 400. [secondary]
- `keep_alive` accepts seconds or a duration string. [docs-excerpt of the ollama-js README]
- **Other question types:** `noul` (keys `true`/`false`) and `score` (2-26 descriptions ordered lowest first, returns a probability-weighted average of zero-based levels). Neither helps a route table, though `noul` is an option for a one-route-plus-default setup. [docs-excerpt / secondary]
- **Router model is part of the contract.** Limits differ per model (trained option count, practical context, the two scoring positions), so changing the router model in the UI changes the limits.

## Local findings in this repo

- `server/router/router.py` already assumes `choice` is one of its own keys and raises otherwise; it never checks `probabilities`.
- `server/compose.yaml` pins `ollama-cpu` to `ollama/ollama:0.35.0` with `OLLAMA_CONTEXT_LENGTH=4096`, the first version with the endpoint.
- `server/README.md` ("Router alias test") describes `/v1/systemone` as a chat alias taking `messages` and mapping to `SYSTEMONE_MODEL`. That predates the current router and contradicts the real API; it is stale.
- `server/ollama/README.md` says `tev1:4b` is omitted from automatic downloads, while `server/ollama/models-cpu.txt` lists it.

## Probes to run against the live server

Run from the server host against `ollama-cpu` (`http://127.0.0.1:11435` or inside the compose network). Base request:

```bash
curl -s -w '\nHTTP %{http_code}\n' http://127.0.0.1:11435/v1/systemone \
  -H 'Content-Type: application/json' \
  -d '{"model":"tev1:4b","state":"Rename a variable in one file.",
       "questions":{"route":{"type":"choice","instructions":"Pick a route.",
       "criteria":{"fast":"Small task.","coding":"Normal task."}}}}'
```

Vary one thing at a time and record status code, error body and the `probabilities` keys:

1. **Names:** `"Large Context"`, `"large-context"`, `"FAST"`, `"schnell-ä"`, `"路由"`, an emoji, a 200-character name, `""`, and `Fast` together with `fast`. Check that `choice` and the `probabilities` keys come back byte-identical.
2. **Name influence:** same two descriptions, swap the names (`fast`/`coding` versus `a`/`b` versus misleading names). If probabilities move, names are shown to the model.
3. **Count:** 1, 2, 24, 25, 26 and 27 criteria.
4. **Order:** same criteria in reversed order; compare probabilities.
5. **Overflow:** grow `state` until it fails; note the status code, the message and whether it reports token counts. Repeat with a short `state` and one very long criterion, then with long `instructions`. This also yields the template overhead.
6. **Realistic worst case:** 2000 characters of dense Java or minified JSON as `state` with the current four criteria; then with 24 routes of about 300 characters each.
7. **Required fields:** omit `instructions`; send `"state":""`; omit `criteria`; send a number as a criterion value.
8. **Body cap:** a body just over 64 KiB.
9. **Completeness:** with 10+ routes, confirm `probabilities` has every key and sums to about 1.

To close the source gap instead: read the System One handler and its validation in `github.com/ollama/ollama` at tag `v0.35.0` (the docs commit is referenced as "docs: document System One API (#18702)").

## Sources

Reached only as search excerpts, not opened:

- Ollama docs, System One API: https://docs.ollama.com/api/systemone
- Ollama docs, Decision capability: https://docs.ollama.com/capabilities/decision
- Ollama release v0.35.0: https://github.com/ollama/ollama/releases/tag/v0.35.0
- Ollama blog announcement: https://ollama.com/blog/ollama-now-supports-jev-style-decision-models
- Library pages: https://ollama.com/library/tev1 , https://ollama.com/library/nimble , https://ollama.com/library/laya
- ollama-js README: https://github.com/ollama/ollama-js
- Tev1 model card: https://huggingface.co/togethercomputer/Tev1-0.8B-experimental
- Tev1 4B GGUF repackaging: https://huggingface.co/bartowski/togethercomputer_Tev1-4B-experimental-GGUF

Secondary:

- https://llmconfigurator.com/en/guides/troubleshooting/ollama-systemone-errors
- https://llmconfigurator.com/en/guides/decision-models/ollama-setup
- https://github.com/Alberto-Codes/judgevet/issues/296
- https://ollama.com/iapp/openthai-systemone (community model page)
- https://kmail.at/blog/system-one-goes-local
