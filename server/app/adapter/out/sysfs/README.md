# myai-adapter-out-sysfs

Finds the LLM devices of the myai server for `LlmDeviceDiscoveryPort`: GPUs from `<sys-root>/bus/pci/devices` (PCI display class `0x03…` with a DRM render node, identified by PCI slot, integrated if their `vendor:device` is listed in `myai.devices.integrated-gpus`), and the CPU from `<proc-root>/cpuinfo`. JDK only.

`SysfsDeviceMetricsPortImplementor` reads the current metrics for `DeviceMetricsPort`: per GPU `gpu_busy_percent`, `mem_info_vram_used` / `_total`, and from its hwmon the edge temperature (`temp1_input`) and power (`power1_average`, else `power1_input`); for the CPU the load (1-minute load average per core from `/proc/loadavg`), RAM (`/proc/meminfo`, used = total − available) and the `k10temp` / `coretemp` temperature. What the kernel does not report is left out.
