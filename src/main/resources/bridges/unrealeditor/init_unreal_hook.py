import os, sys, queue, unreal
sys.path.append(os.path.expanduser('~/.typeandcommand'))
from typeandcommand_tcp_client import TypeAndCommandClient

_tc_q = queue.Queue()


def _tc_tick(_dt):
    while not _tc_q.empty():
        _tc_q.get_nowait()()


def _tc_exec(kind, cmd):
    ns = {'unreal': unreal}
    exec(cmd, ns)
    return str(ns.get('result', ''))


unreal.register_slate_post_tick_callback(_tc_tick)
_tc_client = TypeAndCommandClient('unrealeditor', unreal.SystemLibrary.get_engine_version(), _tc_q.put, _tc_exec, kinds=['python'])
_tc_client.start()
