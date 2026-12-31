package github.com.mekkiseghier.TypeAndCommand.input;

import github.com.mekkiseghier.TypeAndCommand.licensing.LicenseManager;
import github.com.mekkiseghier.TypeAndCommand.util.AudioFX;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import javafx.application.Platform;
import javafx.scene.input.KeyCode;
import javafx.scene.paint.Color;
import javafx.scene.shape.FillRule;
import javafx.scene.shape.SVGPath;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.awt.Robot;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static github.com.mekkiseghier.TypeAndCommand.input.KeySender.*;

/**
 * Instance-owned keyboard key map and toolbar key definitions.
 */
public final class KeyMap {
    private static final int FONT_ICON_SIZE = 12;

    public static final Map<KeyCode, ScanCodeEntry> FX_TO_WIN = Collections.unmodifiableMap( buildFxToWinMap() );
    private static final Map<ScanCodeEntry, String> CODE_TO_TEXT = Collections.unmodifiableMap( buildCodeToText() );

    private final KeySender keySender;
    private final Robot robot;
    private boolean compactLayout = false;
    private final Map<Key, ScanCodeEntry> activeModifierScan = new IdentityHashMap<>();
    private final EnumMap<KeyGroup, GroupStyle> activeGroupStyles = new EnumMap<>( KeyGroup.class );
    private Color activeCompactDeleteHint = Color.web( "#ff9e9e" );

    public final Key ESC = new Key( "Esc", SC_ESCAPE );
    public final Key F1 = new Key( "F1", SC_F1 );
    public final Key F2 = new Key( "F2", SC_F2 );
    public final Key F3 = new Key( "F3", SC_F3 );
    public final Key F4 = new Key( "F4", SC_F4 );
    public final Key F5 = new Key( "F5", SC_F5 );
    public final Key F6 = new Key( "F6", SC_F6 );
    public final Key F7 = new Key( "F7", SC_F7 );
    public final Key F8 = new Key( "F8", SC_F8 );
    public final Key F9 = new Key( "F9", SC_F9 );
    public final Key F10 = new Key( "F10", SC_F10 );
    public final Key F11 = new Key( "F11", SC_F11 );
    public final Key F12 = new Key( "F12", SC_F12 );
    public final Key BACKSTICK = new Key( "`", "~", SC_BACKTICK );
    public final Key NUMPAD_1 = new Key( "1", "End", SC_NUMPAD_1 );
    public final Key NUMPAD_2 = new Key( "2", "", SC_NUMPAD_2 );
    public final Key NUMPAD_3 = new Key( "3", "PgDn", SC_NUMPAD_3 );
    public final Key NUMPAD_4 = new Key( "4", "", SC_NUMPAD_4 );
    public final Key NUMPAD_5 = new Key( "5", "PrtSc", SC_NUMPAD_5 );
    public final Key NUMPAD_6 = new Key( "6", "", SC_NUMPAD_6 );
    public final Key NUMPAD_7 = new Key( "7", "Home", SC_NUMPAD_7 );
    public final Key NUMPAD_8 = new Key( "8", "", SC_NUMPAD_8 );
    public final Key NUMPAD_9 = new Key( "9", "PgUp", SC_NUMPAD_9 );
    public final Key NUMPAD_0 = new Key( "0", "Ins", SC_NUMPAD_0 );
    public final Key NUMLOCK = new Key( "Num", SC_NUM_LOCK );
    public final Key DIGIT1 = new Key( "1", "!", SC_1 );
    public final Key DIGIT2 = new Key( "2", "@", SC_2 );
    public final Key DIGIT3 = new Key( "3", "#", SC_3 );
    public final Key DIGIT4 = new Key( "4", "$", SC_4 );
    public final Key DIGIT5 = new Key( "5", "%", SC_5 );
    public final Key DIGIT6 = new Key( "6", "^", SC_6 );
    public final Key DIGIT7 = new Key( "7", "&", SC_7 );
    public final Key DIGIT8 = new Key( "8", "*", SC_8 );
    public final Key DIGIT9 = new Key( "9", "(", SC_9 );
    public final Key DIGIT0 = new Key( "0", ")", SC_0 );
    public final Key MINUS = new Key( "-", "_", SC_MINUS );
    public final Key EQUAL_L = new Key( "=", "+", SC_EQUALS );
    public final Key BACKSPACE = new Key( "", SC_BACKSPACE );
    public final Key ADD = new Key( "+", "", SC_NUMPAD_ADD );
    public final Key MULTIPLY = new Key( "*", "", SC_NUMPAD_MUL );
    public final Key DECIMAL = new Key( ".", "", SC_NUMPAD_DOT );
    public final Key DIVIDE = new Key( "/", "", SC_NUMPAD_DIV );
    public final Key SUBTRACT = new Key( "\u2212", "", SC_NUMPAD_SUB );
    public final Key NUMPAD_ENTER = new Key( "", SC_NUMPAD_ENTER );
    public final Key TAB = new Key( "Tab", SC_TAB );
    public final Key Q = new Key( "q", SC_Q );
    public final Key W = new Key( "w", SC_W );
    public final Key E = new Key( "e", SC_E );
    public final Key R = new Key( "r", SC_R );
    public final Key T_key = new Key( "t", SC_T );
    public final Key Y = new Key( "y", SC_Y );
    public final Key U = new Key( "u", SC_U );
    public final Key I = new Key( "i", SC_I );
    public final Key O = new Key( "o", SC_O );
    public final Key P = new Key( "p", SC_P );
    public final Key L_BRACKET = new Key( "[", "{", SC_LBRACKET );
    public final Key R_BRACKET = new Key( "]", "}", SC_RBRACKET );
    public final Key BACKSLASH = new Key( "\\", "|", SC_BACKSLASH );
    public final Key CAPSLOCK = new Key( "Caps", SC_CAPS_LOCK );
    public final Key A = new Key( "a", SC_A );
    public final Key S = new Key( "s", SC_S );
    public final Key D = new Key( "d", SC_D );
    public final Key F = new Key( "f", SC_F );
    public final Key G = new Key( "g", SC_G );
    public final Key H = new Key( "h", SC_H );
    public final Key J = new Key( "j", SC_J );
    public final Key K = new Key( "k", SC_K );
    public final Key L = new Key( "l", SC_L );
    public final Key SEMICOLON = new Key( ";", ":", SC_SEMICOLON );
    public final Key QUOTE = new Key( "'", "\"", SC_APOSTROPHE );
    public final Key WINDOWS = new Key( "", SC_LWIN );
    public final Key RWIN = new Key( "", SC_RWIN );
    public final Key SHIFT = new Key( "Shift", SC_LSHIFT );
    public final Key RSHIFT = new Key( "Shift", SC_RSHIFT );
    public final Key Z = new Key( "z", SC_Z );
    public final Key X = new Key( "x", SC_X );
    public final Key C = new Key( "c", SC_C );
    public final Key V = new Key( "v", SC_V );
    public final Key B = new Key( "b", SC_B );
    public final Key N = new Key( "n", SC_N );
    public final Key M = new Key( "m", SC_M );
    public final Key FR = new Key( "/", "|", SC_FR );
    public final Key SPACE = new Key( "Space", "" );
    public final Key COMMA = new Key( ",", "<", SC_COMMA );
    public final Key PERIOD = new Key( ".", ">", SC_PERIOD );
    public final Key SLASH = new Key( "/", "?", SC_SLASH );
    public final Key CTRL = new Key( "Ctrl", SC_LCTRL );
    public final Key RCTRL = new Key( "Ctrl", SC_RCTRL );
    public final Key ALT = new Key( "Alt", SC_LALT );
    public final Key RALT = new Key( "AltGr", SC_RALT );
    public final Key MENU = new Key( "", SC_APP );
    public final Key UP = new Key( "", SC_UP );
    public final Key LEFT = new Key( "", SC_LEFT );
    public final Key DOWN = new Key( "", SC_DOWN );
    public final Key RIGHT = new Key( "", SC_RIGHT );
    public final Key ENTER = new Key( "Enter", "" );
    public final Key DELETE = new Key( "Del", SC_DELETE );

    public final List<Key> letters = List.of(
            A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q, R, S, T_key, U, V, W, X, Y, Z,
            PERIOD, COMMA, SEMICOLON, BACKSLASH, L_BRACKET, R_BRACKET, QUOTE, BACKSTICK, SLASH, MINUS, EQUAL_L, FR
    );
    public final List<Key> modifiers = List.of( WINDOWS, RWIN, CAPSLOCK, CTRL, RCTRL, ALT, RALT, SHIFT, RSHIFT, NUMLOCK );
    public final List<Key> navigators = List.of( ESC, TAB, SPACE, ENTER, BACKSPACE, DELETE, MENU, UP, DOWN, LEFT, RIGHT );
    public final List<Key> deleters = List.of( NUMPAD_ENTER, BACKSPACE, DELETE );
    public final List<Key> numbers = List.of(
            NUMPAD_0, NUMPAD_1, NUMPAD_2, NUMPAD_3, NUMPAD_4, NUMPAD_5, NUMPAD_6, NUMPAD_7, NUMPAD_8, NUMPAD_9
    );
    public final List<Key> functions = List.of( F1, F2, F3, F4, F5, F6, F7, F8, F9, F10, F11, F12 );
    public final List<Key> digits = List.of(
            DIGIT1, DIGIT2, DIGIT3, DIGIT4, DIGIT5, DIGIT6, DIGIT7, DIGIT8, DIGIT9, DIGIT0, MINUS, EQUAL_L
    );
    public final List<Key> digitsAndNumbersAndLetters = Utils.mergeLists( digits, letters );
    public final List<Key> allKeys = List.of(
            ESC, F1, F2, F3, F4, F5, F6, F7, F8, F9, F10, F11, F12, BACKSTICK,
            NUMPAD_1, NUMPAD_2, NUMPAD_3, NUMPAD_4, NUMPAD_5, NUMPAD_6, NUMPAD_7, COMMA, NUMPAD_8, NUMPAD_9, NUMPAD_0,
            EQUAL_L, BACKSPACE, TAB, Q, W, E, R, T_key, Y, U, I, O, P, L_BRACKET, R_BRACKET, CAPSLOCK,
            A, S, D, F, G, H, J, K, L, SEMICOLON, QUOTE, SHIFT, RSHIFT, Z, X, C, V, B, N, M, PERIOD, SLASH,
            NUMPAD_ENTER, CTRL, RCTRL, WINDOWS, RWIN, ALT, RALT, MENU, SPACE, LEFT, RIGHT,
            DIGIT1, DIGIT2, DIGIT3, DIGIT4, DIGIT5, DIGIT6, DIGIT7, DIGIT8, DIGIT9, DIGIT0, MINUS, BACKSLASH,
            ADD, SUBTRACT, MULTIPLY, DIVIDE, DECIMAL, ENTER, DELETE, UP, DOWN, FR, NUMLOCK
    );

