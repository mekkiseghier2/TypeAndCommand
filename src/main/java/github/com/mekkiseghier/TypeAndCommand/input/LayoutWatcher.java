package github.com.mekkiseghier.TypeAndCommand.input;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.WinDef.HKL;
import github.com.mekkiseghier.TypeAndCommand.win32.Kernel32Ex;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.application.Platform;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Enumerates installed Windows keyboard layouts and tracks active foreground HKL changes.
 */
public final class LayoutWatcher {
    private static final int LOCALE_SLANGUAGE = 0x0002;

    private final Win32Bridge win32Bridge;
    private final KeySender keySender;
    private final LayoutCache layoutCache;
    private final LayoutFlagMapper flagMapper;
    private final List<KeyboardLayout> layouts = new CopyOnWriteArrayList<>();
    private volatile long lastHklId = -1;
    private volatile Runnable onLayoutsListChanged;
    private int listRefreshCounter = 0;

    public void setOnLayoutsListChanged( Runnable onLayoutsListChanged ) {
        this.onLayoutsListChanged = onLayoutsListChanged;
    }

    public void markLayoutNotified( long id ) {
        this.lastHklId = id;
    }

    public LayoutWatcher(
            Win32Bridge win32Bridge,
            KeySender keySender,
            LayoutCache layoutCache,
            LayoutFlagMapper flagMapper
    ) {
        this.win32Bridge = Objects.requireNonNull( win32Bridge, "win32Bridge" );
        this.keySender = Objects.requireNonNull( keySender, "keySender" );
        this.layoutCache = Objects.requireNonNull( layoutCache, "layoutCache" );
        this.flagMapper = Objects.requireNonNull( flagMapper, "flagMapper" );
    }

    public void init( LayoutChangeListener listener ) {
        layouts.clear();
        enumerateLayouts();
        HKL initial = keySender.getForegroundLayout();
        if ( initial != null ) {
            lastHklId = hklToId( initial );
        }
        startPolling( listener, win32Bridge.getPoller() );
    }

    public KeyboardLayout getCurrentLayout() {
        HKL fg = keySender.getForegroundLayout();
        if ( fg == null ) {
            return layouts.isEmpty() ? null : layouts.get( 0 );
        }
        KeyboardLayout found = findById( hklToId( fg ) );
        return found != null ? found : ( layouts.isEmpty() ? null : layouts.get( 0 ) );
    }

    private KeyboardLayout findById( long id ) {
        for ( KeyboardLayout layout : layouts ) {
            if ( layout.getId() == id ) {
                return layout;
            }
        }
        return null;
    }

    public Collection<KeyboardLayout> getLayouts() {
        return Collections.unmodifiableList( layouts );
    }

    private void enumerateLayouts() {
        int count = win32Bridge.getUser32().GetKeyboardLayoutList( 0, null );
        if ( count <= 0 ) {
            return;
        }
        HKL[] hkls = new HKL[ count ];
        win32Bridge.getUser32().GetKeyboardLayoutList( count, hkls );
        Map<String, Integer> nameCounts = new HashMap<>();
        for ( HKL hkl : hkls ) {
            if ( hkl == null ) {
                continue;
            }
            String baseName = resolveLocaleName( hkl );
            nameCounts.merge( baseName, 1, Integer::sum );
        }
        for ( HKL hkl : hkls ) {
            if ( hkl == null ) {
                continue;
            }
            KeyboardLayout layout = createLayout( hkl, nameCounts );
            layouts.add( layout );
            flagMapper.register( layout );
        }
    }

