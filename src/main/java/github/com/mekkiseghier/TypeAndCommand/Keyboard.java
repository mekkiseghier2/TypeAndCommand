package github.com.mekkiseghier.TypeAndCommand;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinReg;
import github.com.mekkiseghier.TypeAndCommand.bridge.BridgeEntryImporter;
import github.com.mekkiseghier.TypeAndCommand.bridge.BridgeRegistry;
import github.com.mekkiseghier.TypeAndCommand.bridge.TypeAndCommandHub;
import github.com.mekkiseghier.TypeAndCommand.bridge.TypeAndCommandInstaller;
import github.com.mekkiseghier.TypeAndCommand.bridge.CustomBridgeRecipe;
import github.com.mekkiseghier.TypeAndCommand.bridge.CustomBridgeRunner;
import github.com.mekkiseghier.TypeAndCommand.bridge.LocalBridgeManager;
import github.com.mekkiseghier.TypeAndCommand.core.App;
import github.com.mekkiseghier.TypeAndCommand.core.AppStorage;
import github.com.mekkiseghier.TypeAndCommand.core.CommandBar;
import github.com.mekkiseghier.TypeAndCommand.core.Gui;
import github.com.mekkiseghier.TypeAndCommand.core.SingleInstanceGuard;
import github.com.mekkiseghier.TypeAndCommand.input.Key;
import github.com.mekkiseghier.TypeAndCommand.input.KeyMap;
import github.com.mekkiseghier.TypeAndCommand.input.KeySender;
import github.com.mekkiseghier.TypeAndCommand.input.KeyboardLayout;
import github.com.mekkiseghier.TypeAndCommand.input.LayoutCache;
import github.com.mekkiseghier.TypeAndCommand.input.LayoutFlagMapper;
import github.com.mekkiseghier.TypeAndCommand.input.LayoutSwitcher;
import github.com.mekkiseghier.TypeAndCommand.input.LayoutWatcher;
import github.com.mekkiseghier.TypeAndCommand.licensing.LicenseManager;
import github.com.mekkiseghier.TypeAndCommand.tools.DiagramEditor;
import github.com.mekkiseghier.TypeAndCommand.tools.notepad.NotePad;
import github.com.mekkiseghier.TypeAndCommand.tools.ssv.SSV;
import github.com.mekkiseghier.TypeAndCommand.tools.timing.TimingTools;
import github.com.mekkiseghier.TypeAndCommand.ui.ResizableDraggable;
import github.com.mekkiseghier.TypeAndCommand.ui.dialogs.AboutDialog;
import github.com.mekkiseghier.TypeAndCommand.ui.dialogs.LicenseOverlayPane;
import github.com.mekkiseghier.TypeAndCommand.ui.dialogs.LicensesDialog;
import github.com.mekkiseghier.TypeAndCommand.util.AudioFX;
import github.com.mekkiseghier.TypeAndCommand.util.TextMeasurer;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.stage.PopupWindow;
import javafx.stage.Window;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.ImageCursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.awt.Desktop;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.event.InputEvent;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * TypeAndCommand application composition root and primary transparent overlay stage controller.
 */
public class Keyboard extends Application {
    private static final int KEYBOARD_WIDTH = 780;
    private static final int KEYBOARD_HEIGHT = 276;
    private static final double TOP_ROW_HEIGHT = 26;
    private static final double KEY_ROW_HEIGHT = 36;
    private static final int PASTE_SETTLE_MS = 150;
    private static final double KEYBOARD_SP = 3;
    private static final double KEYBOARD_R = 18;
    private static final double DEFAULT_SPACING = 0.5;
    private double keySpacing = DEFAULT_SPACING;
    private static final String NUM_TC = "#cbd5e1";
    private static final String NAV_TC = "#f1f5f9";
    private static final String FUN_TC = "#94a3b8";

    private double screenWidth;
    private double screenHeight;
    private Rectangle2D screenBounds;

    private static final String DEFAULT_OUTER_COLOR = "#05070a";
    private static final String DEFAULT_BUTTON_COLOR = "#1e2430";
    private static final String DEFAULT_TOOL_COLOR = "#1e2430";
    private static final String DEFAULT_RAINBOW_THEME = "dt-oled-rgb";
    private static final String DEFAULT_FILTER_ACTIVE_COLOR = "#bfff00";
    private static final String DEFAULT_FILTER_DESC_COLOR = "#67e8f9";
    private static final String DEFAULT_FILTER_NOMATCH_COLOR = "#ffd600";
    private static final String DEFAULT_FILTER_DESC_PREFIX = ".";
    private static final String STARTUP_REG_KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Run";
    private static final String STARTUP_REG_VALUE = "TypeAndCommand";
    private static final List<String> PRESET_TABS = List.of( "Dark Text", "Dark BG", "Glass" );
    private static final List<ThemePreset> THEME_PRESETS = List.of(
            // ==================== Dark BG (28) ====================
            new ThemePreset( "Obsidian Jewel", "#0b0e14", "#272e3d", "Dark BG", "db-obsidian-jewel" ),
            new ThemePreset( "Midnight Slate", "#171c26", "#3a4457", "Dark BG", "db-midnight-slate" ),
            new ThemePreset( "Nord Zones", "#242933", "#434c5e", "Dark BG", "db-nord-zones" ),
            new ThemePreset( "Catppuccin Mocha", "#1e1e2e", "#3e4259", "Dark BG", "db-mocha-zones" ),
            new ThemePreset( "Tokyo Night", "#1a1b26", "#353b54", "Dark BG", "db-tokyo-night" ),
            new ThemePreset( "Gruvbox Earth", "#282828", "#504945", "Dark BG", "db-gruvbox-zones" ),
            new ThemePreset( "Synthwave", "#1a1128", "#362857", "Dark BG", "db-synthwave-zones" ),
            new ThemePreset( "Dracula", "#21222c", "#44475a", "Dark BG", "db-dracula-zones" ),
            new ThemePreset( "Deep Forest", "#17221d", "#324a3f", "Dark BG", "db-forest-pine" ),
            new ThemePreset( "Frosted Dark (Glass)", "#1c222eb8", "#3b4252", "Dark BG", "db-frosted-dark" ),
            new ThemePreset( "Emerald Slate", "#111c1e", "#253336", "Dark BG", "db-emerald-slate" ),
            new ThemePreset( "Espresso Mocha", "#1f1815", "#3b2f2a", "Dark BG", "db-espresso-mocha" ),
            new ThemePreset( "Plum Velvet", "#1b1120", "#33223b", "Dark BG", "db-plum-velvet" ),
            new ThemePreset( "Steel Cobalt", "#141b26", "#2a3545", "Dark BG", "db-steel-cobalt" ),
            new ThemePreset( "Arctic Night", "#0e1721", "#1f2e3d", "Dark BG", "db-arctic-night" ),
            new ThemePreset( "Crimson Noir", "#1a1216", "#2e2428", "Dark BG", "db-crimson-noir" ),
            new ThemePreset( "Amber Carbon", "#181714", "#2d2c28", "Dark BG", "db-amber-carbon" ),
            new ThemePreset( "Abyssal Teal", "#0c181b", "#1a2f33", "Dark BG", "db-abyssal-teal" ),
            new ThemePreset( "Violet Dusk", "#161224", "#2b2540", "Dark BG", "db-violet-dusk" ),
            new ThemePreset( "Slate High Contrast", "#0d1014", "#21262e", "Dark BG", "db-slate-contrast" ),
            new ThemePreset( "Blender Dark", "#232323", "#3a3a3c", "Dark BG", "st-blender-dark" ),
            new ThemePreset( "VS Code Dark", "#1e1e1e", "#292c34", "Dark BG", "st-vscode-dark" ),
            new ThemePreset( "DaVinci Resolve", "#1b1c20", "#26282e", "Dark BG", "st-davinci-resolve" ),
            new ThemePreset( "Unreal Slate", "#1c1f24", "#252a33", "Dark BG", "st-unreal-slate" ),
            new ThemePreset( "Houdini Amber", "#1f1d1b", "#2c2927", "Dark BG", "st-houdini-amber" ),
            new ThemePreset( "JetBrains Dark", "#1e1f22", "#26282e", "Dark BG", "st-jetbrains-ui" ),
            new ThemePreset( "Figma Dark", "#1e1e1e", "#292929", "Dark BG", "st-figma-dark" ),
            new ThemePreset( "Adobe Charcoal", "#252525", "#2e2e30", "Dark BG", "st-adobe-charcoal" ),
            // ==================== Dark Text (32) ====================
            new ThemePreset( "Minimal Mono", "#1b1e24", "#262a33", "Dark Text", "st-minimal-mono" ),
            new ThemePreset( "Graphite Focus", "#1d2026", "#2c3038", "Dark Text", "st-graphite-focus" ),
            new ThemePreset( "Mono Emerald", "#1a1f1e", "#242b29", "Dark Text", "mm-mono-emerald" ),
            new ThemePreset( "Mono Amber", "#1d1b18", "#292622", "Dark Text", "mm-mono-amber" ),
            new ThemePreset( "Mono Coral", "#1e1a1c", "#2a2427", "Dark Text", "mm-mono-coral" ),
            new ThemePreset( "Mono Cobalt", "#181c24", "#222834", "Dark Text", "mm-mono-cobalt" ),
            new ThemePreset( "Mono Sage", "#1b1f1c", "#262c27", "Dark Text", "mm-mono-sage" ),
            new ThemePreset( "Mono Plum", "#1d1a24", "#282332", "Dark Text", "mm-mono-plum" ),
            new ThemePreset( "Mono Copper", "#1e1a17", "#2b2521", "Dark Text", "mm-mono-copper" ),
            new ThemePreset( "Mono Teal", "#171f21", "#212c30", "Dark Text", "mm-mono-teal" ),
            new ThemePreset( "Mono Rose", "#1f191d", "#2c2429", "Dark Text", "mm-mono-rose" ),
            new ThemePreset( "Mono Ice", "#191d22", "#242a32", "Dark Text", "mm-mono-ice" ),
            new ThemePreset( "Midnight Neon", "#12151c", "#252b38", "Dark Text", "dt-midnight-neon" ),
            new ThemePreset( "Dracula Spectrum", "#21222c", "#343746", "Dark Text", "dt-dracula-text" ),
            new ThemePreset( "Tokyo Night Text", "#1a1b26", "#2f354d", "Dark Text", "dt-tokyo-text" ),
            new ThemePreset( "Nord Aurora Text", "#2e3440", "#434c5e", "Dark Text", "dt-nord-text" ),
            new ThemePreset( "Catppuccin Text", "#1e1e2e", "#36384e", "Dark Text", "dt-mocha-text" ),
            new ThemePreset( "Gruvbox Text", "#282828", "#47423e", "Dark Text", "dt-gruvbox-text" ),
            new ThemePreset( "Aurora Borealis", "#0f1a22", "#223442", "Dark Text", "dt-aurora-text" ),
            new ThemePreset( "Synthwave Outrun", "#1b102b", "#2f1f4a", "Dark Text", "dt-synthwave-text" ),
            new ThemePreset( "OLED High Contrast", "#05070a", "#1e2430", "Dark Text", "dt-oled-rgb" ),
            new ThemePreset( "Frosted Dark Ink (Glass)", "#1c222eb8", "#384152", "Dark Text", "dt-frosted-dark-text" ),
            new ThemePreset( "Emerald Ink", "#101a1c", "#213032", "Dark Text", "dt-emerald-text" ),
            new ThemePreset( "Espresso Ink", "#1c1613", "#362b26", "Dark Text", "dt-espresso-text" ),
            new ThemePreset( "Plum Ink", "#19101f", "#302138", "Dark Text", "dt-plum-text" ),
            new ThemePreset( "Steel Ink", "#131a24", "#283242", "Dark Text", "dt-steel-text" ),
            new ThemePreset( "Arctic Ink", "#0d1620", "#1c2a38", "Dark Text", "dt-arctic-text" ),
            new ThemePreset( "Crimson Ink", "#181114", "#2c2226", "Dark Text", "dt-crimson-text" ),
            new ThemePreset( "Amber Ink", "#171612", "#2b2924", "Dark Text", "dt-amber-text" ),
            new ThemePreset( "Abyssal Ink", "#0b171a", "#182c30", "Dark Text", "dt-abyssal-text" ),
            new ThemePreset( "Violet Ink", "#151122", "#29223b", "Dark Text", "dt-violet-text" ),
            new ThemePreset( "Carbon Pastel Ink", "#121317", "#26282e", "Dark Text", "dt-carbon-pastel" ),
            // ==================== Glass (10) ====================
            new ThemePreset( "Obsidian Glass", "#141923b8", "#222936", "Glass", "gl-obsidian-glass" ),
            new ThemePreset( "Slate Glass", "#1a2230b8", "#262f40", "Glass", "gl-slate-glass" ),
            new ThemePreset( "Nord Glass", "#242b38b8", "#303a4a", "Glass", "gl-nord-glass" ),
            new ThemePreset( "Mocha Glass", "#1e1e2eb8", "#2e3045", "Glass", "gl-mocha-glass" ),
            new ThemePreset( "Emerald Glass", "#11211fb8", "#1c302e", "Glass", "gl-emerald-glass" ),
            new ThemePreset( "Violet Glass", "#1b162bb8", "#27203d", "Glass", "gl-violet-glass" ),
            new ThemePreset( "Abyssal Glass", "#0e1d22b8", "#1a2f36", "Glass", "gl-abyssal-glass" ),
            new ThemePreset( "Crimson Glass", "#201419b8", "#2e2026", "Glass", "gl-crimson-glass" ),
            new ThemePreset( "Amber Glass", "#1f1b14b8", "#2d261e", "Glass", "gl-amber-glass" ),
            new ThemePreset( "Smoked Quartz", "#212329b8", "#2a2d36", "Glass", "gl-smoked-quartz" )
    );

    private String outerColor = DEFAULT_OUTER_COLOR;
    private String buttonColor = DEFAULT_BUTTON_COLOR;
    private String rainbowTheme = DEFAULT_RAINBOW_THEME;
    private final EnumMap<KeyMap.KeyGroup, KeyMap.GroupStyle> customGroupStyles = new EnumMap<>( KeyMap.KeyGroup.class );
    private String activeThemeStyle = "";
    private volatile boolean launchAtStartup = true;
    private volatile boolean boldButtons = false;
    private volatile boolean boldEntries = false;
    private volatile boolean dropShadowsEnabled = false;
    private volatile boolean compactLayout = false;
    private static final int DEFAULT_HOLD_FADE_DELAY_MS = 180;
    private static final double DEFAULT_HOLD_FADE_OPACITY = 0.10;
    private volatile boolean fadeOnHoldEnabled = true;
    private volatile int fadeOnHoldDelayMs = DEFAULT_HOLD_FADE_DELAY_MS;
    private volatile double fadeOnHoldOpacity = DEFAULT_HOLD_FADE_OPACITY;
    private boolean syncingCompactLayout = false;
    private CheckBox compactLayoutCheckBox;
    private volatile int delayDurationMillis = 50;
    private volatile int pasteSettleMs = PASTE_SETTLE_MS;
    private String filterActiveColor = DEFAULT_FILTER_ACTIVE_COLOR;
    private String filterDescColor = DEFAULT_FILTER_DESC_COLOR;
    private String filterNoMatchColor = DEFAULT_FILTER_NOMATCH_COLOR;
    private volatile boolean filterDescEnabled = true;
    private volatile String filterDescPrefix = DEFAULT_FILTER_DESC_PREFIX;
    private volatile CommandBar.FilterMatchMode filterMatchMode = CommandBar.FilterMatchMode.SMART;
    private volatile boolean filterTypePrefixes = true;
    private volatile boolean filterCaseSensitive = false;
    private volatile boolean filterClearAfterRun = false;
    private volatile CommandBar.FilterSortMode filterSortMode = CommandBar.FilterSortMode.BEST_MATCH;
    private volatile CommandBar.FilterVisualStyle filterVisualStyle = CommandBar.FilterVisualStyle.GLOW;

    private final AtomicBoolean exiting = new AtomicBoolean( false );
    private boolean reorderingZ = false;
    private boolean kbFrontQueued = false;
    private boolean clampingKb = false;
    private Screen activeScreen;
    private ChangeListener<Number> activeScreenScaleListener;
    private Stage stage;
    private Scene scene;

    private final VBox keyboard = new VBox();
    private final Pane overlay = new Pane();
    private final javafx.scene.shape.Rectangle shadowBg =
            new javafx.scene.shape.Rectangle( KEYBOARD_WIDTH, KEYBOARD_HEIGHT );
    private final Pane kbp = new Pane( shadowBg, keyboard );
    private final Group globalPane = new Group( kbp );
    private HBox mainRow2;
    private HBox mainRow3;
    private HBox mainRow4;
    private HBox mainRow5;
    private HBox mainRow6;
    private final HBox container = new HBox( 10 );
    private final List<HBox> keyRows = new ArrayList<>();
    private final List<HBox> topKeyRows = new ArrayList<>();
    private VBox tableBox;
    private VBox tableNumBox;
    private final ComboBox<KeyboardLayout> layoutComboBox = new ComboBox<>();

    private final ObservableList<App> allApps = FXCollections.observableArrayList();
    private final ObjectProperty<App> activeAppProperty = new SimpleObjectProperty<>();
    private final ObjectProperty<Gui> guiProperty = new SimpleObjectProperty<>();
    private final BooleanProperty screenshotModeProperty = new SimpleBooleanProperty( false );
    private final BooleanProperty hostConnected = new SimpleBooleanProperty( false );
    private final StringProperty hostStatus = new SimpleStringProperty( "" );

    private final List<Node> visibleNodes = new ArrayList<>();
    private final ImageView imageViewBigFlag = new ImageView();
    private TranslateTransition translateFlagTransition;
    private ParallelTransition parallelFlagTransition;
    private static final double HOLD_FADE_OUT_MS = 200;
    private static final double HOLD_FADE_IN_MS = 140;
    private static final double FADE_CANCEL_MOVE_PX = 4.0;
    private final Map<Node, Double> savedFadeOpacities = new IdentityHashMap<>();
    private final Map<Node, FadeTransition> activeFadeTransitions = new IdentityHashMap<>();
    private PauseTransition globalFadeDelay;
    private boolean globalFadeHeld = false;
    private boolean globalFadeCancelledByMove = false;
    private double keyboardPressScreenX = 0;
    private double keyboardPressScreenY = 0;
    private FadeTransition fadeKeyboardMaxMin;
    private FadeTransition fadeKeyboardMinMax;
    private boolean draggingKeyboard = false;
    private boolean exitConfirmationOpen = false;

    private final TextMeasurer textMeasurer = new TextMeasurer();
    private Win32Bridge win32Bridge;
    private AudioFX audioFX;
    private Robot robot;
    private ExecutorService commandsExecutor;
    private KeySender keySender;
    private KeyMap keyMap;
    private LayoutFlagMapper flagMapper;
    private LayoutSwitcher layoutSwitcher;
    private LayoutWatcher layoutWatcher;

    private Path baseDir;
    private BridgeRegistry bridgeRegistry;
    private TypeAndCommandInstaller installer;
    private CustomBridgeRunner customBridgeRunner;
    private TypeAndCommandHub hub;
    private LocalBridgeManager localBridgeManager;
    private AppStorage appStorage;
    private BridgeEntryImporter entryImporter;
    private CommandBar commandBar;

    private SSV screenshotViewer;
    private TimingTools timeTools;
    private NotePad notePad;
    private DiagramEditor diagramEditor;
    private VBox settingsDialog;
    private Runnable syncSettingsPresetSelection = () -> {
    };
    private AboutDialog aboutDialog;
    private LicensesDialog licensesDialog;
    private LicenseOverlayPane licenseOverlayPane;

    private final Cursor customCursor = loadCursorOrDefault( "/cursor1.png" );
    private final EventHandler<ActionEvent> onLayoutSelected = e -> {
    KeyboardLayout selected = layoutComboBox.getValue();
    if ( selected != null && layoutSwitcher != null ) {
        keyMap.applyLayout( selected );
        layoutSwitcher.setForegroundWindowLayout( selected.getHkl() );
        layoutWatcher.markLayoutNotified( selected.getId() );
        playLangFlag( selected );
    }
    };

    private double initialX;
    private double initialY;

    private static SingleInstanceGuard singleInstanceGuard;

    public static void main( String[] args ) {
        Path lockDir = Path.of( System.getProperty( "user.home" ), ".typeandcommand" );
        singleInstanceGuard = SingleInstanceGuard.tryAcquire( lockDir );
        if ( singleInstanceGuard == null ) {
            return;
        }
        try {
            launch( args );
        }
        finally {
            if ( singleInstanceGuard != null ) {
                singleInstanceGuard.release();
                singleInstanceGuard = null;
            }
        }
    }

