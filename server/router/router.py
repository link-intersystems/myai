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

# The myai app holds the editable router configuration.
MYAI_APP_URL = os.getenv(
    "MYAI_APP_URL",
    "http://127.0.0.1:8080",
).rstrip("/")

# The model name OpenAI-compatible clients see in GET /v1/models.
ROUTED_MODEL_ID = os.getenv("ROUTED_MODEL_ID", "auto")

ROUTER_CONFIG_TIMEOUT = float(os.getenv("ROUTER_CONFIG_TIMEOUT", "2"))

# Used whenever the myai app has no saved configuration or cannot be reached.
DEFAULT_CONFIG = {
    "routerModel": os.getenv("ROUTER_MODEL", "tev1:4b"),
    "instructions": (
        "Choose the best model route for this software "
        "engineering request."
    ),
    "defaultRoute": "coding",
    "routes": [
        {
            "name": "fast",
            "model": os.getenv(
                "MODEL_FAST",
                "qwen3.6-128k",
            ),
            "condition": (
                "Simple explanation, tiny isolated code change, "
                "formatting, straightforward test, lookup, or "
                "low-risk task."
            ),
        },
        {
            "name": "coding",
            "model": os.getenv(
                "MODEL_CODING",
                "qwen3-coder-next-128k",
            ),
            "condition": (
                "Normal software implementation, Java development, "
                "refactoring, repository exploration, multi-file "
                "changes, tests, API changes, or ordinary debugging."
            ),
        },
        {
            "name": "reasoning",
            "model": os.getenv(
                "MODEL_REASONING",
                "deepseek-r1-70b-64k",
            ),
            "condition": (
                "Difficult root-cause analysis, concurrency bug, "
                "deadlock, race condition, subtle performance issue, "
                "complex architecture decision, or difficult debugging "
                "requiring substantial reasoning."
            ),
        },
        {
            "name": "large_context",
            "model": os.getenv(
                "MODEL_LARGE_CONTEXT",
                "qwen3-coder-next-128k",
            ),
            "condition": (
                "Task whose main difficulty is understanding a broad "
                "codebase spanning many files, modules, services, or "
                "a very large repository."
            ),
        },
    ],
}


def validate_config(config):
    """Raise ValueError unless config has the shape of DEFAULT_CONFIG, or is a bypass."""
    if not isinstance(config, dict):
        raise ValueError("configuration is not an object")

    # Bypassed in the myai app: forward everything unchanged to this server.
    if "bypass" in config:
        bypass = config["bypass"]
        url = bypass.get("url") if isinstance(bypass, dict) else None

        if not isinstance(url, str) or not url.startswith(("http://", "https://")):
            raise ValueError("bypass without an http(s) url")

        return config

    for key in ("routerModel", "instructions", "defaultRoute"):
        if not isinstance(config.get(key), str) or not config[key].strip():
            raise ValueError(f"missing {key}")

    routes = config.get("routes")

    if not isinstance(routes, list) or not routes:
        raise ValueError("no routes")

    names = set()

    for route in routes:
        if not isinstance(route, dict):
            raise ValueError("route is not an object")

        for key in ("name", "model", "condition"):
            if not isinstance(route.get(key), str) or not route[key].strip():
                raise ValueError(f"route without {key}")

        if route["name"] in names:
            raise ValueError(f"duplicate route {route['name']}")

        names.add(route["name"])

    if config["defaultRoute"] not in names:
        raise ValueError("default route is not one of the routes")

    return config


async def load_config():
    """Ask the myai app on every call; fall back to DEFAULT_CONFIG on any failure."""
    try:
        async with httpx.AsyncClient(timeout=ROUTER_CONFIG_TIMEOUT) as client:
            response = await client.get(f"{MYAI_APP_URL}/api/router-config")

        # The app answers 404 while nothing has been saved there.
        if response.status_code == 404:
            return DEFAULT_CONFIG, "default"

        response.raise_for_status()

        return validate_config(response.json()), "myai-app"

    except Exception as exc:
        print(
            f"ROUTER CONFIG ERROR, using defaults: "
            f"{type(exc).__name__}: {exc}",
            flush=True,
        )

        return DEFAULT_CONFIG, "default"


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


