package github.com.mekkiseghier.TypeAndCommand.tools.notepad;

import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.IndexRange;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeType;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.transform.Shear;
import javafx.util.Duration;
import org.fxmisc.richtext.CharacterHit;
import org.fxmisc.richtext.StyledTextArea;
import org.fxmisc.richtext.model.StyleSpan;
import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.TwoDimensional;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

import static github.com.mekkiseghier.TypeAndCommand.tools.notepad.NotePad.Align;
import static github.com.mekkiseghier.TypeAndCommand.tools.notepad.NotePad.ListType;
import static github.com.mekkiseghier.TypeAndCommand.tools.notepad.NotepadMenu.Command;

/**
 * Rich-text editor backing NotePad.
 *
 * <p>Provides snapshot-based undo/redo (including document background color),
 * strict bounds validation, O(log N) paragraph offset lookups, cached font
 * resolution, generation-guarded async updates, and thread-safe atomic
 * auto-saving (the JVM shutdown hook writes only the last serialized snapshot
 * captured on the FX thread).
 */
class NotePadTextArea extends StyledTextArea<ParStyle, String> {

    static final String DOC_MAGIC = "#TYPEANDCOMMAND_NOTE_V1";
    static final String LEGACY_DOC_MAGIC = "#CROWNBOARD_NOTE_V1";
    static final String DEFAULT_BG = "#ffffff";
    static final double MIN_BG_OPACITY = 0.05;

    private static final Path DEFAULT_SAVE_PATH = Path.of(
            System.getProperty( "user.home" ), ".typeandcommand", "notepad_doc.dat"
    );

    static boolean isSupportedDocument( String raw ) {
        return raw != null && ( raw.startsWith( DOC_MAGIC ) || raw.startsWith( LEGACY_DOC_MAGIC ) );
    }

    private static final PseudoClass DARK_BG = PseudoClass.getPseudoClass( "dark-bg" );
    private static final String[] BULLETS = { "\u2022", "\u25E6", "\u25AA" };

    private static final String BOLD = "-fx-font-weight";
    private static final String ITALIC = "-fx-font-style";
    private static final String UNDERLINE = "-fx-underline";
    private static final String STRIKE = "-fx-strikethrough";
    private static final String FILL = "-fx-fill";
    private static final String SIZE = "-fx-font-size";
    private static final String FAMILY = "-fx-font-family";
    private static final String HIGHLIGHT = "-rtfx-background-color";
    private static final String TRANSLATE_Y = "-fx-translate-y";

    private static final Set<String> SAFE_TEXT_CSS_KEYS = Set.of(
            UNDERLINE, STRIKE, FILL, HIGHLIGHT, TRANSLATE_Y
    );

    private static final String DEFAULT_FAMILY = NotepadMenu.resolveDefaultFamily( Font.getFamilies() );
    private static final Color DEFAULT_HIGHLIGHT = Color.YELLOW;
    private static final double DEFAULT_SIZE = 14;
    private static final double SCRIPT_SCALE = 0.65;
    private static final double SUPER_RISE = 0.4;
    private static final double SUB_DROP = 0.2;
    private static final double MARKER_WIDTH = 26;
    private static final int MIN_FONT = 8;
    private static final int MAX_FONT = 100;
    private static final int MAX_UNDO = 120;
    private static final long UNDO_COALESCE_MS = 500;

    // Caches exact font-name lookup (or empty string if default Font.font suffices) to avoid enumerating system fonts per span.
    private static final Map<String, String> RESOLVED_FONT_NAME_CACHE = new ConcurrentHashMap<>();

    private enum EditKind { NONE, INSERT, DELETE, OTHER }

    private record DocSnapshot(
            List<String> parTexts,
            List<ParStyle> parStyles,
            List<List<StyleSpan<String>>> parSpans,
            String bgHex,
            int caret,
            int anchor
    ) {
        boolean contentEquals( DocSnapshot other ) {
            return other != null
                   && parTexts.equals( other.parTexts )
                   && parStyles.equals( other.parStyles )
                   && parSpans.equals( other.parSpans )
                   && Objects.equals( bgHex, other.bgHex );
        }
    }

    private final Map<KeyCombination, Runnable> shortcuts = new LinkedHashMap<>();
    private final NotepadMenu notepadMenu = new NotepadMenu();
    private final ContextMenu editContextMenu = new ContextMenu();
    private final Text markerMeasureHelper = new Text();
    private final BooleanProperty dirty = new SimpleBooleanProperty( false );
    private final Path savePath;
    private final PauseTransition autoSaveDebounce = new PauseTransition( Duration.millis( 600 ) );
    private final Thread shutdownHook;

    private final Deque<DocSnapshot> undoStack = new ArrayDeque<>();
    private final Deque<DocSnapshot> redoStack = new ArrayDeque<>();

    private Consumer<ContextMenuEvent> onMenuRequested = e -> {
    };
    private Consumer<Boolean> onFindRequested = replace -> {
    };
    private Consumer<Background> onBackgroundChanged = bg -> {
    };

    private boolean hasActiveGraphics;
    private boolean syncing;
    private boolean loading;
    private boolean restoringHistory;
    private boolean batchingEdit;
    private boolean applyingPending;
    private boolean refreshQueued;
    private boolean shutDown;
    private boolean darkBg;

    private long docGeneration;
    private Map<String, String> pendingStyle;
    private String lastSignature = "";
    private DocSnapshot lastObservedSnapshot;
    private DocSnapshot savedSnapshot;
    private long lastTypingEditMs;
    private EditKind lastEditKind = EditKind.NONE;
    private boolean lastEditWasWhitespace;

    private String currentBgHex = DEFAULT_BG;
    private String committedBgHex = DEFAULT_BG;
    private volatile String lastSerializedDoc;

    // =========================================================================
    // Construction & Lifecycle
    // =========================================================================

    NotePadTextArea( Win32Bridge win32Bridge, Path savePath ) {
        super(
                ParStyle.DEFAULT,
                ( flow, ps ) -> flow.setTextAlignment( ps != null ? ps.textAlignment() : ParStyle.DEFAULT.textAlignment() ),
                "",
                NotePadTextArea::applyRunStyle
        );
        this.savePath = savePath != null ? savePath : DEFAULT_SAVE_PATH;
        this.shutdownHook = new Thread( this::flushCachedDocToDisk, "TypeAndCommand-NotePad-Save" );
        Runtime.getRuntime().addShutdownHook( shutdownHook );

        getStyleClass().add( "kb-notepad-ta" );

        setNoteColor( DEFAULT_BG, false );
        committedBgHex = currentBgHex;
        registerShortcuts();
        show();
        if ( win32Bridge != null ) {
            win32Bridge.attachFocus( this );
        }
        sceneProperty().addListener( ( obs, oldScene, newScene ) -> {
        if ( newScene != null ) {
            applyCurrentBackground();
        }
        } );
        Platform.runLater( () -> {
        if ( !shutDown ) {
            applyCurrentBackground();
        }
        } );

        autoSaveDebounce.setOnFinished( e -> {
        if ( !shutDown ) {
            saveToDefaultFile();
        }
        } );

        richChanges().subscribe( ch -> {
        if ( loading || restoringHistory || shutDown ) {
            return;
        }
        int remLen = ch.getRemoved().length();
        int insLen = ch.getInserted().length();
        if ( applyingPending ) {
            markDirtyAndScheduleSave();
            return;
        }
        if ( !batchingEdit && pendingStyle != null && remLen == 0 && insLen > 0 ) {
            int start = ch.getPosition();
            int end = start + insLen;
            String css = join( pendingStyle );
            long gen = docGeneration;
            String insTxt = insLen == 1 ? ch.getInserted().getText() : "";
            recordUndoFromChange( 0, insLen, insTxt, "" );
            markDirtyAndScheduleSave();
            Platform.runLater( () -> {
            if ( shutDown || loading || restoringHistory || gen != docGeneration ) {
                return;
            }
            int docLen = getLength();
            if ( start < 0 || end <= start || end > docLen ) {
                return;
            }
            applyingPending = true;
            try {
                setStyle( start, end, css );
                lastObservedSnapshot = captureSnapshot();
            }
            finally {
                applyingPending = false;
            }
            } );
            return;
        }
        markDirtyAndScheduleSave();
        if ( !batchingEdit ) {
            String insTxt = insLen == 1 ? ch.getInserted().getText() : "";
            String remTxt = remLen == 1 ? ch.getRemoved().getText() : "";
            recordUndoFromChange( remLen, insLen, insTxt, remTxt );
        }
        } );

        loadFromDefaultFile();
        resetUndoHistory( true );
        refreshSerializedCache();
    }

    void shutdown() {
        shutDown = true;
        autoSaveDebounce.stop();
        try {
            Runtime.getRuntime().removeShutdownHook( shutdownHook );
        }
        catch ( IllegalStateException ignored ) {
            // JVM shutdown already in progress.
        }
        if ( Platform.isFxApplicationThread() ) {
            saveToDefaultFile();
        }
        else {
            flushCachedDocToDisk();
        }
    }

    private void markDirtyAndScheduleSave() {
        dirty.set( true );
        scheduleAutoSave();
    }

    // =========================================================================
    // Undo / Redo Snapshot History
    // =========================================================================

    private DocSnapshot captureSnapshot() {
        int pCount = getParagraphs().size();
        int totalLen = getLength();
        List<String> texts = new ArrayList<>( pCount );
        List<ParStyle> styles = new ArrayList<>( pCount );
        List<List<StyleSpan<String>>> allSpans = new ArrayList<>( pCount );
        int pos = 0;
        for ( int i = 0; i < pCount; i++ ) {
            String pText = getParagraph( i ).getText();
            int pLen = pText.length();
            texts.add( pText );
            styles.add( styleOf( i ) );
            List<StyleSpan<String>> copy = new ArrayList<>();
            if ( pLen > 0 && pos >= 0 && pos + pLen <= totalLen ) {
                for ( StyleSpan<String> span : getStyleSpans( pos, pos + pLen ) ) {
                    copy.add( new StyleSpan<>( span.getStyle() == null ? "" : span.getStyle(), span.getLength() ) );
                }
            }
            allSpans.add( copy );
            pos += pLen + 1;
        }
        return new DocSnapshot(
                texts,
                styles,
                allSpans,
                normalizeBgHex( committedBgHex ),
                clampInt( getCaretPosition(), 0, totalLen ),
                clampInt( getAnchor(), 0, totalLen )
        );
    }

