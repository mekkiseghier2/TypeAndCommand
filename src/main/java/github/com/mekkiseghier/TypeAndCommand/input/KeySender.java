package github.com.mekkiseghier.TypeAndCommand.input;

import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.Union;
import com.sun.jna.platform.win32.WinDef.DWORD;
import com.sun.jna.platform.win32.WinDef.HKL;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.LONG;
import com.sun.jna.platform.win32.WinDef.WORD;
import github.com.mekkiseghier.TypeAndCommand.licensing.LicenseManager;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.application.Platform;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Instance-based Win32 SendInput scan code injector and keyboard layout character resolver.
 */
public final class KeySender {
    // ── Number row ─────────────────────────────────────────────────────────
    public static final ScanCodeEntry SC_1 = new ScanCodeEntry( 0x02, false );
    public static final ScanCodeEntry SC_2 = new ScanCodeEntry( 0x03, false );
    public static final ScanCodeEntry SC_3 = new ScanCodeEntry( 0x04, false );
    public static final ScanCodeEntry SC_4 = new ScanCodeEntry( 0x05, false );
    public static final ScanCodeEntry SC_5 = new ScanCodeEntry( 0x06, false );
    public static final ScanCodeEntry SC_6 = new ScanCodeEntry( 0x07, false );
    public static final ScanCodeEntry SC_7 = new ScanCodeEntry( 0x08, false );
    public static final ScanCodeEntry SC_8 = new ScanCodeEntry( 0x09, false );
    public static final ScanCodeEntry SC_9 = new ScanCodeEntry( 0x0A, false );
    public static final ScanCodeEntry SC_0 = new ScanCodeEntry( 0x0B, false );
    public static final ScanCodeEntry SC_MINUS = new ScanCodeEntry( 0x0C, false );
    public static final ScanCodeEntry SC_EQUALS = new ScanCodeEntry( 0x0D, false );

    // ── Q row ──────────────────────────────────────────────────────────────
    public static final ScanCodeEntry SC_Q = new ScanCodeEntry( 0x10, false );
    public static final ScanCodeEntry SC_W = new ScanCodeEntry( 0x11, false );
    public static final ScanCodeEntry SC_E = new ScanCodeEntry( 0x12, false );
    public static final ScanCodeEntry SC_R = new ScanCodeEntry( 0x13, false );
    public static final ScanCodeEntry SC_T = new ScanCodeEntry( 0x14, false );
    public static final ScanCodeEntry SC_Y = new ScanCodeEntry( 0x15, false );
    public static final ScanCodeEntry SC_U = new ScanCodeEntry( 0x16, false );
    public static final ScanCodeEntry SC_I = new ScanCodeEntry( 0x17, false );
    public static final ScanCodeEntry SC_O = new ScanCodeEntry( 0x18, false );
    public static final ScanCodeEntry SC_P = new ScanCodeEntry( 0x19, false );
    public static final ScanCodeEntry SC_LBRACKET = new ScanCodeEntry( 0x1A, false );
    public static final ScanCodeEntry SC_RBRACKET = new ScanCodeEntry( 0x1B, false );

    // ── A row ──────────────────────────────────────────────────────────────
    public static final ScanCodeEntry SC_A = new ScanCodeEntry( 0x1E, false );
    public static final ScanCodeEntry SC_S = new ScanCodeEntry( 0x1F, false );
    public static final ScanCodeEntry SC_D = new ScanCodeEntry( 0x20, false );
    public static final ScanCodeEntry SC_F = new ScanCodeEntry( 0x21, false );
    public static final ScanCodeEntry SC_G = new ScanCodeEntry( 0x22, false );
    public static final ScanCodeEntry SC_H = new ScanCodeEntry( 0x23, false );
    public static final ScanCodeEntry SC_J = new ScanCodeEntry( 0x24, false );
    public static final ScanCodeEntry SC_K = new ScanCodeEntry( 0x25, false );
    public static final ScanCodeEntry SC_L = new ScanCodeEntry( 0x26, false );
    public static final ScanCodeEntry SC_SEMICOLON = new ScanCodeEntry( 0x27, false );
    public static final ScanCodeEntry SC_APOSTROPHE = new ScanCodeEntry( 0x28, false );
    public static final ScanCodeEntry SC_BACKSLASH = new ScanCodeEntry( 0x2B, false );

