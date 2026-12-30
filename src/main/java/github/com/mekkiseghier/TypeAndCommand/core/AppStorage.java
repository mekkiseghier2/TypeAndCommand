package github.com.mekkiseghier.TypeAndCommand.core;

import github.com.mekkiseghier.TypeAndCommand.input.ScanCodeEntry;
import github.com.mekkiseghier.TypeAndCommand.input.Shortcut;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.util.Duration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Instance-based non-blocking JSON persistence for application profiles, groups, kinds, and entries.
 */
public final class AppStorage {

    private final ObservableList<App> allApps;
    private final ObjectProperty<App> activeAppProperty;
    private final ObjectProperty<Gui> guiProperty;
    private final Path baseDir;
    private final Function<String, App> appResolver;

    private final ExecutorService saveExecutor = Executors.newSingleThreadExecutor( r -> {
    Thread t = new Thread( r, "typeandcommand-storage" );
    t.setDaemon( true );
    return t;
    } );

    private final Set<Object> observed = Collections.newSetFromMap( new IdentityHashMap<>() );
    private PauseTransition debounce;
    private volatile boolean loading = false;
    private volatile boolean autoSaveEnabled = false;

    public AppStorage(
            ObservableList<App> allApps,
            ObjectProperty<App> activeAppProperty,
            ObjectProperty<Gui> guiProperty,
            Path baseDir,
            Function<String, App> appResolver
    ) {
        this.allApps = Objects.requireNonNull( allApps, "allApps" );
        this.activeAppProperty = Objects.requireNonNull( activeAppProperty, "activeAppProperty" );
        this.guiProperty = Objects.requireNonNull( guiProperty, "guiProperty" );
        this.baseDir = Objects.requireNonNull( baseDir, "baseDir" );
        this.appResolver = Objects.requireNonNull( appResolver, "appResolver" );
    }

    public Path storageFile() {
        return baseDir.resolve( "apps.json" );
    }

    public void enableAutoSave() {
        Runnable setup = () -> {
        if ( autoSaveEnabled ) {
            return;
        }
        autoSaveEnabled = true;

        allApps.addListener( (ListChangeListener<App>) change -> {
        while ( change.next() ) {
            if ( change.wasAdded() ) {
                for ( App app : change.getAddedSubList() ) {
                    observeApp( app );
                }
            }
        }
        scheduleSave();
        } );

        guiProperty.addListener( ( obs, oldGui, newGui ) -> {
        App active = activeAppProperty.getValue();
        if ( active != null && newGui != null && active.guis.contains( newGui ) && active.selectedGui != newGui ) {
            active.selectedGui = newGui;
            scheduleSave();
        }
        } );

        for ( App app : allApps ) {
            observeApp( app );
        }

        Runtime.getRuntime().addShutdownHook( new Thread( this::shutdownExecutor, "typeandcommand-storage-shutdown" ) );
        };

        if ( Platform.isFxApplicationThread() ) {
            setup.run();
        }
        else {
            Platform.runLater( setup );
        }
    }

    private void observeApp( App app ) {
        if ( app == null || !observed.add( app ) ) {
            return;
        }
        app.kinds.addListener( (ListChangeListener<String>) c -> scheduleSave() );
        app.guis.addListener( (ListChangeListener<Gui>) change -> {
        while ( change.next() ) {
            if ( change.wasAdded() ) {
                for ( Gui gui : change.getAddedSubList() ) {
                    observeGui( gui );
                }
            }
        }
        scheduleSave();
        } );
        for ( Gui gui : app.guis ) {
            observeGui( gui );
        }
    }

    private void observeGui( Gui gui ) {
        if ( gui == null || !observed.add( gui ) ) {
            return;
        }
        gui.nameProperty.addListener( ( obs, o, n ) -> scheduleSave() );
        gui.entries.addListener( (ListChangeListener<Entry>) change -> {
        while ( change.next() ) {
            if ( change.wasAdded() ) {
                for ( Entry entry : change.getAddedSubList() ) {
                    observeEntry( entry );
                }
            }
        }
        scheduleSave();
        } );
        for ( Entry entry : gui.entries ) {
            observeEntry( entry );
        }
    }

