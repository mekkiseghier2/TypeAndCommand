import os
import queue
import sys
import c4d

sys.path.append(os.path.expanduser('~/.typeandcommand'))
from typeandcommand_tcp_client import TypeAndCommandClient

PLUGIN_MSG_ID = 1063947
_q = queue.Queue()
_client = None


class _TcMessageData(c4d.plugins.MessageData):
    def CoreMessage(self, id, bc):
        if id == PLUGIN_MSG_ID:
            while True:
                try:
                    fn = _q.get_nowait()
                except queue.Empty:
                    break
                fn()
        return True


def _run_on_main(fn):
    _q.put(fn)
    c4d.SpecialEventAdd(PLUGIN_MSG_ID)


def _list_commands():
    lines = []
    try:
        for plug in c4d.plugins.FilterPluginList(c4d.PLUGINTYPE_COMMAND, True):
            cid = plug.GetID()
            name = (plug.GetName() or '').replace('\t', ' ').replace('\n', ' ').strip()
            if name:
                lines.append(f'{name}\tc4d.CallCommand({cid})')
    except Exception:
        pass
    return '\n'.join(lines)


def _handle_command(kind, cmd):
    if kind == '__list__':
        return _list_commands()
    doc = c4d.documents.GetActiveDocument()
    ns = {'c4d': c4d, 'doc': doc}
    exec(cmd, ns)
    c4d.EventAdd()
    return str(ns.get('result', 'OK'))


def _start_client():
    global _client
    if _client is not None:
        return
    try:
        c4d.plugins.RegisterMessagePlugin(
            PLUGIN_MSG_ID,
            'Type & Command Bridge',
            c4d.PLUGINFLAG_HIDEPLUGINMENU,
            _TcMessageData(),
        )
    except Exception:
        pass
    _client = TypeAndCommandClient(
        'cinema 4d',
        str(c4d.GetC4DVersion()),
        _run_on_main,
        _handle_command,
        kinds=['python'],
    )
    _client.start()


def PluginMessage(id, data):
    global _client
    if id in (c4d.C4DPL_STARTACTIVITY, c4d.C4DPL_PROGRAM_STARTED):
        _start_client()
        return True
    if id == c4d.C4DPL_ENDACTIVITY:
        if _client is not None:
            _client.stop()
            _client = None
        return True
    return False
