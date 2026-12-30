package github.com.mekkiseghier.TypeAndCommand.win32;

import com.sun.jna.Memory;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.VerRsrc;
import com.sun.jna.platform.win32.Version;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import github.com.mekkiseghier.TypeAndCommand.bridge.TypeAndCommandHub;
import github.com.mekkiseghier.TypeAndCommand.input.Key;
import github.com.mekkiseghier.TypeAndCommand.input.KeyMap;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;
import javafx.stage.Screen;

import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import static github.com.mekkiseghier.TypeAndCommand.win32.WinUser.*;

/**
 * Instance-based Windows Win32 integration bridge (focus tracking, Z-order, modifier/mouse polling, window pinning).
 */
public final class Win32Bridge {
    public static final int SWP_FLAGS = WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_SHOWWINDOW;
    public static final int EX_FLAGS = WinUser.WS_EX_TRANSPARENT | WinUser.WS_EX_LAYERED;
    public static final int GWL_EXSTYLE = -20;
    public static final int WS_EX_NOACTIVATE = WinUser.WS_EX_NOACTIVATE;

    private static final int SWP_NOOWNERZORDER = 0x0200;
    private static final int SWP_NOZORDER = 0x0004;
    private static final int SWP_ZORDER_FLAGS = WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | User32.SWP_NOACTIVATE;
    private static final int GW_HWNDPREV = 3;
    private static final int GW_OWNER = 4;
    private static final int VK_LWIN = 0x5B;
    private static final int VK_RWIN = 0x5C;
    private static final int ERROR_ACCESS_DENIED = 5;
    private static final long ZORDER_POLL_INTERVAL_NS = 1_000_000_000L;
    private static final long ZORDER_EVENT_DEBOUNCE_NS = 120_000_000L;
    private static final long UIPI_BACKOFF_NS = 5_000_000_000L;

    private final User32Extended user32 = User32Extended.INSTANCE;
    private final int currentPid = Kernel32.INSTANCE.GetCurrentProcessId();

    private final ObjectProperty<HWND> hwndProperty = new SimpleObjectProperty<>();
    private final ObjectProperty<HWND> pinnedHwndProperty = new SimpleObjectProperty<>();
    private final BooleanProperty kbForegroundProperty = new SimpleBooleanProperty( false );
    private final BooleanProperty middleMousePressedProperty = new SimpleBooleanProperty( false );
    private final ObjectProperty<Point2D> mousePos = new SimpleObjectProperty<>( new Point2D( 0, 0 ) );

    private final Object zOrderLock = new Object();
    private final AtomicBoolean adjustingZOrder = new AtomicBoolean( false );
    private final AtomicLong lastZOrderFixNs = new AtomicLong( 0L );

    private volatile HWND kbHwnd;
    private volatile HWND overlayHwnd;
    private volatile HWND pinnedHwnd;
    private volatile HWND underlayingHwnd;
    private volatile HWND currentHwnd;
    private volatile HWND uipiBlockedHwnd;
    private volatile long uipiBackoffUntilNs;
    private volatile boolean zOrderSuspended = false;

    private KeyMap keyMap;
    private Consumer<Boolean> onKbForegroundChanged;
    private volatile Runnable periodicUiCheck;
    private WinUser.WinEventProc hookCallback;
    private WinNT.HANDLE foregroundHook;
    private WinNT.HANDLE objectOrderHook;
    private WinDef.RECT lastPinnedRect;
    private double lastPinnedScaleX = 1.0;
    private double lastPinnedScaleY = 1.0;
    private volatile WinDef.RECT lastPolledPinnedRect;
    private HWND lastForegroundHwnd;
    private volatile boolean dwmAvailable = true;

    private ScheduledExecutorService poller;
    private boolean lastShift, lastCaps, lastNum, lastCtrl, lastAlt, lastWin, lastMiddleMouse;

    public Win32Bridge() {
        pinnedHwndProperty.addListener( ( obs, oldVal, newVal ) -> {
        pinnedHwnd = newVal;
        if ( !Objects.equals( oldVal, newVal ) ) {
            uipiBlockedHwnd = null;
            uipiBackoffUntilNs = 0L;
            lastPolledPinnedRect = null;
        }
        } );
    }

    public User32Extended getUser32() {
        return user32;
    }

    public ObjectProperty<HWND> hwndProperty() {
        return hwndProperty;
    }

    public ObjectProperty<HWND> pinnedHwndProperty() {
        return pinnedHwndProperty;
    }

    public BooleanProperty kbForegroundProperty() {
        return kbForegroundProperty;
    }

    public boolean isKbForeground() {
        HWND fg = kbHwnd != null ? user32.GetForegroundWindow() : null;
        if ( fg != null ) {
            return Objects.equals( fg, kbHwnd );
        }
        return kbForegroundProperty.get();
    }

    public BooleanProperty middleMousePressedProperty() {
        return middleMousePressedProperty;
    }

    public ObjectProperty<Point2D> mousePosProperty() {
        return mousePos;
    }

    public HWND getKbHwnd() {
        return kbHwnd;
    }

    public void setOverlayHwnd( HWND hwnd ) {
        this.overlayHwnd = hwnd;
        enforceZOrder();
    }