    @Override
    public void start( Stage primaryStage ) {
        this.stage = primaryStage;
        if ( singleInstanceGuard != null ) {
            singleInstanceGuard.setOnWakeRequested( () -> Platform.runLater( () -> {
            if ( stage.isIconified() ) {
                stage.setIconified( false );
            }
            if ( !stage.isShowing() ) {
                stage.show();
            }
            stage.toFront();
            } ) );
        }

        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        Rectangle2D screenRect = Screen.getPrimary().getBounds();
        this.screenBounds = bounds;
        this.screenWidth = screenRect.getWidth();
        this.screenHeight = screenRect.getHeight();

        this.win32Bridge = new Win32Bridge();
        this.win32Bridge.captureInitialForeground();
        Utils.registerDialogZOrderGuard(
                suspended -> {
                if ( win32Bridge != null ) {
                    win32Bridge.setZOrderSuspended( suspended );
                    if ( !suspended && stage != null && stage.isShowing() && !stage.isIconified() ) {
                        win32Bridge.enforceZOrder();
                    }
                }
                },
                title -> {
                if ( win32Bridge != null && title != null && !title.isBlank() ) {
                    win32Bridge.bringOwnWindowAboveKeyboard( title );
                }
                }
        );

        this.audioFX = new AudioFX();
        try {
            this.robot = new Robot();
        }
        catch ( Exception e ) {
            throw new RuntimeException( e );
        }

        this.commandsExecutor = Executors.newSingleThreadExecutor( r -> {
        Thread t = new Thread( r, "typeandcommand-commands" );
        t.setDaemon( true );
        return t;
        } );

        this.keySender = new KeySender( win32Bridge );
        this.keyMap = new KeyMap( keySender, audioFX, robot );
        LayoutCache layoutCache = new LayoutCache( keySender );
        this.flagMapper = new LayoutFlagMapper();
        this.layoutSwitcher = new LayoutSwitcher( win32Bridge );
        this.layoutWatcher = new LayoutWatcher( win32Bridge, keySender, layoutCache, flagMapper );

        this.baseDir = Path.of( System.getProperty( "user.home" ), ".typeandcommand" );
        this.bridgeRegistry = new BridgeRegistry();
        this.installer = new TypeAndCommandInstaller( baseDir, bridgeRegistry );
        this.customBridgeRunner = new CustomBridgeRunner( installer, activeAppProperty );
        this.installer.setCustomBridgeRunner( customBridgeRunner );
        this.hub = new TypeAndCommandHub( this::resolveApp, baseDir );
        this.hub.setConnectionValidator( exePath -> {
        App probe = new App( exePath, List.of() );
        if ( !installer.isSupported( probe ) ) {
            return true;
        }
        if ( installer.isInstalled( probe ) || installer.isCustomBridgeInstalled( probe ) ) {
            return true;
        }
        String canonical = installer.canonicalName( probe );
        for ( CustomBridgeRecipe recipe : CustomBridgeRecipe.loadAll( baseDir ) ) {
            if ( recipe.enabled && canonical.equalsIgnoreCase( installer.canonicalName( recipe.appName ) ) ) {
                return true;
            }
        }
        return false;
        } );
        this.localBridgeManager = new LocalBridgeManager( baseDir );
        this.appStorage = new AppStorage( allApps, activeAppProperty, guiProperty, baseDir, this::resolveApp );
        this.entryImporter = new BridgeEntryImporter( win32Bridge, installer, appStorage, guiProperty );

        try {
            installer.ensureCoreFiles();
            loadSettings();
            appStorage.load();
            appStorage.enableAutoSave();
            hub.start();
        }
        catch ( Exception e ) {
            throw new RuntimeException( e );
        }

        customBridgeRunner.start();
        localBridgeManager.start();

        buildKeyboardLayout( primaryStage );
        scene.setFill( Color.TRANSPARENT );
        applyThemeStyles();

        hub.setOnChange( () -> Platform.runLater( () -> commandBar.refreshBridgeStatus() ) );
        commandBar.updateCrownIcon();

        addHandlers();
        Utils.registerKeyboardKeepFront( globalPane, this::ensureKeyboardInFront );
        globalPane.getChildren().addListener( (javafx.collections.ListChangeListener<Node>) c -> {
        if ( !reorderingZ && !kbFrontQueued ) {
            kbFrontQueued = true;
            Platform.runLater( () -> {
            kbFrontQueued = false;
            ensureKeyboardInFront();
            } );
        }
        } );
        scene.setCursor( customCursor );
        primaryStage.setScene( scene );
        primaryStage.setTitle( "Type & Command" );
        keyMap.setCompactLayout( compactLayout );
        keyMap.styleKeys( KEYBOARD_WIDTH, NUM_TC, NAV_TC, FUN_TC );
        primaryStage.initStyle( StageStyle.TRANSPARENT );
        fitStageToVisualBounds( primaryStage );
        primaryStage.setAlwaysOnTop( true );
        setupShadowBg();
        keepInFrame( kbp, primaryStage, 20 );

        keyMap.configureDisablers();
        keyMap.NUMLOCK.onProperty.addListener( ( obs, o, n ) -> Platform.runLater( keyMap::switchPrimarySecondary ) );
        keyMap.SHIFT.onProperty.addListener( ( obs, o, n ) -> Platform.runLater( keyMap::switchPrimarySecondary ) );
        keyMap.RSHIFT.onProperty.addListener( ( obs, o, n ) -> Platform.runLater( keyMap::switchPrimarySecondary ) );
        keyMap.CAPSLOCK.onProperty.addListener( ( obs, o, n ) -> Platform.runLater( keyMap::switchPrimarySecondary ) );
        keyMap.layoutModeBtn.setOnExternaly( compactLayout );
        keyMap.layoutModeBtn.onProperty.addListener( ( obs, o, n ) -> {
        if ( !syncingCompactLayout ) {
            setCompactLayoutMode( n );
        }
        } );

        primaryStage.show();
        Platform.runLater( () -> fitStageToVisualBounds( primaryStage ) );

        this.timeTools = new TimingTools(
                globalPane, win32Bridge, audioFX, keyMap.timeBtn, baseDir.resolve( "timing_tools.dat" )
        );
        this.screenshotViewer = new SSV(
                primaryStage, globalPane, kbp, win32Bridge, audioFX, textMeasurer, robot,
                screenshotModeProperty, keyMap.ssvBtn, baseDir.resolve( "ssv" )
        );
        this.notePad = new NotePad(
                globalPane, win32Bridge, keyMap.notePadBtn, audioFX, baseDir.resolve( "notepad_doc.dat" )
        );
        this.diagramEditor = new DiagramEditor(
                globalPane, win32Bridge, keyMap.diagramBtn, audioFX, baseDir.resolve( "diagram_doc.dat" )
        );
        this.settingsDialog = buildSettingsDialog();
        this.aboutDialog = new AboutDialog(
                globalPane,
                audioFX,
                () -> keyMap.aboutBtn.setOnExternaly( false ),
                () -> {
                keyMap.aboutBtn.setOnExternaly( false );
                keyMap.licensesBtn.setOnExternaly( true );
                },
                url -> getHostServices().showDocument( url )
        );
        this.licensesDialog = new LicensesDialog(
                globalPane,
                audioFX,
                () -> keyMap.licensesBtn.setOnExternaly( false ),
                url -> getHostServices().showDocument( url )
        );
        this.licenseOverlayPane = new LicenseOverlayPane( globalPane, this::exitApp );
        if ( !customGroupStyles.isEmpty() ) {
            applyThemeStyles();
            String baseToolHex = buttonColor.isEmpty() ? DEFAULT_BUTTON_COLOR : buttonColor;
            keyMap.applyGroupStyles(
                    customGroupStyles,
                    KeyMap.getRainbowModOnHex( rainbowTheme ),
                    KeyMap.getRainbowLockOnHex( rainbowTheme ),
                    baseToolHex
            );
            applyToolButtonsColors( liftToolBaseColor( Color.web( baseToolHex ) ) );
        }
        else if ( rainbowTheme != null && !rainbowTheme.isEmpty() ) {
            if ( !applyRainbowTheme( rainbowTheme ) ) {
                rainbowTheme = DEFAULT_RAINBOW_THEME;
                outerColor = DEFAULT_OUTER_COLOR;
                buttonColor = DEFAULT_BUTTON_COLOR;
                applyRainbowTheme( rainbowTheme );
            }
        }
        else if ( !buttonColor.isEmpty() ) {
            try {
                applyButtonColor( Color.web( buttonColor ) );
            }
            catch ( Exception ignored ) {
                buttonColor = "";
            }
        }
        try {
            screenshotViewer.setThemeShellColor( Color.web( outerColor ) );
        }
        catch ( Exception ignored ) {
        }
        Window.getWindows().addListener( (ListChangeListener<Window>) ch -> {
        while ( ch.next() ) {
            if ( ch.wasAdded() ) {
                for ( Window w : ch.getAddedSubList() ) {
                    applyThemeToWindow( w );
                }
            }
        }
        } );
        applyKeysFontWeight( boldButtons );
        applyEntriesFontWeight( boldEntries );
        applyDropShadows( dropShadowsEnabled );
        applyGlobalFadeEnabled( fadeOnHoldEnabled );
        applyFilterConfig();

        keyMap.ssvBtn.onProperty.addListener( ( obs, o, n ) -> {
        screenshotViewer.setVisible( n );
        if ( n ) {
            screenshotViewer.toFront();
            ensureKeyboardInFront();
        }
        } );
        keyMap.notePadBtn.onProperty.addListener( ( obs, o, n ) -> {
        notePad.setVisible( n );
        if ( n ) {
            notePad.toFront();
            ensureKeyboardInFront();
        }
        } );
        keyMap.diagramBtn.onProperty.addListener( ( obs, o, n ) -> {
        diagramEditor.setVisible( n );
        if ( n ) {
            diagramEditor.toFront();
            ensureKeyboardInFront();
        }
        } );
        keyMap.timeBtn.onProperty.addListener( ( obs, o, n ) -> {
        timeTools.setVisible( n );
        if ( n ) {
            timeTools.toFront();
            ensureKeyboardInFront();
        }
        } );
        keyMap.settingsBtn.onProperty.addListener( ( obs, o, n ) -> {
        if ( n ) {
            syncSettingsPresetSelection.run();
            Utils.showAboveAnchor( settingsDialog, kbp, -20 );
            settingsDialog.toFront();
        }
        else {
            settingsDialog.setVisible( false );
        }
        } );
        keyMap.licensesBtn.onProperty.addListener( ( obs, o, n ) -> {
        if ( n ) {
            Utils.showAboveAnchor( licensesDialog, kbp, -20 );
        }
        else {
            licensesDialog.setVisible( false );
        }
        } );
        keyMap.aboutBtn.onProperty.addListener( ( obs, o, n ) -> {
        if ( n ) {
            Utils.showAboveAnchor( aboutDialog, kbp, -20 );
        }
        else {
            aboutDialog.setVisible( false );
        }
        } );
        keyMap.helpBtn.onProperty.addListener( ( obs, o, n ) -> {
        if ( n ) {
            openHelpDocument();
            Platform.runLater( () -> keyMap.helpBtn.setOnExternaly( false ) );
        }
        } );

        addBindings();
        pickGui( win32Bridge.getUnderlayingHwnd() );
        setupFading();

        win32Bridge.attachWindow( primaryStage.getTitle() );
        win32Bridge.setPeriodicUiCheck( this::syncVisualBoundsIfChanged );
        bindScreenBoundsListeners( primaryStage );
        primaryStage.iconifiedProperty().addListener( ( obs, wasIconified, isIconified ) -> {
        if ( isIconified ) {
            if ( screenshotViewer != null ) {
                screenshotViewer.suspendOverlayForMinimize();
            }
            keyMap.pin.setVisible( false );
        }
        else {
            Platform.runLater( () -> {
            fitStageToVisualBounds( primaryStage );
            win32Bridge.setTopMost( win32Bridge.getKbHwnd() );
            win32Bridge.enforceZOrder();
            if ( screenshotViewer != null ) {
                screenshotViewer.resumeOverlayAfterRestore();
            }
            WinDef.HWND pinned = win32Bridge.pinnedHwndProperty().getValue();
            if ( pinned != null ) {
                win32Bridge.resetLastPinnedRect();
                win32Bridge.updateOverlayPosition( pinned, keyMap.pin, screenBounds );
            }
            } );
        }
        } );
        win32Bridge.startMonitoring(
                keyMap,
                commandBar::updateFilterStyle,
                () -> {
                WinDef.HWND pinned = win32Bridge.pinnedHwndProperty().getValue();
                if ( pinned != null ) {
                    win32Bridge.updateOverlayPosition( pinned, keyMap.pin, screenBounds );
                }
                }
        );

        LicenseManager.getInstance().startMonitoring( () -> {
        WinDef.HWND hwnd = win32Bridge.getKbHwnd();
        return hwnd != null ? Pointer.nativeValue( hwnd.getPointer() ) : 0L;
        } );

        setupImageViewBigFlag();
        hookLangSetups();
        createOverlay();
        Platform.runLater( this::recenterKeyboard );
    }

    private void buildKeyboardLayout( Stage primaryStage ) {
        VBox toolsColumn = new VBox(
                2,
                keyMap.pinButton,
                keyMap.clipboardBtn,
                keyMap.ssvBtn,
                keyMap.notePadBtn,
                keyMap.diagramBtn,
                keyMap.timeBtn,
                keyMap.settingsBtn,
                keyMap.infoMenuBtn
        );
        for ( Node node : toolsColumn.getChildren() ) {
            if ( node instanceof Key railKey ) {
                railKey.radius = 50;
                if ( !railKey.getStyleClass().contains( "key-round" ) ) {
                    railKey.getStyleClass().add( "key-round" );
                }
                railKey.setMinSize( 25, 25 );
                railKey.setPrefSize( 25, 25 );
                railKey.setMaxSize( 25, 25 );
                railKey.centerPrimary();
                if ( railKey.primaryLabel.getGraphic() instanceof FontIcon fi ) {
                    fi.setIconSize( 12 );
                }
                else if ( railKey.primaryLabel.getGraphic() != null ) {
                    railKey.primaryLabel.getGraphic().setScaleX( 1.1 );
                    railKey.primaryLabel.getGraphic().setScaleY( 1.1 );
                }
            }
        }
        toolsColumn.setFillWidth( false );
        toolsColumn.setAlignment( Pos.CENTER );
        toolsColumn.setMinWidth( 34 );
        toolsColumn.setPrefWidth( 36 );
        toolsColumn.setMaxWidth( 36 );
        toolsColumn.setMaxHeight( Double.MAX_VALUE );
        HBox.setHgrow( toolsColumn, Priority.NEVER );
        toolsColumn.getStyleClass().addAll( "kb-block-tray", "kb-tools-rail" );

        HBox row1 = createRow(
                TOP_ROW_HEIGHT,
                keyMap.ESC, keyMap.F1, keyMap.F2, keyMap.F3, keyMap.F4, keyMap.F5,
                keyMap.F6, keyMap.F7, keyMap.F8, keyMap.F9, keyMap.F10, keyMap.F11, keyMap.F12
        );
        HBox row2 = createRow( KEY_ROW_HEIGHT );
        HBox row3 = createRow( KEY_ROW_HEIGHT );
        HBox row4 = createRow( KEY_ROW_HEIGHT );
        HBox row5 = createRow( KEY_ROW_HEIGHT );
        HBox row6 = createRow( KEY_ROW_HEIGHT );
        this.mainRow2 = row2;
        this.mainRow3 = row3;
        this.mainRow4 = row4;
        this.mainRow5 = row5;
        this.mainRow6 = row6;
        populateMainRows( compactLayout );
        keyMap.modifiers.forEach( key -> key.setSwitch_Key( true ) );

        HBox r1 = createRow( TOP_ROW_HEIGHT, layoutComboBox, keyMap.NUMLOCK );
        r1.setSpacing( Math.max( keySpacing, 3 ) );
        topKeyRows.clear();
        topKeyRows.addAll( List.of( row1, r1 ) );
        double topBottomPad = Math.max( keySpacing * 1.9, 4.5 );
        for ( HBox row : topKeyRows ) {
            double totalTopRowH = TOP_ROW_HEIGHT + topBottomPad;
            for ( Node n : row.getChildren() ) {
                if ( n instanceof Region r ) {
                    r.setMinHeight( TOP_ROW_HEIGHT );
                    r.setPrefHeight( TOP_ROW_HEIGHT );
                    r.setMaxHeight( TOP_ROW_HEIGHT );
                }
            }
            row.setMinHeight( totalTopRowH );
            row.setPrefHeight( totalTopRowH );
            row.setMaxHeight( totalTopRowH );
            row.setPadding( new Insets( 0, 0, topBottomPad, 0 ) );
            VBox.setVgrow( row, Priority.NEVER );
        }

        HBox r2 = createRow( KEY_ROW_HEIGHT, keyMap.NUMPAD_7, keyMap.NUMPAD_8, keyMap.NUMPAD_9, keyMap.DIVIDE );
        HBox r3 = createRow( KEY_ROW_HEIGHT, keyMap.NUMPAD_4, keyMap.NUMPAD_5, keyMap.NUMPAD_6, keyMap.MULTIPLY );
        HBox r4 = createRow( KEY_ROW_HEIGHT, keyMap.NUMPAD_1, keyMap.NUMPAD_2, keyMap.NUMPAD_3, keyMap.SUBTRACT );
        HBox r5 = createRow( KEY_ROW_HEIGHT, keyMap.NUMPAD_0, keyMap.UP, keyMap.DECIMAL, keyMap.ADD );
        HBox r6 = createRow( KEY_ROW_HEIGHT, keyMap.LEFT, keyMap.DOWN, keyMap.RIGHT, keyMap.NUMPAD_ENTER );

        keyRows.clear();
        keyRows.addAll( List.of( row1, row2, row3, row4, row5, row6, r1, r2, r3, r4, r5, r6 ) );

        VBox table = new VBox( keySpacing, row1, row2, row3, row4, row5, row6 );
        VBox tableNum = new VBox( keySpacing, r1, r2, r3, r4, r5, r6 );
        table.getStyleClass().add( "kb-block-tray" );
        tableNum.getStyleClass().add( "kb-block-tray" );
        this.tableBox = table;
        this.tableNumBox = tableNum;
        for ( VBox t : List.of( table, tableNum ) ) {
            t.setFillWidth( true );
            t.setAlignment( Pos.TOP_CENTER );
            t.setMaxWidth( Double.MAX_VALUE );
            t.setMaxHeight( Double.MAX_VALUE );
            HBox.setHgrow( t, Priority.ALWAYS );
        }
        table.setPrefWidth( KEYBOARD_WIDTH * 13.0 / 18 );
        tableNum.setPrefWidth( KEYBOARD_WIDTH * 4.0 / 18 );
        container.setAlignment( Pos.CENTER );
        container.setSpacing( Math.max( keySpacing * 1.2, 3.5 ) );
        container.getChildren().addAll( table, tableNum, toolsColumn );

        keyboard.setOnScroll( event -> {
        audioFX.play( AudioFX.Effect.HOVER, 1 );
        double multiplier = 1.05;
        double factor = event.getDeltaY() > 0 ? multiplier : 1 / multiplier;
        Utils.scaleOnPoint( kbp, factor, event.getSceneX(), event.getSceneY() );
        event.consume();
        } );

        keyMap.setKeyTyping();

        this.scene = new Scene( globalPane );
        this.commandBar = new CommandBar(
                primaryStage,
                globalPane,
                kbp,
                keyboard,
                container,
                scene,
                KEYBOARD_HEIGHT,
                activeAppProperty,
                guiProperty,
                hostConnected,
                hostStatus,
                this::resolveApp,
                win32Bridge,
                keySender,
                keyMap,
                audioFX,
                textMeasurer,
                hub,
                installer,
                customBridgeRunner,
                entryImporter,
                commandsExecutor,
                robot,
                () -> delayDurationMillis,
                () -> pasteSettleMs,
                () -> Platform.runLater( () -> showExitConfirmation( primaryStage ) )
        );

        keyboard.getChildren().addAll( commandBar.kbBar, container );

        keyboard.getStyleClass().add( "kb-keyboard" );
        keyboard.setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        keyboard.setPrefSize( KEYBOARD_WIDTH, KEYBOARD_HEIGHT );
        keyboard.setAlignment( Pos.CENTER );
        keyboard.setSpacing( KEYBOARD_SP );

        recenterKeyboard();

        overlay.setPrefSize( screenBounds.getWidth(), screenBounds.getHeight() );
        overlay.setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        overlay.setBackground( Background.EMPTY );

        URL cssUrl = getClass().getResource( "style.css" );
        if ( cssUrl != null ) {
            scene.getStylesheets().add( cssUrl.toExternalForm() );
        }
        addStageIcons(
                primaryStage,
                "/icons/icon-16.png", "/icons/icon-24.png", "/icons/icon-32.png", "/icons/icon-48.png",
                "/icons/icon-64.png", "/icons/icon-128.png", "/icons/icon-256.png", "/icons/icon-512.png"
        );

        fitStageToVisualBounds( primaryStage );
    }