    private void observeEntry( Entry entry ) {
        if ( entry == null || !observed.add( entry ) ) {
            return;
        }
        entry.nameProperty.addListener( ( obs, oldName, newName ) -> scheduleSave() );
        entry.descriptionProperty.addListener( ( obs, oldDesc, newDesc ) -> scheduleSave() );
        entry.tooltipProperty.addListener( ( obs, oldTip, newTip ) -> scheduleSave() );
        if ( entry instanceof CommandEntry ce ) {
            ce.kindProperty.addListener( ( obs, o, n ) -> scheduleSave() );
            ce.commandProperty.addListener( ( obs, o, n ) -> scheduleSave() );
        }
        else if ( entry instanceof ShortcutEntry se ) {
            se.shortcutsTextProperty.addListener( ( obs, o, n ) -> scheduleSave() );
        }
        else if ( entry instanceof TextEntry te ) {
            te.textProperty.addListener( ( obs, o, n ) -> scheduleSave() );
        }
    }

    public void scheduleSave() {
        if ( loading || !autoSaveEnabled ) {
            return;
        }
        Runnable trigger = () -> {
        if ( loading ) {
            return;
        }
        if ( debounce == null ) {
            debounce = new PauseTransition( Duration.millis( 350 ) );
            debounce.setOnFinished( e -> submitBackgroundSave() );
        }
        debounce.playFromStart();
        };

        if ( Platform.isFxApplicationThread() ) {
            trigger.run();
        }
        else {
            Platform.runLater( trigger );
        }
    }

    private void submitBackgroundSave() {
        if ( loading || saveExecutor.isShutdown() ) {
            return;
        }
        List<Object> snapshot = captureSnapshot();
        saveExecutor.submit( () -> writeSnapshot( snapshot ) );
    }

    public void flushSync() {
        if ( debounce != null ) {
            debounce.stop();
        }
        List<Object> snapshot = captureSnapshot();
        if ( saveExecutor.isShutdown() ) {
            writeSnapshot( snapshot );
            return;
        }
        Future<?> f = saveExecutor.submit( () -> writeSnapshot( snapshot ) );
        try {
            f.get( 3, TimeUnit.SECONDS );
        }
        catch ( Exception ignored ) {
        }
    }

    public void shutdown() {
        flushSync();
        shutdownExecutor();
    }

    private void shutdownExecutor() {
        saveExecutor.shutdown();
        try {
            saveExecutor.awaitTermination( 3, TimeUnit.SECONDS );
        }
        catch ( InterruptedException ignored ) {
            Thread.currentThread().interrupt();
        }
    }

    private List<Object> captureSnapshot() {
        List<Object> appsJson = new ArrayList<>();
        for ( App app : allApps ) {
            Map<String, Object> appObj = new LinkedHashMap<>();
            appObj.put( "path", app.path );
            appObj.put( "kinds", new ArrayList<>( app.kinds ) );
            appObj.put( "selectedGuiIndex", Math.max( 0, app.guis.indexOf( app.selectedGui ) ) );

            List<Object> guisJson = new ArrayList<>();
            for ( Gui gui : app.guis ) {
                Map<String, Object> guiObj = new LinkedHashMap<>();
                guiObj.put( "name", gui.getName() );
                guiObj.put( "deletable", gui.deletable );

                List<Object> entriesJson = new ArrayList<>();
                for ( Entry entry : gui.entries ) {
                    entriesJson.add( serializeEntry( entry ) );
                }
                guiObj.put( "entries", entriesJson );
                guisJson.add( guiObj );
            }
            appObj.put( "guis", guisJson );
            appsJson.add( appObj );
        }
        return appsJson;
    }

