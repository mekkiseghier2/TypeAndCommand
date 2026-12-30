import os
import sys
import bpy

sys.path.append(os.path.expanduser('~/.typeandcommand'))
from typeandcommand_tcp_client import TypeAndCommandClient


def _tc_main(fn):
    bpy.app.timers.register(lambda: (fn(), None)[1], first_interval=0.0)


def _list_commands():
    lines = []
    for mod_name in sorted(dir(bpy.ops)):
        if mod_name.startswith('_'):
            continue
        mod = getattr(bpy.ops, mod_name, None)
        if mod is None:
            continue
        for op_name in sorted(dir(mod)):
            if op_name.startswith('_'):
                continue
            label = op_name.replace('_', ' ').title()
            try:
                op = getattr(mod, op_name)
                rna = op.get_rna_type()
                if rna and getattr(rna, 'name', None):
                    label = rna.name
            except Exception:
                pass
            label = label.replace('\t', ' ').replace('\n', ' ').strip()
            lines.append(f'{label}\tbpy.ops.{mod_name}.{op_name}()')
    return '\n'.join(lines)


def _tc_exec(kind, cmd):
    if kind == '__list__':
        return _list_commands()
    ns = {'bpy': bpy}
    exec(cmd, ns)
    return str(ns.get('result', ''))


_tc_client = TypeAndCommandClient('blender', bpy.app.version_string, _tc_main, _tc_exec, kinds=['python'])
_tc_client.start()
