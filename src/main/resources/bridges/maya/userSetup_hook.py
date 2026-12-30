import os
import sys
import maya.cmds as cmds
import maya.mel as mel
import maya.utils as mutils

sys.path.append(os.path.expanduser('~/.typeandcommand'))
from typeandcommand_tcp_client import TypeAndCommandClient


def _list_commands():
    lines = []
    for name in (cmds.runTimeCommand(q=True, commandArray=True) or []):
        label = name
        try:
            ann = cmds.runTimeCommand(name, q=True, annotation=True) or ''
            if ann.strip():
                label = ann.strip()
        except Exception:
            pass
        label = label.replace('\t', ' ').replace('\n', ' ').strip()
        lines.append(f'{label}\tmel.eval({(name + ";")!r})')
    return '\n'.join(lines)


def _tc_exec(kind, cmd):
    if kind == '__list__':
        return _list_commands()
    ns = {'cmds': cmds, 'mel': mel}
    exec(cmd, ns)
    return str(ns.get('result', ''))


_tc_client = TypeAndCommandClient('maya', str(cmds.about(version=True)), mutils.executeDeferred, _tc_exec, kinds=['python'])
_tc_client.start()
