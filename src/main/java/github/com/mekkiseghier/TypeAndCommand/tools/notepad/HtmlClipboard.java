package github.com.mekkiseghier.TypeAndCommand.tools.notepad;

import javafx.scene.control.IndexRange;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.paint.Color;
import org.fxmisc.richtext.model.StyleSpan;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Robust HTML clipboard serialization and parsing for NotePadTextArea.
 *
 * <p>Copy writes plain text plus clean HTML (grouping contiguous list items and
 * escaping whitespace faithfully). Paste parses real-world HTML fragments from
 * browsers, IDEs, Google Docs, and Microsoft Office with proper attribute
 * tokenization, CSS cascade ordering, HSL/RGB/hex alpha compositing, safe
 * numeric/entity decoding, and strict bounds checking.
 */
final class HtmlClipboard {

    private HtmlClipboard() {
    }

    record Run( int start, int end, String style ) {
    }

    record Parsed( String text, List<Run> runs, List<ParStyle> pars ) {
    }

    private record Frame( String name, Map<String, String> prev ) {
    }

    private static final String BOLD = "-fx-font-weight";
    private static final String ITALIC = "-fx-font-style";
    private static final String UNDERLINE = "-fx-underline";
    private static final String STRIKE = "-fx-strikethrough";
    private static final String FILL = "-fx-fill";
    private static final String SIZE = "-fx-font-size";
    private static final String FAMILY = "-fx-font-family";
    private static final String HIGHLIGHT = "-rtfx-background-color";

    private static final String P_ALIGN = "@align";
    private static final String P_INDENT = "@indent";
    private static final String P_LIST = "@list";
    private static final String P_KIND = "@kind";
    private static final String P_DEPTH = "@depth";

    private static final String FRAGMENT_START = "<!--StartFragment-->";
    private static final String FRAGMENT_END = "<!--EndFragment-->";

    private static final double MIN_FONT_PX = 8.0;
    private static final double MAX_FONT_PX = 100.0;
    private static final double DEFAULT_BASE_PX = 14.0;
    private static final double MIN_ALPHA = 0.01;
    private static final double MIN_BASE_BG_ALPHA = 0.05;

    private static final Set<String> SKIP_TAGS = Set.of(
            "head", "script", "title", "template", "xml", "noscript", "svg", "math", "iframe"
    );
    private static final Set<String> VOID_TAGS = Set.of(
            "br", "hr", "img", "meta", "link", "input", "col", "area", "base", "wbr", "source", "track", "embed", "param"
    );
    private static final Set<String> BLOCK_TAGS = Set.of(
            "p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "li", "tr",
            "ul", "ol", "table", "tbody", "thead", "tfoot", "blockquote", "pre",
            "section", "article", "header", "footer", "main", "nav", "aside",
            "hr", "dl", "dt", "dd", "center", "figure", "figcaption"
    );
    private static final Set<String> LIST_TAGS = Set.of( "ul", "ol", "li" );
    private static final Set<String> INLINE_HIGHLIGHT_TAGS = Set.of(
            "span", "mark", "font", "b", "strong", "i", "em", "u", "ins",
            "s", "strike", "del", "code", "kbd", "samp", "sub", "sup", "a", "small", "big"
    );
    private static final Set<String> GENERIC_FONTS = Set.of(
            "serif", "sans-serif", "monospace", "cursive", "fantasy",
            "system-ui", "ui-sans-serif", "ui-serif", "ui-monospace", "ui-rounded",
            "inherit", "initial", "unset", "revert"
    );
    private static final Set<String> AUTO_CLOSE_P_BY = Set.of(
            "p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "ul", "ol", "li",
            "table", "blockquote", "pre", "hr", "dl", "dt", "dd", "center",
            "section", "article", "header", "footer", "main", "figure"
    );

    private static final Pattern NUMBER_TOKEN = Pattern.compile( "([+-]?(?:\\d+\\.?\\d*|\\.\\d+))(deg|rad|grad|turn|%)?" );
    private static final Pattern LENGTH_PATTERN = Pattern.compile( "^([+-]?(?:\\d+\\.?\\d*|\\.\\d+))\\s*(px|pt|em|rem|in|cm|mm|%)$" );
    private static final Pattern LIST_STYLE_PATTERN = Pattern.compile( "(?i)list-style(?:-type)?\\s*:\\s*([a-z-]+)" );
    private static final Pattern MSO_LEVEL_PATTERN = Pattern.compile( "(?i)level(\\d+)" );
    private static final Pattern CSS_COMMENT_PATTERN = Pattern.compile( "/\\*.*?\\*/", Pattern.DOTALL );
    private static final Pattern STRICT_NUMBER = Pattern.compile( "^(?:\\d+\\.?\\d*|\\.\\d+)$" );
    private static final Pattern MARKER_DIGITS = Pattern.compile( "^\\d+$" );
    private static final Pattern MARKER_ROMAN = Pattern.compile( "^(?i)[ivxlcdm]+$" );
    private static final Pattern MARKER_LETTER = Pattern.compile( "^[a-zA-Z]$" );

    // =========================================================================
    // Public (package-private) clipboard entry points
    // =========================================================================

    static void copy( NotePadTextArea area ) {
        if ( area == null ) {
            return;
        }
        IndexRange sel = area.getSelection();
        if ( sel == null || sel.getLength() == 0 ) {
            return;
        }
        int docLen = area.getLength();
        int start = clampInt( sel.getStart(), 0, docLen );
        int end = clampInt( sel.getEnd(), start, docLen );
        if ( end <= start ) {
            return;
        }
        IndexRange safeSel = new IndexRange( start, end );
        ClipboardContent content = new ClipboardContent();
        content.putString( area.getText( start, end ) );
        String html = toHtml( area, safeSel );
        if ( !html.isEmpty() ) {
            content.putHtml( html );
        }
        Clipboard.getSystemClipboard().setContent( content );
    }

    static void cut( NotePadTextArea area ) {
        if ( area == null ) {
            return;
        }
        IndexRange sel = area.getSelection();
        if ( sel == null || sel.getLength() == 0 ) {
            return;
        }
        copy( area );
        if ( area.getSelection().getLength() > 0 ) {
            area.runUndoBatch( () -> area.replaceSelection( "" ) );
        }
    }

    static void paste( NotePadTextArea area ) {
        if ( area == null ) {
            return;
        }
        area.clearPendingStyle();
        Clipboard cb = Clipboard.getSystemClipboard();
        if ( cb.hasHtml() ) {
            String html = cb.getHtml();
            if ( html != null && !html.isEmpty() ) {
                Parsed parsed = parse( html, area.getBackgroundColor() );
                if ( !parsed.text().isEmpty() ) {
                    area.runUndoBatch( () -> insert( area, parsed ) );
                    area.onAfterPaste();
                    return;
                }
            }
        }
        if ( cb.hasString() ) {
            String raw = cb.getString();
            if ( raw != null ) {
                String plain = normalizeNewlines( raw );
                area.runUndoBatch( () -> area.replaceSelection( plain ) );
                area.onAfterPaste();
            }
        }
    }

    private static void insert( NotePadTextArea area, Parsed parsed ) {
        int docLenBefore = area.getLength();
        int selStart = clampInt( area.getSelection().getStart(), 0, docLenBefore );
        int startPar = area.paragraphAt( selStart );
        boolean applyFirstPar = selStart == area.paragraphStart( startPar )
                                || area.getParagraph( startPar ).length() == 0;

        area.replaceSelection( parsed.text() );

        int docLen = area.getLength();
        int safeStart = clampInt( selStart, 0, docLen );
        int textLen = parsed.text().length();
        int end = clampInt( safeStart + textLen, safeStart, docLen );

        if ( safeStart < end ) {
            area.setStyle( safeStart, end, "" );
        }

        for ( Run r : parsed.runs() ) {
            if ( r == null || r.style() == null || r.style().isBlank() ) {
                continue;
            }
            int rs = clampInt( r.start(), 0, textLen );
            int re = clampInt( r.end(), rs, textLen );
            int from = clampInt( safeStart + rs, safeStart, end );
            int to = clampInt( safeStart + re, from, end );
            if ( from < to ) {
                area.setStyle( from, to, r.style() );
            }
        }

        int parCount = area.getParagraphs().size();
        List<ParStyle> pars = parsed.pars();
        for ( int i = 0; i < pars.size(); i++ ) {
            int targetPar = startPar + i;
            if ( targetPar >= parCount ) {
                break;
            }
            ParStyle ps = pars.get( i );
            if ( ps == null ) {
                continue;
            }
            if ( i == 0 && !applyFirstPar ) {
                continue;
            }
            if ( i == 0 && ps.isDefault() && pars.size() == 1 ) {
                continue;
            }
            area.setParagraphStyle( targetPar, ps );
        }

        area.selectRange( end, end );
    }

