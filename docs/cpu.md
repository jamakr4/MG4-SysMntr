# CPU

As of 2027-01-02. **[Confirmed]** proven in code or in the car, **[Likely]** well-founded, **[Open]** still to be checked.

## Hardware

- MediaTek MT2712, six cores. [Confirmed] Reported platform: `mediatek/mt2712_saic_eh32`, Android 9.
- Split into 2 × Cortex-A72 + 4 × Cortex-A35. [Confirmed] by MediaTek

## Values and sources

| Value | Source | Status |
|---|---|---|
| Total usage | `HardwarePropertiesManager.getCpuUsages()`, else `/proc/stat` | works in the car [Confirmed]; which of the two: [Open] |
| Usage per core | `getCpuUsages()` returns one entry per core | works in the car for all six cores [Confirmed] |
| Temperature | thermal HAL, else sysfs (see below) | works in the car, matches the 360 camera overlay [Confirmed]; which of the two: [Open] |
| Load (1 min) | `/proc/loadavg`, first field | **not readable** in the car [Confirmed] |
| Usage of our own app | `Process.getElapsedCpuTime()` | implemented in the overlay [Confirmed] |
| Clock speed | `/sys/devices/system/cpu/cpu*/cpufreq/scaling_cur_freq` | readable in the car [Confirmed]; the highest core always showed 1.60 GHz in the first test |
| Usage per process | `/proc/<pid>/stat` | **not readable** in the car [Confirmed], see below |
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

- **Processes:** Android hides other processes in `/proc`, even from the system UID. [Confirmed] in the car, the CPU column stays empty. Possible replacement: the output of the system service `cpuinfo` (`dumpsys cpuinfo`), which also contains the load. [Open]
- Clock speed per core, and whether sleeping cores are missing or `null` in `getCpuUsages()`.