async def choose_model(messages, config):
    routes = {route["name"]: route["model"] for route in config["routes"]}
    routing_text = extract_routing_text(messages)

    # A single route means the router is disabled in the myai app: nothing to choose.
    if len(routes) == 1 or not routing_text.strip():
        route = config["defaultRoute"]
        return route, routes[route], {}, None

    payload = {
        "model": config["routerModel"],
        "state": routing_text,
        "keep_alive": "30m",
        "questions": {
            "route": {
                "type": "choice",
                "instructions": config["instructions"],
                "criteria": {
                    route["name"]: route["condition"]
                    for route in config["routes"]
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

    if route not in routes:
        raise RuntimeError(
            f"Unknown route returned by Nimble: {route}"
        )

    return route, routes[route], probabilities, confidence


def bypass_url(config):
    """The server to forward every request to, or None while routing."""
    bypass = config.get("bypass")
    return bypass["url"].rstrip("/") if bypass else None


# Not passed on when forwarding a request unchanged.
HOP_BY_HOP_HEADERS = {
    "host",
    "content-length",
    "connection",
    "keep-alive",
    "proxy-connection",
    "te",
    "trailer",
    "transfer-encoding",
    "upgrade",
}


async def bypass(request, base_url):
    """Forward the request as it is, so clients see and choose the server's own models."""
    headers = {
        name: value
        for name, value in request.headers.items()
        if name.lower() not in HOP_BY_HOP_HEADERS
    }
    # The answer is streamed back raw, so it must not arrive compressed.
    headers["accept-encoding"] = "identity"

    url = f"{base_url}{request.url.path}"

    if request.url.query:
        url = f"{url}?{request.url.query}"

    print(
        f"bypass {request.method} {request.url.path} -> {base_url}",
        flush=True,
    )

    return await forward(
        url,
        headers,
        method=request.method,
        content=await request.body(),
    )


@app.get("/health")
async def health():
    config, config_source = await load_config()

    if bypass_url(config):
        return {
            "status": "ok",
            "myai_app_url": MYAI_APP_URL,
            "config_source": config_source,
            "mode": "bypassed",
            "bypass": config["bypass"],
        }

    return {
        "status": "ok",
        "ollama_url": OLLAMA_URL,
        "ollama_router_url": OLLAMA_ROUTER_URL,
        "myai_app_url": MYAI_APP_URL,
        "config_source": config_source,
        "mode": "routed" if len(config["routes"]) > 1 else "single_route",
        "router_model": config["routerModel"],
        "default_route": config["defaultRoute"],
        "routes": {
            route["name"]: route["model"] for route in config["routes"]
        },
    }


async def route_messages(messages_list, requested_model, config, config_source):
    """Return the selected model, or an error response when routing fails."""
    try:
        (
            route,
            selected_model,
            probabilities,
            confidence,
        ) = await choose_model(messages_list, config)

    except Exception as exc:
        print(
            f"ROUTING ERROR: {type(exc).__name__}: {exc}",
            flush=True,
        )

        return None, JSONResponse(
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
        f"config={config_source} "
        f"requested_model={requested_model} "
        f"selected_model={selected_model} "
        f"confidence={confidence} "
        f"probabilities={probabilities}",
        flush=True,
    )

    return selected_model, None


async def forward(url, headers, body=None, method="POST", content=None):
    """Send body (JSON) or content (raw) to Ollama and stream its answer back to the client."""
    client = httpx.AsyncClient(timeout=None)

    try:
        upstream_request = client.build_request(
            method,
            url,
            headers=headers,
            json=body,
            content=content,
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
            f"url={url} model={(body or {}).get('model')} body={error_text}",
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


@app.post("/v1/messages")
async def messages(request: Request):
    # Fetched for every request, so edits in the myai app apply immediately.
    config, config_source = await load_config()

    if bypass_url(config):
        return await bypass(request, bypass_url(config))

    body = await request.json()

    selected_model, error = await route_messages(
        body.get("messages", []),
        body.get("model", "unknown"),
        config,
        config_source,
    )

    if error:
        return error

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

    return await forward(f"{OLLAMA_URL}/v1/messages", headers, body)


# OpenAI-compatible API, for clients such as IntelliJ that only speak OpenAI.
# Every request is routed, so the only model offered is ROUTED_MODEL_ID,
# unless bypassed: then the server's own models are listed.
@app.get("/v1/models")
async def models(request: Request):
    config, _ = await load_config()

    if bypass_url(config):
        return await bypass(request, bypass_url(config))

    return {
        "object": "list",
        "data": [
            {
                "id": ROUTED_MODEL_ID,
                "object": "model",
                "created": 0,
                "owned_by": "myai-router",
            }
        ],
    }


@app.post("/v1/chat/completions")
async def chat_completions(request: Request):
    config, config_source = await load_config()

    if bypass_url(config):
        return await bypass(request, bypass_url(config))

    body = await request.json()

    selected_model, error = await route_messages(
        body.get("messages", []),
        body.get("model", "unknown"),
        config,
        config_source,
    )

    if error:
        return error

    body["model"] = selected_model

    headers = {
        "content-type": "application/json",
        "authorization": f"Bearer {OLLAMA_API_KEY}",
    }

    return await forward(f"{OLLAMA_URL}/v1/chat/completions", headers, body)


# While bypassed, everything else (e.g. Ollama's own /api/tags, /api/chat) is
# forwarded as well; while routing there is nothing here.
@app.api_route(
    "/{path:path}",
    methods=["GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS"],
)
async def passthrough(request: Request, path: str):
    config, _ = await load_config()

    if bypass_url(config):
        return await bypass(request, bypass_url(config))

    return JSONResponse(
        status_code=404,
        content={
            "error": {
                "type": "not_found",
                "message": f"Not found: /{path} (only forwarded while the router is bypassed)",
            }
        },
    )
