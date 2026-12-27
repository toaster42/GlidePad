#!/usr/bin/env python3
# =====================================================================
#  GlidePad Ultra-Low-Latency PC Receiver (v2.3 - Wi-Fi Power Edition)
# =====================================================================
#  Requirements:
#    pip install pynput
#
#  Usage:
#    python glidepad_receiver_v2_3.py
# =====================================================================

import errno
import json
import math
import os
import platform
import socket
import subprocess
import sys
import webbrowser
from contextlib import closing

VERSION = "2.3"
RECEIVE_BUFFER = 65536
UDP_PORT = 8089


def get_local_ip():
    try:
        with closing(socket.socket(socket.AF_INET, socket.SOCK_DGRAM)) as probe:
            probe.connect(('8.8.8.8', 80))
            ip = probe.getsockname()[0]
            if ip != '0.0.0.0' and not ip.startswith('127.'):
                return ip
    except OSError:
        pass
    return None


def report_bind_error(error):
    code = getattr(error, 'winerror', None) or error.errno
    if code in (errno.EADDRINUSE, 10048):
        reason = "already in use. Stop the other receiver or application on this port."
    elif isinstance(error, PermissionError) or code in (errno.EACCES, errno.EPERM, 10013):
        reason = "permission denied. Check local port restrictions."
    else:
        reason = str(error)
    print(f"[!] Cannot bind UDP port {UDP_PORT}: {reason}", file=sys.stderr)


def special_keys(Key):
    return {
        'Enter': Key.enter, 'Return': Key.enter,
        'Backspace': Key.backspace,
        'Tab': Key.tab,
        'Space': Key.space,
        'Esc': Key.esc, 'Escape': Key.esc,
        'Del': Key.delete, 'Delete': Key.delete,
        'Up': Key.up, 'Down': Key.down, 'Left': Key.left, 'Right': Key.right,
        'Home': Key.home, 'End': Key.end,
        'PgUp': Key.page_up, 'PgDn': Key.page_down,
        'Shift': Key.shift, 'Ctrl': Key.ctrl, 'Alt': Key.alt, 'Win': Key.cmd,
        'F1': Key.f1, 'F2': Key.f2, 'F3': Key.f3, 'F4': Key.f4,
        'F5': Key.f5, 'F6': Key.f6, 'F7': Key.f7, 'F8': Key.f8,
        'F9': Key.f9, 'F10': Key.f10, 'F11': Key.f11, 'F12': Key.f12,
        'MediaPlayPause': Key.media_play_pause,
        'AudioVolUp': Key.media_volume_up,
        'AudioVolDown': Key.media_volume_down,
        'AudioMute': Key.media_volume_mute
    }


def main():
    system = platform.system()
    if system == 'Linux':
        if os.getenv('WAYLAND_DISPLAY') or os.getenv('XDG_SESSION_TYPE', '').lower() == 'wayland':
            print("[!] Wayland may limit input. Try an X11 session if available.", file=sys.stderr)
        elif not os.getenv('DISPLAY'):
            print("[!] No display detected. Start from a desktop session with X11 access.", file=sys.stderr)

    try:
        from pynput.mouse import Button, Controller as MouseController
        from pynput.keyboard import Key, KeyCode, Controller as KeyController
        mouse = MouseController()
        keyboard = KeyController()
        key_map = special_keys(Key)
    except Exception as error:
        if isinstance(error, ModuleNotFoundError) and error.name == 'pynput':
            print(f'[!] Missing pynput. Run: "{sys.executable}" -m pip install pynput', file=sys.stderr)
        else:
            print(f"[!] Cannot initialize pynput input backend: {error}", file=sys.stderr)
            if system == 'Darwin':
                print("Check Privacy & Security > Accessibility for your terminal, IDE or Python host, "
                      "then restart that application.", file=sys.stderr)
        return 1

    try:
        sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    except OSError as error:
        print(f"[!] Cannot create UDP socket: {error}", file=sys.stderr)
        return 1

    with closing(sock):
        try:
            sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
            if RECEIVE_BUFFER:
                try:
                    sock.setsockopt(socket.SOL_SOCKET, socket.SO_RCVBUF, RECEIVE_BUFFER)
                except OSError:
                    pass  # Optional tuning. The OS default is sufficient.
            sock.bind(('0.0.0.0', UDP_PORT))
        except OSError as error:
            report_bind_error(error)
            return 1

        local_ip = get_local_ip()
        try:
            hostname = socket.gethostname()
        except OSError:
            hostname = "GlidePad PC"
        print("=" * 64)
        print(f"  GLIDEPAD PC RECEIVER ACTIVE (v{VERSION})")
        print("=" * 64)
        print(f"  System       : {system} ({hostname})")
        print(f"  UDP Port     : {UDP_PORT}")
        if local_ip:
            print(f"  >>> ENTER THIS IP IN GLIDEPAD APP:  {local_ip}")
        else:
            print("  Could not determine LAN IP. A separate phone cannot connect to loopback.")
            print("  Enter the LAN IPv4 address from your PC's network settings.")
        if system == 'Windows':
            print("  If unreachable, check the firewall rule for inbound UDP on your Private network.")
        print("=" * 64)
        print("  Ready for touch gestures, keys, URLs & system commands...\n")
        receive(sock, hostname, mouse, keyboard, Button, key_map, KeyCode)
    return 0