    public final Key pinButton = new Key( FontIcon.of( FontAwesomeSolid.THUMBTACK, FONT_ICON_SIZE ), true, "Pin or Unpin Active Window" );
    public final Key clipboardBtn = new Key(
            FontIcon.of( FontAwesomeSolid.PASTE, FONT_ICON_SIZE, Color.web( "#d8dce6" ) ), false,
            "Windows Clipboard History (Win + V)\nRequires Clipboard History enabled in Windows Settings"
    );
    public final FontIcon middleButtonModeButtonIconActivated = FontIcon.of( FontAwesomeSolid.EYE, FONT_ICON_SIZE );
    public final FontIcon middleButtonModeButtonIconPassive = FontIcon.of( FontAwesomeSolid.EYE_SLASH, FONT_ICON_SIZE );
    public final Key middleButtonModeButton = new Key( middleButtonModeButtonIconActivated, true, "Toggle Middle-Click Hide/Show" );
    public final Key pin = new Key( FontIcon.of( FontAwesomeSolid.THUMBTACK, FONT_ICON_SIZE ), true, "Pin or Unpin Active Window" );
    public final FontIcon minSymbol = FontIcon.of( FontAwesomeSolid.CARET_UP, 18, Color.web( "#d8dce6" ) );
    public final Key minimizeBtn = new Key( minSymbol, true, "Minimize or Expand Keyboard" );
    public final FontIcon maxSymbol = FontIcon.of( FontAwesomeSolid.CARET_DOWN, 18, Color.web( "#d8dce6" ) );
    public final Key exitBtn = new Key( FontIcon.of( FontAwesomeSolid.TIMES, FONT_ICON_SIZE, Color.web( "#f8fafc" ) ), false, "Exit Type & Command" );
    public final Key ssvBtn = new Key( FontIcon.of( FontAwesomeSolid.CAMERA, FONT_ICON_SIZE ), true, "Screenshot & Image Viewer" );
    public final Key notePadBtn = new Key( FontIcon.of( FontAwesomeSolid.STICKY_NOTE, FONT_ICON_SIZE ), true, "Notepad" );
    public final Key diagramBtn = new Key( FontIcon.of( FontAwesomeSolid.PROJECT_DIAGRAM, FONT_ICON_SIZE ), true, "Diagram Editor" );
    public final Key timeBtn = new Key( FontIcon.of( FontAwesomeSolid.BELL, FONT_ICON_SIZE ), true, "Timers, Alarms & Reminders" );
    public static final SVGPath infoMenuIcon = createEllipsisVerticalIcon();
    public final Key infoMenuBtn = new Key( "", false, Color.web( "#3f4656" ), true, 12 );
    public final Key settingsBtn = new Key( FontIcon.of( FontAwesomeSolid.WRENCH, FONT_ICON_SIZE ), true, "Settings" );
    public final Key emojiBtn = new Key( FontIcon.of( FontAwesomeSolid.SMILE, FONT_ICON_SIZE ), false, "Windows Emoji Picker (Win + .)" );
    public final Key layoutModeBtn = new Key( FontIcon.of( FontAwesomeSolid.COMPRESS, FONT_ICON_SIZE ), true, "Toggle Compact / Normal Key Layout" );
    public final Key helpBtn = new Key( FontIcon.of( FontAwesomeSolid.QUESTION_CIRCLE, FONT_ICON_SIZE ), true, "Help Documentation" );
    public final Key aboutBtn = new Key( FontIcon.of( FontAwesomeSolid.INFO_CIRCLE, FONT_ICON_SIZE ), true, "About Type & Command" );
    public final Key licensesBtn = new Key( FontIcon.of( FontAwesomeSolid.FILE_ALT, FONT_ICON_SIZE ), true, "Open-Source Licenses" );
    public final List<Key> toolButtons = List.of(
            pinButton, clipboardBtn, middleButtonModeButton, pin,
            minimizeBtn, exitBtn, ssvBtn, notePadBtn, diagramBtn, timeBtn,
            infoMenuBtn, settingsBtn, emojiBtn, layoutModeBtn, helpBtn, aboutBtn, licensesBtn
    );

    private static SVGPath createSvgIcon( String pathData, FillRule fillRule ) {
        SVGPath svg = new SVGPath();
        svg.setContent( pathData );
        svg.setFillRule( fillRule );
        return svg;
    }

    private static SVGPath createBackspaceIcon() {
        return createSvgIcon(
                "M5.7 0.7 L16.7 0.7 A1.2 1.2 0 0 1 17.9 1.9 L17.9 10.1 A1.2 1.2 0 0 1 16.7 11.3 L5.7 11.3 L0.5 6.0 Z "
                + "M8.8 4.1 L9.9 3.0 L11.8 4.9 L13.7 3.0 L14.8 4.1 L12.9 6.0 L14.8 7.9 L13.7 9.0 L11.8 7.1 L9.9 9.0 L8.8 7.9 L10.7 6.0 Z",
                FillRule.EVEN_ODD
        );
    }

    private static SVGPath createContextMenuIcon() {
        return createSvgIcon(
                "M0 0 H12 V12 H0 Z M1.4 1.4 V10.6 H10.6 V1.4 Z "
                + "M2.8 3.2 H9.2 V4.5 H2.8 Z M2.8 5.4 H9.2 V6.7 H2.8 Z M2.8 7.6 H9.2 V8.9 H2.8 Z",
                FillRule.EVEN_ODD
        );
    }

    private static SVGPath createReturnArrowIcon() {
        return createSvgIcon(
                "M12.0 0.5 L13.5 0.5 L13.5 6.5 L4.1 6.5 L6.6 9.0 L5.5 10.1 L1.1 5.7 L5.5 1.3 L6.6 2.4 L4.1 4.9 L12.0 4.9 Z",
                FillRule.NON_ZERO
        );
    }

    private static SVGPath createWindowsLogoIcon() {
        return createSvgIcon(
                "M0 2.10 L5.75 1.24 L5.75 6.45 L0 6.45 Z "
                + "M6.85 1.07 L14.0 0.00 L14.0 6.45 L6.85 6.45 Z "
                + "M0 7.55 L5.75 7.55 L5.75 12.76 L0 11.90 Z "
                + "M6.85 7.55 L14.0 7.55 L14.0 14.00 L6.85 12.93 Z",
                FillRule.NON_ZERO
        );
    }

    private static SVGPath createEllipsisVerticalIcon() {
        return createSvgIcon(
                "M1.5 0 a1.5 1.5 0 1 0 0 3 a1.5 1.5 0 1 0 0 -3 Z "
                + "M1.5 4.8 a1.5 1.5 0 1 0 0 3 a1.5 1.5 0 1 0 0 -3 Z "
                + "M1.5 9.6 a1.5 1.5 0 1 0 0 3 a1.5 1.5 0 1 0 0 -3 Z",
                FillRule.NON_ZERO
        );
    }

    public KeyMap( KeySender keySender, AudioFX audioFX, Robot robot ) {
        this.keySender = Objects.requireNonNull( keySender, "keySender" );
        this.robot = robot;
        if ( audioFX != null ) {
            allKeys.forEach( k -> k.setAudioFX( audioFX ) );
            toolButtons.forEach( k -> k.setAudioFX( audioFX ) );
        }
        if ( pinButton.primaryLabel.getGraphic() != null ) {
            pinButton.primaryLabel.getGraphic().setRotate( 115 );
        }
        if ( pin.primaryLabel.getGraphic() != null ) {
            pin.primaryLabel.getGraphic().setRotate( 115 );
        }
        infoMenuBtn.setPrimaryGraphic( infoMenuIcon ).tt( "Emoji Picker, Help, About & Licenses" );
        BACKSPACE.setPrimaryGraphic( createBackspaceIcon() ).tt( "Backspace" );
        DELETE.tt( "Delete" );
        NUMPAD_ENTER.setPrimaryGraphic( createReturnArrowIcon() ).tt( "Numpad Enter" );
        WINDOWS.setPrimaryGraphic( createWindowsLogoIcon() ).tt( "Left Windows Key" );
        RWIN.setPrimaryGraphic( createWindowsLogoIcon() ).tt( "Right Windows Key" );
        MENU.setPrimaryGraphic( createContextMenuIcon() ).tt( "Menu (Context Menu)" );
        RSHIFT.tt( "Right Shift" );
        RCTRL.tt( "Right Ctrl" );
        RALT.tt( "Right Alt / AltGr" );
        UP.setPrimaryGraphic( FontIcon.of( FontAwesomeSolid.CARET_UP, 18 ) );
        DOWN.setPrimaryGraphic( FontIcon.of( FontAwesomeSolid.CARET_DOWN, 18 ) );
        LEFT.setPrimaryGraphic( FontIcon.of( FontAwesomeSolid.CARET_LEFT, 18 ) );
        RIGHT.setPrimaryGraphic( FontIcon.of( FontAwesomeSolid.CARET_RIGHT, 18 ) );
        syncModeMetadata();
        NUMPAD_8.setSecondaryGraphic( FontIcon.of( FontAwesomeSolid.CARET_UP, 9 ), true );
        NUMPAD_2.setSecondaryGraphic( FontIcon.of( FontAwesomeSolid.CARET_DOWN, 9 ), true );
        NUMPAD_4.setSecondaryGraphic( FontIcon.of( FontAwesomeSolid.CARET_LEFT, 9 ), true );
        NUMPAD_6.setSecondaryGraphic( FontIcon.of( FontAwesomeSolid.CARET_RIGHT, 9 ), true );
    }

    public boolean isCompactLayout() {
        return compactLayout;
    }

    public void setCompactLayout( boolean compact ) {
        this.compactLayout = compact;
        activeModifierScan.clear();
        syncModeMetadata();
    }

    private void syncModeMetadata() {
        if ( compactLayout ) {
            SHIFT.setSecondaryText( "R" );
            SHIFT.tt( "Shift (Right-click: Right Shift)" );
            CTRL.setSecondaryText( "R" );
            CTRL.tt( "Ctrl (Right-click: Right Ctrl)" );
            ALT.setSecondaryText( "R" );
            ALT.tt( "Alt (Right-click: Right Alt / AltGr)" );
            WINDOWS.setSecondaryText( "R" );
            WINDOWS.tt( "Windows Key (Right-click: Right Windows)" );
            SPACE.setSecondaryText( "Backspace" );
            SPACE.tt( "Space (Right-click: Backspace)" );
            ENTER.setSecondaryText( "Delete" );
            ENTER.tt( "Enter (Right-click: Delete)" );
            LEFT.setSecondaryGraphic( FontIcon.of( FontAwesomeSolid.UNDO, 7 ) );
            LEFT.tt( "Left Arrow (Right-click: Undo / Ctrl+Z)" );
            RIGHT.setSecondaryGraphic( FontIcon.of( FontAwesomeSolid.REDO, 7 ) );
            RIGHT.tt( "Right Arrow (Right-click: Redo / Ctrl+Y)" );
            UP.setSecondaryGraphic( FontIcon.of( FontAwesomeSolid.REDO, 7 ) );
            UP.tt( "Up Arrow (Right-click: Redo / Ctrl+Shift+Z)" );
            DOWN.setSecondaryGraphic( FontIcon.of( FontAwesomeSolid.UNDO, 7 ) );
            DOWN.tt( "Down Arrow (Right-click: Undo / Ctrl+Z)" );
        }
        else {
            SHIFT.setSecondaryText( "" );
            SHIFT.tt( "Left Shift" );
            CTRL.setSecondaryText( "" );
            CTRL.tt( "Left Ctrl" );
            ALT.setSecondaryText( "" );
            ALT.tt( "Left Alt" );
            WINDOWS.setSecondaryText( "" );
            WINDOWS.tt( "Left Windows Key" );
            SPACE.setSecondaryText( "" );
            SPACE.tt( "Space" );
            ENTER.setSecondaryText( "" );
            ENTER.tt( "Enter" );
            LEFT.setSecondaryGraphic( null );
            LEFT.tt( "Left Arrow" );
            RIGHT.setSecondaryGraphic( null );
            RIGHT.tt( "Right Arrow" );
            UP.setSecondaryGraphic( null );
            UP.tt( "Up Arrow" );
            DOWN.setSecondaryGraphic( null );
            DOWN.tt( "Down Arrow" );
        }
    }

    public void setAllButtonsColor( Color color ) {
        if ( color == null ) {
            return;
        }
        boolean lightBtn = Utils.contrastInk( color ).getRed() < 0.5;
        Color zoneShade = lightBtn
                          ? ( color.getSaturation() < 0.06
                              ? color.interpolate( Color.web( "#dfe6f0" ), 0.78 )
                              : color.deriveColor( 0, 1.08, 0.92, 1.0 ) )
                          : color.deriveColor( 0, 1.0, 0.86, 1.0 );
        Color lockOnColor = lightBtn ? Color.web( "#f59e0b" ) : Color.web( "#e5c07b" );
        Color modOnColor = lightBtn ? Color.web( "#3b82f6" ) : Color.web( "#60a5fa" );
        for ( Key k : allKeys ) {
            boolean isTypingZone = digitsAndNumbersAndLetters.contains( k ) || numbers.contains( k ) || k == DECIMAL || k == SPACE;
            Color keyBg = isTypingZone ? color : zoneShade;
            boolean darker = Utils.contrastInk( keyBg ).getRed() >= 0.5;
            k.setBackgroundColor( keyBg, darker, k.radius ).applyAutoContrast( keyBg );
        }
        List.of( SHIFT, RSHIFT, CTRL, RCTRL, ALT, RALT, WINDOWS, RWIN ).forEach( kk -> kk.bgcs( modOnColor ) );
        List.of( CAPSLOCK, NUMLOCK ).forEach( kk -> kk.bgcs( lockOnColor ) );
        applyToolButtonsTheme( color, modOnColor );
        snapshotActiveGroupStylesFromKeys();
    }

