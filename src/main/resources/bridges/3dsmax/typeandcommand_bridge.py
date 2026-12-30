import builtins
import os
import re
import sys
import pymxs

try:
    from PySide6.QtCore import QObject, Signal, Slot, Qt
except ImportError:
    from PySide2.QtCore import QObject, Signal, Slot, Qt

sys.path.append(os.path.expanduser('~/.typeandcommand'))
from typeandcommand_tcp_client import TypeAndCommandClient


class _TcDispatcher(QObject):
    sig = Signal(object)

    def __init__(self):
        super().__init__()
        self.sig.connect(self._run, Qt.QueuedConnection)

    @Slot(object)
    def _run(self, fn):
        fn()


_tc_disp = _TcDispatcher()


def _list_commands():
    rt = pymxs.runtime
    seen = set()
    lines = []
    dirs = []
    for key in ('userMacros', 'macroScripts', 'additionalMacros'):
        try:
            d = rt.getDir(rt.name(key))
            if d and os.path.isdir(d):
                dirs.append(d)
        except Exception:
            pass
    mcr_re = re.compile(
        r'macroScript\s+([A-Za-z0-9_]+)(.*?)\(',
        re.IGNORECASE | re.DOTALL,
    )
    cat_re = re.compile(r'category\s*:\s*"([^"]+)"', re.IGNORECASE)
    btn_re = re.compile(r'buttonText\s*:\s*"([^"]+)"', re.IGNORECASE)
    for d in dirs:
        for root, _, files in os.walk(d):
            for fn in files:
                if not fn.lower().endswith('.mcr'):
                    continue
                try:
                    txt = open(os.path.join(root, fn), 'r', encoding='utf-8', errors='ignore').read()
                except OSError:
                    continue
                for m in mcr_re.finditer(txt):
                    name = m.group(1)
                    hdr = m.group(2)
                    cm = cat_re.search(hdr)
                    if not cm:
                        continue
                    cat = cm.group(1)
                    bm = btn_re.search(hdr)
                    label = (bm.group(1) if bm else name).replace('\t', ' ').replace('\n', ' ').strip()
                    cmd = f'rt.macros.run({cat!r}, {name!r})'
                    if cmd not in seen:
                        seen.add(cmd)
                        lines.append(f'{cat}: {label}\t{cmd}')
    return '\n'.join(lines)


def _tc_exec(kind, cmd):
    if kind == '__list__':
        return _list_commands()
    try:
        ns = {'pymxs': pymxs, 'rt': pymxs.runtime}
        exec(cmd, ns)
        return str(ns.get('result', ''))
    finally:
        try:
            pymxs.runtime.completeRedraw()
        except Exception:
            pass


_tc_client = TypeAndCommandClient('3dsmax', str(pymxs.runtime.maxVersion()[0]), _tc_disp.sig.emit, _tc_exec, kinds=['python'])
builtins._typeandcommand_disp = _tc_disp
builtins._typeandcommand_client = _tc_client
_tc_client.start()
