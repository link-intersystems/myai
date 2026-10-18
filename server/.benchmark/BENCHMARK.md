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

| Model                       | Duration (HH:mm:ss,sss) | Prompt Eval Count (tokens) | Prompt Eval Duration (ms) | Prompt Eval Rate (tokens/s) | Eval Count (tokens) | Eval Duration (HH:mm:ss,sss) | Eval Rate (tokens/s) |
|-----------------------------|------------------------|----------------------------|---------------------------|-----------------------------|---------------------|-------------------------------|----------------------|
| deepseek-r1-70b-128k:latest | 00:16:53,459 | 225 | 1015.769 | 221.51 | 3904 | 00:16:45,478 | 3.88 |
| deepseek-r1-70b-64k:latest | 00:07:22,792 | 231 | 611.303 | 377.88 | 5742 | 00:07:10,271 | 13.35 |
| devstral:24b | 00:00:40,588 | 1476 | 984.21 | 1499.68 | 1298 | 00:00:34,574 | 37.54 |
| gpt-oss:20b | 00:00:33,763 | 303 | 186.566 | 1624.09 | 2971 | 00:00:28,382 | 104.68 |
| qwen3.6:27b | 00:02:16,282 | 275 | 567.063 | 484.95 | 6233 | 00:02:09,951 | 47.96 |
| qwen3.6:35b | 00:00:48,436 | 275 | 193.757 | 1419.30 | 5185 | 00:00:41,367 | 125.34 |
| qwen3.8:27b | 00:01:50,621 | 275 | 759.593 | 362.04 | 4914 | 00:01:43,605 | 47.43 |
| qwen3-coder-next:latest | 00:00:58,814 | 239 | 209.088 | 1143.06 | 2524 | 00:00:36,561 | 69.03 |