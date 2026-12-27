"""Offline CLI contracts captured from 899e867. Never load live input backends."""

import ast
import builtins
from contextlib import redirect_stderr, redirect_stdout
import errno
import io
import json
import os
from pathlib import Path
import re
import runpy
import shutil
import socket
import sys
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import Mock, call, patch


ROOT = Path(__file__).resolve().parents[1]
STANDARD = "glidepad_receiver_v2_3.py"
LEGACY = "glidepad_receiver_v2_2.py"
BENCHMARK = "glidepad_benchmark_receiver_v1_1.py"
WRAPPER = "glidepad_benchmark_receiver.py"
STANDARDS = (STANDARD, "glidepad_receiver.py", LEGACY)
KOTLIN = Path("app/src/main/java/com/example/service/NetworkStreamManager.kt")
GENERATOR = Path("tools/sync_receivers.py")
PEER = ("192.0.2.12", 4200)


class UnexpectedEffect(BaseException):
    """Bypass receiver loops that catch and discard Exception."""


def run_receiver(path, packets=(), args=(), *, system="Windows", env=None,
                 backend="ok", bind_error=None, no_route=False, no_buffer=False,
                 importing=False):
    """Intercept the script's imports, including the wrapper's exec, before startup."""
    events = Mock()
    incoming = iter(packets)
    replies = []

    def receive(size):
        packet = next(incoming, None)
        if packet is None:
            raise KeyboardInterrupt
        data = packet if isinstance(packet, bytes) else json.dumps(packet).encode()
        return data[:size], PEER

    def set_option(level, option, value):
        if no_buffer and option == socket.SO_RCVBUF:
            raise OSError("unsupported")

    udp = Mock(spec=["recvfrom", "sendto", "getsockname", "setsockopt",
                     "connect", "bind", "close"])
    udp.recvfrom.side_effect = receive
    udp.sendto.side_effect = lambda data, addr: replies.append((json.loads(data), addr))
    udp.getsockname.return_value = ("192.0.2.1", 5000)
    udp.setsockopt.side_effect = set_option
    udp.bind.side_effect = bind_error
    if no_route:
        udp.connect.side_effect = OSError("no route")
    network = SimpleNamespace(socket=Mock(return_value=udp), gethostname=Mock(return_value="pc"),
                              AF_INET=socket.AF_INET, SOCK_DGRAM=socket.SOCK_DGRAM,
                              SOL_SOCKET=socket.SOL_SOCKET, SO_REUSEADDR=socket.SO_REUSEADDR,
                              SO_RCVBUF=socket.SO_RCVBUF)
    mouse = Mock(return_value=events.mouse)
    keyboard = Mock(return_value=events.keyboard)
    if backend == "failed":
        mouse.side_effect = RuntimeError("cannot initialize")
    keys = Mock()
    keys.ctrl = "ctrl"
    environment = env or {}
    modules = {
        "socket": network,
        "platform": SimpleNamespace(system=lambda: system),
        "os": SimpleNamespace(environ=environment, getenv=environment.get, path=os.path),
        "time": SimpleNamespace(time=lambda: 10.0),
        "pynput.mouse": SimpleNamespace(Controller=mouse, Button=SimpleNamespace(
            left="left", right="right", middle="middle")),
        "pynput.keyboard": SimpleNamespace(Controller=keyboard, Key=keys,
                                           KeyCode=SimpleNamespace(from_char=str)),
        "subprocess": SimpleNamespace(Popen=events.spawn),
        "webbrowser": SimpleNamespace(open=events.browse),
        "ctypes": SimpleNamespace(windll=SimpleNamespace(
            user32=SimpleNamespace(LockWorkStation=events.lock))),
    }
    original_import = builtins.__import__

    def offline_import(name, globals=None, locals=None, fromlist=(), level=0):
        sensitive = {"socket", "_socket", "pynput", "webbrowser", "ctypes", "subprocess"}
        if name.split(".")[0] in sensitive or (
                globals and globals.get("__name__") in {"__main__", "offline_import"}):
            if name.startswith("pynput"):
                if backend == "missing":
                    raise ModuleNotFoundError("no pynput", name="pynput")
                if backend == "unavailable":
                    raise ImportError("unsupported backend")
            if name in modules:
                return modules[name]
            if name not in {"argparse", "contextlib", "datetime", "errno", "json", "math", "sys"}:
                raise UnexpectedEffect(f"Unexpected receiver import: {name}")
        return original_import(name, globals, locals, fromlist, level)

    original_open = builtins.open

    def fixture_open(filename, mode="r", *extra, **kwargs):
        # Model the documented Windows python -X utf8 invocation for the
        # unchanged wrapper's source read on hosts defaulting to cp1252.
        if mode == "r" and path.name == WRAPPER and Path(filename) == path.with_name(BENCHMARK):
            kwargs.setdefault("encoding", "utf-8")
        elif mode != "w" or "--output" not in args or str(filename) != args[args.index("--output") + 1]:
            raise UnexpectedEffect(f"Unexpected file access: {filename}")
        return original_open(filename, mode, *extra, **kwargs)

    output = io.StringIO()
    code = 0
    with patch.object(sys, "argv", [str(path), *args]), redirect_stdout(output), \
            redirect_stderr(output), patch("builtins.__import__", offline_import), \
            patch("builtins.open", fixture_open):
        try:
            runpy.run_path(str(path), run_name="offline_import" if importing else "__main__")
        except SystemExit as exc:
            code = exc.code
    return SimpleNamespace(code=code, text=output.getvalue(), events=events.mock_calls,
                           udp=udp, replies=replies, network=network, mouse=mouse, keyboard=keyboard)


