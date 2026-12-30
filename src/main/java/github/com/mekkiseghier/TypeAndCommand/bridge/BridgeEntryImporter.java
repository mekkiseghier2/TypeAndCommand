package github.com.mekkiseghier.TypeAndCommand.bridge;

import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import github.com.mekkiseghier.TypeAndCommand.core.App;
import github.com.mekkiseghier.TypeAndCommand.core.AppStorage;
import github.com.mekkiseghier.TypeAndCommand.core.CommandEntry;
import github.com.mekkiseghier.TypeAndCommand.core.Entry;
import github.com.mekkiseghier.TypeAndCommand.core.Gui;
import github.com.mekkiseghier.TypeAndCommand.core.ShortcutEntry;
import github.com.mekkiseghier.TypeAndCommand.core.TextEntry;
import github.com.mekkiseghier.TypeAndCommand.input.KeyMap;
import github.com.mekkiseghier.TypeAndCommand.input.ScanCodeEntry;
import github.com.mekkiseghier.TypeAndCommand.input.Shortcut;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.beans.property.ObjectProperty;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class BridgeEntryImporter {

    private final Win32Bridge win32Bridge;
    private final TypeAndCommandInstaller installer;
    private final AppStorage storage;
    private final ObjectProperty<Gui> guiProperty;

    public BridgeEntryImporter(
            Win32Bridge win32Bridge,
            TypeAndCommandInstaller installer,
            AppStorage storage,
            ObjectProperty<Gui> guiProperty
    ) {
        this.win32Bridge = Objects.requireNonNull( win32Bridge, "win32Bridge" );
        this.installer = Objects.requireNonNull( installer, "installer" );
        this.storage = Objects.requireNonNull( storage, "storage" );
        this.guiProperty = Objects.requireNonNull( guiProperty, "guiProperty" );
    }

    public String buildAiPrompt( App app, String selectedType ) {
        boolean hasBridge = installer.hasBridge( app );
        String typeChoice = ( selectedType == null || selectedType.isEmpty() ) ? "All" : selectedType;
        if ( !hasBridge && "Command".equalsIgnoreCase( typeChoice ) ) {
            typeChoice = "All";
        }
        String exeName = app != null ? installer.canonicalName( app ) : "unknown";
        String appPath = ( app != null && app.path != null ) ? app.path : "";
        String winTitle = windowTitleFor( app );
        String singleKind = ( app != null && !app.kinds.isEmpty() ) ? app.kinds.get( 0 ) : "command";
        StringBuilder sb = new StringBuilder();
        sb.append( "You are creating TypeAndCommand button entries for the user.\n\n" );
        sb.append( "Target application:\n" );
        sb.append( "- App / exe: " ).append( exeName ).append( ".exe\n" );
        if ( !appPath.isEmpty() ) {
            sb.append( "- Path: " ).append( appPath ).append( "\n" );
        }
        if ( !winTitle.isEmpty() ) {
            sb.append( "- Window title: \"" ).append( winTitle ).append( "\"\n" );
        }
        if ( hasBridge ) {
            sb.append( "- Bridge command kind: " ).append( singleKind ).append( "\n\n" );
        }
        else {
            sb.append( "- No TypeAndCommand bridge is installed for this app (do NOT generate `command` entries).\n\n" );
        }

        if ( hasBridge ) {
            Path customScript = installer.findCustomBridgeScript( exeName );
            if ( customScript != null && Files.exists( customScript ) ) {
                try {
                    String code = Files.readString( customScript, StandardCharsets.UTF_8 );
                    if ( code.length() > 6000 ) {
                        code = code.substring( 0, 6000 ) + "\n# ...";
                    }
                    sb.append( "Installed custom bridge script (" ).append( customScript.getFileName() ).append( "):\n" );
                    sb.append( "```python\n" ).append( code ).append( "\n```\n\n" );
                }
                catch ( IOException ignored ) {
                }
            }
        }

        sb.append( "Requested entry type filter: " ).append( typeChoice ).append( "\n\n" );
        sb.append( "Available Entry types & JSON schema:\n" );
        if ( hasBridge && ( "All".equalsIgnoreCase( typeChoice ) || "Command".equalsIgnoreCase( typeChoice ) ) ) {
            sb.append( "1) Command (executes directly via the bridge; `kind` MUST be \"" )
                    .append( singleKind ).append( "\"):\n" )
                    .append( "   {\"type\": \"command\", \"name\": \"Short Label\", \"description\": \"Full Command Name\", \"kind\": \"" )
                    .append( singleKind )
                    .append( "\", \"command\": \"...\"}\n" );
        }
        if ( "All".equalsIgnoreCase( typeChoice ) || "Shortcut".equalsIgnoreCase( typeChoice ) ) {
            sb.append( "- Shortcut (keyboard shortcut or sequence, e.g. \"Ctrl + S\" or [\"Ctrl + K\", \"Ctrl + C\"]):\n" )
                    .append( "  {\"type\": \"shortcut\", \"name\": \"Short Label\", \"description\": \"Full Action Name\", \"shortcuts\": [\"Ctrl + S\"]}\n" );
        }
        if ( "All".equalsIgnoreCase( typeChoice ) || "Text".equalsIgnoreCase( typeChoice ) ) {
            sb.append( "- Text (pastes snippet/text into the active app):\n" )
                    .append( "  {\"type\": \"text\", \"name\": \"Short Label\", \"description\": \"Full Snippet Name\", \"text\": \"...\"}\n" );
        }

        sb.append( "\nInstructions:\n" );
        sb.append( "- Ask the user what entries/workflows they want, OR if they already described their goal implicitly below, infer the best entries for " )
                .append( exeName ).append( ".\n" );
        sb.append( "- Always set \"description\" to the full command/action name (matching \"name\" initially) so the user still remembers what the button does if they later shorten \"name\" to an acronym.\n" );
        if ( !"All".equalsIgnoreCase( typeChoice ) ) {
            sb.append( "- Generate ONLY entries of type \"" ).append( typeChoice.toLowerCase( Locale.ROOT ) ).append( "\".\n" );
        }
        else if ( !hasBridge ) {
            sb.append( "- Do NOT generate `command` entries because no bridge is installed.\n" );
        }
        sb.append( "- Output the final entries inside ONE valid ```json code block as a JSON array `[ ... ]` so the user can click 'Add from Clipboard' in TypeAndCommand.\n" );
        sb.append( "\nUser's request (write what you want here):\n" );
        return sb.toString();
    }

    public String importFromClipboard( App app, String rawText, String expectedType ) {
        if ( app == null ) {
            return "No active app.";
        }
        boolean hasBridge = installer.hasBridge( app );
        String json = extractJsonArray( rawText );
        if ( json == null || json.isEmpty() ) {
            return "No JSON array found in clipboard. Copy the AI's ```json block first.";
        }

        Object parsed;
        try {
            parsed = new JsonParser( json ).parse();
        }
        catch ( IllegalArgumentException e ) {
            return "Invalid JSON: " + e.getMessage();
        }

        if ( !( parsed instanceof List<?> ) ) {
            return "Expected a JSON array `[ ... ]` of entries.";
        }

        Gui targetGui = resolveTargetGui( app );
        if ( targetGui == null ) {
            return "No target GUI found for " + app.getName() + ".";
        }

        List<Entry> created = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        Set<String> seenKeys = buildDedupSet( targetGui.entries );
        int duplicates = 0;

        for ( Object item : (List<?>) parsed ) {
            if ( !( item instanceof Map<?, ?> ) ) {
                continue;
            }
            @SuppressWarnings( "unchecked" )
            Map<String, Object> obj = (Map<String, Object>) item;
            try {
                Entry entry = buildEntry( app, obj, expectedType, hasBridge );
                if ( entry != null ) {
                    String key = dedupKey( entry );
                    if ( key != null && !seenKeys.add( key ) ) {
                        duplicates++;
                    }
                    else {
                        created.add( entry );
                    }
                }
            }
            catch ( IllegalArgumentException ex ) {
                skipped.add( ex.getMessage() );
            }
        }

        if ( created.isEmpty() ) {
            if ( duplicates > 0 ) {
                return "Skipped " + duplicates + " duplicate entr" + ( duplicates == 1 ? "y." : "ies." );
            }
            return skipped.isEmpty()
                   ? "No valid entries found in clipboard."
                   : "Could not add entries: " + skipped.get( 0 );
        }

        targetGui.entries.addAll( created );
        storage.scheduleSave();

        String msg = "Added " + created.size() + " entr" + ( created.size() == 1 ? "y" : "ies" )
                     + " to '" + targetGui.getName() + "'.";
        if ( duplicates > 0 ) {
            msg += " (" + duplicates + " duplicate" + ( duplicates == 1 ? "" : "s" ) + " skipped)";
        }
        if ( !skipped.isEmpty() ) {
            msg += " (" + skipped.size() + " invalid: " + skipped.get( 0 ) + ")";
        }
        return msg;
    }

    private Gui resolveTargetGui( App app ) {
        Gui current = guiProperty.get();
        if ( current != null && app.guis.contains( current ) ) {
            return current;
        }
        return app.selectedGui;
    }

    private static Entry buildEntry( App app, Map<String, Object> obj, String expectedType, boolean hasBridge ) {
        String type = str( obj.get( "type" ) ).toLowerCase( Locale.ROOT );
        if ( type.isEmpty() && expectedType != null && !"All".equalsIgnoreCase( expectedType ) ) {
            type = expectedType.toLowerCase( Locale.ROOT );
        }
        String name = str( obj.get( "name" ) );
        if ( name.isEmpty() ) {
            name = "Entry";
        }
        String description = str( obj.get( "description" ) );
        if ( description.isEmpty() ) {
            description = name;
        }

        Entry entry;
        switch ( type ) {
            case "command": {
                if ( !hasBridge ) {
                    throw new IllegalArgumentException( "No bridge installed for command '" + name + "'" );
                }
                String defaultKind = app.kinds.isEmpty() ? "command" : app.kinds.get( 0 );
                String kind = defaultKind;
                String cmd = str( obj.get( "command" ) );
                if ( cmd.isEmpty() ) {
                    throw new IllegalArgumentException( "Empty command for '" + name + "'" );
                }
                CommandEntry ce = new CommandEntry( app.path, kind, cmd );
                ce.setName( name );
                entry = ce;
                break;
            }
            case "text": {
                String text = str( obj.get( "text" ) );
                if ( text.isEmpty() ) {
                    throw new IllegalArgumentException( "Empty text for '" + name + "'" );
                }
                entry = new TextEntry( name, text );
                break;
            }
            case "shortcut": {
                List<Shortcut> list = parseShortcutList( obj.containsKey( "shortcuts" ) ? obj.get( "shortcuts" ) : obj.get( "shortcut" ) );
                if ( list.isEmpty() ) {
                    throw new IllegalArgumentException( "Invalid shortcut for '" + name + "'" );
                }
                entry = new ShortcutEntry( name, list );
                break;
            }
            default:
                throw new IllegalArgumentException( "Unknown entry type '" + type + "'" );
        }
        entry.setDescription( description );
        return entry;
    }

    public static Set<String> buildDedupSet( List<Entry> list ) {
        Set<String> set = new HashSet<>();
        if ( list != null ) {
            for ( Entry e : list ) {
                String k = dedupKey( e );
                if ( k != null ) {
                    set.add( k );
                }
            }
        }
        return set;
    }

    public static String dedupKey( Entry e ) {
        if ( e == null ) {
            return null;
        }
        if ( e instanceof TextEntry te ) {
            return "T\0" + str( te.getText() );
        }
        if ( e instanceof ShortcutEntry se ) {
            return "S\0" + str( se.getShortcutText() ).toLowerCase( Locale.ROOT );
        }
        if ( e instanceof CommandEntry ce ) {
            return "C\0" + str( ce.getKind() ).toLowerCase( Locale.ROOT ) + "\0" + str( ce.getCommand() );
        }
        return null;
    }

    public static boolean containsDuplicate( List<Entry> list, Entry candidate ) {
        if ( list == null || candidate == null ) {
            return false;
        }
        String candKey = dedupKey( candidate );
        for ( Entry existing : list ) {
            if ( candKey != null ) {
                if ( candKey.equals( dedupKey( existing ) ) ) {
                    return true;
                }
            }
            else if ( isSameEntry( existing, candidate ) ) {
                return true;
            }
        }
        return false;
    }

    public static boolean isSameEntry( Entry a, Entry b ) {
        if ( a == null || b == null || !a.getClass().equals( b.getClass() ) ) {
            return false;
        }
        if ( a instanceof TextEntry ta && b instanceof TextEntry tb ) {
            return str( ta.getText() ).equals( str( tb.getText() ) );
        }
        if ( a instanceof ShortcutEntry sa && b instanceof ShortcutEntry sb ) {
            return str( sa.getShortcutText() ).equalsIgnoreCase( str( sb.getShortcutText() ) );
        }
        if ( a instanceof CommandEntry ca && b instanceof CommandEntry cb ) {
            return str( ca.getKind() ).equalsIgnoreCase( str( cb.getKind() ) )
                   && str( ca.getCommand() ).equals( str( cb.getCommand() ) );
        }
        return false;
    }

    private static List<Shortcut> parseShortcutList( Object raw ) {
        List<Shortcut> result = new ArrayList<>();
        if ( raw instanceof List<?> ) {
            for ( Object item : (List<?>) raw ) {
                Shortcut sc = parseSingleShortcut( str( item ) );
                if ( sc != null ) {
                    result.add( sc );
                }
            }
        }
        else {
            String s = str( raw );
            if ( !s.isEmpty() ) {
                for ( String part : s.split( "," ) ) {
                    Shortcut sc = parseSingleShortcut( part.trim() );
                    if ( sc != null ) {
                        result.add( sc );
                    }
                }
            }
        }
        return result;
    }

    public static Shortcut parseSingleShortcut( String combo ) {
        if ( combo == null || combo.trim().isEmpty() ) {
            return null;
        }
        List<ScanCodeEntry> mods = new ArrayList<>();
        ScanCodeEntry main = null;

        String[] tokens = combo.split( "\\+" );
        for ( int i = 0; i < tokens.length; i++ ) {
            String tok = tokens[ i ].trim();
            if ( tok.isEmpty() ) {
                continue;
            }
            boolean isLast = ( i == tokens.length - 1 );
            ScanCodeEntry mod = matchModifier( tok );
            if ( mod != null && !isLast ) {
                mods.add( mod );
            }
            else {
                main = matchKey( tok );
            }
        }
        return main == null ? null : new Shortcut( main, mods );
    }

    private static ScanCodeEntry matchModifier( String token ) {
        return switch ( token.toLowerCase( Locale.ROOT ) ) {
            case "ctrl", "control" -> new ScanCodeEntry( 0x1D, false );
            case "alt" -> new ScanCodeEntry( 0x38, false );
            case "shift" -> new ScanCodeEntry( 0x2A, false );
            case "win", "windows", "meta" -> new ScanCodeEntry( 0x5B, true );
            default -> null;
        };
    }

    private static ScanCodeEntry matchKey( String token ) {
        String norm = normalizeKeyAlias( token );
        ScanCodeEntry found = KeyMap.findScanCodeByName( norm );
        if ( found != null ) {
            return found;
        }
        return matchModifier( token );
    }

    private static String normalizeKeyAlias( String raw ) {
        String t = raw.trim();
        return switch ( t.toLowerCase( Locale.ROOT ) ) {
            case "esc", "escape" -> "Esc";
            case "return", "enter" -> "Enter";
            case "del", "delete" -> "Delete";
            case "bs", "backspace" -> "Backspace";
            case "spacebar", "space" -> "Space";
            case "pgup", "pageup" -> "Page Up";
            case "pgdn", "pagedown" -> "Page Down";
            default -> t;
        };
    }

    private static String extractJsonArray( String raw ) {
        if ( raw == null ) {
            return null;
        }
        String text = raw.trim();
        Pattern p = Pattern.compile( "```(?:json)?\\s*\\R([\\s\\S]*?)```", Pattern.CASE_INSENSITIVE );
        Matcher m = p.matcher( text );
        if ( m.find() ) {
            text = m.group( 1 ).trim();
        }
        int start = text.indexOf( '[' );
        int end = text.lastIndexOf( ']' );
        if ( start >= 0 && end > start ) {
            return text.substring( start, end + 1 );
        }
        return null;
    }

    private String windowTitleFor( App app ) {
        try {
            WinDef.HWND hwnd = win32Bridge.hwndProperty().getValue();
            if ( hwnd != null && app != null ) {
                String winPath = TypeAndCommandHub.exePathOfPid( win32Bridge.getWindowPid( hwnd ) );
                if ( app.path.equalsIgnoreCase( winPath ) ) {
                    char[] buf = new char[ 512 ];
                    int len = User32.INSTANCE.GetWindowText( hwnd, buf, buf.length );
                    if ( len > 0 ) {
                        return new String( buf, 0, len ).trim();
                    }
                }
            }
        }
        catch ( Throwable ignored ) {
        }
        return "";
    }

    private static String str( Object o ) {
        return o == null ? "" : String.valueOf( o ).trim();
    }

    private static final class JsonParser {
        private final String s;
        private int pos = 0;

        JsonParser( String s ) {
            this.s = s;
        }

        Object parse() {
            Object v = readValue();
            skipWs();
            return v;
        }

        private Object readValue() {
            skipWs();
            if ( pos >= s.length() ) {
                throw new IllegalArgumentException( "Unexpected end of JSON" );
            }
            char c = s.charAt( pos );
            if ( c == '{' ) return readObject();
            if ( c == '[' ) return readArray();
            if ( c == '"' ) return readString();
            if ( c == 't' || c == 'f' ) return readBoolean();
            if ( c == 'n' ) {
                expect( "null" );
                return null;
            }
            return readNumber();
        }

        private Map<String, Object> readObject() {
            Map<String, Object> map = new LinkedHashMap<>();
            pos++;
            skipWs();
            if ( peek( '}' ) ) {
                pos++;
                return map;
            }
            while ( true ) {
                skipWs();
                String key = readString();
                skipWs();
                if ( !peek( ':' ) ) {
                    throw new IllegalArgumentException( "Expected ':'" );
                }
                pos++;
                map.put( key, readValue() );
                skipWs();
                if ( peek( ',' ) ) {
                    pos++;
                    continue;
                }
                if ( peek( '}' ) ) {
                    pos++;
                    break;
                }
                throw new IllegalArgumentException( "Expected ',' or '}'" );
            }
            return map;
        }

        private List<Object> readArray() {
            List<Object> list = new ArrayList<>();
            pos++;
            skipWs();
            if ( peek( ']' ) ) {
                pos++;
                return list;
            }
            while ( true ) {
                list.add( readValue() );
                skipWs();
                if ( peek( ',' ) ) {
                    pos++;
                    continue;
                }
                if ( peek( ']' ) ) {
                    pos++;
                    break;
                }
                throw new IllegalArgumentException( "Expected ',' or ']'" );
            }
            return list;
        }

        private String readString() {
            if ( !peek( '"' ) ) {
                throw new IllegalArgumentException( "Expected '\"'" );
            }
            pos++;
            StringBuilder out = new StringBuilder();
            while ( pos < s.length() ) {
                char c = s.charAt( pos++ );
                if ( c == '"' ) {
                    return out.toString();
                }
                if ( c == '\\' && pos < s.length() ) {
                    char esc = s.charAt( pos++ );
                    switch ( esc ) {
                        case '"' -> out.append( '"' );
                        case '\\' -> out.append( '\\' );
                        case '/' -> out.append( '/' );
                        case 'b' -> out.append( '\b' );
                        case 'f' -> out.append( '\f' );
                        case 'n' -> out.append( '\n' );
                        case 'r' -> out.append( '\r' );
                        case 't' -> out.append( '\t' );
                        case 'u' -> {
                            if ( pos + 4 <= s.length() ) {
                                out.append( (char) Integer.parseInt( s.substring( pos, pos + 4 ), 16 ) );
                                pos += 4;
                            }
                        }
                        default -> out.append( esc );
                    }
                }
                else {
                    out.append( c );
                }
            }
            throw new IllegalArgumentException( "Unterminated string" );
        }

        private Boolean readBoolean() {
            if ( s.startsWith( "true", pos ) ) {
                pos += 4;
                return Boolean.TRUE;
            }
            if ( s.startsWith( "false", pos ) ) {
                pos += 5;
                return Boolean.FALSE;
            }
            throw new IllegalArgumentException( "Invalid boolean" );
        }

        private Number readNumber() {
            int start = pos;
            while ( pos < s.length() && "-0123456789.eE+".indexOf( s.charAt( pos ) ) >= 0 ) {
                pos++;
            }
            String num = s.substring( start, pos );
            if ( num.isEmpty() ) {
                throw new IllegalArgumentException( "Invalid value at " + pos );
            }
            return num.contains( "." ) ? Double.parseDouble( num ) : Long.parseLong( num );
        }

        private void expect( String kw ) {
            if ( !s.startsWith( kw, pos ) ) {
                throw new IllegalArgumentException( "Expected " + kw );
            }
            pos += kw.length();
        }

        private boolean peek( char c ) {
            return pos < s.length() && s.charAt( pos ) == c;
        }

        private void skipWs() {
            while ( pos < s.length() && Character.isWhitespace( s.charAt( pos ) ) ) {
                pos++;
            }
        }
    }
}
