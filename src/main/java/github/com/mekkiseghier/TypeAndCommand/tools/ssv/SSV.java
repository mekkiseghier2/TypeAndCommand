package github.com.mekkiseghier.TypeAndCommand.tools.ssv;

import com.sun.jna.platform.win32.WinDef;
import github.com.mekkiseghier.TypeAndCommand.input.Key;
import github.com.mekkiseghier.TypeAndCommand.ui.FxFileDialog;
import github.com.mekkiseghier.TypeAndCommand.ui.ResizableDraggable;
import github.com.mekkiseghier.TypeAndCommand.util.AudioFX;
import github.com.mekkiseghier.TypeAndCommand.util.TextMeasurer;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ChangeListener;
import javafx.css.PseudoClass;
import javafx.embed.swing.SwingFXUtils;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Slider;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.Tooltip;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.QuadCurveTo;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.shape.StrokeType;
import javafx.scene.text.TextAlignment;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.WindowEvent;
import javafx.util.Duration;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import javax.imageio.ImageIO;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public class SSV extends VBox {

    private static final int MAX_UNDO = 30;
    private static final String STYLESHEET_PATH = "/github/com/mekkiseghier/TypeAndCommand/style.css";
    private static final PseudoClass DRAW_THROUGH_PSEUDO_CLASS = PseudoClass.getPseudoClass( "draw-through" );
    private static final PseudoClass CROP_RESIZE_PSEUDO_CLASS = PseudoClass.getPseudoClass( "crop-resize" );
    private static final PseudoClass DRAG_OVER_PSEUDO_CLASS = PseudoClass.getPseudoClass( "drag-over" );
    private static final PseudoClass TRANSLUCENT_BG_PSEUDO_CLASS = PseudoClass.getPseudoClass( "translucent-bg" );
    private static final Set<String> IMAGE_EXTENSIONS = Set.of( "png", "jpg", "jpeg", "gif", "bmp" );

    private final Stage stage;
    private final Group globalPane;
    private final Pane keyboardPane;
    private final Win32Bridge win32Bridge;
    private final TextMeasurer textMeasurer;
    private final Robot robot;
    private final BooleanProperty screenshotModeProperty;
    private final Key ssvBtn;
    private final java.nio.file.Path saveDir;
    private final java.nio.file.Path bgSavePath;
    private final java.nio.file.Path canvasSavePath;
    private final java.nio.file.Path stateSavePath;

    private Rectangle selection;
    Mode mode = Mode.IDLE;
    final TextArea textArea = new TextArea();
    final Group notesLayer = new Group();
    final Group verticesLayer = new Group();
    final List<Note> notes = new ArrayList<>();
    final ObjectProperty<Note> noteProperty = new SimpleObjectProperty<>();
    final Scale scale = new Scale( 1, 1, 0, 0 );
    private boolean dragged = false;
    private boolean dropShadowsEnabled = false;
    private static final double HIGHLIGHTER_WIDTH_FACTOR = 3.0;
    private static final double HIGHLIGHTER_OPACITY = 0.35;

    private final Group pen = new Group();
    private final Circle penRingOuter = new Circle();
    private final Circle penRingInner = new Circle();
    private final Circle penCenterDot = new Circle();
    private final Group penIcon = new Group();
    private final Scale penIconScale = new Scale( 1, 1, 0, 0 );
    private final SVGPath penNib = new SVGPath();
    private final SVGPath penCollar = new SVGPath();
    private final SVGPath penBarrel = new SVGPath();
    private final SVGPath penAccent = new SVGPath();
    private final SVGPath penHighlight = new SVGPath();
    private final Label penSizeBadgeLabel = new Label();
    private final StackPane penSizeBadge = new StackPane( penSizeBadgeLabel );
    private final Scale penBadgeScale = new Scale( 1, 1, 0, 0 );
    private final PauseTransition penPreviewHide = new PauseTransition( Duration.millis( 900 ) );
    private final Path liveStrokePath = new Path();
    private final Line shiftLinePreview = new Line();
    private final Group liveStrokeOverlay = new Group( liveStrokePath, shiftLinePreview );
    private final List<double[]> strokePoints = new ArrayList<>();
    private final PauseTransition pendingDotTimer = new PauseTransition( Duration.millis( 190 ) );
    private boolean hasPendingDot = false;
    private double pendingDotX, pendingDotY;
    private HistoryState pendingDotUndoState = null;

    private Color currentPenColor = Color.BLUE;
    private Color previousPenColor = Color.web( "#ef4444" );
    private final javafx.scene.shape.Rectangle penColorSwatch = new javafx.scene.shape.Rectangle( 12, 12 );
    private final Circle swapFrontDot = new Circle( 5.5 );
    private final Circle swapBackDot = new Circle( 5.5 );
    private boolean highlighterMode = false;
    private double penOpacity = 1.0;
    private double strokeStartX, strokeStartY;
    private boolean strokeMoved = false;
    private boolean strokeStraightLine = false;
    private LineTo liveStrokeTail = null;
    private List<double[]> drawingPoints = new ArrayList<>();
    private Note targetingHead;
    private Line previewLine;
    private Note.Neck drawingNeck;
    private Path previewPath;
    private final Key exitBtn = new Key( "\u274C", false, Color.RED, "Close" );
    private final FontIcon maxMinIcon = FontIcon.of( FontAwesomeSolid.EXPAND, 13, Color.web( "#e6e8ef" ) );
    private final Key maxMinBtn = new Key( maxMinIcon, false, "Maximize" );
    private final Region spacerLeft = new Region();
    private final Region spacerRight = new Region();
    private final Key scBtn = new Key( FontIcon.of( FontAwesomeSolid.CAMERA, 16, Color.YELLOW ), false, "Take Screenshot" );
    private static final Color DEFAULT_FILL_COLOR = Color.web( "#f8f4ea" );
    private static final List<Map.Entry<String, String>> BG_COLORS = List.of(
            Map.entry( "Warm Cream (Default)", "#f8f4ea" ),
            Map.entry( "White", "#FFFFFF" ),
            Map.entry( "Black", "#000000" ),
            Map.entry( "Dark Slate", "#1E1F22" ),
            Map.entry( "Transparent", "#00000000" ),
            Map.entry( "White (5%)", "#FFFFFF0D" )
    );
    private static final double ERASE_DRAG_THRESHOLD = 3.0;
    private final Group eraser = new Group();
    private final javafx.scene.shape.Rectangle eraserSquareOuter = new javafx.scene.shape.Rectangle();
    private final javafx.scene.shape.Rectangle eraserSquareInner = new javafx.scene.shape.Rectangle();
    private final Group eraserIcon = new Group();
    private final Canvas canvas = new Canvas();
    private final GraphicsContext gc = canvas.getGraphicsContext2D();
    private final ImageView imageView = new ImageView();
    private final ColorPicker fillPicker = new ColorPicker( DEFAULT_FILL_COLOR );
    private Color lastFillColor = DEFAULT_FILL_COLOR;
    Color lastNoteColor = Note.DEFAULT_COLOR;
    private final Key drawThroughButton = new Key( FontIcon.of( FontAwesomeSolid.GLASSES, 13, Color.GHOSTWHITE ), true, "Toggle Draw-Through Mode" );
    private final Key cropResizeBtn = new Key( FontIcon.of( FontAwesomeSolid.CROP_ALT, 13, Color.web( "#75BAFF" ) ), true, "Crop & Resize (R)" );
    private final Key undoBtn = new Key( FontIcon.of( FontAwesomeSolid.UNDO, 13, Color.LIGHTSKYBLUE ), false, "Undo (Ctrl+Z)" );
    private final Key redoBtn = new Key( FontIcon.of( FontAwesomeSolid.REDO, 13, Color.LIGHTSKYBLUE ), false, "Redo (Ctrl+Y)" );

    private final Slider drawThroughOpacitySlider = new Slider( 0, 1, 0.5 );
    private final Label drawThroughOpacityLabel = new Label( "50%" );
    private final Label titleLabel = new Label( "Image Viewer & ScreenShot" );
    private final HBox header = new HBox( 5, scBtn, drawThroughButton, cropResizeBtn, fillPicker, spacerLeft, titleLabel, spacerRight, undoBtn, redoBtn, maxMinBtn, exitBtn );
    private final Tooltip headerTooltip = new Tooltip();
    private final double maxW;
    private final double maxH;
    private MeasureX measureX = null;
    private final List<MeasureX> measures = new ArrayList<>();
    private final double eraserFactor = 5;
    public final javafx.scene.shape.Rectangle rect = new javafx.scene.shape.Rectangle( 0, 0, Color.web( "#00ffe821" ) );
    public double startX, startY, endX, endY;
    private double lastX, lastY;
    private double eraseStartX, eraseStartY, lastEraseX, lastEraseY;
    private boolean eraseStarted = false;
    private MouseButton activeToolButton = null;
    private final Translate translate = new Translate( 0, 0 );

    private final Group toolsLayer = new Group( eraser, pen );
    private final Group group = new Group( imageView, canvas, liveStrokeOverlay, notesLayer, verticesLayer, toolsLayer );
    private final Pane viewport = new Pane( group );
    private final javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle();
    private final SVGPath resizeGrip = new SVGPath();

    private double mouseX, mouseY;
    private double offsetX = 0, offsetY = 0;

    private Stage overlayStage;
    private WinDef.HWND overlayHwnd;
    private final ImageView overlayImageView = new ImageView();
    private final StackPane overlayRoot = new StackPane( overlayImageView );

    private final double prefWidth = 340;
    private final double prefHeight = 420;
    private ContextMenu rootCM;
    private final Slider slider = new Slider( 0.1, 10., 3. );
    private final Label sizeLabel = new Label( String.valueOf( slider.getValue() ) );
    private final HBox sizeRow = new HBox( 8, new Label( "Size" ), slider, sizeLabel );
    private final CustomMenuItem sizeMenuItem = new CustomMenuItem( sizeRow, false );
    private final Slider penOpacitySlider = new Slider( 0.1, 1.0, 1.0 );
    private final Label penOpacityLabel = new Label( "100%" );
    private final HBox penOpacityRow = new HBox( 8, new Label( "Ink" ), penOpacitySlider, penOpacityLabel );
    private final CustomMenuItem penOpacityMenuItem = new CustomMenuItem( penOpacityRow, false );
    private final CheckMenuItem highlighterMI = new CheckMenuItem( "Highlighter mode (H)" );

    private final MenuItem saveMI = menuItem( "Save", "Ctrl+S", FontAwesomeSolid.SAVE, Color.web( "#BA68C8" ) );
    private final MenuItem openMI = menuItem( "Open", "Ctrl+O", FontAwesomeSolid.FOLDER_OPEN, Color.web( "#FFD54F" ) );
    private final MenuItem noteMI = menuItem( "Note", "N", FontAwesomeSolid.STICKY_NOTE, Color.web( "#FFF176" ) );
    private final MenuItem measureMI = menuItem( "Measure", "M", FontAwesomeSolid.RULER, Color.web( "#FFB74D" ) );
    private final MenuItem clearMI = menuItem( "Clear", "Del", FontAwesomeSolid.TIMES, Color.web( "#EF5350" ) );
    private final MenuItem pasteMI = menuItem( "Paste", "Ctrl+V", FontAwesomeSolid.PASTE, Color.web( "#81C784" ) );
    private final MenuItem copyMI = menuItem( "Copy", "Ctrl+C", FontAwesomeSolid.COPY, Color.web( "#64B5F6" ) );
    private final Menu extraMenu = new Menu( "Extra", null, noteMI, measureMI, clearMI );
    private final FxFileDialog fxFileDialog;
    private final int defaultImageWidth = 100;
    private final int defaultImageHeight = 100;
    private final String overlayStageTitle = "SSSrTTGGu222iIIJhhHHd";
    private boolean overlaySuspendedByMinimize = false;
    private double zoomFactor = 1.0;
    private double userZoomRatio = 1.0;
    private double lastViewportW = -1;
    private double lastViewportH = -1;
    private boolean cropResizeMode = false;
    private boolean cropCancelling = false;
    private double cropSavedZoom = 1.0;
    private double cropSavedUserZoomRatio = 1.0;
    private double cropSavedOffsetX = 0;
    private double cropSavedOffsetY = 0;
    private double cropSavedVw = 0;
    private double cropSavedVh = 0;
    private double cropSavedPrefW = 0;
    private double cropSavedPrefH = 0;
    private double cropSavedW = 0;
    private double cropSavedH = 0;
    private double cropSavedLayoutX = 0;
    private double cropSavedLayoutY = 0;
    private boolean cropSavedMaximized = false;
    private double cropPanX = 0;
    private double cropPanY = 0;
    private double lastContextSceneX = -1;
    private double lastContextSceneY = -1;
    private double lastHoverCanvasX = -1;
    private double lastHoverCanvasY = -1;
    private final Label pinNoticeLabel = new Label( "Turn off Draw-Through to move or resize" );
    private FadeTransition pinNoticeFadeIn;
    private SequentialTransition pinNoticeFadeOut;
    private boolean pinNoticeHeld = false;

    private ResizableDraggable draggable;
    private Color themeShellColor = Color.web( "#242833" );
    private File currentFile;
    private boolean maximized = false;
    private final double[] restoreBounds = new double[]{0, 0, 350, 420};
    private boolean isRestoring = false;
    private boolean strokeDirty = false;
    private HistoryState pendingStrokeState = null;
    private HistoryState pendingAnnotationState = null;
    private final Deque<HistoryState> undoStack = new ArrayDeque<>();
    private final Deque<HistoryState> redoStack = new ArrayDeque<>();
    private final PauseTransition saveDebounce = new PauseTransition( Duration.millis( 400 ) );
    private final ExecutorService saveExecutor = Executors.newSingleThreadExecutor( r -> {
    Thread t = new Thread( r, "typeandcommand-ssv-save" );
    t.setDaemon( true );
    return t;
    } );
    private final AtomicReference<Future<?>> pendingSaveFuture = new AtomicReference<>();

    public SSV(
            Stage stage,
            Group globalPane,
            Pane keyboardPane,
            Win32Bridge win32Bridge,
            AudioFX audioFX,
            TextMeasurer textMeasurer,
            Robot robot,
            BooleanProperty screenshotModeProperty,
            Key ssvBtn,
            java.nio.file.Path saveDir
    ) {
        this.stage = Objects.requireNonNull( stage, "stage" );
        this.globalPane = Objects.requireNonNull( globalPane, "globalPane" );
        this.keyboardPane = Objects.requireNonNull( keyboardPane, "keyboardPane" );
        this.win32Bridge = Objects.requireNonNull( win32Bridge, "win32Bridge" );
        this.textMeasurer = Objects.requireNonNull( textMeasurer, "textMeasurer" );
        this.robot = robot;
        this.screenshotModeProperty = screenshotModeProperty;
        this.ssvBtn = ssvBtn;
        this.saveDir = saveDir != null ? saveDir : java.nio.file.Path.of( System.getProperty( "user.home" ), ".typeandcommand" );
        this.bgSavePath = this.saveDir.resolve( "ssv_bg.png" );
        this.canvasSavePath = this.saveDir.resolve( "ssv_canvas.png" );
        this.stateSavePath = this.saveDir.resolve( "ssv_state.dat" );
        this.maxW = Utils.sceneWidth( globalPane ) * 0.5;
        this.maxH = Utils.sceneHeight( globalPane ) * 0.8;
        this.fxFileDialog = new FxFileDialog( globalPane, FxFileDialog.Mode.OPEN, win32Bridge );

        if ( audioFX != null ) {
            exitBtn.setAudioFX( audioFX );
            maxMinBtn.setAudioFX( audioFX );

            scBtn.setAudioFX( audioFX );
            drawThroughButton.setAudioFX( audioFX );
            cropResizeBtn.setAudioFX( audioFX );
            undoBtn.setAudioFX( audioFX );
            redoBtn.setAudioFX( audioFX );
        }

        init();
        setupContextMenu();
        add_handlers();
        addListeners();
        setupRectangle();
        installOverlaySync();
        saveDebounce.setOnFinished( e -> saveStateNow() );
        installAutoSaveOnExit();
        Platform.runLater( () -> {
        if ( !loadSavedViewport() ) {
            showDrawingWindow( createFilledImage( prefWidth, prefHeight, fillPicker.getValue() ) );
        }
        updateUndoRedoState();
        centerInScene();
        } );
    }

    public Win32Bridge getWin32Bridge() {
        return win32Bridge;
    }

    public TextMeasurer getTextMeasurer() {
        return textMeasurer;
    }

    public void setSelection( Rectangle selection ) {
        this.selection = selection;
    }

    public Rectangle getSelection() {
        return selection;
    }

    public void shutdown() {
        saveDebounce.stop();
        hidePinNotice();
        hideOverlay();
        cancelCropResizeMode();
        saveStateAsync( true );
        saveExecutor.shutdown();
    }

    public void setButtonsColor( Color color ) {
        if ( color == null ) {
            return;
        }
        boolean darker = Utils.contrastInk( color ).getRed() >= 0.5;
        for ( Key k : List.of( scBtn, drawThroughButton, cropResizeBtn, undoBtn, redoBtn, maxMinBtn ) ) {
            k.setBackgroundColor( color, darker, k.radius ).applyAutoContrast( color );
        }
    }

    public void setThemeShellColor( Color shellColor ) {
        if ( shellColor == null ) {
            return;
        }
        this.themeShellColor = shellColor;
        for ( Note n : notes ) {
            n.refreshTheme();
        }
        Note active = noteProperty.get();
        Color activeColor = active != null ? active.colorProperty.getValue() : Note.DEFAULT_COLOR;
        applyTextAreaColor( activeColor != null ? activeColor : Note.DEFAULT_COLOR );
    }

    public boolean isDropShadowsEnabled() {
        return dropShadowsEnabled;
    }

    public void setDropShadowsEnabled( boolean enabled ) {
        this.dropShadowsEnabled = enabled;
        penIcon.setEffect( enabled ? new DropShadow( 4, 0, 1.5, Color.rgb( 0, 0, 0, 0.35 ) ) : null );
        eraserIcon.setEffect( enabled ? new DropShadow( 4, 0, 1.5, Color.rgb( 0, 0, 0, 0.35 ) ) : null );
        for ( Note n : notes ) {
            n.setDropShadowsEnabled( enabled );
        }
    }

    boolean isLightTheme() {
        return Utils.contrastInk( themeShellColor ).getRed() < 0.5;
    }

    Color getThemeNoteTop( Color accent ) {
        Color safe = accent != null ? accent : Color.web( "#60a5fa" );
        Color base = isLightTheme()
                     ? themeShellColor.deriveColor( 0, 1.0, 1.03, 0.96 )
                     : themeShellColor.deriveColor( 0, 1.0, 0.72, 0.94 );
        Color tinted = base.interpolate( safe, isLightTheme() ? 0.14 : 0.18 );
        return Color.color( tinted.getRed(), tinted.getGreen(), tinted.getBlue(), 0.95 );
    }

    Color getThemeNoteBottom() {
        Color base = isLightTheme()
                     ? themeShellColor.deriveColor( 0, 1.0, 0.97, 0.97 )
                     : themeShellColor.deriveColor( 0, 1.0, 0.54, 0.96 );
        return Color.color( base.getRed(), base.getGreen(), base.getBlue(), 0.97 );
    }

    Color getThemeNoteText() {
        return isLightTheme() ? Color.web( "#111318" ) : Color.web( "#f4f6fb" );
    }

    boolean isNoteDarkOnCanvas( Color c ) {
        if ( c == null ) {
            return false;
        }
        double a = Math.max( 0.0, Math.min( 1.0, c.getOpacity() ) );
        Color bg = lastFillColor != null ? lastFillColor : DEFAULT_FILL_COLOR;
        double r = c.getRed() * a + bg.getRed() * ( 1.0 - a );
        double g = c.getGreen() * a + bg.getGreen() * ( 1.0 - a );
        double b = c.getBlue() * a + bg.getBlue() * ( 1.0 - a );
        return ( 0.299 * r + 0.587 * g + 0.114 * b ) < 0.5;
    }

    void applyTextAreaColor( Color c ) {
        if ( c == null ) {
            return;
        }
        boolean dark = isNoteDarkOnCanvas( c );
        String fg = dark ? "#FFFFFF" : "#111111";
        String hlBg = dark ? "#E2E8F0" : "#1E293B";
        String hlFg = dark ? "#111111" : "#FFFFFF";
        String promptFg = dark ? "rgba(255,255,255,0.65)" : "rgba(17,17,17,0.55)";
        textArea.setStyle(
                "-fx-text-fill: " + fg + "; -fx-text-inner-color: " + fg + "; "
                + "-fx-prompt-text-fill: " + promptFg + "; "
                + "-fx-highlight-fill: " + hlBg + "; -fx-highlight-text-fill: " + hlFg + "; "
                + "-fx-control-inner-background: transparent; "
                + "-fx-background-color: transparent; "
                + "-fx-background-insets: 0; "
                + "-fx-background-radius: 9; "
                + "-fx-border-color: transparent; -fx-border-width: 0;"
        );
    }

    void recordUndoPoint() {
        if ( !isRestoring ) {
            pushUndoState();
        }
    }

    void beginAnnotationUndo() {
        if ( !isRestoring ) {
            pendingAnnotationState = captureState();
        }
    }

    void commitAnnotationUndo( boolean changed ) {
        if ( !isRestoring ) {
            if ( changed && pendingAnnotationState != null ) {
                pushState( pendingAnnotationState );
            }
            pendingAnnotationState = null;
        }
    }

    void notifyViewportChanged() {
        if ( !isRestoring ) {
            scheduleSave();
        }
    }

    private void setupRectangle() {
        rect.setStrokeWidth( 2 );
        rect.getStrokeDashArray().setAll( 25., 10., 5. );
        rect.setStrokeDashOffset( 7 );
        rect.setStroke( Color.RED );
    }

    private void installOverlaySync() {
        ChangeListener<Object> sync = ( o, a, b ) -> syncOverlayBounds();
        viewport.localToSceneTransformProperty().addListener( sync );
        viewport.layoutBoundsProperty().addListener( sync );
        stage.xProperty().addListener( sync );
        stage.yProperty().addListener( sync );
        stage.widthProperty().addListener( sync );
        stage.heightProperty().addListener( sync );
    }

    private void syncOverlayBounds() {
        if ( overlayStage == null || !drawThroughButton.isOn() ) {
            return;
        }
        if ( viewport.getScene() == null || viewport.getScene().getWindow() == null ) {
            return;
        }
        Bounds screen = viewport.localToScreen( viewport.getLayoutBounds() );
        if ( screen == null || screen.getWidth() < 1 || screen.getHeight() < 1 ) {
            return;
        }
        overlayStage.setX( screen.getMinX() );
        overlayStage.setY( screen.getMinY() );
        overlayStage.setWidth( screen.getWidth() );
        overlayStage.setHeight( screen.getHeight() );
        overlayImageView.setFitWidth( screen.getWidth() );
        overlayImageView.setFitHeight( screen.getHeight() );
    }

    private void showOverlay() {
        syncOverlayBounds();
        overlayStage.show();
        syncOverlayBounds();
        attachOverlayHwnd( 6 );
    }

    private void attachOverlayHwnd( int attemptsLeft ) {
        if ( overlayStage == null || !overlayStage.isShowing() || !drawThroughButton.isOn() ) {
            return;
        }
        WinDef.HWND hwnd = win32Bridge.findOwnWindowByTitle( overlayStageTitle );
        if ( hwnd == null ) {
            if ( attemptsLeft > 0 ) {
                Platform.runLater( () -> attachOverlayHwnd( attemptsLeft - 1 ) );
            }
            return;
        }
        overlayHwnd = hwnd;
        win32Bridge.enableDrawThrough( hwnd );
        win32Bridge.setOverlayHwnd( hwnd );
    }

    private void hideOverlay() {
        if ( overlayHwnd != null ) {
            win32Bridge.clearOverlayHwnd( overlayHwnd );
            win32Bridge.disableDrawThrough( overlayHwnd );
            overlayHwnd = null;
        }
        if ( overlayStage != null ) {
            overlayStage.hide();
        }
    }

    public void suspendOverlayForMinimize() {
        if ( overlayStage != null && overlayStage.isShowing() ) {
            overlaySuspendedByMinimize = true;
            hideOverlay();
        }
    }

    public void resumeOverlayAfterRestore() {
        if ( overlaySuspendedByMinimize ) {
            overlaySuspendedByMinimize = false;
            if ( drawThroughButton.isOn() && isVisible() ) {
                showOverlay();
            }
        }
    }

    private void activateDrawThrough() {
        if ( viewport.getWidth() < 1 || viewport.getHeight() < 1 ) {
            return;
        }
        if ( draggable != null ) {
            draggable.pin();
        }
        pseudoClassStateChanged( DRAW_THROUGH_PSEUDO_CLASS, true );
        resizeGrip.setVisible( false );
        overlayImageView.setImage( snapshotViewport() );
        showOverlay();
        viewport.setVisible( false );
    }

    private void disactivateDrawThrough() {
        hidePinNotice();
        pseudoClassStateChanged( DRAW_THROUGH_PSEUDO_CLASS, false );
        resizeGrip.setVisible( true );
        viewport.setVisible( true );
        hideOverlay();
        if ( draggable != null ) {
            draggable.unpin();
        }
    }

    private void stopDrawThrough() {
        drawThroughButton.setOnExternaly( false );
    }

    private WritableImage snapshotViewport() {
        boolean toolsVisible = toolsLayer.isVisible();
        toolsLayer.setVisible( false );
        SnapshotParameters params = new SnapshotParameters();
        params.setFill( Color.TRANSPARENT );
        WritableImage snapshot = new WritableImage(
                Math.max( 1, (int) viewport.getWidth() ), Math.max( 1, (int) viewport.getHeight() ) );

        viewport.snapshot( params, snapshot );
        toolsLayer.setVisible( toolsVisible );
        return snapshot;
    }

    private WritableImage snapshotCanvas() {
        int w = Math.max( 1, (int) Math.round( canvas.getWidth() ) );
        int h = Math.max( 1, (int) Math.round( canvas.getHeight() ) );
        SnapshotParameters params = new SnapshotParameters();
        params.setFill( Color.TRANSPARENT );
        WritableImage snap = new WritableImage( w, h );
        canvas.snapshot( params, snap );
        return snap;
    }

    private void centerInScene() {
        if ( getScene() == null ) {
            return;
        }
        applyCss();
        layout();
        setLayoutX( ( getScene().getWidth() - getWidth() ) / 2 );
        setLayoutY( ( getScene().getHeight() - getHeight() ) / 2 );
        Utils.clampToScene( this );
    }

    void beginTargeting( Note note ) {
        if ( note == null || mode != Mode.IDLE ) {
            return;
        }
        mode = Mode.AddingNoteNeck;
        targetingHead = note;
        previewLine = new Line();
        Color c = note.colorProperty.getValue();
        previewLine.setStroke( c != null ? c : Color.YELLOW );
        previewLine.setStrokeWidth( 2 );
        previewLine.getStrokeDashArray().addAll( 4.0, 4.0 );
        previewLine.setMouseTransparent( true );
        notesLayer.getChildren().add( previewLine );
        previewLine.toBack();
    }

    void beginDrawingArea( Note.Neck neck ) {
        if ( neck == null || neck.note == null || mode != Mode.IDLE ) {
            return;
        }
        mode = Mode.AddingNoteArea;
        drawingNeck = neck;
        drawingPoints = new ArrayList<>();
        previewPath = new Path();
        previewPath.setStrokeWidth( 1.5 );
        Color c = neck.note.colorProperty.getValue();
        previewPath.setStroke( c != null ? c : Color.YELLOW );
        previewPath.getStrokeDashArray().addAll( 6.0, 4.0 );
        previewPath.setMouseTransparent( true );
        previewPath.setFill( null );
        notesLayer.getChildren().add( previewPath );
        previewPath.toBack();
    }

    void onMeasureDeleted( MeasureX m ) {
        if ( m == null ) {
            return;
        }
        measures.remove( m );
        if ( measureX == m ) {
            measureX = null;
            if ( mode == Mode.AddingMeasure ) {
                mode = Mode.IDLE;
            }
        }
    }

    void onNoteDeleted( Note note ) {
        if ( note == null ) {
            return;
        }
        if ( targetingHead == note ) {
            cancelMode();
        }
    }

    void onNeckDeleted( Note.Neck neck ) {
        if ( neck == null ) {
            return;
        }
        if ( drawingNeck == neck ) {
            cancelMode();
        }
    }

    static CustomMenuItem menuItem( String text, Ikon iconCode, Color iconColor ) {
        return menuItem( text, null, iconCode, iconColor );
    }

    public static CustomMenuItem menuItem( String text, String shortcut, Ikon iconCode, Color iconColor ) {
        FontIcon icon = new FontIcon( iconCode );
        icon.setIconSize( 12 );
        icon.setIconColor( iconColor );
        icon.setStroke( Color.BLACK );
        icon.setStrokeWidth( 1.0 );
        icon.setStrokeType( StrokeType.OUTSIDE );

        StackPane wrapper = new StackPane( icon );
        wrapper.setMinWidth( 16 );
        wrapper.setPrefWidth( 16 );
        wrapper.setMaxWidth( 16 );
        wrapper.setAlignment( Pos.CENTER );

        Label title = new Label( text );
        title.getStyleClass().add( "kb-menu-action-label" );

        HBox row;
        if ( shortcut == null || shortcut.isBlank() ) {
            row = new HBox( 5, wrapper, title );
        }
        else {
            Region rowSpacer = new Region();
            HBox.setHgrow( rowSpacer, Priority.ALWAYS );
            Label shortcutLabel = new Label( shortcut );
            shortcutLabel.getStyleClass().add( "kb-menu-shortcut" );
            row = new HBox( 5, wrapper, title, rowSpacer, shortcutLabel );
        }
        row.setAlignment( Pos.CENTER_LEFT );
        row.setMinWidth( 0 );
        row.setPrefWidth( 176 );
        row.setMaxWidth( 176 );
        row.getStyleClass().add( "kb-compact-menu-row" );

        CustomMenuItem item = new CustomMenuItem( row );
        item.setHideOnClick( true );
        item.getStyleClass().add( "kb-ssv-menu-item" );
        return item;
    }

    public static Node createColorSwatch( String hex, double size ) {
        Color fill;
        try {
            fill = ( hex == null || hex.isBlank() ) ? Color.TRANSPARENT : Color.web( hex.trim() );
        }
        catch ( IllegalArgumentException e ) {
            fill = Color.TRANSPARENT;
        }
        double s = Math.max( 8, size );
        StackPane swatch = new StackPane();
        swatch.setMinSize( s, s );
        swatch.setPrefSize( s, s );
        swatch.setMaxSize( s, s );

        if ( fill.getOpacity() < 0.999 ) {
            Canvas checker = new Canvas( s, s );
            GraphicsContext g = checker.getGraphicsContext2D();
            double cell = Math.max( 3, s / 4.0 );
            for ( double y = 0; y < s; y += cell ) {
                for ( double x = 0; x < s; x += cell ) {
                    boolean light = ( ( (int) Math.floor( x / cell ) ) + ( (int) Math.floor( y / cell ) ) ) % 2 == 0;
                    g.setFill( light ? Color.WHITE : Color.web( "#CBD5E1" ) );
                    g.fillRect( x, y, cell, cell );
                }
            }
            javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle( s, s );
            clip.setArcWidth( 3 );
            clip.setArcHeight( 3 );
            checker.setClip( clip );
            swatch.getChildren().add( checker );
        }

        javafx.scene.shape.Rectangle overlay = new javafx.scene.shape.Rectangle( s, s );
        overlay.setArcWidth( 3 );
        overlay.setArcHeight( 3 );
        overlay.setFill( fill );
        overlay.setStroke( Color.web( "#8892a6", 0.8 ) );
        overlay.setStrokeWidth( 0.9 );
        swatch.getChildren().add( overlay );
        return swatch;
    }

    public void setHeaderToDrawThrough( boolean drawThrough ) {
        pseudoClassStateChanged( DRAW_THROUGH_PSEUDO_CLASS, drawThrough );
        header.getChildren().clear();
        if ( drawThrough ) {
            header.getChildren().addAll( drawThroughButton, drawThroughOpacitySlider, drawThroughOpacityLabel, spacerLeft, exitBtn );
        }
        else {
            header.getChildren().addAll( scBtn, drawThroughButton, cropResizeBtn, fillPicker, spacerLeft, titleLabel, spacerRight, undoBtn, redoBtn, maxMinBtn, exitBtn );
        }
    }

    public void setupContextMenu() {
        scBtn.setOnClick( event -> {
        cancelCropResizeMode();
        stopDrawThrough();
        currentFile = null;
        updateHeaderTooltip();
        if ( screenshotModeProperty != null ) {
            screenshotModeProperty.setValue( true );
        }
        } );
        maxMinBtn.setOnClick( e -> {
        maxMinBtn.stopHoldTimer();
        if ( e.getButton() == MouseButton.PRIMARY ) {
            toggleMaximize();
        }
        } );
        undoBtn.setOnClick( e -> {
        undoBtn.stopHoldTimer();
        if ( e.getButton() == MouseButton.PRIMARY ) {
            undo();
        }
        } );
        redoBtn.setOnClick( e -> {
        redoBtn.stopHoldTimer();
        if ( e.getButton() == MouseButton.PRIMARY ) {
            redo();
        }
        } );


        copyMI.setOnAction( event -> copyViewport() );
        pasteMI.setOnAction( event -> pasteImage() );
        saveMI.setOnAction( event -> saveCanvasSnapshot( getLastContextHost() ) );
        openMI.setOnAction( event -> openImageOnCanvas( getLastContextHost() ) );
        noteMI.setOnAction( event -> addNoteFromContextOrCenter( true ) );

        drawThroughButton.onProperty.addListener( ( observable, oldValue, newValue ) -> {
        if ( newValue && cropResizeMode ) {
            cancelCropResizeMode();
        }
        setHeaderToDrawThrough( newValue );
        if ( newValue ) {
            activateDrawThrough();
        }
        else {
            disactivateDrawThrough();
        }
        } );

        cropResizeBtn.onProperty.addListener( ( observable, oldValue, newValue ) -> {
        if ( cropCancelling ) {
            return;
        }
        if ( newValue ) {
            enterCropResizeMode();
        }
        else {
            commitCropResizeMode();
        }
        } );

        measureMI.setOnAction( ev -> startMeasureMode() );
        clearMI.setOnAction( event -> clearWorkspace() );

        slider.setPrefWidth( 84 );
        penOpacitySlider.setPrefWidth( 84 );
        sizeRow.setAlignment( Pos.CENTER_LEFT );
        penOpacityRow.setAlignment( Pos.CENTER_LEFT );
        sizeLabel.setMinWidth( 40 );
        penOpacityLabel.setMinWidth( 40 );
        for ( Node n : List.of( sizeRow.getChildren().get( 0 ), penOpacityRow.getChildren().get( 0 ) ) ) {
            n.getStyleClass().add( "kb-menu-action-label" );
            if ( n instanceof Label l ) {
                l.setMinWidth( 28 );
            }
        }
        sizeLabel.getStyleClass().add( "kb-menu-action-label" );
        penOpacityLabel.getStyleClass().add( "kb-menu-action-label" );

        highlighterMI.setOnAction( e -> setHighlighterMode( highlighterMI.isSelected(), true ) );
        Menu penColorMenu = buildPenColorMenu();

        Menu bgMenu = buildBackgroundMenu();
        rootCM = new ContextMenu(
                sizeMenuItem,
                penColorMenu,
                highlighterMI,
                new SeparatorMenuItem(),
                copyMI, pasteMI, saveMI, openMI, new SeparatorMenuItem(), bgMenu, extraMenu
        );
        rootCM.getStyleClass().add( "kb-context-menu" );
        rootCM.setOnHidden( e -> {
        if ( !isRestoring ) {
            scheduleSave();
        }
        } );
    }

    private Menu buildPenColorMenu() {
        penColorSwatch.setArcWidth( 3 );
        penColorSwatch.setArcHeight( 3 );
        penColorSwatch.setStrokeWidth( 0.9 );
        Menu penColorMenu = new Menu( "Pen Color", penColorSwatch );

        GridPane grid = new GridPane();
        grid.setHgap( 6 );
        grid.setVgap( 6 );
        grid.setPadding( new Insets( 6, 8, 6, 8 ) );
        for ( int i = 0; i < Note.PALETTE.length; i++ ) {
            Color c = Note.PALETTE[ i ];
            javafx.scene.shape.Rectangle r = new javafx.scene.shape.Rectangle( 22, 22, c );
            r.setArcWidth( 6 );
            r.setArcHeight( 6 );
            double lum = 0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue();
            r.setStroke( lum > 0.72 ? Color.rgb( 0, 0, 0, 0.35 ) : Color.rgb( 255, 255, 255, 0.48 ) );
            r.setCursor( Cursor.HAND );
            r.setOnMouseClicked( ev -> {
            ev.consume();
            setPenColor( c, true );
            scheduleSave();
            rootCM.hide();
            } );
            grid.add( r, i % Note.PALETTE_COLS, i / Note.PALETTE_COLS );
        }
        CustomMenuItem swatchesMI = new CustomMenuItem( grid, false );
        swatchesMI.getStyleClass().add( "kb-ssv-menu-item" );

        swapBackDot.setLayoutX( 5 );
        swapBackDot.setLayoutY( 5 );
        swapFrontDot.setLayoutX( 0 );
        swapFrontDot.setLayoutY( 0 );
        Group swapDots = new Group( swapBackDot, swapFrontDot );
        Label swapLabel = new Label( "Swap previous color" );
        swapLabel.getStyleClass().add( "kb-menu-action-label" );
        Region swapSpacer = new Region();
        HBox.setHgrow( swapSpacer, Priority.ALWAYS );
        Label swapShortcut = new Label( "X" );
        swapShortcut.getStyleClass().add( "kb-menu-shortcut" );
        HBox swapRow = new HBox( 8, swapDots, swapLabel, swapSpacer, swapShortcut );
        swapRow.setAlignment( Pos.CENTER_LEFT );
        swapRow.setPadding( new Insets( 2, 4, 2, 4 ) );
        swapRow.setCursor( Cursor.HAND );
        swapRow.setOnMouseClicked( ev -> {
        ev.consume();
        swapPenColors();
        rootCM.hide();
        } );
        CustomMenuItem swapMI = new CustomMenuItem( swapRow, false );
        swapMI.getStyleClass().add( "kb-ssv-menu-item" );
        swapMI.setOnAction( ev -> {
        swapPenColors();
        rootCM.hide();
        } );
        updateSwapDots();

        MenuItem moreColorsMI = new MenuItem( "More Colors" );
        moreColorsMI.setOnAction( ev -> showMorePenColorsPopup() );

        penColorMenu.getItems().addAll(
                penOpacityMenuItem,
                new SeparatorMenuItem(),
                swatchesMI,
                swapMI,
                new SeparatorMenuItem(),
                moreColorsMI
        );
        return penColorMenu;
    }

    private void showMorePenColorsPopup() {
        Color original = currentPenColor != null ? currentPenColor : Color.BLUE;
        double sx = lastContextSceneX >= 0 ? lastContextSceneX : Double.NaN;
        double sy = lastContextSceneY >= 0 ? lastContextSceneY : Double.NaN;
        Utils.showColorPickerPopup( this, sx, sy, original, chosen -> {
        setPenColor( chosen, true );
        if ( !isRestoring ) {
            scheduleSave();
        }
        } );
    }

    private static double luminance( Color c ) {
        return 0.2126 * c.getRed() + 0.7152 * c.getGreen() + 0.0722 * c.getBlue();
    }

    private static Color opaqueColor( Color c ) {
        return c == null ? Color.BLUE : Color.color( c.getRed(), c.getGreen(), c.getBlue(), 1.0 );
    }

    private double effectiveStrokeWidth() {
        return Math.max( 0.1, slider.getValue() * ( highlighterMode ? HIGHLIGHTER_WIDTH_FACTOR : 1.0 ) );
    }

    private double effectiveInkOpacity() {
        double base = currentPenColor != null ? currentPenColor.getOpacity() : 1.0;
        double alpha = base * penOpacity * ( highlighterMode ? HIGHLIGHTER_OPACITY : 1.0 );
        return Math.max( 0.05, Math.min( 1.0, alpha ) );
    }

    private Color effectiveInkColor() {
        Color c = currentPenColor != null ? currentPenColor : Color.BLUE;
        return Color.color( c.getRed(), c.getGreen(), c.getBlue(), effectiveInkOpacity() );
    }

    private void updateSwapDots() {
        Color cur = opaqueColor( currentPenColor );
        Color prev = opaqueColor( previousPenColor );
        penColorSwatch.setFill( effectiveInkColor() );
        penColorSwatch.setStroke( luminance( cur ) > 0.72 ? Color.rgb( 15, 23, 42, 0.65 ) : Color.web( "#8892a6", 0.85 ) );
        swapFrontDot.setFill( cur );
        swapFrontDot.setStroke( luminance( cur ) > 0.72 ? Color.rgb( 15, 23, 42, 0.7 ) : Color.rgb( 255, 255, 255, 0.85 ) );
        swapFrontDot.setStrokeWidth( 1.0 );
        swapBackDot.setFill( prev );
        swapBackDot.setStroke( luminance( prev ) > 0.72 ? Color.rgb( 15, 23, 42, 0.7 ) : Color.rgb( 255, 255, 255, 0.85 ) );
        swapBackDot.setStrokeWidth( 1.0 );
    }

    private void setPenColor( Color c, boolean recordPrevious ) {
        if ( c == null ) {
            return;
        }
        Color clean = c;
        if ( recordPrevious && currentPenColor != null && !colorsClose( currentPenColor, clean ) ) {
            previousPenColor = currentPenColor;
        }
        currentPenColor = clean;
        updateSwapDots();
        updatePenVisual();
    }

    private void swapPenColors() {
        if ( previousPenColor == null ) {
            return;
        }
        Color old = currentPenColor != null ? currentPenColor : Color.BLUE;
        Color next = previousPenColor;
        previousPenColor = old;
        setPenColor( next, false );
        scheduleSave();
        flashPenPreview( highlighterMode ? "HL" : null );
    }

    private void setHighlighterMode( boolean on, boolean save ) {
        highlighterMode = on;
        highlighterMI.setSelected( on );
        updatePenSizeLabels();
        updatePenVisual();
        flashPenPreview( on ? "HL" : "Pen" );
        if ( save && !isRestoring ) {
            scheduleSave();
        }
    }

    private static boolean colorsClose( Color a, Color b ) {
        if ( a == null || b == null ) {
            return false;
        }
        return Math.abs( a.getRed() - b.getRed() ) < 0.004
               && Math.abs( a.getGreen() - b.getGreen() ) < 0.004
               && Math.abs( a.getBlue() - b.getBlue() ) < 0.004
               && Math.abs( a.getOpacity() - b.getOpacity() ) < 0.01;
    }

    private void updatePenSizeLabels() {
        double w = effectiveStrokeWidth();
        sizeLabel.setText( highlighterMode ? String.format( "%.1f*", w ) : String.format( "%.1f", slider.getValue() ) );
        penOpacityLabel.setText( Math.round( penOpacity * 100 ) + "%" );
    }

    private void adjustPenSize( double delta ) {
        double next = Math.round( ( slider.getValue() + delta ) * 10.0 ) / 10.0;
        slider.setValue( Math.max( slider.getMin(), Math.min( slider.getMax(), next ) ) );
        flashPenPreview( null );
        if ( !isRestoring ) {
            scheduleSave();
        }
    }

    private void flashPenPreview( String prefix ) {
        double z = Math.max( 0.05, zoomFactor );
        if ( lastHoverCanvasX >= 0 && lastHoverCanvasY >= 0 ) {
            pen.setLayoutX( lastHoverCanvasX );
            pen.setLayoutY( lastHoverCanvasY );
        }
        else if ( canvas.getWidth() > 0 && canvas.getHeight() > 0 ) {
            pen.setLayoutX( canvas.getWidth() / 2.0 );
            pen.setLayoutY( canvas.getHeight() / 2.0 );
        }
        String label = String.format( "%.1f px", effectiveStrokeWidth() );
        if ( prefix != null && !prefix.isEmpty() ) {
            label = prefix + "  " + label;
        }
        else if ( highlighterMode ) {
            label = "HL  " + label;
        }
        penSizeBadgeLabel.setText( label );
        penBadgeScale.setX( 1.0 / z );
        penBadgeScale.setY( 1.0 / z );
        double r = Math.max( 0.5, effectiveStrokeWidth() / 2.0 );
        penSizeBadge.setLayoutX( r + 8.0 / z );
        penSizeBadge.setLayoutY( r + 4.0 / z );
        penSizeBadge.setVisible( true );
        toolsLayer.setVisible( true );
        pen.setVisible( true );
        penPreviewHide.playFromStart();
    }

    private Menu buildBackgroundMenu() {
        FontIcon bgIcon = FontIcon.of( FontAwesomeSolid.FILL_DRIP, 12, Color.WHITE );
        bgIcon.setStroke( Color.BLACK );
        bgIcon.setStrokeWidth( 1.0 );
        bgIcon.setStrokeType( StrokeType.OUTSIDE );
        Menu bgMenu = new Menu( "Background", bgIcon );
        for ( Map.Entry<String, String> entry : BG_COLORS ) {
            String name = entry.getKey();
            String hex = entry.getValue();
            Node swatch = createColorSwatch( hex, 12 );
            Label label = new Label( name );
            label.getStyleClass().add( "kb-menu-action-label" );
            HBox row = new HBox( 8, swatch, label );
            row.setAlignment( Pos.CENTER_LEFT );
            row.setMinWidth( 0 );
            row.setPrefWidth( 176 );
            row.setMaxWidth( 176 );
            row.getStyleClass().add( "kb-compact-menu-row" );
            CustomMenuItem colorItem = new CustomMenuItem( row );
            colorItem.setHideOnClick( true );
            colorItem.getStyleClass().add( "kb-ssv-menu-item" );
            colorItem.setOnAction( e -> {
            Color chosen = Color.web( hex );
            showFillConfirmation( stage, chosen );
            } );
            bgMenu.getItems().add( colorItem );
        }
        bgMenu.getItems().add( new SeparatorMenuItem() );
        MenuItem customColorItem = new MenuItem( "More Colors" );
        customColorItem.setOnAction( e -> showCustomBackgroundColorDialog() );
        bgMenu.getItems().add( customColorItem );
        return bgMenu;
    }

    private void showCustomBackgroundColorDialog() {
        Color original = lastFillColor != null ? lastFillColor : DEFAULT_FILL_COLOR;
        double sx = lastContextSceneX >= 0 ? lastContextSceneX : Double.NaN;
        double sy = lastContextSceneY >= 0 ? lastContextSceneY : Double.NaN;
        Utils.showColorPickerPopup( this, sx, sy, original, chosen -> showFillConfirmation( stage, chosen ) );
    }

    private void startMeasureMode() {
        if ( drawThroughButton.isOn() || cropResizeMode ) {
            return;
        }
        if ( noteProperty.get() != null ) {
            noteProperty.get().setEdit( false );
            noteProperty.set( null );
        }
        cancelMode();
        mode = Mode.AddingMeasure;
    }

    private void clearWorkspace() {
        if ( drawThroughButton.isOn() || cropResizeMode ) {
            return;
        }
        cancelPendingDot();
        pushUndoState();
        if ( noteProperty.get() != null ) {
            noteProperty.get().setEdit( false );
            noteProperty.set( null );
        }
        cancelMode();
        clearAllNotes();
        scheduleSave();
    }

    private void addNoteFromContextOrCenter( boolean useContextPoint ) {
        if ( drawThroughButton.isOn() || cropResizeMode ) {
            return;
        }
        double cx = canvas.getWidth() * 0.5;
        double cy = canvas.getHeight() * 0.5;
        if ( useContextPoint && lastContextSceneX >= 0 && lastContextSceneY >= 0 ) {
            Point2D p = canvas.sceneToLocal( lastContextSceneX, lastContextSceneY );
            if ( p != null ) {
                cx = p.getX();
                cy = p.getY();
            }
        }
        else if ( !useContextPoint && lastHoverCanvasX >= 0 && lastHoverCanvasY >= 0
                  && lastHoverCanvasX <= canvas.getWidth() && lastHoverCanvasY <= canvas.getHeight() ) {
            cx = lastHoverCanvasX;
            cy = lastHoverCanvasY;
        }
        pushUndoState();
        new Note( this, "New Note", cx, cy );
        scheduleSave();
    }

    private Point2D getLastContextHost() {
        if ( lastContextSceneX >= 0 && lastContextSceneY >= 0 ) {
            return globalPane.sceneToLocal( lastContextSceneX, lastContextSceneY );
        }
        Bounds vb = globalPane.sceneToLocal( viewport.localToScene( viewport.getBoundsInLocal() ) );
        if ( vb != null ) {
            return new Point2D( vb.getCenterX(), vb.getCenterY() );
        }
        return new Point2D( Utils.sceneWidth( globalPane ) * 0.5, Utils.sceneHeight( globalPane ) * 0.5 );
    }

    private void clearAllNotes() {
        for ( Note n : new ArrayList<>( notes ) ) {
            n.deleteEntirely();
        }
        notes.clear();
        for ( MeasureX m : new ArrayList<>( measures ) ) {
            m.delete();
        }
        measures.clear();
        measureX = null;
        notesLayer.getChildren().clear();
        verticesLayer.getChildren().clear();
    }

    private void resetAnnotationsForNewImage() {
        if ( noteProperty.get() != null ) {
            noteProperty.get().setEdit( false );
            noteProperty.set( null );
        }
        cancelMode();
        clearAllNotes();
    }

    private void enterCropResizeMode() {
        if ( cropResizeMode ) {
            return;
        }
        if ( drawThroughButton.isOn() || imageView.getImage() == null ) {
            cropCancelling = true;
            cropResizeBtn.setOnExternaly( false );
            cropCancelling = false;
            return;
        }
        flushPendingDot();
        if ( noteProperty.get() != null ) {
            noteProperty.get().setEdit( false );
            noteProperty.set( null );
        }
        cancelMode();

        cropSavedZoom = zoomFactor;
        cropSavedUserZoomRatio = userZoomRatio;
        cropSavedOffsetX = offsetX;
        cropSavedOffsetY = offsetY;
        cropSavedVw = viewport.getWidth();
        cropSavedVh = viewport.getHeight();
        cropSavedPrefW = getPrefWidth();
        cropSavedPrefH = getPrefHeight();
        cropSavedW = getWidth() > 0 ? getWidth() : getPrefWidth();
        cropSavedH = getHeight() > 0 ? getHeight() : getPrefHeight();
        cropSavedLayoutX = getLayoutX();
        cropSavedLayoutY = getLayoutY();
        cropSavedMaximized = maximized;

        cropResizeMode = true;
        pseudoClassStateChanged( CROP_RESIZE_PSEUDO_CLASS, true );
        titleLabel.setText( "Crop & Resize" );
        cropResizeBtn.tt( "Apply Crop & Resize (R) \u2022 Esc to cancel" );

        Color fillColor = lastFillColor != null ? lastFillColor : ( fillPicker.getValue() != null ? fillPicker.getValue() : DEFAULT_FILL_COLOR );
        if ( fillColor != null && fillColor.getOpacity() > 0 ) {
            viewport.setBackground( new Background( new BackgroundFill( fillColor, CornerRadii.EMPTY, Insets.EMPTY ) ) );
        }
        else {
            viewport.setBackground( Background.EMPTY );
        }

        notesLayer.setMouseTransparent( true );
        verticesLayer.setMouseTransparent( true );
        toolsLayer.setVisible( false );
        pen.setVisible( false );
        eraser.setVisible( false );
        viewport.setCursor( Cursor.OPEN_HAND );
        canvas.setCursor( Cursor.OPEN_HAND );
    }

    private void exitCropResizeVisuals() {
        cropResizeMode = false;
        pseudoClassStateChanged( CROP_RESIZE_PSEUDO_CLASS, false );
        titleLabel.setText( "Image Viewer & ScreenShot" );
        cropResizeBtn.tt( "Crop & Resize (R)" );
        viewport.setBackground( Background.EMPTY );
        notesLayer.setMouseTransparent( false );
        verticesLayer.setMouseTransparent( false );
        viewport.setCursor( Cursor.DEFAULT );
        canvas.setCursor( Cursor.DEFAULT );
        activeToolButton = null;
    }

    private void cancelCropResizeMode() {
        if ( !cropResizeMode ) {
            return;
        }
        cropCancelling = true;
        try {
            exitCropResizeVisuals();
            zoomFactor = cropSavedZoom;
            userZoomRatio = cropSavedUserZoomRatio;
            offsetX = cropSavedOffsetX;
            offsetY = cropSavedOffsetY;
            lastViewportW = cropSavedVw;
            lastViewportH = cropSavedVh;
            scale.setX( zoomFactor );
            scale.setY( zoomFactor );
            translate.setX( offsetX );
            translate.setY( offsetY );
            maximized = cropSavedMaximized;
            maxMinIcon.setIconCode( maximized ? FontAwesomeSolid.COMPRESS : FontAwesomeSolid.EXPAND );
            maxMinBtn.tt( maximized ? "Restore Size" : "Maximize" );
            setPrefSize( cropSavedPrefW, cropSavedPrefH );
            resizeRelocate( cropSavedLayoutX, cropSavedLayoutY, cropSavedW, cropSavedH );
            clamp();
            updatePenVisual();
            if ( cropResizeBtn.isOn() ) {
                cropResizeBtn.setOnExternaly( false );
            }
        }
        finally {
            cropCancelling = false;
        }
    }

    private void commitCropResizeMode() {
        if ( !cropResizeMode ) {
            return;
        }
        double vw = viewport.getWidth();
        double vh = viewport.getHeight();
        double z = zoomFactor;
        double ox = offsetX;
        double oy = offsetY;

        exitCropResizeVisuals();

        if ( vw <= 1 || vh <= 1 || z <= 0 || imageView.getImage() == null ) {
            clamp();
            updatePenVisual();
            return;
        }

        boolean changed = Math.abs( z - cropSavedZoom ) > 1e-4
                          || Math.abs( ox - cropSavedOffsetX ) > 0.5
                          || Math.abs( oy - cropSavedOffsetY ) > 0.5
                          || Math.abs( vw - cropSavedVw ) > 0.5
                          || Math.abs( vh - cropSavedVh ) > 0.5;
        if ( !changed ) {
            clamp();
            updatePenVisual();
            return;
        }

        int oldW = Math.max( 1, getImageW() );
        int oldH = Math.max( 1, getImageH() );
        int newW = (int) Math.max( 1, Math.min( 10000, Math.round( vw ) ) );
        int newH = (int) Math.max( 1, Math.min( 10000, Math.round( vh ) ) );

        pushUndoState();

        Image oldBg = imageView.getImage();
        WritableImage oldCanvasSnap = snapshotCanvas();
        List<NoteSnapshot> oldNotes = new ArrayList<>();
        for ( Note n : notes ) {
            oldNotes.add( n.toSnapshot() );
        }

        Color bgColor = lastFillColor != null ? lastFillColor : ( fillPicker.getValue() != null ? fillPicker.getValue() : DEFAULT_FILL_COLOR );
        SnapshotParameters params = new SnapshotParameters();
        params.setFill( Color.TRANSPARENT );

        Canvas bgCanvas = new Canvas( newW, newH );
        GraphicsContext bgGc = bgCanvas.getGraphicsContext2D();
        if ( bgColor != null && bgColor.getOpacity() > 0 ) {
            bgGc.setFill( bgColor );
            bgGc.fillRect( 0, 0, newW, newH );
        }
        bgGc.drawImage( oldBg, ox, oy, oldW * z, oldH * z );
        WritableImage newBg = new WritableImage( newW, newH );
        bgCanvas.snapshot( params, newBg );

        Canvas inkCanvas = new Canvas( newW, newH );
        GraphicsContext inkGc = inkCanvas.getGraphicsContext2D();
        if ( oldCanvasSnap != null ) {
            inkGc.drawImage( oldCanvasSnap, ox, oy, oldW * z, oldH * z );
        }
        WritableImage newCanvasSnap = new WritableImage( newW, newH );
        inkCanvas.snapshot( params, newCanvasSnap );

        if ( maximized && ( Math.abs( vw - cropSavedVw ) > 0.5 || Math.abs( vh - cropSavedVh ) > 0.5 ) ) {
            maximized = false;
            maxMinIcon.setIconCode( FontAwesomeSolid.EXPAND );
            maxMinBtn.tt( "Maximize" );
        }

        showDrawingWindow( newBg );
        double postScale = canvas.getWidth() / newW;
        gc.drawImage( newCanvasSnap, 0, 0, canvas.getWidth(), canvas.getHeight() );

        double totalScale = z * postScale;
        double totalOx = ox * postScale;
        double totalOy = oy * postScale;

        for ( Note n : new ArrayList<>( notes ) ) {
            n.deleteEntirely();
        }
        notes.clear();
        for ( NoteSnapshot ns : oldNotes ) {
            Note.fromSnapshot( this, transformNoteSnapshot( ns, totalScale, totalOx, totalOy ) );
        }
        for ( MeasureX m : measures ) {
            m.transform( totalScale, totalOx, totalOy );
        }

        updatePenVisual();
        scheduleSave();
    }

    private static NoteSnapshot transformNoteSnapshot( NoteSnapshot ns, double s, double ox, double oy ) {
        List<NeckSnapshot> newNecks = new ArrayList<>();
        if ( ns.necks != null ) {
            for ( NeckSnapshot nk : ns.necks ) {
                List<double[]> newPts = null;
                if ( nk.bodyPoints != null ) {
                    newPts = new ArrayList<>( nk.bodyPoints.size() );
                    for ( double[] pt : nk.bodyPoints ) {
                        if ( pt != null && pt.length >= 2 ) {
                            newPts.add( new double[]{pt[0] * s + ox, pt[1] * s + oy} );
                        }
                    }
                }
                newNecks.add( new NeckSnapshot( nk.x * s + ox, nk.y * s + oy, newPts, nk.bodyStripeOpacity ) );
            }
        }
        return new NoteSnapshot( ns.text, ns.x * s + ox, ns.y * s + oy, ns.color, newNecks );
    }

    private int getImageH() {
        if ( imageView.getImage() == null ) {
            return defaultImageHeight;
        }
        double w = imageView.getImage().getWidth();
        double h = imageView.getImage().getHeight();
        if ( w > maxW || h > maxH ) {
            double s = Math.min( maxW / w, maxH / h );
            h *= s;
        }
        return (int) Math.max( 1, h );
    }

    private int getImageW() {
        if ( imageView.getImage() == null ) {
            return defaultImageWidth;
        }
        double w = imageView.getImage().getWidth();
        double h = imageView.getImage().getHeight();
        if ( w > maxW || h > maxH ) {
            double s = Math.min( maxW / w, maxH / h );
            w *= s;
        }
        return (int) Math.max( 1, w );
    }

    private WritableImage createFilledImage( double w, double h, Color color ) {
        int width = Math.max( 1, (int) w );
        int height = Math.max( 1, (int) h );
        Canvas c = new Canvas( width, height );
        GraphicsContext g = c.getGraphicsContext2D();
        g.setFill( color );
        g.fillRect( 0, 0, width, height );
        SnapshotParameters params = new SnapshotParameters();
        params.setFill( Color.TRANSPARENT );
        WritableImage img = new WritableImage( width, height );
        c.snapshot( params, img );
        return img;
    }

    private boolean isNoteSelected() {
        return noteProperty.getValue() != null;
    }

    public void initPen() {
        liveStrokeOverlay.setMouseTransparent( true );
        liveStrokePath.setFill( null );
        liveStrokePath.setStrokeLineCap( StrokeLineCap.ROUND );
        liveStrokePath.setStrokeLineJoin( StrokeLineJoin.ROUND );
        liveStrokePath.setVisible( false );
        shiftLinePreview.setStrokeLineCap( StrokeLineCap.ROUND );
        shiftLinePreview.setVisible( false );

        // Exact-size nib preview ring (stays in canvas pixel coordinates so zoom matches real stroke width)
        penRingOuter.setCenterX( 0 );
        penRingOuter.setCenterY( 0 );
        penRingInner.setCenterX( 0 );
        penRingInner.setCenterY( 0 );
        penRingInner.setFill( Color.TRANSPARENT );
        penCenterDot.setCenterX( 0 );
        penCenterDot.setCenterY( 0 );

        // Fixed-screen-size multi-part stylus/pen icon floating up-right of the nib tip
        penNib.setContent( "M0,0 L3.5,-8.5 L8.5,-3.5 Z" );
        penNib.setStrokeWidth( 0.85 );
        penNib.setStrokeLineJoin( StrokeLineJoin.ROUND );

        penCollar.setContent( "M3.5,-8.5 L6,-11 L11,-6 L8.5,-3.5 Z" );
        penCollar.setFill( Color.web( "#e5e7eb" ) );
        penCollar.setStroke( Color.web( "#1e2430" ) );
        penCollar.setStrokeWidth( 0.85 );
        penCollar.setStrokeLineJoin( StrokeLineJoin.ROUND );

        penBarrel.setContent( "M6,-11 L17,-22 Q19.5,-24.5 22,-22 Q24.5,-19.5 22,-17 L11,-6 Z" );
        penBarrel.setStroke( Color.web( "#1e2430" ) );
        penBarrel.setStrokeWidth( 0.85 );
        penBarrel.setStrokeLineJoin( StrokeLineJoin.ROUND );

        penAccent.setContent( "M13.5,-18.5 L16,-21 L21,-16 L18.5,-13.5 Z" );
        penAccent.setStroke( Color.rgb( 15, 23, 42, 0.45 ) );
        penAccent.setStrokeWidth( 0.55 );

        penHighlight.setContent( "M7.5,-10.5 L18,-21" );
        penHighlight.setFill( null );
        penHighlight.setStroke( Color.rgb( 255, 255, 255, 0.36 ) );
        penHighlight.setStrokeWidth( 1.15 );
        penHighlight.setStrokeLineCap( StrokeLineCap.ROUND );

        penIcon.getChildren().setAll( penBarrel, penAccent, penHighlight, penCollar, penNib );
        penIcon.getTransforms().setAll( penIconScale );
        penIcon.setEffect( dropShadowsEnabled ? new DropShadow( 4, 0, 1.5, Color.rgb( 0, 0, 0, 0.35 ) ) : null );

        penSizeBadgeLabel.setStyle( "-fx-text-fill: white; -fx-font-size: 10px; -fx-font-weight: bold;" );
        penSizeBadge.setStyle( "-fx-background-color: rgba(17, 24, 39, 0.86); -fx-background-radius: 5; -fx-padding: 1.5 5;" );
        penSizeBadge.getTransforms().setAll( penBadgeScale );
        penSizeBadge.setMouseTransparent( true );
        penSizeBadge.setVisible( false );

        penPreviewHide.setOnFinished( e -> {
        penSizeBadge.setVisible( false );
        if ( activeToolButton == null ) {
            pen.setVisible( false );
        }
        } );

        pendingDotTimer.setOnFinished( e -> flushPendingDot() );

        pen.getChildren().setAll( penRingOuter, penRingInner, penCenterDot, penIcon, penSizeBadge );
        pen.setMouseTransparent( true );
        pen.setVisible( false );

        if ( currentPenColor == null ) {
            currentPenColor = Color.BLUE;
        }
        updateSwapDots();
        updatePenSizeLabels();
        updatePenVisual();
    }

    private void updatePenVisual() {
        double z = Math.max( 0.05, zoomFactor );
        double width = effectiveStrokeWidth();
        double r = Math.max( 0.5, width / 2.0 );
        Color ink = currentPenColor != null ? currentPenColor : Color.BLUE;
        boolean lightInk = luminance( ink ) > 0.72;

        // Dual-contrast nib preview ring
        penRingOuter.setRadius( r );
        penRingOuter.setFill( Color.color( ink.getRed(), ink.getGreen(), ink.getBlue(), highlighterMode ? 0.24 : 0.14 ) );
        penRingOuter.setStroke( lightInk ? Color.rgb( 15, 23, 42, 0.9 ) : Color.rgb( 20, 22, 28, 0.85 ) );
        penRingOuter.setStrokeWidth( 1.35 / z );

        boolean showInnerRing = r * z >= 3.2;
        penRingInner.setVisible( showInnerRing );
        if ( showInnerRing ) {
            penRingInner.setRadius( Math.max( 0.25, r - 0.9 / z ) );
            penRingInner.setStroke( Color.rgb( 255, 255, 255, 0.92 ) );
            penRingInner.setStrokeWidth( 0.8 / z );
        }

        boolean showDot = r * z < 4.5;
        penCenterDot.setVisible( showDot );
        if ( showDot ) {
            penCenterDot.setRadius( 1.4 / z );
            penCenterDot.setFill( opaqueColor( ink ) );
            penCenterDot.setStroke( lightInk ? Color.rgb( 15, 23, 42, 0.85 ) : Color.rgb( 255, 255, 255, 0.9 ) );
            penCenterDot.setStrokeWidth( 0.55 / z );
        }

        // Fixed-screen-size pen icon floating cleanly outside the nib ring
        Color opaque = opaqueColor( ink );
        penNib.setFill( opaque );
        penNib.setStroke( lightInk ? Color.rgb( 15, 23, 42, 0.85 ) : Color.rgb( 15, 23, 42, 0.7 ) );
        penAccent.setFill( opaque );
        penBarrel.setFill( highlighterMode ? Color.web( "#f1f5f9" ) : Color.web( "#2b3240" ) );
        penHighlight.setStroke( highlighterMode ? Color.rgb( 255, 255, 255, 0.65 ) : Color.rgb( 255, 255, 255, 0.34 ) );

        penIconScale.setX( 1.0 / z );
        penIconScale.setY( 1.0 / z );
        double gap = r + 3.0 / z;
        penIcon.setLayoutX( gap );
        penIcon.setLayoutY( -gap );
    }

    private void flushPendingDot() {
        if ( !hasPendingDot ) {
            return;
        }
        hasPendingDot = false;
        double x = pendingDotX;
        double y = pendingDotY;
        HistoryState undoSnap = pendingDotUndoState;
        pendingDotUndoState = null;

        commitDot( x, y );
        if ( undoSnap != null ) {
            pushState( undoSnap );
            scheduleSave();
        }
    }

    private void cancelPendingDot() {
        pendingDotTimer.stop();
        hasPendingDot = false;
        pendingDotUndoState = null;
    }

    private void commitDot( double x, double y ) {
        double d = effectiveStrokeWidth();
        double r = d / 2.0;
        Color ink = opaqueColor( currentPenColor );
        gc.save();
        gc.setGlobalAlpha( effectiveInkOpacity() );
        gc.setFill( ink );
        gc.fillOval( x - r, y - r, d, d );
        gc.restore();
    }

    private void commitStraightLine( double x0, double y0, double x1, double y1 ) {
        Color ink = opaqueColor( currentPenColor );
        gc.save();
        gc.setGlobalAlpha( effectiveInkOpacity() );
        gc.setStroke( ink );
        gc.setLineWidth( effectiveStrokeWidth() );
        gc.setLineCap( StrokeLineCap.ROUND );
        gc.setLineJoin( StrokeLineJoin.ROUND );
        gc.strokeLine( x0, y0, x1, y1 );
        gc.restore();
    }

    private void commitSmoothStroke( List<double[]> pts ) {
        if ( pts.isEmpty() ) {
            return;
        }
        if ( pts.size() == 1 ) {
            commitDot( pts.get( 0 )[ 0 ], pts.get( 0 )[ 1 ] );
            return;
        }
        Color ink = opaqueColor( currentPenColor );
        gc.save();
        gc.setGlobalAlpha( effectiveInkOpacity() );
        gc.setStroke( ink );
        gc.setLineWidth( effectiveStrokeWidth() );
        gc.setLineCap( StrokeLineCap.ROUND );
        gc.setLineJoin( StrokeLineJoin.ROUND );
        gc.beginPath();
        double[] p0 = pts.get( 0 );
        gc.moveTo( p0[ 0 ], p0[ 1 ] );
        if ( pts.size() == 2 ) {
            double[] p1 = pts.get( 1 );
            gc.lineTo( p1[ 0 ], p1[ 1 ] );
        }
        else {
            for ( int i = 1; i < pts.size() - 1; i++ ) {
                double[] cur = pts.get( i );
                double[] nxt = pts.get( i + 1 );
                double mx = ( cur[ 0 ] + nxt[ 0 ] ) * 0.5;
                double my = ( cur[ 1 ] + nxt[ 1 ] ) * 0.5;
                gc.quadraticCurveTo( cur[ 0 ], cur[ 1 ], mx, my );
            }
            double[] last = pts.get( pts.size() - 1 );
            gc.lineTo( last[ 0 ], last[ 1 ] );
        }
        gc.stroke();
        gc.restore();
    }

    private static Point2D snapStraightEnd( double x0, double y0, double x1, double y1 ) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double dist = Math.hypot( dx, dy );
        if ( dist < 1.0 ) {
            return new Point2D( x1, y1 );
        }
        double angle = Math.toDegrees( Math.atan2( dy, dx ) );
        double[] snaps = { 0, 45, 90, 135, 180, -180, -135, -90, -45 };
        for ( double s : snaps ) {
            if ( Math.abs( angle - s ) <= 5.0 ) {
                double rad = Math.toRadians( s );
                return new Point2D( x0 + Math.cos( rad ) * dist, y0 + Math.sin( rad ) * dist );
            }
        }
        return new Point2D( x1, y1 );
    }

    public void initEraser() {
        // Dual-contrast square matching exact gc.clearRect erase area
        eraserSquareOuter.setFill( Color.rgb( 255, 255, 255, 0.14 ) );
        eraserSquareOuter.setStroke( Color.rgb( 20, 22, 28, 0.85 ) );
        eraserSquareOuter.setStrokeWidth( 1.5 );

        eraserSquareInner.setFill( Color.TRANSPARENT );
        eraserSquareInner.setStroke( Color.rgb( 255, 255, 255, 0.92 ) );
        eraserSquareInner.setStrokeWidth( 0.9 );

        // Two-tone beveled eraser icon floating beside the erase square
        SVGPath tip = new SVGPath();
        tip.setContent( "M0-6 L6-12 L14-4 L8 2 Q5 5 2 2 L-1-1 Q-3-3 0-6 Z" );
        tip.setFill( Color.web( "#f472b6" ) );
        tip.setStroke( Color.web( "#1e2430" ) );
        tip.setStrokeWidth( 0.9 );

        SVGPath band = new SVGPath();
        band.setContent( "M6-12 L10-16 L18-8 L14-4 Z" );
        band.setFill( Color.web( "#e5e7eb" ) );
        band.setStroke( Color.web( "#1e2430" ) );
        band.setStrokeWidth( 0.9 );

        SVGPath sleeve = new SVGPath();
        sleeve.setContent( "M10-16 L20-26 Q23-29 26-26 L30-22 Q33-19 30-16 L18-8 Z" );
        sleeve.setFill( Color.web( "#60a5fa" ) );
        sleeve.setStroke( Color.web( "#1e2430" ) );
        sleeve.setStrokeWidth( 0.9 );

        eraserIcon.getChildren().setAll( tip, band, sleeve );
        eraserIcon.setEffect( dropShadowsEnabled ? new DropShadow( 4, 0, 1.5, Color.rgb( 0, 0, 0, 0.35 ) ) : null );
        eraserIcon.setScaleX( 0.72 );
        eraserIcon.setScaleY( 0.72 );

        eraser.getChildren().setAll( eraserSquareOuter, eraserSquareInner, eraserIcon );
        eraser.setMouseTransparent( true );
        eraser.setVisible( false );
        updateEraserVisual();
    }

    private void updateEraserVisual() {
        double size = Math.max( 2.0, slider.getValue() * eraserFactor );
        double half = size / 2.0;

        eraserSquareOuter.setX( -half );
        eraserSquareOuter.setY( -half );
        eraserSquareOuter.setWidth( size );
        eraserSquareOuter.setHeight( size );

        double innerInset = 1.1;
        double innerSize = Math.max( 1.0, size - innerInset * 2.0 );
        double innerHalf = innerSize / 2.0;
        eraserSquareInner.setX( -innerHalf );
        eraserSquareInner.setY( -innerHalf );
        eraserSquareInner.setWidth( innerSize );
        eraserSquareInner.setHeight( innerSize );

        eraserIcon.setLayoutX( half + 2.0 );
        eraserIcon.setLayoutY( -half - 2.0 );
    }

    private void eraseSegment( double x0, double y0, double x1, double y1, double size ) {
        double half = size / 2.0;
        double dx = x1 - x0;
        double dy = y1 - y0;
        double dist = Math.hypot( dx, dy );
        if ( dist < 0.001 ) {
            gc.clearRect( x1 - half, y1 - half, size, size );
            return;
        }
        double step = Math.max( 1.0, size * 0.25 );
        int steps = Math.max( 1, (int) Math.ceil( dist / step ) );
        for ( int i = 0; i <= steps; i++ ) {
            double t = (double) i / steps;
            double x = x0 + dx * t;
            double y = y0 + dy * t;
            gc.clearRect( x - half, y - half, size, size );
        }
    }

    private void finalizeTargeting( double x, double y ) {
        if ( previewLine != null ) {
            notesLayer.getChildren().remove( previewLine );
        }
        if ( targetingHead != null && notes.contains( targetingHead ) ) {
            pushUndoState();
            Note.Neck neck = new Note.Neck( targetingHead, x, y );
            targetingHead.getNecks().add( neck );
            scheduleSave();
        }
        mode = Mode.IDLE;
        targetingHead = null;
        previewLine = null;
    }

    private void cancelMode() {
        if ( mode == Mode.AddingNoteNeck ) {
            if ( previewLine != null ) {
                notesLayer.getChildren().remove( previewLine );
            }
            previewLine = null;
            targetingHead = null;
        }
        else if ( mode == Mode.AddingNoteArea ) {
            if ( previewPath != null ) {
                notesLayer.getChildren().remove( previewPath );
            }
            previewPath = null;
            drawingNeck = null;
            drawingPoints = new ArrayList<>();
        }
        else if ( mode == Mode.AddingMeasure ) {
            if ( measureX != null && measureX.getStage() < 3 ) {
                measureX.delete();
            }
            measureX = null;
        }
        mode = Mode.IDLE;
    }

    private void updateAreaPreview( double mx, double my ) {
        if ( previewPath == null ) {
            return;
        }
        previewPath.getElements().clear();
        if ( drawingPoints == null ) {
            drawingPoints = new ArrayList<>();
        }
        if ( drawingPoints.isEmpty() ) {
            return;
        }
        previewPath.getElements().add( new MoveTo( drawingPoints.get( 0 )[ 0 ], drawingPoints.get( 0 )[ 1 ] ) );
        for ( int i = 1; i < drawingPoints.size(); i++ ) {
            previewPath.getElements().add( new LineTo( drawingPoints.get( i )[ 0 ], drawingPoints.get( i )[ 1 ] ) );
        }
        previewPath.getElements().add( new LineTo( mx, my ) );
    }

    private void finishDrawingArea() {
        if ( previewPath != null ) {
            notesLayer.getChildren().remove( previewPath );
        }
        if ( drawingNeck != null && drawingPoints != null && drawingPoints.size() >= 3 ) {
            List<double[]> validPts = Note.Body.sanitizePoints( drawingPoints );
            if ( validPts.size() >= 3 ) {
                pushUndoState();
                Note.Body body = new Note.Body( drawingNeck, validPts );
                drawingNeck.setBody( body );
                scheduleSave();
            }
        }
        mode = Mode.IDLE;
        drawingNeck = null;
        previewPath = null;
        drawingPoints = new ArrayList<>();
    }

    private void resetToCover() {
        if ( imageView.getImage() == null ) {
            return;
        }
        double vw = viewport.getWidth();
        double vh = viewport.getHeight();
        if ( vw <= 0 || vh <= 0 ) {
            return;
        }
        double imageW = getImageW();
        double imageH = getImageH();
        userZoomRatio = 1.0;
        zoomFactor = Math.max( vw / imageW, vh / imageH );
        scale.setX( zoomFactor );
        scale.setY( zoomFactor );
        offsetX = ( vw - imageW * zoomFactor ) / 2;
        offsetY = ( vh - imageH * zoomFactor ) / 2;
        translate.setX( offsetX );
        translate.setY( offsetY );
        lastViewportW = vw;
        lastViewportH = vh;
    }

    private void adjustViewportOnResize() {
        if ( imageView.getImage() == null ) {
            return;
        }
        double vw = viewport.getWidth();
        double vh = viewport.getHeight();
        if ( vw <= 1 || vh <= 1 ) {
            return;
        }
        if ( cropResizeMode ) {
            if ( lastViewportW > 1 && lastViewportH > 1 ) {
                offsetX += ( vw - lastViewportW ) * 0.5;
                offsetY += ( vh - lastViewportH ) * 0.5;
            }
            translate.setX( offsetX );
            translate.setY( offsetY );
            lastViewportW = vw;
            lastViewportH = vh;
            return;
        }
        double imageW = getImageW();
        double imageH = getImageH();
        double coverZoom = Math.max( vw / imageW, vh / imageH );
        double targetZoom = Math.max( coverZoom, Math.min( coverZoom * userZoomRatio, 20.0 ) );

        double centerImgX = lastViewportW > 1 && zoomFactor > 0
                            ? ( lastViewportW / 2.0 - offsetX ) / zoomFactor
                            : imageW / 2.0;
        double centerImgY = lastViewportH > 1 && zoomFactor > 0
                            ? ( lastViewportH / 2.0 - offsetY ) / zoomFactor
                            : imageH / 2.0;

        zoomFactor = targetZoom;
        scale.setX( zoomFactor );
        scale.setY( zoomFactor );
        offsetX = vw / 2.0 - centerImgX * zoomFactor;
        offsetY = vh / 2.0 - centerImgY * zoomFactor;
        clamp();

        lastViewportW = vw;
        lastViewportH = vh;
    }

    private void clamp() {
        double vw = viewport.getWidth();
        double vh = viewport.getHeight();
        if ( vw <= 0 || vh <= 0 ) {
            return;
        }
        double imageW = getImageW();
        double imageH = getImageH();
        double scaledW = imageW * zoomFactor;
        double scaledH = imageH * zoomFactor;
        if ( scaledW <= vw ) {
            offsetX = ( vw - scaledW ) / 2;
        }
        else {
            offsetX = Math.min( 0, Math.max( vw - scaledW, offsetX ) );
        }
        if ( scaledH <= vh ) {
            offsetY = ( vh - scaledH ) / 2;
        }
        else {
            offsetY = Math.min( 0, Math.max( vh - scaledH, offsetY ) );
        }
        translate.setX( offsetX );
        translate.setY( offsetY );
    }

    private void openImageOnCanvas( Point2D hostPoint ) {
        stopDrawThrough();
        Point2D anchor = hostPoint != null ? hostPoint : getLastContextHost();
        fxFileDialog.showOpen(
                anchor, null, this::loadImageFile,
                new FileChooser.ExtensionFilter( "Image Files", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp" )
        );
    }

    private void loadImageFile( File file ) {
        if ( file == null || !file.isFile() ) {
            return;
        }
        Image img = new Image( file.toURI().toString() );
        applyOpenedImage( img, file );
    }

    private void applyOpenedImage( Image img, File file ) {
        if ( img == null || img.isError() ) {
            return;
        }
        cancelCropResizeMode();
        stopDrawThrough();
        pushUndoState();
        resetAnnotationsForNewImage();
        currentFile = file;
        updateHeaderTooltip();
        showDrawingWindow( img );
        resetToCover();
        Platform.runLater( this::centerInScene );
        scheduleSave();
    }

    private static File firstSupportedImageFile( Dragboard db ) {
        if ( db == null || !db.hasFiles() ) {
            return null;
        }
        for ( File file : db.getFiles() ) {
            if ( file != null && file.isFile() && isSupportedImageFile( file ) ) {
                return file;
            }
        }
        return null;
    }

    private static boolean isSupportedImageFile( File file ) {
        String name = file.getName();
        int dot = name.lastIndexOf( '.' );
        if ( dot < 0 || dot == name.length() - 1 ) {
            return false;
        }
        String ext = name.substring( dot + 1 ).toLowerCase( Locale.ROOT );
        return IMAGE_EXTENSIONS.contains( ext );
    }

    private void installDragAndDrop() {
        addEventFilter( DragEvent.DRAG_OVER, e -> {
        Dragboard db = e.getDragboard();
        boolean accept = firstSupportedImageFile( db ) != null || db.hasImage();
        pseudoClassStateChanged( DRAG_OVER_PSEUDO_CLASS, accept );
        if ( accept ) {
            e.acceptTransferModes( TransferMode.COPY );
            e.consume();
        }
        } );

        addEventFilter( DragEvent.DRAG_EXITED, e -> pseudoClassStateChanged( DRAG_OVER_PSEUDO_CLASS, false ) );

        addEventFilter( DragEvent.DRAG_DROPPED, e -> {
        Dragboard db = e.getDragboard();
        boolean completed = false;
        File imageFile = firstSupportedImageFile( db );
        if ( imageFile != null ) {
            loadImageFile( imageFile );
            completed = true;
        }
        else if ( db.hasImage() ) {
            applyOpenedImage( db.getImage(), null );
            completed = true;
        }
        pseudoClassStateChanged( DRAG_OVER_PSEUDO_CLASS, false );
        e.setDropCompleted( completed );
        if ( completed ) {
            e.consume();
        }
        } );
    }

    private void saveCanvasSnapshot( Point2D hostPoint ) {
        WritableImage snapshot = snapshotViewport();
        Point2D anchor = hostPoint != null ? hostPoint : getLastContextHost();
        fxFileDialog.showSave(
                anchor, null, "Image", file -> {
                BufferedImage buffered = SwingFXUtils.fromFXImage( snapshot, null );
                currentFile = file;
                updateHeaderTooltip();
                saveExecutor.submit( () -> {
                try {
                    writeImageAtomic( buffered, file.toPath() );
                }
                catch ( IOException exception ) {
                    exception.printStackTrace();
                }
                } );
                }, new FileChooser.ExtensionFilter( "PNG Files", "*.png" )
        );
    }

    public void add_handlers() {
        titleLabel.getStyleClass().add( "kb-entry-title" );
        titleLabel.setMinWidth( 0 );
        spacerLeft.setMaxWidth( Double.MAX_VALUE );
        spacerRight.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( spacerLeft, Priority.ALWAYS );
        HBox.setHgrow( spacerRight, Priority.ALWAYS );
        spacerLeft.setMouseTransparent( true );
        spacerRight.setMouseTransparent( true );
        Tooltip.install( titleLabel, headerTooltip );
        updateHeaderTooltip();
        header.setOnMouseClicked( e -> {
        if ( e.getButton() != MouseButton.PRIMARY || e.getClickCount() != 2 || drawThroughButton.isOn() ) {
            return;
        }
        Node target = e.getTarget() instanceof Node n ? n : null;
        if ( target != null && List.of(
                scBtn, drawThroughButton, cropResizeBtn, fillPicker, undoBtn, redoBtn, maxMinBtn, exitBtn,
                drawThroughOpacitySlider, drawThroughOpacityLabel
        ).stream().anyMatch( control -> isDescendantOf( target, control ) ) ) {
            return;
        }
        toggleMaximize();
        e.consume();
        } );
        exitBtn.getStyleClass().add( "kb-exit-key" );
        exitBtn.setOnClick( e -> {
        if ( ssvBtn != null ) {
            ssvBtn.setOnExternaly( false );
        }
        } );

        addEventHandler( MouseEvent.MOUSE_PRESSED, e -> {
        if ( drawThroughButton.isOn()
             && e.getButton() == MouseButton.PRIMARY
             && ( e.getTarget() == this || e.getTarget() == header ) ) {
            pinNoticeHeld = true;
            showPinNotice();
            e.consume();
        }
        } );
        addEventHandler( MouseEvent.MOUSE_DRAGGED, e -> {
        if ( pinNoticeHeld
             || ( drawThroughButton.isOn()
                  && e.getButton() == MouseButton.PRIMARY
                  && ( e.getTarget() == this || e.getTarget() == header ) ) ) {
            pinNoticeHeld = true;
            if ( !pinNoticeLabel.isVisible() ) {
                showPinNotice();
            }
            e.consume();
        }
        } );
        addEventHandler( MouseEvent.MOUSE_RELEASED, e -> {
        if ( pinNoticeHeld && e.getButton() == MouseButton.PRIMARY ) {
            pinNoticeHeld = false;
            schedulePinNoticeFadeOut();
            e.consume();
        }
        } );

        clip.widthProperty().bind( viewport.widthProperty() );
        clip.heightProperty().bind( viewport.heightProperty() );
        viewport.setClip( clip );
        group.getTransforms().addAll( translate, scale );
        imageView.setPreserveRatio( true );
        imageView.setSmooth( true );
        imageView.setCache( false );

        viewport.setOnScroll( e -> {
        if ( imageView.getImage() == null ) {
            return;
        }
        double scrollDelta = e.getDeltaY() != 0 ? e.getDeltaY() : e.getDeltaX();
        if ( !cropResizeMode && e.isShiftDown() && !e.isControlDown() && scrollDelta != 0 ) {
            adjustPenSize( scrollDelta > 0 ? 0.5 : -0.5 );
            e.consume();
            return;
        }
        double imageW = getImageW();
        double imageH = getImageH();
        if ( imageW <= 0 || imageH <= 0 || zoomFactor <= 0 ) {
            return;
        }
        double vw = viewport.getWidth();
        double vh = viewport.getHeight();
        double coverZoom = Math.max( vw / imageW, vh / imageH );
        double minZoom = cropResizeMode ? 0.1 : coverZoom;
        double delta = e.getDeltaY() > 0 ? 1.1 : 0.9;
        double newZoom = Math.max( minZoom, Math.min( zoomFactor * delta, 20 ) );
        Point2D mouse = viewport.sceneToLocal( e.getSceneX(), e.getSceneY() );
        if ( mouse == null ) {
            return;
        }
        double localX = ( mouse.getX() - offsetX ) / zoomFactor;
        double localY = ( mouse.getY() - offsetY ) / zoomFactor;
        zoomFactor = newZoom;
        userZoomRatio = !cropResizeMode && coverZoom > 0 ? Math.max( 1.0, zoomFactor / coverZoom ) : 1.0;
        lastViewportW = vw;
        lastViewportH = vh;
        scale.setX( zoomFactor );
        scale.setY( zoomFactor );
        offsetX = mouse.getX() - localX * zoomFactor;
        offsetY = mouse.getY() - localY * zoomFactor;
        if ( cropResizeMode ) {
            translate.setX( offsetX );
            translate.setY( offsetY );
        }
        else {
            clamp();
            updatePenVisual();
        }
        e.consume();
        } );
        viewport.widthProperty().addListener( ( obs, o, n ) -> adjustViewportOnResize() );
        viewport.heightProperty().addListener( ( obs, o, n ) -> adjustViewportOnResize() );
        viewport.setOnMousePressed( e -> {
        if ( !cropResizeMode ) {
            return;
        }
        if ( e.getButton() == MouseButton.PRIMARY || e.getButton() == MouseButton.MIDDLE ) {
            activeToolButton = e.getButton();
            cropPanX = e.getSceneX();
            cropPanY = e.getSceneY();
            viewport.setCursor( Cursor.CLOSED_HAND );
            canvas.setCursor( Cursor.CLOSED_HAND );
        }
        e.consume();
        } );
        viewport.setOnMouseDragged( e -> {
        if ( !cropResizeMode ) {
            return;
        }
        if ( activeToolButton == MouseButton.PRIMARY && e.isPrimaryButtonDown()
             || activeToolButton == MouseButton.MIDDLE && e.isMiddleButtonDown() ) {
            double dx = e.getSceneX() - cropPanX;
            double dy = e.getSceneY() - cropPanY;
            cropPanX = e.getSceneX();
            cropPanY = e.getSceneY();
            offsetX += dx;
            offsetY += dy;
            translate.setX( offsetX );
            translate.setY( offsetY );
        }
        e.consume();
        } );
        viewport.setOnMouseReleased( e -> {
        if ( !cropResizeMode ) {
            return;
        }
        activeToolButton = null;
        viewport.setCursor( Cursor.OPEN_HAND );
        canvas.setCursor( Cursor.OPEN_HAND );
        e.consume();
        } );
        viewport.addEventHandler( MouseEvent.MOUSE_DRAGGED, Event::consume );

        javafx.event.EventHandler<KeyEvent> sceneShortcutFilter = e -> {
        if ( !isVisible() || getScene() == null || textArea.isFocused() ) {
            return;
        }
        Node focusOwner = getScene().getFocusOwner();
        boolean insideSsvFocus = isDescendantOf( focusOwner, this );
        boolean hoveredWithoutTextFocus = isHover()
                                          && !( focusOwner instanceof TextInputControl )
                                          && !isInsideRichTextArea( focusOwner );
        if ( !insideSsvFocus && !hoveredWithoutTextFocus ) {
            return;
        }
        if ( handleShortcutKey( e ) ) {
            e.consume();
        }
        };
        sceneProperty().addListener( ( obs, oldS, newS ) -> {
        if ( oldS != null ) {
            oldS.removeEventFilter( KeyEvent.KEY_PRESSED, sceneShortcutFilter );
        }
        if ( newS != null ) {
            newS.addEventFilter( KeyEvent.KEY_PRESSED, sceneShortcutFilter );
        }
        } );
        if ( getScene() != null ) {
            getScene().addEventFilter( KeyEvent.KEY_PRESSED, sceneShortcutFilter );
        }

        fillPicker.setOnAction( e -> {
        if ( !isRestoring ) {
            showFillConfirmation( stage );
        }
        } );

        canvas.setOnMousePressed( e -> {
        rootCM.hide();
        if ( cropResizeMode ) {
            if ( e.getButton() == MouseButton.PRIMARY || e.getButton() == MouseButton.MIDDLE ) {
                activeToolButton = e.getButton();
                cropPanX = e.getSceneX();
                cropPanY = e.getSceneY();
                viewport.setCursor( Cursor.CLOSED_HAND );
                canvas.setCursor( Cursor.CLOSED_HAND );
            }
            e.consume();
            return;
        }
        dragged = false;
        eraseStarted = false;
        strokeDirty = false;
        strokeMoved = false;
        strokeStraightLine = false;
        pendingStrokeState = null;
        activeToolButton = null;
        liveStrokePath.setVisible( false );
        liveStrokePath.getElements().clear();
        liveStrokeTail = null;
        shiftLinePreview.setVisible( false );
        strokePoints.clear();

        if ( e.getButton() == MouseButton.MIDDLE ) {
            flushPendingDot();
            activeToolButton = MouseButton.MIDDLE;
            mouseX = e.getSceneX();
            mouseY = e.getSceneY();
        }
        else if ( mode == Mode.IDLE && ( e.getButton() == MouseButton.PRIMARY || e.getButton() == MouseButton.SECONDARY ) ) {
            if ( e.getButton() == MouseButton.PRIMARY && e.getClickCount() >= 2 ) {
                cancelPendingDot();
            }
            else {
                flushPendingDot();
            }
            activeToolButton = e.getButton();
            pendingStrokeState = captureState();
            moveTools( e );
            Point2D p = toCanvas( e );
            if ( e.getButton() == MouseButton.PRIMARY ) {
                if ( p != null ) {
                    strokeStartX = p.getX();
                    strokeStartY = p.getY();
                    lastX = p.getX();
                    lastY = p.getY();
                    strokePoints.add( new double[]{p.getX(), p.getY()} );
                }
                strokeStraightLine = e.isShiftDown();
                Color liveInk = effectiveInkColor();
                double liveWidth = effectiveStrokeWidth();
                liveStrokePath.setStroke( liveInk );
                liveStrokePath.setStrokeWidth( liveWidth );
                shiftLinePreview.setStroke( liveInk );
                shiftLinePreview.setStrokeWidth( liveWidth );
            }
            else if ( e.getButton() == MouseButton.SECONDARY && p != null ) {
                eraseStartX = p.getX();
                eraseStartY = p.getY();
                lastEraseX = p.getX();
                lastEraseY = p.getY();
            }
        }
        e.consume();
        } );

        canvas.setOnMouseDragged( e -> {
        if ( cropResizeMode ) {
            if ( activeToolButton == MouseButton.PRIMARY && e.isPrimaryButtonDown()
                 || activeToolButton == MouseButton.MIDDLE && e.isMiddleButtonDown() ) {
                double dx = e.getSceneX() - cropPanX;
                double dy = e.getSceneY() - cropPanY;
                cropPanX = e.getSceneX();
                cropPanY = e.getSceneY();
                offsetX += dx;
                offsetY += dy;
                translate.setX( offsetX );
                translate.setY( offsetY );
            }
            e.consume();
            return;
        }
        if ( mode == Mode.IDLE ) {
            moveTools( e );
            Point2D p = toCanvas( e );
            if ( activeToolButton == MouseButton.PRIMARY && e.isPrimaryButtonDown() ) {
                if ( p == null ) {
                    e.consume();
                    return;
                }
                if ( !strokeMoved && Math.hypot( p.getX() - strokeStartX, p.getY() - strokeStartY ) < 0.75 ) {
                    e.consume();
                    return;
                }
                cancelPendingDot();
                strokeMoved = true;
                strokeDirty = true;
                canvas.setCursor( Cursor.NONE );
                toolsLayer.setVisible( true );
                eraser.setVisible( false );
                pen.setVisible( true );

                if ( e.isShiftDown() ) {
                    strokeStraightLine = true;
                    liveStrokePath.setVisible( false );
                    Point2D snapped = snapStraightEnd( strokeStartX, strokeStartY, p.getX(), p.getY() );
                    shiftLinePreview.setStartX( strokeStartX );
                    shiftLinePreview.setStartY( strokeStartY );
                    shiftLinePreview.setEndX( snapped.getX() );
                    shiftLinePreview.setEndY( snapped.getY() );
                    shiftLinePreview.setVisible( true );
                }
                else {
                    strokeStraightLine = false;
                    shiftLinePreview.setVisible( false );
                    double minStep = Math.max( 0.5, 0.75 / Math.max( 0.5, zoomFactor ) );
                    if ( Math.hypot( p.getX() - lastX, p.getY() - lastY ) >= minStep ) {
                        double mx = ( lastX + p.getX() ) * 0.5;
                        double my = ( lastY + p.getY() ) * 0.5;
                        if ( liveStrokePath.getElements().isEmpty() ) {
                            liveStrokePath.getElements().add( new MoveTo( strokeStartX, strokeStartY ) );
                            liveStrokeTail = new LineTo( p.getX(), p.getY() );
                            liveStrokePath.getElements().add( liveStrokeTail );
                        }
                        else {
                            int tailIdx = liveStrokePath.getElements().size() - 1;
                            liveStrokePath.getElements().set( tailIdx, new QuadCurveTo( lastX, lastY, mx, my ) );
                            liveStrokeTail = new LineTo( p.getX(), p.getY() );
                            liveStrokePath.getElements().add( liveStrokeTail );
                        }
                        strokePoints.add( new double[]{p.getX(), p.getY()} );
                        lastX = p.getX();
                        lastY = p.getY();
                        liveStrokePath.setVisible( true );
                    }
                }
            }
            else if ( activeToolButton == MouseButton.SECONDARY && e.isSecondaryButtonDown() ) {
                if ( p == null ) {
                    e.consume();
                    return;
                }
                double dist = Math.hypot( p.getX() - eraseStartX, p.getY() - eraseStartY );
                if ( !eraseStarted && dist < ERASE_DRAG_THRESHOLD ) {
                    e.consume();
                    return;
                }
                dragged = true;
                eraseStarted = true;
                strokeDirty = true;
                canvas.setCursor( Cursor.NONE );
                toolsLayer.setVisible( true );
                updateEraserVisual();
                eraser.setVisible( true );
                pen.setVisible( false );
                double eraserSize = slider.getValue() * eraserFactor;
                eraseSegment( lastEraseX, lastEraseY, p.getX(), p.getY(), eraserSize );
                lastEraseX = p.getX();
                lastEraseY = p.getY();
            }
            else if ( activeToolButton == MouseButton.MIDDLE && e.isMiddleButtonDown() ) {
                double dx = e.getSceneX() - mouseX;
                double dy = e.getSceneY() - mouseY;
                mouseX = e.getSceneX();
                mouseY = e.getSceneY();
                offsetX += dx;
                offsetY += dy;
                translate.setX( offsetX );
                translate.setY( offsetY );
                clamp();
            }
            e.consume();
        }
        } );

        canvas.setOnMouseReleased( e -> {
        if ( cropResizeMode ) {
            activeToolButton = null;
            viewport.setCursor( Cursor.OPEN_HAND );
            canvas.setCursor( Cursor.OPEN_HAND );
            e.consume();
            return;
        }
        if ( activeToolButton != null && e.getButton() != activeToolButton ) {
            e.consume();
            return;
        }
        MouseButton releasedTool = activeToolButton;
        canvas.setCursor( Cursor.DEFAULT );
        moveTools( e );
        if ( releasedTool == MouseButton.PRIMARY && mode == Mode.IDLE ) {
            if ( strokeMoved ) {
                if ( strokeStraightLine ) {
                    commitStraightLine(
                            shiftLinePreview.getStartX(), shiftLinePreview.getStartY(),
                            shiftLinePreview.getEndX(), shiftLinePreview.getEndY()
                    );
                }
                else {
                    commitSmoothStroke( strokePoints );
                }
            }
            else if ( e.getClickCount() == 1 && !isNoteSelected() ) {
                // Defer single-click dot slightly so a double-click (Add Note) cancels it cleanly
                hasPendingDot = true;
                pendingDotX = strokeStartX;
                pendingDotY = strokeStartY;
                pendingDotUndoState = pendingStrokeState;
                pendingStrokeState = null;
                pendingDotTimer.playFromStart();
            }
        }
        liveStrokePath.setVisible( false );
        liveStrokePath.getElements().clear();
        liveStrokeTail = null;
        shiftLinePreview.setVisible( false );
        strokePoints.clear();
        strokeMoved = false;
        strokeStraightLine = false;

        if ( strokeDirty && pendingStrokeState != null ) {
            pushState( pendingStrokeState );
            scheduleSave();
        }
        strokeDirty = false;
        pendingStrokeState = null;
        activeToolButton = null;
        eraseStarted = false;

        if ( e.getButton().equals( MouseButton.SECONDARY ) ) {
            if ( mode == Mode.IDLE && !dragged ) {
                lastContextSceneX = e.getSceneX();
                lastContextSceneY = e.getSceneY();
                rootCM.show( canvas, e.getScreenX(), e.getScreenY() );
            }
            else if ( mode == Mode.AddingNoteArea ) {
                finishDrawingArea();
            }
            else if ( mode == Mode.AddingNoteNeck || mode == Mode.AddingMeasure ) {
                cancelMode();
            }
            dragged = false;
        }
        eraser.setVisible( false );
        if ( !penSizeBadge.isVisible() ) {
            pen.setVisible( false );
        }
        e.consume();
        } );

        canvas.setOnMouseClicked( e -> {
        if ( cropResizeMode ) {
            e.consume();
            return;
        }
        Point2D p = toCanvas( e );
        if ( e.getTarget() != canvas || p == null ) {
            return;
        }
        noteProperty.setValue( null );
        if ( e.getButton().equals( MouseButton.PRIMARY ) ) {
            if ( mode == Mode.IDLE ) {
                if ( e.getClickCount() == 2 ) {
                    cancelPendingDot();
                    pushUndoState();
                    new Note( this, "New Note", p.getX(), p.getY() );
                    scheduleSave();
                }
            }
            else if ( mode == Mode.AddingMeasure ) {
                if ( measureX == null ) {
                    measureX = new MeasureX( this, p );
                    measures.add( measureX );
                }
                else if ( measureX.addPoint( p ) ) {
                    measureX = null;
                }
            }
            else if ( mode == Mode.AddingNoteNeck ) {
                finalizeTargeting( p.getX(), p.getY() );
            }
            else if ( mode == Mode.AddingNoteArea ) {
                if ( drawingNeck == null ) {
                    cancelMode();
                }
                else {
                    if ( drawingPoints == null ) {
                        drawingPoints = new ArrayList<>();
                    }
                    drawingPoints.add( new double[]{p.getX(), p.getY()} );
                    updateAreaPreview( p.getX(), p.getY() );
                }
            }
        }
        } );

        canvas.setOnMouseMoved( e -> {
        if ( cropResizeMode ) {
            return;
        }
        Point2D point2D = toCanvas( e );
        if ( point2D != null ) {
            lastHoverCanvasX = point2D.getX();
            lastHoverCanvasY = point2D.getY();
        }
        if ( mode == Mode.AddingNoteNeck && previewLine != null && targetingHead != null && point2D != null ) {
            Bounds b = targetingHead.head.getBoundsInParent();
            previewLine.setStartX( b.getMinX() + b.getWidth() / 2 );
            previewLine.setStartY( b.getMinY() + b.getHeight() / 2 );
            previewLine.setEndX( point2D.getX() );
            previewLine.setEndY( point2D.getY() );
        }
        else if ( mode == Mode.AddingNoteArea && point2D != null ) {
            updateAreaPreview( point2D.getX(), point2D.getY() );
        }
        else if ( mode == Mode.AddingMeasure && measureX != null && point2D != null ) {
            measureX.updateEnd( point2D );
        }
        else {
            moveTools( e );
        }
        } );

        canvas.setOnMouseExited( event -> {
        if ( activeToolButton == null ) {
            toolsLayer.setVisible( false );
        }
        } );
        canvas.setOnMouseEntered( event -> toolsLayer.setVisible( !cropResizeMode && mode == Mode.IDLE ) );

        gc.setLineCap( StrokeLineCap.BUTT );
        gc.setTextBaseline( VPos.TOP );
        gc.setTextAlign( TextAlignment.LEFT );
    }

    private static boolean isDescendantOf( Node node, Node ancestor ) {
        for ( Node n = node; n != null; n = n.getParent() ) {
            if ( n == ancestor ) {
                return true;
            }
        }
        return false;
    }

    private static boolean isInsideRichTextArea( Node node ) {
        for ( Node n = node; n != null; n = n.getParent() ) {
            if ( n.getStyleClass().contains( "kb-notepad-ta" ) || n.getStyleClass().contains( "styled-text-area" ) ) {
                return true;
            }
        }
        return false;
    }

    private boolean handleShortcutKey( KeyEvent e ) {
        KeyCode code = e.getCode();
        if ( code == KeyCode.ESCAPE ) {
            if ( cropResizeMode ) {
                cancelCropResizeMode();
                return true;
            }
            if ( mode != Mode.IDLE ) {
                cancelMode();
                return true;
            }
            if ( isNoteSelected() ) {
                noteProperty.getValue().setEdit( false );
                noteProperty.set( null );
                return true;
            }
            return false;
        }
        if ( e.isControlDown() && !e.isAltDown() && code == KeyCode.D ) {
            drawThroughButton.setOnExternaly( !drawThroughButton.isOn() );
            return true;
        }
        if ( drawThroughButton.isOn() ) {
            return false;
        }
        if ( e.isControlDown() && !e.isAltDown() ) {
            if ( code == KeyCode.Z ) {
                if ( e.isShiftDown() ) {
                    redo();
                }
                else {
                    undo();
                }
                return true;
            }
            if ( code == KeyCode.Y ) {
                redo();
                return true;
            }
            if ( code == KeyCode.C && !isNoteSelected() ) {
                copyViewport();
                return true;
            }
            if ( code == KeyCode.V ) {
                pasteImage();
                return true;
            }
            if ( code == KeyCode.S ) {
                saveCanvasSnapshot( getLastContextHost() );
                return true;
            }
            if ( code == KeyCode.O ) {
                openImageOnCanvas( getLastContextHost() );
                return true;
            }
            if ( code == KeyCode.N ) {
                addNoteFromContextOrCenter( false );
                return true;
            }
            if ( code == KeyCode.M ) {
                startMeasureMode();
                return true;
            }
            if ( code == KeyCode.R ) {
                cropResizeBtn.setOnExternaly( !cropResizeBtn.isOn() );
                return true;
            }
        }
        else if ( !e.isControlDown() && !e.isAltDown() && !e.isShiftDown() && !e.isShortcutDown() ) {
            if ( code == KeyCode.N ) {
                addNoteFromContextOrCenter( false );
                return true;
            }
            if ( code == KeyCode.M ) {
                startMeasureMode();
                return true;
            }
            if ( code == KeyCode.R ) {
                cropResizeBtn.setOnExternaly( !cropResizeBtn.isOn() );
                return true;
            }
            if ( code == KeyCode.OPEN_BRACKET ) {
                adjustPenSize( -0.5 );
                return true;
            }
            if ( code == KeyCode.CLOSE_BRACKET ) {
                adjustPenSize( 0.5 );
                return true;
            }
            if ( code == KeyCode.H ) {
                setHighlighterMode( !highlighterMode, true );
                return true;
            }
            if ( code == KeyCode.X ) {
                swapPenColors();
                return true;
            }
            if ( code == KeyCode.DELETE ) {
                if ( isNoteSelected() ) {
                    pushUndoState();
                    noteProperty.getValue().deleteEntirely();
                    scheduleSave();
                }
                else {
                    clearWorkspace();
                }
                return true;
            }
        }
        return false;
    }

    private Point2D toCanvas( MouseEvent e ) {
        return canvas.sceneToLocal( e.getSceneX(), e.getSceneY() );
    }

    private void pasteImage() {
        if ( Clipboard.getSystemClipboard().hasImage() ) {
            cancelCropResizeMode();
            stopDrawThrough();
            pushUndoState();
            showDrawingWindow( Clipboard.getSystemClipboard().getImage() );
            scheduleSave();
        }
    }

    private void copyViewport() {
        ClipboardContent content = new ClipboardContent();
        content.putImage( snapshotViewport() );
        Clipboard.getSystemClipboard().setContent( content );
    }

    private void moveTools( MouseEvent event ) {
        Point2D point2D = toolsLayer.screenToLocal( event.getScreenX(), event.getScreenY() );
        if ( point2D == null ) {
            return;
        }
        updatePenVisual();
        eraser.setLayoutX( point2D.getX() );
        eraser.setLayoutY( point2D.getY() );
        pen.setLayoutX( point2D.getX() );
        pen.setLayoutY( point2D.getY() );
    }

    public void captureAndShow() {
        cancelCropResizeMode();
        stopDrawThrough();
        if ( selection == null || robot == null ) {
            return;
        }
        PauseTransition delay = new PauseTransition( Duration.millis( 100 ) );
        delay.setOnFinished( e -> {
        pushUndoState();
        resetAnnotationsForNewImage();
        BufferedImage capture = robot.createScreenCapture( selection );
        showDrawingWindow( SwingFXUtils.toFXImage( capture, null ) );
        Platform.runLater( () -> Utils.clampToScene( this ) );
        scheduleSave();
        } );
        delay.play();
    }

    private void showDrawingWindow( Image img ) {
        double w = img.getWidth();
        double h = img.getHeight();
        if ( w > maxW || h > maxH ) {
            double s = Math.min( maxW / w, maxH / h );
            w *= s;
            h *= s;
        }
        imageView.setFitWidth( w );
        imageView.setFitHeight( h );
        canvas.setWidth( w );
        canvas.setHeight( h );
        gc.clearRect( 0, 0, w, h );
        imageView.setImage( img );
        Insets in = getInsets();
        double targetW = Math.max( getMinWidth(), w + in.getLeft() + in.getRight() );
        double targetH = Math.max( getMinHeight(), h + header.prefHeight( -1 ) + getSpacing() + in.getTop() + in.getBottom() );
        setPrefSize( targetW, targetH );
        viewport.setPrefSize( w, h );
        updateTranslucentPseudoClass();
        resetToCover();
    }

    private void updateTranslucentPseudoClass() {
        Color fill = lastFillColor != null ? lastFillColor : DEFAULT_FILL_COLOR;
        pseudoClassStateChanged( TRANSLUCENT_BG_PSEUDO_CLASS, fill.getOpacity() < 0.999 );
    }

    public void showFillConfirmation( Stage ownerStage ) {
        showFillConfirmation( ownerStage, fillPicker.getValue() );
    }

    public void showFillConfirmation( Stage ownerStage, Color chosenColor ) {
        Color target = chosenColor != null ? chosenColor : DEFAULT_FILL_COLOR;
        Alert alert = Utils.styleAlert( new Alert( Alert.AlertType.CONFIRMATION ), ownerStage );
        alert.setTitle( "Confirm Fill" );
        alert.setHeaderText( "Are you sure you want to fill the canvas?" );
        alert.setContentText( "All drawings will be lost." );
        ButtonType yes = new ButtonType( "Yes", ButtonBar.ButtonData.YES );
        ButtonType cancel = ButtonType.CANCEL;
        alert.getButtonTypes().setAll( yes, cancel );
        java.util.Optional<ButtonType> result = alert.showAndWait();
        if ( result.isPresent() && result.get() == yes ) {
            cancelCropResizeMode();
            pushUndoState();
            lastFillColor = target;
            updateTranslucentPseudoClass();
            isRestoring = true;
            fillPicker.setValue( target );
            isRestoring = false;
            Platform.runLater( () -> {
            showDrawingWindow( createFilledImage( viewport.getWidth(), viewport.getHeight(), target ) );
            scheduleSave();
            } );
        }
        else {
            isRestoring = true;
            fillPicker.setValue( lastFillColor );
            isRestoring = false;
        }
    }

    private void addListeners() {
        noteProperty.addListener( ( observable, oldValue, newValue ) -> {
        if ( oldValue != null ) {
            oldValue.setEdit( false );
            oldValue.setSelected( false );
            oldValue.necks.forEach( neck -> {
            if ( neck.body != null ) {
                neck.body.setSelected( false );
            }
            } );
        }
        if ( newValue != null ) {
            textArea.setText( newValue.label.getText() );
            Color c = newValue.colorProperty.getValue();
            if ( c != null ) {
                applyTextAreaColor( c );
            }
            newValue.necks.forEach( neck -> {
            neck.line.toFront();
            neck.arrowHead.toFront();
            if ( neck.body != null ) {
                neck.body.setSelected( true );
                neck.body.path.toFront();
                neck.body.handles.forEach( Node::toFront );
            }
            } );
            newValue.setSelected( true );
            newValue.head.toFront();
        }
        } );

        textArea.textProperty().addListener( ( observable, oldValue, newValue ) -> {
        if ( isNoteSelected() ) {
            noteProperty.getValue().label.setText( newValue != null ? newValue : "" );
        }
        } );

        drawThroughOpacitySlider.valueProperty().addListener( ( observable, oldValue, newValue ) -> {
        double opacity = newValue.doubleValue();
        overlayImageView.setOpacity( opacity );
        drawThroughOpacityLabel.setText( Math.round( opacity * 100 ) + "%" );
        } );
        drawThroughOpacitySlider.setOnScroll( e -> {
        double step = e.getDeltaY() > 0 ? 0.05 : -0.05;
        double next = Math.max( 0.0, Math.min( 1.0, drawThroughOpacitySlider.getValue() + step ) );
        drawThroughOpacitySlider.setValue( next );
        e.consume();
        } );

        visibleProperty().addListener( ( observable, oldValue, newValue ) -> {
        if ( !newValue ) {
            hidePinNotice();
            hideOverlay();
            cancelCropResizeMode();
        }
        else if ( drawThroughButton.isOn() ) {
            showOverlay();
        }
        } );
    }

    private void init() {
        drawThroughButton.setOnExternaly( false );
        initTextArea();
        initPinNotice();
        header.getStyleClass().add( "kb-ssv-header" );
        header.setMaxWidth( Double.MAX_VALUE );
        header.setAlignment( Pos.CENTER_LEFT );

        drawThroughOpacitySlider.setMinWidth( 80 );
        drawThroughOpacitySlider.setPrefWidth( 110 );
        drawThroughOpacitySlider.setMaxWidth( 150 );
        HBox.setHgrow( drawThroughOpacitySlider, Priority.NEVER );
        drawThroughOpacitySlider.setTooltip( new Tooltip( "Draw-Through Opacity" ) );

        drawThroughOpacityLabel.getStyleClass().add( "kb-ssv-opacity-label" );
        drawThroughOpacityLabel.setMinWidth( 36 );
        drawThroughOpacityLabel.setPrefWidth( 36 );
        drawThroughOpacityLabel.setAlignment( Pos.CENTER_RIGHT );
        drawThroughOpacityLabel.setText( Math.round( drawThroughOpacitySlider.getValue() * 100 ) + "%" );

        overlayStage = new Stage();
        if ( stage != null ) {
            overlayStage.initOwner( stage );
        }
        overlayStage.setTitle( overlayStageTitle );
        overlayStage.initStyle( StageStyle.TRANSPARENT );
        overlayStage.setAlwaysOnTop( true );
        Scene drawThroughScene = new Scene( overlayRoot );
        drawThroughScene.setFill( Color.TRANSPARENT );
        URL cssUrl = SSV.class.getResource( STYLESHEET_PATH );
        if ( cssUrl != null ) {
            drawThroughScene.getStylesheets().add( cssUrl.toExternalForm() );
        }
        overlayStage.setScene( drawThroughScene );

        overlayRoot.getStyleClass().add( "kb-ssv-overlay-root" );
        overlayRoot.setBackground( Background.EMPTY );
        overlayRoot.setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        overlayRoot.setAlignment( Pos.TOP_LEFT );

        overlayImageView.setOpacity( drawThroughOpacitySlider.getValue() );

        titleLabel.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( titleLabel, Priority.ALWAYS );
        titleLabel.setTextAlignment( TextAlignment.CENTER );

        viewport.getStyleClass().add( "kb-ssv-viewport" );
        viewport.setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        VBox.setVgrow( viewport, Priority.ALWAYS );

        resizeGrip.setContent( "M 9 1 L 1 9 M 9 5 L 5 9" );
        resizeGrip.getStyleClass().add( "kb-ssv-resize-grip" );
        resizeGrip.setManaged( false );
        resizeGrip.setMouseTransparent( true );

        getStyleClass().add( "kb-ssv" );
        setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        setMinSize( 280, 70 );
        setVisible( false );
        setFocusTraversable( true );
        canvas.setFocusTraversable( true );
        addEventFilter( MouseEvent.MOUSE_PRESSED, e -> {
        win32Bridge.toForeground();
        Node target = e.getTarget() instanceof Node n ? n : null;
        if ( target == null || isDescendantOf( target, textArea ) ) {
            return;
        }
        Note activeNote = noteProperty.get();
        if ( activeNote != null
             && !isDescendantOf( target, fillPicker )
             && !isDescendantOf( target, activeNote.head ) ) {
            activeNote.setEdit( false );
            if ( target == canvas ) {
                noteProperty.set( null );
            }
        }
        if ( !isDescendantOf( target, fillPicker )
             && !isDescendantOf( target, drawThroughOpacitySlider ) ) {
            Node focusTarget = viewport.isVisible() ? canvas : this;
            focusTarget.requestFocus();
            Platform.runLater( () -> {
            if ( !win32Bridge.isKbForeground() ) {
                win32Bridge.toForeground();
            }
            if ( getScene() != null && !isDescendantOf( getScene().getFocusOwner(), this ) ) {
                focusTarget.requestFocus();
            }
            } );
        }
        } );
        getChildren().addAll( header, viewport, resizeGrip );
        globalPane.getChildren().add( this );
        draggable = ResizableDraggable.makeDraggableAndResizable( this, globalPane, false, header, titleLabel, spacerLeft, spacerRight );

        fillPicker.getStyleClass().add( "kb-ssv-color-picker" );
        fillPicker.setMinSize( 24, 24 );
        fillPicker.setPrefSize( 24, 24 );
        fillPicker.setMaxSize( 24, 24 );
        fillPicker.setTooltip( new Tooltip( "Canvas Fill Color" ) );

        slider.setMinWidth( 80 );
        slider.setPrefWidth( 95 );
        slider.setMaxWidth( 120 );
        HBox.setHgrow( slider, Priority.NEVER );
        slider.valueProperty().addListener( ( observable, oldValue, newValue ) -> {
        updatePenSizeLabels();
        updatePenVisual();
        updateEraserVisual();
        } );
        javafx.event.EventHandler<javafx.scene.input.ScrollEvent> penSliderScroll = e -> {
        double delta = e.getDeltaY() != 0 ? e.getDeltaY() : e.getDeltaX();
        if ( delta == 0 ) {
            return;
        }
        adjustPenSize( delta > 0 ? 0.5 : -0.5 );
        e.consume();
        };
        slider.setOnScroll( penSliderScroll );
        sizeRow.setOnScroll( penSliderScroll );

        penOpacitySlider.setMinWidth( 80 );
        penOpacitySlider.setPrefWidth( 95 );
        penOpacitySlider.setMaxWidth( 120 );
        HBox.setHgrow( penOpacitySlider, Priority.NEVER );
        penOpacitySlider.valueProperty().addListener( ( obs, o, n ) -> {
        penOpacity = Math.max( 0.1, Math.min( 1.0, n.doubleValue() ) );
        updatePenSizeLabels();
        updateSwapDots();
        updatePenVisual();
        } );
        javafx.event.EventHandler<javafx.scene.input.ScrollEvent> opacityScroll = e -> {
        double delta = e.getDeltaY() != 0 ? e.getDeltaY() : e.getDeltaX();
        if ( delta == 0 ) {
            return;
        }
        double next = Math.round( ( penOpacitySlider.getValue() + ( delta > 0 ? 0.05 : -0.05 ) ) * 100.0 ) / 100.0;
        penOpacitySlider.setValue( Math.max( 0.1, Math.min( 1.0, next ) ) );
        e.consume();
        };
        penOpacitySlider.setOnScroll( opacityScroll );
        penOpacityRow.setOnScroll( opacityScroll );

        initPen();
        initEraser();
        installDragAndDrop();
    }

    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        if ( resizeGrip.isVisible() ) {
            double gw = resizeGrip.prefWidth( -1 );
            double gh = resizeGrip.prefHeight( -1 );
            resizeGrip.resizeRelocate( Math.max( 0, getWidth() - gw - 3 ), Math.max( 0, getHeight() - gh - 3 ), gw, gh );
        }
    }

    private void updateHeaderTooltip() {
        String name = currentFile != null ? "Image Viewer & ScreenShot \u2014 " + currentFile.getName() : "Image Viewer & ScreenShot";
        StringBuilder sb = new StringBuilder( name )
                .append( "\nAuto-saved in: " )
                .append( saveDir.toAbsolutePath() );
        if ( currentFile != null ) {
            sb.append( "\nFile: " ).append( currentFile.toPath().toAbsolutePath() );
        }
        headerTooltip.setText( sb.toString() );
    }

    private void toggleMaximize() {
        double sceneW = Utils.sceneWidth( this );
        double sceneH = Utils.sceneHeight( this );
        if ( sceneW <= 0 || sceneH <= 0 ) {
            return;
        }
        if ( !maximized ) {
            restoreBounds[0] = getLayoutX();
            restoreBounds[1] = getLayoutY();
            restoreBounds[2] = getWidth() > 0 ? getWidth() : getPrefWidth();
            restoreBounds[3] = getHeight() > 0 ? getHeight() : getPrefHeight();
            setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
            setPrefSize( sceneW, sceneH );
            resizeRelocate( 0, 0, sceneW, sceneH );
            maximized = true;
            maxMinIcon.setIconCode( FontAwesomeSolid.COMPRESS );
            maxMinBtn.tt( "Restore Size" );
        }
        else {
            double w = Math.max( getMinWidth(), restoreBounds[2] );
            double h = Math.max( getMinHeight(), restoreBounds[3] );
            setPrefSize( w, h );
            resizeRelocate( restoreBounds[0], restoreBounds[1], w, h );
            Utils.clampToScene( this );
            maximized = false;
            maxMinIcon.setIconCode( FontAwesomeSolid.EXPAND );
            maxMinBtn.tt( "Maximize" );
        }
        Utils.keepKeyboardInFront( this );
    }

    private void initPinNotice() {
        pinNoticeLabel.getStyleClass().add( "kb-ssv-pin-toast" );
        pinNoticeLabel.setWrapText( true );
        pinNoticeLabel.setMaxWidth( 360 );
        pinNoticeLabel.setTextAlignment( TextAlignment.CENTER );
        pinNoticeLabel.setAlignment( Pos.CENTER );
        pinNoticeLabel.setMouseTransparent( true );
        pinNoticeLabel.setManaged( false );
        pinNoticeLabel.setVisible( false );
        if ( !globalPane.getChildren().contains( pinNoticeLabel ) ) {
            globalPane.getChildren().add( pinNoticeLabel );
        }

        pinNoticeFadeIn = new FadeTransition( Duration.millis( 120 ), pinNoticeLabel );
        pinNoticeFadeIn.setToValue( 1.0 );

        PauseTransition releaseHold = new PauseTransition( Duration.millis( 450 ) );
        FadeTransition fadeOut = new FadeTransition( Duration.millis( 350 ), pinNoticeLabel );
        fadeOut.setToValue( 0.0 );

        pinNoticeFadeOut = new SequentialTransition( releaseHold, fadeOut );
        pinNoticeFadeOut.setOnFinished( e -> pinNoticeLabel.setVisible( false ) );
    }

    private void showPinNotice() {
        if ( pinNoticeFadeOut != null ) {
            pinNoticeFadeOut.stop();
        }
        if ( pinNoticeFadeIn != null ) {
            pinNoticeFadeIn.stop();
        }
        if ( !globalPane.getChildren().contains( pinNoticeLabel ) ) {
            globalPane.getChildren().add( pinNoticeLabel );
        }

        if ( !pinNoticeLabel.isVisible() ) {
            pinNoticeLabel.setOpacity( 0.0 );
            pinNoticeLabel.setVisible( true );
        }
        pinNoticeLabel.toFront();
        pinNoticeLabel.applyCss();
        pinNoticeLabel.layout();

        double w = pinNoticeLabel.prefWidth( -1 );
        double h = pinNoticeLabel.prefHeight( w );
        pinNoticeLabel.resize( w, h );

        Bounds ssvBounds = globalPane.sceneToLocal( localToScene( getBoundsInLocal() ) );
        double sceneW = Utils.sceneWidth( this );
        double sceneH = Utils.sceneHeight( this );

        double x = ssvBounds.getCenterX() - w * 0.5;
        x = Math.max( 8, Math.min( x, sceneW - w - 8 ) );

        double y = ssvBounds.getMinY() - h - 8;
        if ( y < 8 ) {
            double headerH = header.getHeight() > 0 ? header.getHeight() : header.prefHeight( -1 );
            y = ssvBounds.getMinY() + headerH + 8;
        }
        y = Math.max( 8, Math.min( y, sceneH - h - 8 ) );

        pinNoticeLabel.relocate( x, y );
        if ( pinNoticeFadeIn != null && pinNoticeLabel.getOpacity() < 0.99 ) {
            pinNoticeFadeIn.setFromValue( pinNoticeLabel.getOpacity() );
            pinNoticeFadeIn.playFromStart();
        }
        else {
            pinNoticeLabel.setOpacity( 1.0 );
        }
    }

    private void schedulePinNoticeFadeOut() {
        if ( !pinNoticeLabel.isVisible() ) {
            return;
        }
        if ( pinNoticeFadeIn != null ) {
            pinNoticeFadeIn.stop();
        }
        pinNoticeLabel.setOpacity( 1.0 );
        if ( pinNoticeFadeOut != null ) {
            pinNoticeFadeOut.playFromStart();
        }
    }

    private void hidePinNotice() {
        pinNoticeHeld = false;
        if ( pinNoticeFadeIn != null ) {
            pinNoticeFadeIn.stop();
        }
        if ( pinNoticeFadeOut != null ) {
            pinNoticeFadeOut.stop();
        }
        pinNoticeLabel.setVisible( false );
        pinNoticeLabel.setOpacity( 0.0 );
    }

    private void initTextArea() {
        win32Bridge.attachFocus( textArea );
        textArea.getStyleClass().add( "transparent-ta" );
        textArea.setPrefSize( 20, 20 );
        textArea.setPadding( Insets.EMPTY );
        textArea.setWrapText( false );
        textArea.setMinSize( 0, 0 );
        textArea.setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        textArea.setOnKeyPressed( e -> {
        if ( e.getCode() == KeyCode.ESCAPE && isNoteSelected() ) {
            noteProperty.getValue().setEdit( false );
            Node focusTarget = viewport.isVisible() ? canvas : this;
            focusTarget.requestFocus();
            e.consume();
        }
        } );
    }

    public void resetView() {
        zoomFactor = 1;
        userZoomRatio = 1.0;
        lastViewportW = viewport.getWidth();
        lastViewportH = viewport.getHeight();
        scale.setPivotX( 0 );
        scale.setPivotY( 0 );
        scale.setX( zoomFactor );
        scale.setY( zoomFactor );
        translate.setX( 0 );
        translate.setY( 0 );
    }

    private void pushUndoState() {
        pushState( captureState() );
    }

    private void pushState( HistoryState state ) {
        if ( state == null ) {
            return;
        }
        undoStack.push( state );
        while ( undoStack.size() > MAX_UNDO ) {
            undoStack.removeLast();
        }
        redoStack.clear();
        updateUndoRedoState();
    }

    public void undo() {
        flushPendingDot();
        if ( undoStack.isEmpty() ) {
            return;
        }
        redoStack.push( captureState() );
        restoreState( undoStack.pop() );
    }

    public void redo() {
        flushPendingDot();
        if ( redoStack.isEmpty() ) {
            return;
        }
        undoStack.push( captureState() );
        restoreState( redoStack.pop() );
    }

    private void updateUndoRedoState() {
        boolean noUndo = undoStack.isEmpty();
        boolean noRedo = redoStack.isEmpty();
        undoBtn.setDisable( noUndo );
        undoBtn.setOpacity( noUndo ? 0.45 : 1.0 );
        redoBtn.setDisable( noRedo );
        redoBtn.setOpacity( noRedo ? 0.45 : 1.0 );
    }

    private HistoryState captureState() {
        Image bg = imageView.getImage();
        WritableImage canvasSnap = snapshotCanvas();
        Color fill = lastFillColor != null ? lastFillColor : fillPicker.getValue();
        List<NoteSnapshot> noteSnaps = new ArrayList<>();
        for ( Note n : notes ) {
            noteSnaps.add( n.toSnapshot() );
        }
        return new HistoryState( bg, canvasSnap, fill, noteSnaps );
    }

    private void restoreState( HistoryState state ) {
        if ( state == null ) {
            return;
        }
        isRestoring = true;
        try {
            if ( noteProperty.get() != null ) {
                noteProperty.get().setEdit( false );
                noteProperty.set( null );
            }
            cancelMode();
            clearAllNotes();

            lastFillColor = state.fillColor != null ? state.fillColor : DEFAULT_FILL_COLOR;
            fillPicker.setValue( lastFillColor );

            if ( state.bgImage != null ) {
                showDrawingWindow( state.bgImage );
                if ( state.canvasImage != null ) {
                    gc.drawImage( state.canvasImage, 0, 0, canvas.getWidth(), canvas.getHeight() );
                }
            }

            for ( NoteSnapshot ns : state.notes ) {
                Note.fromSnapshot( this, ns );
            }
            noteProperty.set( null );
        }
        finally {
            isRestoring = false;
        }
        updateUndoRedoState();
        scheduleSave();
    }

    private void installAutoSaveOnExit() {
        sceneProperty().addListener( ( obs, oldS, newS ) -> {
        if ( newS != null ) {
            if ( newS.getWindow() != null ) {
                newS.getWindow().addEventHandler( WindowEvent.WINDOW_HIDING, e -> saveStateAsync( true ) );
            }
            else {
                newS.windowProperty().addListener( ( wo, oldW, newW ) -> {
                if ( newW != null ) {
                    newW.addEventHandler( WindowEvent.WINDOW_HIDING, e -> saveStateAsync( true ) );
                }
                } );
            }
        }
        } );
    }

    private void scheduleSave() {
        saveDebounce.playFromStart();
    }

    public void saveStateNow() {
        saveStateAsync( false );
    }

    private void saveStateAsync( boolean waitForCompletion ) {
        saveDebounce.stop();
        if ( imageView.getImage() == null ) {
            if ( waitForCompletion ) {
                Future<?> f = pendingSaveFuture.get();
                if ( f != null ) {
                    try {
                        f.get( 2500, TimeUnit.MILLISECONDS );
                    }
                    catch ( Exception ignored ) {
                    }
                }
            }
            return;
        }
        BufferedImage bgBuffered = SwingFXUtils.fromFXImage( imageView.getImage(), null );
        BufferedImage canvasBuffered = SwingFXUtils.fromFXImage( snapshotCanvas(), null );

        StringBuilder sb = new StringBuilder();
        Color fill = lastFillColor != null ? lastFillColor : fillPicker.getValue();
        sb.append( "FILL\t" ).append( Utils.toWebColor( fill ) ).append( '\n' );
        sb.append( "PEN\t" ).append( Utils.toWebColor( currentPenColor ) )
                .append( '\t' ).append( slider.getValue() )
                .append( '\t' ).append( penOpacity )
                .append( '\t' ).append( highlighterMode )
                .append( '\t' ).append( Utils.toWebColor( previousPenColor != null ? previousPenColor : Color.web( "#ef4444" ) ) )
                .append( '\n' );

        for ( Note n : notes ) {
            NoteSnapshot ns = n.toSnapshot();
            String safeText = ns.text != null ? ns.text : "";
            String textB64 = Base64.getEncoder().encodeToString( safeText.getBytes( StandardCharsets.UTF_8 ) );
            Color noteColor = ns.color != null ? ns.color : Color.YELLOW;
            sb.append( "NOTE\t" )
                    .append( textB64 ).append( '\t' )
                    .append( ns.x ).append( '\t' )
                    .append( ns.y ).append( '\t' )
                    .append( Utils.toWebColor( noteColor ) ).append( '\n' );
            if ( ns.necks != null ) {
                for ( NeckSnapshot neck : ns.necks ) {
                    if ( neck == null ) {
                        continue;
                    }
                    sb.append( "NECK\t" ).append( neck.x ).append( '\t' ).append( neck.y );
                    if ( neck.bodyPoints != null && neck.bodyPoints.size() >= 3 ) {
                        sb.append( '\t' );
                        for ( int i = 0; i < neck.bodyPoints.size(); i++ ) {
                            if ( i > 0 ) {
                                sb.append( ';' );
                            }
                            double[] pt = neck.bodyPoints.get( i );
                            if ( pt != null && pt.length >= 2 ) {
                                sb.append( pt[ 0 ] ).append( ',' ).append( pt[ 1 ] );
                            }
                        }
                        sb.append( '\t' ).append( neck.bodyStripeOpacity );
                    }
                    sb.append( '\n' );
                }
            }
        }
        String stateContent = sb.toString();

        if ( saveExecutor.isShutdown() ) {
            writeAllStateFiles( bgBuffered, canvasBuffered, stateContent );
            return;
        }
        Future<?> future = saveExecutor.submit( () -> writeAllStateFiles( bgBuffered, canvasBuffered, stateContent ) );
        pendingSaveFuture.set( future );
        if ( waitForCompletion ) {
            try {
                future.get( 2500, TimeUnit.MILLISECONDS );
            }
            catch ( Exception ignored ) {
            }
        }
    }

    private void writeAllStateFiles( BufferedImage bgBuffered, BufferedImage canvasBuffered, String stateContent ) {
        try {
            Files.createDirectories( saveDir );
            writeImageAtomic( bgBuffered, bgSavePath );
            writeImageAtomic( canvasBuffered, canvasSavePath );
            writeStringAtomic( stateContent, stateSavePath );
        }
        catch ( Exception e ) {
            e.printStackTrace();
        }
    }

    private static void writeImageAtomic( BufferedImage img, java.nio.file.Path target ) throws IOException {
        if ( img == null ) {
            return;
        }
        java.nio.file.Path parent = target.getParent();
        if ( parent != null ) {
            Files.createDirectories( parent );
        }
        java.nio.file.Path tmp = Files.createTempFile( parent, target.getFileName().toString() + ".", ".tmp" );
        try {
            ImageIO.write( img, "png", tmp.toFile() );
            moveAtomic( tmp, target );
        }
        finally {
            Files.deleteIfExists( tmp );
        }
    }

    private static void writeStringAtomic( String content, java.nio.file.Path target ) throws IOException {
        java.nio.file.Path parent = target.getParent();
        if ( parent != null ) {
            Files.createDirectories( parent );
        }
        java.nio.file.Path tmp = Files.createTempFile( parent, target.getFileName().toString() + ".", ".tmp" );
        try {
            Files.writeString( tmp, content, StandardCharsets.UTF_8 );
            moveAtomic( tmp, target );
        }
        finally {
            Files.deleteIfExists( tmp );
        }
    }

    private static void moveAtomic( java.nio.file.Path tmp, java.nio.file.Path target ) throws IOException {
        try {
            Files.move( tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING );
        }
        catch ( AtomicMoveNotSupportedException e ) {
            Files.move( tmp, target, StandardCopyOption.REPLACE_EXISTING );
        }
    }

    private boolean loadSavedViewport() {
        if ( !Files.exists( bgSavePath ) ) {
            return loadWelcomeViewport();
        }
        isRestoring = true;
        try {
            Image bg = new Image( bgSavePath.toUri().toString() );
            if ( bg.isError() || bg.getWidth() < 1 || bg.getHeight() < 1 ) {
                return false;
            }
            showDrawingWindow( bg );
            if ( Files.exists( canvasSavePath ) ) {
                Image canvasImg = new Image( canvasSavePath.toUri().toString() );
                if ( !canvasImg.isError() ) {
                    gc.drawImage( canvasImg, 0, 0, canvas.getWidth(), canvas.getHeight() );
                }
            }
            if ( Files.exists( stateSavePath ) ) {
                applyStateLines( Files.readAllLines( stateSavePath, StandardCharsets.UTF_8 ) );
            }
            return true;
        }
        catch ( Exception e ) {
            e.printStackTrace();
            return false;
        }
        finally {
            isRestoring = false;
        }
    }

    private boolean loadWelcomeViewport() {
        isRestoring = true;
        try {
            try ( InputStream bgIn = SSV.class.getResourceAsStream( "/welcome/ssv/ssv_bg.png" ) ) {
                if ( bgIn != null ) {
                    Image bg = new Image( bgIn );
                    if ( !bg.isError() && bg.getWidth() >= 1 && bg.getHeight() >= 1 ) {
                        showDrawingWindow( bg );
                        try ( InputStream cIn = SSV.class.getResourceAsStream( "/welcome/ssv/ssv_canvas.png" ) ) {
                            if ( cIn != null ) {
                                Image canvasImg = new Image( cIn );
                                if ( !canvasImg.isError() ) {
                                    gc.drawImage( canvasImg, 0, 0, canvas.getWidth(), canvas.getHeight() );
                                }
                            }
                        }
                        try ( InputStream sIn = SSV.class.getResourceAsStream( "/welcome/ssv/ssv_state.dat" ) ) {
                            if ( sIn != null ) {
                                String stateRaw = new String( sIn.readAllBytes(), StandardCharsets.UTF_8 );
                                applyStateLines( Arrays.asList( stateRaw.split( "\\R", -1 ) ) );
                            }
                        }
                        return true;
                    }
                }
            }
            Color welcomeBg = Color.web( "#f8f4ead8" );
            lastFillColor = welcomeBg;
            fillPicker.setValue( welcomeBg );
            showDrawingWindow( createFilledImage( prefWidth, prefHeight, welcomeBg ) );
            clearAllNotes();
            Note.fromSnapshot( this, new NoteSnapshot(
                    "Welcome to Screenshot Viewer\nCapture, draw, annotate & copy screenshots.",
                    36, 36, Color.web( "#00E5FF" ), new ArrayList<>()
            ) );
            Note.fromSnapshot( this, new NoteSnapshot(
                    "Quick keys:\nN Note  •  M Measure\nR Crop  •  H Highlighter\nCtrl+S Save",
                    36, 148, Color.web( "#FFE0B2" ), new ArrayList<>()
            ) );
            noteProperty.set( null );
            return true;
        }
        catch ( Exception e ) {
            e.printStackTrace();
            return false;
        }
        finally {
            isRestoring = false;
        }
    }

    private void applyStateLines( List<String> lines ) {
        clearAllNotes();
        List<NoteSnapshot> loadedNotes = new ArrayList<>();
        NoteSnapshot currentNote = null;

        for ( String line : lines ) {
            if ( line.isBlank() ) {
                continue;
            }
            String[] p = line.split( "\t", -1 );
            switch ( p[ 0 ] ) {
                case "FILL" -> {
                    if ( p.length >= 2 ) {
                        Color c = Color.web( p[ 1 ] );
                        lastFillColor = c;
                        updateTranslucentPseudoClass();
                        fillPicker.setValue( c );
                    }
                }
                case "PEN" -> {
                    if ( p.length >= 3 ) {
                        Color c = Color.web( p[ 1 ] );
                        if ( p.length >= 6 && !p[ 5 ].isBlank() ) {
                            previousPenColor = Color.web( p[ 5 ] );
                        }
                        if ( p.length >= 4 && !p[ 3 ].isBlank() ) {
                            penOpacity = Math.max( 0.1, Math.min( 1.0, Double.parseDouble( p[ 3 ] ) ) );
                            penOpacitySlider.setValue( penOpacity );
                        }
                        if ( p.length >= 5 && !p[ 4 ].isBlank() ) {
                            highlighterMode = Boolean.parseBoolean( p[ 4 ] );
                            highlighterMI.setSelected( highlighterMode );
                        }
                        slider.setValue( Double.parseDouble( p[ 2 ] ) );
                        setPenColor( c, false );
                        updatePenSizeLabels();
                    }
                }
                case "NOTE" -> {
                    if ( p.length >= 5 ) {
                        String text = new String( Base64.getDecoder().decode( p[ 1 ] ), StandardCharsets.UTF_8 );
                        double x = Double.parseDouble( p[ 2 ] );
                        double y = Double.parseDouble( p[ 3 ] );
                        Color c = Color.web( p[ 4 ] );
                        currentNote = new NoteSnapshot( text, x, y, c, new ArrayList<>() );
                        loadedNotes.add( currentNote );
                    }
                }
                case "NECK" -> {
                    if ( currentNote != null && p.length >= 3 ) {
                        double kx = Double.parseDouble( p[ 1 ] );
                        double ky = Double.parseDouble( p[ 2 ] );
                        List<double[]> pts = null;
                        if ( p.length >= 4 && !p[ 3 ].isBlank() ) {
                            pts = new ArrayList<>();
                            for ( String pair : p[ 3 ].split( ";" ) ) {
                                String[] xy = pair.split( "," );
                                if ( xy.length == 2 ) {
                                    pts.add( new double[]{Double.parseDouble( xy[ 0 ] ), Double.parseDouble( xy[ 1 ] )} );
                                }
                            }
                        }
                        double stripeOpacity = Note.Body.DEFAULT_STRIPE_OPACITY;
                        if ( p.length >= 5 && !p[ 4 ].isBlank() ) {
                            try {
                                stripeOpacity = Math.max( 0.0, Math.min( 1.0, Double.parseDouble( p[ 4 ].trim() ) ) );
                            }
                            catch ( NumberFormatException ignored ) { }
                        }
                        currentNote.necks.add( new NeckSnapshot( kx, ky, pts, stripeOpacity ) );
                    }
                }
            }
        }
        for ( NoteSnapshot ns : loadedNotes ) {
            Note.fromSnapshot( this, ns );
        }
        noteProperty.set( null );
    }

    enum Mode {
        IDLE, AddingNoteNeck, AddingNoteArea, AddingMeasure
    }

    static final class HistoryState {
        final Image bgImage;
        final WritableImage canvasImage;
        final Color fillColor;
        final List<NoteSnapshot> notes;

        HistoryState( Image bgImage, WritableImage canvasImage, Color fillColor, List<NoteSnapshot> notes ) {
            this.bgImage = bgImage;
            this.canvasImage = canvasImage;
            this.fillColor = fillColor;
            this.notes = notes;
        }
    }

    static final class NoteSnapshot {
        final String text;
        final double x, y;
        final Color color;
        final List<NeckSnapshot> necks;

        NoteSnapshot( String text, double x, double y, Color color, List<NeckSnapshot> necks ) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.color = color;
            this.necks = necks;
        }
    }

    static final class NeckSnapshot {
        final double x, y;
        final List<double[]> bodyPoints;
        final double bodyStripeOpacity;

        NeckSnapshot( double x, double y, List<double[]> bodyPoints ) {
            this( x, y, bodyPoints, Note.Body.DEFAULT_STRIPE_OPACITY );
        }

        NeckSnapshot( double x, double y, List<double[]> bodyPoints, double bodyStripeOpacity ) {
            this.x = x;
            this.y = y;
            this.bodyPoints = bodyPoints;
            this.bodyStripeOpacity = Double.isFinite( bodyStripeOpacity )
                                     ? Math.max( 0.0, Math.min( 1.0, bodyStripeOpacity ) )
                                     : Note.Body.DEFAULT_STRIPE_OPACITY;
        }
    }
}
