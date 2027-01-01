# CPU

As of 2027-01-01. **[Confirmed]** proven in code or in the car, **[Likely]** well-founded, **[Open]** still to be checked.

## Hardware

- MediaTek MT2712, six cores. [Confirmed] Reported platform: `mediatek/mt2712_saic_eh32`, Android 9.
- Split into 2 × Cortex-A72 + 4 × Cortex-A35. [Likely] Not looked up; check `/proc/cpuinfo` in the car.

## Values and sources

| Value | Source | Status |
|---|---|---|
| Total usage | `HardwarePropertiesManager.getCpuUsages()`, else `/proc/stat` | implemented in the 360 camera overlay [Confirmed]; which one works in the car: [Open] |
| Usage per core | `getCpuUsages()` returns one entry per core; the 360 camera app only sums them | [Likely] |
| Temperature | thermal HAL, else sysfs (see below) | solved in the car [Confirmed]; which one works: [Open] |
| Load (1 min) | `/proc/loadavg`, first field | implemented in the overlay [Confirmed] |
| Usage of our own app | `Process.getElapsedCpuTime()` | implemented in the overlay [Confirmed] |
| Clock speed | `/sys/devices/system/cpu/cpu*/cpufreq/scaling_cur_freq` | [Open] |
| Usage per process | `/proc/<pid>/stat` | [Open], see below |
| Uptime | `SystemClock.elapsedRealtime()` | public API |

## Calculating usage

All sources return counters since boot. Usage is always the difference between two samples:

```
percent = (Δtotal − Δidle) / Δtotal × 100
```

- `/proc/stat`: sum fields 1 to 8 (up to `steal`). `guest` and `guest_nice` are already part of `user` and `nice`.
- Idle = `idle` + `iowait`.
- Per app: Δ CPU time / (Δ elapsed time × number of cores).
- The first sample gives no value yet. Show "–", not 0 %.
- Keep separate counters for the two sources, otherwise switching between them produces wrong differences.

## Temperature

1. **Thermal HAL:** `getDeviceTemperatures(DEVICE_TEMPERATURE_CPU, TEMPERATURE_CURRENT)`, highest plausible value.
   Android 9 rejects callers without system privileges with a `SecurityException`. Stop asking after that.
2. **sysfs:** `/sys/class/thermal/thermal_zone*/temp`; the sensor name is in `type` next to it.
   - Usually millidegrees. Divide by 1000 if the absolute value is 1000 or more.
   - Valid range is −40 to 125 °C. Discard 0 and placeholders such as −127000.
   - Priority: `cpu` (e.g. `mtktscpu`, `cpu_thermal`), then SoC/AP (e.g. `mtktsAP`, `soc_thermal`), then unknown zones.
   - Ignore: battery, PMIC, charging, Wi-Fi (`wmt`), modem, USB, skin, ambient.
   - If no zone is readable, rescan only every 30 attempts.

`PowerManager.getCurrentThermalStatus()` needs Android 10 or later and does not help in the car.

The source in use is written to the dev log of the 360 camera app: `CPU temperature source: …`.

## Sampling

CPU, RAM and load every second; temperature and PSS only on every fifth sample. Always on a dedicated thread, never on the UI thread.

## Open points

- **Processes:** Android hides other processes in `/proc` (`hidepid`), in some cases even from the system UID. [Likely] Without this access there is no CPU column in the processes tab.
- Clock speed per core, and whether sleeping cores are missing or `null` in `getCpuUsages()`.