    // ── Z row ──────────────────────────────────────────────────────────────
    public static final ScanCodeEntry SC_Z = new ScanCodeEntry( 0x2C, false );
    public static final ScanCodeEntry SC_X = new ScanCodeEntry( 0x2D, false );
    public static final ScanCodeEntry SC_C = new ScanCodeEntry( 0x2E, false );
    public static final ScanCodeEntry SC_V = new ScanCodeEntry( 0x2F, false );
    public static final ScanCodeEntry SC_B = new ScanCodeEntry( 0x30, false );
    public static final ScanCodeEntry SC_N = new ScanCodeEntry( 0x31, false );
    public static final ScanCodeEntry SC_M = new ScanCodeEntry( 0x32, false );
    public static final ScanCodeEntry SC_FR = new ScanCodeEntry( 0x56, false );
    public static final ScanCodeEntry SC_COMMA = new ScanCodeEntry( 0x33, false );
    public static final ScanCodeEntry SC_PERIOD = new ScanCodeEntry( 0x34, false );
    public static final ScanCodeEntry SC_SLASH = new ScanCodeEntry( 0x35, false );

    // ── Control keys ───────────────────────────────────────────────────────
    public static final ScanCodeEntry SC_ESCAPE = new ScanCodeEntry( 0x01, false );
    public static final ScanCodeEntry SC_BACKSPACE = new ScanCodeEntry( 0x0E, false );
    public static final ScanCodeEntry SC_TAB = new ScanCodeEntry( 0x0F, false );
    public static final ScanCodeEntry SC_ENTER = new ScanCodeEntry( 0x1C, false );
    public static final ScanCodeEntry SC_SPACE = new ScanCodeEntry( 0x39, false );
    public static final ScanCodeEntry SC_CAPS_LOCK = new ScanCodeEntry( 0x3A, false );
    public static final ScanCodeEntry SC_LSHIFT = new ScanCodeEntry( 0x2A, false );
    public static final ScanCodeEntry SC_RSHIFT = new ScanCodeEntry( 0x36, false );
    public static final ScanCodeEntry SC_LCTRL = new ScanCodeEntry( 0x1D, false );
    public static final ScanCodeEntry SC_LALT = new ScanCodeEntry( 0x38, false );
    public static final ScanCodeEntry SC_PRINTSCREEN = new ScanCodeEntry( 0x37, true );
    public static final ScanCodeEntry SC_GRAVE = new ScanCodeEntry( 0x29, false );

    // ── Function keys ──────────────────────────────────────────────────────
    public static final ScanCodeEntry SC_F1 = new ScanCodeEntry( 0x3B, false );
    public static final ScanCodeEntry SC_F2 = new ScanCodeEntry( 0x3C, false );
    public static final ScanCodeEntry SC_F3 = new ScanCodeEntry( 0x3D, false );
    public static final ScanCodeEntry SC_F4 = new ScanCodeEntry( 0x3E, false );
    public static final ScanCodeEntry SC_F5 = new ScanCodeEntry( 0x3F, false );
    public static final ScanCodeEntry SC_F6 = new ScanCodeEntry( 0x40, false );
    public static final ScanCodeEntry SC_F7 = new ScanCodeEntry( 0x41, false );
    public static final ScanCodeEntry SC_F8 = new ScanCodeEntry( 0x42, false );
    public static final ScanCodeEntry SC_F9 = new ScanCodeEntry( 0x43, false );
    public static final ScanCodeEntry SC_F10 = new ScanCodeEntry( 0x44, false );
    public static final ScanCodeEntry SC_F11 = new ScanCodeEntry( 0x57, false );
    public static final ScanCodeEntry SC_F12 = new ScanCodeEntry( 0x58, false );

