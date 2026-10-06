#!/usr/bin/env bash
set -euo pipefail

echo 'Host devices:'
ls -l /dev/kfd /dev/dri/renderD* 2>/dev/null || true

echo
echo 'Groups:'
getent group render video || true

echo
echo 'Ollama container GPU test:'
docker compose exec ollama ollama ps || true