    // =========================================================================
    // HTML Serialization (Copy)
    // =========================================================================

    private static String toHtml( NotePadTextArea area, IndexRange sel ) {
        int parCount = area.getParagraphs().size();
        if ( parCount == 0 ) {
            return "";
        }
        int first = area.paragraphAt( sel.getStart() );
        int last = area.paragraphAt( sel.getEnd() );
        if ( last > first && sel.getEnd() == area.paragraphStart( last ) ) {
            last--;
        }
        last = clampInt( last, first, parCount - 1 );

        StringBuilder sb = new StringBuilder( "<div>" );
        Deque<String> openListTags = new ArrayDeque<>();
        Deque<ListKind> openListKinds = new ArrayDeque<>();

        for ( int p = first; p <= last; p++ ) {
            int pStart = area.paragraphStart( p );
            int pEnd = Math.min( area.getLength(), pStart + area.getParagraph( p ).length() );
            int from = clampInt( sel.getStart(), pStart, pEnd );
            int to = clampInt( sel.getEnd(), from, pEnd );
            String inner = to > from ? runsHtml( area, from, to ) : "";
            if ( inner.isEmpty() ) {
                inner = "<br>";
            }

            ParStyle ps = area.styleOf( p );
            String alignCss = ps.align() == ParAlign.LEFT
                              ? ""
                              : "text-align:" + ps.align().name().toLowerCase( Locale.ROOT ) + ";";

            if ( ps.list() == ListKind.NONE ) {
                closeListsDownTo( sb, openListTags, openListKinds, 0 );
                String marginCss = ps.indent() > 0
                                   ? "margin-left:" + Math.round( ps.indent() * ParStyle.INDENT_PX ) + "px;"
                                   : "";
                sb.append( "<p style=\"margin-top:0;margin-bottom:0;" )
                        .append( marginCss )
                        .append( alignCss )
                        .append( "\">" )
                        .append( inner )
                        .append( "</p>" );
                continue;
            }

            int targetDepth = ps.indent() + 1;
            ListKind kind = ps.list();
            boolean ordered = isOrdered( kind );
            String tag = ordered ? "ol" : "ul";

            // Close deeper lists
            closeListsDownTo( sb, openListTags, openListKinds, targetDepth );

            // If top list at exact same depth changed type or kind, restart it
            if ( openListTags.size() == targetDepth
                 && ( !tag.equals( openListTags.peek() ) || kind != openListKinds.peek() ) ) {
                sb.append( "</" ).append( openListTags.pop() ).append( '>' );
                openListKinds.pop();
            }

            // Open intermediate wrapper lists if jumping deeper
            while ( openListTags.size() < targetDepth - 1 ) {
                sb.append( '<' ).append( tag ).append( '>' );
                openListTags.push( tag );
                openListKinds.push( kind );
            }

            // Open target list container if needed
            if ( openListTags.size() < targetDepth ) {
                openListElement( sb, tag, kind, ps.indent(), ordered ? area.listNumber( p ) : 1 );
                openListTags.push( tag );
                openListKinds.push( kind );
            }

            sb.append( "<li" );
            if ( !alignCss.isEmpty() ) {
                sb.append( " style=\"" ).append( alignCss ).append( '"' );
            }
            sb.append( '>' ).append( inner ).append( "</li>" );
        }

        closeListsDownTo( sb, openListTags, openListKinds, 0 );
        return sb.append( "</div>" ).toString();
    }

    private static void openListElement( StringBuilder sb, String tag, ListKind kind, int indent, int startNum ) {
        sb.append( '<' ).append( tag ).append( " data-list=\"" ).append( kind.name() ).append( '"' );
        if ( isOrdered( kind ) ) {
            String type = kind == ListKind.LETTER ? "a" : kind == ListKind.ROMAN ? "i" : "1";
            sb.append( " type=\"" ).append( type ).append( "\" start=\"" ).append( Math.max( 1, startNum ) ).append( '"' );
        }
        else {
            String[] bulletStyles = { "disc", "circle", "square" };
            String listStyle = kind == ListKind.DASH ? "square" : bulletStyles[ Math.max( 0, indent ) % bulletStyles.length ];
            sb.append( " style=\"list-style-type:" ).append( listStyle ).append( '"' );
        }
        sb.append( '>' );
    }

    private static void closeListsDownTo(
            StringBuilder sb,
            Deque<String> openTags,
            Deque<ListKind> openKinds,
            int targetDepth
    ) {
        while ( openTags.size() > targetDepth ) {
            sb.append( "</" ).append( openTags.pop() ).append( '>' );
            openKinds.pop();
        }
    }

    private static boolean isOrdered( ListKind kind ) {
        return kind == ListKind.NUMBER || kind == ListKind.LETTER || kind == ListKind.ROMAN;
    }

    private static String runsHtml( NotePadTextArea area, int from, int to ) {
        StringBuilder sb = new StringBuilder();
        int docLen = area.getLength();
        int safeFrom = clampInt( from, 0, docLen );
        int safeTo = clampInt( to, safeFrom, docLen );
        int pos = safeFrom;
        for ( StyleSpan<String> span : area.getStyleSpans( safeFrom, safeTo ) ) {
            int len = Math.max( 0, span.getLength() );
            int next = Math.min( safeTo, pos + len );
            if ( next <= pos ) {
                pos = next;
                continue;
            }
            String segment = area.getText( pos, next );
            pos = next;
            String css = toCss( NotePadTextArea.parse( span.getStyle() ) );
            String body = escapeHtmlText( segment );
            if ( css.isEmpty() ) {
                sb.append( body );
            }
            else {
                sb.append( "<span style=\"" ).append( escapeAttr( css ) ).append( "\">" )
                        .append( body )
                        .append( "</span>" );
            }
        }
        return sb.toString();
    }

    private static String escapeAttr( String s ) {
        return s.replace( "&", "&amp;" )
                .replace( "\"", "&quot;" )
                .replace( "<", "&lt;" )
                .replace( ">", "&gt;" );
    }

    private static String escapeHtmlText( String s ) {
        StringBuilder sb = new StringBuilder( s.length() );
        int spaceRun = 0;
        for ( int i = 0; i < s.length(); i++ ) {
            char c = s.charAt( i );
            if ( c == ' ' ) {
                spaceRun++;
                continue;
            }
            if ( spaceRun > 0 ) {
                appendSpaces( sb, spaceRun );
                spaceRun = 0;
            }
            switch ( c ) {
                case '&' -> sb.append( "&amp;" );
                case '<' -> sb.append( "&lt;" );
                case '>' -> sb.append( "&gt;" );
                case '\t' -> sb.append( "&nbsp;&nbsp;&nbsp;&nbsp;" );
                case '\r' -> {
                    if ( i + 1 < s.length() && s.charAt( i + 1 ) == '\n' ) {
                        i++;
                    }
                    sb.append( "<br>" );
                }
                case '\n' -> sb.append( "<br>" );
                default -> sb.append( c );
            }
        }
        if ( spaceRun > 0 ) {
            appendSpaces( sb, spaceRun );
        }
        return sb.toString();
    }

    private static void appendSpaces( StringBuilder sb, int count ) {
        if ( count == 1 ) {
            sb.append( ' ' );
            return;
        }
        for ( int i = 0; i < count; i++ ) {
            sb.append( i % 2 == 0 ? "&nbsp;" : " " );
        }
    }

    private static String toCss( Map<String, String> p ) {
        if ( p == null || p.isEmpty() ) {
            return "";
        }
        StringBuilder css = new StringBuilder();
        List<String> decoration = new ArrayList<>( 2 );
        for ( Map.Entry<String, String> e : p.entrySet() ) {
            String k = e.getKey();
            String v = e.getValue();
            if ( k == null || v == null ) {
                continue;
            }
            String cleanVal = sanitizeCssValue( v );
            if ( cleanVal.isEmpty() ) {
                continue;
            }
            switch ( k ) {
                case BOLD -> css.append( "font-weight:" ).append( cleanVal ).append( ';' );
                case ITALIC -> css.append( "font-style:" ).append( cleanVal ).append( ';' );
                case UNDERLINE -> {
                    if ( "true".equalsIgnoreCase( cleanVal ) ) {
                        decoration.add( "underline" );
                    }
                }
                case STRIKE -> {
                    if ( "true".equalsIgnoreCase( cleanVal ) ) {
                        decoration.add( "line-through" );
                    }
                }
                case FILL -> css.append( "color:" ).append( cleanVal ).append( ';' );
                case SIZE -> css.append( "font-size:" ).append( cleanVal ).append( ';' );
                case FAMILY -> css.append( "font-family:" ).append( cleanVal ).append( ';' );
                case HIGHLIGHT -> css.append( "background-color:" ).append( cleanVal ).append( ';' );
                default -> {
                }
            }
        }
        if ( !decoration.isEmpty() ) {
            css.append( "text-decoration:" ).append( String.join( " ", decoration ) ).append( ';' );
        }
        int script = NotePadTextArea.scriptOf( p );
        if ( script != 0 ) {
            css.append( "vertical-align:" ).append( script == 1 ? "super" : "sub" ).append( ';' );
        }
        return css.toString();
    }