    private void resetUndoHistory( boolean markCleanBaseline ) {
        undoStack.clear();
        redoStack.clear();
        breakUndoGroup();
        getUndoManager().forgetHistory();
        lastObservedSnapshot = captureSnapshot();
        if ( markCleanBaseline ) {
            savedSnapshot = lastObservedSnapshot;
        }
    }

    private void pushUndoSnapshot( DocSnapshot snap ) {
        if ( snap == null ) {
            return;
        }
        if ( !undoStack.isEmpty() && snap.contentEquals( undoStack.peek() ) ) {
            return;
        }
        undoStack.push( snap );
        while ( undoStack.size() > MAX_UNDO ) {
            undoStack.removeLast();
        }
    }

    private void breakUndoGroup() {
        lastTypingEditMs = 0;
        lastEditKind = EditKind.NONE;
        lastEditWasWhitespace = false;
    }

    private void recordUndoFromChange( int remLen, int insLen, String insTxt, String remTxt ) {
        if ( remLen == 0 && insLen == 0 ) {
            lastObservedSnapshot = captureSnapshot();
            return;
        }
        EditKind kind = remLen == 0 ? EditKind.INSERT : ( insLen == 0 ? EditKind.DELETE : EditKind.OTHER );
        boolean isNewline = "\n".equals( insTxt ) || "\n".equals( remTxt ) || ( remTxt != null && remTxt.indexOf( '\n' ) >= 0 );
        boolean isWs = insLen == 1 && insTxt != null && !insTxt.isEmpty() && Character.isWhitespace( insTxt.charAt( 0 ) );
        long now = System.currentTimeMillis();

        boolean startNewGroup = lastObservedSnapshot == null
                                || lastTypingEditMs == 0
                                || ( now - lastTypingEditMs ) > UNDO_COALESCE_MS
                                || kind != lastEditKind
                                || kind == EditKind.OTHER
                                || insLen > 1
                                || remLen > 1
                                || isNewline
                                || ( kind == EditKind.INSERT && !lastEditWasWhitespace && isWs );

        DocSnapshot after = captureSnapshot();
        if ( startNewGroup && lastObservedSnapshot != null && !after.contentEquals( lastObservedSnapshot ) ) {
            pushUndoSnapshot( lastObservedSnapshot );
            redoStack.clear();
        }
        lastObservedSnapshot = after;
        lastTypingEditMs = now;
        lastEditKind = kind;
        lastEditWasWhitespace = isWs;
    }

    void runUndoBatch( Runnable action ) {
        if ( action == null ) {
            return;
        }
        if ( loading || restoringHistory || batchingEdit ) {
            action.run();
            return;
        }
        DocSnapshot before = lastObservedSnapshot != null ? lastObservedSnapshot : captureSnapshot();
        batchingEdit = true;
        try {
            action.run();
        }
        finally {
            batchingEdit = false;
            DocSnapshot after = captureSnapshot();
            if ( !after.contentEquals( before ) ) {
                pushUndoSnapshot( before );
                redoStack.clear();
                lastObservedSnapshot = after;
            }
            breakUndoGroup();
        }
    }

    private void restoreSnapshot( DocSnapshot snap ) {
        if ( snap == null ) {
            return;
        }
        docGeneration++;
        restoringHistory = true;
        loading = true;
        try {
            pendingStyle = null;
            applyDocumentModel( snap.parTexts(), snap.parStyles(), snap.parSpans(), snap.bgHex() );
            int max = getLength();
            selectRange( clampInt( snap.anchor(), 0, max ), clampInt( snap.caret(), 0, max ) );
            getUndoManager().forgetHistory();
            lastObservedSnapshot = captureSnapshot();
            breakUndoGroup();
            dirty.set( savedSnapshot == null || !lastObservedSnapshot.contentEquals( savedSnapshot ) );
        }
        finally {
            loading = false;
            restoringHistory = false;
        }
        scheduleGraphicsRefresh();
        refreshMenu();
        scheduleAutoSave();
        requestFollowCaret();
    }

    private void applyDocumentModel(
            List<String> parTexts,
            List<ParStyle> parStyles,
            List<List<StyleSpan<String>>> parSpans,
            String bgHex
    ) {
        if ( bgHex != null ) {
            String safeBg = normalizeBgHex( bgHex );
            currentBgHex = safeBg;
            committedBgHex = safeBg;
            applyCurrentBackground();
        }

        String joined = parTexts.isEmpty() ? "" : String.join( "\n", parTexts );
        replaceText( 0, getLength(), joined );

        int pCount = getParagraphs().size();
        int totalLen = getLength();
        if ( totalLen > 0 ) {
            setStyle( 0, totalLen, "" );
        }
        if ( parTexts.isEmpty() ) {
            if ( pCount > 0 ) {
                setParagraphStyle( 0, ParStyle.DEFAULT );
            }
            return;
        }

        int applyCount = Math.min( parTexts.size(), pCount );
        for ( int i = 0; i < applyCount; i++ ) {
            ParStyle ps = ( parStyles != null && i < parStyles.size() && parStyles.get( i ) != null )
                          ? parStyles.get( i )
                          : ParStyle.DEFAULT;
            setParagraphStyle( i, ps );

            if ( parSpans == null || i >= parSpans.size() || parSpans.get( i ) == null ) {
                continue;
            }
            int pStart = paragraphStart( i );
            int pEnd = Math.min( totalLen, pStart + getParagraph( i ).length() );
            int pos = pStart;
            for ( StyleSpan<String> span : parSpans.get( i ) ) {
                if ( span == null ) {
                    continue;
                }
                int len = Math.max( 0, span.getLength() );
                int from = clampInt( pos, pStart, pEnd );
                int to = clampInt( pos + len, from, pEnd );
                String css = span.getStyle();
                if ( from < to && css != null && !css.isEmpty() ) {
                    setStyle( from, to, css );
                }
                pos += len;
            }
        }
    }

    @Override
    public boolean isUndoAvailable() {
        return !undoStack.isEmpty();
    }

    @Override
    public boolean isRedoAvailable() {
        return !redoStack.isEmpty();
    }

    @Override
    public void undo() {
        if ( undoStack.isEmpty() ) {
            return;
        }
        DocSnapshot current = captureSnapshot();
        DocSnapshot target = undoStack.pop();
        redoStack.push( current );
        while ( redoStack.size() > MAX_UNDO ) {
            redoStack.removeLast();
        }
        restoreSnapshot( target );
    }

    @Override
    public void redo() {
        if ( redoStack.isEmpty() ) {
            return;
        }
        DocSnapshot current = captureSnapshot();
        DocSnapshot target = redoStack.pop();
        pushUndoSnapshot( current );
        restoreSnapshot( target );
    }

    // =========================================================================
    // Text Run Styling & Cached Font Resolution
    // =========================================================================

    private static void applyRunStyle( Text text, String css ) {
        text.strokeProperty().unbind();
        text.setStroke( null );
        text.setStrokeWidth( 0 );
        text.getTransforms().clear();

        Map<String, String> p = parse( css );
        boolean wantBold = "bold".equalsIgnoreCase( p.get( BOLD ) );
        boolean wantItalic = "italic".equalsIgnoreCase( p.get( ITALIC ) );

        StringBuilder nonFontCss = new StringBuilder();
        for ( Map.Entry<String, String> e : p.entrySet() ) {
            String k = e.getKey();
            String v = e.getValue();
            if ( v != null && !v.isBlank() && SAFE_TEXT_CSS_KEYS.contains( k ) ) {
                nonFontCss.append( k ).append( ": " ).append( sanitizeCssValue( v ) ).append( "; " );
            }
        }
        text.setStyle( nonFontCss.toString() );

        String family = familyOf( p );
        double rawSize = pxOf( p.get( SIZE ), DEFAULT_SIZE );
        double size = ( Double.isFinite( rawSize ) && rawSize > 0 ) ? Math.max( 4.0, Math.min( 200.0, rawSize ) ) : DEFAULT_SIZE;
        FontWeight weight = wantBold ? FontWeight.BOLD : FontWeight.NORMAL;
        FontPosture posture = wantItalic ? FontPosture.ITALIC : FontPosture.REGULAR;

        Font resolved = resolveFont( family, weight, posture, size );
        text.setFont( resolved );

        String resolvedStyle = resolved.getStyle() == null ? "" : resolved.getStyle().toLowerCase( Locale.ROOT );
        boolean hasRealBold = resolvedStyle.contains( "bold" )
                              || resolvedStyle.contains( "black" )
                              || resolvedStyle.contains( "heavy" )
                              || resolvedStyle.contains( "semibold" )
                              || resolvedStyle.contains( "demi" );
        boolean hasRealItalic = resolvedStyle.contains( "italic" ) || resolvedStyle.contains( "oblique" );

        if ( wantBold && !hasRealBold ) {
            text.setStrokeType( StrokeType.CENTERED );
            text.setStrokeWidth( Math.max( 0.45, size * 0.035 ) );
            text.strokeProperty().bind( text.fillProperty() );
        }
        if ( wantItalic && !hasRealItalic ) {
            text.getTransforms().add( new Shear( -0.2, 0, 0, size * 0.8 ) );
        }
    }

    private static Font resolveFont( String family, FontWeight weight, FontPosture posture, double size ) {
        String safeFamily = ( family == null || family.isBlank() ) ? DEFAULT_FAMILY : family;
        String cacheKey = safeFamily + '\0' + weight.name() + '\0' + posture.name();
        String cachedName = RESOLVED_FONT_NAME_CACHE.get( cacheKey );
        if ( cachedName != null ) {
            return cachedName.isEmpty()
                   ? Font.font( safeFamily, weight, posture, size )
                   : Font.font( cachedName, size );
        }

        Font candidate = Font.font( safeFamily, weight, posture, size );
        boolean wantBold = weight == FontWeight.BOLD;
        boolean wantItalic = posture == FontPosture.ITALIC;
        String style = candidate.getStyle() == null ? "" : candidate.getStyle().toLowerCase( Locale.ROOT );
        boolean boldOk = !wantBold || style.contains( "bold" ) || style.contains( "semibold" );
        boolean italicOk = !wantItalic || style.contains( "italic" ) || style.contains( "oblique" );
        if ( boldOk && italicOk ) {
            RESOLVED_FONT_NAME_CACHE.put( cacheKey, "" );
            return candidate;
        }

        for ( String name : Font.getFontNames( safeFamily ) ) {
            String low = name.toLowerCase( Locale.ROOT );
            boolean nameBold = low.contains( "bold" ) || low.contains( "semibold" ) || low.contains( "demi" );
            boolean nameItalic = low.contains( "italic" ) || low.contains( "oblique" );
            if ( nameBold == wantBold && nameItalic == wantItalic ) {
                RESOLVED_FONT_NAME_CACHE.put( cacheKey, name );
                return Font.font( name, size );
            }
        }
        RESOLVED_FONT_NAME_CACHE.put( cacheKey, "" );
        return candidate;
    }

