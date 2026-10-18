
#!/usr/bin/env bash

set -o pipefail

MODEL="${1:?Usage: $0 <ollama-model> [benchmark-file]}"

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
BENCHMARK="${2:-$SCRIPT_DIR/BENCHMARK_PROMPT.md}"

# Example: deepseek-r1-70b-64k:latest -> deepseek-r1.out.txt
MODEL_BASE="${MODEL%%:*}"
OUTPUT_NAME="$(echo "$MODEL_BASE" | cut -d- -f1-2).out.txt"
OUTPUT="$SCRIPT_DIR/$OUTPUT_NAME"

if [[ ! -f "$BENCHMARK" ]]; then
    echo "Benchmark file not found: $BENCHMARK" >&2
    exit 1
fi

echo "Model:      $MODEL"
echo "Prompt:     $BENCHMARK"
echo "Output:     $OUTPUT"
echo

printf -v MODEL_QUOTED '%q' "$MODEL"
printf -v PROMPT_QUOTED '%q' "$(cat "$BENCHMARK")"

COMMAND="myai exec ollama-gpu ollama run --verbose --think=medium --keepalive 0 $MODEL_QUOTED $PROMPT_QUOTED"

script -q -e -c "$COMMAND" /dev/null 2>&1 \
    | tee >(sed -u -E \
        's/\x1B\[[0-9;?]*[ -/]*[@-~]//g; s/\r//g' \
        > "$OUTPUT")

EXIT_CODE=${PIPESTATUS[0]}

echo
echo "Benchmark finished."
echo "Output saved to: $OUTPUT"

exit "$EXIT_CODE"