    private static String sanitizeCssValue( String v ) {
        return v.replace( ";", "" ).replace( "\r", "" ).replace( "\n", "" ).trim();
    }

    // =========================================================================
    // HTML Parsing (Paste)
    // =========================================================================

    static Parsed parse( String html ) {
        return parse( html, Color.WHITE );
    }

    static Parsed parse( String html, Color baseBg ) {
        if ( html == null || html.isEmpty() ) {
            return new Parsed( "", List.of(), List.of() );
        }
        String input = stripCfHtmlHeader( html );
        Color safeBg = ( baseBg != null && baseBg.getOpacity() >= MIN_BASE_BG_ALPHA ) ? baseBg : Color.WHITE;
        return new Parser( safeBg ).parse( input );
    }

    private static String stripCfHtmlHeader( String html ) {
        if ( html.startsWith( "Version:" ) ) {
            int lt = html.indexOf( '<' );
            return lt < 0 ? "" : html.substring( lt );
        }
        return html;
    }

    private static final class Parser {
        private final Color baseBg;
        private final String baseBgHex;
        private final StringBuilder out = new StringBuilder();
        private final List<Run> runs = new ArrayList<>();
        private final List<ParStyle> pars = new ArrayList<>();
        private final Deque<Frame> stack = new ArrayDeque<>();
        private final Map<String, String> classRules = new LinkedHashMap<>();
        private final Map<String, String> tagRules = new LinkedHashMap<>();
        private final StringBuilder styleBuffer = new StringBuilder();
        private final StringBuilder supportListMarker = new StringBuilder();

        private Map<String, String> cur = new LinkedHashMap<>();
        private int line = 0;
        private int skip = 0;
        private boolean inStyle = false;
        private int conditionalSkipDepth = 0;
        private boolean capturingSupportMarker = false;
        private boolean inFragment = true;
        private boolean pre = false;
        private boolean sawFragmentEnd = false;

        Parser( Color baseBg ) {
            this.baseBg = baseBg;
            this.baseBgHex = blendHex( baseBg.getRed(), baseBg.getGreen(), baseBg.getBlue(), 1.0, Color.WHITE );
        }

        Parsed parse( String html ) {
            int fs = indexOfIgnoreCase( html, FRAGMENT_START, 0 );
            int fe = indexOfIgnoreCase( html, FRAGMENT_END, 0 );
            boolean hasFragments = fs >= 0 && fe > fs;
            inFragment = !hasFragments;

            int i = 0;
            int n = html.length();
            while ( i < n && !sawFragmentEnd ) {
                char c = html.charAt( i );
                if ( c == '<' ) {
                    if ( html.regionMatches( true, i, FRAGMENT_START, 0, FRAGMENT_START.length() ) ) {
                        inFragment = true;
                        i += FRAGMENT_START.length();
                        continue;
                    }
                    if ( html.regionMatches( true, i, FRAGMENT_END, 0, FRAGMENT_END.length() ) ) {
                        sawFragmentEnd = true;
                        break;
                    }
                    if ( html.startsWith( "<!--", i ) ) {
                        int end = html.indexOf( "-->", i + 4 );
                        String comment = end < 0 ? html.substring( i + 4 ) : html.substring( i + 4, end );
                        handleConditionalComment( comment );
                        i = end < 0 ? n : end + 3;
                        continue;
                    }
                    if ( html.regionMatches( true, i, "<![if", 0, 5 ) ) {
                        int end = html.indexOf( '>', i + 5 );
                        String body = end < 0 ? html.substring( i + 2 ) : html.substring( i + 2, end );
                        openConditional( body );
                        i = end < 0 ? n : end + 1;
                        continue;
                    }
                    if ( html.regionMatches( true, i, "<![endif", 0, 8 ) ) {
                        int end = html.indexOf( '>', i + 8 );
                        closeConditional();
                        i = end < 0 ? n : end + 1;
                        continue;
                    }

                    int j = findTagEnd( html, i );
                    if ( j < 0 ) {
                        break;
                    }
                    String body = html.substring( i + 1, j ).trim();
                    i = j + 1;
                    handleTag( body );
                }
                else {
                    int j = html.indexOf( '<', i );
                    if ( j < 0 ) {
                        j = n;
                    }
                    String chunk = html.substring( i, j );
                    if ( inStyle ) {
                        styleBuffer.append( chunk );
                    }
                    else if ( conditionalSkipDepth > 0 ) {
                        if ( capturingSupportMarker ) {
                            supportListMarker.append( decodeEntities( chunk ) );
                        }
                    }
                    else if ( inFragment ) {
                        handleText( chunk );
                    }
                    i = j;
                }
            }
            return finish();
        }

        private void handleConditionalComment( String comment ) {
            String lc = comment.trim().toLowerCase( Locale.ROOT );
            if ( lc.startsWith( "[if" ) ) {
                openConditional( lc );
            }
            else if ( lc.startsWith( "[endif" ) ) {
                closeConditional();
            }
        }

        private void openConditional( String text ) {
            conditionalSkipDepth++;
            if ( conditionalSkipDepth == 1 && text.toLowerCase( Locale.ROOT ).contains( "!supportlists" ) ) {
                supportListMarker.setLength( 0 );
                capturingSupportMarker = true;
            }
        }

        private void closeConditional() {
            if ( conditionalSkipDepth > 0 ) {
                conditionalSkipDepth--;
            }
            if ( conditionalSkipDepth == 0 ) {
                if ( capturingSupportMarker ) {
                    applySupportListHint();
                    capturingSupportMarker = false;
                }
            }
        }

        private void applySupportListHint() {
            if ( !inFragment ) {
                return;
            }
            String marker = supportListMarker.toString().replace( '\u00A0', ' ' ).trim();
            if ( marker.isEmpty() ) {
                return;
            }
            ListKind inferred = inferMarkerListKind( marker );
            if ( inferred != null ) {
                cur.put( P_LIST, inferred.name() );
            }
        }

        private static ListKind inferMarkerListKind( String marker ) {
            String clean = marker.replaceAll( "[.)\\]:]+$", "" ).trim();
            if ( clean.isEmpty() ) {
                return ListKind.BULLET;
            }
            if ( MARKER_DIGITS.matcher( clean ).matches() ) {
                return ListKind.NUMBER;
            }
            if ( MARKER_ROMAN.matcher( clean ).matches() && !clean.equalsIgnoreCase( "o" ) ) {
                return ListKind.ROMAN;
            }
            if ( MARKER_LETTER.matcher( clean ).matches() && !clean.equalsIgnoreCase( "o" ) ) {
                return ListKind.LETTER;
            }
            return ListKind.BULLET;
        }