    private VBox buildSettingsDialog() {
        Key closeKey = new Key( FontIcon.of( FontAwesomeSolid.TIMES, 12, Color.web( "#f8fafc" ) ), false, "Close" );
        closeKey.setAudioFX( audioFX );
        closeKey.getStyleClass().add( "kb-exit-key" );
        closeKey.setOnClick( e -> keyMap.settingsBtn.setOnExternaly( false ) );

        Label titleLabel = new Label( "Settings" );
        titleLabel.getStyleClass().add( "kb-entry-title" );
        Utils.makeWrapOnlyVertically( titleLabel );
        HBox.setHgrow( titleLabel, Priority.ALWAYS );
        titleLabel.setAlignment( Pos.CENTER_LEFT );
        titleLabel.setMouseTransparent( true );

        HBox topBar = new HBox( 8, titleLabel, closeKey );
        topBar.setAlignment( Pos.CENTER_LEFT );

        CheckBox launchAtStartupToggle = new CheckBox( "Launch at Startup" );
        launchAtStartupToggle.setMinWidth( Region.USE_PREF_SIZE );
        launchAtStartupToggle.setMaxWidth( Double.MAX_VALUE );
        launchAtStartupToggle.setSelected( isLaunchAtStartupEnabled() );
        launchAtStartupToggle.setFocusTraversable( false );
        if ( isWindows() && resolveStartupCommand() == null ) {
            launchAtStartupToggle.setTooltip( new Tooltip( "Applies when running from the installed app or executable." ) );
        }
        launchAtStartupToggle.selectedProperty().addListener( ( o, was, on ) -> {
        audioFX.play( AudioFX.Effect.CLICK );
        launchAtStartup = on;
        setLaunchAtStartup( on );
        saveSettings();
        } );

        CheckBox soundToggle = new CheckBox( "Enable Sound Effects" );
        soundToggle.setMinWidth( Region.USE_PREF_SIZE );
        soundToggle.setMaxWidth( Double.MAX_VALUE );
        soundToggle.setSelected( audioFX.isEnabled() );
        soundToggle.setFocusTraversable( false );
        soundToggle.selectedProperty().addListener( ( o, was, on ) -> {
        audioFX.setEnabled( on );
        if ( on ) {
            audioFX.play( AudioFX.Effect.CLICK );
        }
        saveSettings();
        } );

        CheckBox boldKeysToggle = new CheckBox( "Bold Key Labels" );
        boldKeysToggle.setMinWidth( Region.USE_PREF_SIZE );
        boldKeysToggle.setMaxWidth( Double.MAX_VALUE );
        boldKeysToggle.setSelected( boldButtons );
        boldKeysToggle.setFocusTraversable( false );
        boldKeysToggle.setTooltip( new Tooltip( "Bold labels on keyboard keys (Navigators, Modifiers, and Deletes always keep bold primary text)." ) );
        boldKeysToggle.selectedProperty().addListener( ( o, was, on ) -> {
        audioFX.play( AudioFX.Effect.CLICK );
        boldButtons = on;
        applyKeysFontWeight( on );
        saveSettings();
        } );

        CheckBox boldEntriesToggle = new CheckBox( "Bold Entry Labels" );
        boldEntriesToggle.setMinWidth( Region.USE_PREF_SIZE );
        boldEntriesToggle.setMaxWidth( Double.MAX_VALUE );
        boldEntriesToggle.setSelected( boldEntries );
        boldEntriesToggle.setFocusTraversable( false );
        boldEntriesToggle.setTooltip( new Tooltip( "Bold labels on Command Bar entry buttons and overflow menu items." ) );
        boldEntriesToggle.selectedProperty().addListener( ( o, was, on ) -> {
        audioFX.play( AudioFX.Effect.CLICK );
        boldEntries = on;
        applyEntriesFontWeight( on );
        saveSettings();
        } );

        CheckBox dropShadowsToggle = new CheckBox( "Enable Drop Shadows" );
        dropShadowsToggle.setMinWidth( Region.USE_PREF_SIZE );
        dropShadowsToggle.setMaxWidth( Double.MAX_VALUE );
        dropShadowsToggle.setSelected( dropShadowsEnabled );
        dropShadowsToggle.setFocusTraversable( false );
        dropShadowsToggle.setTooltip( new Tooltip( "Disable to improve performance on slower PCs or integrated graphics." ) );
        dropShadowsToggle.selectedProperty().addListener( ( o, was, on ) -> {
        audioFX.play( AudioFX.Effect.CLICK );
        dropShadowsEnabled = on;
        applyDropShadows( on );
        saveSettings();
        } );

        CheckBox compactLayoutToggle = new CheckBox( "Compact Layout" );
        this.compactLayoutCheckBox = compactLayoutToggle;
        compactLayoutToggle.setMinWidth( Region.USE_PREF_SIZE );
        compactLayoutToggle.setMaxWidth( Double.MAX_VALUE );
        compactLayoutToggle.setSelected( compactLayout );
        compactLayoutToggle.setFocusTraversable( false );
        compactLayoutToggle.setTooltip( new Tooltip(
                "Hides dedicated Backspace, Delete, Menu, and right modifiers.\n"
                + "Restores right-click Backspace on Space, Delete on Enter, Undo/Redo on arrows, and right-click modifiers."
        ) );
        compactLayoutToggle.selectedProperty().addListener( ( o, was, on ) -> {
        if ( !syncingCompactLayout ) {
            audioFX.play( AudioFX.Effect.CLICK );
            setCompactLayoutMode( on );
        }
        } );

        CheckBox fadeOnHoldToggle = new CheckBox( "Fade on Hold Press" );
        fadeOnHoldToggle.setMinWidth( Region.USE_PREF_SIZE );
        fadeOnHoldToggle.setMaxWidth( Double.MAX_VALUE );
        fadeOnHoldToggle.setSelected( fadeOnHoldEnabled );
        fadeOnHoldToggle.setFocusTraversable( false );
        fadeOnHoldToggle.setTooltip( new Tooltip(
                "Hold left mouse button on the keyboard or any pane/dialog header to fade everything and see behind it."
        ) );

        Slider fadeOpacitySlider = new Slider( 0, 90, Math.round( fadeOnHoldOpacity * 100.0 ) );
        fadeOpacitySlider.getStyleClass().add( "kb-settings-slider" );
        fadeOpacitySlider.setFocusTraversable( false );
        fadeOpacitySlider.setMinWidth( 135 );
        fadeOpacitySlider.setPrefWidth( 135 );
        fadeOpacitySlider.setMaxWidth( 135 );
        GridPane.setHgrow( fadeOpacitySlider, Priority.NEVER );
        GridPane.setFillWidth( fadeOpacitySlider, false );
        Label fadeOpacityValue = new Label( Math.round( fadeOpacitySlider.getValue() ) + "%" );
        fadeOpacityValue.setMinWidth( 50 );
        bindSliderTrackFill( fadeOpacitySlider );
        boolean[] resettingFade = { false };
        fadeOpacitySlider.valueProperty().addListener( ( o, ov, nv ) -> {
        int pct = (int) ( Math.round( nv.doubleValue() / 5.0 ) * 5 );
        fadeOnHoldOpacity = Math.clamp( pct / 100.0, 0.0, 0.90 );
        fadeOpacityValue.setText( pct + "%" );
        } );
        fadeOpacitySlider.valueChangingProperty().addListener( ( o, was, is ) -> {
        if ( !is && !resettingFade[ 0 ] ) {
            saveSettings();
        }
        } );
        fadeOpacitySlider.setOnMouseReleased( e -> {
        if ( !resettingFade[ 0 ] ) {
            saveSettings();
        }
        } );

        Slider fadeDelaySlider = new Slider( 0, 1000, fadeOnHoldDelayMs );
        fadeDelaySlider.getStyleClass().add( "kb-settings-slider" );
        fadeDelaySlider.setFocusTraversable( false );
        fadeDelaySlider.setMinWidth( 135 );
        fadeDelaySlider.setPrefWidth( 135 );
        fadeDelaySlider.setMaxWidth( 135 );
        GridPane.setHgrow( fadeDelaySlider, Priority.NEVER );
        GridPane.setFillWidth( fadeDelaySlider, false );
        Label fadeDelayValue = new Label( fadeOnHoldDelayMs + " ms" );
        fadeDelayValue.setMinWidth( 50 );
        bindSliderTrackFill( fadeDelaySlider );
        fadeDelaySlider.valueProperty().addListener( ( o, ov, nv ) -> {
        int ms = (int) ( Math.round( nv.doubleValue() / 10.0 ) * 10 );
        ms = Math.clamp( ms, 0, 1000 );
        fadeOnHoldDelayMs = ms;
        fadeDelayValue.setText( ms + " ms" );
        if ( globalFadeDelay != null ) {
            globalFadeDelay.setDuration( Duration.millis( ms ) );
        }
        } );
        fadeDelaySlider.valueChangingProperty().addListener( ( o, was, is ) -> {
        if ( !is && !resettingFade[ 0 ] ) {
            saveSettings();
        }
        } );
        fadeDelaySlider.setOnMouseReleased( e -> {
        if ( !resettingFade[ 0 ] ) {
            saveSettings();
        }
        } );

        Slider volumeSlider = new Slider( 0, 100, audioFX.getMasterVolume() * 100 );
        volumeSlider.getStyleClass().add( "kb-settings-slider" );
        volumeSlider.setFocusTraversable( false );
        volumeSlider.setMinWidth( 135 );
        volumeSlider.setPrefWidth( 135 );
        volumeSlider.setMaxWidth( 135 );
        GridPane.setHgrow( volumeSlider, Priority.NEVER );
        GridPane.setFillWidth( volumeSlider, false );
        Label volumeValue = new Label( Math.round( volumeSlider.getValue() ) + "%" );
        volumeValue.setMinWidth( 44 );
        bindSliderTrackFill( volumeSlider );
        volumeSlider.valueProperty().addListener( ( o, ov, nv ) -> {
        double v = nv.doubleValue();
        audioFX.setMasterVolume( v / 100.0 );
        volumeValue.setText( Math.round( v ) + "%" );
        } );
        volumeSlider.valueChangingProperty().addListener( ( o, was, is ) -> {
        if ( !is ) {
            saveSettings();
        }
        } );

        Slider delaySlider = new Slider( 10, 200, delayDurationMillis );
        delaySlider.getStyleClass().add( "kb-settings-slider" );
        delaySlider.setFocusTraversable( false );
        delaySlider.setMinWidth( 135 );
        delaySlider.setPrefWidth( 135 );
        delaySlider.setMaxWidth( 135 );
        GridPane.setHgrow( delaySlider, Priority.NEVER );
        GridPane.setFillWidth( delaySlider, false );
        Label delayValue = new Label( delayDurationMillis + " ms" );
        delayValue.setMinWidth( 50 );
        bindSliderTrackFill( delaySlider );
        delaySlider.valueProperty().addListener( ( o, ov, nv ) -> {
        int ms = (int) Math.round( nv.doubleValue() );
        delayDurationMillis = ms;
        delayValue.setText( ms + " ms" );
        } );
        delaySlider.valueChangingProperty().addListener( ( o, was, is ) -> {
        if ( !is ) {
            saveSettings();
        }
        } );

        Slider settleSlider = new Slider( 50, 400, pasteSettleMs );
        settleSlider.getStyleClass().add( "kb-settings-slider" );
        settleSlider.setFocusTraversable( false );
        settleSlider.setMinWidth( 135 );
        settleSlider.setPrefWidth( 135 );
        settleSlider.setMaxWidth( 135 );
        GridPane.setHgrow( settleSlider, Priority.NEVER );
        GridPane.setFillWidth( settleSlider, false );
        Label settleValue = new Label( pasteSettleMs + " ms" );
        settleValue.setMinWidth( 50 );
        bindSliderTrackFill( settleSlider );
        settleSlider.valueProperty().addListener( ( o, ov, nv ) -> {
        int ms = (int) Math.round( nv.doubleValue() );
        pasteSettleMs = ms;
        settleValue.setText( ms + " ms" );
        } );
        settleSlider.valueChangingProperty().addListener( ( o, was, is ) -> {
        if ( !is ) {
            saveSettings();
        }
        } );

        Slider spacingSlider = new Slider( 0, 4, Math.clamp( keySpacing, 0.0, 4.0 ) );
        spacingSlider.getStyleClass().add( "kb-settings-slider" );
        spacingSlider.setFocusTraversable( false );
        spacingSlider.setMinWidth( 135 );
        spacingSlider.setPrefWidth( 135 );
        spacingSlider.setMaxWidth( 135 );
        GridPane.setHgrow( spacingSlider, Priority.NEVER );
        GridPane.setFillWidth( spacingSlider, false );
        Label spacingValue = new Label( String.format( java.util.Locale.ROOT, "%.1f px", keySpacing ) );
        spacingValue.setMinWidth( 50 );
        bindSliderTrackFill( spacingSlider );
        spacingSlider.valueProperty().addListener( ( o, ov, nv ) -> {
        double sp = Math.round( nv.doubleValue() * 2.0 ) / 2.0;
        applyKeySpacing( sp );
        spacingValue.setText( String.format( java.util.Locale.ROOT, "%.1f px", sp ) );
        } );
        spacingSlider.valueChangingProperty().addListener( ( o, was, is ) -> {
        if ( !is ) {
            saveSettings();
        }
        } );

        ColorPicker accentPicker = new ColorPicker( Color.web( outerColor ) );
        accentPicker.getStyleClass().add( "kb-swatch-picker" );
        accentPicker.setFocusTraversable( false );
        styleColorPickerSwatch( accentPicker, 34, 14 );

        Color initialBtnColor = !buttonColor.isEmpty() ? Color.web( buttonColor ) : Color.web( DEFAULT_BUTTON_COLOR );
        ColorPicker buttonColorPicker = new ColorPicker( initialBtnColor );
        buttonColorPicker.getStyleClass().add( "kb-swatch-picker" );
        buttonColorPicker.setFocusTraversable( false );
        styleColorPickerSwatch( buttonColorPicker, 34, 14 );

        List<ThemePreset> presets = THEME_PRESETS;
        ToggleGroup presetGroup = new ToggleGroup();
        Map<ThemePreset, ToggleButton> presetTiles = new LinkedHashMap<>();
        Map<String, Tab> presetTabs = new LinkedHashMap<>();
        boolean[] updatingPreset = { false };
        Label activePresetLabel = new Label( "Custom" );
        activePresetLabel.getStyleClass().add( "kb-active-preset-label" );
        activePresetLabel.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( activePresetLabel, Priority.ALWAYS );

        TabPane presetTabPane = new TabPane();
        presetTabPane.getStyleClass().add( "kb-theme-tabs" );
        presetTabPane.setTabClosingPolicy( TabPane.TabClosingPolicy.UNAVAILABLE );
        presetTabPane.setFocusTraversable( false );
        presetTabPane.setMinHeight( 194 );
        presetTabPane.setPrefHeight( 196 );
        presetTabPane.setMaxHeight( 260 );
        VBox.setVgrow( presetTabPane, Priority.ALWAYS );

        Runnable updateEqualTabWidths = () -> updateEqualTabs( presetTabPane, PRESET_TABS.size() );
        presetTabPane.widthProperty().addListener( ( obs, o, n ) -> updateEqualTabWidths.run() );
        presetTabPane.sceneProperty().addListener( ( obs, o, n ) -> {
        if ( n != null ) {
            Platform.runLater( updateEqualTabWidths );
        }
        } );
        updateEqualTabWidths.run();

        for ( String category : PRESET_TABS ) {
            List<ThemePreset> items = presets.stream()
                    .filter( p -> category.equals( p.category() ) )
                    .toList();
            TilePane tilePane = new TilePane();
            tilePane.getStyleClass().add( "kb-theme-tile-pane" );
            tilePane.setHgap( 6 );
            tilePane.setVgap( 6 );
            tilePane.setPadding( new Insets( 8, 8, 8, 8 ) );
            tilePane.setPrefTileWidth( 56 );
            tilePane.setPrefTileHeight( 32 );
            tilePane.setPrefColumns( 5 );
            tilePane.setTileAlignment( Pos.CENTER );
            tilePane.setAlignment( Pos.TOP_CENTER );

            for ( ThemePreset preset : items ) {
                javafx.scene.shape.Rectangle shellRect = new javafx.scene.shape.Rectangle( 50, 27 );
                shellRect.setArcWidth( 5 );
                shellRect.setArcHeight( 5 );
                Color shellCol = Color.web( preset.shellHex() );
                shellRect.setFill( shellCol );
                shellRect.setStroke( Utils.contrastInk( shellCol ).getRed() < 0.5
                                     ? Color.rgb( 15, 23, 42, 0.30 )
                                     : Color.rgb( 255, 255, 255, 0.34 ) );
                shellRect.setStrokeWidth( 0.9 );

                boolean isTextRainbow = KeyMap.isRainbowTextTheme( preset.rainbowId() );
                String[] swatchHexes = KeyMap.getRainbowSwatchColors( preset.rainbowId() );
                StackPane swatch;
                if ( isTextRainbow ) {
                    Color baseCol = Color.web( preset.btnHex().isEmpty() ? DEFAULT_BUTTON_COLOR : preset.btnHex() );
                    javafx.scene.shape.Rectangle baseRect = new javafx.scene.shape.Rectangle( 42, 20 );
                    baseRect.setArcWidth( 3 );
                    baseRect.setArcHeight( 3 );
                    baseRect.setFill( baseCol );
                    baseRect.setStroke( Utils.contrastInk( baseCol ).getRed() < 0.5
                                        ? Color.rgb( 15, 23, 42, 0.18 )
                                        : Color.rgb( 255, 255, 255, 0.22 ) );
                    baseRect.setStrokeWidth( 0.6 );

                    GridPane legendGrid = new GridPane();
                    legendGrid.setHgap( 3 );
                    legendGrid.setVgap( 3.2 );
                    legendGrid.setAlignment( Pos.CENTER );
                    for ( int idx = 0; idx < 6 && idx < swatchHexes.length; idx++ ) {
                        javafx.scene.shape.Rectangle bar = new javafx.scene.shape.Rectangle( 10, 4.2 );
                        bar.setArcWidth( 2.0 );
                        bar.setArcHeight( 2.0 );
                        bar.setFill( Color.web( swatchHexes[idx] ) );
                        legendGrid.add( bar, idx % 3, idx / 3 );
                    }
                    swatch = new StackPane( shellRect, baseRect, legendGrid );
                }
                else {
                    GridPane zoneGrid = new GridPane();
                    zoneGrid.setHgap( 1.8 );
                    zoneGrid.setVgap( 1.8 );
                    zoneGrid.setAlignment( Pos.CENTER );
                    for ( int idx = 0; idx < 8 && idx < swatchHexes.length; idx++ ) {
                        javafx.scene.shape.Rectangle cell = new javafx.scene.shape.Rectangle( 9.5, 9 );
                        cell.setArcWidth( 2.0 );
                        cell.setArcHeight( 2.0 );
                        Color c = Color.web( swatchHexes[idx] );
                        cell.setFill( c );
                        cell.setStroke( Utils.contrastInk( c ).getRed() < 0.5
                                        ? Color.rgb( 15, 23, 42, 0.16 )
                                        : Color.rgb( 255, 255, 255, 0.22 ) );
                        cell.setStrokeWidth( 0.45 );
                        zoneGrid.add( cell, idx % 4, idx / 4 );
                    }
                    swatch = new StackPane( shellRect, zoneGrid );
                }
                swatch.setMinSize( 50, 27 );
                swatch.setPrefSize( 50, 27 );
                swatch.setMaxSize( 50, 27 );

                ToggleButton tile = new ToggleButton();
                tile.getStyleClass().add( "kb-theme-tile" );
                tile.setToggleGroup( presetGroup );
                tile.setGraphic( swatch );
                tile.setGraphicTextGap( 0 );
                tile.setPadding( Insets.EMPTY );
                tile.setMinSize( 56, 32 );
                tile.setPrefSize( 56, 32 );
                tile.setMaxSize( 56, 32 );
                tile.setFocusTraversable( false );
                tile.setTooltip( new Tooltip( preset.label() ) );
                tile.setUserData( preset );
                tile.setOnAction( ev -> {
                if ( updatingPreset[0] ) {
                    return;
                }
                if ( !tile.isSelected() ) {
                    tile.setSelected( true );
                    return;
                }
                audioFX.play( AudioFX.Effect.CLICK );
                outerColor = preset.shellHex();
                buttonColor = preset.btnHex();
                rainbowTheme = preset.rainbowId();
                customGroupStyles.clear();
                updatingPreset[0] = true;
                try {
                    accentPicker.setValue( Color.web( preset.shellHex() ) );
                    buttonColorPicker.setValue( Color.web( preset.btnHex().isEmpty() ? DEFAULT_BUTTON_COLOR : preset.btnHex() ) );
                }
                finally {
                    updatingPreset[0] = false;
                }
                applyRainbowTheme( rainbowTheme );
                saveSettings();
                } );
                presetTiles.put( preset, tile );
                tilePane.getChildren().add( tile );
            }
            ScrollPane scroll = new ScrollPane( tilePane );
            scroll.getStyleClass().add( "kb-theme-scroll" );
            scroll.setFitToWidth( true );
            scroll.setHbarPolicy( ScrollPane.ScrollBarPolicy.NEVER );
            scroll.setVbarPolicy( ScrollPane.ScrollBarPolicy.AS_NEEDED );
            scroll.setFocusTraversable( false );

            Tab tab = new Tab( category, scroll );
            tab.setClosable( false );
            presetTabs.put( category, tab );
            presetTabPane.getTabs().add( tab );
        }

        // ---- Per-group color editor (BG / Main / Sup / Sub) ----
        record GroupPickers( ColorPicker bg, ColorPicker main, ColorPicker sup, ColorPicker sub ) {
        }
        EnumMap<KeyMap.KeyGroup, GroupPickers> groupPickerMap = new EnumMap<>( KeyMap.KeyGroup.class );
        boolean[] updatingGroups = { false };

        HBox groupHeaderRow = new HBox( 5 );
        groupHeaderRow.getStyleClass().add( "kb-groups-header" );
        groupHeaderRow.setAlignment( Pos.CENTER_LEFT );
        Label gHdrName = new Label( "Group" );
        gHdrName.getStyleClass().add( "kb-group-col-hdr" );
        gHdrName.setAlignment( Pos.CENTER_LEFT );
        gHdrName.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( gHdrName, Priority.ALWAYS );
        groupHeaderRow.getChildren().add( gHdrName );
        for ( String colLabel : new String[]{ "BG", "Main", "Sup", "Sub" } ) {
            Label h = new Label( colLabel );
            h.getStyleClass().add( "kb-group-col-hdr" );
            h.setMinWidth( 34 );
            h.setPrefWidth( 34 );
            h.setMaxWidth( 34 );
            h.setAlignment( Pos.CENTER );
            groupHeaderRow.getChildren().add( h );
        }

        VBox groupsListBox = new VBox( 3 );
        groupsListBox.getStyleClass().add( "kb-groups-list" );
        groupsListBox.setFillWidth( true );

        Runnable syncGroupPickers = () -> {
        if ( keyMap == null ) {
            return;
        }
        Map<KeyMap.KeyGroup, KeyMap.GroupStyle> active = keyMap.getActiveGroupStyles();
        updatingGroups[0] = true;
        try {
            for ( KeyMap.KeyGroup g : KeyMap.KeyGroup.values() ) {
                GroupPickers gp = groupPickerMap.get( g );
                KeyMap.GroupStyle gs = active.get( g );
                if ( gp != null && gs != null ) {
                    try { gp.bg().setValue( Color.web( gs.bgHex() ) ); } catch ( Exception ignored ) {}
                    try { gp.main().setValue( Color.web( gs.primaryHex() ) ); } catch ( Exception ignored ) {}
                    try { gp.sup().setValue( Color.web( gs.secondaryHex() ) ); } catch ( Exception ignored ) {}
                    try { gp.sub().setValue( Color.web( gs.tertiaryHex() ) ); } catch ( Exception ignored ) {}
                }
            }
        }
        finally {
            updatingGroups[0] = false;
        }
        };

        Runnable commitGroupEditFromPickers = () -> {
        if ( keyMap == null ) {
            return;
        }
        // Keep rainbowTheme remembered so "Reset Current Theme" restores this exact preset.
        customGroupStyles.clear();
        customGroupStyles.putAll( keyMap.getActiveGroupStyles() );
        saveSettings();
        };

        for ( KeyMap.KeyGroup g : KeyMap.KeyGroup.values() ) {
            ColorPicker bgP = makeGroupColorPicker( g.displayName() + " — Background" );
            ColorPicker mainP = makeGroupColorPicker( g.displayName() + " — Main text" );
            ColorPicker supP = makeGroupColorPicker( g.displayName() + " — Superscript" );
            ColorPicker subP = makeGroupColorPicker( g.displayName() + " — Subscript" );

            EventHandler<ActionEvent> applyHandler = ev -> {
            if ( updatingGroups[0] || keyMap == null ) {
                return;
            }
            KeyMap.GroupStyle next = new KeyMap.GroupStyle(
                    Utils.toWebColor( bgP.getValue() ),
                    Utils.toWebColor( mainP.getValue() ),
                    Utils.toWebColor( supP.getValue() ),
                    Utils.toWebColor( subP.getValue() )
            );
            keyMap.setGroupStyle( g, next );
            commitGroupEditFromPickers.run();
            ThemePreset cur = findPresetById( presets, rainbowTheme );
            activePresetLabel.setText( cur != null ? cur.label() + " (Edited)" : "Custom" );
            };
            bgP.setOnAction( applyHandler );
            mainP.setOnAction( applyHandler );
            supP.setOnAction( applyHandler );
            subP.setOnAction( applyHandler );

            groupPickerMap.put( g, new GroupPickers( bgP, mainP, supP, subP ) );

            Label nameLbl = new Label( g.displayName() );
            nameLbl.getStyleClass().add( "kb-group-name" );
            nameLbl.setMaxWidth( Double.MAX_VALUE );
            HBox.setHgrow( nameLbl, Priority.ALWAYS );

            HBox row = new HBox( 5, nameLbl, bgP, mainP, supP, subP );
            row.getStyleClass().add( "kb-group-row" );
            row.setAlignment( Pos.CENTER_LEFT );
            groupsListBox.getChildren().add( row );
        }

        Label groupsHintLabel = new Label( "Edits save automatically" );
        groupsHintLabel.getStyleClass().add( "kb-groups-hint" );
        groupsHintLabel.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( groupsHintLabel, Priority.ALWAYS );

        Button resetCurrentThemeBtn = new Button( "Reset Current Theme" );
        resetCurrentThemeBtn.setFocusTraversable( false );
        HBox groupsFooter = new HBox( 8, groupsHintLabel, resetCurrentThemeBtn );
        groupsFooter.setAlignment( Pos.CENTER_LEFT );
        groupsFooter.setPadding( new Insets( 3, 2, 0, 2 ) );

        Runnable syncPresetSelection = () -> {
        ThemePreset byId = findPresetById( presets, rainbowTheme );
        ThemePreset match = byId != null
                            ? byId
                            : presets.stream()
                                    .filter( p -> p.rainbowId().isEmpty() && colorsMatch( p.shellHex(), outerColor ) && colorsMatch( p.btnHex(), buttonColor ) )
                                    .findFirst()
                                    .orElse( null );
        boolean modified = !customGroupStyles.isEmpty()
                           || ( match != null && ( !colorsMatch( match.shellHex(), outerColor ) || !colorsMatch( match.btnHex(), buttonColor ) ) );
        updatingPreset[0] = true;
        try {
            if ( match != null ) {
                ToggleButton tile = presetTiles.get( match );
                if ( tile != null ) {
                    tile.setSelected( true );
                }
                Tab tab = presetTabs.get( match.category() );
                if ( tab != null ) {
                    presetTabPane.getSelectionModel().select( tab );
                }
                activePresetLabel.setText( modified ? match.label() + " (Edited)" : match.label() );
            }
            else {
                presetGroup.selectToggle( null );
                activePresetLabel.setText( "Custom" );
            }
            resetCurrentThemeBtn.setDisable( match != null && !modified );
            try {
                accentPicker.setValue( Color.web( outerColor ) );
            }
            catch ( Exception ignored ) {
            }
            try {
                buttonColorPicker.setValue( Color.web( buttonColor.isEmpty() ? DEFAULT_BUTTON_COLOR : buttonColor ) );
            }
            catch ( Exception ignored ) {
            }
        }
        finally {
            updatingPreset[0] = false;
        }
        syncGroupPickers.run();
        };

        // Wire tile clicks to also refresh active label & group pickers
        for ( ToggleButton tile : presetTiles.values() ) {
            EventHandler<ActionEvent> prev = tile.getOnAction();
            tile.setOnAction( ev -> {
            if ( prev != null ) {
                prev.handle( ev );
            }
            syncPresetSelection.run();
            } );
        }

        // Refresh Reset Current Theme enabled state right after group picker edits
        for ( GroupPickers gp : groupPickerMap.values() ) {
            for ( ColorPicker cp : new ColorPicker[]{ gp.bg(), gp.main(), gp.sup(), gp.sub() } ) {
                EventHandler<ActionEvent> prev = cp.getOnAction();
                cp.setOnAction( ev -> {
                if ( prev != null ) {
                    prev.handle( ev );
                }
                if ( !updatingGroups[0] ) {
                    resetCurrentThemeBtn.setDisable( false );
                }
                } );
            }
        }

        resetCurrentThemeBtn.setOnAction( e -> {
        audioFX.play( AudioFX.Effect.CLICK );
        ThemePreset target = findPresetById( presets, rainbowTheme );
        if ( target == null ) {
            target = findPresetById( presets, DEFAULT_RAINBOW_THEME );
        }
        customGroupStyles.clear();
        if ( target != null ) {
            outerColor = target.shellHex();
            buttonColor = target.btnHex();
            rainbowTheme = target.rainbowId();
        }
        else {
            outerColor = DEFAULT_OUTER_COLOR;
            buttonColor = DEFAULT_BUTTON_COLOR;
            rainbowTheme = DEFAULT_RAINBOW_THEME;
        }
        applyRainbowTheme( rainbowTheme );
        syncPresetSelection.run();
        saveSettings();
        } );

        this.syncSettingsPresetSelection = () -> {
        syncPresetSelection.run();
        Platform.runLater( updateEqualTabWidths );
        };
        syncPresetSelection.run();

        accentPicker.setOnAction( e -> {
        if ( updatingPreset[0] ) {
            return;
        }
        outerColor = Utils.toWebColor( accentPicker.getValue() );
        applyThemeStyles();
        syncPresetSelection.run();
        saveSettings();
        } );

        buttonColorPicker.setOnAction( e -> {
        if ( updatingPreset[0] ) {
            return;
        }
        Color chosen = buttonColorPicker.getValue();
        if ( chosen != null ) {
            rainbowTheme = "";
            customGroupStyles.clear();
            buttonColor = Utils.toWebColor( chosen );
            applyButtonColor( chosen );
            syncPresetSelection.run();
            saveSettings();
        }
        } );

        Button resetColorsBtn = new Button( "Reset to OLED High Contrast" );
        resetColorsBtn.setFocusTraversable( false );
        resetColorsBtn.setOnAction( e -> {
        audioFX.play( AudioFX.Effect.CLICK );
        outerColor = DEFAULT_OUTER_COLOR;
        buttonColor = DEFAULT_BUTTON_COLOR;
        rainbowTheme = DEFAULT_RAINBOW_THEME;
        customGroupStyles.clear();
        updatingPreset[0] = true;
        try {
            accentPicker.setValue( Color.web( outerColor ) );
            buttonColorPicker.setValue( Color.web( DEFAULT_BUTTON_COLOR ) );
        }
        finally {
            updatingPreset[0] = false;
        }
        applyRainbowTheme( rainbowTheme );
        syncPresetSelection.run();
        saveSettings();
        } );

        accentPicker.setMinWidth( 46 );
        accentPicker.setPrefWidth( 46 );
        accentPicker.setMaxWidth( 46 );
        buttonColorPicker.setMinWidth( 46 );
        buttonColorPicker.setPrefWidth( 46 );
        buttonColorPicker.setMaxWidth( 46 );
        HBox shellColorField = new HBox( 8, new Label( "Shell" ), accentPicker );
        shellColorField.setAlignment( Pos.CENTER_LEFT );
        HBox.setHgrow( shellColorField, Priority.ALWAYS );

        HBox btnColorField = new HBox( 8, new Label( "Buttons" ), buttonColorPicker );
        btnColorField.setAlignment( Pos.CENTER_LEFT );
        HBox.setHgrow( btnColorField, Priority.ALWAYS );

        HBox colorsRow = new HBox( 16, shellColorField, btnColorField );
        colorsRow.setAlignment( Pos.CENTER_LEFT );

        // Compact 2-column General toggles grid
        GridPane generalGrid = new GridPane();
        generalGrid.setHgap( 14 );
        generalGrid.setVgap( 6 );
        ColumnConstraints gc0 = new ColumnConstraints();
        gc0.setPercentWidth( 50 );
        ColumnConstraints gc1 = new ColumnConstraints();
        gc1.setPercentWidth( 50 );
        generalGrid.getColumnConstraints().addAll( gc0, gc1 );
        generalGrid.add( launchAtStartupToggle, 0, 0 );
        generalGrid.add( compactLayoutToggle, 1, 0 );
        generalGrid.add( boldKeysToggle, 0, 1 );
        generalGrid.add( boldEntriesToggle, 1, 1 );
        generalGrid.add( dropShadowsToggle, 0, 2, 2, 1 );

        GridPane fadeGrid = new GridPane();
        fadeGrid.setHgap( 10 );
        fadeGrid.setVgap( 7 );
        ColumnConstraints fdc0 = new ColumnConstraints();
        fdc0.setMinWidth( Region.USE_PREF_SIZE );
        ColumnConstraints fdc1 = new ColumnConstraints();
        fdc1.setMinWidth( 135 );
        fdc1.setPrefWidth( 135 );
        fdc1.setMaxWidth( 135 );
        fdc1.setFillWidth( false );
        fdc1.setHgrow( Priority.NEVER );
        ColumnConstraints fdc2 = new ColumnConstraints();
        fdc2.setMinWidth( Region.USE_PREF_SIZE );
        fadeGrid.getColumnConstraints().addAll( fdc0, fdc1, fdc2 );

        fadeGrid.add( new Label( "Fade Opacity" ), 0, 0 );
        fadeGrid.add( fadeOpacitySlider, 1, 0 );
        fadeGrid.add( fadeOpacityValue, 2, 0 );

        fadeGrid.add( new Label( "Fade Delay" ), 0, 1 );
        fadeGrid.add( fadeDelaySlider, 1, 1 );
        fadeGrid.add( fadeDelayValue, 2, 1 );
        fadeGrid.setDisable( !fadeOnHoldEnabled );

        fadeOnHoldToggle.selectedProperty().addListener( ( o, was, on ) -> {
        fadeGrid.setDisable( !on );
        if ( resettingFade[ 0 ] ) {
            return;
        }
        audioFX.play( AudioFX.Effect.CLICK );
        fadeOnHoldEnabled = on;
        applyGlobalFadeEnabled( on );
        saveSettings();
        } );

        Button resetFadeBtn = new Button( "Reset Fade" );
        resetFadeBtn.setFocusTraversable( false );
        resetFadeBtn.setOnAction( e -> {
        audioFX.play( AudioFX.Effect.CLICK );
        resettingFade[ 0 ] = true;
        try {
            fadeOnHoldEnabled = true;
            fadeOnHoldOpacity = DEFAULT_HOLD_FADE_OPACITY;
            fadeOnHoldDelayMs = DEFAULT_HOLD_FADE_DELAY_MS;
            fadeOnHoldToggle.setSelected( true );
            fadeOpacitySlider.setValue( Math.round( DEFAULT_HOLD_FADE_OPACITY * 100.0 ) );
            fadeDelaySlider.setValue( DEFAULT_HOLD_FADE_DELAY_MS );
            fadeOpacityValue.setText( Math.round( DEFAULT_HOLD_FADE_OPACITY * 100.0 ) + "%" );
            fadeDelayValue.setText( DEFAULT_HOLD_FADE_DELAY_MS + " ms" );
            if ( globalFadeDelay != null ) {
                globalFadeDelay.setDuration( Duration.millis( DEFAULT_HOLD_FADE_DELAY_MS ) );
            }
            applyGlobalFadeEnabled( true );
            saveSettings();
        }
        finally {
            resettingFade[ 0 ] = false;
        }
        } );
        HBox fadeFooter = new HBox( resetFadeBtn );
        fadeFooter.setAlignment( Pos.CENTER_RIGHT );

        // Split Behavior & Audio into two distinct collapsible sections
        GridPane behaviorGrid = new GridPane();
        behaviorGrid.setHgap( 10 );
        behaviorGrid.setVgap( 7 );
        ColumnConstraints c0 = new ColumnConstraints();
        c0.setMinWidth( Region.USE_PREF_SIZE );
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setMinWidth( 135 );
        c1.setPrefWidth( 135 );
        c1.setMaxWidth( 135 );
        c1.setFillWidth( false );
        c1.setHgrow( Priority.NEVER );
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setMinWidth( Region.USE_PREF_SIZE );
        behaviorGrid.getColumnConstraints().addAll( c0, c1, c2 );

        behaviorGrid.add( new Label( "Action Delay" ), 0, 0 );
        behaviorGrid.add( delaySlider, 1, 0 );
        behaviorGrid.add( delayValue, 2, 0 );

        behaviorGrid.add( new Label( "Paste Settle" ), 0, 1 );
        behaviorGrid.add( settleSlider, 1, 1 );
        behaviorGrid.add( settleValue, 2, 1 );

        behaviorGrid.add( new Label( "Key Spacing" ), 0, 2 );
        behaviorGrid.add( spacingSlider, 1, 2 );
        behaviorGrid.add( spacingValue, 2, 2 );

        Button resetBehaviorBtn = new Button( "Reset Behavior" );
        resetBehaviorBtn.setFocusTraversable( false );
        resetBehaviorBtn.setOnAction( e -> {
        audioFX.play( AudioFX.Effect.CLICK );
        delayDurationMillis = 50;
        pasteSettleMs = PASTE_SETTLE_MS;
        delaySlider.setValue( 50 );
        settleSlider.setValue( PASTE_SETTLE_MS );
        spacingSlider.setValue( DEFAULT_SPACING );
        delayValue.setText( "50 ms" );
        settleValue.setText( PASTE_SETTLE_MS + " ms" );
        spacingValue.setText( String.format( java.util.Locale.ROOT, "%.1f px", DEFAULT_SPACING ) );
        applyKeySpacing( DEFAULT_SPACING );
        saveSettings();
        } );
        HBox behaviorFooter = new HBox( resetBehaviorBtn );
        behaviorFooter.setAlignment( Pos.CENTER_RIGHT );

        GridPane audioGrid = new GridPane();
        audioGrid.setHgap( 10 );
        audioGrid.setVgap( 7 );
        ColumnConstraints ac0 = new ColumnConstraints();
        ac0.setMinWidth( Region.USE_PREF_SIZE );
        ColumnConstraints ac1 = new ColumnConstraints();
        ac1.setMinWidth( 135 );
        ac1.setPrefWidth( 135 );
        ac1.setMaxWidth( 135 );
        ac1.setFillWidth( false );
        ac1.setHgrow( Priority.NEVER );
        ColumnConstraints ac2 = new ColumnConstraints();
        ac2.setMinWidth( Region.USE_PREF_SIZE );
        audioGrid.getColumnConstraints().addAll( ac0, ac1, ac2 );

        audioGrid.add( new Label( "Volume" ), 0, 0 );
        audioGrid.add( volumeSlider, 1, 0 );
        audioGrid.add( volumeValue, 2, 0 );

        // Filtering configuration section (colors + behavior + sort + reset)
        ColorPicker filterActivePicker = new ColorPicker( safeFilterColor( filterActiveColor, DEFAULT_FILTER_ACTIVE_COLOR ) );
        filterActivePicker.getStyleClass().add( "kb-swatch-picker" );
        filterActivePicker.setFocusTraversable( false );
        filterActivePicker.setTooltip( new Tooltip( "Active search box background color (Name search)" ) );
        styleColorPickerSwatch( filterActivePicker, 28, 13 );

        ColorPicker filterDescPicker = new ColorPicker( safeFilterColor( filterDescColor, DEFAULT_FILTER_DESC_COLOR ) );
        filterDescPicker.getStyleClass().add( "kb-swatch-picker" );
        filterDescPicker.setFocusTraversable( false );
        filterDescPicker.setTooltip( new Tooltip( "Active search box background color (Description mode)" ) );
        styleColorPickerSwatch( filterDescPicker, 28, 13 );

        ColorPicker filterNoMatchPicker = new ColorPicker( safeFilterColor( filterNoMatchColor, DEFAULT_FILTER_NOMATCH_COLOR ) );
        filterNoMatchPicker.getStyleClass().add( "kb-swatch-picker" );
        filterNoMatchPicker.setFocusTraversable( false );
        filterNoMatchPicker.setTooltip( new Tooltip( "Search box background color when no buttons match" ) );
        styleColorPickerSwatch( filterNoMatchPicker, 28, 13 );

        boolean[] updatingFilter = { false };
        filterActivePicker.setOnAction( e -> {
        if ( updatingFilter[0] ) {
            return;
        }
        filterActiveColor = Utils.toWebColor( filterActivePicker.getValue() );
        applyThemeStyles();
        saveSettings();
        } );
        filterDescPicker.setOnAction( e -> {
        if ( updatingFilter[0] ) {
            return;
        }
        filterDescColor = Utils.toWebColor( filterDescPicker.getValue() );
        applyThemeStyles();
        saveSettings();
        } );
        filterNoMatchPicker.setOnAction( e -> {
        if ( updatingFilter[0] ) {
            return;
        }
        filterNoMatchColor = Utils.toWebColor( filterNoMatchPicker.getValue() );
        applyThemeStyles();
        saveSettings();
        } );

        HBox filterActiveField = new HBox( 6, new Label( "Active" ), filterActivePicker );
        filterActiveField.setAlignment( Pos.CENTER_LEFT );
        HBox filterDescField = new HBox( 6, new Label( "Desc" ), filterDescPicker );
        filterDescField.setAlignment( Pos.CENTER_LEFT );
        HBox filterNoMatchField = new HBox( 6, new Label( "No Match" ), filterNoMatchPicker );
        filterNoMatchField.setAlignment( Pos.CENTER_LEFT );
        HBox filterColorsRow = new HBox( 14, filterActiveField, filterDescField, filterNoMatchField );
        filterColorsRow.setAlignment( Pos.CENTER_LEFT );

        CheckBox filterTypePrefixToggle = new CheckBox( "Type Prefixes (@c/@s/@t)" );
        filterTypePrefixToggle.setMinWidth( Region.USE_PREF_SIZE );
        filterTypePrefixToggle.setMaxWidth( Double.MAX_VALUE );
        filterTypePrefixToggle.setSelected( filterTypePrefixes );
        filterTypePrefixToggle.setFocusTraversable( false );
        filterTypePrefixToggle.setTooltip( new Tooltip( "Type @c (Commands), @s (Shortcuts), or @t (Text) to narrow matches by button type." ) );
        filterTypePrefixToggle.selectedProperty().addListener( ( o, was, on ) -> {
        if ( updatingFilter[0] ) {
            return;
        }
        audioFX.play( AudioFX.Effect.CLICK );
        filterTypePrefixes = on;
        applyFilterConfig();
        saveSettings();
        } );

        CheckBox filterCaseToggle = new CheckBox( "Case Sensitive" );
        filterCaseToggle.setMinWidth( Region.USE_PREF_SIZE );
        filterCaseToggle.setMaxWidth( Double.MAX_VALUE );
        filterCaseToggle.setSelected( filterCaseSensitive );
        filterCaseToggle.setFocusTraversable( false );
        filterCaseToggle.setTooltip( new Tooltip( "Distinguish uppercase and lowercase letters when filtering." ) );
        filterCaseToggle.selectedProperty().addListener( ( o, was, on ) -> {
        if ( updatingFilter[0] ) {
            return;
        }
        audioFX.play( AudioFX.Effect.CLICK );
        filterCaseSensitive = on;
        applyFilterConfig();
        saveSettings();
        } );

        CheckBox filterDescToggle = new CheckBox( "Description Mode" );
        filterDescToggle.setMinWidth( Region.USE_PREF_SIZE );
        filterDescToggle.setMaxWidth( Double.MAX_VALUE );
        filterDescToggle.setSelected( filterDescEnabled );
        filterDescToggle.setFocusTraversable( false );
        filterDescToggle.setTooltip( new Tooltip( "Allow prefixing queries to search button descriptions, commands, shortcuts, and text." ) );

        CheckBox filterClearToggle = new CheckBox( "Clear After Run" );
        filterClearToggle.setMinWidth( Region.USE_PREF_SIZE );
        filterClearToggle.setMaxWidth( Double.MAX_VALUE );
        filterClearToggle.setSelected( filterClearAfterRun );
        filterClearToggle.setFocusTraversable( false );
        filterClearToggle.setTooltip( new Tooltip( "Automatically clear the search box after running a button." ) );
        filterClearToggle.selectedProperty().addListener( ( o, was, on ) -> {
        if ( updatingFilter[0] ) {
            return;
        }
        audioFX.play( AudioFX.Effect.CLICK );
        filterClearAfterRun = on;
        applyFilterConfig();
        saveSettings();
        } );

        GridPane filterTogglesGrid = new GridPane();
        filterTogglesGrid.setHgap( 14 );
        filterTogglesGrid.setVgap( 6 );
        ColumnConstraints fc0 = new ColumnConstraints();
        fc0.setPercentWidth( 50 );
        ColumnConstraints fc1 = new ColumnConstraints();
        fc1.setPercentWidth( 50 );
        filterTogglesGrid.getColumnConstraints().addAll( fc0, fc1 );
        filterTogglesGrid.add( filterTypePrefixToggle, 0, 0 );
        filterTogglesGrid.add( filterCaseToggle, 1, 0 );
        filterTogglesGrid.add( filterDescToggle, 0, 1 );
        filterTogglesGrid.add( filterClearToggle, 1, 1 );

        ComboBox<CommandBar.FilterMatchMode> filterMatchCombo = new ComboBox<>();
        filterMatchCombo.getItems().setAll( CommandBar.FilterMatchMode.values() );
        filterMatchCombo.setValue( filterMatchMode );
        filterMatchCombo.setFocusTraversable( false );
        filterMatchCombo.setMaxWidth( Double.MAX_VALUE );
        filterMatchCombo.setTooltip( new Tooltip( "Exact Phrase = literal spaces only. Smart = literal spaces + word initials. Multi-Word = every word anywhere." ) );
        filterMatchCombo.valueProperty().addListener( ( o, was, nv ) -> {
        if ( updatingFilter[0] || nv == null ) {
            return;
        }
        audioFX.play( AudioFX.Effect.CLICK );
        filterMatchMode = nv;
        applyFilterConfig();
        saveSettings();
        } );

        ComboBox<CommandBar.FilterVisualStyle> filterStyleCombo = new ComboBox<>();
        filterStyleCombo.getItems().setAll( CommandBar.FilterVisualStyle.values() );
        filterStyleCombo.setValue( filterVisualStyle );
        filterStyleCombo.setFocusTraversable( false );
        filterStyleCombo.setMaxWidth( Double.MAX_VALUE );
        filterStyleCombo.setTooltip( new Tooltip( "Subtle Border & Tint keeps the search box calm; Solid Fill colors the whole box." ) );
        filterStyleCombo.valueProperty().addListener( ( o, was, nv ) -> {
        if ( updatingFilter[0] || nv == null ) {
            return;
        }
        audioFX.play( AudioFX.Effect.CLICK );
        filterVisualStyle = nv;
        applyFilterConfig();
        saveSettings();
        } );

        ComboBox<CommandBar.FilterSortMode> filterSortCombo = new ComboBox<>();
        filterSortCombo.getItems().setAll( CommandBar.FilterSortMode.values() );
        filterSortCombo.setValue( filterSortMode );
        filterSortCombo.setFocusTraversable( false );
        filterSortCombo.setMaxWidth( Double.MAX_VALUE );
        filterSortCombo.setTooltip( new Tooltip( "How matching buttons are ordered in the Command Bar and overflow menu." ) );
        filterSortCombo.valueProperty().addListener( ( o, was, nv ) -> {
        if ( updatingFilter[0] || nv == null ) {
            return;
        }
        audioFX.play( AudioFX.Effect.CLICK );
        filterSortMode = nv;
        applyFilterConfig();
        saveSettings();
        } );

        TextField filterPrefixField = new TextField( filterDescPrefix );
        filterPrefixField.setPrefWidth( 34 );
        filterPrefixField.setMinWidth( 34 );
        filterPrefixField.setMaxWidth( 34 );
        filterPrefixField.setAlignment( Pos.CENTER );
        filterPrefixField.setDisable( !filterDescEnabled );
        filterPrefixField.setFocusTraversable( false );
        filterPrefixField.setTooltip( new Tooltip( "Single prefix character that activates Description Mode (default: .)." ) );
        filterPrefixField.textProperty().addListener( ( o, was, nv ) -> {
        if ( updatingFilter[0] ) {
            return;
        }
        String trimmed = nv == null ? "" : nv.trim();
        if ( trimmed.length() > 1 ) {
            String one = trimmed.substring( trimmed.length() - 1 );
            filterPrefixField.setText( one );
            return;
        }
        if ( !trimmed.isEmpty() ) {
            filterDescPrefix = trimmed;
            applyFilterConfig();
            saveSettings();
        }
        } );
        filterPrefixField.focusedProperty().addListener( ( o, was, focused ) -> {
        if ( !focused && ( filterPrefixField.getText() == null || filterPrefixField.getText().trim().isEmpty() ) ) {
            updatingFilter[0] = true;
            try {
                filterPrefixField.setText( filterDescPrefix );
            }
            finally {
                updatingFilter[0] = false;
            }
        }
        } );

        filterDescToggle.selectedProperty().addListener( ( o, was, on ) -> {
        filterPrefixField.setDisable( !on );
        if ( updatingFilter[0] ) {
            return;
        }
        audioFX.play( AudioFX.Effect.CLICK );
        filterDescEnabled = on;
        applyFilterConfig();
        saveSettings();
        } );

        GridPane filterCombosGrid = new GridPane();
        filterCombosGrid.setHgap( 8 );
        filterCombosGrid.setVgap( 6 );
        ColumnConstraints fcc0 = new ColumnConstraints();
        fcc0.setMinWidth( Region.USE_PREF_SIZE );
        ColumnConstraints fcc1 = new ColumnConstraints();
        fcc1.setHgrow( Priority.ALWAYS );
        fcc1.setFillWidth( true );
        filterCombosGrid.getColumnConstraints().addAll( fcc0, fcc1 );

        filterCombosGrid.add( new Label( "Match" ), 0, 0 );
        filterCombosGrid.add( filterMatchCombo, 1, 0 );
        filterCombosGrid.add( new Label( "Style" ), 0, 1 );
        filterCombosGrid.add( filterStyleCombo, 1, 1 );
        HBox sortPrefixBox = new HBox( 8, filterSortCombo, new Label( "Prefix" ), filterPrefixField );
        sortPrefixBox.setAlignment( Pos.CENTER_LEFT );
        HBox.setHgrow( filterSortCombo, Priority.ALWAYS );
        filterCombosGrid.add( new Label( "Sort" ), 0, 2 );
        filterCombosGrid.add( sortPrefixBox, 1, 2 );

        Button resetFilteringBtn = new Button( "Reset Filtering" );
        resetFilteringBtn.setFocusTraversable( false );
        resetFilteringBtn.setOnAction( e -> {
        audioFX.play( AudioFX.Effect.CLICK );
        filterActiveColor = DEFAULT_FILTER_ACTIVE_COLOR;
        filterDescColor = DEFAULT_FILTER_DESC_COLOR;
        filterNoMatchColor = DEFAULT_FILTER_NOMATCH_COLOR;
        filterDescEnabled = true;
        filterDescPrefix = DEFAULT_FILTER_DESC_PREFIX;
        filterMatchMode = CommandBar.FilterMatchMode.SMART;
        filterTypePrefixes = true;
        filterCaseSensitive = false;
        filterClearAfterRun = false;
        filterSortMode = CommandBar.FilterSortMode.BEST_MATCH;
        filterVisualStyle = CommandBar.FilterVisualStyle.GLOW;
        updatingFilter[0] = true;
        try {
            filterActivePicker.setValue( Color.web( DEFAULT_FILTER_ACTIVE_COLOR ) );
            filterDescPicker.setValue( Color.web( DEFAULT_FILTER_DESC_COLOR ) );
            filterNoMatchPicker.setValue( Color.web( DEFAULT_FILTER_NOMATCH_COLOR ) );
            filterTypePrefixToggle.setSelected( true );
            filterCaseToggle.setSelected( false );
            filterDescToggle.setSelected( true );
            filterClearToggle.setSelected( false );
            filterMatchCombo.setValue( CommandBar.FilterMatchMode.SMART );
            filterStyleCombo.setValue( CommandBar.FilterVisualStyle.GLOW );
            filterSortCombo.setValue( CommandBar.FilterSortMode.BEST_MATCH );
            filterPrefixField.setText( DEFAULT_FILTER_DESC_PREFIX );
            filterPrefixField.setDisable( false );
        }
        finally {
            updatingFilter[0] = false;
        }
        applyThemeStyles();
        applyFilterConfig();
        saveSettings();
        } );
        HBox filteringFooter = new HBox( resetFilteringBtn );
        filteringFooter.setAlignment( Pos.CENTER_RIGHT );

        TitledPane generalSection = settingsTitledSection( "General", true, generalGrid );
        TitledPane fadeSection = settingsTitledSection( "Hold-Press Fade", true, fadeOnHoldToggle, fadeGrid, fadeFooter );
        TitledPane behaviorSection = settingsTitledSection( "Behavior", true, behaviorGrid, behaviorFooter );
        TitledPane audioSection = settingsTitledSection( "Audio", true, soundToggle, audioGrid );
        TitledPane filteringSection = settingsTitledSection( "Filtering", true, filterColorsRow, filterCombosGrid, filterTogglesGrid, filteringFooter );

        HBox appearanceFooter = new HBox( 8, activePresetLabel, resetColorsBtn );
        appearanceFooter.setAlignment( Pos.CENTER_LEFT );
        TitledPane appearanceSection = settingsTitledSection( "Appearance & Theme Presets", true, colorsRow, presetTabPane, appearanceFooter );

        TitledPane keyGroupsSection = settingsTitledSection( "Key Groups (Edit Current Theme)", true, groupHeaderRow, groupsListBox, groupsFooter );

        VBox body = new VBox( 5, generalSection, fadeSection, behaviorSection, audioSection, filteringSection, appearanceSection, keyGroupsSection );
        body.getStyleClass().add( "kb-settings-body" );
        body.setFillWidth( true );
        body.setMinWidth( 0 );
        body.setPadding( new Insets( 0, 4, 2, 0 ) );

        ScrollPane settingsScroll = new ScrollPane( body );
        settingsScroll.getStyleClass().add( "kb-settings-scroll" );
        settingsScroll.setFitToWidth( true );
        settingsScroll.setHbarPolicy( ScrollPane.ScrollBarPolicy.NEVER );
        settingsScroll.setVbarPolicy( ScrollPane.ScrollBarPolicy.AS_NEEDED );
        settingsScroll.setFocusTraversable( false );
        VBox.setVgrow( settingsScroll, Priority.ALWAYS );

        topBar.setPadding( new Insets( 1, 1, 0, 3 ) );

        VBox dialog = new VBox( 6, topBar, settingsScroll );
        dialog.getStyleClass().addAll( "kb-dialog-shell", "kb-settings-dialog" );
        dialog.setFillWidth( true );
        dialog.setPadding( new Insets( 10 ) );
        dialog.setMinWidth( 384 );
        dialog.setPrefWidth( 416 );
        dialog.setPrefHeight( 545 );
        dialog.setMaxSize( 560, 760 );
        dialog.setManaged( false );
        dialog.setVisible( false );

        globalPane.getChildren().add( dialog );
        ResizableDraggable.makeDraggableAndResizable( dialog, globalPane, false, topBar );
        return dialog;
    }

