import os
import sys
import FreeCAD
import FreeCADGui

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


def _tc_exec(kind, cmd):
    if kind == '__list__':
        lines = []
        for name in sorted(FreeCADGui.listCommands()):
            label = name
            try:
                c = FreeCADGui.getCommand(name)
                if c and hasattr(c, 'getMenuText'):
                    t = c.getMenuText()
                    if t:
                        label = t
            except Exception:
                pass
            label = label.replace('&', '').replace('\t', ' ').replace('\n', ' ').strip()
            lines.append(f'{label}\tFreeCADGui.runCommand({name!r})')
        return '\n'.join(lines)
    ns = {'FreeCAD': FreeCAD, 'FreeCADGui': FreeCADGui}
    exec(cmd, ns)
    return str(ns.get('result', ''))


_tc_client = TypeAndCommandClient('freecad', '.'.join(FreeCAD.Version()[:3]), _tc_disp.sig.emit, _tc_exec, kinds=['python'])
_tc_client.start()