    // ── Extended keys ──────────────────────────────────────────────────────
    public static final ScanCodeEntry SC_INSERT = new ScanCodeEntry( 0x52, true );
    public static final ScanCodeEntry SC_DELETE = new ScanCodeEntry( 0x53, true );
    public static final ScanCodeEntry SC_HOME = new ScanCodeEntry( 0x47, true );
    public static final ScanCodeEntry SC_END = new ScanCodeEntry( 0x4F, true );
    public static final ScanCodeEntry SC_PAGE_UP = new ScanCodeEntry( 0x49, true );
    public static final ScanCodeEntry SC_PAGE_DOWN = new ScanCodeEntry( 0x51, true );
    public static final ScanCodeEntry SC_LEFT = new ScanCodeEntry( 0x4B, true );
    public static final ScanCodeEntry SC_RIGHT = new ScanCodeEntry( 0x4D, true );
    public static final ScanCodeEntry SC_UP = new ScanCodeEntry( 0x48, true );
    public static final ScanCodeEntry SC_DOWN = new ScanCodeEntry( 0x50, true );
    public static final ScanCodeEntry SC_RCTRL = new ScanCodeEntry( 0x1D, true );
    public static final ScanCodeEntry SC_RALT = new ScanCodeEntry( 0x38, true );

    // ── Numpad ─────────────────────────────────────────────────────────────
    public static final ScanCodeEntry SC_NUMPAD_0 = new ScanCodeEntry( 0x52, false );
    public static final ScanCodeEntry SC_NUMPAD_1 = new ScanCodeEntry( 0x4F, false );
    public static final ScanCodeEntry SC_NUMPAD_2 = new ScanCodeEntry( 0x50, false );
    public static final ScanCodeEntry SC_NUMPAD_3 = new ScanCodeEntry( 0x51, false );
    public static final ScanCodeEntry SC_NUMPAD_4 = new ScanCodeEntry( 0x4B, false );
    public static final ScanCodeEntry SC_NUMPAD_5 = new ScanCodeEntry( 0x4C, false );
    public static final ScanCodeEntry SC_NUMPAD_6 = new ScanCodeEntry( 0x4D, false );
    public static final ScanCodeEntry SC_NUMPAD_7 = new ScanCodeEntry( 0x47, false );
    public static final ScanCodeEntry SC_NUMPAD_8 = new ScanCodeEntry( 0x48, false );
    public static final ScanCodeEntry SC_NUMPAD_9 = new ScanCodeEntry( 0x49, false );
    public static final ScanCodeEntry SC_NUMPAD_DOT = new ScanCodeEntry( 0x53, false );
    public static final ScanCodeEntry SC_NUMPAD_ADD = new ScanCodeEntry( 0x4E, false );
    public static final ScanCodeEntry SC_NUMPAD_SUB = new ScanCodeEntry( 0x4A, false );
    public static final ScanCodeEntry SC_NUMPAD_MUL = new ScanCodeEntry( 0x37, false );
    public static final ScanCodeEntry SC_NUMPAD_DIV = new ScanCodeEntry( 0x35, true );
    public static final ScanCodeEntry SC_NUMPAD_ENTER = new ScanCodeEntry( 0x1C, true );
    public static final ScanCodeEntry SC_NUM_LOCK = new ScanCodeEntry( 0x45, false );

    public static final ScanCodeEntry SC_LWIN = new ScanCodeEntry( 0x5B, true );
    public static final ScanCodeEntry SC_RWIN = new ScanCodeEntry( 0x5C, true );
    public static final ScanCodeEntry SC_BACKTICK = new ScanCodeEntry( 0x29, false );
    public static final ScanCodeEntry SC_APP = new ScanCodeEntry( 0x5D, true );