    public void clearOverlayHwnd( HWND hwnd ) {
        if ( hwnd == null || Objects.equals( this.overlayHwnd, hwnd ) ) {
            this.overlayHwnd = null;
        }
    }

    public HWND getUnderlayingHwnd() {
        return underlayingHwnd;
    }

    public HWND getCurrentHwnd() {
        return currentHwnd;
    }

    public int getWindowPid( HWND hwnd ) {
        if ( hwnd == null ) {
            return 0;
        }
        IntByReference pid = new IntByReference();
        user32.GetWindowThreadProcessId( hwnd, pid );
        return pid.getValue();
    }

    public synchronized ScheduledExecutorService getPoller() {
        if ( poller == null || poller.isShutdown() ) {
            poller = Executors.newSingleThreadScheduledExecutor( r -> {
            Thread t = new Thread( r, "win32-bridge-poller" );
            t.setDaemon( true );
            return t;
            } );
        }
        return poller;
    }

    public void captureInitialForeground() {
        HWND fg = user32.GetForegroundWindow();
        underlayingHwnd = fg;
        if ( fg != null && !isOwnProcessWindow( fg ) ) {
            currentHwnd = fg;
            if ( Platform.isFxApplicationThread() ) {
                hwndProperty.setValue( fg );
            }
            else {
                Platform.runLater( () -> hwndProperty.setValue( fg ) );
            }
        }
    }

    public void setPeriodicUiCheck( Runnable periodicUiCheck ) {
        this.periodicUiCheck = periodicUiCheck;
    }

    public void attachWindow( String title ) {
        attachWindowWithRetry( title, 8 );
    }

    private void attachWindowWithRetry( String title, int attemptsLeft ) {
        kbHwnd = findOwnWindowByTitle( title );
        if ( kbHwnd == null ) {
            if ( attemptsLeft > 0 ) {
                Platform.runLater( () -> attachWindowWithRetry( title, attemptsLeft - 1 ) );
                return;
            }
            System.err.println( "Keyboard window handle not found for title: " + title );
            return;
        }
        int exStyle = user32.GetWindowLong( kbHwnd, GWL_EXSTYLE );
        exStyle = ( exStyle | WS_EX_NOACTIVATE | WS_EX_APPWINDOW ) & ~WS_EX_TOOLWINDOW;
        user32.ShowWindow( kbHwnd, WinUser.SW_HIDE );
        user32.SetWindowLong( kbHwnd, GWL_EXSTYLE, exStyle );
        user32.SetWindowPos(
                kbHwnd, HWND_TOPMOST, 0, 0, 0, 0,
                SWP_ZORDER_FLAGS | WinUser.SWP_FRAMECHANGED
        );
        user32.ShowWindow( kbHwnd, WinUser.SW_SHOWNA );
        installHook();
    }

    public void startMonitoring( KeyMap keyMap, Consumer<Boolean> onKbForegroundChanged, Runnable onPinnedMoved ) {
        this.keyMap = keyMap;
        this.onKbForegroundChanged = onKbForegroundChanged;
        ScheduledExecutorService executor = getPoller();
        executor.scheduleAtFixedRate( () -> {
        try {
            boolean shift = ( user32.GetAsyncKeyState( WinUser.VK_SHIFT ) & 0x8000 ) != 0;
            boolean caps = ( user32.GetKeyState( 0x14 ) & 1 ) != 0;
            boolean num = ( user32.GetKeyState( 0x90 ) & 1 ) != 0;
            boolean ctrl = ( user32.GetAsyncKeyState( WinUser.VK_CONTROL ) & 0x8000 ) != 0;
            boolean alt = ( user32.GetAsyncKeyState( WinUser.VK_MENU ) & 0x8000 ) != 0;
            boolean win = ( user32.GetAsyncKeyState( VK_LWIN ) & 0x8000 ) != 0
                          || ( user32.GetAsyncKeyState( VK_RWIN ) & 0x8000 ) != 0;
            boolean middleMouse = ( user32.GetAsyncKeyState( 0x04 ) & 0x8000 ) != 0;

            boolean keysChanged = shift != lastShift || caps != lastCaps || num != lastNum
                                  || ctrl != lastCtrl || alt != lastAlt || win != lastWin
                                  || middleMouse != lastMiddleMouse;

            if ( keysChanged ) {
                lastShift = shift;
                lastCaps = caps;
                lastNum = num;
                lastCtrl = ctrl;
                lastAlt = alt;
                lastWin = win;
                lastMiddleMouse = middleMouse;

                Platform.runLater( () -> {
                if ( this.keyMap != null ) {
                    this.keyMap.CTRL.setOnExternaly( ctrl );
                    this.keyMap.SHIFT.setOnExternaly( shift );
                    this.keyMap.WINDOWS.setOnExternaly( win );
                    this.keyMap.CAPSLOCK.setOnExternaly( caps );
                    this.keyMap.NUMLOCK.setOnExternaly( num );
                    this.keyMap.ALT.setOnExternaly( alt );
                }
                middleMousePressedProperty.setValue( middleMouse );
                } );
            }

            pollForegroundWindow();

            long now = System.nanoTime();
            long prev = lastZOrderFixNs.get();
            if ( now - prev >= ZORDER_POLL_INTERVAL_NS && lastZOrderFixNs.compareAndSet( prev, now ) ) {
                enforceZOrder();
                Runnable uiCheck = periodicUiCheck;
                if ( uiCheck != null ) {
                    Platform.runLater( uiCheck );
                }
            }

            HWND pinned = pinnedHwnd;
            if ( pinned != null && onPinnedMoved != null ) {
                WinDef.RECT rect = new WinDef.RECT();
                boolean gotRect = isWindowAlive( pinned ) && User32.INSTANCE.GetWindowRect( pinned, rect );
                WinDef.RECT prevRect = lastPolledPinnedRect;
                boolean changed = !gotRect
                                  || prevRect == null
                                  || rect.left != prevRect.left
                                  || rect.top != prevRect.top
                                  || rect.right != prevRect.right
                                  || rect.bottom != prevRect.bottom;
                if ( changed ) {
                    lastPolledPinnedRect = gotRect ? rect : null;
                    Platform.runLater( onPinnedMoved );
                }
            }
        }
        catch ( Throwable t ) {
            t.printStackTrace();
        }
        }, 100, 65, TimeUnit.MILLISECONDS );
    }

