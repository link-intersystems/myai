#!/usr/bin/env python3
"""Probes for the ticket "Probe System One limits on the live server".

Usage: python3 probe-system-one.py [BASE_URL] [MODEL]
BASE_URL is the router server's Ollama URL, default https://localhost/ollama-router
(nginx on the server host). TLS certificates are not verified.
Set OLLAMA_TOKEN to send "Authorization: Bearer <token>" when nginx demands one.
Sends only /v1/systemone questions; changes nothing on the server.
"""
import json
import os
import ssl
import sys
import urllib.error
import urllib.request

BASE = (sys.argv[1] if len(sys.argv) > 1 else "https://localhost/ollama-router").rstrip("/")
MODEL = sys.argv[2] if len(sys.argv) > 2 else "tev1:4b"
CTX = ssl._create_unverified_context()
HEADERS = {"Content-Type": "application/json"}
if os.getenv("OLLAMA_TOKEN"):
    HEADERS["Authorization"] = "Bearer " + os.environ["OLLAMA_TOKEN"]
TWO = {"fast": "Small task.", "coding": "Normal task."}
DENSE = "if(a[i]!=b[j]){x+=f(i,j)%7;}"


def body(criteria=TWO, state="Rename a variable in one file.", instructions="Pick a route.", drop=()):
    question = {"type": "choice", "instructions": instructions, "criteria": criteria}
    payload = {"model": MODEL, "state": state, "keep_alive": "30m", "questions": {"route": question}}
    for key in drop:
        question.pop(key, None)
        payload.pop(key, None)
    return payload


def probe(label, payload):
    data = json.dumps(payload).encode()
    request = urllib.request.Request(BASE + "/v1/systemone", data=data, headers=HEADERS)
    try:
        with urllib.request.urlopen(request, timeout=300, context=CTX) as response:
            status, text = response.status, response.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as error:
        status, text = error.code, error.read().decode("utf-8", "replace")
    except Exception as error:  # connection problems, timeouts
        print(f"{label:<34} FAILED {error!r}")
        return
    line = f"{label:<34} HTTP {status} bytes={len(data)}"
    if status == 200:
        try:
            answer = json.loads(text)["answers"]["route"]
            sent = list(payload["questions"]["route"].get("criteria", {}))
            probabilities = answer.get("probabilities", {})
            line += (f" choice={answer.get('choice')!r} keys_match={sorted(probabilities) == sorted(sent)}"
                     f" n={len(probabilities)} sum={sum(probabilities.values()):.3f}"
                     f" conf={answer.get('confidence')}")
            if len(sent) <= 3:
                line += " probs=" + json.dumps(probabilities, ensure_ascii=False)
        except Exception as error:
            line += f" UNPARSED {error!r} body={text[:200]!r}"
    else:
        line += f" body={text[:300]!r}"
    print(line, flush=True)


def routes(count, size=12):
    return {f"route_{i:02d}": ("Task kind %d. " % i * 40)[:size] for i in range(count)}


print(f"# base={BASE} model={MODEL}")
probe("baseline", body())

print("# count")
for count in (1, 2, 24, 25, 26, 27):
    probe(f"count {count}", body(routes(count)))

print("# names")
for name in ("Large Context", "large-context", "FAST", "schnell-ä", "路由", "🚀", "n" * 200, ""):
    shown = name if len(name) < 20 else f"{len(name)} chars"
    probe(f"name {shown!r}", body({name: "Small task.", "coding": "Normal task."}))
probe("names 'Fast' + 'fast'", body({"Fast": "Small task.", "fast": "Normal task."}))

print("# name influence and order (compare probs)")
probe("names a/b", body({"a": "Small task.", "b": "Normal task."}))
probe("names swapped (misleading)", body({"coding": "Small task.", "fast": "Normal task."}))
probe("order reversed", body({"coding": "Normal task.", "fast": "Small task."}))

print("# required fields")
probe("no instructions", body(drop=("instructions",)))
probe("empty state", body(state=""))
probe("no state", body(drop=("state",)))
probe("no criteria", body(drop=("criteria",)))
probe("number as criterion", body({"fast": 1, "coding": "Normal task."}))

print("# overflow")
for chars in (2000, 4000, 8000, 16000, 32000):
    probe(f"dense state {chars} chars", body(state=(DENSE * 2000)[:chars]))
for chars in (4000, 16000):
    probe(f"one criterion {chars} chars", body({"fast": ("Small task. " * 2000)[:chars], "coding": "Normal task."}))
    probe(f"instructions {chars} chars", body(instructions=("Pick a route. " * 2000)[:chars]))
probe("body over 64 KiB", body(state="word " * 14000))

print("# realistic worst case")
current = {
    "fast": "Simple explanation, tiny isolated code change, formatting, straightforward test, lookup, or low-risk task.",
    "coding": "Normal software implementation, Java development, refactoring, repository exploration, multi-file "
              "changes, tests, API changes, or ordinary debugging.",
    "reasoning": "Difficult root-cause analysis, concurrency bug, deadlock, race condition, subtle performance issue, "
                 "complex architecture decision, or difficult debugging requiring substantial reasoning.",
    "large_context": "Task whose main difficulty is understanding a broad codebase spanning many files, modules, "
                     "services, or a very large repository.",
}
dense_2000 = (DENSE * 100)[:2000]
probe("4 current routes, dense 2000", body(current, state=dense_2000))
for count in (8, 12, 24):
    probe(f"{count} routes x 300, dense 2000", body(routes(count, 300), state=dense_2000))
probe("24 routes x 300, short state", body(routes(24, 300)))
probe("12 routes, completeness", body(routes(12, 60)))
