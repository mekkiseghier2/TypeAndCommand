package github.com.mekkiseghier.TypeAndCommand.win32;

import com.sun.jna.Pointer;

public interface WinUser extends com.sun.jna.platform.win32.WinUser {
    int EVENT_SYSTEM_FOREGROUND = 0x0003;
    int EVENT_SYSTEM_DIALOGSTART = 0x0010;
    int EVENT_SYSTEM_MINIMIZESTART = 0x0016;
    int EVENT_SYSTEM_MINIMIZEEND = 0x0017;
    int EVENT_OBJECT_SHOW = 0x8002;
    int EVENT_OBJECT_REORDER = 0x8004;
    int EVENT_MIN = 0x0001;
    int EVENT_MAX = 0x7FFFFFFF;
    int WINEVENT_OUTOFCONTEXT = 0x0000;

    int WS_EX_TOPMOST = 0x00000008;
    int WS_EX_TOOLWINDOW = 0x00000080;
    int WS_EX_APPWINDOW = 0x00040000;
    int WS_EX_NOACTIVATE = 0x08000000;

    int SW_HIDE = 0;
    int SW_SHOW = 5;
    int SW_SHOWNA = 8;

    HWND HWND_TOPMOST = new HWND( new Pointer( -1 ) );
    HWND HWND_NOTOPMOST = new HWND( new Pointer( -2 ) );
    HWND HWND_TOP = new HWND( new Pointer( 0 ) );
}
