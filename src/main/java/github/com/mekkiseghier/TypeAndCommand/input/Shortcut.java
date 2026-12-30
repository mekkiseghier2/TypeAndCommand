package github.com.mekkiseghier.TypeAndCommand.input;

import java.util.ArrayList;
import java.util.List;

public class Shortcut {
    public static final int VK_LWIN = 0x5B;
    public static final int VK_RWIN = 0x5C;

    private static final int SC_CTRL = 0x1D;
    private static final int SC_ALT = 0x38;
    private static final int SC_LSHIFT = 0x2A;
    private static final int SC_RSHIFT = 0x36;
    private static final int SC_LWIN = 0x5B;
    private static final int SC_RWIN = 0x5C;

    public final List<ScanCodeEntry> mods;
    public ScanCodeEntry main;

    public Shortcut( ScanCodeEntry main, ScanCodeEntry... scanCodes ) {
        this( main, scanCodes == null ? List.of() : List.of( scanCodes ) );
    }

    public Shortcut( ScanCodeEntry main, List<ScanCodeEntry> scanCodesList ) {
        this.main = main;
        this.mods = scanCodesList == null ? List.of() : List.copyOf( scanCodesList );
    }

    public static Shortcut of( ScanCodeEntry main, ScanCodeEntry... scanCodes ) {
        return new Shortcut( main, scanCodes );
    }

    private static String keyText( ScanCodeEntry key ) {
        if ( key == null ) {
            return "undefined";
        }
        String text = KeyMap.keyCodeToText( key.sc(), key.extended() );
        if ( "undefined".equals( text ) ) {
            text = KeyMap.keyCodeToText( key.sc(), !key.extended() );
        }
        return text;
    }

    public String toText() {
        boolean ctrl = false;
        boolean alt = false;
        boolean shift = false;
        boolean win = false;
        List<String> others = new ArrayList<>();

        if ( mods != null ) {
            for ( ScanCodeEntry mod : mods ) {
                if ( mod == null ) {
                    continue;
                }
                switch ( mod.sc() ) {
                    case SC_CTRL -> ctrl = true;
                    case SC_ALT -> alt = true;
                    case SC_LSHIFT, SC_RSHIFT -> shift = true;
                    case SC_LWIN, SC_RWIN -> win = true;
                    default -> others.add( keyText( mod ) );
                }
            }
        }

        List<String> parts = new ArrayList<>();
        if ( ctrl ) {
            parts.add( "Ctrl" );
        }
        if ( alt ) {
            parts.add( "Alt" );
        }
        if ( shift ) {
            parts.add( "Shift" );
        }
        if ( win ) {
            parts.add( "Win" );
        }
        parts.addAll( others );

        if ( main != null && main.sc() != -1 ) {
            boolean mainAlreadyIncluded = ( ctrl && main.sc() == SC_CTRL )
                                          || ( alt && main.sc() == SC_ALT )
                                          || ( shift && ( main.sc() == SC_LSHIFT || main.sc() == SC_RSHIFT ) )
                                          || ( win && ( main.sc() == SC_LWIN || main.sc() == SC_RWIN ) )
                                          || ( mods != null && mods.contains( main ) );
            if ( !mainAlreadyIncluded ) {
                parts.add( keyText( main ) );
            }
        }
        return parts.isEmpty() ? "None" : String.join( " + ", parts );
    }

    @Override
    public String toString() {
        return toText();
    }
}
