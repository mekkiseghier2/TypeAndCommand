import os, sys, nuke
sys.path.append(os.path.expanduser('~/.typeandcommand'))
from typeandcommand_tcp_client import TypeAndCommandClient


def _tc_main(fn):
    nuke.executeInMainThread(fn)


def _tc_exec(kind, cmd):
    ns = {'nuke': nuke}
    exec(cmd, ns)
    return str(ns.get('result', ''))


if nuke.GUI:
    _tc_client = TypeAndCommandClient('nuke', nuke.NUKE_VERSION_STRING, _tc_main, _tc_exec, kinds=['python'])
    _tc_client.start()
