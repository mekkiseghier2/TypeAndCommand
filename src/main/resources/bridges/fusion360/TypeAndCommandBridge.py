import os, sys, queue
import adsk.core, adsk.fusion
sys.path.append(os.path.expanduser('~/.typeandcommand'))
from typeandcommand_tcp_client import TypeAndCommandClient

_app = None
_client = None
_custom_event = None
_handlers = []
_q = queue.Queue()


class _EvtHandler(adsk.core.CustomEventHandler):
    def notify(self, args):
        while not _q.empty():
            _q.get_nowait()()


def _tc_main(fn):
    _q.put(fn)
    if _app and _custom_event:
        _app.fireCustomEvent('TypeAndCommandMainExec')


def _tc_exec(kind, cmd):
    ns = {'adsk': adsk, 'app': _app}
    exec(cmd, ns)
    return str(ns.get('result', ''))


def run(context):
    global _app, _client, _custom_event
    _app = adsk.core.Application.get()
    _custom_event = _app.registerCustomEvent('TypeAndCommandMainExec')
    h = _EvtHandler()
    _custom_event.add(h)
    _handlers.append(h)
    _client = TypeAndCommandClient('fusion360', _app.version, _tc_main, _tc_exec)
    _client.start()


def stop(context):
    if _client:
        _client.stop()
