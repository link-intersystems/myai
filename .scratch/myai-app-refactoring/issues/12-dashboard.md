# 12 Dashboard

Status: needs-triage
Blocked by: 05

Spec: [../spec.md](../spec.md)

## What

Dashboard: all LLM services with state and plugin status cards, all LLM devices with load, VRAM, temperature, power and 5-minute history.

## Acceptance criteria

- [x] Dashboard shows running and stopped services and all devices, refreshing without overlapping requests.

## Comments

- Implemented: domain `DeviceMetrics`, `DeviceHistories` (5 minutes), `MetricSample`; `DeviceMetricsPort` with `SysfsDeviceMetricsPortImplementor`; `SampleDeviceMetricsPort` driven by `adapter/in/scheduler` (`DeviceSampler`, every 5 s); `ViewDashboardPort`; page `/` with fragment `/dashboard/cards` (replaces the empty shell).
- Plugin panels on the dashboard post their actions relative to `/services/`; the page sets `<base href="/services/">` so they work there too (all core links are absolute).
- Verified against fake sysfs/proc trees only; real numbers need a look on the myai server. CPU load is the 1-minute load average per core, not an instantaneous utilisation.
