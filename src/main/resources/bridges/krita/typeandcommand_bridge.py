import os
import sys
from krita import Krita, Extension
from PyQt5.QtCore import QObject, pyqtSignal, pyqtSlot, Qt

sys.path.append(os.path.expanduser('~/.typeandcommand'))
from typeandcommand_tcp_client import TypeAndCommandClient


class _TcDispatcher(QObject):
    sig = pyqtSignal(object)

    def __init__(self):
        super().__init__()
        self.sig.connect(self._run, Qt.QueuedConnection)

    @pyqtSlot(object)
    def _run(self, fn):
        fn()


class TypeAndCommandExtension(Extension):
    def __init__(self, parent):
        super().__init__(parent)
        self._disp = _TcDispatcher()
        self._client = TypeAndCommandClient('krita', Krita.instance().version(), self._disp.sig.emit, self._exec, kinds=['python'])

    def setup(self):
        self._client.start()

    def createActions(self, window):
        pass

    def _exec(self, kind, cmd):
        app = Krita.instance()
        if kind == '__list__':
            lines = []
            for act in app.actions():
                oid = (act.objectName() or '').strip()
                if not oid:
                    continue
                label = (act.text() or oid).replace('&', '').replace('\t', ' ').replace('\n', ' ').strip()
                lines.append(f'{label}\tapp.action({oid!r}).trigger()')
            return '\n'.join(lines)
        ns = {'Krita': Krita, 'app': app}
        exec(cmd, ns)
        return str(ns.get('result', ''))


Krita.instance().addExtension(TypeAndCommandExtension(Krita.instance()))
