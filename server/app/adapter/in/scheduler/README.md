# myai-adapter-in-scheduler

Time-driven input adapter: `DeviceSampler` calls `SampleDeviceMetricsPort` every 5 seconds (in boot) on a virtual thread, so the dashboard has 5 minutes of load and temperature history; a failed sample is logged and the next one still runs.

`ImageUpdateScheduler` calls `ImageUpdateCheckPort.checkDue()` every minute (in boot; first after one minute), which checks the services whose update check is due; a failed run is logged and the next one still runs. JDK only.