    private static TitledPane settingsTitledSection( String title, boolean expanded, Node... children ) {
        VBox content = new VBox( 5 );
        content.setFillWidth( true );
        content.getChildren().addAll( children );
        TitledPane pane = new TitledPane( title, content );
        pane.getStyleClass().addAll( "kb-settings-section", "kb-settings-titled-pane" );
        pane.setExpanded( expanded );
        pane.setCollapsible( true );
        pane.setAnimated( true );
        pane.setFocusTraversable( false );
        return pane;
    }

    private static ThemePreset findPresetById( List<ThemePreset> presets, String rainbowId ) {
        if ( rainbowId == null || rainbowId.isEmpty() ) {
            return null;
        }
        return presets.stream()
                .filter( p -> rainbowId.equals( p.rainbowId() ) )
                .findFirst()
                .orElse( null );
    }

    private static ColorPicker makeGroupColorPicker( String tooltipText ) {
        ColorPicker picker = new ColorPicker();
        picker.getStyleClass().addAll( "kb-swatch-picker", "kb-group-color-picker" );
        picker.setFocusTraversable( false );
        picker.setTooltip( new Tooltip( tooltipText ) );
        styleColorPickerSwatch( picker, 24, 12 );
        return picker;
    }

    private static void styleColorPickerSwatch( ColorPicker picker, double w, double h ) {
        Runnable apply = () -> {
        Node rect = picker.lookup( ".picker-color-rect" );
        if ( rect instanceof javafx.scene.shape.Rectangle r ) {
            r.setWidth( w );
            r.setHeight( h );
            r.setArcWidth( 4 );
            r.setArcHeight( 4 );
        }
        };
        picker.skinProperty().addListener( ( o, ov, nv ) -> Platform.runLater( apply ) );
        Platform.runLater( apply );
    }