    public void applyDefaultZoneColors() {
        Color typingColor = Color.web( "#5c6579" );
        Color utilityColor = Color.web( "#485063" );
        for ( Key k : allKeys ) {
            boolean isTypingZone = digitsAndNumbersAndLetters.contains( k ) || numbers.contains( k ) || k == DECIMAL || k == SPACE;
            Color keyBg = isTypingZone ? typingColor : utilityColor;
            k.setBackgroundColor( keyBg, true, k.radius ).applyAutoContrast( keyBg );
        }
        applyToolButtonsTheme( utilityColor, Color.web( "#38bdf8" ) );
        snapshotActiveGroupStylesFromKeys();
    }

    public void applyToolButtonsTheme( Color baseBg, Color accentOn ) {
        Color raw = baseBg != null ? baseBg : Color.web( "#343c4d" );
        boolean lightBase = Utils.contrastInk( raw ).getRed() < 0.5;
        Color toolBg = raw;
        if ( !lightBase && toolBg.getBrightness() < 0.24 ) {
            double blend = Math.min( 0.65, ( 0.28 - toolBg.getBrightness() ) * 1.8 );
            toolBg = toolBg.interpolate( Color.web( "#4a5568" ), Math.max( 0.25, blend ) );
        }
        else if ( lightBase && toolBg.getBrightness() > 0.96 ) {
            toolBg = toolBg.deriveColor( 0, 1.0, 0.94, 1.0 );
        }
        Color onCol = accentOn != null ? accentOn : Color.web( "#38bdf8" );
        if ( onCol.getBrightness() < 0.55 ) {
            onCol = onCol.deriveColor( 0, Math.min( 1.0, onCol.getSaturation() + 0.15 ), 1.45, 1.0 );
        }
        boolean toolDarker = Utils.contrastInk( toolBg ).getRed() >= 0.5;
        for ( Key k : toolButtons ) {
            if ( k == exitBtn || k == pin ) {
                continue;
            }
            if ( k.switch_Key ) {
                k.bgcs( k == middleButtonModeButton ? Color.web( "#38bdf8" ) : onCol );
            }
            k.setBackgroundColor( toolBg, toolDarker, k.radius ).applyAutoContrast( toolBg );
        }
    }

    private enum RainbowTarget {
        BACKGROUND,
        TEXT
    }

    public enum KeyGroup {
        ALPHA( "Letters & Symbols" ),
        DIGIT( "Digits (1-0)" ),
        FUNCTION( "Functions (F1-F12)" ),
        MODIFIER( "Modifiers" ),
        ARROW( "Arrows" ),
        NAVIGATION( "Navigators" ),
        DELETE( "Deletes" ),
        NUMPAD_DIGIT( "Numpad Digits" ),
        OPERATOR( "Operators" );

        private final String displayName;

        KeyGroup( String displayName ) {
            this.displayName = displayName;
        }

        public String displayName() {
            return displayName;
        }
    }

    public record GroupStyle( String bgHex, String primaryHex, String secondaryHex, String tertiaryHex ) {
    }

    private enum KeyZone {
        ALPHA,
        DIGIT,
        FUNCTION,
        MODIFIER,
        NAVIGATION,
        DELETE,
        NUMPAD_DIGIT,
        NUMPAD_OP
    }

    private record RainbowPaletteSpec(
            String id,
            RainbowTarget target,
            boolean darkTheme,
            String baseBgHex,
            String modOnHex,
            String lockOnHex,
            String alphaHex,
            String digitHex,
            String functionHex,
            String modifierHex,
            String navigationHex,
            String arrowHex,
            String deleteHex,
            String numpadDigitHex,
            String numpadOpHex
    ) {
        RainbowPaletteSpec(
                String id,
                RainbowTarget target,
                boolean darkTheme,
                String baseBgHex,
                String modOnHex,
                String lockOnHex,
                String alphaHex,
                String digitHex,
                String functionHex,
                String modifierHex,
                String navigationHex,
                String deleteHex,
                String numpadDigitHex,
                String numpadOpHex
        ) {
            this( id, target, darkTheme, baseBgHex, modOnHex, lockOnHex,
                    alphaHex, digitHex, functionHex, modifierHex, navigationHex, navigationHex,
                    deleteHex, numpadDigitHex, numpadOpHex );
        }

        String[] swatchColors() {
            return new String[]{
                    functionHex, digitHex, modifierHex, deleteHex,
                    navigationHex, arrowHex, numpadDigitHex, numpadOpHex
            };
        }

        Color colorFor( KeyZone zone ) {
            return Color.web( switch ( zone ) {
                case ALPHA -> alphaHex;
                case DIGIT -> digitHex;
                case FUNCTION -> functionHex;
                case MODIFIER -> modifierHex;
                case NAVIGATION -> navigationHex;
                case DELETE -> deleteHex;
                case NUMPAD_DIGIT -> numpadDigitHex;
                case NUMPAD_OP -> numpadOpHex;
            } );
        }

        Color colorForGroup( KeyGroup group ) {
            return Color.web( switch ( group ) {
                case ALPHA -> alphaHex;
                case DIGIT -> digitHex;
                case FUNCTION -> functionHex;
                case MODIFIER -> modifierHex;
                case ARROW -> arrowHex;
                case NAVIGATION -> navigationHex;
                case DELETE -> deleteHex;
                case NUMPAD_DIGIT -> numpadDigitHex;
                case OPERATOR -> numpadOpHex;
            } );
        }
    }

