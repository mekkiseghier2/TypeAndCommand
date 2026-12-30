import os, sys, sd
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
_tc_client = None


def _tc_exec(kind, cmd):
    ns = {'sd': sd}
    exec(cmd, ns)
    return str(ns.get('result', ''))


def initializeSDPlugin():
    global _tc_client
    _tc_client = TypeAndCommandClient('adobe substance 3d designer', '1.0', _tc_disp.sig.emit, _tc_exec)
    _tc_client.start()


def uninitializeSDPlugin():
    if _tc_client:
        _tc_client.stop()
