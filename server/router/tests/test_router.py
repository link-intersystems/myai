import json
import sys
from pathlib import Path

import httpx
import pytest
import respx
from fastapi.testclient import TestClient

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import router  # noqa: E402

CONFIG_URL = f"{router.MYAI_APP_URL}/api/router-config"
SYSTEMONE_URL = f"{router.OLLAMA_ROUTER_URL}/v1/systemone"
MESSAGES_URL = f"{router.OLLAMA_URL}/v1/messages"
CHAT_COMPLETIONS_URL = f"{router.OLLAMA_URL}/v1/chat/completions"

APP_CONFIG = {
    "routerModel": "classifier:1b",
    "instructions": "Pick one.",
    "defaultRoute": "big",
    "routes": [
        {"name": "small", "model": "small-model", "condition": "Easy."},
        {"name": "big", "model": "big-model", "condition": "Hard."},
    ],
}

REQUEST = {
    "model": "claude",
    "messages": [{"role": "user", "content": "Fix the bug"}],
}


@pytest.fixture
def client():
    return TestClient(router.app)


def mock_models(mock, choice):
    """Mock System One answering `choice` and the model server echoing OK."""
    systemone = mock.post(SYSTEMONE_URL).respond(
        json={"answers": {"route": {"choice": choice}}}
    )
    upstream = mock.post(MESSAGES_URL).respond(json={"ok": True})
    return systemone, upstream


def sent(route):
    return json.loads(route.calls.last.request.content)


@respx.mock
def test_uses_configuration_from_myai_app(client):
    respx.get(CONFIG_URL).respond(json=APP_CONFIG)
    systemone, upstream = mock_models(respx, "small")

    assert client.post("/v1/messages", json=REQUEST).status_code == 200

    classifier = sent(systemone)
    assert classifier["model"] == "classifier:1b"
    assert classifier["questions"]["route"]["instructions"] == "Pick one."
    assert classifier["questions"]["route"]["criteria"] == {
        "small": "Easy.",
        "big": "Hard.",
    }
    assert sent(upstream)["model"] == "small-model"


@respx.mock
def test_fetches_configuration_for_every_request(client):
    config = respx.get(CONFIG_URL).respond(json=APP_CONFIG)
    _, upstream = mock_models(respx, "small")

    client.post("/v1/messages", json=REQUEST)
    changed = json.loads(json.dumps(APP_CONFIG))
    changed["routes"][0]["model"] = "other-model"
    config.respond(json=changed)
    client.post("/v1/messages", json=REQUEST)

    assert config.call_count == 2
    assert sent(upstream)["model"] == "other-model"


@pytest.mark.parametrize(
    "failure",
    [
        {"side_effect": httpx.ConnectError("down")},
        {"side_effect": httpx.ReadTimeout("slow")},
        {"status_code": 500},
        {"status_code": 404},
        {"status_code": 200, "text": "not json"},
        {"status_code": 200, "json": {"routes": []}},
        {"status_code": 200, "json": {**APP_CONFIG, "defaultRoute": "gone"}},
    ],
)
@respx.mock
def test_falls_back_to_defaults_when_myai_app_fails(client, failure):
    respx.get(CONFIG_URL).mock(
        side_effect=failure["side_effect"]
    ) if "side_effect" in failure else respx.get(CONFIG_URL).respond(**failure)
    systemone, upstream = mock_models(respx, "reasoning")

    assert client.post("/v1/messages", json=REQUEST).status_code == 200

    defaults = {r["name"]: r for r in router.DEFAULT_CONFIG["routes"]}
    classifier = sent(systemone)
    assert classifier["model"] == router.DEFAULT_CONFIG["routerModel"]
    assert set(classifier["questions"]["route"]["criteria"]) == set(defaults)
    assert sent(upstream)["model"] == defaults["reasoning"]["model"]


@respx.mock
def test_default_route_is_used_without_routing_text(client):
    respx.get(CONFIG_URL).respond(json=APP_CONFIG)
    systemone, upstream = mock_models(respx, "small")

    client.post("/v1/messages", json={"model": "claude", "messages": []})

    assert not systemone.called
    assert sent(upstream)["model"] == "big-model"


@respx.mock
def test_single_route_is_used_without_classification(client):
    disabled = {**APP_CONFIG, "routes": [APP_CONFIG["routes"][1]]}
    respx.get(CONFIG_URL).respond(json=disabled)
    systemone, upstream = mock_models(respx, "small")

    assert client.post("/v1/messages", json=REQUEST).status_code == 200

    assert not systemone.called
    assert sent(upstream)["model"] == "big-model"