    private static final Map<String, RainbowPaletteSpec> RAINBOW_PALETTES = Map.ofEntries(
            // ==================== DARK BG (20) ====================
            Map.entry( "db-obsidian-jewel", new RainbowPaletteSpec(
                    "db-obsidian-jewel", RainbowTarget.BACKGROUND, true, "#272e3d", "#38bdf8", "#eab308",
                    "#272e3d", "#8c5c12", "#1e4b8c", "#52328c", "#145e4b", "#9f1239", "#2a4375", "#7a2654"
            ) ),
            Map.entry( "db-midnight-slate", new RainbowPaletteSpec(
                    "db-midnight-slate", RainbowTarget.BACKGROUND, true, "#3a4457", "#60a5fa", "#facc15",
                    "#3a4457", "#735a1d", "#264e86", "#55388a", "#1f614e", "#9e1c2b", "#2d4c7a", "#7d2d57"
            ) ),
            Map.entry( "db-nord-zones", new RainbowPaletteSpec(
                    "db-nord-zones", RainbowTarget.BACKGROUND, true, "#434c5e", "#88c0d0", "#ebcb8b",
                    "#434c5e", "#7c6838", "#35537a", "#5f497a", "#3a6353", "#9b2c38", "#3b4e78", "#7a3f5c"
            ) ),
            Map.entry( "db-mocha-zones", new RainbowPaletteSpec(
                    "db-mocha-zones", RainbowTarget.BACKGROUND, true, "#3e4259", "#89b4fa", "#f9e2af",
                    "#3e4259", "#7c602c", "#2d528a", "#5e3e82", "#27614c", "#a31e36", "#31497a", "#7f4055"
            ) ),
            Map.entry( "db-tokyo-night", new RainbowPaletteSpec(
                    "db-tokyo-night", RainbowTarget.BACKGROUND, true, "#353b54", "#7aa2f7", "#e0af68",
                    "#353b54", "#785c27", "#234e8c", "#583a8c", "#1e6150", "#a61c3d", "#2c4682", "#7d3166"
            ) ),
            Map.entry( "db-gruvbox-zones", new RainbowPaletteSpec(
                    "db-gruvbox-zones", RainbowTarget.BACKGROUND, true, "#504945", "#83a598", "#fabd2f",
                    "#504945", "#7d5e1f", "#2e5e63", "#6d4061", "#4b612f", "#9e251e", "#385273", "#85442b"
            ) ),
            Map.entry( "db-synthwave-zones", new RainbowPaletteSpec(
                    "db-synthwave-zones", RainbowTarget.BACKGROUND, true, "#362857", "#22d3ee", "#f472b6",
                    "#362857", "#7d4c1d", "#17637a", "#78287c", "#1c615b", "#ab1941", "#2f3d8a", "#8e285c"
            ) ),
            Map.entry( "db-dracula-zones", new RainbowPaletteSpec(
                    "db-dracula-zones", RainbowTarget.BACKGROUND, true, "#44475a", "#bd93f9", "#ffb86c",
                    "#44475a", "#7c5829", "#2c5482", "#613e8a", "#266147", "#a31d2f", "#344680", "#7d3862"
            ) ),
            Map.entry( "db-forest-pine", new RainbowPaletteSpec(
                    "db-forest-pine", RainbowTarget.BACKGROUND, true, "#324a3f", "#5eead4", "#fbbf24",
                    "#324a3f", "#735a24", "#285773", "#5b4275", "#276348", "#962424", "#2c4e73", "#7a3f3a"
            ) ),
            Map.entry( "db-frosted-dark", new RainbowPaletteSpec(
                    "db-frosted-dark", RainbowTarget.BACKGROUND, true, "#3b4252", "#60a5fa", "#fbbf24",
                    "#3b4252", "#755c24", "#294f7d", "#583d82", "#225c4c", "#9e2030", "#304a78", "#783556"
            ) ),
            Map.entry( "db-emerald-slate", new RainbowPaletteSpec(
                    "db-emerald-slate", RainbowTarget.BACKGROUND, true, "#253336", "#34d399", "#fbbf24",
                    "#253336", "#7a531a", "#1e4b7a", "#5c3382", "#176347", "#991b2c", "#2a4478", "#7a2c4f"
            ) ),
            Map.entry( "db-espresso-mocha", new RainbowPaletteSpec(
                    "db-espresso-mocha", RainbowTarget.BACKGROUND, true, "#3b2f2a", "#f59e0b", "#60a5fa",
                    "#3b2f2a", "#7c521c", "#284c73", "#643a68", "#2d5c40", "#9c2222", "#3a4b73", "#803b2a"
            ) ),
            Map.entry( "db-plum-velvet", new RainbowPaletteSpec(
                    "db-plum-velvet", RainbowTarget.BACKGROUND, true, "#33223b", "#f472b6", "#fbbf24",
                    "#33223b", "#7d4f1d", "#244782", "#6d2f8a", "#1f5e53", "#a11a3b", "#2e417d", "#872a61"
            ) ),
            Map.entry( "db-steel-cobalt", new RainbowPaletteSpec(
                    "db-steel-cobalt", RainbowTarget.BACKGROUND, true, "#2a3545", "#38bdf8", "#eab308",
                    "#2a3545", "#735818", "#1f4f8f", "#4e398a", "#1e5c4e", "#9b1f2e", "#2b4275", "#752c52"
            ) ),
            Map.entry( "db-arctic-night", new RainbowPaletteSpec(
                    "db-arctic-night", RainbowTarget.BACKGROUND, true, "#1f2e3d", "#7dd3fc", "#fcd34d",
                    "#1f2e3d", "#705318", "#1b4e7a", "#4d3680", "#175e56", "#9c2135", "#294078", "#6f2e61"
            ) ),
            Map.entry( "db-crimson-noir", new RainbowPaletteSpec(
                    "db-crimson-noir", RainbowTarget.BACKGROUND, true, "#2e2428", "#fb7185", "#fbbf24",
                    "#2e2428", "#754f1a", "#26467a", "#5c3378", "#1f5a4a", "#a3162b", "#314675", "#822749"
            ) ),
            Map.entry( "db-amber-carbon", new RainbowPaletteSpec(
                    "db-amber-carbon", RainbowTarget.BACKGROUND, true, "#2d2c28", "#fbbf24", "#38bdf8",
                    "#2d2c28", "#7a5812", "#1e4b7a", "#56387d", "#245c42", "#9e1f24", "#304875", "#823c20"
            ) ),
            Map.entry( "db-abyssal-teal", new RainbowPaletteSpec(
                    "db-abyssal-teal", RainbowTarget.BACKGROUND, true, "#1a2f33", "#2dd4bf", "#facc15",
                    "#1a2f33", "#705116", "#1c4a82", "#513280", "#145e47", "#991d32", "#284078", "#732856"
            ) ),
            Map.entry( "db-violet-dusk", new RainbowPaletteSpec(
                    "db-violet-dusk", RainbowTarget.BACKGROUND, true, "#2b2540", "#c084fc", "#facc15",
                    "#2b2540", "#735118", "#204885", "#65308c", "#1b5e50", "#a11c3d", "#2c4180", "#822b66"
            ) ),
            Map.entry( "db-slate-contrast", new RainbowPaletteSpec(
                    "db-slate-contrast", RainbowTarget.BACKGROUND, true, "#21262e", "#60a5fa", "#fbbf24",
                    "#21262e", "#6e5015", "#1c4a8c", "#4d2f87", "#145942", "#a31426", "#253e78", "#7a234f"
            ) ),

            // ==================== DARK TEXT (20) ====================
            Map.entry( "dt-midnight-neon", new RainbowPaletteSpec(
                    "dt-midnight-neon", RainbowTarget.TEXT, true, "#252b38", "#38bdf8", "#facc15",
                    "#f1f5f9", "#facc15", "#38bdf8", "#c084fc", "#34d399", "#ff6b6b", "#60a5fa", "#f472b6"
            ) ),
            Map.entry( "dt-dracula-text", new RainbowPaletteSpec(
                    "dt-dracula-text", RainbowTarget.TEXT, true, "#343746", "#bd93f9", "#ffb86c",
                    "#f8f8f2", "#ffb86c", "#8be9fd", "#bd93f9", "#50fa7b", "#ff6e6e", "#a5b4fc", "#ff79c6"
            ) ),
            Map.entry( "dt-tokyo-text", new RainbowPaletteSpec(
                    "dt-tokyo-text", RainbowTarget.TEXT, true, "#2f354d", "#7aa2f7", "#e0af68",
                    "#dce3f5", "#f0c674", "#7aa2f7", "#bb9af7", "#73daca", "#ff7588", "#93c5fd", "#f7768e"
            ) ),
            Map.entry( "dt-nord-text", new RainbowPaletteSpec(
                    "dt-nord-text", RainbowTarget.TEXT, true, "#434c5e", "#88c0d0", "#ebcb8b",
                    "#eceff4", "#ebcb8b", "#88c0d0", "#c9a8d8", "#a3be8c", "#ff828c", "#9ab5e6", "#e29cb8"
            ) ),
            Map.entry( "dt-mocha-text", new RainbowPaletteSpec(
                    "dt-mocha-text", RainbowTarget.TEXT, true, "#36384e", "#89b4fa", "#f9e2af",
                    "#eef1fa", "#f9e2af", "#89b4fa", "#cba6f7", "#a6e3a1", "#ff7a90", "#a5c4f5", "#f5a6d6"
            ) ),
            Map.entry( "dt-gruvbox-text", new RainbowPaletteSpec(
                    "dt-gruvbox-text", RainbowTarget.TEXT, true, "#47423e", "#83a598", "#fabd2f",
                    "#f5ebcf", "#fabd2f", "#8ec07c", "#d3869b", "#b8bb26", "#ff7066", "#8ab8d0", "#fe9b5a"
            ) ),
            Map.entry( "dt-aurora-text", new RainbowPaletteSpec(
                    "dt-aurora-text", RainbowTarget.TEXT, true, "#223442", "#2dd4bf", "#a78bfa",
                    "#e6f4f8", "#fcd34d", "#7dd3fc", "#c4b5fd", "#6ee7b7", "#ff7a7a", "#93c5fd", "#f9a8d4"
            ) ),
            Map.entry( "dt-synthwave-text", new RainbowPaletteSpec(
                    "dt-synthwave-text", RainbowTarget.TEXT, true, "#2f1f4a", "#22d3ee", "#f472b6",
                    "#f5efff", "#fcd34d", "#67e8f9", "#f472b6", "#5eead4", "#ff647f", "#a5b4fc", "#fdba74"
            ) ),
            Map.entry( "dt-oled-rgb", new RainbowPaletteSpec(
                    "dt-oled-rgb", RainbowTarget.TEXT, true, "#1e2430", "#38bdf8", "#facc15",
                    "#ffffff", "#fde047", "#38bdf8", "#c084fc", "#4ade80", "#ff6666", "#818cf8", "#f472b6"
            ) ),
            Map.entry( "dt-frosted-dark-text", new RainbowPaletteSpec(
                    "dt-frosted-dark-text", RainbowTarget.TEXT, true, "#384152", "#60a5fa", "#fbbf24",
                    "#f1f5f9", "#fde68a", "#93c5fd", "#d8b4fe", "#86efac", "#ff7676", "#a5b4fc", "#f9a8d4"
            ) ),
            Map.entry( "dt-emerald-text", new RainbowPaletteSpec(
                    "dt-emerald-text", RainbowTarget.TEXT, true, "#213032", "#34d399", "#fbbf24",
                    "#ecfdf5", "#fcd34d", "#7dd3fc", "#c4b5fd", "#6ee7b7", "#ff7582", "#93c5fd", "#f9a8d4"
            ) ),
            Map.entry( "dt-espresso-text", new RainbowPaletteSpec(
                    "dt-espresso-text", RainbowTarget.TEXT, true, "#362b26", "#f59e0b", "#60a5fa",
                    "#faf3e8", "#fcd34d", "#93c5fd", "#e0b0ff", "#86efac", "#ff7d7d", "#a5c8f0", "#fdba74"
            ) ),
            Map.entry( "dt-plum-text", new RainbowPaletteSpec(
                    "dt-plum-text", RainbowTarget.TEXT, true, "#302138", "#f472b6", "#fbbf24",
                    "#faf5ff", "#fde047", "#7dd3fc", "#e879f9", "#6ee7b7", "#ff6f85", "#a5b4fc", "#fda4af"
            ) ),
            Map.entry( "dt-steel-text", new RainbowPaletteSpec(
                    "dt-steel-text", RainbowTarget.TEXT, true, "#283242", "#38bdf8", "#eab308",
                    "#f1f5f9", "#fde68a", "#7dd3fc", "#c4b5fd", "#6ee7b7", "#ff737f", "#a5b4fc", "#f9a8d4"
            ) ),
            Map.entry( "dt-arctic-text", new RainbowPaletteSpec(
                    "dt-arctic-text", RainbowTarget.TEXT, true, "#1c2a38", "#7dd3fc", "#fcd34d",
                    "#f0f9ff", "#fde047", "#67e8f9", "#d8b4fe", "#6ee7b7", "#ff7885", "#93c5fd", "#f9a8d4"
            ) ),
            Map.entry( "dt-crimson-text", new RainbowPaletteSpec(
                    "dt-crimson-text", RainbowTarget.TEXT, true, "#2c2226", "#fb7185", "#fbbf24",
                    "#fff1f2", "#fde047", "#93c5fd", "#d8b4fe", "#86efac", "#ff6b7a", "#a5b4fc", "#fdba74"
            ) ),
            Map.entry( "dt-amber-text", new RainbowPaletteSpec(
                    "dt-amber-text", RainbowTarget.TEXT, true, "#2b2924", "#fbbf24", "#38bdf8",
                    "#fefce8", "#fde047", "#7dd3fc", "#c4b5fd", "#86efac", "#ff7070", "#93c5fd", "#fdba74"
            ) ),
            Map.entry( "dt-abyssal-text", new RainbowPaletteSpec(
                    "dt-abyssal-text", RainbowTarget.TEXT, true, "#182c30", "#2dd4bf", "#facc15",
                    "#ecfeff", "#fcd34d", "#7dd3fc", "#c4b5fd", "#6ee7b7", "#ff7282", "#a5b4fc", "#f9a8d4"
            ) ),
            Map.entry( "dt-violet-text", new RainbowPaletteSpec(
                    "dt-violet-text", RainbowTarget.TEXT, true, "#29223b", "#c084fc", "#facc15",
                    "#f5f3ff", "#fde047", "#7dd3fc", "#d8b4fe", "#6ee7b7", "#ff758a", "#a5b4fc", "#f9a8d4"
            ) ),
            Map.entry( "dt-carbon-pastel", new RainbowPaletteSpec(
                    "dt-carbon-pastel", RainbowTarget.TEXT, true, "#26282e", "#93c5fd", "#fde68a",
                    "#f4f4f5", "#fde68a", "#a5f3fc", "#e9d5ff", "#bbf7d0", "#ff8787", "#bfdbfe", "#fbcfe8"
            ) ),
            // ==================== FORMER STUDIO → DARK BG (8) & DARK TEXT (2) ====================
            // Args: id, target, dark, baseBg, modOn, lockOn, ALPHA, DIGIT, FUNCTION, MODIFIER, NAVIGATION, ARROW, DELETE, NUMPAD_DIGIT, OPERATOR
            Map.entry( "st-blender-dark", new RainbowPaletteSpec(
                    "st-blender-dark", RainbowTarget.BACKGROUND, true, "#3a3a3c", "#e57f2a", "#5680c2",
                    "#3a3a3c", "#9e4f28", "#2f6350", "#2f4b78", "#5b3e73", "#8a661c", "#942b2b", "#295d6e", "#733658"
            ) ),
            Map.entry( "st-vscode-dark", new RainbowPaletteSpec(
                    "st-vscode-dark", RainbowTarget.BACKGROUND, true, "#292c34", "#3794ff", "#d7ba7d",
                    "#292c34", "#1d5c66", "#4f5c2a", "#38447a", "#75442b", "#855d1f", "#8f2424", "#224e73", "#5c3770"
            ) ),
            Map.entry( "st-davinci-resolve", new RainbowPaletteSpec(
                    "st-davinci-resolve", RainbowTarget.BACKGROUND, true, "#26282e", "#e05a47", "#eab308",
                    "#26282e", "#6e2c52", "#284d6e", "#6b4c28", "#4c3a66", "#1f6148", "#94232d", "#24545c", "#82491f"
            ) ),
            Map.entry( "st-unreal-slate", new RainbowPaletteSpec(
                    "st-unreal-slate", RainbowTarget.BACKGROUND, true, "#252a33", "#38bdf8", "#f59e0b",
                    "#252a33", "#4f357a", "#1d596b", "#784b26", "#2f416e", "#355e2c", "#8f2424", "#214f75", "#752e4f"
            ) ),
            Map.entry( "st-houdini-amber", new RainbowPaletteSpec(
                    "st-houdini-amber", RainbowTarget.BACKGROUND, true, "#2c2927", "#f59e0b", "#60a5fa",
                    "#2c2927", "#8c471b", "#385934", "#593654", "#285459", "#876118", "#962424", "#615429", "#2e496e"
            ) ),
            Map.entry( "st-jetbrains-ui", new RainbowPaletteSpec(
                    "st-jetbrains-ui", RainbowTarget.BACKGROUND, true, "#26282e", "#3574f0", "#e0bb65",
                    "#26282e", "#1d5e48", "#224a82", "#753f2e", "#5c5726", "#563580", "#942934", "#2a436e", "#804e1c"
            ) ),
            Map.entry( "st-figma-dark", new RainbowPaletteSpec(
                    "st-figma-dark", RainbowTarget.BACKGROUND, true, "#292929", "#0d99ff", "#a259ff",
                    "#292929", "#5e3282", "#195c5e", "#1f4f85", "#804332", "#34632c", "#962632", "#473c73", "#825b16"
            ) ),
            Map.entry( "st-adobe-charcoal", new RainbowPaletteSpec(
                    "st-adobe-charcoal", RainbowTarget.BACKGROUND, true, "#2e2e30", "#378ef0", "#f59e0b",
                    "#2e2e30", "#22537d", "#7a521d", "#1f5951", "#4b3d6e", "#782f5f", "#94242c", "#45592b", "#7d3e28"
            ) ),
            Map.entry( "st-minimal-mono", new RainbowPaletteSpec(
                    "st-minimal-mono", RainbowTarget.TEXT, true, "#262a33", "#60a5fa", "#fbbf24",
                    "#e2e8f0", "#86efac", "#93c5fd", "#fcd34d", "#d8b4fe", "#67e8f9", "#ff8080", "#bae6fd", "#fdba74"
            ) ),
            Map.entry( "st-graphite-focus", new RainbowPaletteSpec(
                    "st-graphite-focus", RainbowTarget.TEXT, true, "#2c3038", "#38bdf8", "#facc15",
                    "#f1f5f9", "#f9a8d4", "#fde047", "#5eead4", "#c4b5fd", "#7dd3fc", "#ff7582", "#a7f3d0", "#fdba74"
            ) ),
            // ==================== MINIMAL MONO VARIANTS → DARK TEXT (10 — arrows strongly distinct from numpad digits) ====================
            Map.entry( "mm-mono-emerald", new RainbowPaletteSpec(
                    "mm-mono-emerald", RainbowTarget.TEXT, true, "#242b29", "#34d399", "#fbbf24",
                    "#e6efec", "#93c5fd", "#c4b5fd", "#fde047", "#f9a8d4", "#34d399", "#ff7b7b", "#fdba74", "#67e8f9"
            ) ),
            Map.entry( "mm-mono-amber", new RainbowPaletteSpec(
                    "mm-mono-amber", RainbowTarget.TEXT, true, "#292622", "#fbbf24", "#60a5fa",
                    "#f0ece4", "#d8b4fe", "#93c5fd", "#f9a8d4", "#86efac", "#fbbf24", "#ff7a70", "#5eead4", "#a5b4fc"
            ) ),
            Map.entry( "mm-mono-coral", new RainbowPaletteSpec(
                    "mm-mono-coral", RainbowTarget.TEXT, true, "#2a2427", "#fb923c", "#fde047",
                    "#f2eaec", "#d8b4fe", "#f9a8d4", "#fde047", "#6ee7b7", "#fb923c", "#ff6b6b", "#7dd3fc", "#a3e635"
            ) ),
            Map.entry( "mm-mono-cobalt", new RainbowPaletteSpec(
                    "mm-mono-cobalt", RainbowTarget.TEXT, true, "#222834", "#60a5fa", "#fbbf24",
                    "#e5ecf5", "#86efac", "#fdba74", "#f9a8d4", "#d8b4fe", "#38bdf8", "#ff7878", "#fde047", "#5eead4"
            ) ),
            Map.entry( "mm-mono-sage", new RainbowPaletteSpec(
                    "mm-mono-sage", RainbowTarget.TEXT, true, "#262c27", "#a3e635", "#38bdf8",
                    "#e9efe6", "#7dd3fc", "#f9a8d4", "#fdba74", "#c4b5fd", "#a3e635", "#ff7c7c", "#f0abfc", "#fde047"
            ) ),
            Map.entry( "mm-mono-plum", new RainbowPaletteSpec(
                    "mm-mono-plum", RainbowTarget.TEXT, true, "#282332", "#e879f9", "#fde047",
                    "#ede9f5", "#93c5fd", "#86efac", "#fdba74", "#7dd3fc", "#e879f9", "#ff7585", "#fde047", "#67e8f9"
            ) ),
            Map.entry( "mm-mono-copper", new RainbowPaletteSpec(
                    "mm-mono-copper", RainbowTarget.TEXT, true, "#2b2521", "#f59e0b", "#38bdf8",
                    "#f2ebe5", "#a3e635", "#d8b4fe", "#f9a8d4", "#6ee7b7", "#f59e0b", "#ff7474", "#93c5fd", "#fda4af"
            ) ),
            Map.entry( "mm-mono-teal", new RainbowPaletteSpec(
                    "mm-mono-teal", RainbowTarget.TEXT, true, "#212c30", "#2dd4bf", "#fbbf24",
                    "#e4eff2", "#7dd3fc", "#fdba74", "#c4b5fd", "#fde047", "#2dd4bf", "#ff7979", "#f9a8d4", "#a3e635"
            ) ),
            Map.entry( "mm-mono-rose", new RainbowPaletteSpec(
                    "mm-mono-rose", RainbowTarget.TEXT, true, "#2c2429", "#f472b6", "#5eead4",
                    "#f3e8ee", "#5eead4", "#93c5fd", "#fde68a", "#a5b4fc", "#f472b6", "#ff6e6e", "#a3e635", "#67e8f9"
            ) ),
            Map.entry( "mm-mono-ice", new RainbowPaletteSpec(
                    "mm-mono-ice", RainbowTarget.TEXT, true, "#242a32", "#7dd3fc", "#facc15",
                    "#eef3f8", "#fde68a", "#d8b4fe", "#f9a8d4", "#6ee7b7", "#fda4af", "#ff7575", "#67e8f9", "#a3e635"
            ) ),
            // ==================== GLASS (10 — distinct 9-group color sets) ====================
            Map.entry( "gl-obsidian-glass", new RainbowPaletteSpec(
                    "gl-obsidian-glass", RainbowTarget.BACKGROUND, true, "#222936", "#38bdf8", "#facc15",
                    "#222936", "#185c59", "#6e2959", "#7a511a", "#1f5c3e", "#1f4f8c", "#991b3b", "#314275", "#823e28"
            ) ),
            Map.entry( "gl-slate-glass", new RainbowPaletteSpec(
                    "gl-slate-glass", RainbowTarget.TEXT, true, "#262f40", "#60a5fa", "#facc15",
                    "#f1f5f9", "#67e8f9", "#fdba74", "#a5b4fc", "#6ee7b7", "#fde047", "#ff7882", "#93c5fd", "#f0abfc"
            ) ),
            Map.entry( "gl-nord-glass", new RainbowPaletteSpec(
                    "gl-nord-glass", RainbowTarget.BACKGROUND, true, "#303a4a", "#88c0d0", "#ebcb8b",
                    "#303a4a", "#2b5e4b", "#703552", "#2e5075", "#533c70", "#7d5d24", "#962834", "#285763", "#7d4231"
            ) ),
            Map.entry( "gl-mocha-glass", new RainbowPaletteSpec(
                    "gl-mocha-glass", RainbowTarget.TEXT, true, "#2e3045", "#89b4fa", "#f9e2af",
                    "#f5f0e8", "#d8b4fe", "#86efac", "#7dd3fc", "#f9a8d4", "#fde68a", "#ff7a90", "#67e8f9", "#fdba74"
            ) ),
            Map.entry( "gl-emerald-glass", new RainbowPaletteSpec(
                    "gl-emerald-glass", RainbowTarget.BACKGROUND, true, "#1c302e", "#34d399", "#fbbf24",
                    "#1c302e", "#755c18", "#1d546e", "#61305c", "#734229", "#1a6144", "#962632", "#2f4570", "#782d4a"
            ) ),
            Map.entry( "gl-violet-glass", new RainbowPaletteSpec(
                    "gl-violet-glass", RainbowTarget.BACKGROUND, true, "#27203d", "#c084fc", "#facc15",
                    "#27203d", "#195b6e", "#7d571a", "#5e2d82", "#244785", "#1c5e4b", "#9c1e40", "#6e2c5c", "#823f2a"
            ) ),
            Map.entry( "gl-abyssal-glass", new RainbowPaletteSpec(
                    "gl-abyssal-glass", RainbowTarget.TEXT, true, "#1a2f36", "#2dd4bf", "#facc15",
                    "#ecfeff", "#fcd34d", "#fda4af", "#5eead4", "#7dd3fc", "#c4b5fd", "#ff7885", "#86efac", "#f0abfc"
            ) ),
            Map.entry( "gl-crimson-glass", new RainbowPaletteSpec(
                    "gl-crimson-glass", RainbowTarget.TEXT, true, "#2e2026", "#fb7185", "#fbbf24",
                    "#fff1f2", "#7dd3fc", "#6ee7b7", "#fde047", "#d8b4fe", "#f9a8d4", "#ff6b78", "#a5b4fc", "#fdba74"
            ) ),
            Map.entry( "gl-amber-glass", new RainbowPaletteSpec(
                    "gl-amber-glass", RainbowTarget.TEXT, true, "#2d261e", "#fbbf24", "#38bdf8",
                    "#fef9ee", "#6ee7b7", "#d8b4fe", "#7dd3fc", "#fdba74", "#fde047", "#ff7575", "#67e8f9", "#f9a8d4"
            ) ),
            Map.entry( "gl-smoked-quartz", new RainbowPaletteSpec(
                    "gl-smoked-quartz", RainbowTarget.BACKGROUND, true, "#2a2d36", "#38bdf8", "#eab308",
                    "#2a2d36", "#435733", "#294e59", "#5c493b", "#52395c", "#334570", "#8f2828", "#2f4961", "#6e3940"
            ) )
    );

