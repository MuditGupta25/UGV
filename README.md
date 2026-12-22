# Unmanned Ground Vehicle (UGV) — ESP32 & Custom Android Control

A two-wheel differential drive **Unmanned Ground Vehicle (UGV)** powered by an **ESP32-WROOM-32**, an **L293D** quadruple half-H motor driver, and a bench-calibrated **LM2596** dual-rail buck power stage, controlled by a custom native **Android application (`UGV CONTROL`)** over **Bluetooth Classic Serial (SPP)** with continuous touch steering, four-level PWM speed control, **`en-IN` voice commands**, and disconnect-stop safety.

Developed for **EE1010 – Maths for Electrical Engineering** at **IIT Hyderabad** (Department of Electrical Engineering, ICDT) under **Prof. G. V. V. Sharma**.

| Team Member | Roll Number |
| :--- | :--- |
| Jaideep Singh | `EE26BTECH11213` |
| Mudit Gupta | `EE26BTECH11216` |

---

## Final Assembly

| Side View | Top-Down Layout |
| :---: | :---: |
| ![Side view of assembled UGV](figs/side-view.jpg) | ![Top-down view showing wiring and battery layout](figs/top-view.jpg) |

---

## Features

- **Differential Drive Chassis:** Two 3V–6V DC TT gear motors (1:48 reduction ratio) paired with a front caster wheel, driven by an L293D dual H-bridge IC.
- **Custom Android HMI (`UGV CONTROL`):** Dedicated Kotlin app (`com.muditgupta.ugvcontrol`) replacing the initial Dabble GamePad interface with continuous directional buttons, live status readouts, and paired-device selection.
- **Bluetooth Classic Serial (SPP):** RFCOMM byte-stream link to the ESP32 advertised as `UGV-ESP32` using newline-terminated UTF-8 commands.
- **Four-Level Hardware PWM Speed Control:** 8-bit LEDC PWM (0–255) at 1 kHz with four presets (`130`, `180`, `220`, `255`) adjustable live from the app without reflashing firmware.
- **Hands-Free Voice Control:** Continuous Android `SpeechRecognizer` configured for `en-IN` with automatic restart loops and stop-priority keyword matching (`stop`, `halt`, `freeze`).
- **Communication-Loss Safety:** Tested disconnect-stop behavior backed by app-lifecycle stops (`onStop` / `onDestroy`), socket-error handling, and a 250 ms heartbeat (`H\n`) paired with a proposed ~1.2 s ESP32 timeout.
- **Decoupled Dual-Rail Power:** Unregulated ~8.08 V motor rail isolated from a regulated 5.18 V LM2596 logic rail to prevent brownout resets and RF dropouts during motor inrush surges.
- **Empirical Straight-Line Trim:** Software trim factor (`0.96` on the left motor) calibrated during floor runs to compensate for TT gear-motor speed mismatch.

---

## Repository Structure

```text
UGV/
├── android-software/
│   ├── BluetoothController.kt   # RFCOMM SPP socket, 250 ms heartbeat, reader thread
│   ├── CommandManager.kt        # Command validation, PWM presets, voice regex parser
│   ├── MainActivity.kt          # Dark-theme Android Views UI, permissions, lifecycle
│   ├── VoiceController.kt       # Continuous en-IN SpeechRecognizer wrapper
│   └── ui/                      # Default Compose template files (unused by MainActivity)
│       ├── Color.kt
│       ├── Theme.kt
│       └── Type.kt
├── figs/
│   ├── buck-power.jpg           # Battery pack & LM2596 buck converter wiring
│   ├── esp.jpg                  # ESP32 mounted directly on modified breadboard
│   ├── side-view.jpg            # Side view of assembled UGV
│   ├── top-view.jpg             # Top-down layout of UGV electronics
│   └── ugv_testing_initial.jpg  # Initial tethered USB floor test
├── demo.txt                     # Demo notes / link
├── progress_log.pdf             # Compiled EE1010 project report
├── progress_log.tex             # Standalone LaTeX source (no gvv.sty required)
├── references.txt               # Project references and notes
├── source-code.ino              # ESP32 Arduino firmware sketch
├── .gitignore                   # Excludes LaTeX build artifacts (*.aux, *.log, etc.)
└── README.md
```

---

## Hardware & Bill of Materials

- 1× **ESP32-WROOM-32 Dev Module**
- 1× **L293D Quadruple Half-H Driver IC**
- 2× **DC TT Gear Motors** (3V–6V, 1:48 gear ratio)
- 1× **UGV Chassis Kit** (drive wheels, front caster wheel, acrylic base plates)
- 1× **LM2596 DC-DC Buck Converter Module** (calibrated unloaded to `5.18 V`)
- 1× **Rechargeable DC Battery Pack** (7.40V–8.40V nominal; measured ~8.08V–8.16V)
- 1× **Solderless Breadboard** (one lateral power rail unclipped for ESP32 clearance)
- 25× **Jumper Wires** (male-to-male, male-to-female)
- 1× **Micro-USB Programming Cable**
- 1× **Android Smartphone** (Bluetooth Classic & microphone)

