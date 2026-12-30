package github.com.mekkiseghier.TypeAndCommand.input;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.WinDef.HKL;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.LPARAM;
import com.sun.jna.platform.win32.WinDef.WPARAM;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;

import java.util.Objects;

/**
 * Switches the foreground Windows application's input layout via WM_INPUTLANGCHANGEREQUEST.
 */
public final class LayoutSwitcher {
    private static final int WM_INPUTLANGCHANGEREQUEST = 0x0050;
    private final Win32Bridge win32Bridge;

    public LayoutSwitcher( Win32Bridge win32Bridge ) {
        this.win32Bridge = Objects.requireNonNull( win32Bridge, "win32Bridge" );
    }

    public void setForegroundWindowLayout( HKL hkl ) {
        if ( hkl == null || hkl.getPointer() == null ) {
            return;
        }
        HWND target = win32Bridge.getUser32().GetForegroundWindow();
        if ( target == null || !win32Bridge.isWindowAlive( target ) ) {
            target = win32Bridge.getUnderlayingHwnd();
        }
        if ( target == null || !win32Bridge.isWindowAlive( target ) ) {
            return;
        }
        long hklValue = Pointer.nativeValue( hkl.getPointer() );
        win32Bridge.getUser32().PostMessage(
                target,
                WM_INPUTLANGCHANGEREQUEST,
                new WPARAM( 0 ),
                new LPARAM( hklValue )
        );
    }
}
