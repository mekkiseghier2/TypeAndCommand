package github.com.mekkiseghier.TypeAndCommand.input;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.WinDef.HKL;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Instance-based cache of resolved KeyTexts per HKL.
 */
public final class LayoutCache {
    public static final ScanCodeEntry[] ALL_SCAN_CODES = {
            KeySender.SC_1, KeySender.SC_2, KeySender.SC_3, KeySender.SC_4,
            KeySender.SC_5, KeySender.SC_6, KeySender.SC_7, KeySender.SC_8,
            KeySender.SC_9, KeySender.SC_0, KeySender.SC_MINUS, KeySender.SC_EQUALS,
            KeySender.SC_Q, KeySender.SC_W, KeySender.SC_E, KeySender.SC_R,
            KeySender.SC_T, KeySender.SC_Y, KeySender.SC_U, KeySender.SC_I,
            KeySender.SC_O, KeySender.SC_P, KeySender.SC_LBRACKET, KeySender.SC_RBRACKET,
            KeySender.SC_A, KeySender.SC_S, KeySender.SC_D, KeySender.SC_F,
            KeySender.SC_G, KeySender.SC_H, KeySender.SC_J, KeySender.SC_K,
            KeySender.SC_L, KeySender.SC_SEMICOLON, KeySender.SC_APOSTROPHE,
            KeySender.SC_Z, KeySender.SC_X, KeySender.SC_C, KeySender.SC_V,
            KeySender.SC_B, KeySender.SC_N, KeySender.SC_M,
            KeySender.SC_COMMA, KeySender.SC_PERIOD, KeySender.SC_SLASH,
            KeySender.SC_GRAVE, KeySender.SC_BACKSLASH, KeySender.SC_SPACE, KeySender.SC_FR
    };

    private final KeySender keySender;
    private final ConcurrentHashMap<Long, Map<ScanCodeEntry, KeyTexts>> cache = new ConcurrentHashMap<>();

    public LayoutCache( KeySender keySender ) {
        this.keySender = Objects.requireNonNull( keySender, "keySender" );
    }

    public Map<ScanCodeEntry, KeyTexts> getTexts( HKL hkl ) {
        if ( hkl == null ) {
            return Collections.emptyMap();
        }
        long hklKey = Pointer.nativeValue( hkl.getPointer() );
        return cache.computeIfAbsent( hklKey, k -> resolve( hkl ) );
    }

    public KeyTexts getTexts( HKL hkl, ScanCodeEntry scanCode ) {
        return scanCode != null ? getTexts( hkl ).get( scanCode ) : null;
    }

    private Map<ScanCodeEntry, KeyTexts> resolve( HKL hkl ) {
        Map<ScanCodeEntry, KeyTexts> map = new HashMap<>();
        for ( ScanCodeEntry entry : ALL_SCAN_CODES ) {
            String primary = keySender.getKeyPrimaryChar( entry, hkl );
            String secondary = keySender.getKeySecondaryChar( entry, hkl );
            String tertiary = keySender.getKeyTertiaryChar( entry, hkl );
            if ( !primary.isEmpty() || !secondary.isEmpty() || !tertiary.isEmpty() ) {
                map.put( entry, new KeyTexts( primary, secondary, tertiary ) );
            }
        }
        return Collections.unmodifiableMap( map );
    }
}
