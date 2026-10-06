import json
import os
from typing import AsyncIterator

import httpx
from fastapi import FastAPI, Request, Response
from fastapi.responses import StreamingResponse

app = FastAPI(title="Local Ollama Router")
BASE = os.getenv("OLLAMA_BASE_URL", "http://ollama:11434").rstrip("/")
ALIASES = {
    "systemone": os.getenv("SYSTEMONE_MODEL", "qwen3.6-128k:latest"),
    "systemtwo": os.getenv("SYSTEMTWO_MODEL", "qwen3-coder-next:latest"),
}
DEFAULT_MODEL = os.getenv("DEFAULT_MODEL", ALIASES["systemone"])


def _headers(request: Request) -> dict[str, str]:
    # Do not forward hop-by-hop headers or the original Host header.
    blocked = {"host", "content-length", "connection", "transfer-encoding"}
    return {k: v for k, v in request.headers.items() if k.lower() not in blocked}


async def _stream(resp: httpx.Response) -> AsyncIterator[bytes]:
    try:
        async for chunk in resp.aiter_raw():
            yield chunk
    finally:
        await resp.aclose()


async def _proxy(request: Request, target_path: str, body: bytes | None = None):
    client = httpx.AsyncClient(timeout=None)
    req = client.build_request(
        request.method,
        f"{BASE}{target_path}",
        params=request.query_params,
        headers=_headers(request),
        content=body if body is not None else await request.body(),
    )
    resp = await client.send(req, stream=True)

    # Streaming is important for Ollama/OpenAI token streams.
    content_type = resp.headers.get("content-type", "")
    headers = {
        k: v
        for k, v in resp.headers.items()
        if k.lower() not in {"content-length", "connection", "transfer-encoding", "content-encoding"}
    }
    if "text/event-stream" in content_type or "application/x-ndjson" in content_type:
        async def generate():
            try:
                async for chunk in resp.aiter_raw():
                    yield chunk
            finally:
                await resp.aclose()
                await client.aclose()
        return StreamingResponse(generate(), status_code=resp.status_code, headers=headers, media_type=content_type)

    data = await resp.aread()
    await resp.aclose()
    await client.aclose()
    return Response(content=data, status_code=resp.status_code, headers=headers, media_type=content_type or None)


@app.get("/health")
async def health():
    return {"status": "ok", "backend": BASE, "aliases": ALIASES}


@app.api_route("/v1/{alias}", methods=["POST"])
async def alias_chat(alias: str, request: Request):
    """
    Compatibility route for URLs such as /v1/systemone.
    The request body is sent to Ollama's OpenAI-compatible /v1/chat/completions.
    Any incoming model value is replaced by the configured alias model.
    """
    raw = await request.body()
    try:
        payload = json.loads(raw or b"{}")
    except json.JSONDecodeError:
        return Response(content='{"error":"invalid JSON"}', status_code=400, media_type="application/json")

    payload["model"] = ALIASES.get(alias, DEFAULT_MODEL)
    return await _proxy(
        request,
        "/v1/chat/completions",
        json.dumps(payload).encode("utf-8"),
    )


@app.api_route("/{path:path}", methods=["GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"])
async def passthrough(path: str, request: Request):
    # Everything else remains normal Ollama API traffic.
    return await _proxy(request, f"/{path}")