    public static String[] getRainbowSwatchColors( String paletteId ) {
        RainbowPaletteSpec spec = paletteId != null ? RAINBOW_PALETTES.get( paletteId ) : null;
        return spec != null ? spec.swatchColors() : new String[0];
    }

    public static boolean isRainbowTextTheme( String paletteId ) {
        RainbowPaletteSpec spec = paletteId != null ? RAINBOW_PALETTES.get( paletteId ) : null;
        return spec != null && spec.target() == RainbowTarget.TEXT;
    }

    public static String getRainbowBaseHex( String paletteId ) {
        RainbowPaletteSpec spec = paletteId != null ? RAINBOW_PALETTES.get( paletteId ) : null;
        return spec != null ? spec.baseBgHex() : "";
    }

    public static String getRainbowModOnHex( String paletteId ) {
        RainbowPaletteSpec spec = paletteId != null ? RAINBOW_PALETTES.get( paletteId ) : null;
        return spec != null ? spec.modOnHex() : "#38bdf8";
    }

    public static String getRainbowLockOnHex( String paletteId ) {
        RainbowPaletteSpec spec = paletteId != null ? RAINBOW_PALETTES.get( paletteId ) : null;
        return spec != null ? spec.lockOnHex() : "#eab308";
    }

    public KeyGroup groupOf( Key k ) {
        if ( k == BACKSPACE || k == DELETE ) {
            return KeyGroup.DELETE;
        }
        if ( k == UP || k == DOWN || k == LEFT || k == RIGHT ) {
            return KeyGroup.ARROW;
        }
        if ( functions.contains( k ) ) {
            return KeyGroup.FUNCTION;
        }
        if ( modifiers.contains( k ) ) {
            return KeyGroup.MODIFIER;
        }
        if ( navigators.contains( k ) ) {
            return KeyGroup.NAVIGATION;
        }
        if ( numbers.contains( k ) || k == DECIMAL ) {
            return KeyGroup.NUMPAD_DIGIT;
        }
        if ( k == DIVIDE || k == MULTIPLY || k == SUBTRACT || k == ADD || k == NUMPAD_ENTER ) {
            return KeyGroup.OPERATOR;
        }
        if ( k == DIGIT1 || k == DIGIT2 || k == DIGIT3 || k == DIGIT4 || k == DIGIT5
             || k == DIGIT6 || k == DIGIT7 || k == DIGIT8 || k == DIGIT9 || k == DIGIT0 ) {
            return KeyGroup.DIGIT;
        }
        // Symbol keys stay grouped with letters (ALPHA) so non-US layouts stay visually consistent.
        return KeyGroup.ALPHA;
    }

    private KeyZone zoneForGroup( KeyGroup group ) {
        return switch ( group ) {
            case ALPHA -> KeyZone.ALPHA;
            case DIGIT -> KeyZone.DIGIT;
            case FUNCTION -> KeyZone.FUNCTION;
            case MODIFIER -> KeyZone.MODIFIER;
            case ARROW, NAVIGATION -> KeyZone.NAVIGATION;
            case DELETE -> KeyZone.DELETE;
            case NUMPAD_DIGIT -> KeyZone.NUMPAD_DIGIT;
            case OPERATOR -> KeyZone.NUMPAD_OP;
        };
    }

