<img src="images/app-icon.svg" alt="MG4-SysMntr app icon" width="140" align="left" hspace="20" vspace="6">

**MG4-SysMntr: a task manager for the MG4 EV infotainment.**

See what the head unit is doing: CPU, memory, storage, mobile network and Wi-Fi with live graphs, plus a list of running processes. The layout follows the Windows 10 Task Manager, the look follows [ABettrLnchr](https://github.com/jamakr4/MG4-ABttrLnchr), and everything is sized for the car's wide display.

<br clear="left">

<p align="center">
  <a href="https://github.com/jamakr4/MG4-SysMntr/releases"><img alt="Current release" src="https://img.shields.io/github/v/release/jamakr4/MG4-SysMntr?include_prereleases&sort=date&label=release&color=1f6feb"></a>
  <img alt="Platform" src="https://img.shields.io/badge/platform-MG4%20AAOS%209-0a7f5a">
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/badge/license-GPL--3.0-bd2c00"></a>
  <img alt="Languages" src="https://img.shields.io/badge/languages-EN%20%7C%20DE-4c566a">
  <img alt="Stars" src="https://img.shields.io/github/stars/jamakr4/MG4-SysMntr">
</p>

<p align="center">
  <a href="https://github.com/jamakr4/MG4-SysMntr/releases"><img alt="Download latest APK" src="https://img.shields.io/badge/Download%20Latest%20APK-1F6FEB?style=for-the-badge&logo=android&logoColor=white&logoWidth=24"></a>
</p>

<p align="center">
  <a href="docs"><strong>Technical Notes</strong></a>
</p>

<p align="center">
  <img src="images/performance.gif" alt="CPU usage over the last 60 seconds" width="100%">
</p>

> [!NOTE]
> Early version. Which values are readable on the car is still being checked; anything unreadable is shown as "–".

## Features

- **Performance:** CPU (total and per core), memory, storage, mobile network (T-Box) and Wi-Fi with a 60-second history and the data used this month; GPU if the driver reveals its usage
- **Processes:** sortable list with CPU and memory usage (read only)
- **Status bar:** outside temperature, time, Bluetooth, Wi-Fi and mobile network
- **Diagnostics:** long-press the clock to see which data sources are readable
- Day and night mode, English and German
- Measures only while the app is open

## Screens

**Performance:** every resource has its own history and details

![Switching between CPU, cores, memory, storage, mobile network, Wi-Fi and GPU](images/resources.gif)

**Processes:** what is running and what it uses

![Process list sorted by CPU usage](images/processes.gif)

<sub>All images are design mockups with example values; the animations are sped up.</sub>

## Compatibility

Built for the MG4 with **SWI68** software (Android Automotive 9, 1920 × 720). Other versions are untested.

## Build

Requires JDK 17 or 21 and the Android SDK.

```bash
./gradlew assembleDebug       # emulator, shows demo values
./gradlew assembleRelease     # car, unsigned
./gradlew testDebugUnitTest
```

The release build runs as `android.uid.system`, so it has to be signed with the platform key of the head unit. Keys and signing scripts are not part of this repository.

Notes on the data sources are in [`docs/`](docs).

## Disclaimer

Hobby project, not affiliated with MG or SAIC. Use at your own risk, and do not operate it while driving.

## License

[GPL-3.0](LICENSE)
