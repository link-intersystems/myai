
#!/usr/bin/env bash

set -o pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"

MODEL=""
THINK="medium"
BENCHMARK="$SCRIPT_DIR/BENCHMARK_PROMPT.md"
OUTPUT=""
DOCKER_CONTAINER_NAME=$(docker ps --filter label=com.linkintersystems.myai.managed=true --format '{{.Names}} {{.Image}}' \
                          | while read -r n image; do case "$image" in ollama/ollama*) echo "$n"; break;; esac; done)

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

while [[ $# -gt 0 ]]; do
    case "$1" in
        -m|--model)
            [[ $# -ge 2 ]] || { echo "Missing model" >&2; exit 1; }
            MODEL="$2"
            shift 2
            ;;
        -c|--container)
            [[ $# -ge 2 ]] || { echo "Missing container" >&2; exit 1; }
            DOCKER_CONTAINER_NAME="$2"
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

if [[ -z "$DOCKER_CONTAINER_NAME" ]]; then
    echo "Error: --container is required" >&2
    usage
    exit 1
fi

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

if [[ -z "$OUTPUT" ]]; then
    OUTPUT="$SCRIPT_DIR/${MODEL//:/_}.out.txt"
fi

echo "Model:      $MODEL"
echo "Thinking:   $THINK"
echo "Prompt:     $BENCHMARK"
echo "Output:     $OUTPUT"
echo

printf -v MODEL_QUOTED '%q' "$MODEL"
printf -v PROMPT_QUOTED '%q' "$(cat "$BENCHMARK")"
printf -v THINK_QUOTED '%q' "$THINK"

COMMAND="docker exec ${DOCKER_CONTAINER_NAME} ollama run --verbose --think=$THINK_QUOTED $MODEL_QUOTED $PROMPT_QUOTED"

# Use a PTY to preserve Ollama's interactive signal handling.
# Terminal: original output.
# File: remove ANSI CSI/OSC sequences, carriage returns and spinners.

ESC=$'\033'
BEL=$'\007'

script -q -e -c "$COMMAND" /dev/null 2>&1 \
    | tee >(
        LC_ALL=C sed -u -E \
            -e "s/${ESC}\][^${ESC}${BEL}]*(${ESC}\\\\|${BEL})//g" \
            -e "s/${ESC}\[[^[:alpha:]@]*[[:alpha:]@]//g" \
            -e "s/${ESC}\[[^[:alpha:]@]*@//g" \
            -e "s/${ESC}[=>78]//g" \
            -e "s/${ESC}//g" \
            -e 's/\r//g' \
        | sed -u -E \
            's/[⠋⠙⠹⠸⠼⠴⠦⠧⠇⠏]([[:space:]]+[⠋⠙⠹⠸⠼⠴⠦⠧⠇⠏])*//g' \
        > "$OUTPUT"
    )

EXIT_CODE=${PIPESTATUS[0]}

echo
echo "Ollama loaded models:"

# Print to terminal and append to benchmark output file
{
    echo
    echo "=== Ollama loaded models ==="
    docker exec -T ${DOCKER_CONTAINER_NAME} ollama ps
} | tee -a "$OUTPUT"

echo
echo "Benchmark finished (exit code: $EXIT_CODE)"
echo "Output saved to: $OUTPUT"

docker exec -T ${DOCKER_CONTAINER_NAME} ollama stop "$MODEL"

exit "$EXIT_CODE"