    private static GroupStyle buildDefaultGroupStyle( RainbowPaletteSpec spec, KeyGroup group ) {
        boolean darker = spec.darkTheme();
        Color baseBg = Color.web( spec.baseBgHex() );
        if ( spec.target() == RainbowTarget.BACKGROUND ) {
            Color bg = spec.colorForGroup( group );
            boolean lightBg = Utils.contrastInk( bg ).getRed() < 0.5;
            Color renderedFace = bg.deriveColor( 0, 1.0, lightBg ? 0.99 : 0.72, 1.0 );
            Color rawInk = Utils.contrastInk( renderedFace );
            boolean lightFace = rawInk.getRed() < 0.5;
            Color primary = lightFace ? Color.web( "#1e293b" ) : rawInk;
            Color[] secCand = lightFace
                              ? new Color[]{ Color.web( "#334155" ), Color.web( "#0c4a6e" ), Color.web( "#115e59" ) }
                              : new Color[]{ Color.web( "#fef08a" ), Color.web( "#bae6fd" ), Color.web( "#bbf7d0" ), Color.web( "#fbcfe8" ) };
            Color[] terCand = lightFace
                              ? new Color[]{ Color.web( "#0369a1" ), Color.web( "#5b21b6" ), Color.web( "#0f766e" ) }
                              : new Color[]{ Color.web( "#fecdd3" ), Color.web( "#a5f3fc" ), Color.web( "#fed7aa" ), Color.web( "#ddd6fe" ) };
            Color secondary = pickReadable( renderedFace, primary, secCand );
            Color tertiary = pickReadable( renderedFace, secondary, terCand );
            return new GroupStyle(
                    Utils.toWebColor( bg ),
                    Utils.toWebColor( primary ),
                    Utils.toWebColor( secondary ),
                    Utils.toWebColor( tertiary )
            );
        }
        else {
            Color secFallback = darker ? Color.web( "#cbd5e1" ) : Color.web( "#475569" );
            Color renderedFace = darker ? baseBg.deriveColor( 0, 1.0, 0.72, 1.0 ) : baseBg.deriveColor( 0, 1.0, 0.99, 1.0 );
            Color ink = spec.colorForGroup( group );
            Color secInk = group == KeyGroup.ALPHA ? secFallback : ink.interpolate( secFallback, 0.35 );
            Color terInk = ink.interpolate( baseBg, darker ? 0.12 : 0.08 );
            if ( Utils.contrastRatio( renderedFace, terInk ) < 4.2 ) {
                terInk = ink;
            }
            return new GroupStyle(
                    Utils.toWebColor( baseBg ),
                    Utils.toWebColor( ink ),
                    Utils.toWebColor( secInk ),
                    Utils.toWebColor( terInk )
            );
        }
    }

    private static Color pickReadable( Color face, Color fallback, Color[] candidates ) {
        for ( Color c : candidates ) {
            if ( Utils.contrastRatio( face, c ) >= 4.5 ) {
                return c;
            }
        }
        return fallback;
    }

    public static Map<KeyGroup, GroupStyle> getPresetGroupStyles( String paletteId ) {
        RainbowPaletteSpec spec = paletteId != null ? RAINBOW_PALETTES.get( paletteId ) : null;
        EnumMap<KeyGroup, GroupStyle> out = new EnumMap<>( KeyGroup.class );
        if ( spec == null ) {
            return out;
        }
        for ( KeyGroup g : KeyGroup.values() ) {
            out.put( g, buildDefaultGroupStyle( spec, g ) );
        }
        return out;
    }

    public Map<KeyGroup, GroupStyle> getActiveGroupStyles() {
        EnumMap<KeyGroup, GroupStyle> copy = new EnumMap<>( KeyGroup.class );
        copy.putAll( activeGroupStyles );
        return copy;
    }

    public GroupStyle getGroupStyle( KeyGroup group ) {
        return activeGroupStyles.get( group );
    }

    private void snapshotActiveGroupStylesFromKeys() {
        activeGroupStyles.clear();
        for ( Key k : allKeys ) {
            KeyGroup g = groupOf( k );
            if ( !activeGroupStyles.containsKey( g ) ) {
                String bgHex = k.radius >= 50 ? "#3f4656" : "#272e3d";
                activeGroupStyles.put( g, new GroupStyle(
                        bgHex,
                        Utils.toWebColor( k.tcp ),
                        Utils.toWebColor( k.tcs ),
                        Utils.toWebColor( k.tct )
                ) );
            }
        }
    }

    public void setGroupStyle( KeyGroup group, GroupStyle style ) {
        if ( group == null || style == null ) {
            return;
        }
        activeGroupStyles.put( group, style );
        Color bg = safeWeb( style.bgHex(), Color.web( "#272e3d" ) );
        Color p = safeWeb( style.primaryHex(), Utils.contrastInk( bg ) );
        Color s = safeWeb( style.secondaryHex(), p );
        Color t = safeWeb( style.tertiaryHex(), s );
        for ( Key k : allKeys ) {
            if ( groupOf( k ) == group ) {
                k.applyGroupColors( bg, p, s, t );
            }
        }
        if ( group == KeyGroup.DELETE ) {
            Color delHint = chooseCompactDeleteHint( style );
            activeCompactDeleteHint = delHint;
            applyCompactDeleteHints();
        }
        else if ( group == KeyGroup.NAVIGATION && compactLayout ) {
            applyCompactDeleteHints();
        }
    }

    public void applyGroupStyles( Map<KeyGroup, GroupStyle> styles, String modOnHex, String lockOnHex, String baseToolHex ) {
        if ( styles == null || styles.isEmpty() ) {
            return;
        }
        for ( KeyGroup g : KeyGroup.values() ) {
            GroupStyle gs = styles.get( g );
            if ( gs != null ) {
                activeGroupStyles.put( g, gs );
            }
        }
        for ( Key k : allKeys ) {
            GroupStyle gs = activeGroupStyles.get( groupOf( k ) );
            if ( gs != null ) {
                Color bg = safeWeb( gs.bgHex(), Color.web( "#272e3d" ) );
                Color p = safeWeb( gs.primaryHex(), Utils.contrastInk( bg ) );
                Color s = safeWeb( gs.secondaryHex(), p );
                Color t = safeWeb( gs.tertiaryHex(), s );
                k.applyGroupColors( bg, p, s, t );
            }
        }
        GroupStyle delStyle = activeGroupStyles.get( KeyGroup.DELETE );
        if ( delStyle != null ) {
            activeCompactDeleteHint = chooseCompactDeleteHint( delStyle );
        }
        if ( compactLayout ) {
            applyCompactDeleteHints();
        }
        Color modOnColor = safeWeb( modOnHex, Color.web( "#38bdf8" ) );
        Color lockOnColor = safeWeb( lockOnHex, Color.web( "#eab308" ) );
        List.of( SHIFT, RSHIFT, CTRL, RCTRL, ALT, RALT, WINDOWS, RWIN ).forEach( kk -> kk.bgcs( modOnColor ) );
        List.of( CAPSLOCK, NUMLOCK ).forEach( kk -> kk.bgcs( lockOnColor ) );
        applyToolButtonsTheme( safeWeb( baseToolHex, Color.web( "#272e3d" ) ), modOnColor );
    }

    private Color chooseCompactDeleteHint( GroupStyle delStyle ) {
        Color bg = safeWeb( delStyle.bgHex(), Color.web( "#9f1239" ) );
        Color p = safeWeb( delStyle.primaryHex(), Color.web( "#ff9e9e" ) );
        // If DELETE uses a red background with white text, use a bright red hint; if DELETE uses red text, use that text color.
        boolean textIsRed = p.getRed() > p.getGreen() + 0.15 && p.getRed() > p.getBlue() + 0.15;
        return textIsRed ? p : Color.web( "#ff9e9e" );
    }

    private void applyCompactDeleteHints() {
        Color hint = activeCompactDeleteHint != null ? activeCompactDeleteHint : Color.web( "#ff9e9e" );
        GroupStyle nav = activeGroupStyles.get( KeyGroup.NAVIGATION );
        if ( nav != null ) {
            Color rawFace = safeWeb( nav.bgHex(), Color.web( "#272e3d" ) );
            boolean lightBg = Utils.contrastInk( rawFace ).getRed() < 0.5;
            Color rendered = rawFace.deriveColor( 0, 1.0, lightBg ? 0.99 : 0.72, 1.0 );
            if ( Utils.contrastRatio( rendered, hint ) < 4.5 ) {
                hint = lightBg ? Color.web( "#b91c1c" ) : Color.web( "#ffb3b3" );
            }
        }
        SPACE.tcs( hint );
        ENTER.tcs( hint );
    }

    private static Color safeWeb( String hex, Color fallback ) {
        if ( hex == null || hex.isBlank() ) {
            return fallback;
        }
        try {
            return Color.web( hex.trim() );
        }
        catch ( Exception ignored ) {
            return fallback;
        }
    }

    public boolean applyRainbowPalette( String paletteId ) {
        RainbowPaletteSpec spec = paletteId != null ? RAINBOW_PALETTES.get( paletteId ) : null;
        if ( spec == null ) {
            return false;
        }
        EnumMap<KeyGroup, GroupStyle> map = new EnumMap<>( KeyGroup.class );
        for ( KeyGroup g : KeyGroup.values() ) {
            map.put( g, buildDefaultGroupStyle( spec, g ) );
        }
        applyGroupStyles( map, spec.modOnHex(), spec.lockOnHex(), spec.baseBgHex() );
        // Preserve compact red hint rule cleanly for BG palettes
        if ( compactLayout ) {
            activeCompactDeleteHint = spec.target() == RainbowTarget.TEXT
                                      ? spec.colorFor( KeyZone.DELETE )
                                      : Color.web( "#ff9e9e" );
            applyCompactDeleteHints();
        }
        return true;
    }

    private boolean isAlwaysBoldPrimary( Key k ) {
        return navigators.contains( k )
               || modifiers.contains( k )
               || deleters.contains( k )
               || k == DIVIDE || k == MULTIPLY || k == SUBTRACT || k == ADD || k == NUMPAD_ENTER;
    }

    public void setAllButtonsBold( boolean bold ) {
        for ( Key k : allKeys ) {
            if ( bold ) {
                k.fw();
            }
            else {
                k.fwn();
                if ( isAlwaysBoldPrimary( k ) ) {
                    k.fwp();
                }
            }
        }
        for ( Key k : toolButtons ) {
            if ( bold ) {
                k.fw();
            }
            else {
                k.fwn();
            }
        }
    }

