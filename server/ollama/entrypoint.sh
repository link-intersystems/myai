#!/usr/bin/env bash
set -Eeuo pipefail
MODELS_FILE=${MODELS_FILE:-/etc/ollama/models.txt}
server_pid=
init_pid=
cleanup() {
  trap - EXIT INT TERM
  rm -f /tmp/ollama-ready
  if [[ -n "$init_pid" ]]; then
    kill "$init_pid" 2>/dev/null || true
    wait "$init_pid" 2>/dev/null || true
  fi
  if [[ -n "$server_pid" ]]; then
    kill "$server_pid" 2>/dev/null || true
    wait "$server_pid" 2>/dev/null || true
  fi
}
trap cleanup EXIT
trap 'exit 0' TERM INT
rm -f /tmp/ollama-ready
[[ -r "$MODELS_FILE" ]] || { echo "Cannot read $MODELS_FILE" >&2; exit 1; }
# Devices set in the myai app: "cpu" or GPU cards such as "0,2". They replace the
# compose file's ROCR_VISIBLE_DEVICES; the app restarts the container when they change.
if [[ -n "${MYAI_DEVICES_FILE:-}" && -r "$MYAI_DEVICES_FILE" ]]; then
  devices=$(<"$MYAI_DEVICES_FILE")
  devices=${devices//[[:space:]]/}
  if [[ $devices == cpu ]]; then
    export ROCR_VISIBLE_DEVICES=-1 HIP_VISIBLE_DEVICES=-1 CUDA_VISIBLE_DEVICES=-1 GGML_VK_VISIBLE_DEVICES=-1
    echo "Devices: CPU only, set in the myai app."
  elif [[ $devices =~ ^[0-9]{1,2}(,[0-9]{1,2})*$ ]]; then
    export ROCR_VISIBLE_DEVICES=$devices
    unset HIP_VISIBLE_DEVICES CUDA_VISIBLE_DEVICES GGML_VK_VISIBLE_DEVICES
    echo "Devices: GPUs $devices, set in the myai app."
  fi
fi
ollama serve &
server_pid=$!
# The server listens on all interfaces; initialization uses its loopback endpoint.
export OLLAMA_HOST=127.0.0.1:11434
initialize() {
  local ready=0 line target base context extra
  for (( attempt=0; attempt<120; attempt++ )); do
    if ollama list >/dev/null 2>&1; then ready=1; break; fi
    sleep 1
  done
  (( ready == 1 )) || { echo 'Ollama did not become ready' >&2; return 1; }
  ensure_model() {
    if ! ollama show "$1" >/dev/null 2>&1; then
      echo "Downloading $1"
      ollama pull "$1"
    else
      echo "Already available: $1"
    fi
  }
  while IFS= read -r line || [[ -n "$line" ]]; do
    line=${line%$'\r'}
    line=${line%%#*}
    target= base= context= extra=
    read -r target base context extra <<< "$line" || true
    [[ -n "$target" ]] || continue
    if [[ -z "$base" ]]; then
      ensure_model "$target"
    else
      [[ "$context" =~ ^[1-9][0-9]*$ && -z "$extra" ]] || {
        echo "Invalid entry: $line (expected TARGET BASE CONTEXT_SIZE)" >&2
        return 1
      }
      ensure_model "$base"
      printf 'FROM %s\nPARAMETER num_ctx %s\n' "$base" "$context" > /tmp/ollama.Modelfile
      echo "Creating $target with context $context"
      ollama create "$target" -f /tmp/ollama.Modelfile
    fi
  done < "$MODELS_FILE"
  touch /tmp/ollama-ready
  echo 'All configured models are ready.'
}
# Pull models in the background; the server keeps running even if pulls fail.
(
  until initialize; do
    echo "Model initialization failed; retrying in ${MODEL_RETRY_SECONDS:-60}s" >&2
    sleep "${MODEL_RETRY_SECONDS:-60}"
  done
) &
init_pid=$!
wait "$server_pid"
