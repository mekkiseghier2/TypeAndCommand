import os
import socket
import struct
import threading
import time


class TypeAndCommandClient:
    def __init__(self, app_name, app_version, run_on_main, handle_command, use_exe_lookup=False, kinds=None):
        self.app_name = app_name
        self.app_version = str(app_version)
        self.run_on_main = run_on_main
        self.handle_command = handle_command
        self.use_exe_lookup = bool(use_exe_lookup)
        self.kinds = [str(k).strip() for k in (kinds or []) if str(k).strip()]
        self._running = False
        self._sock = None
        self._send_lock = threading.Lock()

    def start(self):
        if self._running:
            return
        self._running = True
        t = threading.Thread(target=self._loop, name="typeandcommand-client", daemon=True)
        t.start()

    def stop(self):
        self._running = False
        self._close_sock()

    def _close_sock(self):
        s = self._sock
        self._sock = None
        if s:
            try:
                s.close()
            except Exception:
                pass

    def _read_connection_info(self):
        conn_file = os.path.join(os.path.expanduser("~"), ".typeandcommand", "connection.txt")
        if not os.path.exists(conn_file):
            return None
        with open(conn_file, "r", encoding="utf-8") as f:
            lines = [line.strip() for line in f.readlines()]
        if len(lines) < 2 or not lines[0].isdigit() or not lines[1]:
            return None
        return int(lines[0]), lines[1]

    def _send_frame(self, text):
        data = text.encode("utf-8")
        header = struct.pack(">I", len(data))
        with self._send_lock:
            if self._sock:
                self._sock.sendall(header + data)

    def _recv_exact(self, n):
        buf = bytearray()
        while len(buf) < n:
            chunk = self._sock.recv(n - len(buf))
            if not chunk:
                raise ConnectionError("Socket closed")
            buf.extend(chunk)
        return bytes(buf)

    def _recv_frame(self):
        header = self._recv_exact(4)
        (length,) = struct.unpack(">I", header)
        if length < 0 or length > 1_000_000:
            raise ValueError("Invalid frame length")
        return self._recv_exact(length).decode("utf-8")

    def _loop(self):
        while self._running:
            info = self._read_connection_info()
            if not info:
                time.sleep(2.0)
                continue
            port, token = info
            try:
                s = socket.create_connection(("127.0.0.1", port), timeout=5.0)
                s.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
                self._sock = s
                pid = 0 if self.use_exe_lookup else os.getpid()
                hello = f"HELLO\t{token}\t{pid}\t{self.app_name}\t{self.app_version}"
                self._send_frame(hello)
                reply = self._recv_frame()
                if reply == "SHUTDOWN":
                    self.stop()
                    if self.use_exe_lookup:
                        os._exit(0)
                    return
                if reply != "OK":
                    self._close_sock()
                    time.sleep(3.0)
                    continue
                if self.kinds:
                    self._send_frame("KINDS\t" + ",".join(self.kinds))
                s.settimeout(None)
                while self._running:
                    msg = self._recv_frame()
                    if msg == "SHUTDOWN":
                        self.stop()
                        if self.use_exe_lookup:
                            os._exit(0)
                        return
                    parts = msg.split("\t", 3)
                    if len(parts) == 4 and parts[0] == "RUN":
                        _, cmd_id, kind, command = parts
                        self._dispatch(cmd_id, kind, command)
            except Exception:
                self._close_sock()
                time.sleep(2.0)

    def _dispatch(self, cmd_id, kind, command):
        def task():
            try:
                res = self.handle_command(kind, command)
                if isinstance(res, dict) and res.get("ok") is False:
                    err = str(res.get("error") or res.get("message") or "Command failed")
                    self._send_frame(f"RESULT\t{cmd_id}\tERROR\t{err}")
                else:
                    msg = "" if res is None else str(res)
                    self._send_frame(f"RESULT\t{cmd_id}\tOK\t{msg}")
            except Exception as e:
                err = f"{type(e).__name__}: {e}"
                self._send_frame(f"RESULT\t{cmd_id}\tERROR\t{err}")

        try:
            self.run_on_main(task)
        except Exception as e:
            self._send_frame(f"RESULT\t{cmd_id}\tERROR\tDispatch failed: {e}")
