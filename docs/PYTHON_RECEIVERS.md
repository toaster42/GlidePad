# GlidePad Python PC Receiver Manual

Use [v2.3](../glidepad_receiver_v2_3.py) for touchpad and keyboard control. Use [benchmark v1.1](../glidepad_benchmark_receiver_v1_1.py) for latency and throughput tests. Either file works on its own with the dependencies below. You can also copy the matching script from GlidePad.

**Use a trusted private LAN only.** The standard receiver accepts input, URLs and system commands from UDP packets. Do not forward its port to the internet. Stop the receiver with Ctrl+C when finished.

## 1. Set up the PC

Save the script as plain Python in a folder you control and open a terminal there. For standard mode, install `pynput` with the same Python 3.8+ interpreter that will run the file.

**macOS or Linux**

```sh
python3 -m venv .venv
source .venv/bin/activate
python3 -m pip install pynput
python3 glidepad_receiver_v2_3.py
```

**Windows PowerShell**

```powershell
py -3 -m venv .venv
.\.venv\Scripts\python.exe -m pip install pynput
.\.venv\Scripts\python.exe glidepad_receiver_v2_3.py
```

Use the PC's LAN IPv4 address and port `8089` in the app on the same network. If the address lookup fails, check the PC's active network adapter for its IPv4 address. On Windows, use `ipconfig`. A loopback address such as `127.0.0.1` points back to the device using it.

## 2. Choose the command

Run **one receiver per port**. Stop the standard receiver before starting a benchmark on the default UDP port `8089`. On Windows, replace `python3` below with `.\.venv\Scripts\python.exe`.

| Command | Behavior |
|---|---|
| `python3 glidepad_receiver_v2_3.py` | Recommended standalone standard receiver. Requests a 65,536-byte receive buffer when supported. |
| `python3 glidepad_receiver.py` | Standalone compatibility copy of v2.3 for existing launchers. |
| `python3 glidepad_receiver_v2_2.py` | Standalone compatibility copy retaining the v2.2 banner and system receive-buffer default. |
| `python3 glidepad_benchmark_receiver_v1_1.py --port 8089 --headless --output results.json` | Standalone benchmark receiver. Supports benchmark ping, session start, packet tracking and summaries. |
| `python3 -X utf8 glidepad_benchmark_receiver.py --headless` | Forwards the same options to v1.1. Keep both benchmark files together or the wrapper exits with code 1. |

The wrapper reads v1.1 using Python's default text encoding. Keep `-X utf8` before the filename to avoid a decoding error on Windows, or run v1.1 directly. Use the same flag for either benchmark command when redirecting its Unicode summary to a file.

All three benchmark flags are optional. Match `--port` to the target port in the app. Choose a fresh path for `--output` because each completed session overwrites that file with all summaries from this run.

Benchmark mode works without `pynput`. With a working input backend, mouse packets can move or scroll the cursor unless you use `--headless`. This flag suppresses those actions but still allows controller initialization and real network traffic. For offline checks, use the tests below.

## 3. Standard receiver diagnostics

| Symptom | What to check |
|---|---|
| Missing `pynput` | Use the interpreter printed by the receiver with `-m pip install pynput`. If the package is already present, check the desktop backend below. |
| Address already in use | Stop the other process listening on UDP 8089, including any benchmark receiver. |
| Permission denied while binding | Check local port restrictions with the PC administrator. The receiver has not started listening. |
| Windows receiver is listening but unreachable | Confirm the address, port and LAN first. Check the firewall rule for the Python interpreter on the trusted Private network only. A successful bind cannot establish whether packets reach the PC. |
| Wayland or missing display | Run in a local graphical session. Wayland can limit input even when the receiver starts. If controls fail, try an available X11 session. A working backend can continue after a session warning. |
| macOS controller initialization fails | In **System Settings → Privacy & Security → Accessibility**, check the actual launching terminal, IDE or Python host. Restart that host and relaunch the receiver. |
| Receive-buffer tuning unavailable | The standard receiver can continue with the system default. |

## 4. Development and testing

Edit `glidepad_receiver_v2_3.py` for standard behavior. From the repository root, regenerate the standalone copies and the Android standard payload, then review the diff. Keep the benchmark implementation separate.

```sh
python -B tools/sync_receivers.py
```

CI runs the following read-only sync check and offline tests. The tests simulate host effects and need no display, network or `pynput`. They exercise the scripts and Android copies without controlling the desktop.

```sh
python -B tools/sync_receivers.py --check
python -B -m unittest discover -s tests -p test_receiver_contracts.py
```

The separate integration suite uses real UDP sockets on `127.0.0.1` and its own in-process receiver to test synthetic touch traffic. It does not verify the production input backend.

```sh
python3 test_receiver_integration.py
```
