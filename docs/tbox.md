# T-Box (mobile network)

As of 2027-01-02. **[Confirmed]** proven in code or in the car, **[Likely]** well-founded, **[Open]** still to be checked.

The T-Box holds the eSIM and provides the car's mobile connection. To the head unit it is a separate network next to its own [Wi-Fi](wifi.md).

## Network interface

| | |
|---|---|
| Interface | `tbox0` [Confirmed] |
| Type in Android | **Ethernet**, not cellular [Confirmed] |
| Address | static `192.168.225.47/24`, gateway `192.168.225.1` [Confirmed] |

- Source: the OEM framework overlay for `eh32` sets `config_ethernet_iface_regex` to `tbox\d` and `config_ethernet_interfaces` to `tbox0;12,13,14,15;ip=192.168.225.47/24 …`. The numbers are capabilities: internet, not restricted, trusted, not VPN.
- The interface being up does not prove that there is reception. The OEM navigation service also ignores the Ethernet network (type 9) in its connectivity check and asks the T-Box instead.

## Values and sources

| Value | Source | Status |
|---|---|---|
| Received, sent | `/proc/net/dev` for `tbox0`, else the non-public `TrafficStats.getRxBytes(iface)` / `getTxBytes(iface)` | works in the car [Confirmed] |
| Data used this month | `NetworkStatsManager`, see below | works in the car [Confirmed], same call as [MG4Control](https://github.com/SliDeeN/MG4Control) |
| Used for internet | compare with `ConnectivityManager.getActiveNetwork()` | public API |
| IPv4 address | `LinkProperties.getLinkAddresses()` | public API |
| Network type, reception | SAIC engineering service, see below | implemented in the launcher [Confirmed] |

## Data used this month

Android keeps its own statistics per network type. They survive restarts, unlike the interface counters.

- The public `querySummaryForDevice(networkType, …)` only accepts mobile and Wi-Fi and returns nothing for Ethernet, so for `tbox0` as well.
- The framework on the car also has `querySummaryForDevice(NetworkTemplate, start, end)` and `NetworkTemplate.buildTemplateEthernet()`. Both are non-public, so they are called via reflection.
- Needs `READ_NETWORK_USAGE_HISTORY`, which is granted to platform-signed apps.
- MG4Control uses the same call. Its measurements in a car: traffic goes through Ethernet, the mobile counters of `TrafficStats` stay at 0 while the total rises, and `/sys/class/net` is blocked by SELinux. So do not use `/sys/class/net/*/statistics` for the throughput.
- It covers everything the head unit transfers over Ethernet. What the T-Box sends on its own, such as telematics, is **not** included.
- The OEM settings show a data plan (`totalTraffic`, `usedTraffic`, `remainingTraffic`). These values come from the MG server via the user's account and are deliberately not used.

## Network type and reception

The SIM is in the T-Box, so Android's `TelephonyManager` most likely does not know it. [Likely] The launcher therefore reads the SAIC service, every 3 s:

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
