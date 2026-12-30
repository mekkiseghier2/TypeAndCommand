package github.com.mekkiseghier.TypeAndCommand.win32;

import com.sun.jna.Native;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.W32APIOptions;
import github.com.mekkiseghier.TypeAndCommand.input.KeySender;

public interface User32Extended extends User32 {
    User32Extended INSTANCE = Native.load( "user32", User32Extended.class, W32APIOptions.UNICODE_OPTIONS );

    boolean SetForegroundWindow( HWND hWnd );

    boolean ShowWindow( HWND hWnd, int nCmdShow );

    boolean SetWindowPos( HWND hWnd, HWND hWndInsertAfter, int X, int Y, int cx, int cy, int uFlags );

    WinDef.DWORD SendInput( WinDef.DWORD nInputs, KeySender.INPUT[] pInputs, int cbSize );

    short GetKeyState( int nVirtKey );

    short GetAsyncKeyState( int vKey );

    int GetKeyboardLayoutList( int nBuff, HKL[] lpList );

    int GetWindowThreadProcessId( HWND hWnd, IntByReference lpdwProcessId );

    int MapVirtualKeyExW( int uCode, int uMapType, HKL hkl );

    int ToUnicodeEx( int wVirtKey, int wScanCode, byte[] lpKeyState, char[] pwszBuff, int cchBuff, int wFlags, HKL hkl );

    boolean GetCursorPos( POINT lpPoint );

    LRESULT SendMessageTimeout(
            HWND hWnd, int msg, WPARAM wParam, LPARAM lParam,
            int fuFlags, int uTimeout, DWORDByReference lpdwResult
    );

    HWND GetAncestor( HWND hwnd, int gaFlags );

    boolean IsIconic( HWND hWnd );

    boolean BringWindowToTop( HWND hWnd );

    HWND SetActiveWindow( HWND hWnd );

    boolean AttachThreadInput( WinDef.DWORD idAttach, WinDef.DWORD idAttachTo, boolean fAttach );
}