    private static final int KEYEVENTF_EXTENDEDKEY = 0x0001;
    private static final int KEYEVENTF_KEYUP = 0x0002;
    private static final int KEYEVENTF_SCANCODE = 0x0008;

    private final Win32Bridge win32Bridge;
    private final Set<ScanCodeEntry> pressedByUs = ConcurrentHashMap.newKeySet();
    private final Object toUnicodeLock = new Object();
    private final ExecutorService shortcutExecutor = Executors.newSingleThreadExecutor( r -> {
    Thread t = new Thread( r, "keysender-shortcuts" );
    t.setDaemon( true );
    return t;
    } );
    private final AtomicInteger pendingShortcuts = new AtomicInteger( 0 );
    private volatile boolean lastSendBlocked = false;

    public KeySender( Win32Bridge win32Bridge ) {
        this.win32Bridge = Objects.requireNonNull( win32Bridge, "win32Bridge" );
    }

    public boolean isLastSendBlocked() {
        return lastSendBlocked;
    }

    public void shutdown() {
        disableModifiers();
        shortcutExecutor.shutdownNow();
    }

    public void typeKey( ScanCodeEntry scanCode ) {
        if ( !LicenseManager.getInstance().isAllowed() || scanCode == null || scanCode.sc() < 0 ) {
            return;
        }
        pressScanCode( scanCode );
        releaseScanCode( scanCode );
        disableModifiers();
    }

    public void typeKeyKeepAlt( ScanCodeEntry scanCode ) {
        if ( !LicenseManager.getInstance().isAllowed() || scanCode == null || scanCode.sc() < 0 ) {
            return;
        }
        pressScanCode( scanCode );
        releaseScanCode( scanCode );
        disableModifiersNonAlt();
    }

    public void typeNumKey( ScanCodeEntry scanCode ) {
        typeKeyKeepAlt( scanCode );
    }

    public void disableModifiers() {
        for ( ScanCodeEntry sc : List.of( SC_LCTRL, SC_LALT, SC_LWIN, SC_LSHIFT, SC_RCTRL, SC_RALT, SC_RWIN, SC_RSHIFT ) ) {
            if ( pressedByUs.contains( sc ) ) {
                releaseScanCode( sc );
            }
        }
    }

    public void disableModifiersNonAlt() {
        for ( ScanCodeEntry sc : List.of( SC_LCTRL, SC_LWIN, SC_LSHIFT, SC_RCTRL, SC_RWIN, SC_RSHIFT ) ) {
            if ( pressedByUs.contains( sc ) ) {
                releaseScanCode( sc );
            }
        }
    }

    public void typeShortcut( ScanCodeEntry main, ScanCodeEntry... mods ) {
        typeShortcut( new Shortcut( main, mods ) );
    }

    private static void delay( int ms ) {
        try {
            Thread.sleep( ms );
        }
        catch ( InterruptedException e ) {
            Thread.currentThread().interrupt();
        }
    }

    public void typeShortcut( Shortcut shortcut ) {
        if ( !LicenseManager.getInstance().isAllowed() || shortcut == null ) {
            return;
        }
        if ( Platform.isFxApplicationThread() ) {
            if ( pendingShortcuts.get() >= 2 ) {
                return;
            }
            pendingShortcuts.incrementAndGet();
            shortcutExecutor.submit( () -> {
            try {
                typeShortcutBlocking( shortcut );
            }
            finally {
                pendingShortcuts.decrementAndGet();
            }
            } );
            return;
        }
        typeShortcutBlocking( shortcut );
    }