    // =========================================================================
    // Document Properties & Background Handling
    // =========================================================================

    NotepadMenu getNotepadMenu() {
        return notepadMenu;
    }

    BooleanProperty dirtyProperty() {
        return dirty;
    }

    boolean isDirty() {
        return dirty.get();
    }

    void markSaved() {
        savedSnapshot = captureSnapshot();
        dirty.set( false );
    }

    void setOnMenuRequested( Consumer<ContextMenuEvent> handler ) {
        this.onMenuRequested = handler == null ? e -> {
        } : handler;
    }

    void setOnFindRequested( Consumer<Boolean> handler ) {
        this.onFindRequested = handler == null ? replace -> {
        } : handler;
    }

    private static Color parseBgColor( String color ) {
        Color parsed;
        if ( color == null || color.isBlank() ) {
            parsed = Color.web( DEFAULT_BG );
        }
        else {
            try {
                parsed = Color.web( color.trim() );
            }
            catch ( IllegalArgumentException e ) {
                parsed = Color.web( DEFAULT_BG );
            }
        }
        if ( parsed.getOpacity() < MIN_BG_OPACITY ) {
            return Color.color( parsed.getRed(), parsed.getGreen(), parsed.getBlue(), MIN_BG_OPACITY );
        }
        return parsed;
    }

    private static String normalizeBgHex( String color ) {
        return Utils.toWebColor( parseBgColor( color ) );
    }

    Color getBackgroundColor() {
        return parseBgColor( currentBgHex );
    }

    void setNoteColor( String color ) {
        setNoteColor( color, true );
    }

    void previewNoteColor( String color ) {
        setNoteColor( color, false );
    }

    private void setNoteColor( String color, boolean commit ) {
        String prevCommittedHex = normalizeBgHex( committedBgHex );
        String nextHex = normalizeBgHex( color );

        if ( !loading && !restoringHistory && commit && !Objects.equals( prevCommittedHex, nextHex ) ) {
            DocSnapshot before = lastObservedSnapshot != null ? lastObservedSnapshot : captureSnapshot();
            pushUndoSnapshot( before );
            redoStack.clear();
            breakUndoGroup();
        }

        currentBgHex = nextHex;
        if ( commit || loading || restoringHistory ) {
            committedBgHex = nextHex;
        }
        applyCurrentBackground();

        if ( !loading && !restoringHistory && commit ) {
            lastObservedSnapshot = captureSnapshot();
            dirty.set( savedSnapshot == null || !lastObservedSnapshot.contentEquals( savedSnapshot ) );
            scheduleGraphicsRefresh();
            refreshMenu();
            scheduleAutoSave();
        }
    }

    void setOnBackgroundChanged( Consumer<Background> listener ) {
        this.onBackgroundChanged = listener != null ? listener : bg -> {
        };
        applyCurrentBackground();
    }

    void refreshBackground() {
        applyCurrentBackground();
    }

    private void applyCurrentBackground() {
        Color parsed = parseBgColor( currentBgHex );
        currentBgHex = Utils.toWebColor( parsed );
        Background bg = new Background( new BackgroundFill( parsed, new CornerRadii( 0, 0, 2, 2, false ), Insets.EMPTY ) );
        setBackground( Background.EMPTY );
        setStyle( "-fx-background-color: transparent; -fx-background-insets: 0;" );
        onBackgroundChanged.accept( bg );
        double lum = 0.299 * parsed.getRed() + 0.587 * parsed.getGreen() + 0.114 * parsed.getBlue();
        darkBg = lum < 0.45;
        pseudoClassStateChanged( DARK_BG, darkBg );
    }

    // =========================================================================
    // Serialization & Atomic Persistence
    // =========================================================================

    void newDocument() {
        docGeneration++;
        loading = true;
        try {
            pendingStyle = null;
            applyDocumentModel( List.of(), List.of(), List.of(), DEFAULT_BG );
            resetUndoHistory( true );
            lastSignature = "";
            dirty.set( false );
            scheduleGraphicsRefresh();
        }
        finally {
            loading = false;
        }
        refreshMenu();
        refreshSerializedCache();
        scheduleAutoSave();
        requestFocus();
    }

    void scheduleAutoSave() {
        if ( !loading && !shutDown ) {
            autoSaveDebounce.playFromStart();
        }
    }

    private void refreshSerializedCache() {
        lastSerializedDoc = serializeDocument();
    }

    synchronized void saveToDefaultFile() {
        String content = Platform.isFxApplicationThread() ? serializeDocument() : lastSerializedDoc;
        if ( content == null ) {
            return;
        }
        lastSerializedDoc = content;
        writeAtomic( savePath, content );
    }

    private synchronized void flushCachedDocToDisk() {
        String content = lastSerializedDoc;
        if ( content != null ) {
            writeAtomic( savePath, content );
        }
    }

    private static void writeAtomic( Path target, String content ) {
        try {
            Path parent = target.getParent();
            if ( parent != null ) {
                Files.createDirectories( parent );
            }
            Path tmp = Files.createTempFile( parent, target.getFileName().toString() + ".", ".tmp" );
            try {
                Files.writeString( tmp, content, StandardCharsets.UTF_8 );
                try {
                    Files.move( tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING );
                }
                catch ( AtomicMoveNotSupportedException e ) {
                    Files.move( tmp, target, StandardCopyOption.REPLACE_EXISTING );
                }
            }
            finally {
                Files.deleteIfExists( tmp );
            }
        }
        catch ( IOException ex ) {
            ex.printStackTrace();
        }
    }

    void loadFromDefaultFile() {
        if ( !Files.exists( savePath ) ) {
            loadWelcomeDocument();
            return;
        }
        try {
            String raw = Files.readString( savePath, StandardCharsets.UTF_8 );
            if ( isSupportedDocument( raw ) ) {
                deserializeDocument( raw );
            }
        }
        catch ( IOException ex ) {
            ex.printStackTrace();
        }
    }

    private void loadWelcomeDocument() {
        try ( InputStream in = NotePadTextArea.class.getResourceAsStream( "/welcome/notepad_doc.dat" ) ) {
            if ( in != null ) {
                String raw = new String( in.readAllBytes(), StandardCharsets.UTF_8 );
                if ( isSupportedDocument( raw ) ) {
                    deserializeDocument( raw );
                    return;
                }
            }
        }
        catch ( IOException ignored ) {
        }
        docGeneration++;
        loading = true;
        try {
            pendingStyle = null;
            List<String> texts = List.of(
                    "Welcome to NotePad",
                    "Keep quick drafts, snippets, and checklists right over your workspace.",
                    "Ctrl+F to find text  •  Ctrl+H to replace  •  Ctrl+S to save",
                    "Right-click to format lists, alignment, or adjust background opacity",
                    "Changes auto-save automatically to your Type & Command folder"
            );
            List<ParStyle> styles = List.of(
                    ParStyle.DEFAULT,
                    ParStyle.DEFAULT,
                    new ParStyle( ParAlign.LEFT, 0, ListKind.BULLET ),
                    new ParStyle( ParAlign.LEFT, 0, ListKind.BULLET ),
                    new ParStyle( ParAlign.LEFT, 0, ListKind.BULLET )
            );
            List<List<StyleSpan<String>>> spans = List.of(
                    List.of( new StyleSpan<>( "-fx-font-weight: bold; -fx-font-size: 16px;", texts.get( 0 ).length() ) ),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of()
            );
            applyDocumentModel( texts, styles, spans, "#fbf9f5d8" );
            resetUndoHistory( true );
            lastSignature = "";
            dirty.set( false );
            refreshSerializedCache();
            scheduleGraphicsRefresh();
            refreshMenu();
        }
        finally {
            loading = false;
        }
    }

    void loadPlainText( String text ) {
        docGeneration++;
        loading = true;
        try {
            pendingStyle = null;
            String normalized = text == null ? "" : text.replace( "\r\n", "\n" ).replace( '\r', '\n' );
            replaceText( 0, getLength(), normalized );
            if ( getLength() > 0 ) {
                setStyle( 0, getLength(), "" );
            }
            for ( int i = 0; i < getParagraphs().size(); i++ ) {
                setParagraphStyle( i, ParStyle.DEFAULT );
            }
            resetUndoHistory( true );
            lastSignature = "";
            dirty.set( false );
            refreshSerializedCache();
            scheduleGraphicsRefresh();
            refreshMenu();
        }
        finally {
            loading = false;
        }
    }

    String serializeDocument() {
        StringBuilder sb = new StringBuilder();
        sb.append( DOC_MAGIC ).append( '\n' );
        sb.append( "BG:" ).append( normalizeBgHex( committedBgHex ) ).append( '\n' );
        int pCount = getParagraphs().size();
        int totalLen = getLength();
        sb.append( "PARS:" ).append( pCount ).append( '\n' );
        int pos = 0;
        for ( int i = 0; i < pCount; i++ ) {
            ParStyle ps = styleOf( i );
            String pText = getParagraph( i ).getText();
            String b64Text = Base64.getEncoder().encodeToString( pText.getBytes( StandardCharsets.UTF_8 ) );
            sb.append( "P:" )
                    .append( ps.align().name() ).append( ',' )
                    .append( ps.indent() ).append( ',' )
                    .append( ps.list().name() ).append( ':' )
                    .append( b64Text ).append( '\n' );

            int pLen = pText.length();
            if ( pLen > 0 && pos >= 0 && pos + pLen <= totalLen ) {
                StyleSpans<String> spans = getStyleSpans( pos, pos + pLen );
                for ( StyleSpan<String> span : spans ) {
                    String css = span.getStyle() == null ? "" : span.getStyle();
                    String b64Css = Base64.getEncoder().encodeToString( css.getBytes( StandardCharsets.UTF_8 ) );
                    sb.append( "S:" ).append( span.getLength() ).append( ':' ).append( b64Css ).append( '\n' );
                }
            }
            pos += pLen + 1;
        }
        return sb.toString();
    }