def embedded(name):
    kotlin = (ROOT / KOTLIN).read_text(encoding="utf-8")
    raw = re.search(r'val ' + name + r' = """(.*?)""".trimIndent\(\)', kotlin, re.S)[1]
    return raw.strip().replace("${'$'}", "$")


def syntax(source):
    return ast.dump(ast.parse(source))


class ReceiverContracts(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)

    def isolated(self, filename, source=None):
        folder = self.root / filename
        folder.mkdir()
        path = folder / filename
        if source is None:
            shutil.copyfile(ROOT / filename, path)
        else:
            path.write_text(source, encoding="utf-8")
        return path

    def test_standard_scripts(self):
        packets = [
            b'{"type":"mouse","dx":10', b'\xff', {"type": "unknown"},
            {"type": "mouse", "dx": 12, "btn": "wrong"},
            {"type": "keyboard", "keys": "Ctrl+UnknownKey+A"},
            {"type": "keyboard", "keys": "Ctrl++A"},
            {"type": "text", "text": 42}, {"type": "open_url", "url": ["invalid"]},
            {"type": "ping", "client_port": 4201}, {"type": "discover", "client_port": 0},
            {"type": "mouse", "dx": 3, "dy": -2, "wheel": 4, "btn": 7},
            {"type": "mouse", "btn": 7}, {"type": "mouse", "btn": 0},
            {"type": "text", "text": "hello"}, {"type": "keyboard", "keys": "Ctrl+A"},
            {"type": "open_url", "url": "https://example.invalid"},
            {"type": "system_cmd", "command": "explorer"},
            {"type": "system_cmd", "command": "lock"},
        ]
        for name in STANDARDS:
            with self.subTest(name=name):
                path = self.isolated(name)
                imported = run_receiver(path, importing=True)
                imported.network.socket.assert_not_called()
                imported.network.gethostname.assert_not_called()
                imported.mouse.assert_not_called()
                imported.keyboard.assert_not_called()
                self.assertEqual(imported.events, [])
                result = run_receiver(path, packets)
                self.assertEqual(result.code, 0, result.text)
                self.assertIn("v2.2" if name == LEGACY else "v2.3", result.text)
                result.udp.bind.assert_called_once_with(("0.0.0.0", 8089))
                options = [call(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)]
                if name != LEGACY:
                    options.append(call(socket.SOL_SOCKET, socket.SO_RCVBUF, 65536))
                self.assertEqual(result.udp.setsockopt.call_args_list, options)
                self.assertEqual(result.replies, [
                    (dict(type="pong", name="pc (Windows)", status="ok"), (PEER[0], 4201)),
                    (dict(type="announce", name="pc (Windows)", status="ok"), PEER),
                ])
                self.assertEqual(result.events, [
                    call.mouse.move(3, -2), call.mouse.scroll(0, 4),
                    call.mouse.press("left"), call.mouse.press("right"), call.mouse.press("middle"),
                    call.mouse.release("left"), call.mouse.release("right"), call.mouse.release("middle"),
                    call.keyboard.type("hello"), call.keyboard.press("ctrl"), call.keyboard.press("a"),
                    call.keyboard.release("a"), call.keyboard.release("ctrl"),
                    call.browse("https://example.invalid"), call.spawn("explorer.exe"), call.lock(),
                ])

    def test_benchmark_sessions(self):
        wrapper = self.isolated(WRAPPER)
        missing = run_receiver(wrapper)
        self.assertEqual(missing.code, 1)
        self.assertIn(BENCHMARK, missing.text)
        shutil.copyfile(ROOT / BENCHMARK, wrapper.parent / BENCHMARK)
        movement = {"type": "mouse", "dx": 3}
        for path in (wrapper, self.isolated(BENCHMARK)):
            with self.subTest(script=path.name):
                default = run_receiver(path, [movement])
                default.udp.bind.assert_called_once_with(("0.0.0.0", 8089))
                self.assertEqual(default.events, [call.mouse.move(3, 0)])
                fallback = run_receiver(path, [movement, {"type": "ping"}], backend="missing")
                self.assertEqual(fallback.events, [])
                self.assertEqual(fallback.replies[0][0]["type"], "pong")
                log = self.root / (path.name + ".json")
                result = run_receiver(path, [
                    movement, {"type": "discover"},
                    {"type": "benchmark_ping", "seq": 8, "time": 9991, "client_port": 4201},
                    {"type": "benchmark_start", "session_id": "trial"},
                    {"type": "benchmark_packet", "seq": 0, "time": 9995},
                    {"type": "benchmark_packet", "seq": 2, "time": 9993},
                    {"type": "benchmark_finish"},
                ], ["--headless", "--port", "8888", "--output", str(log)])
                result.udp.bind.assert_called_once_with(("0.0.0.0", 8888))
                self.assertEqual(result.code, 0)
                self.assertEqual(result.events, [])
                announce, pong, ack, finish = result.replies
                self.assertEqual(announce, (dict(type="announce", name="pc (Benchmark PC)",
                                                 benchmark_supported=True, status="ok"), PEER))
                self.assertEqual(pong, (dict(type="benchmark_pong", seq=8, client_time=9991,
                                             server_recv_time=10000, server_send_time=10000),
                                        (PEER[0], 4201)))
                self.assertEqual(ack, (dict(type="benchmark_start_ack", session_id="trial",
                                            status="ready"), PEER))
                summary = finish[0]["summary"]
                self.assertEqual(finish, (dict(type="benchmark_summary", summary=summary), PEER))
                self.assertEqual(summary["session_id"], "trial")
                self.assertEqual(summary["packets_received"], 2)
                self.assertEqual(summary["packets_lost"], 1)
                self.assertEqual(summary["latency"]["avg_ms"], 6)
                self.assertEqual(json.loads(log.read_text()), [summary])

    def test_startup_errors(self):
        for options, messages in [
            (dict(backend="missing"), [sys.executable, "-m pip install pynput"]),
            (dict(backend="failed", system="Darwin"), ["Accessibility", "restart"]),
            (dict(backend="unavailable", system="Linux"), ["backend", "X11"]),
            (dict(bind_error=OSError(errno.EADDRINUSE, "busy")), ["already in use", "8089"]),
            (dict(bind_error=OSError(errno.EACCES, "denied")), ["permission denied", "8089"]),
        ]:
            with self.subTest(options=options):
                result = run_receiver(ROOT / STANDARD, **options)
                self.assertNotEqual(result.code, 0)
                self.assertNotIn("RECEIVER ACTIVE", result.text)
                result.udp.recvfrom.assert_not_called()
                if options.get("backend") != "missing":
                    self.assertNotIn("pip install", result.text)
                for message in messages:
                    self.assertIn(message.lower(), result.text.lower())

    def test_recoverable_startup(self):
        for options, messages in [
            (dict(no_buffer=True), ["Private", "firewall"]),
            (dict(no_route=True), ["LAN", "loopback"]),
            (dict(system="Linux", env={"XDG_SESSION_TYPE": "wayland"}), ["Wayland", "X11"]),
            (dict(system="Linux", env={"WAYLAND_DISPLAY": "wayland-0"}), ["Wayland", "X11"]),
            (dict(system="Linux"), ["X11"]),
        ]:
            with self.subTest(options=options):
                result = run_receiver(ROOT / STANDARD, [{"type": "ping"}], **options)
                self.assertEqual(result.code, 0)
                self.assertEqual(result.replies[0][0]["type"], "pong")
                self.assertNotIn("ENTER THIS IP IN GLIDEPAD APP:  127.0.0.1", result.text)
                for message in messages:
                    self.assertIn(message.lower(), result.text.lower())

    def test_android_payloads(self):
        kotlin = (ROOT / KOTLIN).read_text(encoding="utf-8")
        for filename, prefix, version in [(STANDARD, "", "2.3"), (BENCHMARK, "BENCHMARK_", "1.1")]:
            with self.subTest(filename=filename):
                self.assertIn(f'const val {prefix}RECEIVER_SCRIPT_FILENAME = "{filename}"', kotlin)
                self.assertIn(f'const val {prefix}RECEIVER_SCRIPT_VERSION = "{version}"', kotlin)
                source = embedded("PYTHON_" + prefix + "RECEIVER_SCRIPT")
                canonical = (ROOT / filename).read_text(encoding="utf-8")
                self.assertEqual(syntax(source), syntax(canonical))
                path = self.isolated(filename, source)
                result = run_receiver(path, [{"type": "ping"}])
                self.assertEqual(result.replies[0][0]["type"], "pong")
                path.write_text(source.replace("client_port", "wrong_port"), encoding="utf-8")
                self.assertNotEqual(syntax(path.read_text(encoding="utf-8")), syntax(canonical))

    def test_generator(self):
        for item in (*STANDARDS, BENCHMARK, WRAPPER, KOTLIN, GENERATOR):
            target = self.root / item
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(ROOT / item, target)

        def generate(*args):
            path = str(self.root / GENERATOR)
            with patch.object(sys, "argv", [path, *args]), redirect_stdout(io.StringIO()), \
                    redirect_stderr(io.StringIO()):
                try:
                    runpy.run_path(path, run_name="__main__")
                except SystemExit as exc:
                    return exc.code
                return 0

        def snapshot():
            return {p: (p.read_bytes(), p.stat().st_mtime_ns)
                    for p in self.root.rglob("*") if p.is_file()}

        original = snapshot()
        self.assertEqual(generate("--check"), 0)
        self.assertEqual(snapshot(), original)
        stale = self.root / LEGACY
        stale.write_text("# stale\n", encoding="utf-8")
        changed = snapshot()
        self.assertNotEqual(generate("--check"), 0)
        self.assertEqual(snapshot(), changed)
        for _ in range(2):
            self.assertEqual(generate(), 0)
            for path, (data, _) in original.items():
                self.assertEqual(path.read_text(encoding="utf-8"),
                                 data.decode("utf-8").replace("\r\n", "\n"))
