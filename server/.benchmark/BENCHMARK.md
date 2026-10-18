# Benchmark

## Java Coding & Reasoning Benchmark

The prompt is defined in [BENCHMARK_PROMPT.md](BENCHMARK_PROMPT.md)


# Models and their configurations

| Model | Quantization | TOTAL MEM | VRAM | GPU SHARE | CONTEXT |
| --- | --- | --- | --- | --- | --- |
| deepseek-r1-70b-128k:latest | Q4_K_M | 81.05 GiB | 60.58 GiB | 75% | 131072 |
| deepseek-r1-70b-64k:latest | Q4_K_M | 60.23 GiB | 60.23 GiB | 100% | 65536 |
| gpt-oss:20b | Q4_K_M | 12.67 GiB | 12.67 GiB | 100% | 131072 |
| qwen3.6:27b | Q4_K_M | 23.14 GiB | 23.14 GiB | 100% | 131072 |
| qwen3.6:35b | Q4_K_M | 12.67 GiB | 12.67 GiB | 100% | 131072 |
| qwen3.8:27b | Q4_K_M | 23.26  GiB | 23.26  GiB | 100% | 131072 |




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

total duration:       1m50.620637216s
load duration:        6.252620737s
prompt eval count:    275 token(s)
prompt eval duration: 759.593ms
prompt eval rate:     362.04 tokens/s
eval count:           4914 token(s)
eval duration:        1m43.605094s
eval rate:            47.43 tokens/s

=== Ollama loaded models ===
NAME           ID              SIZE     PROCESSOR    CONTEXT    RUNNER      UNTIL   
qwen3.8:27b    22130167c4c2    24 GB    100% GPU     131072     llamacpp    Forever

| Model | Duration | Prompt Eval Count | Prompt Eval Duration | Prompt Eval Rate | Eval Count | Eval Duration | Eval Rate |
| --- | --- | --- | --- | --- | --- | --- | --- |
| deepseek-r1-70b-128k:latest | 16m53.459340352s | 225 token(s) | 1.015769s | 221.51 tokens/s | 3904 token(s) | 16m45.478418s | 3.88 tokens/s |
| deepseek-r1-70b-64k:latest | 5m16.12550006s | 231 token(s) | 626.079ms | 368.96 tokens/s | 3976 token(s) | 4m57.093466s | 13.38 tokens/s |
| gpt-oss:20b | 45.839396745s | 295 token(s) | 126.94ms | 2323.93 tokens/s | 4673 token(s) | 45.615485s | 102.44 tokens/s |
| qwen3.8:27b | 1m50.620637216s | 275 token(s) | 759.593ms | 362.04 tokens/s | 4914 token(s) | 1m43.605094s | 47.43 tokens/s |