    void deserializeDocument( String raw ) {
        if ( raw == null ) {
            return;
        }
        docGeneration++;
        loading = true;
        try {
            pendingStyle = null;
            String[] lines = raw.split( "\\R", -1 );
            String bg = DEFAULT_BG;
            List<String> parTexts = new ArrayList<>();
            List<ParStyle> parStyles = new ArrayList<>();
            List<List<StyleSpan<String>>> parSpans = new ArrayList<>();

            for ( String line : lines ) {
                if ( line.startsWith( "BG:" ) ) {
                    String candidate = line.substring( 3 ).trim();
                    if ( !candidate.isEmpty() ) {
                        bg = candidate;
                    }
                }
                else if ( line.startsWith( "P:" ) ) {
                    int sep = line.indexOf( ':', 2 );
                    if ( sep < 0 ) {
                        continue;
                    }
                    String[] meta = line.substring( 2, sep ).split( "," );
                    if ( meta.length < 3 ) {
                        continue;
                    }
                    ParAlign al;
                    int ind;
                    ListKind lk;
                    String txt;
                    try {
                        al = ParAlign.valueOf( meta[ 0 ] );
                        ind = clampInt( Integer.parseInt( meta[ 1 ] ), 0, ParStyle.MAX_INDENT );
                        lk = ListKind.valueOf( meta[ 2 ] );
                        String decoded = new String( Base64.getDecoder().decode( line.substring( sep + 1 ) ), StandardCharsets.UTF_8 );
                        // Guarantee each serialized paragraph maps to exactly one RichTextFX paragraph.
                        txt = decoded.replace( "\r\n", "" ).replace( "\r", "" ).replace( "\n", "" );
                    }
                    catch ( IllegalArgumentException bad ) {
                        continue;
                    }
                    parStyles.add( new ParStyle( al, ind, lk ) );
                    parTexts.add( txt );
                    parSpans.add( new ArrayList<>() );
                }
                else if ( line.startsWith( "S:" ) && !parSpans.isEmpty() ) {
                    int sep = line.indexOf( ':', 2 );
                    if ( sep < 0 ) {
                        continue;
                    }
                    try {
                        int len = Integer.parseInt( line.substring( 2, sep ) );
                        if ( len <= 0 ) {
                            continue;
                        }
                        String css = new String( Base64.getDecoder().decode( line.substring( sep + 1 ) ), StandardCharsets.UTF_8 );
                        parSpans.get( parSpans.size() - 1 ).add( new StyleSpan<>( css, len ) );
                    }
                    catch ( IllegalArgumentException ignored ) {
                        // Skip malformed style span without failing document load.
                    }
                }
            }

            applyDocumentModel( parTexts, parStyles, parSpans, bg );
            resetUndoHistory( true );
            lastSignature = "";
            dirty.set( false );
            refreshSerializedCache();
            scheduleGraphicsRefresh();
            refreshMenu();
        }
        catch ( Exception ex ) {
            ex.printStackTrace();
        }
        finally {
            loading = false;
        }
    }

    // =========================================================================
    // Paragraph & List Geometry Helpers (O(log N) via RichTextFX)
    // =========================================================================

    ParStyle styleOf( int paragraph ) {
        int count = getParagraphs().size();
        if ( count == 0 || paragraph < 0 || paragraph >= count ) {
            return ParStyle.DEFAULT;
        }
        ParStyle ps = getParagraph( paragraph ).getParagraphStyle();
        return ps != null ? ps : ParStyle.DEFAULT;
    }

    int paragraphStart( int paragraph ) {
        int count = getParagraphs().size();
        if ( count == 0 ) {
            return 0;
        }
        int safePar = clampInt( paragraph, 0, count - 1 );
        return position( safePar, 0 ).toOffset();
    }

    int paragraphAt( int offset ) {
        int count = getParagraphs().size();
        if ( count == 0 ) {
            return 0;
        }
        int safeOffset = clampInt( offset, 0, getLength() );
        return clampInt( offsetToPosition( safeOffset, TwoDimensional.Bias.Forward ).getMajor(), 0, count - 1 );
    }

    int listNumber( int paragraph ) {
        int count = getParagraphs().size();
        if ( paragraph < 0 || paragraph >= count ) {
            return 1;
        }
        ParStyle me = styleOf( paragraph );
        int n = 1;
        for ( int i = paragraph - 1; i >= 0; i-- ) {
            ParStyle p = styleOf( i );
            if ( p.list() == ListKind.NONE || p.indent() < me.indent() ) {
                break;
            }
            if ( p.indent() > me.indent() ) {
                continue;
            }
            if ( p.list() != me.list() ) {
                break;
            }
            n++;
        }
        return n;
    }

    @Override
    public CharacterHit hit( double x, double y ) {
        try {
            return super.hit( Math.max( 0, x ), Math.max( 0, y ) );
        }
        catch ( IllegalArgumentException ex ) {
            return CharacterHit.insertionAt( clampInt( getCaretPosition(), 0, getLength() ) );
        }
    }

    // =========================================================================
    // View Setup, Input & Context Menu
    // =========================================================================

    void show() {
        setWrapText( true );
        setPadding( Insets.EMPTY );
        Label placeholder = new Label( "Type your note..." );
        placeholder.getStyleClass().add( "np-placeholder" );
        setPlaceholder( placeholder );

        hasActiveGraphics = needsGraphics();
        setParagraphGraphicFactory( hasActiveGraphics ? this::paragraphGraphic : null );
        lastSignature = signature();
        getParagraphs().addListener( ( Observable o ) -> scheduleGraphicsRefresh() );

        setupMenu();
        addEventFilter( KeyEvent.KEY_PRESSED, this::onKeyPressed );
        addEventFilter( KeyEvent.KEY_TYPED, e -> {
        String ch = e.getCharacter();
        if ( ch == null || ch.isEmpty() ) {
            return;
        }
        if ( ch.equals( "\t" ) || ch.equals( "\r" ) || ch.equals( "\n" ) ) {
            e.consume();
            return;
        }
        if ( pendingStyle != null && !e.isShortcutDown() && !e.isAltDown() && isPrintableText( ch ) ) {
            e.consume();
            String css = join( pendingStyle );
            IndexRange sel = getSelection();
            int start = clampInt( sel.getStart(), 0, getLength() );
            int endBefore = clampInt( sel.getEnd(), start, getLength() );
            int remLen = endBefore - start;
            String remTxt = remLen > 0 ? getText( start, endBefore ) : "";
            applyingPending = true;
            try {
                replaceSelection( ch );
                int end = start + ch.length();
                if ( start >= 0 && end > start && end <= getLength() ) {
                    setStyle( start, end, css );
                }
                recordUndoFromChange( remLen, ch.length(), ch, remTxt );
            }
            finally {
                applyingPending = false;
            }
            markDirtyAndScheduleSave();
        }
        } );
        addEventFilter( MouseEvent.MOUSE_PRESSED, e -> {
        hideContextMenu();
        pendingStyle = null;
        breakUndoGroup();
        if ( e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 ) {
            IndexRange r = wordRangeAt( hit( e.getX(), e.getY() ).getInsertionIndex() );
            if ( r.getLength() > 0 ) {
                selectRange( r.getStart(), r.getEnd() );
            }
            e.consume();
        }
        } );
        selectionProperty().addListener( ( o, a, b ) -> {
        if ( b != null && b.getLength() > 0 ) {
            pendingStyle = null;
        }
        refreshMenu();
        } );
        caretPositionProperty().addListener( ( o, a, b ) -> {
        if ( !applyingPending && !loading && !restoringHistory && getSelection().getLength() == 0 ) {
            pendingStyle = null;
        }
        refreshMenu();
        if ( isFocused() ) {
            long gen = docGeneration;
            Platform.runLater( () -> {
            if ( !shutDown && gen == docGeneration && isFocused() ) {
                requestFollowCaret();
            }
            } );
        }
        } );

        Platform.runLater( () -> {
        if ( !shutDown ) {
            requestFocus();
        }
        } );
    }

    private static boolean isPrintableText( String s ) {
        for ( int i = 0; i < s.length(); ) {
            int cp = s.codePointAt( i );
            if ( Character.isISOControl( cp ) ) {
                return false;
            }
            i += Character.charCount( cp );
        }
        return true;
    }

    private void setupMenu() {
        setupContextMenu();

        addEventFilter( ContextMenuEvent.CONTEXT_MENU_REQUESTED, e -> {
        e.consume();
        refreshMenu();
        double screenX = e.getScreenX();
        double screenY = e.getScreenY();
        if ( e.isKeyboardTrigger() ) {
            Bounds b = getCaretBounds().orElse( null );
            if ( b == null ) {
                b = localToScreen( getBoundsInLocal() );
            }
            if ( b != null ) {
                screenX = b.getMinX();
                screenY = b.getMaxY() + 2;
            }
        }
        hideContextMenu();
        editContextMenu.show( this, screenX, screenY );
        } );

        notepadMenu.setOnCommand( this::onMenuCommand );

        notepadMenu.fontFamilyProperty().addListener( ( o, a, f ) -> {
        if ( !syncing && f != null && !f.isBlank() ) {
            setProp( FAMILY, "'" + f.replace( "'", "" ) + "'" );
        }
        } );
        notepadMenu.fontSizeProperty().addListener( ( o, a, n ) -> {
        if ( !syncing && n != null ) {
            apply( m -> setSize( m, n ) );
        }
        } );
        notepadMenu.textFill.setOnAction( e -> {
        Color c = notepadMenu.textFill.getValue();
        if ( !syncing && c != null ) {
            setProp( FILL, Utils.toWebColor( c ) );
        }
        } );
        notepadMenu.highlight.setOnAction( e -> {
        Color c = notepadMenu.highlight.getValue();
        if ( !syncing && c != null ) {
            if ( c.getOpacity() <= 0.01 ) {
                apply( m -> m.remove( HIGHLIGHT ) );
            }
            else {
                setProp( HIGHLIGHT, Utils.toWebColor( c ) );
            }
        }
        } );
        notepadMenu.listTypeProperty().addListener( ( o, a, l ) -> {
        if ( !syncing && l != null ) {
            setList( toKind( l ) );
        }
        } );
        notepadMenu.paragraphAlignmentProperty().addListener( ( o, a, al ) -> {
        if ( !syncing && al != null ) {
            setAlign( ParAlign.valueOf( al.name() ) );
        }
        } );
    }