        private void handleTag( String body ) {
            if ( body.isEmpty() || body.charAt( 0 ) == '!' || body.charAt( 0 ) == '?' ) {
                return;
            }
            boolean closing = body.charAt( 0 ) == '/';
            String afterSlash = closing ? body.substring( 1 ).trim() : body;
            String name = readTagName( afterSlash );
            if ( name.isEmpty() ) {
                return;
            }
            boolean selfClosing = !closing && body.endsWith( "/" );

            if ( name.equals( "style" ) ) {
                if ( closing ) {
                    if ( inStyle ) {
                        inStyle = false;
                        parseStyleSheet( styleBuffer.toString() );
                        styleBuffer.setLength( 0 );
                    }
                }
                else if ( !selfClosing ) {
                    inStyle = true;
                    styleBuffer.setLength( 0 );
                }
                return;
            }
            if ( inStyle ) {
                return;
            }

            if ( SKIP_TAGS.contains( name ) ) {
                if ( closing ) {
                    skip = Math.max( 0, skip - 1 );
                }
                else if ( !selfClosing ) {
                    skip++;
                }
                return;
            }
            if ( skip > 0 || conditionalSkipDepth > 0 ) {
                return;
            }

            if ( inFragment && name.equals( "br" ) ) {
                if ( !closing ) {
                    breakLine();
                }
                return;
            }

            // Implicit HTML closing for <p> and <li>
            if ( !closing ) {
                if ( AUTO_CLOSE_P_BY.contains( name ) && isTopOpen( "p" ) ) {
                    popTo( "p" );
                }
                if ( name.equals( "li" ) && isTopOpenBefore( "li", LIST_TAGS ) ) {
                    if ( inFragment ) {
                        capturePar();
                    }
                    popTo( "li" );
                }
            }

            if ( name.equals( "pre" ) ) {
                pre = !closing;
            }
            if ( inFragment && BLOCK_TAGS.contains( name ) ) {
                if ( closing && name.equals( "li" ) ) {
                    capturePar();
                }
                newline();
            }
            if ( VOID_TAGS.contains( name ) ) {
                return;
            }

            if ( closing ) {
                if ( isOpen( name ) ) {
                    popTo( name );
                }
            }
            else if ( !selfClosing ) {
                String attrText = afterSlash.length() > name.length()
                                  ? afterSlash.substring( name.length() )
                                  : "";
                Map<String, String> attrs = parseAttributes( attrText );
                Map<String, String> props = new LinkedHashMap<>( cur );
                applyTag( props, name, attrs, tagRules, classRules, baseBg, baseBgHex );
                stack.push( new Frame( name, cur ) );
                cur = props;
            }
        }

        private boolean isOpen( String name ) {
            for ( Frame f : stack ) {
                if ( f.name().equals( name ) ) {
                    return true;
                }
            }
            return false;
        }

        private boolean isTopOpen( String name ) {
            return !stack.isEmpty() && stack.peek().name().equals( name );
        }

        private boolean isTopOpenBefore( String target, Set<String> barriers ) {
            for ( Frame f : stack ) {
                if ( f.name().equals( target ) ) {
                    return true;
                }
                if ( barriers.contains( f.name() ) ) {
                    return false;
                }
            }
            return false;
        }

        private void popTo( String name ) {
            while ( !stack.isEmpty() ) {
                Frame f = stack.pop();
                cur = f.prev();
                if ( f.name().equals( name ) ) {
                    return;
                }
            }
        }

        private void parseStyleSheet( String css ) {
            if ( css == null || css.isBlank() ) {
                return;
            }
            String cleaned = CSS_COMMENT_PATTERN.matcher( css ).replaceAll( "" );
            int i = 0;
            int n = cleaned.length();
            while ( i < n ) {
                int open = cleaned.indexOf( '{', i );
                if ( open < 0 ) {
                    break;
                }
                String selectorText = cleaned.substring( i, open ).trim();
                int close = findMatchingBrace( cleaned, open );
                if ( close < 0 ) {
                    break;
                }
                String body = cleaned.substring( open + 1, close ).trim();
                i = close + 1;

                if ( selectorText.isEmpty() || body.isEmpty() ) {
                    continue;
                }
                // Skip @-rules like @media/@page/@font-face cleanly without polluting class/tag maps
                if ( selectorText.startsWith( "@" ) ) {
                    if ( selectorText.toLowerCase( Locale.ROOT ).startsWith( "@media" )
                         || selectorText.toLowerCase( Locale.ROOT ).startsWith( "@supports" ) ) {
                        // Ignore responsive overrides rather than mis-parsing them as selectors
                    }
                    continue;
                }
                for ( String rawSel : selectorText.split( "," ) ) {
                    String sel = rawSel.trim().toLowerCase( Locale.ROOT );
                    int pseudo = sel.indexOf( ':' );
                    if ( pseudo >= 0 ) {
                        sel = sel.substring( 0, pseudo ).trim();
                    }
                    if ( sel.isEmpty() ) {
                        continue;
                    }
                    int combinator = Math.max( sel.lastIndexOf( ' ' ), Math.max( sel.lastIndexOf( '>' ), sel.lastIndexOf( '+' ) ) );
                    String last = combinator >= 0 ? sel.substring( combinator + 1 ).trim() : sel;
                    int dot = last.indexOf( '.' );
                    if ( dot >= 0 ) {
                        String cls = last.substring( dot + 1 ).trim();
                        if ( !cls.isEmpty() && !cls.contains( "[" ) && !cls.contains( "#" ) ) {
                            classRules.merge( cls, body, ( a, b ) -> a + ";" + b );
                        }
                    }
                    else if ( isSimpleTagSelector( last ) ) {
                        tagRules.merge( last, body, ( a, b ) -> a + ";" + b );
                    }
                }
            }
        }

        private void handleText( String raw ) {
            if ( skip > 0 || inStyle || conditionalSkipDepth > 0 ) {
                return;
            }
            String t = decodeEntities( raw );
            if ( pre ) {
                t = normalizeNewlines( t );
            }
            else {
                t = collapseWhitespace( t );
                if ( t.startsWith( " " ) && ( out.length() == 0 || endsWithBreakOrSpace() ) ) {
                    t = t.substring( 1 );
                }
            }
            t = t.replace( '\u00A0', ' ' );
            if ( t.isEmpty() ) {
                return;
            }

            int idx = 0;
            while ( true ) {
                int nl = t.indexOf( '\n', idx );
                String part = nl < 0 ? t.substring( idx ) : t.substring( idx, nl );
                if ( !part.isEmpty() ) {
                    capturePar();
                    appendRun( part );
                }
                if ( nl < 0 ) {
                    break;
                }
                breakLine();
                idx = nl + 1;
            }
        }

        private void appendRun( String text ) {
            String style = NotePadTextArea.join( textProps( cur ) );
            int start = out.length();
            out.append( text );
            int end = out.length();
            if ( !runs.isEmpty() ) {
                Run last = runs.get( runs.size() - 1 );
                if ( last.end() == start && last.style().equals( style ) ) {
                    runs.set( runs.size() - 1, new Run( last.start(), end, style ) );
                    return;
                }
            }
            runs.add( new Run( start, end, style ) );
        }

        private void breakLine() {
            capturePar();
            out.append( '\n' );
            line++;
        }

        private void newline() {
            if ( out.length() > 0 && out.charAt( out.length() - 1 ) != '\n' ) {
                breakLine();
            }
        }

        private boolean endsWithBreakOrSpace() {
            char last = out.charAt( out.length() - 1 );
            return last == '\n' || last == ' ';
        }

        private void capturePar() {
            while ( pars.size() <= line ) {
                pars.add( null );
            }
            if ( pars.get( line ) == null ) {
                pars.set( line, parOf( cur ) );
            }
        }

        private Parsed finish() {
            int len = out.length();
            while ( len > 0 && out.charAt( len - 1 ) == '\n' ) {
                len--;
            }
            out.setLength( len );

            int lines = 1;
            for ( int k = 0; k < len; k++ ) {
                if ( out.charAt( k ) == '\n' ) {
                    lines++;
                }
            }
            List<ParStyle> finalPars = new ArrayList<>( lines );
            for ( int k = 0; k < lines; k++ ) {
                ParStyle ps = k < pars.size() ? pars.get( k ) : null;
                finalPars.add( ps == null ? ParStyle.DEFAULT : ps );
            }

            List<Run> fixed = new ArrayList<>( runs.size() );
            for ( Run r : runs ) {
                int end = Math.min( r.end(), len );
                if ( r.start() < end ) {
                    fixed.add( new Run( r.start(), end, r.style() ) );
                }
            }
            return new Parsed( out.toString(), fixed, finalPars );
        }
    }

    // =========================================================================
    // Zero-regex attribute, CSS, and entity helpers
    // =========================================================================

    private static int findTagEnd( String html, int openPos ) {
        char quote = 0;
        for ( int i = openPos + 1; i < html.length(); i++ ) {
            char c = html.charAt( i );
            if ( quote != 0 ) {
                if ( c == quote ) {
                    quote = 0;
                }
            }
            else if ( c == '"' || c == '\'' ) {
                quote = c;
            }
            else if ( c == '>' ) {
                return i;
            }
        }
        return -1;
    }

