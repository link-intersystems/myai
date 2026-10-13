import os

import httpx
from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse, StreamingResponse
from starlette.background import BackgroundTask


app = FastAPI()

# Coding models run on the GPU-backed Ollama instance.
OLLAMA_URL = os.getenv(
    "OLLAMA_URL",
    "http://127.0.0.1:11434",
).rstrip("/")

# Nimble runs on the CPU-only Ollama instance.
OLLAMA_ROUTER_URL = os.getenv(
    "OLLAMA_ROUTER_URL",
    "http://127.0.0.1:11435",
).rstrip("/")

# Ollama doesn't validate this; it just needs to be present for Anthropic-compatible clients.
OLLAMA_API_KEY = os.getenv("OLLAMA_API_KEY", "ollama")

ROUTES = {
    "fast": os.getenv(
        "MODEL_FAST",
        "qwen3.6-128k",
    ),
    "coding": os.getenv(
        "MODEL_CODING",
        "qwen3-coder-next-128k",
    ),
    "reasoning": os.getenv(
        "MODEL_REASONING",
        "deepseek-r1-70b-64k",
    ),
    "large_context": os.getenv(
        "MODEL_LARGE_CONTEXT",
        "qwen3-coder-next-128k",
    ),
}

ROUTER_MODEL = os.getenv("ROUTER_MODEL", "tev1:4b")

def content_to_text(content):
    if isinstance(content, str):
        return content

    if not isinstance(content, list):
        return ""

    parts = []

    for block in content:
        if not isinstance(block, dict):
            continue

        if block.get("type") == "text":
            text = block.get("text")

            if isinstance(text, str):
                parts.append(text)

    return "\n".join(parts)


def extract_routing_text(messages):
    """Prefer the latest user text and exclude large tool results."""
    for message in reversed(messages):
        if message.get("role") != "user":
            continue

        text = content_to_text(message.get("content", ""))

        if text.strip():
            return text[-2000:]

    parts = []

    for message in messages[-4:]:
        text = content_to_text(message.get("content", ""))

        if text.strip():
            parts.append(text)

    return "\n".join(parts)[-12000:]


async def choose_model(messages):
    routing_text = extract_routing_text(messages)

    if not routing_text.strip():
        route = "coding"
        return route, ROUTES[route], {}, None

    payload = {
        "model": ROUTER_MODEL,
        "state": routing_text,
        "keep_alive": "30m",
        "questions": {
            "route": {
                "type": "choice",
                "instructions": (
                    "Choose the best model route for this software "
                    "engineering request."
                ),
                "criteria": {
                    "fast": (
                        "Simple explanation, tiny isolated code change, "
                        "formatting, straightforward test, lookup, or "
                        "low-risk task."
                    ),
                    "coding": (
                        "Normal software implementation, Java development, "
                        "refactoring, repository exploration, multi-file "
                        "changes, tests, API changes, or ordinary debugging."
                    ),
                    "reasoning": (
                        "Difficult root-cause analysis, concurrency bug, "
                        "deadlock, race condition, subtle performance issue, "
                        "complex architecture decision, or difficult debugging "
                        "requiring substantial reasoning."
                    ),
                    "large_context": (
                        "Task whose main difficulty is understanding a broad "
                        "codebase spanning many files, modules, services, or "
                        "a very large repository."
                    ),
                },
            }
        },
    }

    async with httpx.AsyncClient(timeout=60) as client:
        response = await client.post(
            f"{OLLAMA_ROUTER_URL}/v1/systemone",
            json=payload,
        )

        if response.status_code >= 400:
            error_body = response.text

            print(
                f"SYSTEMONE ERROR status={response.status_code} "
                f"body={error_body}",
                flush=True,
            )

            raise RuntimeError(
                f"System One returned HTTP "
                f"{response.status_code}: {error_body}"
            )

        result = response.json()

    route_answer = result["answers"]["route"]
    route = route_answer["choice"]
    probabilities = route_answer.get("probabilities", {})
    confidence = route_answer.get("confidence")

    if route not in ROUTES:
        raise RuntimeError(
            f"Unknown route returned by Nimble: {route}"
        )

    return route, ROUTES[route], probabilities, confidence


@app.get("/health")
async def health():
    return {
        "status": "ok",
        "ollama_url": OLLAMA_URL,
        "ollama_router_url": OLLAMA_ROUTER_URL,
        "routes": ROUTES,
    }


@app.post("/v1/messages")
async def messages(request: Request):
    body = await request.json()
    requested_model = body.get("model", "unknown")
    messages_list = body.get("messages", [])

    try:
        (
            route,
            selected_model,
            probabilities,
            confidence,
        ) = await choose_model(messages_list)

    except Exception as exc:
        print(
            f"ROUTING ERROR: {type(exc).__name__}: {exc}",
            flush=True,
        )

        return JSONResponse(
            status_code=500,
            content={
                "error": {
                    "type": "router_error",
                    "message": f"Routing failed: {type(exc).__name__}: {exc}",
                }
            },
        )

    print(
        f"route={route} "
        f"requested_model={requested_model} "
        f"selected_model={selected_model} "
        f"confidence={confidence} "
        f"probabilities={probabilities}",
        flush=True,
    )

    body["model"] = selected_model

    headers = {
        "content-type": "application/json",
        "x-api-key": OLLAMA_API_KEY,
        "anthropic-version": request.headers.get(
            "anthropic-version",
            "2023-06-01",
        ),
    }

    anthropic_beta = request.headers.get("anthropic-beta")

    if anthropic_beta:
        headers["anthropic-beta"] = anthropic_beta

    client = httpx.AsyncClient(timeout=None)

    try:
        upstream_request = client.build_request(
            "POST",
            f"{OLLAMA_URL}/v1/messages",
            headers=headers,
            json=body,
        )

        upstream = await client.send(
            upstream_request,
            stream=True,
        )

    except Exception as exc:
        await client.aclose()

        print(
            f"OLLAMA CONNECTION ERROR: {exc}",
            flush=True,
        )

        return JSONResponse(
            status_code=502,
            content={
                "error": {
                    "type": "upstream_error",
                    "message": str(exc),
                }
            },
        )

    if upstream.status_code >= 400:
        try:
            data = await upstream.aread()
            error_text = data.decode("utf-8", errors="replace")
        finally:
            await upstream.aclose()
            await client.aclose()

        print(
            f"OLLAMA ERROR status={upstream.status_code} "
            f"model={selected_model} body={error_text}",
            flush=True,
        )

        return JSONResponse(
            status_code=upstream.status_code,
            content={
                "error": {
                    "type": "ollama_error",
                    "message": error_text,
                }
            },
        )

    async def close_upstream():
        try:
            await upstream.aclose()
        finally:
            await client.aclose()

    response_headers = {}

    if "content-type" in upstream.headers:
        response_headers["content-type"] = (
            upstream.headers["content-type"]
        )

    return StreamingResponse(
        upstream.aiter_raw(),
        status_code=upstream.status_code,
        headers=response_headers,
        background=BackgroundTask(close_upstream),
    )