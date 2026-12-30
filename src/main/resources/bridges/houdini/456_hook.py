import os
import sys
import hou
import hdefereval

sys.path.append(os.path.expanduser('~/.typeandcommand'))
from typeandcommand_tcp_client import TypeAndCommandClient


def _list_commands():
    out, _ = hou.hscript('help')
    lines = []
    for line in out.splitlines():
        for tok in line.split():
            tok = tok.strip()
            if tok and tok.isidentifier():
                lines.append(f'{tok}\thou.hscript({tok!r})')
    return '\n'.join(lines)


def _tc_exec(kind, cmd):
    if kind == '__list__':
        return _list_commands()
    ns = {'hou': hou}
    exec(cmd, ns)
    return str(ns.get('result', ''))


_tc_client = TypeAndCommandClient('houdini', hou.applicationVersionString(), hdefereval.executeDeferred, _tc_exec, kinds=['python'])
_tc_client.start()
