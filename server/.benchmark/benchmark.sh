
#!/usr/bin/env bash

set -o pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"

MODEL=""
THINK="medium"
BENCHMARK="$SCRIPT_DIR/BENCHMARK_PROMPT.md"
OUTPUT=""

usage() {
    cat <<EOF
Usage: $(basename "$0") --model MODEL [OPTIONS]

Options:
  -m, --model MODEL    Ollama model name (required)
  -t, --think LEVEL    Thinking: low, medium, high, true, false
                       Default: medium
  -p, --prompt FILE    Benchmark prompt file
                       Default: BENCHMARK_PROMPT.md
  -o, --output FILE    Output file (default: derived from model)
  -h, --help           Show this help

Examples:
  $(basename "$0") -m gpt-oss:20b -t high
  $(basename "$0") -m qwen3.8:27b -t false
  $(basename "$0") -m deepseek-r1-70b-64k:latest -p test.md
EOF
}

# Parse named arguments
while [[ $# -gt 0 ]]; do
    case "$1" in
        -m|--model)
            [[ $# -ge 2 ]] || { echo "Missing model" >&2; exit 1; }
            MODEL="$2"
            shift 2
            ;;
        -t|--think)
            [[ $# -ge 2 ]] || { echo "Missing thinking level" >&2; exit 1; }
            THINK="$2"
            shift 2
            ;;
        -p|--prompt)
            [[ $# -ge 2 ]] || { echo "Missing prompt file" >&2; exit 1; }
            BENCHMARK="$2"
            shift 2
            ;;
        -o|--output)
            [[ $# -ge 2 ]] || { echo "Missing output file" >&2; exit 1; }
            OUTPUT="$2"
            shift 2
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            echo "Unknown argument: $1" >&2
            usage
            exit 1
            ;;
    esac
done

if [[ -z "$MODEL" ]]; then
    echo "Error: --model is required" >&2
    usage
    exit 1
fi

# Validate thinking option
case "$THINK" in
    low|medium|high|true|false) ;;
    *)
        echo "Invalid thinking level: $THINK" >&2
        exit 1
        ;;
esac

if [[ ! -f "$BENCHMARK" ]]; then
    echo "Benchmark file not found: $BENCHMARK" >&2
    exit 1
fi

# Derive output filename from model
if [[ -z "$OUTPUT" ]]; then
    MODEL_BASE="${MODEL%%:*}"
    OUTPUT_NAME="$(echo "$MODEL_BASE" | cut -d- -f1-2).out.txt"
    OUTPUT="$SCRIPT_DIR/$OUTPUT_NAME"
fi

echo "Model:      $MODEL"
echo "Thinking:   $THINK"
echo "Prompt:     $BENCHMARK"
echo "Output:     $OUTPUT"
echo

# Quote values for shell execution inside script's PTY
printf -v MODEL_QUOTED '%q' "$MODEL"
printf -v PROMPT_QUOTED '%q' "$(cat "$BENCHMARK")"
printf -v THINK_QUOTED '%q' "$THINK"

COMMAND="myai exec ollama-gpu ollama run --verbose --think=$THINK_QUOTED --keepalive 0 $MODEL_QUOTED $PROMPT_QUOTED"

# Execute inside a pseudo-terminal.
# Preserve ANSI sequences in terminal, remove them from saved file.
script -q -e -c "$COMMAND" /dev/null 2>&1 \
    | tee >(sed -u -E \
        's/\x1B\[[0-9;?]*[ -/]*[@-~]//g; s/\r//g' \
        > "$OUTPUT")

EXIT_CODE=${PIPESTATUS[0]}

echo
echo "Benchmark finished (exit code: $EXIT_CODE)"
echo "Output saved to: $OUTPUT"

exit "$EXIT_CODE"