    private static Map<KeyCode, ScanCodeEntry> buildFxToWinMap() {
        Map<KeyCode, ScanCodeEntry> map = new EnumMap<>( KeyCode.class );
        map.put( KeyCode.ENTER, SC_ENTER );
        map.put( KeyCode.BACK_SPACE, SC_BACKSPACE );
        map.put( KeyCode.TAB, SC_TAB );
        map.put( KeyCode.SHIFT, SC_LSHIFT );
        map.put( KeyCode.CONTROL, SC_LCTRL );
        map.put( KeyCode.META, SC_LWIN );
        map.put( KeyCode.WINDOWS, SC_LWIN );
        map.put( KeyCode.ALT, SC_LALT );
        map.put( KeyCode.ALT_GRAPH, SC_RALT );
        map.put( KeyCode.ESCAPE, SC_ESCAPE );
        map.put( KeyCode.SPACE, SC_SPACE );
        map.put( KeyCode.PAGE_UP, SC_PAGE_UP );
        map.put( KeyCode.PAGE_DOWN, SC_PAGE_DOWN );
        map.put( KeyCode.END, SC_END );
        map.put( KeyCode.HOME, SC_HOME );
        map.put( KeyCode.LEFT, SC_LEFT );
        map.put( KeyCode.UP, SC_UP );
        map.put( KeyCode.RIGHT, SC_RIGHT );
        map.put( KeyCode.DOWN, SC_DOWN );
        map.put( KeyCode.COMMA, SC_COMMA );
        map.put( KeyCode.MINUS, SC_MINUS );
        map.put( KeyCode.PERIOD, SC_PERIOD );
        map.put( KeyCode.SLASH, SC_SLASH );
        map.put( KeyCode.DIGIT0, SC_0 );
        map.put( KeyCode.DIGIT1, SC_1 );
        map.put( KeyCode.DIGIT2, SC_2 );
        map.put( KeyCode.DIGIT3, SC_3 );
        map.put( KeyCode.DIGIT4, SC_4 );
        map.put( KeyCode.DIGIT5, SC_5 );
        map.put( KeyCode.DIGIT6, SC_6 );
        map.put( KeyCode.DIGIT7, SC_7 );
        map.put( KeyCode.DIGIT8, SC_8 );
        map.put( KeyCode.DIGIT9, SC_9 );
        map.put( KeyCode.SEMICOLON, SC_SEMICOLON );
        map.put( KeyCode.EQUALS, SC_EQUALS );
        map.put( KeyCode.A, SC_A );
        map.put( KeyCode.B, SC_B );
        map.put( KeyCode.C, SC_C );
        map.put( KeyCode.D, SC_D );
        map.put( KeyCode.E, SC_E );
        map.put( KeyCode.F, SC_F );
        map.put( KeyCode.G, SC_G );
        map.put( KeyCode.H, SC_H );
        map.put( KeyCode.I, SC_I );
        map.put( KeyCode.J, SC_J );
        map.put( KeyCode.K, SC_K );
        map.put( KeyCode.L, SC_L );
        map.put( KeyCode.M, SC_M );
        map.put( KeyCode.N, SC_N );
        map.put( KeyCode.O, SC_O );
        map.put( KeyCode.P, SC_P );
        map.put( KeyCode.Q, SC_Q );
        map.put( KeyCode.R, SC_R );
        map.put( KeyCode.S, SC_S );
        map.put( KeyCode.T, SC_T );
        map.put( KeyCode.U, SC_U );
        map.put( KeyCode.V, SC_V );
        map.put( KeyCode.W, SC_W );
        map.put( KeyCode.X, SC_X );
        map.put( KeyCode.Y, SC_Y );
        map.put( KeyCode.Z, SC_Z );
        map.put( KeyCode.OPEN_BRACKET, SC_LBRACKET );
        map.put( KeyCode.BACK_SLASH, SC_BACKSLASH );
        map.put( KeyCode.CLOSE_BRACKET, SC_RBRACKET );
        map.put( KeyCode.NUMPAD0, SC_NUMPAD_0 );
        map.put( KeyCode.NUMPAD1, SC_NUMPAD_1 );
        map.put( KeyCode.NUMPAD2, SC_NUMPAD_2 );
        map.put( KeyCode.NUMPAD3, SC_NUMPAD_3 );
        map.put( KeyCode.NUMPAD4, SC_NUMPAD_4 );
        map.put( KeyCode.NUMPAD5, SC_NUMPAD_5 );
        map.put( KeyCode.NUMPAD6, SC_NUMPAD_6 );
        map.put( KeyCode.NUMPAD7, SC_NUMPAD_7 );
        map.put( KeyCode.NUMPAD8, SC_NUMPAD_8 );
        map.put( KeyCode.NUMPAD9, SC_NUMPAD_9 );
        map.put( KeyCode.PRINTSCREEN, SC_PRINTSCREEN );
        map.put( KeyCode.MULTIPLY, SC_NUMPAD_MUL );
        map.put( KeyCode.ADD, SC_NUMPAD_ADD );
        map.put( KeyCode.SUBTRACT, SC_NUMPAD_SUB );
        map.put( KeyCode.DECIMAL, SC_NUMPAD_DOT );
        map.put( KeyCode.DIVIDE, SC_NUMPAD_DIV );
        map.put( KeyCode.DELETE, SC_DELETE );
        map.put( KeyCode.NUM_LOCK, SC_NUM_LOCK );
        map.put( KeyCode.F1, SC_F1 );
        map.put( KeyCode.F2, SC_F2 );
        map.put( KeyCode.F3, SC_F3 );
        map.put( KeyCode.F4, SC_F4 );
        map.put( KeyCode.F5, SC_F5 );
        map.put( KeyCode.F6, SC_F6 );
        map.put( KeyCode.F7, SC_F7 );
        map.put( KeyCode.F8, SC_F8 );
        map.put( KeyCode.F9, SC_F9 );
        map.put( KeyCode.F10, SC_F10 );
        map.put( KeyCode.F11, SC_F11 );
        map.put( KeyCode.F12, SC_F12 );
        map.put( KeyCode.INSERT, SC_INSERT );
        map.put( KeyCode.BACK_QUOTE, SC_BACKTICK );
        map.put( KeyCode.QUOTE, SC_APOSTROPHE );
        return map;
    }

    private static Map<ScanCodeEntry, String> buildCodeToText() {
        Map<ScanCodeEntry, String> map = new HashMap<>();
        for ( Map.Entry<KeyCode, ScanCodeEntry> e : FX_TO_WIN.entrySet() ) {
            map.putIfAbsent( e.getValue(), e.getKey().getName() );
        }
        return map;
    }

    public static ScanCodeEntry getScanCode( KeyCode vkCode ) {
        return FX_TO_WIN.get( vkCode );
    }

    public static String keyCodeToText( int sc, boolean extended ) {
        return CODE_TO_TEXT.getOrDefault( new ScanCodeEntry( sc, extended ), "undefined" );
    }

    public static String keyCodeToText( int sc ) {
        String text = CODE_TO_TEXT.get( new ScanCodeEntry( sc, false ) );
        if ( text == null ) {
            text = CODE_TO_TEXT.get( new ScanCodeEntry( sc, true ) );
        }
        return text == null ? "undefined" : text;
    }

    public static ScanCodeEntry findScanCodeByName( String name ) {
        if ( name == null ) {
            return null;
        }
        for ( Map.Entry<ScanCodeEntry, String> e : CODE_TO_TEXT.entrySet() ) {
            if ( e.getValue() != null && e.getValue().trim().equalsIgnoreCase( name ) ) {
                return e.getKey();
            }
        }
        return null;
    }

    public static Shortcut fromFx( javafx.scene.input.KeyEvent e ) {
        List<KeyCode> mods = new ArrayList<>();
        if ( e.isControlDown() ) {
            mods.add( KeyCode.CONTROL );
        }
        if ( e.isAltDown() ) {
            mods.add( KeyCode.ALT );
        }
        if ( e.isShiftDown() ) {
            mods.add( KeyCode.SHIFT );
        }
        if ( e.isMetaDown() ) {
            mods.add( KeyCode.META );
        }
        return new Shortcut(
                getScanCode( e.getCode() ),
                mods.stream().map( KeyMap::getScanCode ).filter( Objects::nonNull ).toList()
        );
    }

    public void configureDisablers() {
        Key[] disablers = modifiers.stream()
                .filter( k -> k != CAPSLOCK && k != NUMLOCK && k != ALT )
                .toArray( Key[]::new );
        allKeys.stream()
                .filter( k -> !modifiers.contains( k ) )
                .forEach( k -> k.add_keys_to_be_turned_off( disablers ) );
        TAB.to_be_turned_off_keys.remove( ALT );
        numbers.forEach( key -> key.to_be_turned_off_keys.remove( ALT ) );
    }

    public void switchPrimarySecondary() {
        boolean shiftOn = SHIFT.isOn() || RSHIFT.isOn();
        boolean alphaUpper = shiftOn ^ CAPSLOCK.isOn();
        boolean numpadNav = !NUMLOCK.isOn();

        for ( Key k : digits ) {
            k.switchText( shiftOn );
        }
        for ( Key k : letters ) {
            boolean hasExplicitSecondary = k.secondaryText != null && !k.secondaryText.isEmpty();
            k.switchText( hasExplicitSecondary ? shiftOn : alphaUpper );
        }
        for ( Key k : numbers ) {
            k.switchText( numpadNav );
        }
    }

    public void applyLayout( KeyboardLayout layout ) {
        if ( layout == null ) {
            return;
        }
        Map<ScanCodeEntry, KeyTexts> texts = layout.getTexts();
        for ( Key key : digitsAndNumbersAndLetters ) {
            KeyTexts firstKT = texts.get( key.primaryScanCodeEntry );
            KeyTexts secondKT = texts.get( key.secondaryScanCodeEntry );
            key.setPrimaryText( firstKT != null ? firstKT.primary : "" );
            if ( secondKT != null ) {
                key.setSecondaryText( secondKT.secondary );
            }
            else if ( firstKT != null ) {
                key.setSecondaryText( firstKT.secondary );
            }
            else {
                key.setSecondaryText( "" );
            }
            if ( key.primaryScanCodeEntry != null ) {
                key.setTertiaryText( firstKT != null ? firstKT.tertiary : "" );
            }
            else {
                key.setTertiaryText( "" );
            }
        }
        switchPrimarySecondary();
    }