    private boolean syncInstalledLayouts() {
        int count = win32Bridge.getUser32().GetKeyboardLayoutList( 0, null );
        if ( count <= 0 ) {
            return false;
        }
        HKL[] hkls = new HKL[ count ];
        win32Bridge.getUser32().GetKeyboardLayoutList( count, hkls );
        Map<String, Integer> nameCounts = new HashMap<>();
        for ( HKL hkl : hkls ) {
            if ( hkl == null ) {
                continue;
            }
            nameCounts.merge( resolveLocaleName( hkl ), 1, Integer::sum );
        }
        Set<Long> installedIds = new HashSet<>();
        boolean changed = false;
        for ( HKL hkl : hkls ) {
            if ( hkl == null ) {
                continue;
            }
            long id = hklToId( hkl );
            installedIds.add( id );
            KeyboardLayout existing = findById( id );
            String expectedName = formatLayoutName( hkl, nameCounts );
            if ( existing == null ) {
                KeyboardLayout layout = createLayout( hkl, nameCounts );
                layouts.add( layout );
                flagMapper.register( layout );
                changed = true;
            }
            else if ( !expectedName.equals( existing.getName() ) ) {
                int idx = layouts.indexOf( existing );
                if ( idx >= 0 ) {
                    KeyboardLayout updated = new KeyboardLayout( hkl, expectedName, existing.getTexts() );
                    layouts.set( idx, updated );
                    flagMapper.register( updated );
                    changed = true;
                }
            }
        }
        if ( layouts.removeIf( l -> !installedIds.contains( l.getId() ) ) ) {
            changed = true;
        }
        return changed;
    }

    private void startPolling( LayoutChangeListener listener, ScheduledExecutorService scheduler ) {
        scheduler.scheduleAtFixedRate( () -> {
        try {
            if ( ++listRefreshCounter >= 10 ) {
                listRefreshCounter = 0;
                if ( syncInstalledLayouts() ) {
                    Runnable cb = onLayoutsListChanged;
                    if ( cb != null ) {
                        Platform.runLater( cb );
                    }
                }
            }

            HKL current = keySender.getForegroundLayout();
            if ( current == null ) {
                return;
            }
            long id = hklToId( current );
            if ( id == lastHklId ) {
                return;
            }
            lastHklId = id;

            KeyboardLayout layout = findById( id );
            if ( layout == null ) {
                layout = createLayout( current );
                layouts.add( layout );
                flagMapper.register( layout );
                Runnable cb = onLayoutsListChanged;
                if ( cb != null ) {
                    Platform.runLater( cb );
                }
            }

            final KeyboardLayout found = layout;
            if ( listener != null ) {
                Platform.runLater( () -> listener.onLayoutChanged( found ) );
            }
        }
        catch ( Exception e ) {
            System.err.println( "LayoutWatcher poll error: " + e.getMessage() );
        }
        }, 0, 500, TimeUnit.MILLISECONDS );
    }

    private static long hklToId( HKL hkl ) {
        return Pointer.nativeValue( hkl.getPointer() );
    }

    private KeyboardLayout createLayout( HKL hkl ) {
        return createLayout( hkl, Collections.emptyMap() );
    }

    private KeyboardLayout createLayout( HKL hkl, Map<String, Integer> nameCounts ) {
        String name = formatLayoutName( hkl, nameCounts );
        Map<ScanCodeEntry, KeyTexts> texts = layoutCache.getTexts( hkl );
        return new KeyboardLayout( hkl, name, texts );
    }

    private static String formatLayoutName( HKL hkl, Map<String, Integer> nameCounts ) {
        String baseName = resolveLocaleName( hkl );
        if ( nameCounts.getOrDefault( baseName, 0 ) > 1 ) {
            long key = hklToId( hkl );
            int deviceId = (int) ( ( key >>> 16 ) & 0xFFFF );
            return baseName + " [" + String.format( "%04X", deviceId ) + "]";
        }
        return baseName;
    }

    private static String resolveLocaleName( HKL hkl ) {
        long key = hklToId( hkl );
        int langId = (int) ( key & 0xFFFF );
        char[] buf = new char[ 85 ];
        int len = Kernel32Ex.INSTANCE.GetLocaleInfoW( langId, LOCALE_SLANGUAGE, buf, buf.length );
        String name = "";
        if ( len > 0 ) {
            int cleanLen = ( len <= buf.length && buf[ len - 1 ] == '\0' ) ? len - 1 : len;
            name = new String( buf, 0, Math.max( 0, cleanLen ) ).trim();
        }
        return name.isEmpty() ? "0x" + Long.toHexString( key ) : name;
    }

    public interface LayoutChangeListener {
        void onLayoutChanged( KeyboardLayout layout );
    }
}
