# GlidePad: Ultra-Low-Latency Wireless Trackpad & Remote Control

[![Android CI](https://github.com/toaster42/GlidePad/actions/workflows/ci.yml/badge.svg)](https://github.com/toaster42/GlidePad/actions/workflows/ci.yml)
[![Platform](https://img.shields.io/badge/Platform-Android%20%7C%20ChromeOS-00E5FF.svg)](https://developer.android.com)
[![Protocol](https://img.shields.io/badge/Protocol-UDP%20%2F%20Bluetooth%20HID-7000FF.svg)](#wire-protocol-specifications)
[![License: CC BY-NC-SA 4.0](https://img.shields.io/badge/License-CC%20BY--NC--SA%204.0-10B981.svg)](LICENSE)

**GlidePad** transforms your Android phone, tablet, or Chromebook into an ultra-low-latency wireless trackpad, keyboard, and macro deck for Windows, macOS, Linux, and ChromeOS hosts. Engineered for high performance, GlidePad supports dual transmission modes: **Local Wi-Fi UDP Streaming** (sub-5ms packet turnaround with Flash & Hogan minimum-jerk kinematics) and **Standard Bluetooth HID**.

---

## Table of Contents

- [Key Capabilities](#key-capabilities)
- [System Architecture](#system-architecture)
- [Cross-Platform Quickstart](#cross-platform-quickstart)
  - [1. Mobile App (Controller)](#1-mobile-app-controller)
  - [2. Python PC Receiver (Host)](#2-python-pc-receiver-host)
  - [3. ChromeOS & Float Window Mode](#3-chromeos--float-window-mode)
- [Wire Protocol Specifications](#wire-protocol-specifications)
- [Google Sign-In & Play App Signing Setup](#google-sign-in--play-app-signing-setup)
- [Technical Documentation Index](#technical-documentation-index)
- [Building & Testing](#building--testing)
- [Troubleshooting](#troubleshooting)
- [License](#license)

---

## Key Capabilities

- **Kinematic Multi-Touch Engine**: Minimum-jerk trajectory modeling (Flash & Hogan 1985) with wrist-pivot curvature, natural tremor smoothing, and ballistic flick decay.
- **Hardware-Level Precision**: Supports 1-finger accelerated pointer, 2-finger smooth inertial scrolling, 3-finger app switching, and customizable 4-finger gestures.
- **Dual Connectivity**:
  - **Local Wi-Fi (UDP :8089)**: Microsecond packet streaming with active gesture heartbeat suppression to prevent socket queue congestion.
  - **Bluetooth HID Profile**: Native driverless pairing with PCs, Smart TVs, and presentation displays without companion software.
- **Full Keyboard & Hotkey Latch Deck**: Virtual keyboard with latching sticky modifier keys (`Ctrl`, `Alt`, `Shift`, `Super/Win`), media controls, and quick macros.
- **Cloud Macro Sync**: Secure Firebase Firestore synchronization for custom macro decks and per-device PC network profiles.
- **ChromeOS & Large-Screen Optimization**:
  - Resizable freeform desktop window support (down to `240dp × 180dp`) with auto-adaptive Material 3 `NavigationRail` and full-bleed touchpad sizing.
  - **Float Window Mode**: Automatically switches to a distraction-free, full-window touchpad when floated (`Search + Z` or caption menu) or resized small, or manually via the Float toggle chip / `F` key.
  - Physical mouse hover, scroll wheel, and keyboard shortcut listeners (`1`-`5` tab switching, `F` Float toggle, `Esc` dialog / Float / Touchpad navigation).
- **Network Benchmark Engine**: Live round-trip latency (RTT) measurement, jitter analysis, throughput gauge (`Hz`), and packet loss reporting.

---

## System Architecture

```
┌────────────────────────────────────────────────────────────────────────┐
│                        GLIDEPAD SYSTEM TOPOLOGY                        │
│                                                                        │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │                     Jetpack Compose UI Layer                     │  │
│  │  • MainLayoutFrame (COMPACT / EXPANDED / FLOAT)                  │  │
│  │  • TouchpadScreen / TouchpadSurface • KeyboardScreen             │  │
│  │  • MacrosScreen    • VirtualPreviewScreen • SettingsScreen       │  │
│  │  • FloatModeOverlay • ConnectionDialog                           │  │
│  └──────────────────────────────────┬───────────────────────────────┘  │
│                                     │ User Input Events                │
│                                     ▼                                  │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │                 Presentation & State Management                  │  │
│  │  • MainViewModel (Coroutines, StateFlows, Preferences)           │  │
│  │  • FloatModeController & WindowLayoutPolicy                      │  │
│  │  • TouchpadEngine (Minimum-jerk filtering, acceleration curves)  │  │
│  │  • BenchmarkEngine (Synthetic stress test & jitter analytics)    │  │
│  └───────────────────┬──────────────────────────────┬───────────────┘  │
│                      │                              │                  │
│         Bluetooth HID│                  Wi-Fi UDP   │                  │
│                      ▼                              ▼                  │
│  ┌─────────────────────────┐  ┌──────────────────────────────────────┐ │
│  │ BluetoothHidManager     │  │ NetworkStreamManager                 │ │
│  │ • Android BluetoothProfile│  │ • Non-blocking DatagramSocket (8089) │ │
│  │ • 4-byte Mouse HID Rept │  │ • Ephemeral client socket binding    │ │
│  │ • 8-byte Keyboard Rept  │  │ • Active-gesture ping suppression    │ │
│  └─────────────────────────┘  └──────────────────┬───────────────────┘ │
└──────────────────────────────────────────────────┼─────────────────────┘
                                                   │ UDP Datagrams (:8089)
                                                   ▼
┌────────────────────────────────────────────────────────────────────────┐
│                          EXTERNAL HOST TARGETS                         │
│                                                                        │
│  ┌─────────────────────────────────┐  ┌──────────────────────────────┐ │
│  │ Python PC Receiver (v2.3)       │  │ Native Bluetooth HID Hosts   │ │
│  │ • pynput mouse & keyboard hooks │  │ • Windows / macOS / Linux    │ │
│  │ • Windows SendInput API         │  │ • Smart TVs & Media Boxes    │ │
│  │ • Linux uinput / X11 / Wayland  │  │ • Presentation Rigs          │ │
│  │ • macOS Quartz Event Taps       │  │ • Driverless HID Pairing     │ │
│  └─────────────────────────────────┘  └──────────────────────────────┘ │
└────────────────────────────────────────────────────────────────────────┘
```

---

## Cross-Platform Quickstart

### 1. Mobile App (Controller)

1. Build and install the APK on your Android device (or download from the GitHub Releases page):
   ```bash
   gradle :app:assembleDebug
   ```
2. Open **GlidePad** on your phone.
3. Tap the **Wi-Fi / Connection pill** in the top header to open the Connection Dialog.
4. For Wi-Fi, enter the local IP address of your host computer (e.g. `192.168.1.120`). For Bluetooth, follow the steps below.

#### Direct Bluetooth control

On Android 9 or later with the HID device profile, pair the computer in Android Bluetooth settings. Allow Nearby devices access when prompted. Return to **Bluetooth** in the connection dialog and select the paired computer. The header shows the active host. Bluetooth control does not require the Python receiver.

Use **Refresh** after turning Bluetooth on, granting permission or changing pairings. If registration fails, check the radio and permissions before refreshing. Connection attempts time out after 15 seconds. Use **Retry** for the last selected computer while it remains paired, or select a host manually. **Cancel** stops a pending connection. **Disconnect** ends an active session.

When switching computers, wait for the new host to appear as connected. GlidePad drops input during handoff. Switching transports or losing permission requires a new selection. GlidePad does not automatically reconnect in the background.

Keystrokes and supported shortcuts go only to the selected transport. Bulk text, clipboard, macros, URL and system commands, and Wake-on-LAN require Wi-Fi mode. Simulator mode keeps input local.

### 2. Python PC Receiver (Host)

For touchpad and keyboard control, save [the standalone v2.3 script](glidepad_receiver_v2_3.py) on your PC or copy it from the app. The receiver accepts input and system commands over UDP. Use a trusted private LAN only and never forward this port to the internet.

#### Setup
```bash
# From the script folder, using Python 3.8+ in a virtual environment
python3 -m pip install pynput
python3 glidepad_receiver_v2_3.py
```

Enter the PC's LAN IPv4 address and UDP port `8089` in GlidePad. Run **one receiver per port**. Stop it with Ctrl+C before switching modes.

| Mode | Command |
|---|---|
| Standard, recommended | `python3 glidepad_receiver_v2_3.py` |
| Standalone compatibility copies | `python3 glidepad_receiver.py` or `python3 glidepad_receiver_v2_2.py` |
| Benchmark, standalone | `python3 glidepad_benchmark_receiver_v1_1.py --port 8089 --headless` |
| Benchmark wrapper, requires v1.1 beside it | `python3 -X utf8 glidepad_benchmark_receiver.py --headless` |

On Windows, check the Private network firewall rule if a running receiver is unreachable. On Wayland, try an available X11 session if input fails. On macOS, check Accessibility for the launching app and restart it. See the [receiver guide](docs/PYTHON_RECEIVERS.md) for virtual environments, startup errors and benchmark options.

### 3. ChromeOS & Float Window Mode

The main and floating touchpads use the same gesture rules. A tap must end before 350 ms, with each finger staying less than 25 pixels from its starting point. Scrolling away and back won't trigger a tap if a finger crossed that limit.

For a swipe, move three fingers together more than 80 pixels in any cardinal direction, or four fingers horizontally. Only movement with the same group of fingers counts toward the swipe. Earlier cursor movement and scrolling don't count. Lift the last finger to trigger the mapped action once. Changing surfaces mid-gesture cancels the pending action.

On Chromebooks and Android desktop-windowing devices, GlidePad adapts automatically to your window size:

- **Desktop Controller Layout**: On expanded windows (`width >= 600dp`), the UI switches to a left-aligned Material 3 `NavigationRail`, and the touchpad dynamically fills all available space with no width cap.
- **Float Window Mode**:
  - Float GlidePad with ChromeOS **`Search + Z`** (or the window caption menu) or resize it to a compact window (`(height < 480dp && width < 600dp) || min(width, height) < 320dp`, down to `240dp × 180dp`), and GlidePad automatically switches to a full-window touchpad with only a connection status dot and exit button overlay.
  - Toggle Float mode from the Touchpad quick-controls bar or by pressing **`F`**. Exit via the overlay button or **`Esc`** to return to your active screen. A manual choice persists until a resize crosses the automatic Float boundary. Opening the on-screen keyboard pauses size updates until it closes.
  - Keyboard shortcuts: `1`–`5` switch tabs (Touchpad, Keyboard, Quick Macros, Live Preview, Settings), `F` toggles Float mode, and `Esc` closes dialogs, exits Float mode, or returns to Touchpad.

*See the [ChromeOS Integration Guide](docs/CHROMEOS_GUIDE.md) for full window thresholds and shortcut details.*

---

## Wire Protocol Specifications

GlidePad uses a compact, low-overhead JSON-over-UDP datagram protocol.

### 1. Pointer Motion (`mouse`)
```json
{
  "type": "mouse",
  "dx": 12,
  "dy": -6,
  "btn": 1,
  "wheel": 0,
  "time": 1731320000000
}
```
- `dx`, `dy`: Integer coordinate deltas from kinematic filter.
- `btn`: Button bitmask (`0`=None, `1`=Left Click, `2`=Right Click, `4`=Middle Click).
- `wheel`: Integer scroll steps (positive=up, negative=down).
- `time`: Unix millisecond timestamp for latency & jitter telemetry.

### 2. Keyboard Event (`keyboard`)
```json
{
  "type": "keyboard",
  "text": "Hello World",
  "keys": ["ctrl", "c"]
}
```

### 3. Heartbeat & Discovery (`ping` / `pong`)
```json
// Phone -> PC Ping
{"type": "ping", "client_port": 54321, "time": 1731320000000}

// PC -> Phone Pong
{"type": "pong", "name": "Workstation (Linux)", "status": "ok", "echo_time": 1731320000000}
```

*For full packet schemas, validation rules, and error handling, see [docs/WIRE_PROTOCOL.md](docs/WIRE_PROTOCOL.md).*

---

## Google Sign-In & Play App Signing Setup

Custom macros and saved PC profiles sync after you sign in. The app labels cached data when a server snapshot is unavailable. An empty offline cache does not mean your cloud collection is empty. Built-in macros, device settings, and local control remain available while signed out.

You can close the editor while a save or delete waits for Firestore. Pending changes sync when service returns. If the server rejects a change, use **Retry failed changes**. Use **Refresh cloud data** after a read failure. If access is denied, check that you are signed into the intended account before refreshing. Signing out or switching accounts clears the previous account’s rows from the app.

If cloud synchronization fails with:
```
Sign-in error: [16] Account reauth failed
```
This indicates that the **SHA-1 certificate fingerprint** of the active APK signing key is missing from your Firebase / Google Cloud Console OAuth credentials.

### Resolving Error 16 for Google Play Releases

When an app is distributed via the Google Play Store, **Google Play App Signing** replaces your private upload key with a Google-managed production signing key:

1. Open the [Google Play Console](https://play.google.com/console).
2. Select your app and go to **Release > Setup > App integrity**.
3. Under the **App signing key certificate** tab, copy the **SHA-1 certificate fingerprint**.
4. Open the [Firebase Console](https://console.firebase.google.com/) for your project:
   - Go to **Project Settings > General**.
   - Under **Your apps > Android app (`com.aistudio.glidepad.kxvtwm`)**, click **Add fingerprint**.
   - Paste the Google Play App Signing SHA-1 fingerprint.
5. In `app/src/main/res/values/strings.xml`, verify that `default_web_client_id` contains the OAuth 2.0 **Web client ID** (not the Android client ID).

---

## Technical Documentation Index

| Guide | Description |
|---|---|
| [System Architecture](docs/ARCHITECTURE.md) | In-depth breakdown of `TouchpadEngine`, coroutine threading models, and state flows |
| [Wire Protocol Specs](docs/WIRE_PROTOCOL.md) | Complete byte-level and JSON datagram specifications for all packet types |
| [Python Receivers](docs/PYTHON_RECEIVERS.md) | PC receiver scripts, permissions setup, benchmark receiver, and integration tests |
| [ChromeOS Guide](docs/CHROMEOS_GUIDE.md) | Multi-window desktop adaptation, NavigationRail layouts, Float window mode, and keyboard shortcuts |

---

## Building & Testing

For release preparation, see the [Android release guide](docs/ANDROID_RELEASE.md). Git release tags and Android version fields are tracked separately. The release preflight checks the published package and signing certificate plus an increased Android versionCode.

For development, clone the repository and run the commands below from its root.

```bash
git clone https://github.com/toaster42/GlidePad.git
cd GlidePad
```

### Prerequisites
- JDK 17
- Android SDK (API 36 / Android 16)
- Python 3.8+ (for companion scripts & loopback tests)

### Commands

```bash
# Compile and build the debug APK
gradle :app:assembleDebug

# Run unit tests and Robolectric tests (JVM)
gradle :app:testDebugUnitTest

# Check generated files and run offline tests with simulated input and sockets
python -B tools/sync_receivers.py --check
python -B -m unittest discover -s tests -p test_receiver_contracts.py

# Run the separate integration suite using real loopback sockets
python3 test_receiver_integration.py

# Verify Python script syntax
python3 -m py_compile *.py

# Generate interactive Dokka HTML documentation
gradle dokkaGenerateHtml
```

---

## Troubleshooting

- **Cursor moves too fast / slow**: Open **Settings & Tuning** in the app to adjust the sensitivity multiplier (0.2x – 4.0x) or switch between **Linear**, **Natural**, and **Aggressive** acceleration curves.
- **Wi-Fi connection shows offline**:
  1. Confirm your phone and PC are connected to the same Wi-Fi network or mobile hotspot.
  2. Check that the PC firewall allows incoming UDP on port `8089` only from the trusted network.
  3. Ensure the receiver script is running (`python3 glidepad_receiver_v2_3.py`).
- **Heartbeat lagging trackpad**: GlidePad incorporates automatic active-gesture suppression—heartbeat pings are throttled during active continuous gestures to ensure zero touch packet contention.

---

## License

This project is licensed under the **Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International (CC BY-NC-SA 4.0)** license. See [LICENSE](LICENSE) or https://creativecommons.org/licenses/by-nc-sa/4.0/ for the full license text.
