# Benchmark

## Java Coding & Reasoning Benchmark

The prompt is defined in [BENCHMARK_PROMPT.md](BENCHMARK_PROMPT.md)

# Models and their configurations

| Model                       | Quantization | TOTAL MEM (GiB) | VRAM (GiB) | GPU SHARE (%) | CONTEXT |
|-----------------------------|--------------|----------------:|-----------:|--------------:|--------:|
| deepseek-r1-70b-128k:latest | Q4_K_M       |           81.05 |      60.58 |            75 |  131072 |
| deepseek-r1-70b-64k:latest  | Q4_K_M       |           60.23 |      60.23 |           100 |   65536 |
| devstral:24b                | Q4_K_M       |           36.18 |      36.18 |           100 |  131072 |
| gpt-oss:20b                 | Q4_K_M       |           12.67 |      12.67 |           100 |  131072 |
| qwen3.6:27b                 | Q4_K_M       |           23.14 |      23.14 |           100 |  131072 |
| qwen3.6:35b                 | Q4_K_M       |           20.86 |      20.86 |           100 |  131072 |
| qwen3.8:27b                 | Q4_K_M       |           23.26 |      23.26 |           100 |  131072 |
| qwen3-coder-next:latest     | Q4_K_M       |           52.41 |      52.41 |           100 |  131072 |

# Execution

The benchmark is executed using

```bash
./benchmark.sh <MODEL>
```

which is equivalent to

```bash
server/run.sh <MODEL> --think=medium
```

## Benchmark Results: ./benchmark.sh <MODEL>

The benchmark results are consolidated with the model comparison table in
[myai_ollama_models.md](../myai_ollama_models.md), which also carries the
Thinking and context information per model.

The local benchmark tags map to the consolidated table as follows:

| Model | Thinking | GPUs | Benchmark context | Duration (HH:mm:ss,sss) | Prompt eval (tokens) | Prompt eval duration (ms) | Prompt eval rate (tokens/s) | Eval (tokens) | Eval duration (HH:mm:ss,sss) | Eval rate (tokens/s) |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| [`qwen3.6:35b`](https://ollama.com/library/qwen3.6:35b) | Yes | 1 | 128K | 00:00:48,436 | 275 | 193.757 | 1419.30 | 5185 | 00:00:41,367 | 125.34 |
| [`qwen3.6:27b`](https://ollama.com/library/qwen3.6:27b) | Yes | 1 | 128K | 00:02:16,282 | 275 | 567.063 | 484.95 | 6233 | 00:02:09,951 | 47.96 |
| [`qwen3.8:27b`](https://ollama.com/library/qwen3.8:27b) | Yes | 1 | 128K | 00:01:50,621 | 275 | 759.593 | 362.04 | 4914 | 00:01:43,605 | 47.43 |
| [`qwen3-coder-next`](https://ollama.com/library/qwen3-coder-next) | No | 2 | 128K | 00:00:58,814 | 239 | 209.088 | 1143.06 | 2524 | 00:00:36,561 | 69.03 |
| [`deepseek-r1:70b`](https://ollama.com/library/deepseek-r1:70b) | Yes | 2 | 128K | 00:16:53,459 | 225 | 1015.769 | 221.51 | 3904 | 00:16:45,478 | 3.88 |
| [`deepseek-r1:70b`](https://ollama.com/library/deepseek-r1:70b) | Yes | 2 | 64K | 00:07:22,792 | 231 | 611.303 | 377.88 | 5742 | 00:07:10,271 | 13.35 |
| [`gpt-oss:20b`](https://ollama.com/library/gpt-oss:20b) | Yes | 1 | 128K | 00:00:33,763 | 303 | 186.566 | 1624.09 | 2971 | 00:00:28,382 | 104.68 |
| [`gpt-oss:120b`](https://ollama.com/library/gpt-oss:120b) | Yes | 2 + CPU | — | — | — | — | — | — | — | — |
| [`qwen3-coder:30b`](https://ollama.com/library/qwen3-coder:30b) | No | 1 | — | — | — | — | — | — | — | — |
| [`devstral:24b`](https://ollama.com/library/devstral:24b) | No | 1 | 128K | 00:00:40,588 | 1476 | 984.210 | 1499.68 | 1298 | 00:00:34,574 | 37.54 |
| [`qwen2.5-coder:32b`](https://ollama.com/library/qwen2.5-coder:32b) | No | 1 | — | — | — | — | — | — | — | — |
| [`codestral:22b`](https://ollama.com/library/codestral:22b) | No | 1 | — | — | — | — | — | — | — | — |

