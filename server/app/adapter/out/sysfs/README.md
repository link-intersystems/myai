# myai-adapter-out-sysfs

Finds the LLM devices of the myai server for `LlmDeviceDiscoveryPort`: GPUs from `<sys-root>/bus/pci/devices` (PCI display class `0x03…` with a DRM render node, identified by PCI slot, integrated if their `vendor:device` is listed in `myai.devices.integrated-gpus`), and the CPU from `<proc-root>/cpuinfo`. JDK only.
