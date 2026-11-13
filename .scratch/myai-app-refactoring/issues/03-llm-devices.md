# 03 Llm devices

Status: needs-triage
Blocked by: 01

Spec: [../spec.md](../spec.md)

## What

Discover LLM devices on the myai server: discrete and integrated GPUs, identified by PCI slot, with their device nodes; the CPU. Devices in a device assignment that are no longer found are missing devices.

## Acceptance criteria

- [ ] Both R9700s and the integrated GPU are found, each with slot, kind and render node.
- [ ] The same card keeps its identity across reboots in the same slot.
- [ ] A removed card shows as missing in device assignments that use it.
