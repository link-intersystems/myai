# Probe System One limits on the live server

Type: task
Status: resolved

## Question

The research in ticket 02 could not read Ollama's source or reach the server, so its limits are unverified. Run the `curl` probes listed in `server/docs/2026-10-13-system-one-choice-limits.md` (branch `research/system-one-choice-limits`) against `ollama-cpu` and record the results: behaviour at 1, 25, 26 and 27 choices; choice names with spaces, uppercase, unicode and empty string; the status code and message on context overflow; whether `instructions` is optional and `state` may be empty; whether `probabilities` always carries every choice.

HITL: the server is not reachable from the agent sandbox, so the human runs the probes.

## Answer

The probes were not run; the user decided they are not needed. The limits from [System One choice question limits](02-system-one-choice-limits.md) stay unverified, and [Route editing rules](03-route-editing-rules.md) works around that with conservative rules instead of measured ones.

- **What was done.** A script covering all probes was written: [`assets/probe-system-one.py`](../assets/probe-system-one.py). It was syntax-checked only, never run against the server. It is kept in case real numbers are wanted later.
- **Fact learned on the way.** The live nginx answers `/ollama-router/` with HTTP 401 without a bearer token. The nginx template in the repo dropped that check on 2026-10-06, so the server is still running nginx from before that change.
- **The one limit that cannot be covered by caution** is how much criteria text fits the router model's 4096-token context. The proposal carried into Route editing rules is to handle it by design: a modest character limit per criterion, and the router falling back to the default route when classification fails.
