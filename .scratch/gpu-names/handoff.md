# Handoff: real GPU names on the dashboard

Status: ready-for-human

## Goal

The LLM device cards on the dashboard show each GPU's real product name (e.g. `AMD Radeon AI PRO R9700`) instead of `GPU 0x1002:0x7551`. If no name can be found, the card keeps the PCI-id name and shows an info icon; clicking it opens a dialog that tells the user which packages to install on the myai server and how.

## Decisions

- **Name lookup chain**, first match wins:
  1. sysfs `product_name` (only set on cards with a FRU EEPROM, so mostly missing on consumer cards),
  2. libdrm `amdgpu.ids`, AMD only, matched by `device` + `revision` → marketing name (`AMD Radeon AI PRO R9700`),
  3. `pci.ids`, matched by `vendor` + `device`, using the bracketed part of the device name (`Navi 48 [Radeon AI PRO R9700]` → `Radeon AI PRO R9700`, the whole name if it has no brackets),
  4. fallback `GPU <vendor>:<device>`, marked as **not identified**.
- **Host databases only, nothing bundled.** The app reads the host's files, so names stay current with Ubuntu updates. A missing database means no name plus the info icon, which is the intended behavior and not an error.
- **No caching** (coding conventions). The files are read on every discovery, streamed line by line with an early exit, so packages installed later show up at the next dashboard refresh without a restart.
- The CPU name (`/proc/cpuinfo`) is always counted as identified.

## Changes

### Domain
- `LlmDevice` has a new component `boolean nameIdentified`. A secondary constructor without it defaults to `true`, so existing callers and tests stay as they are.

### sysfs adapter (`server/app/adapter/out/sysfs`)
- `GpuNameSource` (interface `nameOf(PciDevice)`), implemented by `ProductNameFile`, `AmdgpuIds` and `PciIds`; `GpuNameSources` is the first-match composite.
- `PciDevice`: a PCI device directory plus sysfs attribute access (`attribute`, `hexAttribute` without the `0x` prefix).
- `GpuNameDatabases(Path amdgpuIds, Path pciIds)`: a public config record that builds the chain.
- `SysfsFiles.search(Path, Function<Stream<String>, Optional<String>>)`: streams a file's lines and returns empty if the file is missing or unreadable.
- `PciGpus` takes a `GpuNameSource` and sets `nameIdentified`; `SysfsLlmDeviceDiscoveryPortImplementor` takes a `GpuNameDatabases`.

### Configuration (`boot`)
- `myai.devices.amdgpu-ids` (default `/usr/share/libdrm/amdgpu.ids`, package `libdrm-common`)
- `myai.devices.pci-ids` (default `/usr/share/misc/pci.ids`, package `pci.ids`)
- Wired in `DeviceProperties` / `DeviceConfiguration`. In `server/compose.yaml` the host's `/usr/share` is mounted read-only at `/host/usr/share` and both properties point there.

### Web UI (`adapter/in/web`)
- `DeviceCardView` has a new `nameIdentified` field.
- `dashboard.html`: the card heading is the name, plus a round "i" button (`data-dialog="gpu-name-help"`) when the name is not identified. The `<dialog id="gpu-name-help">` sits outside the `#dashboard` area that refreshes every 5 s, so it stays open across refreshes. It explains the cause and shows
  `sudo apt-get update && sudo apt-get install pci.ids libdrm-common`, and `sudo update-pciids` for GPUs newer than the installed database.
- Click delegation on `#dashboard` opens the dialog (`showModal()`); styles for `.info` and `dialog` in `myai.css` use the theme variables.

### Tests
- `SysfsLlmDeviceDiscoveryPortImplementorIntegrationTest`: product name vs unidentified fallback; `amdgpu.ids` by device + revision; `pci.ids` marketing name, skipping other vendors and subsystem lines; a GPU missing from `pci.ids` is unidentified.
- `DashboardSemiIntegrationTest`: no info icon for a named GPU; icon, dialog and install command for an unnamed one. `RunningMyai` points both databases into the test's temp dir.
- `./gradlew build` passes.

### Docs
- `server/app/README.md` (properties), `adapter/out/sysfs/README.md` (lookup chain), `server/ansible/README.md`. The Ansible `common` role installs `libdrm-common` and `pci.ids`.

## Related change: `server/myai` script

`server/myai` now uses the `compose.yaml` of the current directory or its nearest parent, instead of the one next to the script. So the `~/bin/myai` link drives whichever checkout you are in.

## Open points

- Not yet verified on the real server: which databases exist there and what name the R9700 gets (an `amdgpu.ids` entry or the `pci.ids` fallback).
- The bracket heuristic for `pci.ids` can give list-like names (e.g. `Radeon RX 7900 XT/7900 XTX/7900 GRE/7900M`).
- The services page device choices (`DeviceChoice`) show the same name but no info icon.
- Nothing is committed yet.
