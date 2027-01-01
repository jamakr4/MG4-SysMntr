# MG4-SysMntr

A system monitor for the MG4 infotainment, inspired by the Windows 10 Task Manager and styled like [ABettrLnchr](https://github.com/jamakr4/MG4-ABttrLnchr).

![CPU usage over the last 60 seconds](images/performance.gif)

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