@respx.mock
def test_health_reports_effective_configuration(client):
    respx.get(CONFIG_URL).respond(json=APP_CONFIG)

    health = client.get("/health").json()

    assert health["config_source"] == "myai-app"
    assert health["routes"] == {"small": "small-model", "big": "big-model"}

    respx.get(CONFIG_URL).mock(side_effect=httpx.ConnectError("down"))

    health = client.get("/health").json()

    assert health["config_source"] == "default"
    assert set(health["routes"]) == {
        "fast",
        "coding",
        "reasoning",
        "large_context",
    }


@respx.mock
def test_lists_routed_model_for_openai_clients(client):
    response = client.get("/v1/models")

    assert response.status_code == 200
    assert [m["id"] for m in response.json()["data"]] == [router.ROUTED_MODEL_ID]


@respx.mock
def test_routes_openai_chat_completions(client):
    respx.get(CONFIG_URL).respond(json=APP_CONFIG)
    systemone = respx.post(SYSTEMONE_URL).respond(
        json={"answers": {"route": {"choice": "small"}}}
    )
    upstream = respx.post(CHAT_COMPLETIONS_URL).respond(json={"ok": True})

    response = client.post(
        "/v1/chat/completions",
        json={
            "model": "auto",
            "stream": True,
            "messages": [
                {"role": "system", "content": "You are helpful."},
                {"role": "user", "content": [{"type": "text", "text": "Fix it"}]},
            ],
        },
    )

    assert response.status_code == 200
    assert sent(systemone)["state"] == "Fix it"
    forwarded = sent(upstream)
    assert forwarded["model"] == "small-model"
    assert forwarded["stream"] is True
    assert upstream.calls.last.request.headers["authorization"] == (
        f"Bearer {router.OLLAMA_API_KEY}"
    )


@respx.mock
def test_chat_completions_reports_routing_failure(client):
    respx.get(CONFIG_URL).respond(json=APP_CONFIG)
    respx.post(SYSTEMONE_URL).respond(status_code=500)

    response = client.post("/v1/chat/completions", json={**REQUEST, "model": "auto"})

    assert response.status_code == 500
    assert response.json()["error"]["type"] == "router_error"


BYPASS_URL = "http://other-ollama:11435"
BYPASS_CONFIG = {"bypass": {"server": "AI Router", "url": BYPASS_URL + "/"}}


@respx.mock
def test_bypass_forwards_requests_unchanged(client):
    respx.get(CONFIG_URL).respond(json=BYPASS_CONFIG)
    systemone = respx.post(SYSTEMONE_URL).respond(json={})
    upstream = respx.post(f"{BYPASS_URL}/v1/messages").respond(json={"ok": True})

    response = client.post(
        "/v1/messages",
        json={**REQUEST, "model": "qwen3:8b"},
        headers={"x-api-key": "client-key"},
    )

    assert response.status_code == 200
    assert response.json() == {"ok": True}
    assert not systemone.called
    assert sent(upstream)["model"] == "qwen3:8b"
    assert upstream.calls.last.request.headers["x-api-key"] == "client-key"


@respx.mock
def test_bypass_lists_the_servers_models(client):
    respx.get(CONFIG_URL).respond(json=BYPASS_CONFIG)
    models = {"object": "list", "data": [{"id": "qwen3:8b"}, {"id": "tev1:4b"}]}
    respx.get(f"{BYPASS_URL}/v1/models").respond(json=models)

    assert client.get("/v1/models").json() == models


@respx.mock
def test_bypass_forwards_other_paths_with_query(client):
    respx.get(CONFIG_URL).respond(json=BYPASS_CONFIG)
    tags = respx.get(f"{BYPASS_URL}/api/tags", params={"x": "1"}).respond(
        json={"models": []}
    )

    assert client.get("/api/tags?x=1").json() == {"models": []}
    assert tags.called


@respx.mock
def test_other_paths_are_not_found_while_routing(client):
    respx.get(CONFIG_URL).respond(json=APP_CONFIG)

    assert client.get("/api/tags").status_code == 404


@respx.mock
def test_health_reports_bypass(client):
    respx.get(CONFIG_URL).respond(json=BYPASS_CONFIG)

    health = client.get("/health").json()

    assert health["mode"] == "bypassed"
    assert health["bypass"]["server"] == "AI Router"


@respx.mock
def test_invalid_bypass_falls_back_to_defaults(client):
    respx.get(CONFIG_URL).respond(json={"bypass": {"url": "ftp://x"}})

    assert client.get("/health").json()["config_source"] == "default"