    public void pollForegroundWindow() {
        if ( kbHwnd == null ) {
            return;
        }
        HWND fg = user32.GetForegroundWindow();
        if ( !Objects.equals( fg, lastForegroundHwnd ) ) {
            lastForegroundHwnd = fg;
            boolean kbForeground = Objects.equals( fg, kbHwnd );
            Consumer<Boolean> cb = onKbForegroundChanged;
            Platform.runLater( () -> {
            kbForegroundProperty.set( kbForeground );
            if ( cb != null ) {
                cb.accept( kbForeground );
            }
            } );
        }

        if ( fg == null || Objects.equals( fg, kbHwnd ) || isOwnProcessWindow( fg ) || Objects.equals( fg, currentHwnd ) ) {
            return;
        }
        currentHwnd = fg;
        underlayingHwnd = fg;
        Platform.runLater( () -> hwndProperty.setValue( fg ) );
    }

    private void installHook() {
        if ( foregroundHook != null ) {
            return;
        }
        hookCallback = ( hWinEventHook, event, hwnd, idObject, idChild, dwEventThread, dwmsEventTime ) -> {
        if ( adjustingZOrder.get() ) {
            return;
        }
        int ev = event.intValue();
        HWND pinned = pinnedHwnd;

        if ( ev == EVENT_SYSTEM_MINIMIZESTART ) {
            if ( pinned != null && Objects.equals( pinned, hwnd ) ) {
                clearPinned();
            }
            return;
        }

        if ( ev == EVENT_OBJECT_SHOW || ev == EVENT_OBJECT_REORDER ) {
            if ( idObject != null && idObject.intValue() != 0 ) {
                return;
            }
            if ( hwnd != null && ( Objects.equals( hwnd, kbHwnd ) || Objects.equals( hwnd, overlayHwnd ) ) ) {
                return;
            }
        }

        if ( ev == EVENT_SYSTEM_FOREGROUND
             || ev == EVENT_SYSTEM_DIALOGSTART
             || ev == EVENT_SYSTEM_MINIMIZEEND
             || ev == EVENT_OBJECT_SHOW
             || ev == EVENT_OBJECT_REORDER ) {
            long now = System.nanoTime();
            long prev = lastZOrderFixNs.get();
            if ( now - prev >= ZORDER_EVENT_DEBOUNCE_NS && lastZOrderFixNs.compareAndSet( prev, now ) ) {
                enforceZOrder();
            }
        }
        };

        foregroundHook = user32.SetWinEventHook(
                EVENT_SYSTEM_FOREGROUND, EVENT_SYSTEM_MINIMIZEEND, null, hookCallback, 0, 0, WinUser.WINEVENT_OUTOFCONTEXT
        );
        objectOrderHook = user32.SetWinEventHook(
                EVENT_OBJECT_SHOW, EVENT_OBJECT_REORDER, null, hookCallback, 0, 0, WinUser.WINEVENT_OUTOFCONTEXT
        );
    }

    public void setZOrderSuspended( boolean suspended ) {
        this.zOrderSuspended = suspended;
    }

