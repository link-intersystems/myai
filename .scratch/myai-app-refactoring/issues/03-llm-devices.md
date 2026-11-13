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

## Comments

- Implemented in `server/app/`: domain `LlmDeviceId` (PCI slot such as `0000:03:00.0`, or `cpu`), `LlmDeviceKind`, `LlmDevice` (id, kind, name, device nodes `/dev/dri/cardN` + `/dev/dri/renderDN`), `DeviceAssignment` / `AssignedDevice` (missing = assigned but not found); `ListLlmDevicesPort` (GPUs by slot, CPU last); adapter `adapter/out/sysfs` scanning `/sys/bus/pci/devices` (display class `0x03…`, GPUs without a render node skipped) and `/proc/cpuinfo`; config `myai.devices.sys-root`, `proc-root`, `integrated-gpus`.
- Integrated vs discrete: sysfs has no reliable flag, so a GPU is integrated if its `vendor:device` is in `myai.devices.integrated-gpus` (default `0x1002:0x13c0`, `0x1002:0x164e`, the ids `server/update-ollama-render-env.sh` uses); everything else counts as discrete.
- Verified only against a fake sysfs tree; the sandbox has no `/sys/bus/pci`. First and second criterion need a check on the myai server. Third criterion ("shows as missing in device assignments") is covered in the domain (`DeviceAssignment`); showing it needs the assignments of issue 04.
- No ROCm/Vulkan device index: plugins derive what they need from the slot order and device nodes (issue 06).
