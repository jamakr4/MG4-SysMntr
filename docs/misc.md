# Miscellaneous

Status bar (outside temperature, time, Bluetooth, Wi-Fi, mobile network, USB) and general findings.
Applies to SWI68 (`EH32_EU_P`).

As of 2027-01-01. **[Confirmed]** proven in code or in the car, **[Likely]** well-founded, **[Open]** still to be checked.

| Value | Source | Interval in the launcher |
|---|---|---|
| Outside temperature | SAIC vehicle service, climate | 2 s |
| Time | Android, `LocalTime.now()` | 10 s |
| Bluetooth | Android | 3 s |
| Wi-Fi | Android | 3 s |
| Mobile network (2G/3G/4G, reception) | SAIC engineering service (T-Box) | 3 s |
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

## Wi-Fi

Order of checks:

1. `WifiManager.isWifiEnabled` is false: off
2. No active network or no `TRANSPORT_WIFI`: not connected
3. `NET_CAPABILITY_VALIDATED` present: connected, otherwise connected without internet

- Permissions: `ACCESS_WIFI_STATE`, `ACCESS_NETWORK_STATE`.
- The launcher shows the icon only while connected, because the car is hardly ever on Wi-Fi.
- Throughput for the design: `TrafficStats` adds up all networks, `/proc/net/dev` is per interface. Interface name and readability: [Open]

## Mobile network (GSM, 3G, 4G)

The SIM is in the T-Box. The launcher therefore reads the SAIC service instead of Android's `TelephonyManager`:

| | |
|---|---|
| Package | `com.saicmotor.service.engmode` |
| Action | `com.saicmotor.service.engmode.EngineeringModeService` |
| Entry point | `com.saicmotor.sdk.engmode.IEngineeringMode`, `getService("system_hardware")` = transaction `1` |
| Hardware | `com.saicmotor.sdk.engmode.ISystemHardwareManager`, `getMobileNetworkInfoBean` = transaction `3` |

The reply starts with an `int`: `0` = no data, so unknown. Then, in this order:

| # | Field | Type |
|---|---|---|
| 1 | Operator | String |
| 2 | Standard | int |
| 3 | Signal strength | String |
| 4 | Area code | int |
| 5 | IMSI | String |
| 6 | Roaming | int |
| 7 | T-Box | int |

- **Standard:** `1`, `3` = 2G · `2`, `4`, `5` = 3G · `6` = 4G · anything else = no network
- **Bars:** from `0` = 0, from `3` = 1, from `5` = 2, from `8` = 3, from `12` = 4
- **No network:** T-Box `≤ 0`, or strength is missing, not a number or `99`
- **IMSI:** uniquely identifies the SIM. Only read past it; never display, store or log it.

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
- The home button sits right below the display, so the app does not need its own.

## Speed

In case features should be locked while driving: system property `arcsoft.avm.mCurCarSpeed` (km/h), readable via reflection on `android.os.SystemProperties`. If the value is missing, for example because the OEM 360 app is not running, it is **unknown**, not 0 km/h.