    public void enforceZOrder() {
        if ( zOrderSuspended
             || kbHwnd == null || !isWindowAlive( kbHwnd )
             || !User32.INSTANCE.IsWindowVisible( kbHwnd ) || user32.IsIconic( kbHwnd ) ) {
            return;
        }
        if ( !adjustingZOrder.compareAndSet( false, true ) ) {
            return;
        }
        try {
            synchronized ( zOrderLock ) {
                HWND fg = user32.GetForegroundWindow();
                if ( fg != null && !Objects.equals( fg, kbHwnd ) && isOwnProcessWindow( fg ) ) {
                    return;
                }

                HWND pinned = pinnedHwnd;
                if ( pinned != null && ( !isWindowAlive( pinned ) || user32.IsIconic( pinned ) ) ) {
                    clearPinned();
                    pinned = null;
                }

                boolean kbIsTopMost = ( user32.GetWindowLong( kbHwnd, GWL_EXSTYLE ) & WS_EX_TOPMOST ) != 0;
                if ( !kbIsTopMost || hasVisibleExternalWindowAbove( kbHwnd ) ) {
                    user32.SetWindowPos( kbHwnd, HWND_TOPMOST, 0, 0, 0, 0, SWP_ZORDER_FLAGS );
                }

                HWND overlay = overlayHwnd;
                boolean overlayActive = overlay != null
                                        && isWindowAlive( overlay )
                                        && User32.INSTANCE.IsWindowVisible( overlay );
                if ( overlayActive ) {
                    boolean overlayTopMost = ( user32.GetWindowLong( overlay, GWL_EXSTYLE ) & WS_EX_TOPMOST ) != 0;
                    if ( !overlayTopMost ) {
                        user32.SetWindowPos( overlay, HWND_TOPMOST, 0, 0, 0, 0, SWP_ZORDER_FLAGS | SWP_NOOWNERZORDER );
                        user32.SetWindowPos( kbHwnd, HWND_TOPMOST, 0, 0, 0, 0, SWP_ZORDER_FLAGS );
                    }
                    if ( !isWindowDirectlyBelow( kbHwnd, overlay ) ) {
                        user32.SetWindowPos( overlay, kbHwnd, 0, 0, 0, 0, SWP_ZORDER_FLAGS | SWP_NOOWNERZORDER );
                    }
                }

                if ( pinned != null ) {
                    long now = System.nanoTime();
                    if ( Objects.equals( pinned, uipiBlockedHwnd ) && now < uipiBackoffUntilNs ) {
                        return;
                    }
                    HWND anchorAbovePinned = overlayActive ? overlay : kbHwnd;
                    boolean pinnedIsTopMost = ( user32.GetWindowLong( pinned, GWL_EXSTYLE ) & WS_EX_TOPMOST ) != 0;
                    if ( !pinnedIsTopMost ) {
                        if ( !setWindowPosWithUipiCheck( pinned, HWND_TOPMOST, SWP_ZORDER_FLAGS | SWP_NOOWNERZORDER ) ) {
                            return;
                        }
                        user32.SetWindowPos( kbHwnd, HWND_TOPMOST, 0, 0, 0, 0, SWP_ZORDER_FLAGS );
                        if ( overlayActive ) {
                            user32.SetWindowPos( overlay, kbHwnd, 0, 0, 0, 0, SWP_ZORDER_FLAGS | SWP_NOOWNERZORDER );
                        }
                    }
                    if ( !isWindowDirectlyBelow( anchorAbovePinned, pinned ) ) {
                        setWindowPosWithUipiCheck( pinned, anchorAbovePinned, SWP_ZORDER_FLAGS | SWP_NOOWNERZORDER );
                    }
                }
            }
        }
        finally {
            adjustingZOrder.set( false );
        }
    }

    private boolean setWindowPosWithUipiCheck( HWND target, HWND insertAfter, int flags ) {
        boolean ok = user32.SetWindowPos( target, insertAfter, 0, 0, 0, 0, flags );
        if ( !ok && Kernel32.INSTANCE.GetLastError() == ERROR_ACCESS_DENIED ) {
            uipiBlockedHwnd = target;
            uipiBackoffUntilNs = System.nanoTime() + UIPI_BACKOFF_NS;
            return false;
        }
        if ( ok && Objects.equals( target, uipiBlockedHwnd ) ) {
            uipiBlockedHwnd = null;
            uipiBackoffUntilNs = 0L;
        }
        return true;
    }

    public void pinWindow( HWND target ) {
        if ( target == null || !isWindowAlive( target ) || user32.IsIconic( target ) ) {
            return;
        }
        if ( !adjustingZOrder.compareAndSet( false, true ) ) {
            return;
        }
        try {
            synchronized ( zOrderLock ) {
                if ( !setWindowPosWithUipiCheck( target, HWND_TOPMOST, SWP_ZORDER_FLAGS | SWP_NOOWNERZORDER ) ) {
                    return;
                }
                HWND anchor = kbHwnd;
                if ( kbHwnd != null ) {
                    user32.SetWindowPos( kbHwnd, HWND_TOPMOST, 0, 0, 0, 0, SWP_ZORDER_FLAGS );
                    HWND overlay = overlayHwnd;
                    if ( overlay != null && isWindowAlive( overlay ) && User32.INSTANCE.IsWindowVisible( overlay ) ) {
                        user32.SetWindowPos( overlay, kbHwnd, 0, 0, 0, 0, SWP_ZORDER_FLAGS | SWP_NOOWNERZORDER );
                        anchor = overlay;
                    }
                    setWindowPosWithUipiCheck( target, anchor, SWP_ZORDER_FLAGS | SWP_NOOWNERZORDER );
                }
            }
        }
        finally {
            adjustingZOrder.set( false );
        }
    }

    public boolean isWindowAlive( HWND hwnd ) {
        return hwnd != null && User32.INSTANCE.IsWindow( hwnd );
    }

    public void resetLastPinnedRect() {
        lastPinnedRect = null;
        lastPolledPinnedRect = null;
    }

    private boolean isOwnProcessWindow( HWND hwnd ) {
        if ( hwnd == null ) {
            return false;
        }
        IntByReference pid = new IntByReference();
        User32.INSTANCE.GetWindowThreadProcessId( hwnd, pid );
        return pid.getValue() == currentPid;
    }