    private static void updateEqualTabs( TabPane tabPane, int count ) {
        if ( tabPane == null || count <= 0 ) {
            return;
        }
        double w = tabPane.getWidth();
        double avail;
        Node headerArea = tabPane.lookup( ".tab-header-area" );
        if ( headerArea instanceof Region hr && hr.getWidth() > 0 ) {
            avail = hr.getWidth() - hr.snappedLeftInset() - hr.snappedRightInset() - 2;
        }
        else if ( w > 0 ) {
            avail = w - 12;
        }
        else {
            avail = 280;
        }
        double tabW = Math.max( 40, Math.floor( avail / count ) );
        tabPane.setTabMinWidth( tabW );
        tabPane.setTabMaxWidth( tabW );
        tabPane.requestLayout();
    }

    private static void bindSliderTrackFill( Slider slider ) {
        Runnable apply = () -> {
        Node track = slider.lookup( ".track" );
        if ( track == null ) {
            return;
        }
        double min = slider.getMin();
        double max = slider.getMax();
        double pct = max > min ? Math.clamp( ( slider.getValue() - min ) / ( max - min ) * 100.0, 0.0, 100.0 ) : 0.0;
        String p = String.format( Locale.ROOT, "%.1f%%", pct );
        track.setStyle( "-fx-background-color: linear-gradient(to right, -accent 0%, -accent " + p
                        + ", -kb-border-subtle " + p + ", -kb-border-subtle 100%);" );
        };
        slider.valueProperty().addListener( ( o, ov, nv ) -> apply.run() );
        slider.skinProperty().addListener( ( o, ov, nv ) -> Platform.runLater( apply ) );
        Platform.runLater( apply );
    }

    private static boolean colorsMatch( String a, String b ) {
        String sa = a == null ? "" : a.trim();
        String sb = b == null ? "" : b.trim();
        if ( sa.isEmpty() || sb.isEmpty() ) {
            return sa.equalsIgnoreCase( sb );
        }
        try {
            return Utils.toWebColor( Color.web( sa ) ).equalsIgnoreCase( Utils.toWebColor( Color.web( sb ) ) );
        }
        catch ( Exception ignored ) {
            return sa.equalsIgnoreCase( sb );
        }
    }

    private static boolean isWindows() {
        return System.getProperty( "os.name", "" ).toLowerCase( Locale.ROOT ).contains( "win" );
    }

    private static String resolveStartupCommand() {
        String jpackagePath = System.getProperty( "jpackage.app-path" );
        if ( jpackagePath != null && !jpackagePath.isBlank() ) {
            Path p = Path.of( jpackagePath.trim() );
            if ( Files.exists( p ) ) {
                return "\"" + p.toAbsolutePath() + "\"";
            }
        }
        try {
            String cmd = ProcessHandle.current().info().command().orElse( null );
            if ( cmd != null && !cmd.isBlank() ) {
                String lower = cmd.toLowerCase( Locale.ROOT );
                if ( lower.endsWith( ".exe" ) && !lower.endsWith( "\\java.exe" ) && !lower.endsWith( "\\javaw.exe" ) ) {
                    return "\"" + cmd + "\"";
                }
                URL loc = Keyboard.class.getProtectionDomain().getCodeSource() != null
                          ? Keyboard.class.getProtectionDomain().getCodeSource().getLocation()
                          : null;
                if ( loc != null ) {
                    Path codePath = Path.of( loc.toURI() );
                    if ( Files.isRegularFile( codePath ) && codePath.toString().toLowerCase( Locale.ROOT ).endsWith( ".jar" ) ) {
                        String launcher = lower.endsWith( "\\java.exe" )
                                          ? cmd.substring( 0, cmd.length() - 8 ) + "javaw.exe"
                                          : cmd;
                        String finalLauncher = Files.exists( Path.of( launcher ) ) ? launcher : cmd;
                        return "\"" + finalLauncher + "\" -jar \"" + codePath.toAbsolutePath() + "\"";
                    }
                }
            }
        }
        catch ( Exception ignored ) {
        }
        return null;
    }

    private boolean isLaunchAtStartupEnabled() {
        if ( isWindows() && resolveStartupCommand() != null ) {
            try {
                return Advapi32Util.registryValueExists( WinReg.HKEY_CURRENT_USER, STARTUP_REG_KEY, STARTUP_REG_VALUE );
            }
            catch ( Throwable ignored ) {
            }
        }
        return launchAtStartup;
    }

    private static void setLaunchAtStartup( boolean enabled ) {
        if ( !isWindows() ) {
            return;
        }
        try {
            if ( enabled ) {
                String cmd = resolveStartupCommand();
                if ( cmd != null ) {
                    Advapi32Util.registrySetStringValue( WinReg.HKEY_CURRENT_USER, STARTUP_REG_KEY, STARTUP_REG_VALUE, cmd );
                }
            }
            else if ( Advapi32Util.registryValueExists( WinReg.HKEY_CURRENT_USER, STARTUP_REG_KEY, STARTUP_REG_VALUE ) ) {
                Advapi32Util.registryDeleteValue( WinReg.HKEY_CURRENT_USER, STARTUP_REG_KEY, STARTUP_REG_VALUE );
            }
        }
        catch ( Throwable ignored ) {
        }
    }

    private record ThemePreset( String label, String shellHex, String btnHex, String category, String rainbowId ) {
        ThemePreset( String label, String shellHex, String btnHex, String category ) {
            this( label, shellHex, btnHex, category, "" );
        }

