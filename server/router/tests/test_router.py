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