    public void styleKeys( double keyboardWidth, String numTc, String navTc, String funTc ) {
        double w = keyboardWidth / 18;
        allKeys.forEach( k -> k.setPrefWidth( w ) );
        Map<Key, Double> widths = compactLayout
                                  ? Map.ofEntries(
                Map.entry( BACKSTICK, w ),
                Map.entry( DIGIT1, w ),
                Map.entry( DIGIT2, w ),
                Map.entry( DIGIT3, w ),
                Map.entry( DIGIT4, w ),
                Map.entry( DIGIT5, w ),
                Map.entry( DIGIT6, w ),
                Map.entry( DIGIT7, w ),
                Map.entry( DIGIT8, w ),
                Map.entry( DIGIT9, w ),
                Map.entry( DIGIT0, w ),
                Map.entry( MINUS, w ),
                Map.entry( EQUAL_L, w ),
                Map.entry( TAB, 1.48 * w ),
                Map.entry( Q, 0.96 * w ),
                Map.entry( W, 0.96 * w ),
                Map.entry( E, 0.96 * w ),
                Map.entry( R, 0.96 * w ),
                Map.entry( T_key, 0.96 * w ),
                Map.entry( Y, 0.96 * w ),
                Map.entry( U, 0.96 * w ),
                Map.entry( I, 0.96 * w ),
                Map.entry( O, 0.96 * w ),
                Map.entry( P, 0.96 * w ),
                Map.entry( L_BRACKET, 0.96 * w ),
                Map.entry( R_BRACKET, 0.96 * w ),
                Map.entry( CAPSLOCK, 2.0 * w ),
                Map.entry( A, w ),
                Map.entry( S, w ),
                Map.entry( D, w ),
                Map.entry( F, w ),
                Map.entry( G, w ),
                Map.entry( H, w ),
                Map.entry( J, w ),
                Map.entry( K, w ),
                Map.entry( L, w ),
                Map.entry( SEMICOLON, w ),
                Map.entry( QUOTE, w ),
                Map.entry( SHIFT, 1.6 * w ),
                Map.entry( FR, 0.95 * w ),
                Map.entry( Z, 0.95 * w ),
                Map.entry( X, 0.95 * w ),
                Map.entry( C, 0.95 * w ),
                Map.entry( V, 0.95 * w ),
                Map.entry( B, 0.95 * w ),
                Map.entry( N, 0.95 * w ),
                Map.entry( M, 0.95 * w ),
                Map.entry( COMMA, 0.95 * w ),
                Map.entry( PERIOD, 0.95 * w ),
                Map.entry( SLASH, 0.95 * w ),
                Map.entry( BACKSLASH, 0.95 * w ),
                Map.entry( CTRL, 1.15 * w ),
                Map.entry( ALT, 1.05 * w ),
                Map.entry( WINDOWS, 1.1 * w ),
                Map.entry( SPACE, 6.1 * w ),
                Map.entry( ENTER, 3.6 * w ),
                Map.entry( NUMPAD_ENTER, w )
        )
                                  : Map.ofEntries(
                Map.entry( BACKSTICK, 0.88 * w ),
                Map.entry( DIGIT1, 0.88 * w ),
                Map.entry( DIGIT2, 0.88 * w ),
                Map.entry( DIGIT3, 0.88 * w ),
                Map.entry( DIGIT4, 0.88 * w ),
                Map.entry( DIGIT5, 0.88 * w ),
                Map.entry( DIGIT6, 0.88 * w ),
                Map.entry( DIGIT7, 0.88 * w ),
                Map.entry( DIGIT8, 0.88 * w ),
                Map.entry( DIGIT9, 0.88 * w ),
                Map.entry( DIGIT0, 0.88 * w ),
                Map.entry( MINUS, 0.88 * w ),
                Map.entry( EQUAL_L, 0.88 * w ),
                Map.entry( BACKSPACE, 1.56 * w ),
                Map.entry( TAB, 1.3 * w ),
                Map.entry( Q, 0.88 * w ),
                Map.entry( W, 0.88 * w ),
                Map.entry( E, 0.88 * w ),
                Map.entry( R, 0.88 * w ),
                Map.entry( T_key, 0.88 * w ),
                Map.entry( Y, 0.88 * w ),
                Map.entry( U, 0.88 * w ),
                Map.entry( I, 0.88 * w ),
                Map.entry( O, 0.88 * w ),
                Map.entry( P, 0.88 * w ),
                Map.entry( L_BRACKET, 0.88 * w ),
                Map.entry( R_BRACKET, 0.88 * w ),
                Map.entry( DELETE, 1.14 * w ),
                Map.entry( CAPSLOCK, 1.6 * w ),
                Map.entry( A, 0.88 * w ),
                Map.entry( S, 0.88 * w ),
                Map.entry( D, 0.88 * w ),
                Map.entry( F, 0.88 * w ),
                Map.entry( G, 0.88 * w ),
                Map.entry( H, 0.88 * w ),
                Map.entry( J, 0.88 * w ),
                Map.entry( K, 0.88 * w ),
                Map.entry( L, 0.88 * w ),
                Map.entry( SEMICOLON, 0.88 * w ),
                Map.entry( QUOTE, 0.88 * w ),
                Map.entry( ENTER, 1.72 * w ),
                Map.entry( SHIFT, 1.22 * w ),
                Map.entry( FR, 0.88 * w ),
                Map.entry( Z, 0.88 * w ),
                Map.entry( X, 0.88 * w ),
                Map.entry( C, 0.88 * w ),
                Map.entry( V, 0.88 * w ),
                Map.entry( B, 0.88 * w ),
                Map.entry( N, 0.88 * w ),
                Map.entry( M, 0.88 * w ),
                Map.entry( COMMA, 0.88 * w ),
                Map.entry( PERIOD, 0.88 * w ),
                Map.entry( SLASH, 0.88 * w ),
                Map.entry( BACKSLASH, 0.88 * w ),
                Map.entry( RSHIFT, 1.22 * w ),
                Map.entry( CTRL, 1.1 * w ),
                Map.entry( WINDOWS, 0.95 * w ),
                Map.entry( ALT, 0.95 * w ),
                Map.entry( SPACE, 5.9 * w ),
                Map.entry( RALT, 1.1 * w ),
                Map.entry( RWIN, 0.95 * w ),
                Map.entry( MENU, 0.95 * w ),
                Map.entry( RCTRL, 1.1 * w ),
                Map.entry( NUMPAD_ENTER, w )
        );
        widths.forEach( Key::w );

        applyDefaultZoneColors();

        Color modifierAccent = Color.web( "#60a5fa" );
        Color lockAccent = Color.web( "#e5c07b" );
        Color strongLabel = Color.web( "#f8fafc" );
        List.of( SHIFT, RSHIFT, CTRL, RCTRL, ALT, RALT, WINDOWS, RWIN ).forEach( kk -> kk.bgcs( modifierAccent ).tcp( strongLabel ) );
        List.of( CAPSLOCK, NUMLOCK ).forEach( kk -> kk.bgcs( lockAccent ).tcp( strongLabel ) );

        navigators.forEach( kk -> kk.centerPrimary().tcp( strongLabel ) );
        List.of( UP, DOWN, LEFT, RIGHT ).forEach( kk -> kk.tcp( strongLabel ).centerPrimary() );
        List.of( DIVIDE, MULTIPLY, ADD, SUBTRACT, DECIMAL ).forEach( kk -> kk.centerPrimary().fsp( 17 ) );
        List.of( SPACE, ENTER ).forEach( kk -> kk.tcs( Color.web( "#d48a8a" ) ) );
        ESC.fsp( 12 );
        digits.forEach( k -> k.tcp( numTc ).fsp( 16 ).fss( 12 ).anchorSecondaryTopRight( 5.0, 1.5 ).fst( 11 ).anchorTertiaryBottomRight( 5.0, 1.5 ) );
        letters.forEach( k -> k.fss( 12 ).anchorSecondaryTopRight( 5.0, 1.5 ).fst( 11 ).anchorTertiaryBottomRight( 5.0, 1.5 ) );
        numbers.forEach( k -> k.tcp( numTc ).fss( 6.5 ).anchorSecondaryTopRight( 5.0, 3.0 ) );
        functions.forEach( kk -> kk.fsp( 11.5 ).tcp( funTc ).h( 25 ).centerPrimary() );
        List.of( SHIFT, RSHIFT, CTRL, RCTRL, ALT, RALT, TAB, DELETE )
                .forEach( kk -> kk.fsp( 12 ).ffp( "Segoe UI" ).fwp().centerPrimary() );
        List.of( SPACE, ENTER )
                .forEach( kk -> kk.fsp( 12.5 ).ffp( "Segoe UI" ).fwp().centerPrimary() );
        CAPSLOCK.fsp( 12 ).ffp( "Segoe UI" ).fwp().centerPrimary();
        NUMLOCK.fsp( 11.5 ).ffp( "Segoe UI" ).fwp().centerPrimary();
        ESC.fsp( 12 ).ffp( "Segoe UI" ).fwp().centerPrimary();
        RALT.fsp( 10.0 );
        SPACE.fss( 8.5 ).anchorSecondaryBottomRight( 7.0, 2.5 );
        ENTER.fss( 8.0 ).anchorSecondaryBottomRight( 6.0, 2.5 );
        List.of( SHIFT, CTRL, ALT, WINDOWS ).forEach( kk -> kk.fss( 7.0 ).anchorSecondaryBottomRight( 5.0, 2.5 ) );
        List.of( LEFT, RIGHT, UP, DOWN ).forEach( kk -> kk.anchorSecondaryBottomRight( 4.5, 2.5 ) );
        BACKSPACE.centerPrimary();
        NUMPAD_ENTER.tcp( strongLabel ).centerPrimary();
        WINDOWS.centerPrimary();
        RWIN.centerPrimary();
        MENU.centerPrimary();
    }

    public void setKeyTyping() {
        digitsAndNumbersAndLetters.forEach( kk -> kk.setOnClick( event -> Platform.runLater( () -> {
        if ( event.isPrimaryButtonDown() ) {
            keySender.typeKey( kk.primaryScanCodeEntry );
        }
        else if ( event.isSecondaryButtonDown() ) {
            keySender.typeShortcut( kk.primaryScanCodeEntry, SC_LSHIFT );
        }
        else if ( event.isMiddleButtonDown() ) {
            keySender.typeShortcut( kk.primaryScanCodeEntry, SC_RALT );
        }
        event.consume();
        } ) ) );

        List.of( functions, List.of( ADD, SUBTRACT, MULTIPLY, DIVIDE, NUMLOCK ) )
                .forEach( kks -> kks.forEach( kk -> kk.setOnClick( event -> {
                keySender.typeKey( kk.primaryScanCodeEntry );
                event.consume();
                } ) ) );

        LEFT.setOnClick( event -> Platform.runLater( () -> {
        if ( event.isPrimaryButtonDown() ) {
            keySender.typeKey( SC_LEFT );
        }
        else if ( compactLayout && event.isSecondaryButtonDown() ) {
            keySender.typeShortcut( SC_Z, SC_LCTRL );
        }
        event.consume();
        } ) );
        RIGHT.setOnClick( event -> Platform.runLater( () -> {
        if ( event.isPrimaryButtonDown() ) {
            keySender.typeKey( SC_RIGHT );
        }
        else if ( compactLayout && event.isSecondaryButtonDown() ) {
            keySender.typeShortcut( SC_Y, SC_LCTRL );
        }
        event.consume();
        } ) );
        UP.setOnClick( event -> Platform.runLater( () -> {
        if ( event.isPrimaryButtonDown() ) {
            keySender.typeKey( SC_UP );
        }
        else if ( compactLayout && event.isSecondaryButtonDown() ) {
            keySender.typeShortcut( SC_Z, SC_LCTRL, SC_LSHIFT );
        }
        event.consume();
        } ) );
        DOWN.setOnClick( event -> Platform.runLater( () -> {
        if ( event.isPrimaryButtonDown() ) {
            keySender.typeKey( SC_DOWN );
        }
        else if ( compactLayout && event.isSecondaryButtonDown() ) {
            keySender.typeShortcut( SC_Z, SC_LCTRL );
        }
        event.consume();
        } ) );

        CAPSLOCK.setOnClick( event -> keySender.typeKey( CAPSLOCK.primaryScanCodeEntry ) );
        NUMPAD_ENTER.setOnClick( event -> {
        if ( event.isPrimaryButtonDown() ) {
            keySender.typeKey( NUMPAD_ENTER.primaryScanCodeEntry );
        }
        } );
        DECIMAL.setOnClick( event -> {
        if ( event.isPrimaryButtonDown() ) {
            keySender.typeKey( DECIMAL.primaryScanCodeEntry );
        }
        } );

        Map<Key, ScanCodeEntry> compactRightMods = Map.of(
                SHIFT, SC_RSHIFT,
                CTRL, SC_RCTRL,
                ALT, SC_RALT,
                WINDOWS, SC_RWIN
        );
        List.of( SHIFT, RSHIFT, CTRL, RCTRL, ALT, RALT, WINDOWS, RWIN ).forEach( kk -> kk.setOnClick( event -> {
        if ( kk.isOn() ) {
            ScanCodeEntry rightSc = compactRightMods.get( kk );
            ScanCodeEntry sc = ( compactLayout && event.isSecondaryButtonDown() && rightSc != null )
                               ? rightSc
                               : kk.primaryScanCodeEntry;
            activeModifierScan.put( kk, sc );
            keySender.sendScanEvent( sc, false );
        }
        else {
            ScanCodeEntry sc = activeModifierScan.remove( kk );
            keySender.sendScanEvent( sc != null ? sc : kk.primaryScanCodeEntry, true );
        }
        event.consume();
        } ) );

        MENU.setOnClick( event -> {
        keySender.typeKey( SC_APP );
        event.consume();
        } );

        clipboardBtn.setOnClick( event -> openClipboardHistory() );
        emojiBtn.setOnClick( event -> openEmojiPicker() );

        BACKSPACE.setOnClick( event -> {
        keySender.typeKey( SC_BACKSPACE );
        event.consume();
        } );
        DELETE.setOnClick( event -> {
        keySender.typeKey( SC_DELETE );
        event.consume();
        } );
        SPACE.setOnClick( event -> {
        if ( compactLayout && event.isSecondaryButtonDown() ) {
            keySender.typeKey( SC_BACKSPACE );
        }
        else if ( event.isPrimaryButtonDown() ) {
            keySender.typeKey( SC_SPACE );
        }
        event.consume();
        } );
        TAB.setOnClick( event -> {
        if ( ALT.isOn() ) {
            keySender.typeKeyKeepAlt( SC_TAB );
        }
        else {
            keySender.typeKey( SC_TAB );
        }
        event.consume();
        } );
        ENTER.setOnClick( event -> {
        if ( compactLayout && event.isSecondaryButtonDown() ) {
            keySender.typeKey( SC_DELETE );
        }
        else if ( event.isPrimaryButtonDown() ) {
            keySender.typeKey( SC_ENTER );
        }
        event.consume();
        } );

        NUMPAD_1.setOnClick( event -> keySender.typeNumKey( SC_NUMPAD_1 ) );
        NUMPAD_2.setOnClick( event -> keySender.typeNumKey( SC_NUMPAD_2 ) );
        NUMPAD_3.setOnClick( event -> keySender.typeNumKey( SC_NUMPAD_3 ) );
        NUMPAD_4.setOnClick( event -> keySender.typeNumKey( SC_NUMPAD_4 ) );
        NUMPAD_5.setOnClick( event -> {
        if ( event.isSecondaryButtonDown() ) {
            keySender.typeKey( SC_PRINTSCREEN );
        }
        else {
            keySender.typeNumKey( SC_NUMPAD_5 );
        }
        } );
        NUMPAD_6.setOnClick( event -> keySender.typeNumKey( SC_NUMPAD_6 ) );
        NUMPAD_7.setOnClick( event -> keySender.typeNumKey( SC_NUMPAD_7 ) );
        NUMPAD_8.setOnClick( event -> keySender.typeNumKey( SC_NUMPAD_8 ) );
        NUMPAD_9.setOnClick( event -> keySender.typeNumKey( SC_NUMPAD_9 ) );
        NUMPAD_0.setOnClick( event -> keySender.typeNumKey( SC_NUMPAD_0 ) );
        ESC.setOnClick( event -> keySender.typeKey( SC_ESCAPE ) );
    }

    public void openClipboardHistory() {
        if ( !LicenseManager.getInstance().isAllowed() ) {
            return;
        }
        keySender.typeShortcut( SC_V, SC_LWIN );
    }

    public void openEmojiPicker() {
        if ( !LicenseManager.getInstance().isAllowed() ) {
            return;
        }
        keySender.typeShortcut( SC_PERIOD, SC_LWIN );
    }
}