    public void hideContextMenu() {
        if ( editContextMenu.isShowing() ) {
            editContextMenu.hide();
        }
    }

    private void setupContextMenu() {
        CustomMenuItem copyItem = contextMenuItem( "Copy", "Ctrl+C", FontAwesomeSolid.COPY, Color.web( "#64B5F6" ) );
        copyItem.setOnAction( e -> {
        if ( getSelection().getLength() > 0 ) {
            HtmlClipboard.copy( this );
            requestFocus();
        }
        } );

        CustomMenuItem pasteItem = contextMenuItem( "Paste", "Ctrl+V", FontAwesomeSolid.PASTE, Color.web( "#81C784" ) );
        pasteItem.setOnAction( e -> {
        HtmlClipboard.paste( this );
        refreshMenu();
        requestFocus();
        } );

        CustomMenuItem cutItem = contextMenuItem( "Cut", "Ctrl+X", FontAwesomeSolid.CUT, Color.web( "#f8fafc" ) );
        cutItem.setOnAction( e -> {
        if ( getSelection().getLength() > 0 ) {
            HtmlClipboard.cut( this );
            refreshMenu();
            requestFocus();
        }
        } );

        CustomMenuItem selectAllItem = contextMenuItem( "Select All", "Ctrl+A", FontAwesomeSolid.CHECK_DOUBLE, Color.web( "#FFD54F" ) );
        selectAllItem.setOnAction( e -> {
        selectAll();
        refreshMenu();
        requestFocus();
        } );

        CustomMenuItem findItem = contextMenuItem( "Find", "Ctrl+F", FontAwesomeSolid.SEARCH, Color.web( "#e6e8ef" ) );
        findItem.setOnAction( e -> onFindRequested.accept( false ) );

        CustomMenuItem replaceItem = contextMenuItem( "Replace", "Ctrl+H", FontAwesomeSolid.EXCHANGE_ALT, Color.web( "#e6e8ef" ) );
        replaceItem.setOnAction( e -> onFindRequested.accept( true ) );

        editContextMenu.getStyleClass().addAll( "kb-context-menu", "kb-compact-menu", "np-context-menu" );
        editContextMenu.setAutoHide( true );
        editContextMenu.setHideOnEscape( true );
        editContextMenu.setMaxWidth( 200 );
        editContextMenu.getItems().setAll(
                copyItem,
                pasteItem,
                cutItem,
                selectAllItem,
                new SeparatorMenuItem(),
                findItem,
                replaceItem
        );
        editContextMenu.setOnShowing( e -> {
        boolean hasSelection = getSelection().getLength() > 0;
        cutItem.setDisable( !hasSelection );
        copyItem.setDisable( !hasSelection );
        } );
    }

    private static CustomMenuItem contextMenuItem( String text, String shortcut, Ikon iconCode, Color iconColor ) {
        FontIcon icon = FontIcon.of( iconCode, 12, iconColor );
        icon.setStroke( Color.BLACK );
        icon.setStrokeWidth( 1.0 );
        icon.setStrokeType( StrokeType.OUTSIDE );
        StackPane iconWrap = new StackPane( icon );
        iconWrap.setMinWidth( 16 );
        iconWrap.setPrefWidth( 16 );
        iconWrap.setMaxWidth( 16 );
        iconWrap.setAlignment( Pos.CENTER );

        Label title = new Label( text );
        title.getStyleClass().add( "kb-menu-action-label" );

        Region rowSpacer = new Region();
        HBox.setHgrow( rowSpacer, Priority.ALWAYS );

        Label shortcutLabel = new Label( shortcut );
        shortcutLabel.getStyleClass().add( "kb-menu-shortcut" );

        HBox row = new HBox( 5, iconWrap, title, rowSpacer, shortcutLabel );
        row.setAlignment( Pos.CENTER_LEFT );
        row.setMinWidth( 0 );
        row.setPrefWidth( 176 );
        row.setMaxWidth( 176 );
        row.getStyleClass().add( "kb-compact-menu-row" );

        CustomMenuItem item = new CustomMenuItem( row );
        item.setHideOnClick( true );
        return item;
    }

    private void onMenuCommand( Command c ) {
        if ( c == null ) {
            return;
        }
        switch ( c ) {
            case UNDO -> undo();
            case REDO -> redo();
            case INDENT -> changeIndent( 1 );
            case OUTDENT -> changeIndent( -1 );
            case COPY -> HtmlClipboard.copy( this );
            case PASTE -> HtmlClipboard.paste( this );
            case CUT -> HtmlClipboard.cut( this );
            case SELECT_ALL -> selectAll();
            case FIND -> {
                onFindRequested.accept( false );
                return;
            }
            case REPLACE -> {
                onFindRequested.accept( true );
                return;
            }
            case BOLD -> setFlag( BOLD, "bold", notepadMenu.boldButton().isSelected() );
            case ITALIC -> setFlag( ITALIC, "italic", notepadMenu.italicButton().isSelected() );
            case UNDERLINE -> setFlag( UNDERLINE, "true", notepadMenu.underlineButton().isSelected() );
            case STRIKETHROUGH -> setFlag( STRIKE, "true", notepadMenu.strikethroughButton().isSelected() );
            case SUPERSCRIPT -> setScriptMode( notepadMenu.superscriptButton().isSelected() ? 1 : 0 );
            case SUBSCRIPT -> setScriptMode( notepadMenu.subscriptButton().isSelected() ? -1 : 0 );
            case CLEAR_FORMATTING -> apply( Map::clear );
        }
        refreshMenu();
        requestFocus();
    }

    void clearPendingStyle() {
        pendingStyle = null;
    }

    void onAfterPaste() {
        pendingStyle = null;
        scheduleGraphicsRefresh();
        refreshMenu();
        scheduleAutoSave();
    }

    @Override
    public void copy() {
        HtmlClipboard.copy( this );
    }

    @Override
    public void cut() {
        HtmlClipboard.cut( this );
    }

    @Override
    public void paste() {
        HtmlClipboard.paste( this );
    }

    // =========================================================================
    // Toolbar State Sync
    // =========================================================================

    void refreshMenu() {
        if ( syncing ) {
            return;
        }
        syncing = true;
        try {
            if ( pendingStyle != null && getSelection().getLength() == 0 ) {
                notepadMenu.boldButton().setSelected( "bold".equalsIgnoreCase( pendingStyle.get( BOLD ) ) );
                notepadMenu.italicButton().setSelected( "italic".equalsIgnoreCase( pendingStyle.get( ITALIC ) ) );
                notepadMenu.underlineButton().setSelected( "true".equalsIgnoreCase( pendingStyle.get( UNDERLINE ) ) );
                notepadMenu.strikethroughButton().setSelected( "true".equalsIgnoreCase( pendingStyle.get( STRIKE ) ) );
                notepadMenu.superscriptButton().setSelected( scriptOf( pendingStyle ) == 1 );
                notepadMenu.subscriptButton().setSelected( scriptOf( pendingStyle ) == -1 );
                syncValueControls( pendingStyle );
                return;
            }

            notepadMenu.boldButton().setSelected( isAll( BOLD, "bold" ) );
            notepadMenu.italicButton().setSelected( isAll( ITALIC, "italic" ) );
            notepadMenu.underlineButton().setSelected( isAll( UNDERLINE, "true" ) );
            notepadMenu.strikethroughButton().setSelected( isAll( STRIKE, "true" ) );
            notepadMenu.superscriptButton().setSelected( isAllScript( 1 ) );
            notepadMenu.subscriptButton().setSelected( isAllScript( -1 ) );

            IndexRange r = displayRange();
            StyleSpans<String> spans = ( r.getLength() > 0 && r.getEnd() <= getLength() ) ? getStyleSpans( r ) : null;
            Map<String, String> p = ( spans != null && spans.getSpanCount() > 0 )
                                    ? parse( spans.getStyleSpan( 0 ).getStyle() )
                                    : Map.of();
            syncValueControls( p );
        }
        finally {
            syncing = false;
        }
    }

    private void syncValueControls( Map<String, String> p ) {
        notepadMenu.fontFamilyProperty().set( matchFontFamily( familyOf( p ) ) );
        int size = (int) Math.round( baseSize( p ) );
        notepadMenu.fontSizeProperty().set( clampInt( size, MIN_FONT, MAX_FONT ) );
        notepadMenu.textFill.setValue( colorOf( p.get( FILL ), darkBg ? Color.web( "#eeeeee" ) : Color.BLACK ) );
        notepadMenu.highlight.setValue( colorOf( p.get( HIGHLIGHT ), DEFAULT_HIGHLIGHT ) );

        ParStyle ps = styleOf( paragraphAt( getCaretPosition() ) );
        notepadMenu.paragraphAlignmentProperty().set( Align.valueOf( ps.align().name() ) );
        notepadMenu.listTypeProperty().set( toListType( ps.list() ) );
    }

    private String matchFontFamily( String target ) {
        List<String> items = notepadMenu.fontFamily.getItems();
        if ( items == null || items.isEmpty() ) {
            return DEFAULT_FAMILY;
        }
        if ( target != null ) {
            if ( items.contains( target ) ) {
                return target;
            }
            for ( String item : items ) {
                if ( item.equalsIgnoreCase( target ) ) {
                    return item;
                }
            }
        }
        return items.contains( DEFAULT_FAMILY ) ? DEFAULT_FAMILY : items.get( 0 );
    }

    private static String familyOf( Map<String, String> p ) {
        String f = p.get( FAMILY );
        return ( f == null || f.isBlank() ) ? DEFAULT_FAMILY : f.replace( "'", "" ).replace( "\"", "" ).trim();
    }

    private static Color colorOf( String css, Color fallback ) {
        if ( css == null || css.isBlank() ) {
            return fallback;
        }
        try {
            return Color.web( css.trim() );
        }
        catch ( IllegalArgumentException e ) {
            return fallback;
        }
    }

