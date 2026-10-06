import os

import requests


SEARXNG_URL = os.getenv("SEARXNG_URL", "http://127.0.0.1:8081")


def web_search(query: str, max_results: int = 5) -> str:
    response = requests.get(
        f"{SEARXNG_URL}/search",
        params={
            "q": query,
            "format": "json",
        },
        timeout=30,
    )

    response.raise_for_status()

    data = response.json()

    results = data.get("results", [])[:max_results]

    lines = []

    for result in results:
        lines.append(
            f"Title: {result.get('title')}\n"
            f"URL: {result.get('url')}\n"
            f"Summary: {result.get('content')}\n"
        )

    return "\n".join(lines)