    private void typeShortcutBlocking( Shortcut shortcut ) {
        if ( !LicenseManager.getInstance().isAllowed() || shortcut == null ) {
            return;
        }
        try {
            if ( shortcut.mods != null ) {
                for ( ScanCodeEntry mod : shortcut.mods ) {
                    if ( mod != null && mod.sc() >= 0 ) {
                        pressScanCode( mod );
                    }
                }
            }
            delay( 15 );
            if ( shortcut.main != null && shortcut.main.sc() >= 0 ) {
                pressScanCode( shortcut.main );
                releaseScanCode( shortcut.main );
            }
            delay( 15 );
        }
        finally {
            if ( shortcut.mods != null ) {
                for ( ScanCodeEntry mod : shortcut.mods ) {
                    if ( mod != null && mod.sc() >= 0 ) {
                        releaseScanCode( mod );
                    }
                }
            }
            disableModifiers();
        }
        delay( 10 );
    }

    public HKL getForegroundLayout() {
        HWND fgWindow = win32Bridge.getUser32().GetForegroundWindow();
        if ( fgWindow == null ) {
            return null;
        }
        int threadId = win32Bridge.getUser32().GetWindowThreadProcessId( fgWindow, null );
        if ( threadId == 0 ) {
            return null;
        }
        return win32Bridge.getUser32().GetKeyboardLayout( threadId );
    }

    public String getKeyPrimaryChar( ScanCodeEntry scanCodeEntry, HKL hkl ) {
        return getKeyChar( scanCodeEntry, false, hkl );
    }

    public String getKeySecondaryChar( ScanCodeEntry scanCodeEntry, HKL hkl ) {
        return getKeyChar( scanCodeEntry, true, hkl );
    }

    private void clearDeadKeyBuffer( char[] buf, HKL hkl ) {
        byte[] empty = new byte[ 256 ];
        int r = win32Bridge.getUser32().ToUnicodeEx( 0x20, 0x39, empty, buf, buf.length, 0, hkl );
        if ( r < 0 ) {
            win32Bridge.getUser32().ToUnicodeEx( 0x20, 0x39, empty, buf, buf.length, 0, hkl );
        }
    }

    public String getKeyTertiaryChar( ScanCodeEntry scanCodeEntry, HKL hkl ) {
        if ( scanCodeEntry == null || hkl == null ) {
            return "";
        }
        synchronized ( toUnicodeLock ) {
            int vk = win32Bridge.getUser32().MapVirtualKeyExW( scanCodeEntry.sc(), 1, hkl );
            if ( vk == 0 ) {
                return "";
            }

            byte[] keyState = new byte[ 256 ];
            keyState[ 0x11 ] = (byte) 0x80; // VK_CONTROL
            keyState[ 0x12 ] = (byte) 0x80; // VK_MENU (AltGr = Ctrl+Alt)

            char[] buf = new char[ 8 ];
            clearDeadKeyBuffer( buf, hkl );

            int result = win32Bridge.getUser32().ToUnicodeEx(
                    vk, scanCodeEntry.sc(), keyState, buf, buf.length, 0, hkl
            );
            if ( result == 0 ) {
                return "";
            }
            if ( result < 0 ) {
                clearDeadKeyBuffer( buf, hkl );
            }
            int len = Math.min( Math.abs( result ), buf.length );
            String raw = new String( buf, 0, len );
            return Normalizer.normalize( raw, Normalizer.Form.NFC );
        }
    }

    private String getKeyChar( ScanCodeEntry scanCodeEntry, boolean shifted, HKL hkl ) {
        if ( scanCodeEntry == null || hkl == null ) {
            return "";
        }
        synchronized ( toUnicodeLock ) {
            int vk = win32Bridge.getUser32().MapVirtualKeyExW( scanCodeEntry.sc(), 1, hkl );
            if ( vk == 0 ) {
                return "";
            }

            byte[] keyState = new byte[ 256 ];
            if ( shifted ) {
                keyState[ 0x10 ] = (byte) 0x80;
            }

            char[] buf = new char[ 8 ];
            clearDeadKeyBuffer( buf, hkl );

            int result = win32Bridge.getUser32().ToUnicodeEx(
                    vk, scanCodeEntry.sc(), keyState, buf, buf.length, 0, hkl
            );
            if ( result == 0 ) {
                return "";
            }
            if ( result < 0 ) {
                clearDeadKeyBuffer( buf, hkl );
            }
            return new String( buf, 0, Math.min( Math.abs( result ), buf.length ) );
        }
    }

