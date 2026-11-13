#!/usr/bin/env bash
set -euo pipefail

echo 'Host devices:'
ls -l /dev/kfd /dev/dri/renderD* 2>/dev/null || true

echo
echo 'Groups:'
getent group render video || true

echo
echo 'GPU device nodes in the running LLM service containers of the myai app:'
for container in $(docker ps --filter label=com.linkintersystems.myai.managed=true --format '{{.Names}}'); do
    echo "$container:"
    docker exec "$container" sh -c 'ls -l /dev/kfd /dev/dri 2>/dev/null || echo "  no GPU device nodes"' || true
done