### Pin Mapping & Power Rails

| Subsystem | ESP32 GPIO / Pin | L293D Pin | Signal Type | Function / Spec |
| :--- | :---: | :---: | :---: | :--- |
| **Right Motor Control** | `GPIO 33` | Pin 1 (`ENA`) | PWM Out | Right enable (1 kHz, 8-bit, 0–255) |
| | `GPIO 13` | Pin 2 (`IN1`) | Digital Out | Right direction 1 (3.3 V logic) |
| | `GPIO 27` | Pin 7 (`IN2`) | Digital Out | Right direction 2 (3.3 V logic) |
| **Left Motor Control** | `GPIO 25` | Pin 9 (`ENB`) | PWM Out | Left enable (1 kHz, 8-bit, 0–255) |
| | `GPIO 26` | Pin 10 (`IN3`) | Digital Out | Left direction 3 (3.3 V logic) |
| | `GPIO 32` | Pin 15 (`IN4`) | Digital Out | Left direction 4 (3.3 V logic) |
| **Motor Terminals** | — | Pins 3, 6 | Analog Drive | Right motor (~6.1 V across outputs) |
| | — | Pins 11, 14 | Analog Drive | Left motor (~6.1 V across outputs) |
| **Power & Ground** | `VIN` | Pin 16 (`VCC1`) | Regulated In | `5.18 V` from LM2596 `OUT+` |
| | — | Pin 8 (`VCC2`) | Unregulated In | Direct `8.08 V` battery rail (`IN+` to LM2596) |
| | `GND` | Pins 4, 5, 12, 13 | Ground Bus | Common star-ground (`0 V`) incl. LM2596 `IN-`/`OUT-` |

> **Straight-line calibration (documented in report):** Because the left TT motor ran slightly faster than the right at equal duty cycles, the drive logic scales the left channel empirically:
>
> $$\text{PWM}_{\text{Left}} = \text{int}\!\left(\text{PWM}_{\text{nominal}} \times 0.96\right), \qquad \text{PWM}_{\text{Right}} = \text{PWM}_{\text{nominal}}$$

---

## Custom Android Application (`UGV CONTROL`)

The mobile HMI (`com.muditgupta.ugvcontrol`) is implemented programmatically with classic Android Views in a dark slate theme (`#101820` background, `#80CBC4` headings). *(The files under `android-software/ui/` are unused Android Studio Jetpack Compose templates retained for structure compatibility.)*

### Module Breakdown

| File | Responsibility |
| :--- | :--- |
| `MainActivity.kt` | Renders the top bar (`BT` / `BT ON` dialog), 3×3 directional grid, 4 vertical speed buttons, status banners, and mic toggle; requests `BLUETOOTH_CONNECT` (API 31+) and `RECORD_AUDIO`; stops motion on `onStop()` and disconnects on `onDestroy()`. |
| `BluetoothController.kt` | Connects to bonded devices over SPP (`00001101-0000-1000-8000-00805F9B34FB`), performs thread-safe UTF-8 newline writes, runs the `250 ms` heartbeat scheduler, listens for incoming `STATUS:` lines, and sends `S` on graceful disconnect. |
| `CommandManager.kt` | Validates movement tokens (`F`, `B`, `L`, `R`, `S`) and PWM bounds (`0..255`), sends `V:<speed>`, tracks active labels, and runs word-boundary regex matching on speech results. |
| `VoiceController.kt` | Manages Android `SpeechRecognizer` (`en-IN`, free-form, max 3 results) with automatic session restarts (`300 ms` start, `400 ms` after results, `600 ms` after non-permission errors, `1000 ms` on unexpected exceptions). |

### Speed Presets

| UI Button | PWM Value | Duty Cycle | Description |
| :--- | :---: | :---: | :--- |
| `1  SLOW` | `130` | ~51.0% | Lowest configured speed for tight maneuvers |
| `2  NORMAL` | `180` | ~70.6% | Default speed sent automatically on Bluetooth connect |
| `3  FAST` | `220` | ~86.3% | Medium-high cruise speed *(adjusted from `230` in the Dabble stage)* |
| `4  MAX` | `255` | 100.0% | Full continuous duty cycle |

### Voice Commands (`en-IN`, Priority Order)

| Priority | Action | Sent Token | Matched Keywords (Word-Boundary Regex) |
| :---: | :--- | :---: | :--- |
| 1 | Stop vehicle | `S` | `stop`, `halt`, `freeze` |
| 2 | Move backward | `B` | `backward`, `backwards`, `reverse`, `go back` |
| 3 | Move forward | `F` | `forward`, `ahead`, `go forward` |
| 4 | Turn left | `L` | `left`, `turn left` |
| 5 | Turn right | `R` | `right`, `turn right` |