        String shortLabel() {
            int idx = label.lastIndexOf( " (" );
            return idx > 0 ? label.substring( 0, idx ) : label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private void applyThemeStyles() {
        StringBuilder sb = new StringBuilder();
        sb.append( "-kb-outer: " ).append( outerColor ).append( ";" );
        try {
            Color shell = Color.web( outerColor );
            double shellAlpha = shell.getOpacity();
            boolean translucentShell = shellAlpha < 0.99;
            boolean lightShell = Utils.contrastInk( shell ).getRed() < 0.5;
            boolean ultraDarkShell = !lightShell && shell.getBrightness() < 0.06;
            if ( lightShell ) {
                if ( !globalPane.getStyleClass().contains( "kb-light-shell" ) ) {
                    globalPane.getStyleClass().add( "kb-light-shell" );
                }
            }
            else {
                globalPane.getStyleClass().remove( "kb-light-shell" );
            }
            if ( translucentShell ) {
                if ( !globalPane.getStyleClass().contains( "kb-translucent-shell" ) ) {
                    globalPane.getStyleClass().add( "kb-translucent-shell" );
                }
            }
            else {
                globalPane.getStyleClass().remove( "kb-translucent-shell" );
            }
            // Lift dark dialog/floating-pane backgrounds to comfortable charcoal-slate so they are never pitch black.
            Color opaqueShell = Color.rgb(
                    (int) Math.round( shell.getRed() * 255 ),
                    (int) Math.round( shell.getGreen() * 255 ),
                    (int) Math.round( shell.getBlue() * 255 )
            );
            Color dialogBg;
            if ( lightShell ) {
                dialogBg = opaqueShell.deriveColor( 0, 1.0, 0.99, 1.0 );
            }
            else if ( opaqueShell.getBrightness() < 0.24 ) {
                double blend = Math.min( 0.80, 0.42 + ( 0.24 - opaqueShell.getBrightness() ) * 1.6 );
                dialogBg = opaqueShell.interpolate( Color.web( "#2e3647" ), blend );
                if ( dialogBg.getBrightness() < 0.20 ) {
                    dialogBg = dialogBg.deriveColor( 0, 0.92, 0.20 / Math.max( 0.01, dialogBg.getBrightness() ), 1.0 );
                }
            }
            else {
                dialogBg = opaqueShell.deriveColor( 0, 1.0, 1.06, 1.0 );
            }
            Color top = shell.deriveColor( 0, 1.0, lightShell ? 1.04 : 1.06, 1.0 );
            Color bottom = shell.deriveColor( 0, 1.0, lightShell ? 0.97 : 0.86, 1.0 );
            Color surface = lightShell ? dialogBg.deriveColor( 0, 1.0, 0.97, 1.0 ) : dialogBg.interpolate( Color.web( "#374357" ), 0.28 );
            Color surfaceAlt = lightShell ? dialogBg.deriveColor( 0, 1.0, 0.93, 1.0 ) : dialogBg.interpolate( Color.web( "#414f66" ), 0.42 );
            Color menuBg = lightShell ? dialogBg.deriveColor( 0, 1.0, 1.02, 1.0 ) : dialogBg.interpolate( Color.web( "#343e52" ), 0.35 );
            Color menuHover = lightShell ? dialogBg.deriveColor( 0, 1.0, 0.89, 1.0 ) : dialogBg.interpolate( Color.web( "#4d5c78" ), 0.55 );
            Color filterPassiveBg = lightShell
                                    ? Color.WHITE
                                    : ( ultraDarkShell ? Color.web( "#151a24" ) : shell.deriveColor( 0, 1.0, 0.72, 1.0 ) );
            Color filterActiveBg = safeFilterColor( filterActiveColor, DEFAULT_FILTER_ACTIVE_COLOR );
            Color filterDescBg = safeFilterColor( filterDescColor, DEFAULT_FILTER_DESC_COLOR );
            Color filterTypeBg = Color.web( "#c084fc" );
            Color filterNoMatchBg = safeFilterColor( filterNoMatchColor, DEFAULT_FILTER_NOMATCH_COLOR );
            Color filterActiveInk = Utils.contrastInk( filterActiveBg );
            String filterPassiveText = Utils.toWebColor( Utils.contrastInk( filterPassiveBg ) );
            String filterActiveText = Utils.toWebColor( filterActiveInk );
            String filterActivePrompt = Utils.toRgba( filterActiveInk, 0.58 );
            String filterDescText = Utils.toWebColor( Utils.contrastInk( filterDescBg ) );
            String filterTypeText = Utils.toWebColor( Utils.contrastInk( filterTypeBg ) );
            String filterNoMatchText = Utils.toWebColor( Utils.contrastInk( filterNoMatchBg ) );
            String shellText = lightShell ? "#1e293b" : "#f1f5f9";
            String shellTextDim = lightShell ? "#64748b" : "#b8c0cf";
            String menuHoverText = Utils.toWebColor( Utils.contrastInk( menuHover ) );
            String accent = lightShell ? "#2563eb" : "#60a5fa";
            String accentSoft = lightShell ? "#1d4ed8" : "#93c5fd";
            String accentText = Utils.toWebColor( Utils.contrastInk( Color.web( accent ) ) );
            String accentGold = lightShell ? "#b45309" : "#ffd700";

            String statusOk = lightShell ? "#15803d" : "#4ade80";
            String statusErr = lightShell ? "#b91c1c" : "#f87171";
            String statusInfo = lightShell ? "#0369a1" : "#38bdf8";

            String hoverRim;
            String hoverWash;
            if ( lightShell ) {
                if ( shell.getSaturation() < 0.12 ) {
                    hoverRim = "rgba(37, 99, 235, 0.62)";
                    hoverWash = "rgba(37, 99, 235, 0.10)";
                }
                else {
                    Color themedRim = shell.deriveColor( 0, 1.45, 0.52, 1.0 );
                    hoverRim = Utils.toRgba( themedRim, 0.68 );
                    hoverWash = Utils.toRgba( themedRim, 0.11 );
                }
            }
            else if ( shell.getSaturation() < 0.18 ) {
                hoverRim = ultraDarkShell ? "rgba(250, 204, 21, 0.78)" : "rgba(148, 197, 255, 0.58)";
                hoverWash = ultraDarkShell ? "rgba(250, 204, 21, 0.10)" : "rgba(255, 255, 255, 0.08)";
            }
            else {
                Color themedRim = shell.deriveColor( 0, 1.6, 1.9, 1.0 ).interpolate( Color.WHITE, 0.35 );
                hoverRim = Utils.toRgba( themedRim, 0.62 );
                hoverWash = Utils.toRgba( themedRim, 0.10 );
            }

            Color timingViewport = lightShell
                                   ? shell.interpolate( Color.WHITE, 0.58 )
                                   : dialogBg.interpolate( Color.WHITE, 0.10 );
            String kbOutline = lightShell
                               ? "rgba(15, 23, 42, 0.68)"
                               : ( ultraDarkShell ? "rgba(255, 255, 255, 0.28)" : "rgba(0, 0, 0, 0.62)" );
            String kbBorderSubtle = lightShell
                                    ? "rgba(15, 23, 42, 0.14)"
                                    : ( ultraDarkShell ? "rgba(255, 255, 255, 0.22)" : "rgba(255, 255, 255, 0.14)" );
            Color fdSurface = lightShell ? shell.interpolate( Color.WHITE, 0.82 ) : surface;
            Color fdHeader = lightShell ? shell.interpolate( Color.WHITE, 0.54 ) : surfaceAlt;
            String fdBorder = lightShell ? "rgba(15, 23, 42, 0.18)" : kbBorderSubtle;
            String fdPrompt = lightShell ? "rgba(51, 65, 85, 0.68)" : shellTextDim;
            sb.append( " -kb-dialog-bg: " ).append( Utils.toWebColor( dialogBg ) ).append( ";" )
                    .append( " -kb-outer-top: " ).append( Utils.toRgba( top, shellAlpha * ( lightShell ? 0.98 : 0.96 ) ) ).append( ";" )
                    .append( " -kb-outer-bottom: " ).append( Utils.toRgba( bottom, shellAlpha * ( lightShell ? 0.98 : 0.96 ) ) ).append( ";" )
                    .append( " -kb-tray-bg: " ).append( lightShell ? "rgba(15, 23, 42, 0.065)" : "rgba(255, 255, 255, 0.045)" ).append( ";" )
                    .append( " -kb-outline: " ).append( kbOutline ).append( ";" )
                    .append( " -kb-rim-highlight: " ).append( lightShell ? "rgba(255, 255, 255, 0.82)" : "rgba(255, 255, 255, 0.12)" ).append( ";" )
                    .append( " -kb-hover-rim: " ).append( hoverRim ).append( ";" )
                    .append( " -kb-hover-wash: " ).append( hoverWash ).append( ";" )
                    .append( " -kb-dialog-body-bg: " ).append( lightShell ? "rgba(15, 23, 42, 0.04)" : "rgba(255, 255, 255, 0.045)" ).append( ";" )
                    .append( " -kb-timing-viewport: " ).append( Utils.toWebColor( timingViewport ) ).append( ";" )
                    .append( " -kb-border-subtle: " ).append( kbBorderSubtle ).append( ";" )
                    .append( " -kb-surface: " ).append( Utils.toWebColor( surface ) ).append( ";" )
                    .append( " -kb-surface-alt: " ).append( Utils.toWebColor( surfaceAlt ) ).append( ";" )
                    .append( " -kb-fd-surface: " ).append( Utils.toWebColor( fdSurface ) ).append( ";" )
                    .append( " -kb-fd-header: " ).append( Utils.toWebColor( fdHeader ) ).append( ";" )
                    .append( " -kb-fd-border: " ).append( fdBorder ).append( ";" )
                    .append( " -kb-fd-prompt: " ).append( fdPrompt ).append( ";" )
                    .append( " -kb-filter-passive-bg: " ).append( Utils.toWebColor( filterPassiveBg ) ).append( ";" )
                    .append( " -kb-filter-passive-border: " ).append( lightShell ? "rgba(15, 23, 42, 0.28)" : ( ultraDarkShell ? "rgba(241, 245, 249, 0.34)" : "rgba(203, 213, 225, 0.32)" ) ).append( ";" )
                    .append( " -kb-filter-passive-text: " ).append( filterPassiveText ).append( ";" )
                    .append( " -kb-exit-border: " ).append( lightShell ? "#dc2626" : "#4d1215" ).append( ";" )
                    .append( " -kb-exit-top: " ).append( lightShell ? "#f87171" : "#dc2626" ).append( ";" )
                    .append( " -kb-exit-bottom: " ).append( lightShell ? "#ef4444" : "#991b1b" ).append( ";" )
                    .append( " -kb-exit-hover-top: " ).append( lightShell ? "#ef4444" : "#ef4444" ).append( ";" )
                    .append( " -kb-exit-hover-bottom: " ).append( lightShell ? "#dc2626" : "#b91c1c" ).append( ";" )
                    .append( " -kb-filter-active-bg: " ).append( Utils.toWebColor( filterActiveBg ) ).append( ";" )
                    .append( " -kb-filter-active-wash: " ).append( Utils.toRgba( filterActiveBg, 0.14 ) ).append( ";" )
                    .append( " -kb-filter-active-text: " ).append( filterActiveText ).append( ";" )
                    .append( " -kb-filter-active-prompt: " ).append( filterActivePrompt ).append( ";" )
                    .append( " -kb-filter-desc-bg: " ).append( Utils.toWebColor( filterDescBg ) ).append( ";" )
                    .append( " -kb-filter-desc-wash: " ).append( Utils.toRgba( filterDescBg, 0.15 ) ).append( ";" )
                    .append( " -kb-filter-desc-text: " ).append( filterDescText ).append( ";" )
                    .append( " -kb-filter-type-bg: " ).append( Utils.toWebColor( filterTypeBg ) ).append( ";" )
                    .append( " -kb-filter-type-wash: " ).append( Utils.toRgba( filterTypeBg, 0.16 ) ).append( ";" )
                    .append( " -kb-filter-type-text: " ).append( filterTypeText ).append( ";" )
                    .append( " -kb-filter-nomatch-bg: " ).append( Utils.toWebColor( filterNoMatchBg ) ).append( ";" )
                    .append( " -kb-filter-nomatch-wash: " ).append( Utils.toRgba( filterNoMatchBg, 0.16 ) ).append( ";" )
                    .append( " -kb-filter-nomatch-text: " ).append( filterNoMatchText ).append( ";" )
                    .append( " -kb-menu-bg: " ).append( Utils.toWebColor( menuBg ) ).append( ";" )
                    .append( " -kb-menu-hover-bg: " ).append( Utils.toWebColor( menuHover ) ).append( ";" )
                    .append( " -kb-menu-hover-text: " ).append( menuHoverText ).append( ";" )
                    .append( " -kb-status-ok: " ).append( statusOk ).append( ";" )
                    .append( " -kb-status-err: " ).append( statusErr ).append( ";" )
                    .append( " -kb-status-info: " ).append( statusInfo ).append( ";" )
                    .append( " -main-bg: " ).append( Utils.toWebColor( dialogBg ) ).append( ";" )
                    .append( " -accent: " ).append( accent ).append( ";" )
                    .append( " -accent-soft: " ).append( accentSoft ).append( ";" )
                    .append( " -accent-text: " ).append( accentText ).append( ";" )
                    .append( " -kb-accent-gold: " ).append( accentGold ).append( ";" )
                    .append( " -text: " ).append( shellText ).append( ";" )
                    .append( " -text-dim: " ).append( shellTextDim ).append( ";" )
                    .append( " -fx-text-base-color: " ).append( shellText ).append( ";" )
                    .append( " -fx-text-background-color: " ).append( shellText ).append( ";" )
                    .append( " -btn-text: " ).append( shellText ).append( ";" );

            if ( lightShell && ( buttonColor == null || buttonColor.isEmpty() ) ) {
                sb.append( " -btn-outline: rgba(15, 23, 42, 0.25);" )
                        .append( " -btn-top: #ffffff;" )
                        .append( " -btn-bottom: #f1f5f9;" )
                        .append( " -btn-hover-top: #ffffff;" )
                        .append( " -btn-hover-bottom: #e2e8f0;" );
            }
            if ( screenshotViewer != null ) {
                screenshotViewer.setThemeShellColor( shell );
            }
        }
        catch ( Exception ignored ) {
        }
        if ( buttonColor != null && !buttonColor.isEmpty() ) {
            try {
                Color base = Color.web( buttonColor );
                boolean lightBtn = Utils.contrastInk( base ).getRed() < 0.5;
                Color topCol = base.deriveColor( 0, 1.0, lightBtn ? 1.02 : 1.12, 1.0 );
                Color botCol = base.deriveColor( 0, 1.0, lightBtn ? 0.96 : 0.72, 1.0 );
                Color btnFaceMid = topCol.interpolate( botCol, 0.5 );
                String top = Utils.toWebColor( topCol );
                String bottom = Utils.toWebColor( botCol );
                String hoverTop = Utils.toWebColor( base.deriveColor( 0, 1.0, lightBtn ? 1.04 : 1.24, 1.0 ) );
                String hoverBottom = Utils.toWebColor( base.deriveColor( 0, 1.0, lightBtn ? 0.93 : 0.84, 1.0 ) );
                sb.append( " -btn-outline: " ).append( lightBtn ? "rgba(15, 23, 42, 0.25)" : "rgba(0, 0, 0, 0.52)" ).append( ";" )
                        .append( " -btn-top: " ).append( top ).append( ";" )
                        .append( " -btn-bottom: " ).append( bottom ).append( ";" )
                        .append( " -btn-hover-top: " ).append( hoverTop ).append( ";" )
                        .append( " -btn-hover-bottom: " ).append( hoverBottom ).append( ";" )
                        .append( " -btn-text: " ).append( lightBtn ? "#1e293b" : Utils.toWebColor( Utils.contrastInk( btnFaceMid ) ) ).append( ";" );
            }
            catch ( Exception ignored ) {
            }
        }
        activeThemeStyle = sb.toString();
        globalPane.setStyle( activeThemeStyle );
        for ( Window w : Window.getWindows() ) {
            applyThemeToWindow( w );
        }
        if ( baseDir != null && Files.exists( baseDir.resolve( "help.html" ) ) ) {
            writeHelpThemeFile();
        }
        if ( notePad != null ) {
            notePad.refreshDocumentBackground();
        }
    }

    private void applyThemeToWindow( Window w ) {
        if ( w == null || w == stage || activeThemeStyle.isEmpty() || !isOwnedByMainStage( w ) ) {
            return;
        }
        if ( w.getScene() == null || w.getScene().getRoot() == null ) {
            return;
        }
        if ( w instanceof PopupWindow ) {
            syncNoShadowsClass( w.getScene().getRoot(), dropShadowsEnabled );
            w.getScene().getRoot().setStyle( activeThemeStyle );
        }
        else if ( w instanceof Stage && w.getScene().getRoot() instanceof DialogPane dp ) {
            syncNoShadowsClass( dp, dropShadowsEnabled );
            dp.setStyle( activeThemeStyle );
        }
    }

    private boolean isOwnedByMainStage( Window w ) {
        if ( w == null || stage == null ) {
            return false;
        }
        Window cur = w;
        int guard = 0;
        while ( cur != null && guard++ < 16 ) {
            Window owner = null;
            if ( cur instanceof PopupWindow pw ) {
                owner = pw.getOwnerWindow();
            }
            else if ( cur instanceof Stage st ) {
                owner = st.getOwner();
            }
            if ( owner == stage ) {
                return true;
            }
            cur = owner;
        }
        return false;
    }

    private static Color liftToolBaseColor( Color raw ) {
        Color base = raw != null ? raw : Color.web( "#343c4d" );
        boolean lightBase = Utils.contrastInk( base ).getRed() < 0.5;
        if ( !lightBase && base.getBrightness() < 0.24 ) {
            double blend = Math.min( 0.65, ( 0.28 - base.getBrightness() ) * 1.8 );
            return base.interpolate( Color.web( "#4a5568" ), Math.max( 0.25, blend ) );
        }
        return base;
    }

    private void applyToolButtonsColors( Color color ) {
        if ( color == null ) {
            return;
        }
        if ( commandBar != null ) {
            commandBar.setButtonsColor( color );
        }
        if ( notePad != null ) {
            notePad.setButtonsColor( color );
        }
        if ( screenshotViewer != null ) {
            screenshotViewer.setButtonsColor( color );
        }
        if ( diagramEditor != null ) {
            diagramEditor.setButtonsColor( color );
        }
        if ( timeTools != null ) {
            timeTools.setButtonsColor( color );
        }
        if ( notePad != null ) {
            notePad.refreshDocumentBackground();
        }
    }

    private void applyButtonColor( Color color ) {
        if ( color == null ) {
            return;
        }
        applyThemeStyles();
        Color toolCol = liftToolBaseColor( color );
        if ( keyMap != null ) {
            keyMap.setAllButtonsColor( color );
        }
        applyToolButtonsColors( toolCol );
    }

    private boolean applyRainbowTheme( String paletteId ) {
        if ( paletteId == null || paletteId.isEmpty() || keyMap == null ) {
            return false;
        }
        applyThemeStyles();
        boolean applied = keyMap.applyRainbowPalette( paletteId );
        if ( !applied ) {
            return false;
        }
        Color baseToolColor = liftToolBaseColor( Color.web( buttonColor.isEmpty() ? DEFAULT_BUTTON_COLOR : buttonColor ) );
        applyToolButtonsColors( baseToolColor );
        return true;
    }

    private void applyKeysFontWeight( boolean bold ) {
        if ( keyMap != null ) {
            keyMap.setAllButtonsBold( bold );
        }
    }

    private void applyEntriesFontWeight( boolean bold ) {
        if ( commandBar != null ) {
            commandBar.setButtonsBold( bold );
        }
    }

    private static void setRowKeys( HBox row, double rowHeight, Node... keys ) {
        for ( Node key : keys ) {
            if ( key instanceof Region r ) {
                r.setMaxWidth( Double.MAX_VALUE );
                r.setMinHeight( rowHeight );
                r.setPrefHeight( rowHeight );
            }
            HBox.setHgrow( key, Priority.ALWAYS );
        }
        row.getChildren().setAll( keys );
    }

    private void populateMainRows( boolean compact ) {
        if ( mainRow2 == null || mainRow3 == null || mainRow4 == null || mainRow5 == null || mainRow6 == null ) {
            return;
        }
        if ( compact ) {
            setRowKeys(
                    mainRow2, KEY_ROW_HEIGHT,
                    keyMap.BACKSTICK, keyMap.DIGIT1, keyMap.DIGIT2, keyMap.DIGIT3, keyMap.DIGIT4, keyMap.DIGIT5,
                    keyMap.DIGIT6, keyMap.DIGIT7, keyMap.DIGIT8, keyMap.DIGIT9, keyMap.DIGIT0, keyMap.MINUS, keyMap.EQUAL_L
            );
            setRowKeys(
                    mainRow3, KEY_ROW_HEIGHT,
                    keyMap.TAB, keyMap.Q, keyMap.W, keyMap.E, keyMap.R, keyMap.T_key, keyMap.Y,
                    keyMap.U, keyMap.I, keyMap.O, keyMap.P, keyMap.L_BRACKET, keyMap.R_BRACKET
            );
            setRowKeys(
                    mainRow4, KEY_ROW_HEIGHT,
                    keyMap.CAPSLOCK, keyMap.A, keyMap.S, keyMap.D, keyMap.F, keyMap.G,
                    keyMap.H, keyMap.J, keyMap.K, keyMap.L, keyMap.SEMICOLON, keyMap.QUOTE
            );
            setRowKeys(
                    mainRow5, KEY_ROW_HEIGHT,
                    keyMap.SHIFT, keyMap.FR, keyMap.Z, keyMap.X, keyMap.C, keyMap.V, keyMap.B,
                    keyMap.N, keyMap.M, keyMap.COMMA, keyMap.PERIOD, keyMap.SLASH, keyMap.BACKSLASH
            );
            setRowKeys(
                    mainRow6, KEY_ROW_HEIGHT,
                    keyMap.CTRL, keyMap.ALT, keyMap.WINDOWS, keyMap.SPACE, keyMap.ENTER
            );
        }
        else {
            setRowKeys(
                    mainRow2, KEY_ROW_HEIGHT,
                    keyMap.BACKSTICK, keyMap.DIGIT1, keyMap.DIGIT2, keyMap.DIGIT3, keyMap.DIGIT4, keyMap.DIGIT5,
                    keyMap.DIGIT6, keyMap.DIGIT7, keyMap.DIGIT8, keyMap.DIGIT9, keyMap.DIGIT0, keyMap.MINUS, keyMap.EQUAL_L,
                    keyMap.BACKSPACE
            );
            setRowKeys(
                    mainRow3, KEY_ROW_HEIGHT,
                    keyMap.TAB, keyMap.Q, keyMap.W, keyMap.E, keyMap.R, keyMap.T_key, keyMap.Y,
                    keyMap.U, keyMap.I, keyMap.O, keyMap.P, keyMap.L_BRACKET, keyMap.R_BRACKET,
                    keyMap.DELETE
            );
            setRowKeys(
                    mainRow4, KEY_ROW_HEIGHT,
                    keyMap.CAPSLOCK, keyMap.A, keyMap.S, keyMap.D, keyMap.F, keyMap.G,
                    keyMap.H, keyMap.J, keyMap.K, keyMap.L, keyMap.SEMICOLON, keyMap.QUOTE,
                    keyMap.ENTER
            );
            setRowKeys(
                    mainRow5, KEY_ROW_HEIGHT,
                    keyMap.SHIFT, keyMap.FR, keyMap.Z, keyMap.X, keyMap.C, keyMap.V, keyMap.B,
                    keyMap.N, keyMap.M, keyMap.COMMA, keyMap.PERIOD, keyMap.SLASH, keyMap.BACKSLASH,
                    keyMap.RSHIFT
            );
            setRowKeys(
                    mainRow6, KEY_ROW_HEIGHT,
                    keyMap.CTRL, keyMap.WINDOWS, keyMap.ALT, keyMap.SPACE,
                    keyMap.RALT, keyMap.RWIN, keyMap.MENU, keyMap.RCTRL
            );
        }
    }

    private void setCompactLayoutMode( boolean compact ) {
        syncingCompactLayout = true;
        try {
            compactLayout = compact;
            if ( compactLayoutCheckBox != null && compactLayoutCheckBox.isSelected() != compact ) {
                compactLayoutCheckBox.setSelected( compact );
            }
            if ( keyMap != null && keyMap.layoutModeBtn.isOn() != compact ) {
                keyMap.layoutModeBtn.setOnExternaly( compact );
            }
            applyKeyboardLayoutMode( compact );
            saveSettings();
        }
        finally {
            syncingCompactLayout = false;
        }
    }

    private void applyKeyboardLayoutMode( boolean compact ) {
        if ( keySender != null ) {
            keySender.disableModifiers();
        }
        keyMap.setCompactLayout( compact );
        populateMainRows( compact );
        keyMap.styleKeys( KEYBOARD_WIDTH, NUM_TC, NAV_TC, FUN_TC );
        if ( !customGroupStyles.isEmpty() ) {
            keyMap.applyGroupStyles(
                    customGroupStyles,
                    KeyMap.getRainbowModOnHex( rainbowTheme ),
                    KeyMap.getRainbowLockOnHex( rainbowTheme ),
                    buttonColor.isEmpty() ? DEFAULT_BUTTON_COLOR : buttonColor
            );
        }
        else if ( rainbowTheme != null && !rainbowTheme.isEmpty() ) {
            keyMap.applyRainbowPalette( rainbowTheme );
        }
        else if ( buttonColor != null && !buttonColor.isEmpty() ) {
            try {
                Color parsed = Color.web( buttonColor );
                if ( !colorsMatch( buttonColor, DEFAULT_BUTTON_COLOR ) || Utils.contrastInk( parsed ).getRed() < 0.5 ) {
                    keyMap.setAllButtonsColor( parsed );
                }
            }
            catch ( Exception ignored ) {
            }
        }
        applyKeysFontWeight( boldButtons );
        applyEntriesFontWeight( boldEntries );
        keyboard.requestLayout();
    }

    private static void syncNoShadowsClass( Node node, boolean shadowsEnabled ) {
        if ( node == null ) {
            return;
        }
        if ( shadowsEnabled ) {
            node.getStyleClass().remove( "kb-no-shadows" );
        }
        else if ( !node.getStyleClass().contains( "kb-no-shadows" ) ) {
            node.getStyleClass().add( "kb-no-shadows" );
        }
    }

    private void applyDropShadows( boolean enabled ) {
        syncNoShadowsClass( globalPane, enabled );
        shadowBg.setVisible( enabled );
        for ( Window w : Window.getWindows() ) {
            if ( w != null && w != stage && isOwnedByMainStage( w )
                 && w.getScene() != null && w.getScene().getRoot() != null ) {
                syncNoShadowsClass( w.getScene().getRoot(), enabled );
            }
        }
        if ( screenshotViewer != null ) {
            screenshotViewer.setDropShadowsEnabled( enabled );
        }
    }

    private void bindScreenBoundsListeners( Stage target ) {
        activeScreenScaleListener = ( obs, oldS, newS ) -> Platform.runLater( () -> fitStageToVisualBounds( target ) );
        attachToActiveScreen( resolveBestScreen( target ) );
        if ( target != null ) {
            target.outputScaleXProperty().addListener( activeScreenScaleListener );
            target.outputScaleYProperty().addListener( activeScreenScaleListener );
        }
        Screen.getScreens().addListener( (ListChangeListener<Screen>) change ->
                Platform.runLater( () -> {
                attachToActiveScreen( resolveBestScreen( target ) );
                fitStageToVisualBounds( target );
                } )
        );
    }

    private void attachToActiveScreen( Screen screen ) {
        activeScreen = screen != null ? screen : Screen.getPrimary();
    }

    private void syncVisualBoundsIfChanged() {
        if ( stage == null || stage.isIconified() ) {
            return;
        }
        Screen chosen = resolveBestScreen( stage );
        Rectangle2D vb = chosen.getVisualBounds();
        if ( screenBounds == null || !screenBounds.equals( vb ) ) {
            fitStageToVisualBounds( stage );
        }
    }

    private Screen resolveBestScreen( Stage target ) {
        if ( target != null && target.isShowing() && target.getWidth() > 0 && target.getHeight() > 0 ) {
            double cx = target.getX() + target.getWidth() / 2.0;
            double cy = target.getY() + target.getHeight() / 2.0;
            for ( Screen s : Screen.getScreens() ) {
                if ( s.getBounds().contains( cx, cy ) ) {
                    return s;
                }
            }
        }
        if ( activeScreen != null && Screen.getScreens().contains( activeScreen ) ) {
            return activeScreen;
        }
        return Screen.getPrimary();
    }

    private void fitStageToVisualBounds( Stage target ) {
        if ( target == null ) {
            return;
        }
        Screen chosen = resolveBestScreen( target );
        attachToActiveScreen( chosen );
        Rectangle2D vb = chosen.getVisualBounds();
        this.screenBounds = vb;
        this.screenWidth = vb.getWidth();
        this.screenHeight = vb.getHeight();
        target.setX( vb.getMinX() );
        target.setY( vb.getMinY() );
        target.setWidth( vb.getWidth() );
        target.setHeight( vb.getHeight() );
        if ( overlay != null ) {
            overlay.setPrefSize( vb.getWidth(), vb.getHeight() );
        }
        if ( win32Bridge != null ) {
            win32Bridge.resetLastPinnedRect();
        }
        clampKeyboardIntoBounds();
    }

    private void resetAllColors() {
        applyThemeStyles();
        Color defaultTool = Color.web( DEFAULT_TOOL_COLOR );
        boolean isDefaultLight = Utils.contrastInk( defaultTool ).getRed() < 0.5;
        if ( keyMap != null ) {
            if ( isDefaultLight ) {
                keyMap.setAllButtonsColor( defaultTool );
            }
            else {
                keyMap.applyDefaultZoneColors();
                keyMap.styleKeys( KEYBOARD_WIDTH, NUM_TC, NAV_TC, FUN_TC );
            }
        }
        if ( commandBar != null ) {
            if ( isDefaultLight ) {
                commandBar.setButtonsColor( defaultTool );
            }
            else {
                commandBar.resetButtonsColor();
            }
        }
        if ( notePad != null ) {
            notePad.setButtonsColor( defaultTool );
        }
        if ( screenshotViewer != null ) {
            screenshotViewer.setButtonsColor( defaultTool );
        }
        if ( diagramEditor != null ) {
            diagramEditor.setButtonsColor( defaultTool );
        }
        if ( timeTools != null ) {
            timeTools.setButtonsColor( defaultTool );
        }
        if ( notePad != null ) {
            notePad.refreshDocumentBackground();
        }
    }

    private App resolveApp( String processPath ) {
        String normalized = processPath == null ? "" : processPath;
        for ( App existing : allApps ) {
            if ( existing.path.equalsIgnoreCase( normalized ) ) {
                return existing;
            }
        }
        String appName = extractAppName( normalized );
        List<String> kinds = bridgeRegistry.defaultKindsFor( appName, baseDir );
        App created = new App( normalized, kinds );
        allApps.add( created );
        return created;
    }

    private void pickGui( WinDef.HWND hwnd ) {
        String processPath = TypeAndCommandHub.exePathOfPid( win32Bridge.getWindowPid( hwnd ) );
        activeAppProperty.setValue( resolveApp( processPath ) );
    }

    private static String extractAppName( String path ) {
        if ( path != null && path.contains( "\\" ) ) {
            String r = path.substring( path.lastIndexOf( "\\" ) + 1 );
            if ( r.contains( "." ) ) {
                return r.substring( 0, r.lastIndexOf( "." ) );
            }
            return r;
        }
        return "undefined";
    }

    private void recenterKeyboard() {
        double w = kbp.getWidth() > 0 ? kbp.getWidth() : KEYBOARD_WIDTH;
        double h = kbp.getHeight() > 0 ? kbp.getHeight() : KEYBOARD_HEIGHT;
        double boundsW = screenBounds.getWidth() > 0 ? screenBounds.getWidth() : screenWidth;
        double boundsH = screenBounds.getHeight() > 0 ? screenBounds.getHeight() : screenHeight;
        kbp.setScaleX( 1.0 );
        kbp.setScaleY( 1.0 );
        kbp.setTranslateX( 0 );
        kbp.setTranslateY( 0 );
        kbp.setLayoutX( Math.max( 10, ( boundsW - w ) / 2 ) );
        kbp.setLayoutY( Math.max( 10, boundsH - h - 40 ) );
    }

    private static Cursor loadCursorOrDefault( String resourcePath ) {
        try ( InputStream is = Keyboard.class.getResourceAsStream( resourcePath ) ) {
            if ( is != null ) {
                Image img = new Image( is );
                return new ImageCursor( img, 6, 2 );
            }
        }
        catch ( Exception ignored ) {
        }
        return Cursor.DEFAULT;
    }

    private static void addStageIcons( Stage targetStage, String... resourcePaths ) {
        for ( String path : resourcePaths ) {
            try ( InputStream is = Keyboard.class.getResourceAsStream( path ) ) {
                if ( is != null ) {
                    targetStage.getIcons().add( new Image( is ) );
                }
            }
            catch ( Exception ignored ) {
            }
        }
    }

    private void applyKeySpacing( double sp ) {
        keySpacing = Math.clamp( sp, 0.0, 4.0 );
        if ( tableBox != null ) {
            tableBox.setSpacing( keySpacing );
        }
        if ( tableNumBox != null ) {
            tableNumBox.setSpacing( keySpacing );
        }
        for ( HBox row : keyRows ) {
            row.setSpacing( keySpacing );
        }
        double topBottomPad = Math.max( keySpacing * 1.9, 4.5 );
        double totalTopRowH = TOP_ROW_HEIGHT + topBottomPad;
        for ( HBox row : topKeyRows ) {
            row.setMinHeight( totalTopRowH );
            row.setPrefHeight( totalTopRowH );
            row.setMaxHeight( totalTopRowH );
            row.setPadding( new Insets( 0, 0, topBottomPad, 0 ) );
            VBox.setVgrow( row, Priority.NEVER );
        }
        if ( !topKeyRows.isEmpty() ) {
            topKeyRows.get( topKeyRows.size() - 1 ).setSpacing( Math.max( keySpacing, 3 ) );
        }
        container.setSpacing( Math.max( keySpacing * 1.2, 3.5 ) );
    }

    private HBox createRow( double rowHeight, Node... keys ) {
        for ( Node key : keys ) {
            if ( key instanceof Region r ) {
                r.setMaxWidth( Double.MAX_VALUE );
                r.setMinHeight( rowHeight );
                r.setPrefHeight( rowHeight );
                // r.setMaxHeight( rowHeight );
            }
            HBox.setHgrow( key, Priority.ALWAYS );
        }

        HBox row = new HBox( keys );
        VBox.setVgrow( row, Priority.ALWAYS );
        row.setAlignment( Pos.CENTER );
        row.setMinHeight( rowHeight );
        row.setPrefHeight( rowHeight );
        // row.setMaxHeight( rowHeight );
        row.setSpacing( keySpacing );
        return row;
    }

    private String activePresetLabel() {
        return THEME_PRESETS.stream()
                .filter( p -> colorsMatch( p.shellHex(), outerColor )
                              && colorsMatch( p.btnHex(), buttonColor ) )
                .map( ThemePreset::label )
                .findFirst()
                .orElse( "Custom theme" );
    }

    private static String escapeJsString( String s ) {
        if ( s == null ) {
            return "";
        }
        return s.replace( "\\", "\\\\" ).replace( "\"", "\\\"" ).replace( "\r", "" ).replace( "\n", "" );
    }

    private void writeHelpThemeFile() {
        try {
            Color shell = Color.web( outerColor );
            boolean lightShell = Utils.contrastInk( shell ).getRed() < 0.5;
            String accent = lightShell ? "#2563eb" : "#60a5fa";
            String btnHex = buttonColor == null ? "" : buttonColor;
            String presetName = activePresetLabel();
            String js = "if (window.applyTypeAndCommandTheme) {\n"
                        + "  window.applyTypeAndCommandTheme({\n"
                        + "    outerColor: \"" + escapeJsString( outerColor ) + "\",\n"
                        + "    buttonColor: \"" + escapeJsString( btnHex ) + "\",\n"
                        + "    accent: \"" + accent + "\",\n"
                        + "    lightShell: " + lightShell + ",\n"
                        + "    presetName: \"" + escapeJsString( presetName ) + "\"\n"
                        + "  });\n"
                        + "}\n";
            Files.createDirectories( baseDir );
            Files.writeString( baseDir.resolve( "help-theme.js" ), js, StandardCharsets.UTF_8 );
        }
        catch ( Exception ignored ) {
        }
    }

    private void copyHelpImages() {
        try ( InputStream indexIn = getClass().getResourceAsStream( "/help-images/index.txt" ) ) {
            if ( indexIn == null ) {
                return;
            }
            Path imagesDir = baseDir.resolve( "help-images" );
            Files.createDirectories( imagesDir );
            String indexText = new String( indexIn.readAllBytes(), StandardCharsets.UTF_8 );
            for ( String rawLine : indexText.split( "\\R" ) ) {
                String name = rawLine.trim();
                if ( name.isEmpty() || name.contains( "/" ) || name.contains( "\\" ) || name.contains( ".." ) ) {
                    continue;
                }
                try ( InputStream imgIn = getClass().getResourceAsStream( "/help-images/" + name ) ) {
                    if ( imgIn != null ) {
                        Files.copy( imgIn, imagesDir.resolve( name ), StandardCopyOption.REPLACE_EXISTING );
                    }
                }
            }
        }
        catch ( Exception ignored ) {
        }
    }

    private void openHelpDocument() {
        Thread helpThread = new Thread( () -> {
        try {
            Path target = baseDir.resolve( "help.html" );
            Files.createDirectories( baseDir );
            try ( InputStream in = getClass().getResourceAsStream( "/help.html" ) ) {
                if ( in == null ) {
                    return;
                }
                Files.copy( in, target, StandardCopyOption.REPLACE_EXISTING );
            }
            copyHelpImages();
            writeHelpThemeFile();
            String uri = target.toUri().toString();
            Platform.runLater( () -> {
            try {
                getHostServices().showDocument( uri );
            }
            catch ( Exception ex ) {
                if ( Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported( Desktop.Action.BROWSE ) ) {
                    try {
                        Desktop.getDesktop().browse( target.toUri() );
                    }
                    catch ( Exception ignored ) {
                    }
                }
            }
            } );
        }
        catch ( Exception ignored ) {
        }
        }, "typeandcommand-open-help" );
        helpThread.setDaemon( true );
        helpThread.start();
    }

    private void ensureKeyboardInFront() {
        if ( reorderingZ || globalPane == null || kbp == null ) {
            return;
        }
        reorderingZ = true;
        try {
            kbp.toFront();
            if ( commandBar != null ) {
                commandBar.raisePopupsAboveKeyboard();
            }
            if ( settingsDialog != null && settingsDialog.isVisible() ) {
                settingsDialog.toFront();
            }
            if ( keyMap != null && keyMap.pin != null && keyMap.pin.isVisible() ) {
                keyMap.pin.toFront();
            }
            if ( globalPane.getChildren().contains( overlay ) ) {
                overlay.toFront();
            }
            if ( licenseOverlayPane != null && licenseOverlayPane.isVisible() ) {
                licenseOverlayPane.toFront();
            }
        }
        finally {
            reorderingZ = false;
        }
    }

    private void stopKeyboardDrag() {
        draggingKeyboard = false;
        globalFadeCancelledByMove = false;
        if ( fadeKeyboardMaxMin != null ) {
            fadeKeyboardMaxMin.stop();
        }
        if ( fadeKeyboardMinMax != null ) {
            fadeKeyboardMinMax.stop();
        }
        if ( kbp == null ) {
            return;
        }
        kbp.setCursor( customCursor );
        clampKeyboardIntoBounds();
        setGlobalFadeHeld( false );
    }

    private void addHandlers() {
        scene.addEventFilter( MouseEvent.MOUSE_PRESSED, event -> {
        if ( event.getButton() == MouseButton.PRIMARY ) {
            globalFadeCancelledByMove = false;
        }
        } );

        kbp.addEventFilter( MouseEvent.MOUSE_PRESSED, event -> {
        if ( draggingKeyboard ) {
            stopKeyboardDrag();
        }
        syncVisualBoundsIfChanged();
        ensureKeyboardInFront();
        if ( event.getButton() != MouseButton.PRIMARY || !isTargetAcceptedForKeyBoard( event ) ) {
            return;
        }
        draggingKeyboard = true;
        globalFadeCancelledByMove = false;
        keyboardPressScreenX = event.getScreenX();
        keyboardPressScreenY = event.getScreenY();
        kbp.setCursor( Cursor.MOVE );
        setGlobalFadeHeld( true );
        initialX = event.getScreenX() - kbp.getLayoutX();
        initialY = event.getScreenY() - kbp.getLayoutY();
        event.consume();
        } );

        scene.addEventFilter( MouseEvent.MOUSE_DRAGGED, event -> {
        if ( !draggingKeyboard ) {
            return;
        }
        if ( !event.isPrimaryButtonDown() ) {
            stopKeyboardDrag();
            return;
        }
        if ( globalFadeHeld && Math.hypot( event.getScreenX() - keyboardPressScreenX, event.getScreenY() - keyboardPressScreenY ) >= FADE_CANCEL_MOVE_PX ) {
            globalFadeCancelledByMove = true;
            setGlobalFadeHeld( false );
        }
        kbp.setLayoutX( event.getScreenX() - initialX );
        kbp.setLayoutY( event.getScreenY() - initialY );
        event.consume();
        } );

        scene.addEventFilter( MouseEvent.MOUSE_RELEASED, event -> {
        if ( event.getButton() == MouseButton.PRIMARY ) {
            globalFadeCancelledByMove = false;
            if ( globalFadeHeld ) {
                setGlobalFadeHeld( false );
            }
        }
        if ( !draggingKeyboard ) {
            return;
        }
        stopKeyboardDrag();
        event.consume();
        } );

        scene.addEventFilter( MouseEvent.MOUSE_MOVED, event -> {
        if ( !event.isPrimaryButtonDown() ) {
            globalFadeCancelledByMove = false;
            if ( globalFadeHeld ) {
                setGlobalFadeHeld( false );
            }
        }
        if ( draggingKeyboard && !event.isPrimaryButtonDown() ) {
            stopKeyboardDrag();
        }
        } );

        kbp.addEventFilter( MouseEvent.MOUSE_CLICKED, event -> {
        if ( event.getButton() != MouseButton.PRIMARY
             || event.getClickCount() != 2
             || !isTargetAcceptedForKeyBoard( event ) ) {
            return;
        }
        commandBar.activateCommandLine();
        event.consume();
        } );

        overlay.setOnMousePressed( e -> {
        screenshotViewer.startX = e.getScreenX();
        screenshotViewer.startY = e.getScreenY();
        if ( !overlay.getChildren().contains( screenshotViewer.rect ) ) {
            overlay.getChildren().add( screenshotViewer.rect );
        }
        e.consume();
        } );

        overlay.setOnMouseDragged( e -> {
        screenshotViewer.endX = e.getScreenX();
        screenshotViewer.endY = e.getScreenY();
        screenshotViewer.rect.setX( Math.min( screenshotViewer.startX, screenshotViewer.endX ) - globalPane.getLayoutX() );
        screenshotViewer.rect.setY( Math.min( screenshotViewer.startY, screenshotViewer.endY ) - globalPane.getLayoutY() );
        screenshotViewer.rect.setWidth( Math.abs( screenshotViewer.endX - screenshotViewer.startX ) );
        screenshotViewer.rect.setHeight( Math.abs( screenshotViewer.endY - screenshotViewer.startY ) );
        e.consume();
        } );

        overlay.setOnMouseReleased( e -> {
        overlay.getChildren().remove( screenshotViewer.rect );
        screenshotViewer.endX = e.getScreenX();
        screenshotViewer.endY = e.getScreenY();
        screenshotViewer.setSelection( new Rectangle(
                (int) ( Math.min( screenshotViewer.startX, screenshotViewer.endX ) - overlay.getLayoutX() ),
                (int) ( Math.min( screenshotViewer.startY, screenshotViewer.endY ) - overlay.getLayoutY() ),
                (int) Math.max( 1, Math.abs( screenshotViewer.endX - screenshotViewer.startX ) ),
                (int) Math.max( 1, Math.abs( screenshotViewer.endY - screenshotViewer.startY ) )
        ) );
        screenshotViewer.captureAndShow();
        Utils.delayAction( 100., event -> screenshotModeProperty.setValue( false ) );
        screenshotViewer.relocate( screenshotViewer.startX - 10, screenshotViewer.startY - 36 );
        e.consume();
        } );
    }

    private void addBindings() {
        screenshotModeProperty.addListener( ( obs, oldVal, newVal ) -> {
        if ( newVal ) {
            if ( !globalPane.getChildren().contains( overlay ) ) {
                globalPane.getChildren().add( overlay );
            }
            if ( !overlay.getStyleClass().contains( "kb-overlay-active" ) ) {
                overlay.getStyleClass().add( "kb-overlay-active" );
            }
            visibleNodes.clear();
            visibleNodes.addAll( globalPane.getChildren().filtered( node -> node.isVisible() && node != overlay ) );
            visibleNodes.forEach( node -> node.setVisible( false ) );
        }
        else {
            globalPane.getChildren().remove( overlay );
            overlay.getStyleClass().remove( "kb-overlay-active" );
            visibleNodes.forEach( node -> node.setVisible( true ) );
            visibleNodes.clear();
        }
        } );

        activeAppProperty.addListener( ( obs, oldApp, newApp ) -> Platform.runLater( () -> {
        commandBar.hidePopups();
        if ( newApp == null ) {
            commandBar.guisListView.setItems( FXCollections.observableArrayList() );
            guiProperty.set( null );
            commandBar.entries.clear();
            commandBar.updateGuiSugHeight();
            return;
        }
        commandBar.refreshBridgeStatus();
        commandBar.guisListView.setItems( newApp.guis );
        Gui initialGui = newApp.selectedGui;
        if ( initialGui == null || !newApp.guis.contains( initialGui ) ) {
            initialGui = newApp.guis.isEmpty() ? null : newApp.guis.get( 0 );
        }
        if ( guiProperty.get() == initialGui ) {
            commandBar.syncSelectedGui( initialGui );
        }
        else {
            guiProperty.set( initialGui );
        }
        commandBar.sortGuisSafely();
        commandBar.updateGuiSugHeight();
        } ) );

        win32Bridge.hwndProperty().addListener( ( obs, oldVal, newVal ) -> {
        if ( newVal != null ) {
            pickGui( newVal );
        }
        } );

        win32Bridge.pinnedHwndProperty().addListener( ( obs, oldVal, newVal ) -> {
        if ( oldVal != null && !Objects.equals( oldVal, newVal ) ) {
            win32Bridge.setNormal( oldVal );
        }
        keyMap.pin.setOnExternaly( newVal != null );
        if ( newVal == null ) {
            keyMap.pin.setVisible( false );
            win32Bridge.resetLastPinnedRect();
        }
        else {
            win32Bridge.pinWindow( newVal );
            win32Bridge.resetLastPinnedRect();
            win32Bridge.updateOverlayPosition( newVal, keyMap.pin, screenBounds );
        }
        } );

        win32Bridge.middleMousePressedProperty().addListener( ( obs, oldVal, newVal ) -> {
        if ( LicenseManager.getInstance().isAllowed()
             && newVal
             && !globalPane.isHover()
             && keyMap.middleButtonModeButton.isOn()
             && robot != null ) {
            minimizeMaximize();
            robot.mousePress( InputEvent.BUTTON1_DOWN_MASK );
            robot.mouseRelease( InputEvent.BUTTON1_DOWN_MASK );
        }
        } );

        LicenseManager lm = LicenseManager.getInstance();
        lm.stateProperty().addListener( ( obs, o, n ) -> syncLicenseLockState() );
        lm.initialCheckCompletedProperty().addListener( ( obs, o, n ) -> syncLicenseLockState() );
    }

    private void syncLicenseLockState() {
        Runnable apply = () -> {
        LicenseManager lm = LicenseManager.getInstance();
        if ( !lm.initialCheckCompletedProperty().get() ) {
            return;
        }
        boolean allowed = lm.isAllowed();
        if ( !allowed ) {
            draggingKeyboard = false;
            restoreGlobalFadeImmediate();
            if ( fadeKeyboardMaxMin != null ) {
                fadeKeyboardMaxMin.stop();
            }
            if ( fadeKeyboardMinMax != null ) {
                fadeKeyboardMinMax.stop();
            }
        }
        kbp.setDisable( !allowed );
        kbp.setOpacity( allowed ? 1.0 : 0.25 );
        if ( !allowed ) {
            keySender.disableModifiers();
            commandBar.hidePopups();
            keyMap.settingsBtn.setOnExternaly( false );
            keyMap.aboutBtn.setOnExternaly( false );
            keyMap.licensesBtn.setOnExternaly( false );
            keyMap.ssvBtn.setOnExternaly( false );
            keyMap.notePadBtn.setOnExternaly( false );
            keyMap.diagramBtn.setOnExternaly( false );
            keyMap.timeBtn.setOnExternaly( false );
            keyMap.pinButton.setOnExternaly( false );
            if ( licenseOverlayPane != null ) {
                ensureKeyboardInFront();
            }
        }
        };
        if ( Platform.isFxApplicationThread() ) {
            apply.run();
        }
        else {
            Platform.runLater( apply );
        }
    }

    private void hookLangSetups() {
        layoutComboBox.setCellFactory( lv -> new ListCell<>() {
            private final ImageView flag = new ImageView();
            private final Tooltip cellTooltip = new Tooltip();

            {
                flag.setFitWidth( 22 );
                flag.setFitHeight( 15 );
                flag.setPreserveRatio( false );
                setAlignment( Pos.CENTER );
            }

            @Override
            protected void updateItem( KeyboardLayout layout, boolean empty ) {
                super.updateItem( layout, empty );
                setText( null );
                if ( empty || layout == null ) {
                    setGraphic( null );
                    setTooltip( null );
                }
                else {
                    Image img = flagMapper.getFlagImage( layout, "/flags/" );
                    if ( img != null ) {
                        flag.setImage( img );
                    }
                    cellTooltip.setText( layout.getName() );
                    setTooltip( cellTooltip );
                    setGraphic( flag );
                }
            }
        } );
        layoutComboBox.setButtonCell( layoutComboBox.getCellFactory().call( null ) );
        layoutComboBox.setPrefWidth( 58 );
        layoutComboBox.setFocusTraversable( false );
        layoutComboBox.getStyleClass().add( "layout-combo" );
        Tooltip layoutTooltip = new Tooltip();
        Runnable syncLayoutTooltip = () -> {
        KeyboardLayout selected = layoutComboBox.getValue();
        if ( selected != null && selected.getName() != null && !selected.getName().isBlank() ) {
            layoutTooltip.setText( selected.getName() + "\nClick to switch keyboard language / layout" );
        }
        else {
            layoutTooltip.setText( "Switch Keyboard Language / Layout" );
        }
        };
        layoutComboBox.setTooltip( layoutTooltip );
        layoutComboBox.valueProperty().addListener( ( obs, oldVal, newVal ) -> syncLayoutTooltip.run() );

        layoutWatcher.setOnLayoutsListChanged( () -> {
        KeyboardLayout prev = layoutComboBox.getValue();
        List<KeyboardLayout> latest = new ArrayList<>( layoutWatcher.getLayouts() );
        boolean sameItems = latest.size() == layoutComboBox.getItems().size();
        if ( sameItems ) {
            for ( int i = 0; i < latest.size(); i++ ) {
                KeyboardLayout a = latest.get( i );
                KeyboardLayout b = layoutComboBox.getItems().get( i );
                if ( a.getId() != b.getId() || !a.getName().equals( b.getName() ) ) {
                    sameItems = false;
                    break;
                }
            }
        }
        if ( !sameItems ) {
            layoutComboBox.setOnAction( null );
            layoutComboBox.getItems().setAll( latest );
        }
        KeyboardLayout match = null;
        if ( prev != null ) {
            for ( KeyboardLayout item : layoutComboBox.getItems() ) {
                if ( item.getId() == prev.getId() ) {
                    match = item;
                    break;
                }
            }
        }
        boolean replacedActive = false;
        if ( match == null ) {
            match = layoutWatcher.getCurrentLayout();
            replacedActive = match != null;
        }
        if ( match != null && ( !sameItems || replacedActive ) ) {
            layoutComboBox.setOnAction( null );
            layoutComboBox.setValue( match );
        }
        if ( replacedActive ) {
            keyMap.applyLayout( match );
            layoutWatcher.markLayoutNotified( match.getId() );
        }
        layoutComboBox.setOnAction( onLayoutSelected );
        syncLayoutTooltip.run();
        } );

        layoutWatcher.init( layout -> {
        keyMap.applyLayout( layout );
        layoutComboBox.setOnAction( null );
        layoutComboBox.setValue( layout );
        layoutComboBox.setOnAction( onLayoutSelected );
        playLangFlag( layout );
        } );

        layoutComboBox.getItems().addAll( layoutWatcher.getLayouts() );
        layoutComboBox.setOnAction( null );

        KeyboardLayout current = layoutWatcher.getCurrentLayout();
        if ( current != null ) {
            layoutComboBox.setValue( current );
            keyMap.applyLayout( current );
        }
        layoutComboBox.setOnAction( onLayoutSelected );
        syncLayoutTooltip.run();
    }

    private void createOverlay() {
        keyMap.pin.getStyleClass().add( "kb-pin-overlay-btn" );
        if ( keyMap.pin.primaryLabel.getGraphic() != null ) {
            keyMap.pin.primaryLabel.getGraphic().setRotate( 115 );
        }
        keyMap.pin.setOnClick( event -> keyMap.pinButton.setOnExternaly( false ) );
        keyMap.pin.setVisible( false );
        keyMap.pin.setOpacity( 0.85 );
        globalPane.getChildren().add( keyMap.pin );
    }

    private void setupShadowBg() {
        shadowBg.getStyleClass().add( "kb-shadow-bg" );
        shadowBg.setArcWidth( KEYBOARD_R * 2 );
        shadowBg.setArcHeight( KEYBOARD_R * 2 );
        shadowBg.setMouseTransparent( true );
        shadowBg.widthProperty().bind( keyboard.widthProperty() );
        shadowBg.heightProperty().bind( keyboard.heightProperty() );
        StackPane.setAlignment( shadowBg, Pos.CENTER );
    }

    private static final double FLAG_BADGE_W = 130;
    private static final double FLAG_BADGE_H = 74;

    private void setupImageViewBigFlag() {
        imageViewBigFlag.setManaged( false );
        imageViewBigFlag.setVisible( false );
        imageViewBigFlag.setOpacity( 0 );
        imageViewBigFlag.setMouseTransparent( true );
        imageViewBigFlag.setPreserveRatio( true );
        imageViewBigFlag.setSmooth( false );
        imageViewBigFlag.setFitWidth( FLAG_BADGE_W );
        imageViewBigFlag.setFitHeight( FLAG_BADGE_H );
        imageViewBigFlag.setCache( false );
        imageViewBigFlag.setLayoutX( 12 );
        imageViewBigFlag.setLayoutY( 66 );
        kbp.getChildren().add( imageViewBigFlag );

        Duration duration = Duration.millis( 360 );
        translateFlagTransition = new TranslateTransition( duration, imageViewBigFlag );
        translateFlagTransition.setCycleCount( 1 );
        translateFlagTransition.setInterpolator( Interpolator.EASE_OUT );

        FadeTransition fadeFlag = new FadeTransition( duration, imageViewBigFlag );
        fadeFlag.setFromValue( 0.65 );
        fadeFlag.setToValue( 0 );
        fadeFlag.setCycleCount( 1 );
        fadeFlag.setInterpolator( Interpolator.EASE_IN );

        parallelFlagTransition = new ParallelTransition( imageViewBigFlag, translateFlagTransition, fadeFlag );
        parallelFlagTransition.setCycleCount( 1 );
        parallelFlagTransition.setOnFinished( event -> {
        imageViewBigFlag.setVisible( false );
        imageViewBigFlag.setOpacity( 0 );
        imageViewBigFlag.setTranslateX( 0 );
        } );
    }

    private void playLangFlag() {
        playLangFlag( layoutWatcher.getCurrentLayout() );
    }

    private void playLangFlag( KeyboardLayout targetLayout ) {
        if ( targetLayout == null || layoutWatcher.getLayouts().size() < 2 ) {
            return;
        }
        Platform.runLater( () -> {
        parallelFlagTransition.stop();
        Image img = flagMapper.getFlagImage( targetLayout, "/bigFlags/", FLAG_BADGE_W, FLAG_BADGE_H );
        if ( img == null ) {
            imageViewBigFlag.setVisible( false );
            return;
        }
        imageViewBigFlag.setImage( img );
        double kbW = keyboard.getWidth() > 0 ? keyboard.getWidth() : KEYBOARD_WIDTH;
        double kbH = keyboard.getHeight() > 0 ? keyboard.getHeight() : KEYBOARD_HEIGHT;
        double travel = Math.max( 100, kbW * 0.18 );
        imageViewBigFlag.setLayoutX( Math.max( 12, ( kbW - FLAG_BADGE_W ) * 0.32 ) );
        imageViewBigFlag.setLayoutY( Math.max( 12, ( kbH - FLAG_BADGE_H ) / 2.0 ) );
        imageViewBigFlag.setTranslateX( 0 );
        imageViewBigFlag.setOpacity( 0.65 );
        translateFlagTransition.setFromX( 0 );
        translateFlagTransition.setToX( travel );
        imageViewBigFlag.setVisible( true );
        parallelFlagTransition.playFromStart();
        } );
    }

    private double getKeyboardTargetOpacity() {
        LicenseManager lm = LicenseManager.getInstance();
        return ( !lm.initialCheckCompletedProperty().get() || lm.isAllowed() ) ? 1.0 : 0.25;
    }

    private void applyGlobalFadeEnabled( boolean enabled ) {
        fadeOnHoldEnabled = enabled;
        ResizableDraggable.setGlobalFadeEnabled( enabled );
        if ( !enabled ) {
            restoreGlobalFadeImmediate();
        }
    }

    private void stopActiveFadeTransitions() {
        for ( FadeTransition ft : activeFadeTransitions.values() ) {
            ft.stop();
        }
        activeFadeTransitions.clear();
    }

    private void startGlobalFadeOut() {
        if ( !fadeOnHoldEnabled || globalPane == null ) {
            return;
        }
        stopActiveFadeTransitions();
        for ( Node node : globalPane.getChildren() ) {
            if ( node == null || node == overlay || !node.isVisible() ) {
                continue;
            }
            savedFadeOpacities.putIfAbsent( node, node == kbp ? getKeyboardTargetOpacity() : node.getOpacity() );
            double current = node.getOpacity();
            double target = Math.min( current, Math.clamp( fadeOnHoldOpacity, 0.0, 0.90 ) );
            FadeTransition ft = new FadeTransition( Duration.millis( HOLD_FADE_OUT_MS ), node );
            ft.setFromValue( current );
            ft.setToValue( target );
            ft.setInterpolator( Interpolator.EASE_OUT );
            activeFadeTransitions.put( node, ft );
            ft.playFromStart();
        }
    }

    private void setGlobalFadeHeld( boolean held ) {
        if ( held ) {
            if ( !fadeOnHoldEnabled || globalFadeHeld || globalFadeCancelledByMove ) {
                return;
            }
            globalFadeHeld = true;
            if ( fadeOnHoldDelayMs > 0 && globalFadeDelay != null ) {
                globalFadeDelay.stop();
                globalFadeDelay.setDuration( Duration.millis( fadeOnHoldDelayMs ) );
                globalFadeDelay.playFromStart();
            }
            else {
                startGlobalFadeOut();
            }
            return;
        }
        globalFadeHeld = false;
        if ( globalFadeDelay != null ) {
            globalFadeDelay.stop();
        }
        if ( savedFadeOpacities.isEmpty() && activeFadeTransitions.isEmpty() ) {
            return;
        }
        stopActiveFadeTransitions();
        List<Map.Entry<Node, Double>> toRestore = new ArrayList<>( savedFadeOpacities.entrySet() );
        int[] remaining = { toRestore.size() };
        if ( remaining[ 0 ] == 0 ) {
            savedFadeOpacities.clear();
            return;
        }
        for ( Map.Entry<Node, Double> entry : toRestore ) {
            Node node = entry.getKey();
            double target = node == kbp ? getKeyboardTargetOpacity() : entry.getValue();
            double current = node.getOpacity();
            if ( Math.abs( current - target ) < 0.005 ) {
                node.setOpacity( target );
                if ( --remaining[ 0 ] == 0 ) {
                    savedFadeOpacities.clear();
                }
                continue;
            }
            FadeTransition ft = new FadeTransition( Duration.millis( HOLD_FADE_IN_MS ), node );
            ft.setFromValue( current );
            ft.setToValue( target );
            ft.setInterpolator( Interpolator.EASE_OUT );
            ft.setOnFinished( e -> {
            activeFadeTransitions.remove( node, ft );
            if ( !globalFadeHeld && --remaining[ 0 ] == 0 ) {
                savedFadeOpacities.clear();
            }
            } );
            activeFadeTransitions.put( node, ft );
            ft.playFromStart();
        }
    }

    private void restoreGlobalFadeImmediate() {
        globalFadeHeld = false;
        globalFadeCancelledByMove = false;
        if ( globalFadeDelay != null ) {
            globalFadeDelay.stop();
        }
        stopActiveFadeTransitions();
        for ( Map.Entry<Node, Double> entry : savedFadeOpacities.entrySet() ) {
            Node node = entry.getKey();
            node.setOpacity( node == kbp ? getKeyboardTargetOpacity() : entry.getValue() );
        }
        savedFadeOpacities.clear();
    }

    private void setupFading() {
        globalFadeDelay = new PauseTransition( Duration.millis( fadeOnHoldDelayMs ) );
        globalFadeDelay.setOnFinished( e -> {
        if ( globalFadeHeld && fadeOnHoldEnabled ) {
            startGlobalFadeOut();
        }
        } );
        ResizableDraggable.setGlobalFadeHandler( this::setGlobalFadeHeld );
        ResizableDraggable.setGlobalFadeEnabled( fadeOnHoldEnabled );

        fadeKeyboardMaxMin = new FadeTransition( Duration.millis( 100 ), kbp );
        fadeKeyboardMaxMin.setDelay( Duration.millis( 500 ) );
        fadeKeyboardMaxMin.setFromValue( 1.0 );
        fadeKeyboardMaxMin.setToValue( 0.1 );
        fadeKeyboardMaxMin.setInterpolator( Interpolator.EASE_OUT );

        fadeKeyboardMinMax = new FadeTransition( Duration.millis( 50 ), kbp );
        fadeKeyboardMinMax.setDelay( Duration.ZERO );
        fadeKeyboardMinMax.setFromValue( 0.1 );
        fadeKeyboardMinMax.setToValue( 1.0 );
        fadeKeyboardMinMax.setInterpolator( Interpolator.EASE_OUT );
        fadeKeyboardMinMax.playFromStart();
    }

    private boolean isTargetAcceptedForKeyBoard( MouseEvent event ) {
        Object target = event.getTarget();
        return target == keyboard || commandBar.isBarDragTarget( target );
    }

    private void minimizeMaximize() {
        Platform.runLater( () -> {
        stopKeyboardDrag();
        if ( !stage.isIconified() ) {
            if ( settingsDialog != null ) {
                keyMap.settingsBtn.setOnExternaly( false );
            }
            if ( aboutDialog != null ) {
                keyMap.aboutBtn.setOnExternaly( false );
            }
            if ( licensesDialog != null ) {
                keyMap.licensesBtn.setOnExternaly( false );
            }
            commandBar.hidePopups();
            keySender.disableModifiers();
            if ( screenshotViewer != null ) {
                screenshotViewer.suspendOverlayForMinimize();
            }
            keyMap.pin.setVisible( false );
            win32Bridge.minimizeToTaskbar( win32Bridge.getKbHwnd() );
        }
        else {
            kbp.setVisible( true );
            stage.setIconified( false );
            win32Bridge.setTopMost( win32Bridge.getKbHwnd() );
            if ( screenshotViewer != null ) {
                screenshotViewer.resumeOverlayAfterRestore();
            }
        }
        audioFX.play( AudioFX.Effect.JUMP );
        } );
    }

    private void showExitConfirmation( Stage owner ) {
        if ( exitConfirmationOpen ) {
            win32Bridge.bringOwnWindowAboveKeyboard( "Confirm Exit" );
            return;
        }
        exitConfirmationOpen = true;
        stopKeyboardDrag();

        Alert alert = Utils.styleAlert( new Alert( Alert.AlertType.CONFIRMATION ), owner );
        alert.setTitle( "Confirm Exit" );
        alert.setHeaderText( "Are you sure you want to exit?" );

        ButtonType yes = new ButtonType( "Yes", ButtonBar.ButtonData.YES );
        ButtonType cancel = ButtonType.CANCEL;
        alert.getButtonTypes().setAll( yes, cancel );

        Stage alertStage = alert.getDialogPane().getScene() != null
                           && alert.getDialogPane().getScene().getWindow() instanceof Stage s
                           ? s : null;
        if ( alertStage != null ) {
            alertStage.setAlwaysOnTop( true );
        }
        alert.setOnShown( e -> {
        if ( alertStage != null ) {
            alertStage.setAlwaysOnTop( true );
            alertStage.toFront();
            alertStage.requestFocus();
        }
        win32Bridge.bringOwnWindowAboveKeyboard( "Confirm Exit" );
        Platform.runLater( () -> {
        if ( alertStage != null && alertStage.isShowing() ) {
            alertStage.toFront();
            alertStage.requestFocus();
        }
        win32Bridge.bringOwnWindowAboveKeyboard( "Confirm Exit" );
        } );
        } );

        try {
            alert.showAndWait().ifPresent( response -> {
            if ( response == yes ) {
                exitApp();
            }
            } );
        }
        finally {
            exitConfirmationOpen = false;
        }
    }

    private void clampKeyboardIntoBounds() {
        if ( kbp == null || stage == null || clampingKb ) {
            return;
        }
        double bw = screenBounds != null && screenBounds.getWidth() > 0 ? screenBounds.getWidth() : stage.getWidth();
        double bh = screenBounds != null && screenBounds.getHeight() > 0 ? screenBounds.getHeight() : stage.getHeight();
        if ( bw <= 0 || bh <= 0 ) {
            return;
        }
        double w = kbp.getWidth() > 0 ? kbp.getWidth() : KEYBOARD_WIDTH;
        double h = kbp.getHeight() > 0 ? kbp.getHeight() : KEYBOARD_HEIGHT;
        double minVisibleX = Math.min( 80.0, w );
        double minVisibleY = Math.min( 44.0, h );
        double minX = -( w - minVisibleX );
        double maxX = bw - minVisibleX;
        double minY = 0.0;
        double maxY = Math.max( 0.0, bh - minVisibleY );

        double curX = kbp.getLayoutX();
        double curY = kbp.getLayoutY();
        double clampedX = Math.max( minX, Math.min( maxX, curX ) );
        double clampedY = Math.max( minY, Math.min( maxY, curY ) );
        if ( Math.abs( clampedX - curX ) > 0.5 || Math.abs( clampedY - curY ) > 0.5 ) {
            clampingKb = true;
            try {
                kbp.setLayoutX( clampedX );
                kbp.setLayoutY( clampedY );
            }
            finally {
                clampingKb = false;
            }
        }
    }

    private void keepInFrame( Node node, Stage owner, double margin ) {
        node.boundsInParentProperty().addListener( ( obs, oldVal, newVal ) -> {
        if ( draggingKeyboard || clampingKb ) {
            return;
        }
        double bw = screenBounds != null && screenBounds.getWidth() > 0 ? screenBounds.getWidth() : owner.getWidth();
        double bh = screenBounds != null && screenBounds.getHeight() > 0 ? screenBounds.getHeight() : owner.getHeight();
        if ( bw <= 0 || bh <= 0 ) {
            return;
        }
        double minVisX = Math.min( Math.max( margin, 48.0 ), Math.max( 20.0, newVal.getWidth() ) );
        double minVisY = Math.min( Math.max( margin, 36.0 ), Math.max( 20.0, newVal.getHeight() ) );
        double dx = 0;
        double dy = 0;
        if ( newVal.getMaxX() < minVisX ) {
            dx = minVisX - newVal.getMaxX();
        }
        else if ( newVal.getMinX() > bw - minVisX ) {
            dx = ( bw - minVisX ) - newVal.getMinX();
        }
        if ( newVal.getMinY() < 0 ) {
            dy = -newVal.getMinY();
        }
        else if ( newVal.getMinY() > bh - minVisY ) {
            dy = ( bh - minVisY ) - newVal.getMinY();
        }
        if ( Math.abs( dx ) > 0.5 || Math.abs( dy ) > 0.5 ) {
            clampingKb = true;
            try {
                node.setLayoutX( node.getLayoutX() + dx );
                node.setLayoutY( node.getLayoutY() + dy );
            }
            finally {
                clampingKb = false;
            }
            audioFX.play( AudioFX.Effect.PING_PONG, 0.3 );
        }
        } );
    }

    private void loadSettings() {
        Path settingsFile = baseDir.resolve( "settings.properties" );
        if ( !Files.exists( settingsFile ) ) {
            setLaunchAtStartup( launchAtStartup );
            return;
        }
        Properties p = new Properties();
        try ( InputStream is = Files.newInputStream( settingsFile ) ) {
            p.load( is );
            String accent = p.getProperty( "outerColor" );
            if ( accent != null && !accent.isBlank() ) {
                Color.web( accent );
                outerColor = accent;
            }
            if ( p.containsKey( "buttonColor" ) ) {
                String btn = p.getProperty( "buttonColor", "" ).trim();
                if ( btn.isEmpty() ) {
                    buttonColor = "";
                }
                else {
                    Color.web( btn );
                    buttonColor = btn;
                }
            }
            if ( p.containsKey( "rainbowTheme" ) ) {
                rainbowTheme = p.getProperty( "rainbowTheme", "" ).trim();
            }
            if ( p.containsKey( "boldButtons" ) ) {
                boldButtons = Boolean.parseBoolean( p.getProperty( "boldButtons" ) );
            }
            if ( p.containsKey( "boldEntries" ) ) {
                boldEntries = Boolean.parseBoolean( p.getProperty( "boldEntries" ) );
            }
            else {
                boldEntries = boldButtons;
            }
            if ( p.containsKey( "dropShadowsEnabled" ) ) {
                dropShadowsEnabled = Boolean.parseBoolean( p.getProperty( "dropShadowsEnabled" ) );
            }
            if ( p.containsKey( "compactLayout" ) ) {
                compactLayout = Boolean.parseBoolean( p.getProperty( "compactLayout" ) );
            }
            if ( p.containsKey( "launchAtStartup" ) ) {
                launchAtStartup = Boolean.parseBoolean( p.getProperty( "launchAtStartup" ) );
                if ( isWindows() && resolveStartupCommand() != null ) {
                    launchAtStartup = isLaunchAtStartupEnabled();
                }
            }
            else {
                launchAtStartup = true;
                setLaunchAtStartup( true );
            }
            if ( p.containsKey( "fadeOnHoldEnabled" ) ) {
                fadeOnHoldEnabled = Boolean.parseBoolean( p.getProperty( "fadeOnHoldEnabled" ) );
            }
            if ( p.containsKey( "fadeOnHoldOpacity" ) ) {
                try {
                    fadeOnHoldOpacity = Math.clamp( Double.parseDouble( p.getProperty( "fadeOnHoldOpacity" ) ), 0.0, 0.90 );
                }
                catch ( Exception ignored ) {
                    fadeOnHoldOpacity = DEFAULT_HOLD_FADE_OPACITY;
                }
            }
            if ( p.containsKey( "fadeOnHoldDelayMs" ) ) {
                try {
                    fadeOnHoldDelayMs = Math.clamp( Integer.parseInt( p.getProperty( "fadeOnHoldDelayMs" ) ), 0, 1000 );
                }
                catch ( Exception ignored ) {
                    fadeOnHoldDelayMs = DEFAULT_HOLD_FADE_DELAY_MS;
                }
            }
            if ( p.containsKey( "soundEnabled" ) ) {
                audioFX.setEnabled( Boolean.parseBoolean( p.getProperty( "soundEnabled" ) ) );
            }
            if ( p.containsKey( "masterVolume" ) ) {
                audioFX.setMasterVolume( Double.parseDouble( p.getProperty( "masterVolume" ) ) );
            }
            if ( p.containsKey( "delayDurationMillis" ) ) {
                delayDurationMillis = Integer.parseInt( p.getProperty( "delayDurationMillis" ) );
            }
            if ( p.containsKey( "pasteSettleMs" ) ) {
                pasteSettleMs = Integer.parseInt( p.getProperty( "pasteSettleMs" ) );
            }
            if ( p.containsKey( "keySpacing" ) ) {
                keySpacing = Math.clamp( Double.parseDouble( p.getProperty( "keySpacing" ) ), 0.0, 4.0 );
            }
            filterActiveColor = loadValidHex( p, "filterActiveColor", DEFAULT_FILTER_ACTIVE_COLOR );
            filterDescColor = loadValidHex( p, "filterDescColor", DEFAULT_FILTER_DESC_COLOR );
            filterNoMatchColor = loadValidHex( p, "filterNoMatchColor", DEFAULT_FILTER_NOMATCH_COLOR );
            if ( p.containsKey( "filterDescEnabled" ) ) {
                filterDescEnabled = Boolean.parseBoolean( p.getProperty( "filterDescEnabled" ) );
            }
            if ( p.containsKey( "filterDescPrefix" ) ) {
                String pref = p.getProperty( "filterDescPrefix", DEFAULT_FILTER_DESC_PREFIX ).trim();
                filterDescPrefix = pref.isEmpty() ? DEFAULT_FILTER_DESC_PREFIX : pref.substring( 0, 1 );
            }
            if ( p.containsKey( "filterMatchMode" ) ) {
                try {
                    filterMatchMode = CommandBar.FilterMatchMode.valueOf( p.getProperty( "filterMatchMode" ).trim() );
                }
                catch ( Exception ignored ) {
                    filterMatchMode = CommandBar.FilterMatchMode.SMART;
                }
            }
            else if ( p.containsKey( "filterMatchInitials" ) && !Boolean.parseBoolean( p.getProperty( "filterMatchInitials" ) ) ) {
                filterMatchMode = CommandBar.FilterMatchMode.EXACT_PHRASE;
            }
            if ( p.containsKey( "filterTypePrefixes" ) ) {
                filterTypePrefixes = Boolean.parseBoolean( p.getProperty( "filterTypePrefixes" ) );
            }
            if ( p.containsKey( "filterCaseSensitive" ) ) {
                filterCaseSensitive = Boolean.parseBoolean( p.getProperty( "filterCaseSensitive" ) );
            }
            if ( p.containsKey( "filterClearAfterRun" ) ) {
                filterClearAfterRun = Boolean.parseBoolean( p.getProperty( "filterClearAfterRun" ) );
            }
            if ( p.containsKey( "filterSortMode" ) ) {
                try {
                    filterSortMode = CommandBar.FilterSortMode.valueOf( p.getProperty( "filterSortMode" ).trim() );
                }
                catch ( Exception ignored ) {
                    filterSortMode = CommandBar.FilterSortMode.BEST_MATCH;
                }
            }
            if ( p.containsKey( "filterVisualStyle" ) ) {
                try {
                    filterVisualStyle = CommandBar.FilterVisualStyle.valueOf( p.getProperty( "filterVisualStyle" ).trim() );
                }
                catch ( Exception ignored ) {
                    filterVisualStyle = CommandBar.FilterVisualStyle.GLOW;
                }
            }
            customGroupStyles.clear();
            for ( KeyMap.KeyGroup g : KeyMap.KeyGroup.values() ) {
                String prefix = "group." + g.name() + ".";
                String bg = p.getProperty( prefix + "bg" );
                String pr = p.getProperty( prefix + "primary" );
                String sc = p.getProperty( prefix + "secondary" );
                String tr = p.getProperty( prefix + "tertiary" );
                if ( bg != null && pr != null && sc != null && tr != null ) {
                    try {
                        Color.web( bg.trim() );
                        Color.web( pr.trim() );
                        Color.web( sc.trim() );
                        Color.web( tr.trim() );
                        customGroupStyles.put( g, new KeyMap.GroupStyle( bg.trim(), pr.trim(), sc.trim(), tr.trim() ) );
                    }
                    catch ( Exception ignored ) {
                    }
                }
            }
        }
        catch ( Exception ignored ) {
        }
    }

    private void saveSettings() {
        try {
            Files.createDirectories( baseDir );
            Properties p = new Properties();
            p.setProperty( "outerColor", outerColor );
            p.setProperty( "buttonColor", buttonColor );
            p.setProperty( "rainbowTheme", rainbowTheme );
            p.setProperty( "boldButtons", Boolean.toString( boldButtons ) );
            p.setProperty( "boldEntries", Boolean.toString( boldEntries ) );
            p.setProperty( "dropShadowsEnabled", Boolean.toString( dropShadowsEnabled ) );
            p.setProperty( "compactLayout", Boolean.toString( compactLayout ) );
            p.setProperty( "fadeOnHoldEnabled", Boolean.toString( fadeOnHoldEnabled ) );
            p.setProperty( "fadeOnHoldOpacity", Double.toString( fadeOnHoldOpacity ) );
            p.setProperty( "fadeOnHoldDelayMs", Integer.toString( fadeOnHoldDelayMs ) );
            p.setProperty( "launchAtStartup", Boolean.toString( launchAtStartup ) );
            p.setProperty( "soundEnabled", Boolean.toString( audioFX.isEnabled() ) );
            p.setProperty( "masterVolume", Double.toString( audioFX.getMasterVolume() ) );
            p.setProperty( "delayDurationMillis", Integer.toString( delayDurationMillis ) );
            p.setProperty( "pasteSettleMs", Integer.toString( pasteSettleMs ) );
            p.setProperty( "keySpacing", Double.toString( keySpacing ) );
            p.setProperty( "filterActiveColor", filterActiveColor );
            p.setProperty( "filterDescColor", filterDescColor );
            p.setProperty( "filterNoMatchColor", filterNoMatchColor );
            p.setProperty( "filterDescEnabled", Boolean.toString( filterDescEnabled ) );
            p.setProperty( "filterDescPrefix", filterDescPrefix );
            p.setProperty( "filterMatchMode", filterMatchMode.name() );
            p.setProperty( "filterTypePrefixes", Boolean.toString( filterTypePrefixes ) );
            p.setProperty( "filterCaseSensitive", Boolean.toString( filterCaseSensitive ) );
            p.setProperty( "filterClearAfterRun", Boolean.toString( filterClearAfterRun ) );
            p.setProperty( "filterSortMode", filterSortMode.name() );
            p.setProperty( "filterVisualStyle", filterVisualStyle.name() );
            if ( !customGroupStyles.isEmpty() ) {
                for ( Map.Entry<KeyMap.KeyGroup, KeyMap.GroupStyle> entry : customGroupStyles.entrySet() ) {
                    String prefix = "group." + entry.getKey().name() + ".";
                    KeyMap.GroupStyle gs = entry.getValue();
                    if ( gs != null ) {
                        p.setProperty( prefix + "bg", gs.bgHex() );
                        p.setProperty( prefix + "primary", gs.primaryHex() );
                        p.setProperty( prefix + "secondary", gs.secondaryHex() );
                        p.setProperty( prefix + "tertiary", gs.tertiaryHex() );
                    }
                }
            }
            try ( OutputStream os = Files.newOutputStream( baseDir.resolve( "settings.properties" ) ) ) {
                p.store( os, "TypeAndCommand Settings" );
            }
        }
        catch ( Exception ignored ) {
        }
    }

    private void applyFilterConfig() {
        if ( commandBar != null ) {
            commandBar.setFilterConfig( new CommandBar.FilterConfig(
                    filterDescEnabled,
                    filterDescPrefix,
                    filterMatchMode,
                    filterTypePrefixes,
                    filterCaseSensitive,
                    filterClearAfterRun,
                    filterSortMode,
                    filterVisualStyle
            ) );
        }
    }

    private static Color safeFilterColor( String hex, String fallback ) {
        try {
            if ( hex != null && !hex.isBlank() ) {
                return Color.web( hex.trim() );
            }
        }
        catch ( Exception ignored ) {
        }
        return Color.web( fallback );
    }

    private static String loadValidHex( Properties p, String key, String fallback ) {
        String raw = p.getProperty( key );
        if ( raw != null && !raw.isBlank() ) {
            try {
                Color.web( raw.trim() );
                return raw.trim();
            }
            catch ( Exception ignored ) {
            }
        }
        return fallback;
    }

    private void exitApp() {
        if ( !exiting.compareAndSet( false, true ) ) {
            return;
        }
        saveSettings();
        if ( notePad != null ) {
            notePad.shutdown();
        }
        if ( diagramEditor != null ) {
            diagramEditor.shutdown();
        }
        if ( screenshotViewer != null ) {
            screenshotViewer.shutdown();
        }
        if ( timeTools != null ) {
            timeTools.shutdown();
        }
        if ( localBridgeManager != null ) {
            localBridgeManager.stopAll();
        }
        if ( customBridgeRunner != null ) {
            customBridgeRunner.stopAll();
        }
        if ( hub != null ) {
            hub.stop();
        }
        if ( appStorage != null ) {
            appStorage.shutdown();
        }
        if ( keySender != null ) {
            keySender.shutdown();
        }
        if ( win32Bridge != null ) {
            win32Bridge.shutdown();
        }
        if ( commandsExecutor != null ) {
            commandsExecutor.shutdownNow();
        }
        if ( audioFX != null ) {
            audioFX.shutdown();
        }
        LicenseManager.getInstance().shutdown();
        if ( singleInstanceGuard != null ) {
            singleInstanceGuard.release();
            singleInstanceGuard = null;
        }
        Platform.exit();
    }

    @Override
    public void stop() {
        exitApp();
    }
}