    private static boolean isWindowsShellWindow( HWND hwnd ) {
        if ( hwnd == null ) {
            return false;
        }
        char[] classBuf = new char[ 128 ];
        int len = User32.INSTANCE.GetClassName( hwnd, classBuf, classBuf.length );
        if ( len <= 0 ) {
            return false;
        }
        String cls = new String( classBuf, 0, Math.min( len, classBuf.length ) );
        return switch ( cls ) {
            case "Shell_TrayWnd",
                 "Shell_SecondaryTrayWnd",
                 "NotifyIconOverflowWindow",
                 "TopLevelWindowForOverflowXamlIsland",
                 "TaskListThumbnailWnd",
                 "DV2ControlHost",
                 "MultitaskingViewFrame",
                 "Windows.UI.Core.CoreWindow",
                 "Windows.UI.Input.InputSite.WindowClass",
                 "XamlExplorerHostIslandWindow",
                 "ApplicationFrameInputSinkWindow",
                 "ForegroundStaging",
                 "Progman",
                 "WorkerW" -> true;
            default -> false;
        };
    }

    private boolean isWindowCloaked( HWND hwnd ) {
        if ( !dwmAvailable || hwnd == null ) {
            return false;
        }
        try {
            IntByReference cloaked = new IntByReference( 0 );
            WinNT.HRESULT hr = DwmApiExtended.INSTANCE.DwmGetWindowAttribute(
                    hwnd, DwmApiExtended.DWMWA_CLOAKED, cloaked.getPointer(), 4
            );
            return hr != null && hr.intValue() == 0 && cloaked.getValue() != 0;
        }
        catch ( Throwable t ) {
            dwmAvailable = false;
            return false;
        }
    }

    private boolean hasVisibleExternalWindowAbove( HWND hwnd ) {
        WinDef.RECT rect = new WinDef.RECT();
        HWND cursor = hwnd;
        for ( int i = 0; i < 120; i++ ) {
            cursor = User32.INSTANCE.GetWindow( cursor, new WinDef.DWORD( GW_HWNDPREV ) );
            if ( cursor == null ) {
                return false;
            }
            if ( !User32.INSTANCE.IsWindowVisible( cursor ) || isWindowCloaked( cursor ) ) {
                continue;
            }
            if ( !User32.INSTANCE.GetWindowRect( cursor, rect )
                 || rect.right <= rect.left || rect.bottom <= rect.top ) {
                continue;
            }
            if ( isOwnProcessWindow( cursor ) ) {
                return false;
            }
            if ( isWindowsShellWindow( cursor ) ) {
                continue;
            }
            return true;
        }
        return false;
    }

    private boolean isWindowDirectlyBelow( HWND topHwnd, HWND belowHwnd ) {
        if ( topHwnd == null || belowHwnd == null ) {
            return false;
        }
        WinDef.RECT rect = new WinDef.RECT();
        HWND cursor = topHwnd;
        for ( int i = 0; i < 120; i++ ) {
            cursor = User32.INSTANCE.GetWindow( cursor, new WinDef.DWORD( User32.GW_HWNDNEXT ) );
            if ( cursor == null ) {
                return false;
            }
            if ( cursor.getPointer().equals( belowHwnd.getPointer() ) ) {
                return true;
            }
            if ( !User32.INSTANCE.IsWindowVisible( cursor ) || isWindowCloaked( cursor ) ) {
                continue;
            }
            if ( !User32.INSTANCE.GetWindowRect( cursor, rect )
                 || rect.right <= rect.left || rect.bottom <= rect.top ) {
                continue;
            }
            if ( isOwnProcessWindow( cursor ) ) {
                continue;
            }
            HWND owner = User32.INSTANCE.GetWindow( cursor, new WinDef.DWORD( GW_OWNER ) );
            if ( owner != null && owner.getPointer().equals( belowHwnd.getPointer() ) ) {
                continue;
            }
            return false;
        }
        return false;
    }

    private void clearPinned() {
        pinnedHwnd = null;
        lastPolledPinnedRect = null;
        Platform.runLater( () -> {
        pinnedHwndProperty.setValue( null );
        if ( keyMap != null ) {
            keyMap.pinButton.setOnExternaly( false );
        }
        } );
    }

    private static Screen resolveScreenForPhysicalPoint( double px, double py ) {
        for ( Screen s : Screen.getScreens() ) {
            Rectangle2D b = s.getBounds();
            double sx = s.getOutputScaleX() > 0 ? s.getOutputScaleX() : 1.0;
            double sy = s.getOutputScaleY() > 0 ? s.getOutputScaleY() : 1.0;
            double minX = b.getMinX() * sx;
            double minY = b.getMinY() * sy;
            double maxX = minX + b.getWidth() * sx;
            double maxY = minY + b.getHeight() * sy;
            if ( px >= minX && px <= maxX && py >= minY && py <= maxY ) {
                return s;
            }
        }
        return Screen.getPrimary();
    }

