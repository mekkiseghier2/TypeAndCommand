import os, sys, mset
sys.path.append(os.path.expanduser('~/.typeandcommand'))
from typeandcommand_tcp_client import TypeAndCommandClient


def _tc_exec(kind, cmd):
    ns = {'mset': mset}
    exec(cmd, ns)
    return str(ns.get('result', ''))


_tc_client = TypeAndCommandClient('toolbag', str(mset.getToolbagVersion()), lambda fn: fn(), _tc_exec)
_tc_client.start()