    private static int findMatchingBrace( String css, int openIdx ) {
        int depth = 1;
        char quote = 0;
        for ( int i = openIdx + 1; i < css.length(); i++ ) {
            char c = css.charAt( i );
            if ( quote != 0 ) {
                if ( c == '\\' ) {
                    i++;
                }
                else if ( c == quote ) {
                    quote = 0;
                }
                continue;
            }
            if ( c == '"' || c == '\'' ) {
                quote = c;
            }
            else if ( c == '{' ) {
                depth++;
            }
            else if ( c == '}' ) {
                depth--;
                if ( depth == 0 ) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static String readTagName( String s ) {
        int k = 0;
        int n = s.length();
        while ( k < n ) {
            char c = s.charAt( k );
            if ( Character.isLetterOrDigit( c ) || c == '-' || c == '_' || c == ':' ) {
                k++;
            }
            else {
                break;
            }
        }
        return s.substring( 0, k ).toLowerCase( Locale.ROOT );
    }

    private static boolean isSimpleTagSelector( String s ) {
        if ( s.isEmpty() ) {
            return false;
        }
        for ( int i = 0; i < s.length(); i++ ) {
            char c = s.charAt( i );
            if ( !( ( c >= 'a' && c <= 'z' ) || ( c >= '0' && c <= '9' ) || c == '-' ) ) {
                return false;
            }
        }
        return true;
    }

    private static Map<String, String> parseAttributes( String s ) {
        Map<String, String> attrs = new LinkedHashMap<>();
        int i = 0;
        int n = s.length();
        while ( i < n ) {
            while ( i < n && Character.isWhitespace( s.charAt( i ) ) ) {
                i++;
            }
            if ( i >= n || s.charAt( i ) == '/' ) {
                break;
            }
            int nameStart = i;
            while ( i < n ) {
                char c = s.charAt( i );
                if ( Character.isWhitespace( c ) || c == '=' || c == '/' || c == '>' ) {
                    break;
                }
                i++;
            }
            String name = s.substring( nameStart, i ).toLowerCase( Locale.ROOT );
            if ( name.isEmpty() ) {
                i++;
                continue;
            }
            while ( i < n && Character.isWhitespace( s.charAt( i ) ) ) {
                i++;
            }
            if ( i < n && s.charAt( i ) == '=' ) {
                i++;
                while ( i < n && Character.isWhitespace( s.charAt( i ) ) ) {
                    i++;
                }
                String value;
                if ( i < n && ( s.charAt( i ) == '"' || s.charAt( i ) == '\'' ) ) {
                    char quote = s.charAt( i++ );
                    int valStart = i;
                    while ( i < n && s.charAt( i ) != quote ) {
                        i++;
                    }
                    value = s.substring( valStart, i );
                    if ( i < n ) {
                        i++;
                    }
                }
                else {
                    int valStart = i;
                    while ( i < n && !Character.isWhitespace( s.charAt( i ) ) && s.charAt( i ) != '>' ) {
                        i++;
                    }
                    value = s.substring( valStart, i );
                    if ( value.endsWith( "/" ) && i == n ) {
                        value = value.substring( 0, value.length() - 1 );
                    }
                }
                attrs.putIfAbsent( name, decodeEntities( value ) );
            }
            else {
                attrs.putIfAbsent( name, "" );
            }
        }
        return attrs;
    }

    private static List<String> splitCssDeclarations( String css ) {
        List<String> list = new ArrayList<>();
        int start = 0;
        int parenDepth = 0;
        char quote = 0;
        for ( int i = 0; i < css.length(); i++ ) {
            char c = css.charAt( i );
            if ( quote != 0 ) {
                if ( c == '\\' ) {
                    i++;
                }
                else if ( c == quote ) {
                    quote = 0;
                }
                continue;
            }
            if ( c == '"' || c == '\'' ) {
                quote = c;
            }
            else if ( c == '(' ) {
                parenDepth++;
            }
            else if ( c == ')' && parenDepth > 0 ) {
                parenDepth--;
            }
            else if ( c == ';' && parenDepth == 0 ) {
                String decl = css.substring( start, i ).trim();
                if ( !decl.isEmpty() ) {
                    list.add( decl );
                }
                start = i + 1;
            }
        }
        if ( start < css.length() ) {
            String decl = css.substring( start ).trim();
            if ( !decl.isEmpty() ) {
                list.add( decl );
            }
        }
        return list;
    }

    private static String collapseWhitespace( String t ) {
        StringBuilder sb = new StringBuilder( t.length() );
        boolean inWs = false;
        for ( int i = 0; i < t.length(); i++ ) {
            char c = t.charAt( i );
            if ( c == ' ' || c == '\t' || c == '\r' || c == '\n' || c == '\f' ) {
                if ( !inWs ) {
                    sb.append( ' ' );
                    inWs = true;
                }
            }
            else {
                sb.append( c );
                inWs = false;
            }
        }
        return sb.toString();
    }

    private static String normalizeNewlines( String s ) {
        return s.replace( "\r\n", "\n" ).replace( '\r', '\n' );
    }

    private static int indexOfIgnoreCase( String haystack, String needle, int from ) {
        int max = haystack.length() - needle.length();
        for ( int i = Math.max( 0, from ); i <= max; i++ ) {
            if ( haystack.regionMatches( true, i, needle, 0, needle.length() ) ) {
                return i;
            }
        }
        return -1;
    }

    // =========================================================================
    // Tag & CSS Cascade Application
    // =========================================================================

    private static Map<String, String> textProps( Map<String, String> all ) {
        Map<String, String> m = new LinkedHashMap<>();
        for ( Map.Entry<String, String> e : all.entrySet() ) {
            if ( !e.getKey().startsWith( "@" ) ) {
                m.put( e.getKey(), e.getValue() );
            }
        }
        return m;
    }

    private static ParStyle parOf( Map<String, String> cur ) {
        ParAlign align = parseEnum( ParAlign.class, cur.get( P_ALIGN ), ParAlign.LEFT );
        ListKind list = parseEnum( ListKind.class, cur.get( P_LIST ), ListKind.NONE );
        return new ParStyle( align, intOf( cur.get( P_INDENT ), 0 ), list );
    }

    private static <E extends Enum<E>> E parseEnum( Class<E> type, String value, E fallback ) {
        if ( value == null || value.isBlank() ) {
            return fallback;
        }
        try {
            return Enum.valueOf( type, value.trim().toUpperCase( Locale.ROOT ) );
        }
        catch ( IllegalArgumentException ignored ) {
            return fallback;
        }
    }

    private static int intOf( String s, int fallback ) {
        if ( s == null ) {
            return fallback;
        }
        try {
            return Integer.parseInt( s.trim() );
        }
        catch ( NumberFormatException e ) {
            return fallback;
        }
    }

    private static void applyTag(
            Map<String, String> props,
            String name,
            Map<String, String> attrs,
            Map<String, String> tagRules,
            Map<String, String> classRules,
            Color baseBg,
            String baseBgHex
    ) {
        boolean alreadyInList = props.containsKey( P_LIST ) && !ListKind.NONE.name().equals( props.get( P_LIST ) );
        boolean allowHighlight = INLINE_HIGHLIGHT_TAGS.contains( name );

        // 1. User-agent tag defaults (lowest specificity)
        applyTagDefaults( props, name, attrs, baseBg );

        // 2. Author tag stylesheet rules
        String tagCss = tagRules.get( name );
        if ( tagCss != null ) {
            applyCss( props, tagCss, allowHighlight, baseBg, baseBgHex );
        }

        // 3. Author class stylesheet rules
        String classAttr = attrs.get( "class" );
        boolean isMsoListClass = false;
        if ( classAttr != null && !classAttr.isBlank() ) {
            for ( String cls : classAttr.trim().split( "\\s+" ) ) {
                String lowCls = cls.toLowerCase( Locale.ROOT );
                if ( lowCls.startsWith( "msolistparagraph" ) ) {
                    isMsoListClass = true;
                }
                String clsCss = classRules.get( lowCls );
                if ( clsCss != null ) {
                    applyCss( props, clsCss, allowHighlight, baseBg, baseBgHex );
                }
            }
        }

        // 4. Inline attributes & style (highest specificity)
        String style = attrs.get( "style" );
        if ( BLOCK_TAGS.contains( name ) ) {
            ParAlign align = alignOf( attrs.get( "align" ), style );
            if ( align != null ) {
                props.put( P_ALIGN, align.name() );
            }
            boolean hasMsoList = isMsoListClass || ( style != null && style.toLowerCase( Locale.ROOT ).contains( "mso-list:" ) );
            if ( hasMsoList && !LIST_TAGS.contains( name ) ) {
                props.putIfAbsent( P_LIST, ListKind.BULLET.name() );
                int level = 1;
                if ( style != null ) {
                    Matcher lm = MSO_LEVEL_PATTERN.matcher( style );
                    if ( lm.find() ) {
                        level = Math.max( 1, intOf( lm.group( 1 ), 1 ) );
                    }
                }
                props.put( P_INDENT, String.valueOf( Math.min( ParStyle.MAX_INDENT, level - 1 ) ) );
            }
            else if ( !LIST_TAGS.contains( name ) && !alreadyInList ) {
                applyIndentCss( props, style );
            }
        }
        applyCss( props, style, allowHighlight, baseBg, baseBgHex );
    }

    private static void applyTagDefaults( Map<String, String> props, String name, Map<String, String> attrs, Color baseBg ) {
        switch ( name ) {
            case "b", "strong" -> props.put( BOLD, "bold" );
            case "h1" -> {
                props.put( BOLD, "bold" );
                props.put( SIZE, "24px" );
            }
            case "h2" -> {
                props.put( BOLD, "bold" );
                props.put( SIZE, "20px" );
            }
            case "h3" -> {
                props.put( BOLD, "bold" );
                props.put( SIZE, "17px" );
            }
            case "h4" -> {
                props.put( BOLD, "bold" );
                props.put( SIZE, "15px" );
            }
            case "h5" -> {
                props.put( BOLD, "bold" );
                props.put( SIZE, "14px" );
            }
            case "h6" -> {
                props.put( BOLD, "bold" );
                props.put( SIZE, "13px" );
            }
            case "i", "em", "cite", "dfn", "var" -> props.put( ITALIC, "italic" );
            case "u", "ins" -> props.put( UNDERLINE, "true" );
            case "s", "strike", "del" -> props.put( STRIKE, "true" );
            case "mark" -> props.put( HIGHLIGHT, "#FFFF00" );
            case "code", "pre", "kbd", "samp" -> props.putIfAbsent( FAMILY, "'Consolas'" );
            case "sub" -> NotePadTextArea.setScript( props, -1 );
            case "sup" -> NotePadTextArea.setScript( props, 1 );
            case "small" -> props.put( SIZE, "12px" );
            case "big" -> props.put( SIZE, "16px" );
            case "center" -> props.put( P_ALIGN, ParAlign.CENTER.name() );
            case "blockquote" -> addIndent( props, 1 );
            case "ul", "ol" -> {
                props.put( P_DEPTH, String.valueOf( intOf( props.get( P_DEPTH ), 0 ) + 1 ) );
                props.put( P_KIND, listKindOf( name, attrs, ListKind.NONE ).name() );
            }
            case "li" -> {
                ListKind baseKind = parseEnum( ListKind.class, props.get( P_KIND ), ListKind.BULLET );
                ListKind itemKind = listKindOf( name, attrs, baseKind );
                props.put( P_LIST, itemKind.name() );
                int depthIndent = Math.max( 0, intOf( props.get( P_DEPTH ), 0 ) - 1 );
                int ariaLevel = intOf( attrs.get( "aria-level" ), 0 );
                if ( ariaLevel > 0 ) {
                    depthIndent = Math.max( depthIndent, ariaLevel - 1 );
                }
                props.put( P_INDENT, String.valueOf( Math.min( ParStyle.MAX_INDENT, depthIndent ) ) );
            }
            case "font" -> {
                String color = parseColor( lower( attrs.get( "color" ) ), baseBg );
                if ( color != null ) {
                    props.put( FILL, color );
                }
                applyFamily( props, attrs.get( "face" ) );
                String fontSizeAttr = attrs.get( "size" );
                if ( fontSizeAttr != null ) {
                    int mapped = mapLegacyFontSize( fontSizeAttr.trim() );
                    if ( mapped > 0 ) {
                        props.put( SIZE, mapped + "px" );
                    }
                }
            }
            default -> {
            }
        }
    }

    private static int mapLegacyFontSize( String v ) {
        return switch ( v ) {
            case "1" -> 10;
            case "2" -> 12;
            case "3" -> 14;
            case "4" -> 16;
            case "5" -> 19;
            case "6" -> 24;
            case "7" -> 32;
            default -> -1;
        };
    }

    private static void addIndent( Map<String, String> props, int levels ) {
        int v = intOf( props.get( P_INDENT ), 0 ) + levels;
        props.put( P_INDENT, String.valueOf( clampInt( v, 0, ParStyle.MAX_INDENT ) ) );
    }

    private static ParAlign alignOf( String attrValue, String style ) {
        ParAlign result = alignName( lower( attrValue ) );
        if ( style != null ) {
            for ( String decl : splitCssDeclarations( style ) ) {
                int colon = decl.indexOf( ':' );
                if ( colon > 0 && decl.substring( 0, colon ).trim().equalsIgnoreCase( "text-align" ) ) {
                    ParAlign a = alignName( stripImportant( lower( decl.substring( colon + 1 ) ) ) );
                    if ( a != null ) {
                        result = a;
                    }
                }
            }
        }
        return result;
    }

    private static ParAlign alignName( String v ) {
        return switch ( v ) {
            case "left", "start" -> ParAlign.LEFT;
            case "center" -> ParAlign.CENTER;
            case "right", "end" -> ParAlign.RIGHT;
            case "justify" -> ParAlign.JUSTIFY;
            default -> null;
        };
    }

    private static void applyIndentCss( Map<String, String> props, String style ) {
        if ( style == null || style.isBlank() ) {
            return;
        }
        double px = 0;
        for ( String decl : splitCssDeclarations( style ) ) {
            int colon = decl.indexOf( ':' );
            if ( colon <= 0 ) {
                continue;
            }
            String key = decl.substring( 0, colon ).trim().toLowerCase( Locale.ROOT );
            if ( !key.equals( "margin-left" ) && !key.equals( "padding-left" ) && !key.equals( "padding-inline-start" ) ) {
                continue;
            }
            String rawVal = stripImportant( lower( decl.substring( colon + 1 ) ) );
            double len = parseLengthPx( rawVal, DEFAULT_BASE_PX );
            if ( len > 0 ) {
                px += len;
            }
        }
        int levels = (int) Math.round( px / ParStyle.INDENT_PX );
        if ( levels > 0 ) {
            addIndent( props, levels );
        }
    }

    private static ListKind listKindOf( String name, Map<String, String> attrs, ListKind fallback ) {
        ListKind kind = name.equals( "ol" ) ? ListKind.NUMBER
                                            : name.equals( "ul" ) ? ListKind.BULLET : fallback;

        String type = attrs.get( "type" );
        if ( type != null ) {
            switch ( type.trim() ) {
                case "a", "A" -> kind = ListKind.LETTER;
                case "i", "I" -> kind = ListKind.ROMAN;
                case "1" -> kind = ListKind.NUMBER;
                default -> {
                }
            }
        }

        String style = attrs.get( "style" );
        if ( style != null ) {
            Matcher m = LIST_STYLE_PATTERN.matcher( style );
            if ( m.find() ) {
                switch ( m.group( 1 ).toLowerCase( Locale.ROOT ) ) {
                    case "decimal", "decimal-leading-zero" -> kind = ListKind.NUMBER;
                    case "lower-alpha", "upper-alpha", "lower-latin", "upper-latin" -> kind = ListKind.LETTER;
                    case "lower-roman", "upper-roman" -> kind = ListKind.ROMAN;
                    case "disc", "circle", "square" -> kind = ListKind.BULLET;
                    case "none" -> kind = ListKind.NONE;
                    default -> {
                    }
                }
            }
        }

        String dataList = attrs.get( "data-list" );
        if ( dataList != null ) {
            kind = parseEnum( ListKind.class, dataList, kind );
        }
        return kind;
    }

    private static void applyCss( Map<String, String> p, String css, boolean allowHighlight, Color baseBg, String baseBgHex ) {
        if ( css == null || css.isBlank() ) {
            return;
        }
        for ( String decl : splitCssDeclarations( css ) ) {
            int colon = decl.indexOf( ':' );
            if ( colon <= 0 ) {
                continue;
            }
            String key = decl.substring( 0, colon ).trim().toLowerCase( Locale.ROOT );
            String value = decl.substring( colon + 1 ).trim();
            String lv = stripImportant( value.toLowerCase( Locale.ROOT ) );

            switch ( key ) {
                case "font-weight" -> {
                    if ( lv.equals( "bold" ) || lv.equals( "bolder" ) ) {
                        p.put( BOLD, "bold" );
                    }
                    else if ( lv.equals( "normal" ) || lv.equals( "lighter" ) ) {
                        p.remove( BOLD );
                    }
                    else {
                        double weight = parseStrictNumber( lv, -1 );
                        if ( weight >= 600 ) {
                            p.put( BOLD, "bold" );
                        }
                        else if ( weight > 0 ) {
                            p.remove( BOLD );
                        }
                    }
                }
                case "font-style" -> {
                    if ( lv.equals( "italic" ) || lv.equals( "oblique" ) ) {
                        p.put( ITALIC, "italic" );
                    }
                    else if ( lv.equals( "normal" ) ) {
                        p.remove( ITALIC );
                    }
                }
                case "text-decoration", "text-decoration-line" -> {
                    if ( lv.contains( "underline" ) ) {
                        p.put( UNDERLINE, "true" );
                    }
                    if ( lv.contains( "line-through" ) ) {
                        p.put( STRIKE, "true" );
                    }
                    if ( lv.equals( "none" ) ) {
                        p.remove( UNDERLINE );
                        p.remove( STRIKE );
                    }
                }
                case "vertical-align" -> {
                    int mode = lv.equals( "super" ) || lv.equals( "sup" ) ? 1 : lv.equals( "sub" ) ? -1 : 0;
                    if ( mode != 0 || lv.equals( "baseline" ) ) {
                        if ( p.containsKey( SIZE ) ) {
                            NotePadTextArea.setScriptKeepSize( p, mode );
                        }
                        else {
                            NotePadTextArea.setScript( p, mode );
                        }
                    }
                }
                case "color" -> {
                    String hex = parseColor( lv, baseBg );
                    if ( hex != null ) {
                        p.put( FILL, hex );
                    }
                }
                case "background-color", "background" -> {
                    if ( !allowHighlight ) {
                        break;
                    }
                    if ( lv.equals( "transparent" ) || lv.equals( "none" ) || isZeroAlphaColor( lv ) ) {
                        p.remove( HIGHLIGHT );
                    }
                    else {
                        String hex = extractBackgroundColor( lv, baseBg );
                        if ( hex != null && !hex.equalsIgnoreCase( baseBgHex ) ) {
                            p.put( HIGHLIGHT, hex );
                        }
                    }
                }
                case "font-size" -> {
                    double px = parseFontSizePx( lv );
                    if ( px > 0 ) {
                        long rounded = Math.max( Math.round( MIN_FONT_PX ), Math.min( Math.round( MAX_FONT_PX ), Math.round( px ) ) );
                        p.put( SIZE, rounded + "px" );
                    }
                }
                case "font-family" -> applyFamily( p, value );
                default -> {
                }
            }
        }
    }

    private static String stripImportant( String lv ) {
        return lv.replace( "!important", "" ).trim();
    }

    private static double parseLengthPx( String lv, double baseEm ) {
        Matcher m = LENGTH_PATTERN.matcher( lv );
        if ( !m.matches() ) {
            return -1;
        }
        double v = safeDouble( m.group( 1 ), Double.NaN );
        if ( !Double.isFinite( v ) ) {
            return -1;
        }
        return switch ( m.group( 2 ) ) {
            case "pt" -> v * 4.0 / 3.0;
            case "em", "rem" -> v * baseEm;
            case "in" -> v * 96.0;
            case "cm" -> v * 96.0 / 2.54;
            case "mm" -> v * 96.0 / 25.4;
            case "%" -> baseEm * v / 100.0;
            default -> v;
        };
    }

    private static double parseFontSizePx( String lv ) {
        double len = parseLengthPx( lv, DEFAULT_BASE_PX );
        if ( len > 0 ) {
            return len;
        }
        return switch ( lv ) {
            case "xx-small" -> 9;
            case "x-small" -> 10;
            case "small" -> 12;
            case "medium" -> 14;
            case "large" -> 18;
            case "x-large" -> 22;
            case "xx-large" -> 28;
            default -> -1;
        };
    }

    private static double parseStrictNumber( String s, double fallback ) {
        if ( s == null || !STRICT_NUMBER.matcher( s ).matches() ) {
            return fallback;
        }
        return safeDouble( s, fallback );
    }

    private static double safeDouble( String s, double fallback ) {
        try {
            double d = Double.parseDouble( s );
            return Double.isFinite( d ) ? d : fallback;
        }
        catch ( NumberFormatException e ) {
            return fallback;
        }
    }

    private static void applyFamily( Map<String, String> p, String value ) {
        if ( value == null || value.isBlank() ) {
            return;
        }
        String fallbackGeneric = null;
        for ( String rawPart : value.split( "," ) ) {
            String clean = rawPart.replace( "\"", "" ).replace( "'", "" ).replace( ";", "" ).trim();
            if ( clean.isEmpty() || clean.startsWith( "-" ) || clean.startsWith( "var(" ) ) {
                continue;
            }
            String low = clean.toLowerCase( Locale.ROOT );
            if ( GENERIC_FONTS.contains( low ) ) {
                if ( fallbackGeneric == null ) {
                    fallbackGeneric = switch ( low ) {
                        case "monospace", "ui-monospace" -> "Consolas";
                        case "serif", "ui-serif" -> "Georgia";
                        case "sans-serif", "ui-sans-serif", "system-ui" -> "Arial";
                        default -> null;
                    };
                }
                continue;
            }
            p.put( FAMILY, "'" + clean + "'" );
            return;
        }
        if ( fallbackGeneric != null ) {
            p.put( FAMILY, "'" + fallbackGeneric + "'" );
        }
    }

    // =========================================================================
    // Color Parsing & Alpha Compositing
    // =========================================================================

    private static boolean isZeroAlphaColor( String lv ) {
        if ( lv.startsWith( "rgb" ) || lv.startsWith( "hsl" ) ) {
            double[] comps = parseFunctionalNumbers( lv );
            if ( comps != null && comps.length == 4 ) {
                return comps[ 3 ] <= MIN_ALPHA;
            }
        }
        return false;
    }

    private static String extractBackgroundColor( String lv, Color baseBg ) {
        String direct = parseColor( lv, baseBg );
        if ( direct != null ) {
            return direct;
        }
        String fn = extractFunctionCall( lv, "rgb" );
        if ( fn != null ) {
            return parseColor( fn, baseBg );
        }
        fn = extractFunctionCall( lv, "hsl" );
        if ( fn != null ) {
            return parseColor( fn, baseBg );
        }
        for ( String token : lv.split( "\\s+" ) ) {
            String hex = parseColor( token, baseBg );
            if ( hex != null ) {
                return hex;
            }
        }
        return null;
    }

    private static String extractFunctionCall( String lv, String prefix ) {
        int idx = lv.indexOf( prefix );
        if ( idx < 0 ) {
            return null;
        }
        int close = lv.indexOf( ')', idx );
        if ( close <= idx ) {
            return null;
        }
        return lv.substring( idx, close + 1 );
    }

    private static String parseColor( String lv, Color baseBg ) {
        if ( lv == null ) {
            return null;
        }
        lv = lv.trim();
        if ( lv.isEmpty() || lv.equals( "transparent" ) || lv.equals( "inherit" ) || lv.equals( "initial" )
             || lv.equals( "unset" ) || lv.equals( "currentcolor" ) || lv.equals( "windowtext" )
             || lv.equals( "none" ) || lv.equals( "auto" ) ) {
            return null;
        }
        Color safeBg = baseBg != null ? baseBg : Color.WHITE;

        if ( lv.startsWith( "rgb" ) ) {
            double[] vals = parseFunctionalNumbers( lv );
            if ( vals == null ) {
                return null;
            }
            double alpha = vals.length == 4 ? vals[ 3 ] : 1.0;
            if ( alpha <= MIN_ALPHA ) {
                return null;
            }
            return blendHex( clamp01( vals[ 0 ] ), clamp01( vals[ 1 ] ), clamp01( vals[ 2 ] ), alpha, safeBg );
        }

        if ( lv.startsWith( "hsl" ) ) {
            double[] vals = parseHsl( lv );
            if ( vals == null ) {
                return null;
            }
            double alpha = vals[ 3 ];
            if ( alpha <= MIN_ALPHA ) {
                return null;
            }
            double[] rgb = hslToRgb( vals[ 0 ], vals[ 1 ], vals[ 2 ] );
            return blendHex( rgb[ 0 ], rgb[ 1 ], rgb[ 2 ], alpha, safeBg );
        }

        try {
            Color c = Color.web( lv );
            if ( c.getOpacity() <= MIN_ALPHA ) {
                return null;
            }
            return blendHex( c.getRed(), c.getGreen(), c.getBlue(), c.getOpacity(), safeBg );
        }
        catch ( IllegalArgumentException ex ) {
            return null;
        }
    }

    /**
     * Parses rgb()/rgba() into normalized [r, g, b] or [r, g, b, a] in [0, 1].
     */
    private static double[] parseFunctionalNumbers( String fn ) {
        if ( fn.startsWith( "hsl" ) ) {
            return parseHsl( fn );
        }
        int open = fn.indexOf( '(' );
        int close = fn.lastIndexOf( ')' );
        if ( open < 0 || close <= open ) {
            return null;
        }
        String inner = fn.substring( open + 1, close ).trim();
        Matcher m = NUMBER_TOKEN.matcher( inner );
        double[] raw = new double[ 4 ];
        boolean[] pct = new boolean[ 4 ];
        int count = 0;
        while ( m.find() && count < 4 ) {
            double val = safeDouble( m.group( 1 ), Double.NaN );
            if ( !Double.isFinite( val ) ) {
                return null;
            }
            raw[ count ] = val;
            pct[ count ] = "%".equals( m.group( 2 ) );
            count++;
        }
        if ( count < 3 ) {
            return null;
        }
        double r = pct[ 0 ] ? raw[ 0 ] / 100.0 : raw[ 0 ] / 255.0;
        double g = pct[ 1 ] ? raw[ 1 ] / 100.0 : raw[ 1 ] / 255.0;
        double b = pct[ 2 ] ? raw[ 2 ] / 100.0 : raw[ 2 ] / 255.0;
        if ( count == 4 ) {
            double a = pct[ 3 ] ? raw[ 3 ] / 100.0 : raw[ 3 ];
            return new double[]{ clamp01( r ), clamp01( g ), clamp01( b ), clamp01( a ) };
        }
        return new double[]{ clamp01( r ), clamp01( g ), clamp01( b ) };
    }

    /**
     * Parses hsl()/hsla() into [hueDegrees, sat01, light01, alpha01].
     */
    private static double[] parseHsl( String fn ) {
        int open = fn.indexOf( '(' );
        int close = fn.lastIndexOf( ')' );
        if ( open < 0 || close <= open ) {
            return null;
        }
        String inner = fn.substring( open + 1, close ).trim();
        Matcher m = NUMBER_TOKEN.matcher( inner );
        double[] raw = new double[ 4 ];
        String[] units = new String[ 4 ];
        int count = 0;
        while ( m.find() && count < 4 ) {
            double val = safeDouble( m.group( 1 ), Double.NaN );
            if ( !Double.isFinite( val ) ) {
                return null;
            }
            raw[ count ] = val;
            units[ count ] = m.group( 2 ) == null ? "" : m.group( 2 ).toLowerCase( Locale.ROOT );
            count++;
        }
        if ( count < 3 ) {
            return null;
        }
        double h = switch ( units[ 0 ] ) {
            case "rad" -> Math.toDegrees( raw[ 0 ] );
            case "grad" -> raw[ 0 ] * 0.9;
            case "turn" -> raw[ 0 ] * 360.0;
            default -> raw[ 0 ];
        };
        h = ( ( h % 360.0 ) + 360.0 ) % 360.0;
        double s = clamp01( "%".equals( units[ 1 ] ) ? raw[ 1 ] / 100.0 : raw[ 1 ] );
        double l = clamp01( "%".equals( units[ 2 ] ) ? raw[ 2 ] / 100.0 : raw[ 2 ] );
        double a = count == 4 ? clamp01( "%".equals( units[ 3 ] ) ? raw[ 3 ] / 100.0 : raw[ 3 ] ) : 1.0;
        return new double[]{ h, s, l, a };
    }

    private static double[] hslToRgb( double hDeg, double s, double l ) {
        double c = ( 1.0 - Math.abs( 2.0 * l - 1.0 ) ) * s;
        double x = c * ( 1.0 - Math.abs( ( ( hDeg / 60.0 ) % 2.0 ) - 1.0 ) );
        double m = l - c / 2.0;
        double r1, g1, b1;
        if ( hDeg < 60 ) {
            r1 = c; g1 = x; b1 = 0;
        }
        else if ( hDeg < 120 ) {
            r1 = x; g1 = c; b1 = 0;
        }
        else if ( hDeg < 180 ) {
            r1 = 0; g1 = c; b1 = x;
        }
        else if ( hDeg < 240 ) {
            r1 = 0; g1 = x; b1 = c;
        }
        else if ( hDeg < 300 ) {
            r1 = x; g1 = 0; b1 = c;
        }
        else {
            r1 = c; g1 = 0; b1 = x;
        }
        return new double[]{ clamp01( r1 + m ), clamp01( g1 + m ), clamp01( b1 + m ) };
    }

    private static String blendHex( double r, double g, double b, double alpha, Color baseBg ) {
        double a = clamp01( alpha );
        double br = r * a + baseBg.getRed() * ( 1.0 - a );
        double bg = g * a + baseBg.getGreen() * ( 1.0 - a );
        double bb = b * a + baseBg.getBlue() * ( 1.0 - a );
        return String.format( Locale.ROOT, "#%02X%02X%02X", clampByte( br * 255.0 ), clampByte( bg * 255.0 ), clampByte( bb * 255.0 ) );
    }

    private static double clamp01( double v ) {
        return Math.max( 0.0, Math.min( 1.0, v ) );
    }

    private static int clampByte( double v ) {
        return (int) Math.max( 0, Math.min( 255, Math.round( v ) ) );
    }

    private static int clampInt( int value, int min, int max ) {
        return Math.max( min, Math.min( max, value ) );
    }

    private static String lower( String s ) {
        return s == null ? "" : s.trim().toLowerCase( Locale.ROOT );
    }

    // =========================================================================
    // Single-pass safe HTML entity decoder
    // =========================================================================

    private static String decodeEntities( String s ) {
        if ( s == null || s.indexOf( '&' ) < 0 ) {
            return s == null ? "" : s;
        }
        StringBuilder sb = new StringBuilder( s.length() );
        int i = 0;
        int n = s.length();
        while ( i < n ) {
            char c = s.charAt( i );
            if ( c == '&' ) {
                int semi = s.indexOf( ';', i + 1 );
                if ( semi > i + 1 && semi - i <= 12 ) {
                    String name = s.substring( i + 1, semi );
                    String decoded = decodeEntity( name );
                    if ( decoded != null ) {
                        sb.append( decoded );
                        i = semi + 1;
                        continue;
                    }
                }
            }
            sb.append( c );
            i++;
        }
        return sb.toString();
    }

    private static String decodeEntity( String name ) {
        if ( name.isEmpty() ) {
            return null;
        }
        if ( name.charAt( 0 ) == '#' ) {
            if ( name.length() < 2 ) {
                return null;
            }
            try {
                boolean hex = name.charAt( 1 ) == 'x' || name.charAt( 1 ) == 'X';
                String digits = hex ? name.substring( 2 ) : name.substring( 1 );
                if ( digits.isEmpty() ) {
                    return null;
                }
                int cp = Integer.parseInt( digits, hex ? 16 : 10 );
                if ( cp < 0 || !Character.isValidCodePoint( cp ) ) {
                    return null;
                }
                return new String( Character.toChars( cp ) );
            }
            catch ( IllegalArgumentException ex ) {
                return null;
            }
        }
        return switch ( name.toLowerCase( Locale.ROOT ) ) {
            case "amp" -> "&";
            case "lt" -> "<";
            case "gt" -> ">";
            case "quot" -> "\"";
            case "apos" -> "'";
            case "nbsp" -> "\u00A0";
            case "ensp" -> "\u2002";
            case "emsp" -> "\u2003";
            case "thinsp" -> "\u2009";
            case "ndash" -> "\u2013";
            case "mdash" -> "\u2014";
            case "hellip" -> "\u2026";
            case "copy" -> "\u00A9";
            case "reg" -> "\u00AE";
            case "trade" -> "\u2122";
            case "bull" -> "\u2022";
            case "middot" -> "\u00B7";
            case "lsquo" -> "\u2018";
            case "rsquo" -> "\u2019";
            case "ldquo" -> "\u201C";
            case "rdquo" -> "\u201D";
            case "laquo" -> "\u00AB";
            case "raquo" -> "\u00BB";
            case "times" -> "\u00D7";
            case "divide" -> "\u00F7";
            case "plusmn" -> "\u00B1";
            case "deg" -> "\u00B0";
            case "euro" -> "\u20AC";
            case "pound" -> "\u00A3";
            case "yen" -> "\u00A5";
            case "cent" -> "\u00A2";
            case "sect" -> "\u00A7";
            case "para" -> "\u00B6";
            case "larr" -> "\u2190";
            case "uarr" -> "\u2191";
            case "rarr" -> "\u2192";
            case "darr" -> "\u2193";
            case "frac14" -> "\u00BC";
            case "frac12" -> "\u00BD";
            case "frac34" -> "\u00BE";
            default -> null;
        };
    }
}