    private boolean getVisibleWindowBounds( HWND hwnd, WinDef.RECT outRect ) {
        if ( dwmAvailable ) {
            try {
                WinDef.RECT dwmRect = new WinDef.RECT();
                dwmRect.write();
                WinNT.HRESULT hr = DwmApiExtended.INSTANCE.DwmGetWindowAttribute(
                        hwnd, DwmApiExtended.DWMWA_EXTENDED_FRAME_BOUNDS, dwmRect.getPointer(), dwmRect.size()
                );
                if ( hr != null && hr.intValue() == 0 ) {
                    dwmRect.read();
                    if ( dwmRect.right > dwmRect.left && dwmRect.bottom > dwmRect.top ) {
                        outRect.left = dwmRect.left;
                        outRect.top = dwmRect.top;
                        outRect.right = dwmRect.right;
                        outRect.bottom = dwmRect.bottom;
                        return true;
                    }
                }
            }
            catch ( Throwable t ) {
                dwmAvailable = false;
            }
        }
        return User32.INSTANCE.GetWindowRect( hwnd, outRect );
    }

    public boolean updateOverlayPosition( HWND hwnd, Key pin, Rectangle2D screenBounds ) {
        if ( !isWindowAlive( hwnd ) || user32.IsIconic( hwnd ) || isWindowCloaked( hwnd ) ) {
            pin.setVisible( false );
            return false;
        }
        WinDef.RECT rect = new WinDef.RECT();
        if ( !getVisibleWindowBounds( hwnd, rect ) ) {
            pin.setVisible( false );
            return false;
        }
        if ( rect.left <= -32000 && rect.top <= -32000 ) {
            pin.setVisible( false );
            return false;
        }

        double centerPx = ( rect.left + rect.right ) / 2.0;
        Screen targetScreen = resolveScreenForPhysicalPoint( centerPx, rect.top );
        double scaleX = targetScreen.getOutputScaleX() > 0 ? targetScreen.getOutputScaleX() : 1.0;
        double scaleY = targetScreen.getOutputScaleY() > 0 ? targetScreen.getOutputScaleY() : 1.0;

        boolean sameRect = lastPinnedRect != null
                           && rect.left == lastPinnedRect.left
                           && rect.top == lastPinnedRect.top
                           && rect.right == lastPinnedRect.right
                           && rect.bottom == lastPinnedRect.bottom
                           && Math.abs( scaleX - lastPinnedScaleX ) < 0.001
                           && Math.abs( scaleY - lastPinnedScaleY ) < 0.001;
        if ( sameRect && pin.isVisible() ) {
            return false;
        }
        lastPinnedRect = rect;
        lastPinnedScaleX = scaleX;
        lastPinnedScaleY = scaleY;

        double primaryScaleY = Screen.getPrimary().getOutputScaleY() > 0 ? Screen.getPrimary().getOutputScaleY() : 1.0;
        double logicalCaptionH = User32.INSTANCE.GetSystemMetrics( WinUser.SM_CYCAPTION ) / primaryScaleY;
        double overlayWidth = 50.0;
        double overlayHeight = 50.0;

        Rectangle2D tBounds = targetScreen.getBounds();
        double logicalLeft = tBounds.getMinX() + ( rect.left - tBounds.getMinX() * scaleX ) / scaleX;
        double logicalRight = tBounds.getMinX() + ( rect.right - tBounds.getMinX() * scaleX ) / scaleX;
        double logicalTop = tBounds.getMinY() + ( rect.top - tBounds.getMinY() * scaleY ) / scaleY;

        double logicalX = logicalLeft + ( logicalRight - logicalLeft - overlayWidth ) / 2.0;
        double logicalY = logicalTop + ( logicalCaptionH - overlayHeight ) / 2.0;
        if ( overlayHeight > logicalCaptionH ) {
            logicalY = logicalTop;
        }

        double minX = screenBounds != null ? screenBounds.getMinX() : 0;
        double minY = screenBounds != null ? screenBounds.getMinY() : 0;
        double screenY = Math.max( logicalY + 5, minY );
        double targetX = logicalX - minX;
        double targetY = screenY - minY;
        if ( pin.getParent() != null ) {
            Point2D local = pin.getParent().screenToLocal( logicalX, screenY );
            if ( local != null ) {
                targetX = local.getX();
                targetY = local.getY();
            }
        }

        pin.setVisible( true );
        pin.toFront();
        pin.setLayoutX( targetX );
        pin.setLayoutY( Math.max( targetY, 0 ) );
        return true;
    }

    public void activate( boolean activate ) {
        setNoActivate( kbHwnd, !activate );
    }

    public void setNoActivate( HWND hwnd, boolean noActivate ) {
        if ( hwnd == null ) {
            return;
        }
        int ex = user32.GetWindowLong( hwnd, GWL_EXSTYLE );
        ex = noActivate ? ( ex | WS_EX_NOACTIVATE ) : ( ex & ~WS_EX_NOACTIVATE );
        user32.SetWindowLong( hwnd, GWL_EXSTYLE, ex );
        user32.SetWindowPos(
                hwnd, HWND_TOPMOST, 0, 0, 0, 0,
                WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_FRAMECHANGED | User32.SWP_NOACTIVATE
        );
    }