    private static ListKind toKind( ListType t ) {
        return switch ( t ) {
            case NONE -> ListKind.NONE;
            case BULLETS -> ListKind.BULLET;
            case NUMBERED -> ListKind.NUMBER;
            case LETTERED -> ListKind.LETTER;
            case ROMAN -> ListKind.ROMAN;
        };
    }

    private static ListType toListType( ListKind k ) {
        return switch ( k ) {
            case BULLET -> ListType.BULLETS;
            case NUMBER -> ListType.NUMBERED;
            case LETTER -> ListType.LETTERED;
            case ROMAN -> ListType.ROMAN;
            default -> ListType.NONE;
        };
    }

    // =========================================================================
    // Keyboard Shortcuts & Editing Keys
    // =========================================================================

    private void registerShortcuts() {
        key( KeyCode.B, false, () -> toggleProp( BOLD, "bold" ) );
        key( KeyCode.I, false, () -> toggleProp( ITALIC, "italic" ) );
        key( KeyCode.U, false, () -> toggleProp( UNDERLINE, "true" ) );
        key( KeyCode.X, true, () -> toggleProp( STRIKE, "true" ) );
        key( KeyCode.C, false, () -> HtmlClipboard.copy( this ) );
        key( KeyCode.INSERT, false, () -> HtmlClipboard.copy( this ) );
        key( KeyCode.X, false, () -> HtmlClipboard.cut( this ) );
        key( KeyCode.V, false, () -> HtmlClipboard.paste( this ) );
        shortcuts.put(
                new KeyCodeCombination( KeyCode.INSERT, KeyCombination.SHIFT_DOWN ),
                () -> HtmlClipboard.paste( this )
        );
        key( KeyCode.A, false, this::selectAll );
        key( KeyCode.Z, false, this::undo );
        key( KeyCode.Y, false, this::redo );
        key( KeyCode.Z, true, this::redo );
        key( KeyCode.SPACE, false, () -> apply( Map::clear ) );
        key( KeyCode.PERIOD, true, () -> changeFont( 1 ) );
        key( KeyCode.COMMA, true, () -> changeFont( -1 ) );
        key( KeyCode.L, false, () -> setAlign( ParAlign.LEFT ) );
        key( KeyCode.E, false, () -> setAlign( ParAlign.CENTER ) );
        key( KeyCode.R, false, () -> setAlign( ParAlign.RIGHT ) );
        key( KeyCode.J, false, () -> setAlign( ParAlign.JUSTIFY ) );
        key( KeyCode.L, true, () -> toggleList( ListKind.BULLET ) );
        key( KeyCode.DIGIT7, true, () -> toggleList( ListKind.NUMBER ) );
        key( KeyCode.CLOSE_BRACKET, false, () -> changeIndent( 1 ) );
        key( KeyCode.OPEN_BRACKET, false, () -> changeIndent( -1 ) );
        key( KeyCode.EQUALS, false, () -> toggleScript( -1 ) );
        key( KeyCode.EQUALS, true, () -> toggleScript( 1 ) );
    }

    private void key( KeyCode code, boolean shift, Runnable action ) {
        KeyCombination combo = shift
                               ? new KeyCodeCombination( code, KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN )
                               : new KeyCodeCombination( code, KeyCombination.SHORTCUT_DOWN );
        shortcuts.put( combo, action );
    }

    private void onKeyPressed( KeyEvent e ) {
        if ( handleEditingKeys( e ) ) {
            e.consume();
            return;
        }
        for ( Map.Entry<KeyCombination, Runnable> en : shortcuts.entrySet() ) {
            if ( en.getKey().match( e ) ) {
                en.getValue().run();
                e.consume();
                return;
            }
        }
    }

    private boolean handleEditingKeys( KeyEvent e ) {
        if ( e.isShortcutDown() || e.isAltDown() ) {
            return false;
        }
        IndexRange sel = getSelection();
        KeyCode code = e.getCode();

        if ( code == KeyCode.LEFT || code == KeyCode.RIGHT || code == KeyCode.UP || code == KeyCode.DOWN
             || code == KeyCode.HOME || code == KeyCode.END || code == KeyCode.PAGE_UP || code == KeyCode.PAGE_DOWN ) {
            breakUndoGroup();
            return false;
        }

        if ( code == KeyCode.ENTER ) {
            runUndoBatch( () -> {
            int par = paragraphAt( sel.getStart() );
            ParStyle ps = styleOf( par );
            if ( sel.getLength() == 0 && ps.list() != ListKind.NONE && getParagraph( par ).length() == 0 ) {
                setParagraphStyle( par, ps.indent() > 0 ? ps.withIndent( ps.indent() - 1 ) : ps.withList( ListKind.NONE ) );
            }
            else {
                replaceSelection( "\n" );
                if ( !ps.isDefault() ) {
                    int newPar = paragraphAt( getCaretPosition() );
                    if ( newPar >= 0 && newPar < getParagraphs().size() ) {
                        setParagraphStyle( newPar, ps );
                    }
                }
            }
            } );
            scheduleGraphicsRefresh();
            return true;
        }

        if ( code == KeyCode.BACK_SPACE && sel.getLength() == 0 ) {
            int par = paragraphAt( sel.getStart() );
            ParStyle ps = styleOf( par );
            if ( sel.getStart() == paragraphStart( par ) ) {
                if ( ps.list() != ListKind.NONE ) {
                    runUndoBatch( () -> setParagraphStyle( par, ps.withList( ListKind.NONE ) ) );
                    scheduleGraphicsRefresh();
                    return true;
                }
                if ( ps.indent() > 0 ) {
                    runUndoBatch( () -> setParagraphStyle( par, ps.withIndent( ps.indent() - 1 ) ) );
                    scheduleGraphicsRefresh();
                    return true;
                }
            }
            return false;
        }

        if ( code == KeyCode.TAB ) {
            if ( e.isShiftDown() ) {
                changeIndent( -1 );
            }
            else {
                int[] r = selectedParagraphs();
                boolean atStart = sel.getLength() == 0 && sel.getStart() == paragraphStart( r[ 0 ] );
                if ( styleOf( r[ 0 ] ).list() != ListKind.NONE || r[ 1 ] > r[ 0 ] || atStart ) {
                    changeIndent( 1 );
                }
                else {
                    runUndoBatch( () -> replaceSelection( "\t" ) );
                }
            }
            return true;
        }
        return false;
    }

    // =========================================================================
    // Paragraph Formatting & List Markers
    // =========================================================================

    private int[] selectedParagraphs() {
        int count = getParagraphs().size();
        if ( count == 0 ) {
            return new int[]{ 0, 0 };
        }
        IndexRange sel = getSelection();
        int first = paragraphAt( sel.getStart() );
        int last = sel.getLength() == 0 ? first : paragraphAt( sel.getEnd() );
        if ( last > first && sel.getEnd() == paragraphStart( last ) ) {
            last--;
        }
        return new int[]{ first, clampInt( last, first, count - 1 ) };
    }

    private void updateParagraphs( UnaryOperator<ParStyle> change ) {
        int[] r = selectedParagraphs();
        boolean[] changed = { false };
        runUndoBatch( () -> {
        for ( int i = r[ 0 ]; i <= r[ 1 ]; i++ ) {
            ParStyle old = styleOf( i );
            ParStyle neu = change.apply( old );
            if ( neu != null && !neu.equals( old ) ) {
                setParagraphStyle( i, neu );
                changed[ 0 ] = true;
            }
        }
        } );
        if ( changed[ 0 ] && !loading ) {
            dirty.set( savedSnapshot == null || lastObservedSnapshot == null || !lastObservedSnapshot.contentEquals( savedSnapshot ) );
        }
        scheduleGraphicsRefresh();
        refreshMenu();
        scheduleAutoSave();
    }

    private void setAlign( ParAlign a ) {
        updateParagraphs( ps -> ps.withAlign( a ) );
    }

    private void setList( ListKind kind ) {
        updateParagraphs( ps -> ps.withList( kind ) );
    }

    private void changeIndent( int delta ) {
        updateParagraphs( ps -> ps.withIndent( ps.indent() + delta ) );
    }

    private void toggleList( ListKind kind ) {
        int[] r = selectedParagraphs();
        boolean all = true;
        for ( int i = r[ 0 ]; i <= r[ 1 ]; i++ ) {
            if ( styleOf( i ).list() != kind ) {
                all = false;
                break;
            }
        }
        setList( all ? ListKind.NONE : kind );
    }

    private Node paragraphGraphic( int idx ) {
        if ( idx < 0 || idx >= getParagraphs().size() ) {
            return new Region();
        }
        ParStyle ps = styleOf( idx );
        double indentPx = ps.indent() * ParStyle.INDENT_PX;

        if ( ps.list() == ListKind.NONE ) {
            Region spacer = new Region();
            spacer.setMinWidth( indentPx );
            spacer.setPrefWidth( indentPx );
            spacer.setMaxWidth( indentPx );
            return spacer;
        }
        String text = markerText( idx, ps );
        double markerW = listBlockMarkerWidth( idx, ps, text );
        double width = indentPx + markerW;
        Label marker = new Label( text );
        marker.setWrapText( false );
        marker.setTextOverrun( OverrunStyle.CLIP );
        marker.setMinWidth( width );
        marker.setPrefWidth( width );
        marker.setMaxWidth( width );
        marker.setAlignment( Pos.TOP_RIGHT );
        marker.setPadding( new Insets( 0, 8, 0, 2 ) );
        marker.setStyle( markerStyle( idx ) );
        return marker;
    }

    private double listBlockMarkerWidth( int idx, ParStyle ps, String ownText ) {
        double maxW = Math.max( MARKER_WIDTH, measureMarkerText( idx, ownText ) + 10 );
        if ( ps.list() == ListKind.NUMBER || ps.list() == ListKind.LETTER || ps.list() == ListKind.ROMAN ) {
            int count = getParagraphs().size();
            int start = idx;
            while ( start > 0 ) {
                ParStyle prev = styleOf( start - 1 );
                if ( prev.list() == ListKind.NONE || prev.indent() < ps.indent() ) {
                    break;
                }
                if ( prev.indent() == ps.indent() && prev.list() != ps.list() ) {
                    break;
                }
                start--;
            }
            for ( int i = start; i < count; i++ ) {
                ParStyle cur = styleOf( i );
                if ( cur.list() == ListKind.NONE || cur.indent() < ps.indent() ) {
                    break;
                }
                if ( cur.indent() > ps.indent() ) {
                    continue;
                }
                if ( cur.list() != ps.list() ) {
                    break;
                }
                maxW = Math.max( maxW, measureMarkerText( i, markerText( i, cur ) ) + 10 );
            }
        }
        return Math.ceil( maxW );
    }