    private synchronized void writeSnapshot( List<Object> snapshot ) {
        try {
            Files.createDirectories( baseDir );
            String json = toJson( snapshot, 0 );
            Path target = storageFile();
            Path tmp = target.resolveSibling( "apps.json.tmp" );
            Files.writeString( tmp, json, StandardCharsets.UTF_8 );
            Files.move( tmp, target, StandardCopyOption.REPLACE_EXISTING );
        }
        catch ( IOException ignored ) {
        }
    }

    @SuppressWarnings( "unchecked" )
    public synchronized void load() throws IOException {
        Path file = storageFile();
        if ( !Files.exists( file ) ) {
            return;
        }
        String raw = Files.readString( file, StandardCharsets.UTF_8 );
        if ( raw.trim().isEmpty() ) {
            return;
        }
        Object parsed = new JsonParser( raw ).parseValue();
        if ( !( parsed instanceof List<?> ) ) {
            return;
        }

        loading = true;
        try {
            for ( Object item : (List<?>) parsed ) {
                if ( !( item instanceof Map<?, ?> ) ) {
                    continue;
                }
                Map<String, Object> appObj = (Map<String, Object>) item;
                String path = asString( appObj.get( "path" ), "" );
                App app = appResolver.apply( path );

                List<String> loadedKinds = asStringList( appObj.get( "kinds" ) );
                if ( loadedKinds.size() == 1
                     && app.kinds.size() == 1
                     && "command".equals( app.kinds.get( 0 ) ) ) {
                    app.kinds.setAll( loadedKinds.get( 0 ) );
                }

                Object guisRaw = appObj.get( "guis" );
                if ( guisRaw instanceof List<?> && !( (List<?>) guisRaw ).isEmpty() ) {
                    app.guis.clear();
                    for ( Object gItem : (List<?>) guisRaw ) {
                        if ( !( gItem instanceof Map<?, ?> ) ) {
                            continue;
                        }
                        Map<String, Object> guiObj = (Map<String, Object>) gItem;
                        Gui gui = new Gui( asString( guiObj.get( "name" ), "Default" ) );
                        gui.deletable = asBoolean( guiObj.get( "deletable" ), true );

                        Object entriesRaw = guiObj.get( "entries" );
                        if ( entriesRaw instanceof List<?> ) {
                            for ( Object eItem : (List<?>) entriesRaw ) {
                                if ( eItem instanceof Map<?, ?> ) {
                                    Entry entry = deserializeEntry( (Map<String, Object>) eItem );
                                    if ( entry != null ) {
                                        gui.entries.add( entry );
                                    }
                                }
                            }
                        }
                        app.guis.add( gui );
                    }
                    if ( app.guis.isEmpty() ) {
                        Gui fallback = new Gui( "Default" );
                        fallback.deletable = false;
                        app.guis.add( fallback );
                    }
                    int selIdx = asInt( appObj.get( "selectedGuiIndex" ), 0 );
                    if ( selIdx < 0 || selIdx >= app.guis.size() ) {
                        selIdx = 0;
                    }
                    app.selectedGui = app.guis.get( selIdx );
                }
            }
        }
        finally {
            loading = false;
        }
    }

    private static Map<String, Object> serializeEntry( Entry entry ) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put( "type", entry.getType() );
        m.put( "name", entry.getName() );
        m.put( "description", entry.getDescription() );
        m.put( "tooltip", entry.getTooltip() );
        m.put( "last_usage", entry.getLast_usage() );

