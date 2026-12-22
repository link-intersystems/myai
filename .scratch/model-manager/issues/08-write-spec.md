# Write the model manager spec

Type: task
Status: resolved
Blocked by: 04, 05, 06, 07, 09
Parent: [Model manager](../map.md)

## Question

Write `.scratch/model-manager/spec.md` from the resolved tickets, ready to split into implementation tickets.

## Answer

Written: [spec.md](../spec.md). It covers behaviour, the design (plugin API 1.16 `ModelManagement`, core queue and execution, Ollama and Strata), five implementation slices, and two assumptions to check during implementation: `ollama pull` progress without a TTY, and Strata's `setup.py --no-start` in a task container and removal while serving.