    private double measureMarkerText( int idx, String text ) {
        double size = DEFAULT_SIZE;
        String family = DEFAULT_FAMILY;
        FontWeight weight = FontWeight.NORMAL;
        if ( idx >= 0 && idx < getParagraphs().size() && getParagraph( idx ).length() > 0 ) {
            int start = paragraphStart( idx );
            if ( start >= 0 && start < getLength() ) {
                Map<String, String> p = parse( getStyleSpans( start, start + 1 ).getStyleSpan( 0 ).getStyle() );
                if ( p.containsKey( SIZE ) && scriptOf( p ) == 0 ) {
                    size = pxOf( p.get( SIZE ), DEFAULT_SIZE );
                }
                if ( p.containsKey( FAMILY ) ) {
                    family = familyOf( p );
                }
                if ( "bold".equalsIgnoreCase( p.get( BOLD ) ) ) {
                    weight = FontWeight.BOLD;
                }
            }
        }
        markerMeasureHelper.setFont( resolveFont( family, weight, FontPosture.REGULAR, Math.max( 6.0, size ) ) );
        markerMeasureHelper.setText( text );
        return markerMeasureHelper.getLayoutBounds().getWidth();
    }

    private String markerText( int idx, ParStyle ps ) {
        int n = listNumber( idx );
        return switch ( ps.list() ) {
            case BULLET -> BULLETS[ Math.max( 0, ps.indent() ) % BULLETS.length ];
            case DASH -> "\u2013";
            case NUMBER -> n + ".";
            case LETTER -> toLetters( n ) + ".";
            case ROMAN -> toRoman( n ) + ".";
            case NONE -> "";
        };
    }

    private String markerStyle( int idx ) {
        String defaultFill = darkBg ? "#eeeeee" : "#2b2b2b";
        StringBuilder css = new StringBuilder( "-fx-text-fill: " ).append( defaultFill ).append( "; -fx-font-size: 14px;" );
        if ( idx >= 0 && idx < getParagraphs().size() && getParagraph( idx ).length() > 0 ) {
            int start = paragraphStart( idx );
            if ( start >= 0 && start < getLength() ) {
                Map<String, String> p = parse( getStyleSpans( start, start + 1 ).getStyleSpan( 0 ).getStyle() );
                if ( p.containsKey( FILL ) ) {
                    css.append( " -fx-text-fill: " ).append( sanitizeCssValue( p.get( FILL ) ) ).append( ';' );
                }
                if ( p.containsKey( SIZE ) && scriptOf( p ) == 0 ) {
                    css.append( " -fx-font-size: " ).append( sanitizeCssValue( p.get( SIZE ) ) ).append( ';' );
                }
                if ( p.containsKey( FAMILY ) ) {
                    css.append( " -fx-font-family: " ).append( sanitizeCssValue( p.get( FAMILY ) ) ).append( ';' );
                }
                if ( p.containsKey( BOLD ) ) {
                    css.append( " -fx-font-weight: " ).append( sanitizeCssValue( p.get( BOLD ) ) ).append( ';' );
                }
            }
        }
        return css.toString();
    }

    private String signature() {
        StringBuilder sb = new StringBuilder();
        sb.append( darkBg ).append( '#' );
        int n = getParagraphs().size();
        for ( int i = 0; i < n; i++ ) {
            ParStyle ps = styleOf( i );
            sb.append( ps.indent() );
            if ( ps.list() != ListKind.NONE ) {
                sb.append( ps.list() ).append( markerText( i, ps ) ).append( markerStyle( i ) );
            }
            sb.append( '|' );
        }
        return sb.toString();
    }

    private boolean needsGraphics() {
        int n = getParagraphs().size();
        for ( int i = 0; i < n; i++ ) {
            ParStyle ps = styleOf( i );
            if ( ps.indent() > 0 || ps.list() != ListKind.NONE ) {
                return true;
            }
        }
        return false;
    }

    void scheduleGraphicsRefresh() {
        if ( refreshQueued || shutDown ) {
            return;
        }
        refreshQueued = true;
        long gen = docGeneration;
        Platform.runLater( () -> {
        refreshQueued = false;
        if ( shutDown || gen != docGeneration ) {
            return;
        }
        boolean need = needsGraphics();
        String sig = need ? signature() : "";
        if ( need != hasActiveGraphics || !sig.equals( lastSignature ) ) {
            hasActiveGraphics = need;
            lastSignature = sig;
            setParagraphGraphicFactory( need ? this::paragraphGraphic : null );
            requestLayout();
        }
        } );
    }

    private static String toLetters( int n ) {
        if ( n <= 0 ) {
            return "a";
        }
        StringBuilder sb = new StringBuilder();
        while ( n > 0 ) {
            n--;
            sb.insert( 0, (char) ( 'a' + n % 26 ) );
            n /= 26;
        }
        return sb.toString();
    }

    private static String toRoman( int n ) {
        if ( n <= 0 || n >= 4000 ) {
            return String.valueOf( n );
        }
        int[] values = { 1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1 };
        String[] symbols = { "m", "cm", "d", "cd", "c", "xc", "l", "xl", "x", "ix", "v", "iv", "i" };
        StringBuilder sb = new StringBuilder();
        for ( int i = 0; i < values.length; i++ ) {
            while ( n >= values[ i ] ) {
                sb.append( symbols[ i ] );
                n -= values[ i ];
            }
        }
        return sb.toString();
    }

    // =========================================================================
    // Word Selection & Inline Style Mutations
    // =========================================================================

    private void ensureSelection() {
        if ( getSelection().getLength() == 0 ) {
            IndexRange r = wordRangeAt( getCaretPosition() );
            if ( r.getLength() > 0 ) {
                selectRange( r.getStart(), r.getEnd() );
            }
        }
    }

    private static boolean isWordChar( char c ) {
        return Character.isLetterOrDigit( c ) || c == '_';
    }

    private IndexRange wordRangeAt( int pos ) {
        int safePos = clampInt( pos, 0, getLength() );
        int par = paragraphAt( safePos );
        int base = paragraphStart( par );
        String text = getParagraph( par ).getText();
        int len = text.length();
        if ( len == 0 ) {
            return new IndexRange( safePos, safePos );
        }

        int i = safePos - base;
        if ( i >= len || ( i > 0 && isWordChar( text.charAt( i - 1 ) ) && !isWordChar( text.charAt( i ) ) ) ) {
            i--;
        }
        i = clampInt( i, 0, len - 1 );

        char c = text.charAt( i );
        boolean word = isWordChar( c );
        if ( !word && !Character.isWhitespace( c ) ) {
            return new IndexRange( base + i, base + i + 1 );
        }

        int a = i;
        int b = i + 1;
        while ( a > 0 && sameKind( text.charAt( a - 1 ), word ) ) {
            a--;
        }
        while ( b < len && sameKind( text.charAt( b ), word ) ) {
            b++;
        }
        return new IndexRange( base + a, base + b );
    }

    private static boolean sameKind( char c, boolean word ) {
        return word ? isWordChar( c ) : Character.isWhitespace( c );
    }

    private void apply( Consumer<Map<String, String>> change ) {
        ensureSelection();
        int totalLen = getLength();
        IndexRange rawSel = getSelection();
        int selStart = clampInt( rawSel.getStart(), 0, totalLen );
        int selEnd = clampInt( rawSel.getEnd(), selStart, totalLen );
        if ( selEnd <= selStart ) {
            if ( pendingStyle == null ) {
                IndexRange r = displayRange();
                pendingStyle = ( r.getLength() > 0 && r.getEnd() <= totalLen )
                               ? parse( getStyleSpans( r ).getStyleSpan( 0 ).getStyle() )
                               : new LinkedHashMap<>();
            }
            change.accept( pendingStyle );
            refreshMenu();
            return;
        }
        pendingStyle = null;

        runUndoBatch( () -> {
        StyleSpans<String> spans = getStyleSpans( selStart, selEnd );
        int pos = selStart;
        for ( StyleSpan<String> span : spans ) {
            int len = Math.max( 0, span.getLength() );
            int to = Math.min( selEnd, pos + len );
            if ( pos < to ) {
                Map<String, String> props = parse( span.getStyle() );
                change.accept( props );
                setStyle( pos, to, join( props ) );
            }
            pos += len;
        }
        } );
        if ( !loading ) {
            dirty.set( savedSnapshot == null || lastObservedSnapshot == null || !lastObservedSnapshot.contentEquals( savedSnapshot ) );
        }
        scheduleGraphicsRefresh();
        refreshMenu();
        scheduleAutoSave();
    }

    private void setProp( String key, String value ) {
        apply( m -> m.put( key, value ) );
    }

    private void setFlag( String key, String value, boolean on ) {
        apply( m -> {
        if ( on ) {
            m.put( key, value );
        }
        else {
            m.remove( key );
        }
        } );
    }

    private void changeFont( int delta ) {
        apply( m -> setSize( m, clampInt( (int) Math.round( baseSize( m ) ) + delta, MIN_FONT, MAX_FONT ) ) );
    }

    private void toggleProp( String key, String value ) {
        ensureSelection();
        boolean current = pendingStyle != null && getSelection().getLength() == 0
                          ? value.equalsIgnoreCase( pendingStyle.get( key ) )
                          : isAll( key, value );
        setFlag( key, value, !current );
    }

    private void setScriptMode( int mode ) {
        apply( m -> setScript( m, mode ) );
    }

    private void toggleScript( int mode ) {
        ensureSelection();
        boolean current = pendingStyle != null && getSelection().getLength() == 0
                          ? scriptOf( pendingStyle ) == mode
                          : isAllScript( mode );
        setScriptMode( current ? 0 : mode );
    }