def receive(sock, hostname, mouse, keyboard, Button, key_map, KeyCode):
    prev_btn = 0

    while True:
        try:
            data, addr = sock.recvfrom(2048)
            msg = json.loads(data.decode('utf-8'))
            if not isinstance(msg, dict):
                continue
            msg_type = msg.get('type')

            # 1. PING / HEARTBEAT / AUTO-DISCOVER
            if msg_type in ('ping', 'discover'):
                client_port = msg.get('client_port', addr[1])
                resp = json.dumps({
                    'type': 'pong' if msg_type == 'ping' else 'announce',
                    'name': f"{hostname} ({platform.system()})",
                    'status': 'ok'
                }).encode('utf-8')
                sock.sendto(resp, (addr[0], client_port if client_port else addr[1]))

            # 2. MOUSE MOVEMENT, CLICKS, & SCROLL
            elif msg_type == 'mouse':
                dx = msg.get('dx', 0)
                dy = msg.get('dy', 0)
                btn = msg.get('btn', 0)
                wheel = msg.get('wheel', 0)

                if type(btn) is not int or not 0 <= btn <= 7:
                    continue
                if not all(type(n) in (int, float) and math.isfinite(n) for n in (dx, dy, wheel)):
                    continue

                if dx != 0 or dy != 0:
                    mouse.move(dx, dy)
                if wheel != 0:
                    mouse.scroll(0, wheel)

                if btn != prev_btn:
                    # Left Click
                    if (btn & 1) and not (prev_btn & 1):
                        mouse.press(Button.left)
                    elif not (btn & 1) and (prev_btn & 1):
                        mouse.release(Button.left)
                    # Right Click
                    if (btn & 2) and not (prev_btn & 2):
                        mouse.press(Button.right)
                    elif not (btn & 2) and (prev_btn & 2):
                        mouse.release(Button.right)
                    # Middle Click
                    if (btn & 4) and not (prev_btn & 4):
                        mouse.press(Button.middle)
                    elif not (btn & 4) and (prev_btn & 4):
                        mouse.release(Button.middle)
                    prev_btn = btn

            # 3. DIRECT TEXT ENTRY
            elif msg_type == 'text':
                text = msg.get('text')
                if not isinstance(text, str):
                    continue
                keyboard.type(text)
                print(f"[TEXT] Typed: {text}")

            # 4. KEYBOARD SHORTCUTS & HOTKEYS
            elif msg_type == 'keyboard':
                keys_str = msg.get('keys')
                if not isinstance(keys_str, str):
                    continue
                parts = keys_str.split('+')
                # Resolve the entire shortcut before emitting any input.
                shortcut = []
                for k in parts:
                    k = k.strip()
                    target_key = key_map.get(k)
                    if target_key is None and len(k) == 1:
                        target_key = KeyCode.from_char(k.lower())
                    if target_key is None:
                        break
                    shortcut.append(target_key)
                if len(shortcut) != len(parts):
                    continue
                held = []
                try:
                    for target_key in shortcut:
                        keyboard.press(target_key)
                        held.append(target_key)
                finally:
                    for target_key in reversed(held):
                        keyboard.release(target_key)

            # 5. OPEN WEB URL IN DEFAULT BROWSER
            elif msg_type == 'open_url':
                url = msg.get('url', '')
                if isinstance(url, str) and url:
                    webbrowser.open(url)
                    print(f"[URL] Opened in browser: {url}")

            # 6. SYSTEM COMMANDS (Terminal, Explorer, Task Manager, Lock)
            elif msg_type == 'system_cmd':
                cmd = msg.get('command', '')
                print(f"[CMD] Received: {cmd}")
                sys_name = platform.system()
                if cmd == 'terminal':
                    if sys_name == 'Windows':
                        subprocess.Popen('cmd.exe')
                    elif sys_name == 'Darwin':
                        subprocess.Popen(['open', '-a', 'Terminal'])
                    else:
                        subprocess.Popen('x-terminal-emulator')
                elif cmd == 'explorer':
                    if sys_name == 'Windows':
                        subprocess.Popen('explorer.exe')
                    elif sys_name == 'Darwin':
                        subprocess.Popen(['open', '.'])
                    else:
                        subprocess.Popen(['xdg-open', '.'])
                elif cmd == 'taskmgr':
                    if sys_name == 'Windows':
                        subprocess.Popen('taskmgr.exe')
                    elif sys_name == 'Darwin':
                        subprocess.Popen(['open', '-a', 'Activity Monitor'])
                elif cmd == 'lock':
                    if sys_name == 'Windows':
                        import ctypes
                        ctypes.windll.user32.LockWorkStation()
                    elif sys_name == 'Darwin':
                        subprocess.Popen(['pmset', 'displaysleepnow'])

        except KeyboardInterrupt:
            print("\n[*] GlidePad Receiver stopped.")
            break
        except Exception:
            pass


if __name__ == '__main__':
    sys.exit(main())