### Bluetooth Classic SPP Protocol

All messages sent by the Android app are UTF-8, newline-terminated (`\n`):

| Token | Direction | Purpose |
| :---: | :---: | :--- |
| `F` / `B` / `L` / `R` | App → ESP32 | Continuous forward, backward, left pivot, or right pivot |
| `S` | App → ESP32 | Stop all motors (also sent on voice-off, `onStop()`, and disconnect) |
| `V:<n>` | App → ESP32 | Set motor PWM level (`0` to `255`, e.g., `V:180`) |
| `H` | App → ESP32 | Heartbeat keep-alive transmitted every `250 ms` (proposed firmware timeout `~1.2 s`) |
| `STATUS:...` | ESP32 → App | Optional telemetry line displayed in the app status bar |

> Verify that `source-code.ino` matches the exact command parser, Bluetooth device name (`UGV-ESP32`), pin mapping, and timeout duration whenever modifying either side.

---

## Development Environment & Setup

Development runs on **Ubuntu Linux** with firmware and app maintained independently:

- **ESP32 Firmware:** Arduino IDE `2.3.10` (`AppImage`), Arduino ESP32 core `3.3.12` (installed via Boards Manager), board target `ESP32-WROOM-32`.
- **Android App:** Android Studio on Ubuntu (Kotlin).

### Flash the ESP32 Firmware

1. Open `source-code.ino` in **Arduino IDE 2.3.10**.
2. Select the `ESP32-WROOM-32` / ESP32 Dev Module board (core `3.3.12`) and the USB serial port.
3. Compile and upload over micro-USB.
4. Pair your phone with **`UGV-ESP32`** in Android Bluetooth settings.

### Build the Android App

Because `android-software/` stores the Kotlin source files directly rather than a full Gradle wrapper, drop them into an Android Studio Kotlin project with package `com.muditgupta.ugvcontrol` (placing `ui/*.kt` inside `ui/theme/` or updating package names), ensure Bluetooth (`BLUETOOTH_CONNECT` for Android 12+) and `RECORD_AUDIO` permissions are declared in `AndroidManifest.xml`, then build and install the APK to your device.

### Recompile the LaTeX Report

`progress_log.tex` is fully standalone (no `gvv.sty` or `gvv-book.sty` required) and loads images from `figs/` via `\graphicspath{{figs/}}`:

```bash
latexmk -pdf progress_log.tex
```

---

## Engineering Journey & Debugging Highlights

| Initial USB Test | Breadboard Rail Modification | LM2596 Dual-Rail Power |
| :---: | :---: | :---: |
| ![Initial tethered USB driving test](figs/ugv_testing_initial.jpg) | ![ESP32 seated directly on modified breadboard](figs/esp.jpg) | ![LM2596 buck converter and battery pack](figs/buck-power.jpg) |

- **LM7805 Brownout Resets → LM2596 Buck Stage:** An initial LM7805 linear regulator dropped out whenever motor inrush pulled the ~8.08 V pack below ~7.0 V, causing Bluetooth disconnects and brownout reboots. Masking `RTC_CNTL_BROWN_OUT_REG` alone could not stop physical voltage sag or RF collapse. Migrating to a bench-calibrated LM2596 switching converter (5.18 V logic rail isolated from the 8.08 V motor rail, with common star-ground) resolved the resets.
- **Breadboard Clearance:** The wide ESP32 board bridged both sides of the central trough; unclipping one detachable lateral power rail exposed an entire pin column for clean, direct jumper seating.
- **DabbleESP32 BLE → Bluetooth Classic SPP:** Compatibility limits between `DabbleESP32` and a custom Android serial socket prompted switching to `BluetoothSerial` SPP with newline-framed ASCII commands and disconnect-stop safety.

---

## Planned Next Steps

- **Dual-Radio Camera Streaming:** Adding a live Wi-Fi camera stream on the same `ESP32-WROOM-32` while keeping movement control and heartbeats on Bluetooth Classic SPP. Simultaneous Bluetooth + Wi-Fi throughput and latency still require testing.

---

## Documentation, Demo & References

- Project report: [`progress_log.pdf`](progress_log.pdf) (source: [`progress_log.tex`](progress_log.tex))
- Demo notes/link: [`demo.txt`](demo.txt)
- References: [`references.txt`](references.txt)

## Acknowledgements

Thanks to **Prof. G. V. V. Sharma**, the **IIT Hyderabad ICDT lab staff and TAs** for equipment and testing support, and our classmates for feedback during floor calibration runs. AI assistance was used for syntax verification, protocol structuring, troubleshooting exploration, and LaTeX formatting.
