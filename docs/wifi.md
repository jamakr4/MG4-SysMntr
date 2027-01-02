# Wi-Fi

As of 2027-01-02. **[Confirmed]** proven in code or in the car, **[Likely]** well-founded, **[Open]** still to be checked.

The head unit's own Wi-Fi, independent of the mobile connection of the [T-Box](tbox.md).

## Network interface

| | |
|---|---|
| Interface | `wlan0` [Confirmed] |
| Type in Android | Wi-Fi |
| Address | DHCP |

`ap\d` is the head unit's own hotspot. It is not evaluated.

## Values and sources

| Value | Source | Status |
|---|---|---|
| Received, sent | `/proc/net/dev` for `wlan0`, else the non-public `TrafficStats.getRxBytes(iface)` / `getTxBytes(iface)` | counters readable in the car [Confirmed]; not yet tested with a connection |
| Data used this month | public `NetworkStatsManager.querySummaryForDevice(TYPE_WIFI, …)` | [Likely], not yet checked in the car |
| Used for internet | compare with `ConnectivityManager.getActiveNetwork()` | public API |
| IPv4 address | `LinkProperties.getLinkAddresses()` | public API |
| Connection state | see below | implemented in the launcher [Confirmed] |

## Connection state

Order of checks:

1. `WifiManager.isWifiEnabled` is false: off
2. No active network or no `TRANSPORT_WIFI`: not connected
3. `NET_CAPABILITY_VALIDATED` present: connected, otherwise connected without internet

- This looks at the **active** network only. If the T-Box carries the internet traffic, Wi-Fi counts as not connected here even if it is. Whether that happens in the car: [Open] The Wi-Fi page of SysMntr looks at the Wi-Fi network itself.
- Permissions: `ACCESS_WIFI_STATE`, `ACCESS_NETWORK_STATE`.
- The launcher shows the icon only while connected, because the car is hardly ever on Wi-Fi.
