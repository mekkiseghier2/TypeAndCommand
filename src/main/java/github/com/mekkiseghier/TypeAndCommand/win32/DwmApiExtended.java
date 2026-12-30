package github.com.mekkiseghier.TypeAndCommand.win32;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinNT.HRESULT;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;

/**
 * Minimal JNA binding for DWM window attribute queries (e.g. detecting cloaked UWP/virtual-desktop windows).
 */
public interface DwmApiExtended extends StdCallLibrary {
    int DWMWA_EXTENDED_FRAME_BOUNDS = 9;
    int DWMWA_CLOAKED = 14;

    DwmApiExtended INSTANCE = Native.load( "dwmapi", DwmApiExtended.class, W32APIOptions.DEFAULT_OPTIONS );

    HRESULT DwmGetWindowAttribute( HWND hwnd, int dwAttribute, Pointer pvAttribute, int cbAttribute );
}
