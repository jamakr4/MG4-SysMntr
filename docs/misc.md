# Miscellaneous

Status bar (outside temperature, time, Bluetooth, USB) and general findings. The networks have their own pages: [tbox.md](tbox.md) and [wifi.md](wifi.md).
Applies to SWI68 (`EH32_EU_P`).

As of 2027-01-02. **[Confirmed]** proven in code or in the car, **[Likely]** well-founded, **[Open]** still to be checked.

| Value | Source | Interval in the launcher |
|---|---|---|
| Outside temperature | SAIC vehicle service, climate | 2 s |
| Time | Android, `LocalTime.now()` | 10 s |
| Bluetooth | Android | 3 s |
| Wi-Fi | Android, see [wifi.md](wifi.md) | 3 s |
| Mobile network (2G/3G/4G, reception) | SAIC engineering service, see [tbox.md](tbox.md) | 3 s |
| USB ports | SAIC media service | 3 s |

Basic rule: **unknown is not "off".** Show unreadable values as "–" or not at all, never as off or no reception.

## Outside temperature

Comes from the vehicle hub, not from Android:

| | |
|---|---|
| Package | `com.saicmotor.service.vehicle` |
| Service and action | `com.saicmotor.service.vehicle.VehicleService` |
| Hub | `com.saicmotor.sdk.vehiclesettings.IHubService`, `getService(name)` = transaction `1` |
| Sub-service | `"aircondition"`, `com.saicmotor.sdk.vehiclesettings.IAirConditionService` |
| Outside temperature | transaction `88`, `float`, in °C |

- `−10000` = no value, `≤ −39.5` = firmware placeholder. Treat both as unknown.
- Show at most one decimal place. Snap values close to 0 to 0, otherwise "−0 °C" appears.

## Time

- `LocalTime.now()`, truncated to minutes, format `HH:mm`. The system knows the time and time zone, no SAIC service is needed.
- Setting it (automatic time, time zone, daylight saving time, 12/24 h) goes through `IGeneralService` in `com.saicmotor.service.systemsettings`. Not needed for SysMntr and not yet tried in the car.

## Bluetooth

- `BluetoothManager.adapter`: `null` = unknown, `!isEnabled` = off.
- Connected if `getProfileConnectionState` returns `STATE_CONNECTED` for `HEADSET` **or** `A2DP`.
- Permission: `BLUETOOTH`.

## USB ports

- Package `com.saicmotor.service.media`, service `com.saicmotor.service.media.MediaService`, action `com.saicmotor.service.media.MUSIC_PLAYER_ACTION`
- `com.saicmotor.sdk.media.IMusicPlayerBinderInterface`, device list = transaction `3`
- A port name ending in `1` is port 1, any other is port 2.

## Talking to SAIC services

- Hand-written binder call: write the interface token and arguments, then call `readException()` and read the result. Check the descriptor first.
- Only **one** connection to the vehicle service per app, on a dedicated thread.
- If a service dies three times within 60 s, each time shortly after connecting (about 6 s), stop reconnecting. Otherwise we take the car's own service down with us.
- Keep connections only while the app is visible.
- These services do not exist in the emulator; the values stay unknown there.

## System and privileges

- Android Automotive 9 (API 28), SWI68, platform `EH32_EU_P`. No Google built-in.
- The release build runs as `android.uid.system` with the platform signature, the debug build with its own UID. Some system values are therefore missing in the debug build.
- The system UID does not mean full access: SELinux can still block `/proc` and `/sys` files.
- ADB is locked in the test car. Install from a FAT32 stick; diagnostics need a screen inside the app.
- Full screen: the SAIC bar at the side is the system's navigation bar. OEM components bring it and the status bar back, sometimes without a focus change, so hiding them once is not enough. `Fullscreen.kt` hides them again on focus, visibility and inset changes and retries every 500 ms until they are gone. A dialog or `PopupWindow` is a window of its own and brings the bars back, so menus have to be views inside the activity.
- The home button sits right below the display, so the app does not need its own.

## Speed

In case features should be locked while driving: system property `arcsoft.avm.mCurCarSpeed` (km/h), readable via reflection on `android.os.SystemProperties`. If the value is missing, for example because the OEM 360 app is not running, it is **unknown**, not 0 km/h.