    public void pressScanCode( ScanCodeEntry scanCodeEntry ) {
        sendScanEvent( scanCodeEntry, false );
    }

    public void releaseScanCode( ScanCodeEntry scanCodeEntry ) {
        sendScanEvent( scanCodeEntry, true );
    }

    public void sendScanEvent( ScanCodeEntry scanCodeEntry, boolean keyUp ) {
        if ( ( !keyUp && !LicenseManager.getInstance().isAllowed() )
             || scanCodeEntry == null || scanCodeEntry.sc() < 0 ) {
            return;
        }
        INPUT input = new INPUT();
        input.type = new DWORD( INPUT.INPUT_KEYBOARD );
        KEYBDINPUT ki = new KEYBDINPUT();
        ki.wVk = new WORD( 0 );
        ki.wScan = new WORD( scanCodeEntry.sc() );
        int flags = KEYEVENTF_SCANCODE;
        if ( keyUp ) {
            flags |= KEYEVENTF_KEYUP;
        }
        if ( scanCodeEntry.extended() ) {
            flags |= KEYEVENTF_EXTENDEDKEY;
        }
        ki.dwFlags = new DWORD( flags );
        ki.time = new DWORD( 0 );
        ki.dwExtraInfo = Pointer.NULL;
        INPUT.INPUT_UNION union = new INPUT.INPUT_UNION();
        union.ki = ki;
        union.setType( KEYBDINPUT.class );
        input.input = union;
        input.write();
        DWORD sent = win32Bridge.getUser32().SendInput( new DWORD( 1 ), new INPUT[]{ input }, input.size() );
        boolean ok = sent != null && sent.intValue() > 0;
        lastSendBlocked = !ok;
        if ( ok ) {
            if ( keyUp ) {
                pressedByUs.remove( scanCodeEntry );
            }
            else {
                pressedByUs.add( scanCodeEntry );
            }
        }
    }

    public static class INPUT extends Structure {
        public static final int INPUT_KEYBOARD = 1;
        public DWORD type;
        public INPUT_UNION input;

        public INPUT() {
            type = new DWORD( INPUT_KEYBOARD );
        }

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList( "type", "input" );
        }

        public static class INPUT_UNION extends Union {
            public KEYBDINPUT ki;
            public MOUSEINPUT mi;
            public HARDWAREINPUT hi;

            public INPUT_UNION() {
            }
        }
    }

    public static class KEYBDINPUT extends Structure {
        public WORD wVk;
        public WORD wScan;
        public DWORD dwFlags;
        public DWORD time;
        public Pointer dwExtraInfo;

        public KEYBDINPUT() {
        }

        @Override
        protected List<String> getFieldOrder() {
            return List.of( "wVk", "wScan", "dwFlags", "time", "dwExtraInfo" );
        }
    }

    public static class MOUSEINPUT extends Structure {
        public LONG dx, dy;
        public DWORD mouseData, dwFlags, time;
        public Pointer dwExtraInfo;

        public MOUSEINPUT() {
        }

        @Override
        protected List<String> getFieldOrder() {
            return List.of( "dx", "dy", "mouseData", "dwFlags", "time", "dwExtraInfo" );
        }
    }

    public static class HARDWAREINPUT extends Structure {
        public DWORD uMsg;
        public WORD wParamL, wParamH;

        public HARDWAREINPUT() {
        }

        @Override
        protected List<String> getFieldOrder() {
            return List.of( "uMsg", "wParamL", "wParamH" );
        }
    }
}
