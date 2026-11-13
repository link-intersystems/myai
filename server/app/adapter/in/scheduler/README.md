# myai-adapter-in-scheduler

Time-driven input adapter: `DeviceSampler` calls `SampleDeviceMetricsPort` every 5 seconds (in boot) on a virtual thread, so the dashboard has 5 minutes of load and temperature history; a failed sample is logged and the next one still runs. JDK only.
