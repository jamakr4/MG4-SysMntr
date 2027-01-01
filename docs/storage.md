# Storage

As of 2027-01-01. **[Confirmed]** proven in code or in the car, **[Likely]** well-founded, **[Open]** still to be checked.

## Internal storage

Type and size are [Open]. "eMMC, 32 GB" in the design is a placeholder.

| Value | Source | Status |
|---|---|---|
| Used, free | `StatFs("/data")`: `getTotalBytes()`, `getAvailableBytes()` | public API, used for USB in the 360 camera app |
| Read, write | `/proc/diskstats`, difference in sectors × 512 bytes | [Open] |
| Active time | `/proc/diskstats`, field "ms spent doing I/O" / elapsed time | [Open] |
| Type | device name: `mmcblk*` = eMMC, `sd*` = UFS or USB | [Open] |
| Throughput per process | `/proc/<pid>/io` | [Open], same obstacle as for the CPU |

`StatFs` reports the size of the partition, not of the chip.

## USB stick

Measured in an MG4 from an app running with the system UID, 32 GB stick [Confirmed]:

| Path | Read | Write |
|---|---|---|
| `/storage/<ID>` | yes | **no** |
| `/mnt/media_rw/<ID>` | yes | yes |
| `/storage/<ID>/Android/data/<package>/files` | yes | yes, deleted on uninstall |

- `StorageManager` often does not report USB sticks on this head unit. The 360 camera app then scans `/storage` directly.
- `/mnt/media_rw` is only reachable with the system UID, so not in the debug build.
- If `StatFs` cannot be read, the value is unknown, not "0 bytes free".

The media service reports whether a USB device is plugged in, see [misc.md](misc.md#usb-ports).