    public void minimizeToTaskbar( HWND hwnd ) {
        if ( hwnd == null ) {
            return;
        }
        int currentStyle = user32.GetWindowLong( hwnd, GWL_EXSTYLE );
        user32.SetWindowLong( hwnd, GWL_EXSTYLE, ( currentStyle | WS_EX_APPWINDOW ) & ~WS_EX_TOOLWINDOW );
        user32.SetWindowPos(
                hwnd, HWND_TOP, 0, 0, 0, 0,
                WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_NOACTIVATE | SWP_NOZORDER | WinUser.SWP_FRAMECHANGED
        );
        user32.ShowWindow( hwnd, WinUser.SW_MINIMIZE );
    }

    public void setTopMost( HWND hwnd ) {
        if ( hwnd != null ) {
            user32.SetWindowPos( hwnd, HWND_TOPMOST, 0, 0, 0, 0, SWP_ZORDER_FLAGS );
        }
    }

    public void setNormal( HWND hwnd ) {
        if ( hwnd != null && isWindowAlive( hwnd ) ) {
            user32.SetWindowPos( hwnd, HWND_NOTOPMOST, 0, 0, 0, 0, SWP_ZORDER_FLAGS | SWP_NOOWNERZORDER );
        }
    }

    public HWND getWindowByTitle( String title ) {
        return user32.FindWindow( null, title );
    }

    public HWND findOwnWindowByTitle( String title ) {
        if ( title == null || title.isBlank() ) {
            return null;
        }
        HWND[] found = new HWND[ 1 ];
        char[] buf = new char[ 512 ];
        user32.EnumWindows( ( hwnd, data ) -> {
        if ( !isOwnProcessWindow( hwnd ) ) {
            return true;
        }
        int len = User32.INSTANCE.GetWindowText( hwnd, buf, buf.length );
        if ( len > 0 && title.equals( new String( buf, 0, Math.min( len, buf.length ) ) ) ) {
            found[ 0 ] = hwnd;
            return false;
        }
        return true;
        }, null );
        return found[ 0 ];
    }

    public void bringOwnWindowAboveKeyboard( String title ) {
        if ( title == null || title.isBlank() ) {
            return;
        }
        HWND target = findOwnWindowByTitle( title );
        if ( target == null || !isWindowAlive( target ) ) {
            return;
        }
        user32.SetWindowPos( target, HWND_TOPMOST, 0, 0, 0, 0, SWP_FLAGS );
        user32.SetForegroundWindow( target );
    }

    public void enableDrawThrough( HWND hwnd ) {
        if ( hwnd == null ) {
            return;
        }
        int exStyle = user32.GetWindowLong( hwnd, WinUser.GWL_EXSTYLE );
        int updated = ( exStyle | EX_FLAGS | WS_EX_TOOLWINDOW | WS_EX_NOACTIVATE ) & ~WS_EX_APPWINDOW;
        user32.SetWindowLong( hwnd, WinUser.GWL_EXSTYLE, updated );
        user32.SetWindowPos(
                hwnd, HWND_TOPMOST, 0, 0, 0, 0,
                WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | User32.SWP_NOACTIVATE | SWP_NOOWNERZORDER | WinUser.SWP_FRAMECHANGED
        );
    }

    public void disableDrawThrough( HWND hwnd ) {
        if ( hwnd == null ) {
            return;
        }
        int exStyle = user32.GetWindowLong( hwnd, WinUser.GWL_EXSTYLE );
        user32.SetWindowLong( hwnd, WinUser.GWL_EXSTYLE, exStyle & ~EX_FLAGS );
    }

    public void attachFocus( Node... nodes ) {
        for ( Node node : nodes ) {
            node.addEventFilter( MouseEvent.MOUSE_PRESSED, event -> {
            requestFocus( node );
            Platform.runLater( () -> {
            if ( !isKbForeground() || ( node != null && !node.isFocused() ) ) {
                requestFocus( node );
            }
            } );
            } );
        }
    }

    public void requestFocus( Node node ) {
        toForeground();
        if ( node != null ) {
            node.requestFocus();
        }
    }

    public void toForeground() {
        boolean foreground = forceForegroundWindow( kbHwnd );
        if ( Platform.isFxApplicationThread() ) {
            kbForegroundProperty.set( foreground );
        }
    }

    public void toBackground() {
        if ( underlayingHwnd != null && isWindowAlive( underlayingHwnd ) ) {
            forceForegroundWindow( underlayingHwnd );
            if ( Platform.isFxApplicationThread() ) {
                kbForegroundProperty.set( Objects.equals( user32.GetForegroundWindow(), kbHwnd ) );
            }
        }
    }

    public boolean bringToForeground( HWND target ) {
        return forceForegroundWindow( target );
    }

    public HWND findVisibleWindowByExe( String exePathOrName ) {
        if ( exePathOrName == null || exePathOrName.isBlank() ) {
            return null;
        }
        String needle = exePathOrName.trim().toLowerCase( java.util.Locale.ROOT );
        boolean isFullPath = needle.contains( "\\" ) || needle.contains( "/" );
        String suffix = isFullPath ? needle : "\\" + needle;
        HWND[] match = new HWND[ 1 ];
        user32.EnumWindows( ( hwnd, data ) -> {
        if ( !user32.IsWindowVisible( hwnd ) ) {
            return true;
        }
        int pid = getWindowPid( hwnd );
        if ( pid <= 0 ) {
            return true;
        }
        String exe = TypeAndCommandHub.exePathOfPid( pid ).toLowerCase( java.util.Locale.ROOT );
        if ( !exe.isEmpty() && ( isFullPath ? exe.equals( suffix ) : exe.endsWith( suffix ) ) ) {
            match[ 0 ] = hwnd;
            return false;
        }
        return true;
        }, null );
        return match[ 0 ];
    }

