import os, sys
sys.path.append(os.path.expanduser('~/.typeandcommand'))
from typeandcommand_tcp_client import TypeAndCommandClient


def _tc_exec(kind, cmd):
    resolve = bmd.scriptapp('Resolve')
    ns = {'resolve': resolve, 'bmd': bmd}
    exec(cmd, ns)
    return str(ns.get('result', ''))


_tc_client = TypeAndCommandClient('resolve', '1.0', lambda fn: fn(), _tc_exec)
_tc_client.start()
