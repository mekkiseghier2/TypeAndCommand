import os, sys, sublime, sublime_plugin
sys.path.append(os.path.expanduser('~/.typeandcommand'))
from typeandcommand_tcp_client import TypeAndCommandClient

_tc_client = None


def _tc_exec(kind, cmd):
    ns = {'sublime': sublime, 'window': sublime.active_window()}
    exec(cmd, ns)
    return str(ns.get('result', ''))


def plugin_loaded():
    global _tc_client
    _tc_client = TypeAndCommandClient('sublime_text', sublime.version(), lambda fn: sublime.set_timeout(fn, 0), _tc_exec, kinds=['python'])
    _tc_client.start()


def plugin_unloaded():
    if _tc_client:
        _tc_client.stop()