    private boolean forceForegroundWindow( HWND target ) {
        if ( target == null || !isWindowAlive( target ) ) {
            return false;
        }
        if ( user32.IsIconic( target ) ) {
            user32.ShowWindow( target, WinUser.SW_RESTORE );
        }
        if ( Objects.equals( user32.GetForegroundWindow(), target ) ) {
            return true;
        }

        boolean restoreNoActivate = false;
        if ( Objects.equals( target, kbHwnd ) ) {
            int savedExStyle = user32.GetWindowLong( target, GWL_EXSTYLE );
            if ( ( savedExStyle & WS_EX_NOACTIVATE ) != 0 ) {
                restoreNoActivate = true;
                user32.SetWindowLong( target, GWL_EXSTYLE, savedExStyle & ~WS_EX_NOACTIVATE );
            }
        }

        try {
            if ( user32.SetForegroundWindow( target )
                 && Objects.equals( user32.GetForegroundWindow(), target ) ) {
                return true;
            }
            if ( Kernel32.INSTANCE.GetLastError() == ERROR_ACCESS_DENIED ) {
                return false;
            }

            HWND fg = user32.GetForegroundWindow();
            int curThread = Kernel32Ex.INSTANCE.GetCurrentThreadId();
            int fgThread = fg != null ? user32.GetWindowThreadProcessId( fg, null ) : 0;
            int targetThread = user32.GetWindowThreadProcessId( target, null );
            boolean attachedFg = false;
            boolean attachedTarget = false;
            try {
                if ( fgThread != 0 && fgThread != curThread && !isWindowCloaked( fg ) ) {
                    attachedFg = user32.AttachThreadInput(
                            new WinDef.DWORD( curThread ), new WinDef.DWORD( fgThread ), true
                    );
                }
                if ( targetThread != 0 && targetThread != curThread && targetThread != fgThread ) {
                    attachedTarget = user32.AttachThreadInput(
                            new WinDef.DWORD( curThread ), new WinDef.DWORD( targetThread ), true
                    );
                }
                user32.BringWindowToTop( target );
                user32.SetForegroundWindow( target );
                user32.SetActiveWindow( target );
            }
            finally {
                if ( attachedTarget ) {
                    user32.AttachThreadInput( new WinDef.DWORD( curThread ), new WinDef.DWORD( targetThread ), false );
                }
                if ( attachedFg ) {
                    user32.AttachThreadInput( new WinDef.DWORD( curThread ), new WinDef.DWORD( fgThread ), false );
                }
            }
            return Objects.equals( user32.GetForegroundWindow(), target );
        }
        finally {
            if ( restoreNoActivate && isWindowAlive( target ) ) {
                int currentExStyle = user32.GetWindowLong( target, GWL_EXSTYLE );
                if ( ( currentExStyle & WS_EX_NOACTIVATE ) == 0 ) {
                    user32.SetWindowLong( target, GWL_EXSTYLE, currentExStyle | WS_EX_NOACTIVATE );
                }
            }
        }
    }

    public String getFileVersion( String exePath ) {
        IntByReference dummy = new IntByReference();
        int size = Version.INSTANCE.GetFileVersionInfoSize( exePath, dummy );
        if ( size == 0 ) {
            return "";
        }
        Memory data = new Memory( size );
        if ( !Version.INSTANCE.GetFileVersionInfo( exePath, 0, size, data ) ) {
            return "";
        }
        PointerByReference buf = new PointerByReference();
        IntByReference len = new IntByReference();
        if ( !Version.INSTANCE.VerQueryValue( data, "\\", buf, len ) ) {
            return "";
        }
        VerRsrc.VS_FIXEDFILEINFO info = new VerRsrc.VS_FIXEDFILEINFO( buf.getValue() );
        info.read();
        int ms = info.dwFileVersionMS.intValue();
        int ls = info.dwFileVersionLS.intValue();
        return ( ms >> 16 ) + "." + ( ms & 0xFFFF ) + "." + ( ls >> 16 ) + "." + ( ls & 0xFFFF );
    }

    public synchronized void shutdown() {
        HWND previouslyPinned = pinnedHwnd;
        pinnedHwnd = null;
        overlayHwnd = null;
        if ( previouslyPinned != null ) {
            setNormal( previouslyPinned );
        }
        if ( Platform.isFxApplicationThread() ) {
            pinnedHwndProperty.setValue( null );
        }
        else {
            Platform.runLater( () -> pinnedHwndProperty.setValue( null ) );
        }
        if ( foregroundHook != null ) {
            user32.UnhookWinEvent( foregroundHook );
            foregroundHook = null;
        }
        if ( objectOrderHook != null ) {
            user32.UnhookWinEvent( objectOrderHook );
            objectOrderHook = null;
        }
        if ( poller != null ) {
            poller.shutdownNow();
            poller = null;
        }
    }
}