    private IndexRange displayRange() {
        int totalLen = getLength();
        if ( totalLen == 0 ) {
            return new IndexRange( 0, 0 );
        }
        IndexRange r = getSelection();
        if ( r.getLength() > 0 ) {
            int s = clampInt( r.getStart(), 0, totalLen );
            int e = clampInt( r.getEnd(), s, totalLen );
            return new IndexRange( s, e );
        }
        int caret = clampInt( getCaretPosition(), 0, totalLen );
        int par = paragraphAt( caret );
        int parStart = paragraphStart( par );
        int parLen = getParagraph( par ).length();
        if ( caret > parStart && caret <= totalLen ) {
            return new IndexRange( caret - 1, caret );
        }
        if ( parLen > 0 && parStart + 1 <= totalLen ) {
            return new IndexRange( parStart, parStart + 1 );
        }
        return new IndexRange( 0, 0 );
    }

    private boolean isAll( String key, String value ) {
        IndexRange r = displayRange();
        if ( r.getLength() == 0 || r.getEnd() > getLength() ) {
            return false;
        }
        for ( StyleSpan<String> span : getStyleSpans( r ) ) {
            if ( !value.equalsIgnoreCase( String.valueOf( parse( span.getStyle() ).get( key ) ) ) ) {
                return false;
            }
        }
        return true;
    }

    private boolean isAllScript( int mode ) {
        IndexRange r = displayRange();
        if ( r.getLength() == 0 || r.getEnd() > getLength() ) {
            return false;
        }
        for ( StyleSpan<String> span : getStyleSpans( r ) ) {
            if ( scriptOf( parse( span.getStyle() ) ) != mode ) {
                return false;
            }
        }
        return true;
    }

    // =========================================================================
    // Find & Replace
    // =========================================================================

    private static boolean matchesAt( String t, String q, int i, boolean matchCase, boolean wholeWord ) {
        int n = q.length();
        if ( i < 0 || i + n > t.length() ) {
            return false;
        }
        if ( !t.regionMatches( !matchCase, i, q, 0, n ) ) {
            return false;
        }
        if ( wholeWord ) {
            if ( i > 0 && isWordChar( t.charAt( i - 1 ) ) ) {
                return false;
            }
            if ( i + n < t.length() && isWordChar( t.charAt( i + n ) ) ) {
                return false;
            }
        }
        return true;
    }

    private List<Integer> matches( String q, boolean matchCase, boolean wholeWord ) {
        List<Integer> result = new ArrayList<>();
        if ( q == null || q.isEmpty() ) {
            return result;
        }
        String t = getText();
        int step = q.length();
        for ( int i = 0; i + step <= t.length(); i++ ) {
            if ( matchesAt( t, q, i, matchCase, wholeWord ) ) {
                result.add( i );
                i += step - 1;
            }
        }
        return result;
    }

    int[] find( String q, boolean matchCase, boolean wholeWord, boolean forward, boolean includeCurrent ) {
        if ( q == null || q.isEmpty() ) {
            return new int[]{ 0, 0 };
        }
        List<Integer> ms = matches( q, matchCase, wholeWord );
        if ( ms.isEmpty() ) {
            return new int[]{ 0, 0 };
        }
        IndexRange sel = getSelection();
        int pick = -1;
        if ( forward ) {
            int from = includeCurrent ? sel.getStart() : sel.getEnd();
            for ( int k = 0; k < ms.size(); k++ ) {
                if ( ms.get( k ) >= from ) {
                    pick = k;
                    break;
                }
            }
            if ( pick < 0 ) {
                pick = 0;
            }
        }
        else {
            for ( int k = ms.size() - 1; k >= 0; k-- ) {
                if ( ms.get( k ) < sel.getStart() ) {
                    pick = k;
                    break;
                }
            }
            if ( pick < 0 ) {
                pick = ms.size() - 1;
            }
        }
        int start = ms.get( pick );
        selectRange( start, Math.min( getLength(), start + q.length() ) );
        requestFollowCaret();
        return new int[]{ pick + 1, ms.size() };
    }

    int[] searchState( String q, boolean matchCase, boolean wholeWord ) {
        if ( q == null || q.isEmpty() ) {
            return new int[]{ 0, 0 };
        }
        List<Integer> ms = matches( q, matchCase, wholeWord );
        IndexRange s = getSelection();
        int idx = s.getLength() == q.length() ? ms.indexOf( s.getStart() ) + 1 : 0;
        return new int[]{ idx, ms.size() };
    }

    int[] replaceCurrent( String q, String replacement, boolean matchCase, boolean wholeWord ) {
        if ( q == null || q.isEmpty() ) {
            return new int[]{ 0, 0 };
        }
        String safeRepl = replacement == null ? "" : replacement;
        IndexRange s = getSelection();
        if ( s.getLength() == q.length() && s.getEnd() <= getLength()
             && matchesAt( getText(), q, s.getStart(), matchCase, wholeWord ) ) {
            pendingStyle = null;
            runUndoBatch( () -> {
            replaceText( s.getStart(), s.getEnd(), safeRepl );
            int end = Math.min( getLength(), s.getStart() + safeRepl.length() );
            selectRange( end, end );
            } );
            scheduleGraphicsRefresh();
            refreshMenu();
        }
        return find( q, matchCase, wholeWord, true, false );
    }

    int replaceAll( String q, String replacement, boolean matchCase, boolean wholeWord ) {
        if ( q == null || q.isEmpty() ) {
            return 0;
        }
        String safeRepl = replacement == null ? "" : replacement;
        List<Integer> ms = matches( q, matchCase, wholeWord );
        if ( !ms.isEmpty() ) {
            pendingStyle = null;
            runUndoBatch( () -> {
            for ( int k = ms.size() - 1; k >= 0; k-- ) {
                int start = ms.get( k );
                int end = Math.min( getLength(), start + q.length() );
                if ( start >= 0 && start <= end ) {
                    replaceText( start, end, safeRepl );
                }
            }
            } );
            scheduleGraphicsRefresh();
            refreshMenu();
        }
        return ms.size();
    }

    // =========================================================================
    // Shared Inline CSS Property Utilities
    // =========================================================================

    static Map<String, String> parse( String css ) {
        Map<String, String> map = new LinkedHashMap<>();
        if ( css == null || css.isBlank() ) {
            return map;
        }
        for ( String part : css.split( ";" ) ) {
            int i = part.indexOf( ':' );
            if ( i > 0 ) {
                String k = part.substring( 0, i ).trim();
                String v = part.substring( i + 1 ).trim();
                if ( !k.isEmpty() && !v.isEmpty() ) {
                    map.put( k, v );
                }
            }
        }
        return map;
    }

    static String join( Map<String, String> props ) {
        if ( props == null || props.isEmpty() ) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        props.forEach( ( k, v ) -> {
        if ( k != null && !k.isBlank() && v != null && !v.isBlank() ) {
            sb.append( k.trim() ).append( ": " ).append( sanitizeCssValue( v ) ).append( "; " );
        }
        } );
        return sb.toString();
    }

    private static String sanitizeCssValue( String v ) {
        return v.replace( ";", "" ).replace( "\r", "" ).replace( "\n", "" ).trim();
    }

    static int scriptOf( Map<String, String> p ) {
        if ( p == null ) {
            return 0;
        }
        String ty = p.get( TRANSLATE_Y );
        if ( ty == null ) {
            return 0;
        }
        double v = pxOf( ty, 0 );
        return v < 0 ? 1 : v > 0 ? -1 : 0;
    }

    private static double pxOf( String s, double fallback ) {
        if ( s == null || s.isBlank() ) {
            return fallback;
        }
        try {
            double v = Double.parseDouble( s.replace( "px", "" ).trim() );
            return Double.isFinite( v ) ? v : fallback;
        }
        catch ( NumberFormatException e ) {
            return fallback;
        }
    }

    static double baseSize( Map<String, String> p ) {
        if ( p == null ) {
            return DEFAULT_SIZE;
        }
        int s = scriptOf( p );
        if ( s != 0 ) {
            double derived = Math.round( Math.abs( pxOf( p.get( TRANSLATE_Y ), 0 ) ) / ( s == 1 ? SUPER_RISE : SUB_DROP ) );
            return derived > 0 ? derived : DEFAULT_SIZE;
        }
        double raw = pxOf( p.get( SIZE ), DEFAULT_SIZE );
        return raw > 0 ? raw : DEFAULT_SIZE;
    }

    static void setSize( Map<String, String> p, int px ) {
        if ( p == null ) {
            return;
        }
        int clamped = clampInt( px, MIN_FONT, MAX_FONT );
        int s = scriptOf( p );
        if ( s != 0 ) {
            p.remove( TRANSLATE_Y );
        }
        p.put( SIZE, clamped + "px" );
        if ( s != 0 ) {
            setScript( p, s );
        }
    }

    static void setScript( Map<String, String> p, int mode ) {
        if ( p == null ) {
            return;
        }
        int cur = scriptOf( p );
        if ( cur == mode ) {
            return;
        }
        double base = pxOf( p.get( SIZE ), DEFAULT_SIZE );
        if ( cur != 0 ) {
            base = Math.round( Math.abs( pxOf( p.get( TRANSLATE_Y ), 0 ) ) / ( cur == 1 ? SUPER_RISE : SUB_DROP ) );
            p.remove( TRANSLATE_Y );
        }
        if ( !Double.isFinite( base ) || base <= 0 ) {
            base = DEFAULT_SIZE;
        }
        if ( mode == 0 ) {
            p.put( SIZE, clampInt( (int) Math.round( base ), MIN_FONT, MAX_FONT ) + "px" );
            return;
        }
        p.put( SIZE, Math.max( 6, Math.round( base * SCRIPT_SCALE ) ) + "px" );
        p.put( TRANSLATE_Y, String.format( Locale.ROOT, "%.2fpx", mode == 1 ? -base * SUPER_RISE : base * SUB_DROP ) );
    }

    static void setScriptKeepSize( Map<String, String> p, int mode ) {
        if ( p == null ) {
            return;
        }
        if ( mode == 0 ) {
            p.remove( TRANSLATE_Y );
            return;
        }
        double base = pxOf( p.get( SIZE ), DEFAULT_SIZE * SCRIPT_SCALE ) / SCRIPT_SCALE;
        if ( !Double.isFinite( base ) || base <= 0 ) {
            base = DEFAULT_SIZE;
        }
        p.put( TRANSLATE_Y, String.format( Locale.ROOT, "%.2fpx", mode == 1 ? -base * SUPER_RISE : base * SUB_DROP ) );
    }

    private static int clampInt( int value, int min, int max ) {
        return Math.max( min, Math.min( max, value ) );
    }
}
