# GPU

As of 2027-01-02. **[Confirmed]** proven in code or in the car, **[Likely]** well-founded, **[Open]** still to be checked.

## Hardware

- ARM Mali-T880 MP4, part of the MT2712. [Confirmed] by MediaTek
- Display: 1920 × 720, density 1 (1 dp = 1 px). [Confirmed]

## Values and sources

| Value | Source | Status |
|---|---|---|
| Temperature | `getDeviceTemperatures(DEVICE_TEMPERATURE_GPU, …)`, else a thermal zone with `gpu` in its name | [Open] |
| Usage | no public API, driver files only. Candidates: `/proc/mali/utilization`, `/sys/class/devfreq/*`, `/sys/kernel/debug/mali*` | none found in the first test in the car; contents of the candidates: [Open] |
| Clock speed | `/sys/class/devfreq/*/cur_freq` | [Open] |
| Frame times of our own app | `Window.addOnFrameMetricsAvailableListener` | implemented in the launcher [Confirmed] |

`FrameMetrics` covers our own window only. "Frame rate" and "stutters" from the design can therefore **not** be measured system-wide. The GPU tile appears as soon as usage, clock speed or temperature is readable. Without usage, its graph shows the temperature.

## Practical experience

- 144 × 56 vertices (about 16,000 triangles) run smoothly in the 360 camera app. [Confirmed]
- The launcher counts a frame above 33 ms as slow and logs this every 10 seconds.
- The launcher still stutters noticeably in the car. Keep the graphs in SysMntr simple: redraw once per second, no continuous animation, render only when values change.
