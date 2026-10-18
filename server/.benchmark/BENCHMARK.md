# Benchmark prompt

## Java Coding & Reasoning Benchmark

The prompt is defined in [BENCHMARK_PROMPT.md](BENCHMARK_PROMPT.md)

# Models and their configurations

| Model | Quantization | TOTAL MEM | VRAM | GPU SHARE | CONTEXT |
| --- | --- | --- | --- | --- | --- |
| deepseek-r1-70b-128k:latest | Q4_K_M | 81.05 GiB | 60.58 GiB | 75% | 131072 |
| deepseek-r1-70b-64k:latest | Q4_K_M | 60.23 GiB | 60.23 GiB | 100% | 65536 |


## Benchmark Results: ollama run <MODEL> --think=medium

# deepseek-r1-70b-128k:latest

total duration:       16m53.459340352s
load duration:        6.952571155s
prompt eval count:    225 token(s)
prompt eval duration: 1.015769s
prompt eval rate:     221.51 tokens/s
eval count:           3904 token(s)
eval duration:        16m45.478418s
eval rate:            3.88 tokens/s

| Model | Duration | Prompt Eval Count | Prompt Eval Duration | Prompt Eval Rate | Eval Count | Eval Duration | Eval Rate |
| --- | --- | --- | --- | --- | --- | --- | --- |
| deepseek-r1-70b-128k:latest | 16m53.459340352s | 225 token(s) | 1.015769s | 221.51 tokens/s | 3904 token(s) | 16m45.478418s | 3.88 tokens/s |
| deepseek-r1-70b-64k:latest | 4m42.444614821s | 225 token(s) | 589.358ms | 381.77 tokens/s | 3775 token(s) | 4m41.811703s | 13.40 tokens/s |
| gpt-oss:20b | 45.839396745s | 295 token(s) | 126.94ms | 2323.93 tokens/s | 4673 token(s) | 45.615485s | 102.44 tokens/s |