        if ( entry instanceof CommandEntry ce ) {
            m.put( "appPath", ce.appPath );
            m.put( "kind", ce.getKind() );
            m.put( "command", ce.getCommand() );
        }
        else if ( entry instanceof ShortcutEntry se ) {
            m.put( "shortcutsText", se.getShortcutText() );
            m.put( "shortcuts", serializeShortcutList( se.getShortcuts() ) );
        }
        else if ( entry instanceof TextEntry te ) {
            m.put( "text", te.getText() );
        }
        return m;
    }

    @SuppressWarnings( "unchecked" )
    private static Entry deserializeEntry( Map<String, Object> m ) {
        String type = asString( m.get( "type" ), "" );
        String name = asString( m.get( "name" ), "Button 0" );
        String description = asString( m.get( "description" ), "" );
        String tooltip = asString( m.get( "tooltip" ), "" );
        long lastUsage = asLong( m.get( "last_usage" ), System.currentTimeMillis() );

        Entry entry;
        switch ( type ) {
            case "Command" -> {
                String appPath = asString( m.get( "appPath" ), "" );
                String kind = asString( m.get( "kind" ), "command" );
                String command = asString( m.get( "command" ), "" );
                CommandEntry ce = new CommandEntry( appPath, kind, command );
                ce.setName( name );
                ce.updateTooltip();
                entry = ce;
            }
            case "Shortcut" -> {
                List<Shortcut> list = deserializeShortcutList( m.get( "shortcuts" ) );
                ShortcutEntry se = new ShortcutEntry( name, list );
                String st = asString( m.get( "shortcutsText" ), "" );
                if ( !st.isEmpty() ) {
                    se.setShortcutsText( st );
                }
                entry = se;
            }
            case "Text" -> entry = new TextEntry( name, asString( m.get( "text" ), "" ) );
            default -> {
                return null;
            }
        }

        if ( !tooltip.isEmpty() ) {
            entry.setTooltip( tooltip );
        }
        entry.setDescription( description );
        entry.setLast_usage( lastUsage );
        return entry;
    }

    private static List<Object> serializeShortcutList( List<Shortcut> list ) {
        List<Object> out = new ArrayList<>();
        if ( list != null ) {
            for ( Shortcut s : list ) {
                Map<String, Object> sm = serializeShortcut( s );
                if ( sm != null ) {
                    out.add( sm );
                }
            }
        }
        return out;
    }

    private static Map<String, Object> serializeShortcut( Shortcut s ) {
        if ( s == null ) {
            return null;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put( "main", serializeScanCode( s.main ) );
        List<Object> mods = new ArrayList<>();
        if ( s.mods != null ) {
            for ( ScanCodeEntry mod : s.mods ) {
                Map<String, Object> mm = serializeScanCode( mod );
                if ( mm != null ) {
                    mods.add( mm );
                }
            }
        }
        m.put( "mods", mods );
        return m;
    }

    private static Map<String, Object> serializeScanCode( ScanCodeEntry sc ) {
        if ( sc == null ) {
            return null;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put( "sc", sc.sc() );
        m.put( "extended", sc.extended() );
        return m;
    }

    @SuppressWarnings( "unchecked" )
    private static List<Shortcut> deserializeShortcutList( Object raw ) {
        List<Shortcut> out = new ArrayList<>();
        if ( raw instanceof List<?> ) {
            for ( Object item : (List<?>) raw ) {
                if ( item instanceof Map<?, ?> ) {
                    Shortcut s = deserializeShortcut( (Map<String, Object>) item );
                    if ( s != null ) {
                        out.add( s );
                    }
                }
            }
        }
        return out;
    }

    @SuppressWarnings( "unchecked" )
    private static Shortcut deserializeShortcut( Map<String, Object> m ) {
        ScanCodeEntry main = m.get( "main" ) instanceof Map<?, ?>
                             ? deserializeScanCode( (Map<String, Object>) m.get( "main" ) )
                             : null;
        List<ScanCodeEntry> mods = new ArrayList<>();
        Object modsRaw = m.get( "mods" );
        if ( modsRaw instanceof List<?> ) {
            for ( Object modItem : (List<?>) modsRaw ) {
                if ( modItem instanceof Map<?, ?> ) {
                    ScanCodeEntry mod = deserializeScanCode( (Map<String, Object>) modItem );
                    if ( mod != null ) {
                        mods.add( mod );
                    }
                }
            }
        }
        return new Shortcut( main, mods );
    }

    private static ScanCodeEntry deserializeScanCode( Map<String, Object> m ) {
        int sc = asInt( m.get( "sc" ), -1 );
        boolean ext = asBoolean( m.get( "extended" ), false );
        return new ScanCodeEntry( sc, ext );
    }

    private static String asString( Object o, String def ) {
        return o == null ? def : String.valueOf( o );
    }

    private static boolean asBoolean( Object o, boolean def ) {
        if ( o instanceof Boolean b ) return b;
        if ( o instanceof String s ) return Boolean.parseBoolean( s );
        return def;
    }

    private static int asInt( Object o, int def ) {
        if ( o instanceof Number n ) return n.intValue();
        try {
            return o == null ? def : Integer.parseInt( String.valueOf( o ) );
        }
        catch ( NumberFormatException e ) {
            return def;
        }
    }

    private static long asLong( Object o, long def ) {
        if ( o instanceof Number n ) return n.longValue();
        try {
            return o == null ? def : Long.parseLong( String.valueOf( o ) );
        }
        catch ( NumberFormatException e ) {
            return def;
        }
    }

    private static List<String> asStringList( Object o ) {
        List<String> out = new ArrayList<>();
        if ( o instanceof List<?> ) {
            for ( Object item : (List<?>) o ) {
                if ( item != null ) {
                    String s = String.valueOf( item ).trim();
                    if ( !s.isEmpty() ) {
                        out.add( s );
                    }
                }
            }
        }
        return out;
    }

    @SuppressWarnings( "unchecked" )
    private static String toJson( Object val, int indent ) {
        if ( val == null ) return "null";
        if ( val instanceof Boolean || val instanceof Number ) return val.toString();
        if ( val instanceof String s ) return quote( s );
        String pad = "  ".repeat( indent );
        String childPad = "  ".repeat( indent + 1 );
        if ( val instanceof List<?> list ) {
            if ( list.isEmpty() ) return "[]";
            StringBuilder sb = new StringBuilder( "[\n" );
            for ( int i = 0; i < list.size(); i++ ) {
                if ( i > 0 ) sb.append( ",\n" );
                sb.append( childPad ).append( toJson( list.get( i ), indent + 1 ) );
            }
            return sb.append( "\n" ).append( pad ).append( "]" ).toString();
        }
        if ( val instanceof Map<?, ?> ) {
            Map<String, Object> map = (Map<String, Object>) val;
            if ( map.isEmpty() ) return "{}";
            StringBuilder sb = new StringBuilder( "{\n" );
            int i = 0;
            for ( Map.Entry<String, Object> e : map.entrySet() ) {
                if ( i++ > 0 ) sb.append( ",\n" );
                sb.append( childPad ).append( quote( e.getKey() ) ).append( ": " ).append( toJson( e.getValue(), indent + 1 ) );
            }
            return sb.append( "\n" ).append( pad ).append( "}" ).toString();
        }
        return quote( String.valueOf( val ) );
    }

    private static String quote( String s ) {
        StringBuilder sb = new StringBuilder( "\"" );
        for ( int i = 0; i < s.length(); i++ ) {
            char c = s.charAt( i );
            switch ( c ) {
                case '"' -> sb.append( "\\\"" );
                case '\\' -> sb.append( "\\\\" );
                case '\b' -> sb.append( "\\b" );
                case '\f' -> sb.append( "\\f" );
                case '\n' -> sb.append( "\\n" );
                case '\r' -> sb.append( "\\r" );
                case '\t' -> sb.append( "\\t" );
                default -> {
                    if ( c < 0x20 ) sb.append( String.format( "\\u%04x", (int) c ) );
                    else sb.append( c );
                }
            }
        }
        return sb.append( "\"" ).toString();
    }

    private static final class JsonParser {
        private final String s;
        private int pos;

        JsonParser( String s ) {
            this.s = s;
        }

        Object parseValue() {
            skipWs();
            if ( pos >= s.length() ) return null;
            char c = s.charAt( pos );
            if ( c == '{' ) return parseObject();
            if ( c == '[' ) return parseArray();
            if ( c == '"' ) return parseString();
            if ( c == 't' && s.startsWith( "true", pos ) ) {
                pos += 4;
                return Boolean.TRUE;
            }
            if ( c == 'f' && s.startsWith( "false", pos ) ) {
                pos += 5;
                return Boolean.FALSE;
            }
            if ( c == 'n' && s.startsWith( "null", pos ) ) {
                pos += 4;
                return null;
            }
            return parseNumber();
        }

        private Map<String, Object> parseObject() {
            Map<String, Object> map = new LinkedHashMap<>();
            pos++;
            skipWs();
            if ( pos < s.length() && s.charAt( pos ) == '}' ) {
                pos++;
                return map;
            }
            while ( pos < s.length() ) {
                skipWs();
                String key = parseString();
                skipWs();
                if ( pos < s.length() && s.charAt( pos ) == ':' ) pos++;
                Object val = parseValue();
                map.put( key, val );
                skipWs();
                if ( pos < s.length() && s.charAt( pos ) == ',' ) {
                    pos++;
                    continue;
                }
                if ( pos < s.length() && s.charAt( pos ) == '}' ) {
                    pos++;
                    break;
                }
                break;
            }
            return map;
        }

        private List<Object> parseArray() {
            List<Object> list = new ArrayList<>();
            pos++;
            skipWs();
            if ( pos < s.length() && s.charAt( pos ) == ']' ) {
                pos++;
                return list;
            }
            while ( pos < s.length() ) {
                list.add( parseValue() );
                skipWs();
                if ( pos < s.length() && s.charAt( pos ) == ',' ) {
                    pos++;
                    continue;
                }
                if ( pos < s.length() && s.charAt( pos ) == ']' ) {
                    pos++;
                    break;
                }
                break;
            }
            return list;
        }

        private String parseString() {
            pos++;
            StringBuilder sb = new StringBuilder();
            while ( pos < s.length() ) {
                char c = s.charAt( pos++ );
                if ( c == '"' ) return sb.toString();
                if ( c == '\\' && pos < s.length() ) {
                    char esc = s.charAt( pos++ );
                    switch ( esc ) {
                        case '"' -> sb.append( '"' );
                        case '\\' -> sb.append( '\\' );
                        case '/' -> sb.append( '/' );
                        case 'b' -> sb.append( '\b' );
                        case 'f' -> sb.append( '\f' );
                        case 'n' -> sb.append( '\n' );
                        case 'r' -> sb.append( '\r' );
                        case 't' -> sb.append( '\t' );
                        case 'u' -> {
                            if ( pos + 4 <= s.length() ) {
                                sb.append( (char) Integer.parseInt( s.substring( pos, pos + 4 ), 16 ) );
                                pos += 4;
                            }
                        }
                        default -> sb.append( esc );
                    }
                }
                else {
                    sb.append( c );
                }
            }
            return sb.toString();
        }

        private Number parseNumber() {
            int start = pos;
            while ( pos < s.length() ) {
                char c = s.charAt( pos );
                if ( Character.isDigit( c ) || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E' ) pos++;
                else break;
            }
            String num = s.substring( start, pos );
            if ( num.isEmpty() ) {
                if ( pos < s.length() ) pos++;
                return 0L;
            }
            try {
                if ( num.contains( "." ) || num.contains( "e" ) || num.contains( "E" ) ) {
                    return Double.parseDouble( num );
                }
                return Long.parseLong( num );
            }
            catch ( NumberFormatException ignored ) {
                return 0L;
            }
        }

        private void skipWs() {
            while ( pos < s.length() && Character.isWhitespace( s.charAt( pos ) ) ) pos++;
        }
    }
}
