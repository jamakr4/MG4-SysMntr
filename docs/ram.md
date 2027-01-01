# RAM

As of 2027-01-01. **[Confirmed]** proven in code or in the car, **[Likely]** well-founded, **[Open]** still to be checked.

## Hardware

- 4 GB installed. [Confirmed] `totalMem` is lower because the kernel and hardware reserve a part. The exact value is [Open]; the 3.7 GB in the design are a placeholder.

## Values and sources

| Value | Source | Status |
|---|---|---|
| Total, available | `ActivityManager.getMemoryInfo()`: `totalMem`, `availMem` | implemented in the 360 camera overlay [Confirmed] |
| Used | `totalMem − availMem` | implemented in the overlay [Confirmed] |
| Memory pressure | `MemoryInfo.lowMemory` and `threshold` | public API, not used yet |
| Our own app (PSS) | `Debug.getPss()`, in kB | implemented in the overlay [Confirmed] |
| Cache, zRAM | `/proc/meminfo`: `Cached`, `SwapTotal`, `SwapFree` | [Likely] |
| Other apps (PSS) | `getRunningAppProcesses()` + `getProcessMemoryInfo(pids)` | [Likely], needs `REAL_GET_TASKS` and system privileges |

## Notes

- `availMem` includes cache that Android frees on demand. "Used" is therefore not `MemTotal − MemFree`.
- Reading PSS is expensive. The 360 camera app does it only every 5 seconds; for other apps, query the visible rows only.
- Discard the values if `availMem` is greater than `totalMem`, and show "–".

## Open points

- Actual `totalMem` in the car.
- Whether zRAM is active.
