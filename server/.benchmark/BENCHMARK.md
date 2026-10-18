# Benchmark

## Java Coding & Reasoning Benchmark

The prompt is defined in [BENCHMARK_PROMPT.md](BENCHMARK_PROMPT.md)

# Models and their configurations

| Model                       | Quantization | TOTAL MEM  | VRAM       | GPU SHARE | CONTEXT |
|-----------------------------|--------------|------------|------------|-----------|---------|
| deepseek-r1-70b-128k:latest | Q4_K_M       | 81.05 GiB  | 60.58 GiB  | 75%       | 131072  |
| deepseek-r1-70b-64k:latest  | Q4_K_M       | 60.23 GiB  | 60.23 GiB  | 100%      | 65536   |
| devstral:24b                | Q4_K_M       | 36.18 GiB  | 36.18 GiB  | 100%      | 131072  |
| gpt-oss:20b                 | Q4_K_M       | 12.67 GiB  | 12.67 GiB  | 100%      | 131072  |
| qwen3.6:27b                 | Q4_K_M       | 23.14 GiB  | 23.14 GiB  | 100%      | 131072  |
| qwen3.6:35b                 | Q4_K_M       | 20.86 GiB  | 20.86 GiB  | 100%      | 131072  |
| qwen3.8:27b                 | Q4_K_M       | 23.26  GiB | 23.26  GiB | 100%      | 131072  |
| qwen3-coder-next:latest     | Q4_K_M       | 52.41 GiB  | 52.41 GiB  | 100%      | 131072  |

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

| Model                       | Duration         | Prompt Eval Count | Prompt Eval Duration | Prompt Eval Rate | Eval Count    | Eval Duration | Eval Rate       |
|-----------------------------|------------------|-------------------|----------------------|------------------|---------------|---------------|-----------------|
| deepseek-r1-70b-128k:latest | 16m53.459340352s | 225 token(s)      | 1.015769s            | 221.51 tokens/s  | 3904 token(s) | 16m45.478418s | 3.88 tokens/s   |
| deepseek-r1-70b-64k:latest  | 7m22.792052094s  | 231 token(s)      | 611.303ms            | 377.88 tokens/s  | 5742 token(s) | 7m10.271581s  | 13.35 tokens/s  |
| devstral:24b                | 40.58786864s     | 1476 token(s)     | 984.21ms             | 1499.68 tokens/s | 1298 token(s) | 34.574323s    | 37.54 tokens/s  |
| gpt-oss:20b                 | 33.763413135s    | 303 token(s)      | 186.566ms            | 1624.09 tokens/s | 2971 token(s) | 28.382178s    | 104.68 tokens/s |
| qwen3.6:27b                 | 2m16.281832482s  | 275 token(s)      | 567.063ms            | 484.95 tokens/s  | 6233 token(s) | 2m9.950988s   | 47.96 tokens/s  |
| qwen3.6:35b                 | 48.436140827s    | 275 token(s)      | 193.757ms            | 1419.30 tokens/s | 5185 token(s) | 41.366607s    | 125.34 tokens/s |
| qwen3.8:27b                 | 1m50.620637216s  | 275 token(s)      | 759.593ms            | 362.04 tokens/s  | 4914 token(s) | 1m43.605094s  | 47.43 tokens/s  |
| qwen3-coder-next:latest     | 58.814031529s    | 239 token(s)      | 209.088ms            | 1143.06 tokens/s | 2524 token(s) | 36.561274s    | 69.03 tokens/s  |