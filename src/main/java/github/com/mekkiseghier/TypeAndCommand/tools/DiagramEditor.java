package github.com.mekkiseghier.TypeAndCommand.tools;

import github.com.mekkiseghier.TypeAndCommand.input.Key;
import github.com.mekkiseghier.TypeAndCommand.tools.ssv.SSV;
import github.com.mekkiseghier.TypeAndCommand.ui.FxFileDialog;
import github.com.mekkiseghier.TypeAndCommand.ui.ResizableDraggable;
import github.com.mekkiseghier.TypeAndCommand.util.AudioFX;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.css.PseudoClass;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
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
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.QuadCurveTo;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.shape.StrokeType;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.scene.transform.Affine;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.stage.WindowEvent;
import javafx.util.Duration;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Floating, TypeAndCommand-themed infinite pannable / zoomable diagram editor
 * with orthogonal pipe routing, undo/redo, persistence, and keyboard shortcuts.
 */
public class DiagramEditor extends VBox {

    private static final Color DEFAULT_COLOR = Color.web( "#00e5ff" );
    private Color lastNodeColor = DEFAULT_COLOR;
    private static final int PALETTE_COLS = 7;
    private static final Color[] PALETTE = {
            // Row 1: White, Light Gray, and soft light pastels
            Color.web( "#FFFFFF" ), Color.web( "#D1D5DB" ), Color.web( "#FFCCD5" ), Color.web( "#FFE0B2" ),
            Color.web( "#FFF59D" ), Color.web( "#D9F99D" ), Color.web( "#BAE6FD" ),
            // Row 2: Medium Gray and bright vivid colors
            Color.web( "#94A3B8" ), Color.web( "#FF5C7A" ), Color.web( "#FF8A3D" ), Color.web( "#FFEE00" ),
            Color.web( "#84CC16" ), Color.web( "#00E5FF" ), Color.web( "#B39DDB" ),
            // Row 3: Dark Gray and rich core accents
            Color.web( "#475569" ), Color.web( "#E11D48" ), Color.web( "#F5A524" ), Color.web( "#2ECC9A" ),
            Color.web( "#4C8DFF" ), Color.web( "#14B8D4" ), Color.web( "#A06BFF" )
    };
    private static final double MIN_SCALE = 0.02, MAX_SCALE = 12;
    private static final double DRAG_THRESHOLD = 4;
    private static final double CORNER_RADIUS = 10;
    private static final double MAX_NODE_WIDTH = 260;
    private static final double NODE_H_PAD = 16;
    private static final double MAX_NODE_CONTENT_WIDTH = MAX_NODE_WIDTH - NODE_H_PAD * 2;
    private static final int MAX_UNDO = 60;
    private static final long MAX_DIAGRAM_BYTES = 10L * 1024 * 1024;
    private static final int ICON_SIZE = 12;
    private static final PseudoClass TRANSLUCENT_BG = PseudoClass.getPseudoClass( "translucent-bg" );
    private final Group globalPane;
    private final Win32Bridge win32Bridge;
    private final Key diagramBtn;
    private final java.nio.file.Path autoSavePath;
    private final FxFileDialog fileDialog;

    private final Key undoBtn = new Key( FontIcon.of( FontAwesomeSolid.UNDO, ICON_SIZE, Color.LIGHTSKYBLUE ), false, "Undo (Ctrl+Z)" );
    private final Key redoBtn = new Key( FontIcon.of( FontAwesomeSolid.REDO, ICON_SIZE, Color.LIGHTSKYBLUE ), false, "Redo (Ctrl+Y)" );
    private final Key fitBtn = new Key( FontIcon.of( FontAwesomeSolid.COMPRESS_ARROWS_ALT, ICON_SIZE, Color.GOLD ), false, "Fit View (Home)" );
    private final Key fileMenuBtn = new Key( FontIcon.of( FontAwesomeSolid.BARS, ICON_SIZE, Color.web( "#e6e8ef" ) ), false, "Diagram Menu" );
    private final FontIcon maxMinIcon = FontIcon.of( FontAwesomeSolid.EXPAND, ICON_SIZE, Color.web( "#e6e8ef" ) );
    private final Key maxMinBtn = new Key( maxMinIcon, false, "Maximize" );
    private final Key exitBtn = new Key( "\u274C", false, Color.RED, "Close" );
    private final Label titleLabel = new Label( "Diagram Editor" );
    private final Region spacerLeft = new Region();
    private final Region spacerRight = new Region();
    private final HBox topBar = new HBox( 4, fileMenuBtn, fitBtn, spacerLeft, titleLabel, spacerRight, undoBtn, redoBtn, maxMinBtn, exitBtn );
    private final Tooltip headerTooltip = new Tooltip();
    private final ContextMenu headerMenu = new ContextMenu();

    private final Pane canvasPane = new Pane();
    private final Group world = new Group();
    private final Group groupsLayer = new Group();
    private final Group linksLayer = new Group();
    private final Group nodesLayer = new Group();
    private final Path preview = new Path();
    private final Rectangle rubber = new Rectangle();
    private final Canvas gridCanvas = new Canvas();

    /** snapToGrid: pipes (and their vertices) run along grid lines. Grid dots hidden by default. */
    private static final String DEFAULT_DOC_BG = "#f8f4ea";
    private boolean snapToGrid = true, showGrid = false;
    private String docBgHex = DEFAULT_DOC_BG;
    private double gridSize = 10;
    private final Affine view = new Affine();
    private double scale = 1, tx = 0, ty = 0;

    private final List<NodeView> nodes = new ArrayList<>();
    private final List<LinkView> links = new ArrayList<>();
    private final List<GroupView> groups = new ArrayList<>();

    private final Set<NodeView> selNodes = new LinkedHashSet<>();
    private LinkView selLink;
    private GroupView selGroup;

    private enum Mode { NONE, PAN, MOVE, MOVE_GROUP, LINK, RUBBER, VERTEX }

    private Mode mode = Mode.NONE;
    private boolean dragged;
    private boolean panFromMiddle;
    private double pressSceneX, pressSceneY, lastSceneX, lastSceneY;
    private Point2D lastWorld = Point2D.ZERO;
    private NodeView pressNode, hoverTarget;
    private LinkView pressLink;
    private GroupView pressGroup;
    private Handle pressHandle;
    private ContextMenu menu;
    private final Map<NodeView, Point2D> startPos = new HashMap<>();
    private Point2D pressWorld = Point2D.ZERO, vertexStart = Point2D.ZERO;

    private NodeView activeNodeEditor;
    private GroupView activeGroupEditor;

    private final Deque<DiagramSnapshot> undoStack = new ArrayDeque<>();
    private final Deque<DiagramSnapshot> redoStack = new ArrayDeque<>();
    private DiagramSnapshot pendingDragSnapshot;
    private boolean isRestoring = false;
    private File lastDialogDir;
    private File currentFile;
    private boolean maximized = false;
    private final double[] restoreBounds = new double[]{0, 0, 760, 520};

    private final PauseTransition saveDebounce = new PauseTransition( Duration.millis( 400 ) );
    private final Text textMeasureHelper = new Text();

    public DiagramEditor(
            Group globalPane,
            Win32Bridge win32Bridge,
            Key diagramBtn,
            AudioFX audioFX,
            java.nio.file.Path savePath
    ) {
        this.globalPane = Objects.requireNonNull( globalPane, "globalPane" );
        this.win32Bridge = Objects.requireNonNull( win32Bridge, "win32Bridge" );
        this.diagramBtn = diagramBtn;
        this.autoSavePath = savePath != null
                            ? savePath
                            : java.nio.file.Path.of( System.getProperty( "user.home" ), ".typeandcommand", "diagram_doc.dat" );
        this.fileDialog = new FxFileDialog( globalPane, FxFileDialog.Mode.OPEN, win32Bridge );

        if ( audioFX != null ) {
            for ( Key k : List.of( undoBtn, redoBtn, fitBtn, fileMenuBtn, maxMinBtn, exitBtn ) ) {
                k.setAudioFX( audioFX );
            }
        }

        setupShellAndTopBar();
        setupCanvas();
        installOutsideClickCommit();
        installAutoSaveOnExit();

        saveDebounce.setOnFinished( e -> saveStateNow() );

        if ( !globalPane.getChildren().contains( this ) ) {
            globalPane.getChildren().add( this );
        }
        ResizableDraggable.makeDraggableAndResizable( this, globalPane, false, topBar, titleLabel, spacerLeft, spacerRight );

        Platform.runLater( () -> {
        loadSavedDiagram();
        updateUndoRedoState();
        centerInScene();
        } );
    }

    private void setupShellAndTopBar() {
        getStyleClass().add( "kb-diagram-shell" );
        setSpacing( 0 );
        setMinSize( 320, 240 );
        setPrefSize( 760, 520 );
        setVisible( false );

        titleLabel.getStyleClass().add( "kb-entry-title" );
        spacerLeft.setMaxWidth( Double.MAX_VALUE );
        spacerRight.setMaxWidth( Double.MAX_VALUE );
        spacerLeft.setMouseTransparent( true );
        spacerRight.setMouseTransparent( true );
        HBox.setHgrow( spacerLeft, Priority.ALWAYS );
        HBox.setHgrow( spacerRight, Priority.ALWAYS );

        exitBtn.getStyleClass().add( "kb-exit-key" );
        exitBtn.setOnClick( e -> {
        if ( diagramBtn != null ) {
            diagramBtn.setOnExternaly( false );
        }
        else {
            setVisible( false );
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
        maxMinBtn.setOnClick( e -> {
        maxMinBtn.stopHoldTimer();
        if ( e.getButton() == MouseButton.PRIMARY ) {
            toggleMaximize();
        }
        } );
        fitBtn.setOnClick( e -> {
        fitBtn.stopHoldTimer();
        if ( e.getButton() == MouseButton.PRIMARY ) {
            fitView();
        }
        } );
        fileMenuBtn.setOnClick( e -> {
        fileMenuBtn.stopHoldTimer();
        if ( e.getButton() == MouseButton.PRIMARY ) {
            headerMenu.show( fileMenuBtn, Side.BOTTOM, 0, 0 );
        }
        } );
        CustomMenuItem saveItem = SSV.menuItem( "Save", "Ctrl+S", FontAwesomeSolid.SAVE, Color.web( "#BA68C8" ) );
        CustomMenuItem openItem = SSV.menuItem( "Open", "Ctrl+O", FontAwesomeSolid.FOLDER_OPEN, Color.web( "#FFD54F" ) );
        CustomMenuItem newItem = SSV.menuItem( "New", "Ctrl+N", FontAwesomeSolid.FILE, Color.CYAN );
        newItem.setOnAction( e -> confirmClearDiagram() );
        openItem.setOnAction( e -> openDiagramDialog( null ) );
        saveItem.setOnAction( e -> saveDiagramDialog( null ) );
        CustomMenuItem snapItem = createGridMenuItem(
                "Pipe Follows Grid", FontAwesomeSolid.MAGNET, Color.LIGHTSKYBLUE,
                () -> snapToGrid, this::setSnapToGrid
        );
        CustomMenuItem gridItem = createGridMenuItem(
                "Show Grid", FontAwesomeSolid.TH, Color.LIGHTGREEN,
                () -> showGrid, this::setShowGrid
        );
        Menu bgMenu = buildBackgroundMenu();
        headerMenu.getItems().setAll(
                newItem, openItem, saveItem, new SeparatorMenuItem(), snapItem, gridItem, bgMenu
        );
        headerMenu.getStyleClass().addAll( "kb-context-menu", "kb-compact-menu" );

        topBar.getStyleClass().add( "kb-diagram-topbar" );
        topBar.setAlignment( Pos.CENTER_LEFT );
        topBar.setOnMouseClicked( e -> {
        if ( e.getButton() != MouseButton.PRIMARY || e.getClickCount() != 2 ) {
            return;
        }
        Node target = e.getTarget() instanceof Node n ? n : null;
        if ( target != null && List.of( fileMenuBtn, fitBtn, undoBtn, redoBtn, maxMinBtn, exitBtn )
                .stream().anyMatch( control -> isDescendantOrSelf( target, control ) ) ) {
            return;
        }
        toggleMaximize();
        e.consume();
        } );
        Tooltip.install( titleLabel, headerTooltip );
        updateHeaderTooltip();
        getChildren().addAll( topBar, canvasPane );
    }

    private CustomMenuItem createGridMenuItem(
            String text,
            org.kordamp.ikonli.Ikon iconCode,
            Color iconColor,
            java.util.function.BooleanSupplier selected,
            java.util.function.Consumer<Boolean> onSelected
    ) {
        FontIcon checkIcon = FontIcon.of( FontAwesomeSolid.CHECK, 10 );
        checkIcon.getStyleClass().add( "kb-menu-check-icon" );
        StackPane checkWrap = new StackPane( checkIcon );
        checkWrap.setMinWidth( 12 );
        checkWrap.setPrefWidth( 12 );
        checkWrap.setMaxWidth( 12 );
        checkWrap.setAlignment( Pos.CENTER );

        FontIcon icon = FontIcon.of( iconCode, 12, iconColor );
        icon.setStroke( Color.BLACK );
        icon.setStrokeWidth( 1.0 );
        icon.setStrokeType( StrokeType.OUTSIDE );
        StackPane iconWrap = new StackPane( icon );
        iconWrap.setMinWidth( 16 );
        iconWrap.setPrefWidth( 16 );
        iconWrap.setMaxWidth( 16 );
        iconWrap.setAlignment( Pos.CENTER );

        Label label = new Label( text );
        label.getStyleClass().add( "kb-menu-action-label" );
        HBox row = new HBox( 4, checkWrap, iconWrap, label );
        row.setAlignment( Pos.CENTER_LEFT );
        row.setMinWidth( 0 );
        row.setPrefWidth( 176 );
        row.setMaxWidth( 176 );
        row.getStyleClass().add( "kb-compact-menu-row" );

        CustomMenuItem item = new CustomMenuItem( row );
        item.setHideOnClick( true );
        item.getStyleClass().add( "kb-ssv-menu-item" );
        item.setOnAction( event -> {
        boolean newValue = !selected.getAsBoolean();
        onSelected.accept( newValue );
        checkIcon.setVisible( newValue );
        checkIcon.setManaged( newValue );
        } );
        checkIcon.setVisible( selected.getAsBoolean() );
        checkIcon.setManaged( selected.getAsBoolean() );
        return item;
    }

    private static final List<Map.Entry<String, String>> DOC_BG_COLORS = List.of(
            Map.entry( "Warm Cream (Default)", DEFAULT_DOC_BG ),
            Map.entry( "Pure White", "#ffffff" ),
            Map.entry( "Paper", "#f4f5f7" ),
            Map.entry( "Soft Blue", "#eaf2fc" ),
            Map.entry( "Mint", "#eaf7f0" ),
            Map.entry( "Dark Slate", "#161820" ),
            Map.entry( "Charcoal", "#1e222b" ),
            Map.entry( "Deep Slate", "#1a2332" ),
            Map.entry( "Forest", "#182620" ),
            Map.entry( "Espresso", "#241d1a" ),
            Map.entry( "Glass (Light)", "#eaf2fc66" ),
            Map.entry( "Glass (Dark)", "#16182073" ),
            Map.entry( "Transparent", "#00000000" ),
            Map.entry( "White (5%)", "#FFFFFF0D" )
    );

    private Menu buildBackgroundMenu() {
        Menu bgMenu = new Menu( "Document Background" );
        for ( Map.Entry<String, String> entry : DOC_BG_COLORS ) {
            String hex = entry.getValue();
            Node swatch = SSV.createColorSwatch( hex.isEmpty() ? "#161820" : hex, 13 );

            Label label = new Label( entry.getKey() );
            label.getStyleClass().add( "kb-menu-action-label" );
            HBox row = new HBox( 7, swatch, label );
            row.setAlignment( Pos.CENTER_LEFT );
            row.setPrefWidth( 150 );
            row.getStyleClass().add( "kb-compact-menu-row" );

            CustomMenuItem item = new CustomMenuItem( row );
            item.setHideOnClick( true );
            item.getStyleClass().add( "kb-ssv-menu-item" );
            item.setOnAction( e -> setDocumentBackground( hex ) );
            bgMenu.getItems().add( item );
        }
        bgMenu.getItems().add( new SeparatorMenuItem() );
        MenuItem customItem = new MenuItem( "More Colors" );
        customItem.setOnAction( e -> {
        Color initialColor = parseBgColor( docBgHex );
        if ( initialColor.getOpacity() < 0.01 ) {
            initialColor = Color.color( initialColor.getRed(), initialColor.getGreen(), initialColor.getBlue(), 1.0 );
        }
        Utils.showColorPickerPopup(
                fileMenuBtn, Double.NaN, Double.NaN, initialColor,
                c -> setDocumentBackground( Utils.toWebColor( c ) )
        );
        } );
        bgMenu.getItems().add( customItem );
        return bgMenu;
    }

    public void setDocumentBackground( String hex ) {
        String prevNorm = normalizeBgHex( this.docBgHex );
        String nextNorm = normalizeBgHex( hex );
        if ( !isRestoring && !Objects.equals( prevNorm, nextNorm ) ) {
            pushUndoSnapshot();
        }
        applyDocumentBackground( nextNorm, true );
        canvasPane.requestFocus();
    }

    private static Color parseBgColor( String hex ) {
        String clean = hex == null || hex.trim().isEmpty() ? DEFAULT_DOC_BG : hex.trim();
        try {
            return Color.web( clean );
        }
        catch ( Exception ignored ) {
            return Color.web( DEFAULT_DOC_BG );
        }
    }

    private static String normalizeBgHex( String hex ) {
        return Utils.toWebColor( parseBgColor( hex ) );
    }

    private void applyDocumentBackground( String hex, boolean save ) {
        Color bg = parseBgColor( hex );
        this.docBgHex = Utils.toWebColor( bg );
        boolean translucent = bg.getOpacity() < 0.999;
        pseudoClassStateChanged( TRANSLUCENT_BG, translucent );
        boolean light = bg.getBrightness() >= 0.5;
        Color borderColor = light ? Color.rgb( 0, 0, 0, 0.22 ) : Color.web( "#2b2f3a" );
        CornerRadii radii = new CornerRadii( 0, 0, 2, 2, false );
        canvasPane.setBackground( new Background( new BackgroundFill( bg, radii, Insets.EMPTY ) ) );
        canvasPane.setBorder( new Border( new BorderStroke( borderColor, BorderStrokeStyle.SOLID, radii, new BorderWidths( 1 ) ) ) );
        canvasPane.requestLayout();
        drawGrid();
        if ( save ) {
            scheduleSave();
        }
    }

    private void setupCanvas() {
        canvasPane.getStyleClass().add( "kb-diagram-canvas" );
        canvasPane.setPickOnBounds( true );
        canvasPane.setFocusTraversable( true );
        canvasPane.setMinSize( 0, 0 );
        VBox.setVgrow( canvasPane, Priority.ALWAYS );

        Rectangle clip = new Rectangle();
        clip.widthProperty().bind( canvasPane.widthProperty() );
        clip.heightProperty().bind( canvasPane.heightProperty() );
        canvasPane.setClip( clip );

        preview.setFill( null );
        preview.setStrokeWidth( 2.5 );
        preview.getStrokeDashArray().addAll( 8.0, 6.0 );
        preview.setVisible( false );
        preview.setMouseTransparent( true );

        rubber.setFill( Color.web( "#78a0ff", 0.15 ) );
        rubber.setStroke( Color.web( "#78a0ff" ) );
        rubber.getStrokeDashArray().addAll( 5.0, 4.0 );
        rubber.setVisible( false );
        rubber.setMouseTransparent( true );

        gridCanvas.widthProperty().bind( canvasPane.widthProperty() );
        gridCanvas.heightProperty().bind( canvasPane.heightProperty() );
        gridCanvas.widthProperty().addListener( o -> drawGrid() );
        gridCanvas.heightProperty().addListener( o -> drawGrid() );
        gridCanvas.setMouseTransparent( true );

        world.getTransforms().add( view );
        world.getChildren().addAll( groupsLayer, linksLayer, nodesLayer, preview );
        canvasPane.getChildren().addAll( gridCanvas, world, rubber );
        applyDocumentBackground( docBgHex, false );
        applyView();

        canvasPane.addEventHandler( MouseEvent.MOUSE_PRESSED, this::onPressed );
        canvasPane.addEventHandler( MouseEvent.MOUSE_DRAGGED, this::onDragged );
        canvasPane.addEventHandler( MouseEvent.MOUSE_RELEASED, this::onReleased );
        canvasPane.addEventHandler( ScrollEvent.SCROLL, this::onScroll );
        addEventHandler( KeyEvent.KEY_PRESSED, this::onKey );

        visibleProperty().addListener( ( obs, wasVisible, isVisible ) -> {
        if ( !isVisible ) {
            commitActiveEditors( true );
            if ( menu != null ) {
                menu.hide();
                menu = null;
            }
            saveStateNow();
        }
        } );
    }

    private void installOutsideClickCommit() {
        sceneProperty().addListener( ( obs, oldScene, newScene ) -> {
        if ( newScene != null ) {
            newScene.addEventFilter( MouseEvent.MOUSE_PRESSED, e -> {
            if ( !isVisible() || isVirtualKeyboardClick( e.getTarget() ) ) {
                return;
            }
            if ( activeNodeEditor != null && ancestor( e.getTarget(), TextInputControl.class ) != activeNodeEditor.editorArea ) {
                activeNodeEditor.commit( true, false );
            }
            if ( activeGroupEditor != null && ancestor( e.getTarget(), TextInputControl.class ) != activeGroupEditor.field ) {
                activeGroupEditor.commit( true, false );
            }
            } );
        }
        } );
    }

    private boolean isVirtualKeyboardClick( Object target ) {
        if ( !( target instanceof Node node ) ) {
            return false;
        }
        if ( ancestor( node, TextInputControl.class ) != null ) {
            return false;
        }
        if ( diagramBtn != null && isDescendantOrSelf( node, diagramBtn ) ) {
            return false;
        }
        Node cur = node;
        while ( cur != null ) {
            if ( cur.getStyleClass().contains( "kb-keyboard" )
                 || cur.getStyleClass().contains( "kb-more-pane" ) ) {
                return true;
            }
            cur = cur.getParent();
        }
        return false;
    }

    private static boolean isDescendantOrSelf( Node node, Node ancestor ) {
        Node cur = node;
        while ( cur != null ) {
            if ( cur == ancestor ) {
                return true;
            }
            cur = cur.getParent();
        }
        return false;
    }

    private void installAutoSaveOnExit() {
        sceneProperty().addListener( ( obs, oldS, newS ) -> {
        if ( newS != null ) {
            if ( newS.getWindow() != null ) {
                newS.getWindow().addEventHandler( WindowEvent.WINDOW_HIDING, e -> saveStateNow() );
            }
            else {
                newS.windowProperty().addListener( ( wo, oldW, newW ) -> {
                if ( newW != null ) {
                    newW.addEventHandler( WindowEvent.WINDOW_HIDING, e -> saveStateNow() );
                }
                } );
            }
        }
        } );
    }

    private void centerInScene() {
        if ( getScene() == null ) {
            return;
        }
        applyCss();
        layout();
        double w = getWidth() > 0 ? getWidth() : getPrefWidth();
        double h = getHeight() > 0 ? getHeight() : getPrefHeight();
        setLayoutX( ( getScene().getWidth() - w ) / 2.0 );
        setLayoutY( ( getScene().getHeight() - h ) / 2.0 );
        Utils.clampToScene( this );
    }

    private void updateHeaderTooltip() {
        java.nio.file.Path path = currentFile != null ? currentFile.toPath().toAbsolutePath() : autoSavePath.toAbsolutePath();
        String name = currentFile != null ? "Diagram Editor \u2014 " + currentFile.getName() : "Diagram Editor";
        headerTooltip.setText( name + "\nSave path: " + path );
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

    public void setButtonsColor( Color color ) {
        if ( color == null ) {
            return;
        }
        boolean darker = Utils.contrastInk( color ).getRed() >= 0.5;
        for ( Key k : List.of( undoBtn, redoBtn, fitBtn, fileMenuBtn, maxMinBtn ) ) {
            k.setBackgroundColor( color, darker, k.radius ).applyAutoContrast( color );
        }
    }

    public void shutdown() {
        saveDebounce.stop();
        commitActiveEditors( true );
        saveStateNow();
    }

    private void commitActiveEditors( boolean save ) {
        if ( activeNodeEditor != null ) {
            activeNodeEditor.commit( save, false );
        }
        if ( activeGroupEditor != null ) {
            activeGroupEditor.commit( save, false );
        }
    }

    // =================================================================== public API
    public NodeView addNode( String text, Color color, double x, double y ) {
        NodeView n = new NodeView( text, color );
        n.setLayoutX( x );
        n.setLayoutY( y );
        nodes.add( n );
        nodesLayer.getChildren().add( n );
        n.applyCss();
        n.autosize();
        return n;
    }

    public LinkView connect( NodeView a, NodeView b ) {
        if ( a == null || b == null || a == b ) {
            return null;
        }
        for ( LinkView l : links ) {
            if ( l.source == a && l.target == b ) {
                return l;
            }
        }
        LinkView l = new LinkView( a, b );
        links.add( l );
        linksLayer.getChildren().add( l );
        return l;
    }

    public List<NodeView> getNodes() {
        return Collections.unmodifiableList( nodes );
    }

    public List<LinkView> getLinks() {
        return Collections.unmodifiableList( links );
    }

    public List<GroupView> getGroups() {
        return Collections.unmodifiableList( groups );
    }

    public void clear() {
        commitActiveEditors( false );
        clearSelection();
        for ( LinkView l : links ) {
            l.dispose();
        }
        nodes.clear();
        links.clear();
        groups.clear();
        nodesLayer.getChildren().clear();
        linksLayer.getChildren().clear();
        groupsLayer.getChildren().clear();
    }

    public void setSnapToGrid( boolean v ) {
        snapToGrid = v;
        scheduleSave();
    }

    public boolean isSnapToGrid() {
        return snapToGrid;
    }

    public void setShowGrid( boolean v ) {
        showGrid = v;
        drawGrid();
        scheduleSave();
    }

    public boolean isShowGrid() {
        return showGrid;
    }

    public void setGridSize( double size ) {
        gridSize = Math.max( 4, size );
        drawGrid();
    }

    public double getGridSize() {
        return gridSize;
    }

    public void fitView() {
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for ( NodeView n : nodes ) {
            minX = Math.min( minX, n.getLayoutX() );
            minY = Math.min( minY, n.getLayoutY() );
            maxX = Math.max( maxX, n.getLayoutX() + n.getWidth() );
            maxY = Math.max( maxY, n.getLayoutY() + n.getHeight() );
        }
        for ( GroupView g : groups ) {
            minX = Math.min( minX, g.getLayoutX() );
            minY = Math.min( minY, g.getLayoutY() );
            maxX = Math.max( maxX, g.getLayoutX() + g.getWidth() );
            maxY = Math.max( maxY, g.getLayoutY() + g.getHeight() );
        }
        double cw = canvasPane.getWidth();
        double ch = canvasPane.getHeight();
        if ( nodes.isEmpty() || cw <= 0 || ch <= 0 ) {
            scale = 1;
            tx = 0;
            ty = 0;
            applyView();
            return;
        }
        double margin = 60, bw = Math.max( 1, maxX - minX ), bh = Math.max( 1, maxY - minY );
        double s = Math.min( ( cw - 2 * margin ) / bw, ( ch - 2 * margin ) / bh );
        scale = clamp( s, MIN_SCALE, 1.5 );
        tx = cw / 2 - ( minX + bw / 2 ) * scale;
        ty = ch / 2 - ( minY + bh / 2 ) * scale;
        applyView();
    }

    // =================================================================== viewport
    private void applyView() {
        view.setToTransform( scale, 0, tx, 0, scale, ty );
        drawGrid();
    }

    private Point2D toWorld( double sceneX, double sceneY ) {
        Point2D p = world.sceneToLocal( sceneX, sceneY );
        return p != null ? p : Point2D.ZERO;
    }

    private Point2D toWorldFromCanvas( double localX, double localY ) {
        Point2D scenePt = canvasPane.localToScene( localX, localY );
        return scenePt != null ? toWorld( scenePt.getX(), scenePt.getY() ) : Point2D.ZERO;
    }

    private void onScroll( ScrollEvent e ) {
        if ( e.getDeltaY() == 0 ) {
            return;
        }
        Point2D m = canvasPane.sceneToLocal( e.getSceneX(), e.getSceneY() );
        double s2 = clamp( scale * Math.exp( e.getDeltaY() * 0.0016 ), MIN_SCALE, MAX_SCALE );
        double k = s2 / scale;
        tx = m.getX() - ( m.getX() - tx ) * k;
        ty = m.getY() - ( m.getY() - ty ) * k;
        scale = s2;
        applyView();
        scheduleSave();
        e.consume();
    }

    // =================================================================== mouse handling
    private static <T> T ancestor( Object target, Class<T> type ) {
        Node n = target instanceof Node ? (Node) target : null;
        while ( n != null ) {
            if ( type.isInstance( n ) ) {
                return type.cast( n );
            }
            n = n.getParent();
        }
        return null;
    }

    private void onPressed( MouseEvent e ) {
        if ( menu != null ) {
            menu.hide();
            menu = null;
        }
        mode = Mode.NONE;
        if ( ancestor( e.getTarget(), TextInputControl.class ) != null ) {
            return;
        }
        commitActiveEditors( true );
        win32Bridge.toForeground();
        canvasPane.requestFocus();

        pressSceneX = lastSceneX = e.getSceneX();
        pressSceneY = lastSceneY = e.getSceneY();
        lastWorld = toWorld( e.getSceneX(), e.getSceneY() );
        pressWorld = lastWorld;
        dragged = false;
        pressNode = null;
        pressLink = null;
        pressGroup = null;
        pressHandle = null;
        pendingDragSnapshot = null;

        Handle h = ancestor( e.getTarget(), Handle.class );
        NodeView nv = ancestor( e.getTarget(), NodeView.class );
        LinkView lv = ancestor( e.getTarget(), LinkView.class );
        GroupView gv = ancestor( e.getTarget(), GroupView.class );

        if ( e.getButton() == MouseButton.MIDDLE ) {
            panFromMiddle = true;
            mode = Mode.PAN;
            canvasPane.setCursor( Cursor.CLOSED_HAND );
        }
        else if ( e.getButton() == MouseButton.PRIMARY ) {
            panFromMiddle = false;
            if ( h != null ) {
                selectLink( h.link );
                pressHandle = h;
                if ( e.getClickCount() == 2 ) {
                    pushUndoSnapshot();
                    h.link.removeVertex( h.vertex );
                    scheduleSave();
                }
                else {
                    pendingDragSnapshot = captureSnapshot();
                    mode = Mode.VERTEX;
                    vertexStart = h.vertex.pt();
                }
            }
            else if ( nv != null ) {
                pressNode = nv;
                if ( e.isControlDown() || e.isShortcutDown() ) {
                    toggle( nv );
                }
                else if ( !selNodes.contains( nv ) || selLink != null || selGroup != null ) {
                    selectOnly( nv );
                }
                nv.toFront();
                if ( e.getClickCount() == 2 ) {
                    nv.startEdit();
                }
                else {
                    pendingDragSnapshot = captureSnapshot();
                    mode = Mode.MOVE;
                    recordStarts( selNodes );
                }
            }
            else if ( lv != null ) {
                selectLink( lv );
                if ( e.getClickCount() == 2 ) {
                    insertNodeOnLink( lv, lastWorld );
                }
            }
            else if ( gv != null ) {
                selectGroup( gv );
                pressGroup = gv;
                if ( e.getClickCount() == 2 ) {
                    gv.editTitle();
                }
                else {
                    pendingDragSnapshot = captureSnapshot();
                    mode = Mode.MOVE_GROUP;
                    recordStarts( gv.members );
                }
            }
            else {
                if ( e.getClickCount() == 2 ) {
                    createNodeAtWorld( lastWorld, true );
                }
                else {
                    mode = Mode.PAN;
                    canvasPane.setCursor( Cursor.CLOSED_HAND );
                }
            }
        }
        else if ( e.getButton() == MouseButton.SECONDARY ) {
            panFromMiddle = false;
            pressNode = nv;
            pressLink = lv;
            pressGroup = gv;
            pressHandle = h;
            mode = nv != null ? Mode.LINK : Mode.RUBBER;
        }
    }

    private void onDragged( MouseEvent e ) {
        if ( mode == Mode.NONE ) {
            return;
        }
        if ( !dragged && Math.hypot( e.getSceneX() - pressSceneX, e.getSceneY() - pressSceneY ) < DRAG_THRESHOLD ) {
            return;
        }
        dragged = true;

        Point2D w = toWorld( e.getSceneX(), e.getSceneY() );
        switch ( mode ) {
            case PAN -> {
                tx += e.getSceneX() - lastSceneX;
                ty += e.getSceneY() - lastSceneY;
                applyView();
            }
            case MOVE, MOVE_GROUP -> dragNodes( w );
            case VERTEX -> {
                pressHandle.vertex.x = snap( vertexStart.getX() + w.getX() - pressWorld.getX() );
                pressHandle.vertex.y = snap( vertexStart.getY() + w.getY() - pressWorld.getY() );
                pressHandle.link.update();
            }
            case LINK -> updatePreview( w );
            case RUBBER -> updateRubber( e );
            default -> { }
        }
        if ( mode != Mode.PAN ) {
            lastWorld = w;
        }
        lastSceneX = e.getSceneX();
        lastSceneY = e.getSceneY();
    }

    private void onReleased( MouseEvent e ) {
        Mode m = mode;
        mode = Mode.NONE;
        canvasPane.setCursor( Cursor.DEFAULT );
        Point2D w = toWorld( e.getSceneX(), e.getSceneY() );

        switch ( m ) {
            case PAN -> {
                if ( !dragged && !panFromMiddle ) {
                    clearSelection();
                }
                else if ( dragged ) {
                    scheduleSave();
                }
                panFromMiddle = false;
            }
            case RUBBER -> {
                if ( !dragged ) {
                    showOtherMenu( e, w );
                }
                finishRubber( e );
            }
            case MOVE -> {
                if ( dragged && pendingDragSnapshot != null ) {
                    pushSnapshot( pendingDragSnapshot );
                    scheduleSave();
                }
                else if ( !dragged && pressNode != null && selNodes.size() > 1 && !e.isControlDown() && !e.isShortcutDown() ) {
                    selectOnly( pressNode );
                }
            }
            case MOVE_GROUP, VERTEX -> {
                if ( dragged && pendingDragSnapshot != null ) {
                    pushSnapshot( pendingDragSnapshot );
                    scheduleSave();
                }
            }
            case LINK -> {
                if ( dragged ) {
                    finishLink( w );
                }
                else {
                    showNodeMenu( pressNode, e );
                }
            }
            default -> { }
        }
        pendingDragSnapshot = null;
    }

    // ------------------------------------------------------------------ node / link helpers
    private NodeView createNodeAtWorld( Point2D w, boolean startEditing ) {
        pushUndoSnapshot();
        NodeView n = addNode( "Node", lastNodeColor != null ? lastNodeColor : DEFAULT_COLOR, w.getX(), w.getY() );
        n.setLayoutX( w.getX() - n.getWidth() / 2 );
        n.setLayoutY( w.getY() - n.getHeight() / 2 );
        selectOnly( n );
        scheduleSave();
        if ( startEditing ) {
            Platform.runLater( n::startEdit );
        }
        return n;
    }

    private void insertNodeOnLink( LinkView lv, Point2D worldPt ) {
        if ( lv == null ) {
            return;
        }
        pushUndoSnapshot();
        NodeView src = lv.source;
        NodeView dst = lv.target;
        Color color = src.getColor();
        Point2D q = lv.routed.size() >= 2 ? closestPoint( worldPt, lv.routed ) : worldPt;
        int splitIdx = lv.closestSegmentIndex( q );

        List<Vertex> beforeVerts = new ArrayList<>();
        List<Vertex> afterVerts = new ArrayList<>();
        for ( int i = 0; i < lv.vertices.size(); i++ ) {
            Vertex v = lv.vertices.get( i );
            Vertex copy = new Vertex( v.x, v.y );
            if ( i < splitIdx ) {
                beforeVerts.add( copy );
            }
            else {
                afterVerts.add( copy );
            }
        }

        removeLink( lv );

        NodeView mid = addNode( "Node", color, q.getX(), q.getY() );
        mid.setLayoutX( q.getX() - mid.getWidth() / 2 );
        mid.setLayoutY( q.getY() - mid.getHeight() / 2 );

        LinkView l1 = connect( src, mid );
        if ( l1 != null && !beforeVerts.isEmpty() ) {
            l1.setVertices( beforeVerts );
        }
        LinkView l2 = connect( mid, dst );
        if ( l2 != null && !afterVerts.isEmpty() ) {
            l2.setVertices( afterVerts );
        }

        selectOnly( mid );
        scheduleSave();
        Platform.runLater( mid::startEdit );
    }

    // ------------------------------------------------------------------ rubber band
    private void updateRubber( MouseEvent e ) {
        Point2D a = canvasPane.sceneToLocal( pressSceneX, pressSceneY );
        Point2D b = canvasPane.sceneToLocal( e.getSceneX(), e.getSceneY() );
        rubber.setX( Math.min( a.getX(), b.getX() ) );
        rubber.setY( Math.min( a.getY(), b.getY() ) );
        rubber.setWidth( Math.abs( a.getX() - b.getX() ) );
        rubber.setHeight( Math.abs( a.getY() - b.getY() ) );
        rubber.setVisible( true );
    }

    private void finishRubber( MouseEvent e ) {
        rubber.setVisible( false );
        if ( !dragged ) {
            clearSelection();
            return;
        }
        Point2D a = toWorld( pressSceneX, pressSceneY ), b = toWorld( e.getSceneX(), e.getSceneY() );
        Bounds sel = new BoundingBox(
                Math.min( a.getX(), b.getX() ), Math.min( a.getY(), b.getY() ),
                Math.abs( a.getX() - b.getX() ), Math.abs( a.getY() - b.getY() )
        );
        if ( !e.isControlDown() && !e.isShortcutDown() ) {
            clearSelection();
        }
        else if ( selLink != null || selGroup != null ) {
            clearSelection();
        }
        for ( NodeView n : nodes ) {
            if ( sel.intersects( n.bounds() ) && selNodes.add( n ) ) {
                n.setSelected( true );
            }
        }
    }

    // ------------------------------------------------------------------ linking (right drag)
    private void updatePreview( Point2D w ) {
        NodeView src = pressNode;
        NodeView t = nodeAt( w, src );
        if ( t != hoverTarget ) {
            if ( hoverTarget != null ) {
                hoverTarget.setHighlight( false );
            }
            hoverTarget = t;
            if ( t != null ) {
                t.setHighlight( true );
            }
        }
        if ( t == null && src.bounds().contains( w ) ) {
            preview.setVisible( false );
            return;
        }
        Bounds to = t != null ? t.bounds() : pointBounds( w );
        preview.getElements().setAll( pipeElements( route( src.bounds(), to ) ) );
        preview.setStroke( src.getColor() );
        preview.setVisible( true );
    }

    private void finishLink( Point2D w ) {
        preview.setVisible( false );
        if ( hoverTarget != null ) {
            hoverTarget.setHighlight( false );
            hoverTarget = null;
        }
        NodeView src = pressNode;
        NodeView over = nodeAt( w, null );
        if ( over == src ) {
            return;
        }
        if ( over != null ) {
            for ( LinkView l : links ) {
                if ( l.source == src && l.target == over ) {
                    return;
                }
            }
            pushUndoSnapshot();
            connect( src, over );
            scheduleSave();
            return;
        }

        pushUndoSnapshot();
        NodeView n = addNode( src.getText(), src.getColor(), 0, 0 );
        n.setLayoutX( w.getX() - n.getWidth() / 2 );
        n.setLayoutY( w.getY() - n.getHeight() / 2 );
        connect( src, n );
        selectOnly( n );
        scheduleSave();
    }

    private NodeView nodeAt( Point2D w, NodeView exclude ) {
        List<Node> kids = nodesLayer.getChildren();
        for ( int i = kids.size() - 1; i >= 0; i-- ) {
            if ( kids.get( i ) instanceof NodeView n && n != exclude && n.bounds().contains( w ) ) {
                return n;
            }
        }
        return null;
    }

    // =================================================================== keyboard shortcuts
    private void onKey( KeyEvent e ) {
        if ( e.getTarget() instanceof TextInputControl || activeNodeEditor != null || activeGroupEditor != null ) {
            return;
        }
        if ( e.isShortcutDown() ) {
            switch ( e.getCode() ) {
                case Z -> {
                    if ( e.isShiftDown() ) {
                        redo();
                    }
                    else {
                        undo();
                    }
                    e.consume();
                    return;
                }
                case Y -> {
                    redo();
                    e.consume();
                    return;
                }
                case S -> {
                    saveDiagramDialog( null );
                    e.consume();
                    return;
                }
                case O -> {
                    openDiagramDialog( null );
                    e.consume();
                    return;
                }
                case N -> {
                    confirmClearDiagram();
                    e.consume();
                    return;
                }
                case A -> {
                    clearSelection();
                    for ( NodeView n : nodes ) {
                        selNodes.add( n );
                        n.setSelected( true );
                    }
                    e.consume();
                    return;
                }
                case G -> {
                    if ( e.isShiftDown() ) {
                        ungroupSelection();
                    }
                    else {
                        groupSelection();
                    }
                    e.consume();
                    return;
                }
                default -> { }
            }
        }

        switch ( e.getCode() ) {
            case DELETE, BACK_SPACE -> {
                deleteSelection();
                e.consume();
            }
            case G -> {
                if ( e.isAltDown() ) {
                    ungroupSelection();
                }
                else {
                    groupSelection();
                }
                e.consume();
            }
            case ESCAPE -> {
                clearSelection();
                e.consume();
            }
            case HOME -> {
                fitView();
                e.consume();
            }
            case F2 -> {
                if ( selNodes.size() == 1 ) {
                    selNodes.iterator().next().startEdit();
                    e.consume();
                }
                else if ( selGroup != null ) {
                    selGroup.editTitle();
                    e.consume();
                }
            }
            default -> { }
        }
    }

    // =================================================================== selection
    private void clearSelection() {
        for ( NodeView n : selNodes ) {
            n.setSelected( false );
        }
        selNodes.clear();
        if ( selLink != null ) {
            selLink.setSelected( false );
            selLink = null;
        }
        if ( selGroup != null ) {
            selGroup.setSelected( false );
            selGroup = null;
        }
    }

    private void selectOnly( NodeView n ) {
        clearSelection();
        selNodes.add( n );
        n.setSelected( true );
    }

    private void toggle( NodeView n ) {
        if ( selLink != null || selGroup != null ) {
            clearSelection();
        }
        if ( selNodes.remove( n ) ) {
            n.setSelected( false );
        }
        else {
            selNodes.add( n );
            n.setSelected( true );
        }
    }

    private void selectLink( LinkView l ) {
        clearSelection();
        selLink = l;
        l.setSelected( true );
        l.toFront();
    }

    private void selectGroup( GroupView g ) {
        clearSelection();
        selGroup = g;
        g.setSelected( true );
    }

    // =================================================================== deletion
    private void deleteSelection() {
        if ( selLink == null && selGroup == null && selNodes.isEmpty() ) {
            return;
        }
        pushUndoSnapshot();
        if ( selLink != null ) {
            LinkView l = selLink;
            clearSelection();
            removeLink( l );
            scheduleSave();
            return;
        }
        if ( selGroup != null ) {
            GroupView g = selGroup;
            clearSelection();
            ungroupInternal( g );
            scheduleSave();
            return;
        }
        for ( NodeView n : new ArrayList<>( selNodes ) ) {
            removeNode( n );
        }
        selNodes.clear();
        scheduleSave();
    }

    private void removeLink( LinkView l ) {
        l.dispose();
        links.remove( l );
        linksLayer.getChildren().remove( l );
        if ( selLink == l ) {
            selLink = null;
        }
    }

    private void removeNode( NodeView n ) {
        for ( LinkView l : new ArrayList<>( links ) ) {
            if ( l.source == n || l.target == n ) {
                removeLink( l );
            }
        }
        if ( n.group != null ) {
            detach( n );
        }
        selNodes.remove( n );
        nodes.remove( n );
        nodesLayer.getChildren().remove( n );
    }

    // =================================================================== grouping
    private void groupSelection() {
        if ( selNodes.isEmpty() ) {
            return;
        }
        pushUndoSnapshot();
        List<NodeView> sel = new ArrayList<>( selNodes );
        for ( NodeView n : sel ) {
            if ( n.group != null ) {
                detach( n );
            }
        }
        GroupView g = new GroupView( "Group" );
        groups.add( g );
        groupsLayer.getChildren().add( g );
        for ( NodeView n : sel ) {
            g.addMember( n );
        }
        selectGroup( g );
        scheduleSave();
        Platform.runLater( g::editTitle );
    }

    private void detach( NodeView n ) {
        GroupView g = n.group;
        g.removeMember( n );
        if ( g.members.isEmpty() ) {
            removeGroupView( g );
        }
    }

    private void removeGroupView( GroupView g ) {
        groups.remove( g );
        groupsLayer.getChildren().remove( g );
        if ( selGroup == g ) {
            selGroup = null;
        }
    }

    private void ungroup( GroupView g ) {
        pushUndoSnapshot();
        ungroupInternal( g );
        scheduleSave();
    }

    private void ungroupInternal( GroupView g ) {
        List<NodeView> members = new ArrayList<>( g.members );
        for ( NodeView n : members ) {
            g.removeMember( n );
        }
        removeGroupView( g );
        clearSelection();
        for ( NodeView n : members ) {
            selNodes.add( n );
            n.setSelected( true );
        }
    }

    private void ungroupSelection() {
        if ( selGroup != null ) {
            ungroup( selGroup );
            return;
        }
        Set<GroupView> gs = new LinkedHashSet<>();
        for ( NodeView n : selNodes ) {
            if ( n.group != null ) {
                gs.add( n.group );
            }
        }
        if ( gs.isEmpty() ) {
            return;
        }
        pushUndoSnapshot();
        List<NodeView> keep = new ArrayList<>( selNodes );
        for ( GroupView g : gs ) {
            ungroupInternal( g );
        }
        clearSelection();
        for ( NodeView n : keep ) {
            selNodes.add( n );
            n.setSelected( true );
        }
        scheduleSave();
    }

    // =================================================================== undo / redo
    private DiagramSnapshot captureSnapshot() {
        Map<NodeView, Integer> indexMap = new IdentityHashMap<>();
        List<NodeRecord> nodeRecords = new ArrayList<>( nodes.size() );
        for ( int i = 0; i < nodes.size(); i++ ) {
            NodeView n = nodes.get( i );
            indexMap.put( n, i );
            nodeRecords.add( new NodeRecord( n.getText(), hex( n.getColor() ), n.getLayoutX(), n.getLayoutY() ) );
        }
        List<LinkRecord> linkRecords = new ArrayList<>( links.size() );
        for ( LinkView l : links ) {
            Integer s = indexMap.get( l.source );
            Integer t = indexMap.get( l.target );
            if ( s != null && t != null ) {
                List<double[]> pts = new ArrayList<>( l.vertices.size() );
                for ( Vertex v : l.vertices ) {
                    pts.add( new double[]{v.x, v.y} );
                }
                linkRecords.add( new LinkRecord( s, t, pts ) );
            }
        }
        List<GroupRecord> groupRecords = new ArrayList<>( groups.size() );
        for ( GroupView g : groups ) {
            List<Integer> memberIndices = new ArrayList<>();
            for ( NodeView m : g.members ) {
                Integer idx = indexMap.get( m );
                if ( idx != null ) {
                    memberIndices.add( idx );
                }
            }
            if ( !memberIndices.isEmpty() ) {
                groupRecords.add( new GroupRecord( g.getTitle(), memberIndices, g.getColorHex() ) );
            }
        }
        return new DiagramSnapshot( nodeRecords, linkRecords, groupRecords, docBgHex );
    }

    private void restoreSnapshot( DiagramSnapshot snap ) {
        if ( snap == null ) {
            return;
        }
        isRestoring = true;
        try {
            clear();
            List<NodeView> created = new ArrayList<>( snap.nodes.size() );
            for ( NodeRecord nr : snap.nodes ) {
                NodeView nv = addNode( nr.text, Color.web( nr.colorHex ), nr.x, nr.y );
                created.add( nv );
            }
            for ( LinkRecord lr : snap.links ) {
                if ( lr.srcIdx >= 0 && lr.srcIdx < created.size()
                     && lr.dstIdx >= 0 && lr.dstIdx < created.size() ) {
                    LinkView lv = connect( created.get( lr.srcIdx ), created.get( lr.dstIdx ) );
                    if ( lv != null && lr.vertices != null && !lr.vertices.isEmpty() ) {
                        List<Vertex> vs = new ArrayList<>( lr.vertices.size() );
                        for ( double[] xy : lr.vertices ) {
                            vs.add( new Vertex( xy[ 0 ], xy[ 1 ] ) );
                        }
                        lv.setVertices( vs );
                    }
                }
            }
            for ( GroupRecord gr : snap.groups ) {
                GroupView gv = new GroupView( gr.title );
                gv.setColorHex( gr.colorHex );
                groups.add( gv );
                groupsLayer.getChildren().add( gv );
                for ( int idx : gr.members ) {
                    if ( idx >= 0 && idx < created.size() ) {
                        gv.addMember( created.get( idx ) );
                    }
                }
            }
            if ( snap.docBgHex != null ) {
                applyDocumentBackground( snap.docBgHex, false );
            }
        }
        finally {
            isRestoring = false;
        }
        updateUndoRedoState();
        scheduleSave();
    }

    private void pushUndoSnapshot() {
        if ( !isRestoring ) {
            pushSnapshot( captureSnapshot() );
        }
    }

    private void pushSnapshot( DiagramSnapshot snapshot ) {
        if ( snapshot == null || isRestoring ) {
            return;
        }
        undoStack.push( snapshot );
        while ( undoStack.size() > MAX_UNDO ) {
            undoStack.removeLast();
        }
        redoStack.clear();
        updateUndoRedoState();
    }

    public void undo() {
        if ( undoStack.isEmpty() ) {
            return;
        }
        commitActiveEditors( false );
        redoStack.push( captureSnapshot() );
        restoreSnapshot( undoStack.pop() );
    }

    public void redo() {
        if ( redoStack.isEmpty() ) {
            return;
        }
        commitActiveEditors( false );
        undoStack.push( captureSnapshot() );
        restoreSnapshot( redoStack.pop() );
    }

    private void updateUndoRedoState() {
        boolean noUndo = undoStack.isEmpty();
        boolean noRedo = redoStack.isEmpty();
        undoBtn.setDisable( noUndo );
        undoBtn.setOpacity( noUndo ? 0.45 : 1.0 );
        redoBtn.setDisable( noRedo );
        redoBtn.setOpacity( noRedo ? 0.45 : 1.0 );
    }

    // =================================================================== persistence (save / load / auto)
    private String serializeDiagram() {
        DiagramSnapshot snap = captureSnapshot();
        StringBuilder sb = new StringBuilder();
        sb.append( "VIEW\t" )
                .append( scale ).append( '\t' )
                .append( tx ).append( '\t' )
                .append( ty ).append( '\t' )
                .append( snapToGrid ).append( '\t' )
                .append( showGrid ).append( '\t' )
                .append( docBgHex ).append( '\n' );

        for ( int i = 0; i < snap.nodes.size(); i++ ) {
            NodeRecord nr = snap.nodes.get( i );
            String b64 = Base64.getEncoder().encodeToString( ( nr.text == null ? "" : nr.text ).getBytes( StandardCharsets.UTF_8 ) );
            sb.append( "NODE\t" )
                    .append( i ).append( '\t' )
                    .append( nr.x ).append( '\t' )
                    .append( nr.y ).append( '\t' )
                    .append( nr.colorHex ).append( '\t' )
                    .append( b64 ).append( '\n' );
        }
        for ( LinkRecord lr : snap.links ) {
            sb.append( "LINK\t" )
                    .append( lr.srcIdx ).append( '\t' )
                    .append( lr.dstIdx );
            if ( lr.vertices != null && !lr.vertices.isEmpty() ) {
                sb.append( '\t' );
                for ( int i = 0; i < lr.vertices.size(); i++ ) {
                    if ( i > 0 ) {
                        sb.append( ';' );
                    }
                    double[] pt = lr.vertices.get( i );
                    sb.append( pt[ 0 ] ).append( ',' ).append( pt[ 1 ] );
                }
            }
            sb.append( '\n' );
        }
        for ( GroupRecord gr : snap.groups ) {
            String titleB64 = Base64.getEncoder().encodeToString( ( gr.title == null ? "" : gr.title ).getBytes( StandardCharsets.UTF_8 ) );
            sb.append( "GROUP\t" ).append( titleB64 ).append( '\t' );
            for ( int i = 0; i < gr.members.size(); i++ ) {
                if ( i > 0 ) {
                    sb.append( ',' );
                }
                sb.append( gr.members.get( i ) );
            }
            sb.append( '\t' ).append( gr.colorHex == null ? "" : gr.colorHex );
            sb.append( '\n' );
        }
        return sb.toString();
    }

    private void deserializeDiagram( String content, boolean recordUndo ) {
        if ( content == null ) {
            return;
        }
        List<NodeRecord> loadedNodes = new ArrayList<>();
        List<LinkRecord> loadedLinks = new ArrayList<>();
        List<GroupRecord> loadedGroups = new ArrayList<>();
        double loadedScale = 1, loadedTx = 0, loadedTy = 0;
        boolean loadedSnap = snapToGrid, loadedGrid = showGrid;
        String loadedBg = DEFAULT_DOC_BG;
        boolean hasView = false;

        for ( String line : content.split( "\\R" ) ) {
            if ( line.isBlank() ) {
                continue;
            }
            String[] p = line.split( "\t", -1 );
            switch ( p[ 0 ] ) {
                case "VIEW" -> {
                    if ( p.length >= 6 ) {
                        loadedScale = clamp( Double.parseDouble( p[ 1 ] ), MIN_SCALE, MAX_SCALE );
                        loadedTx = Double.parseDouble( p[ 2 ] );
                        loadedTy = Double.parseDouble( p[ 3 ] );
                        loadedSnap = Boolean.parseBoolean( p[ 4 ] );
                        loadedGrid = Boolean.parseBoolean( p[ 5 ] );
                        loadedBg = p.length >= 7 ? p[ 6 ].trim() : "";
                        hasView = true;
                    }
                }
                case "NODE" -> {
                    if ( p.length >= 6 ) {
                        double x = Double.parseDouble( p[ 2 ] );
                        double y = Double.parseDouble( p[ 3 ] );
                        String hex = p[ 4 ];
                        String text = new String( Base64.getDecoder().decode( p[ 5 ] ), StandardCharsets.UTF_8 );
                        loadedNodes.add( new NodeRecord( text, hex, x, y ) );
                    }
                }
                case "LINK" -> {
                    if ( p.length >= 3 ) {
                        int s = Integer.parseInt( p[ 1 ] );
                        int t = Integer.parseInt( p[ 2 ] );
                        List<double[]> pts = new ArrayList<>();
                        if ( p.length >= 4 && !p[ 3 ].isBlank() ) {
                            for ( String pair : p[ 3 ].split( ";" ) ) {
                                String[] xy = pair.split( "," );
                                if ( xy.length == 2 ) {
                                    pts.add( new double[]{Double.parseDouble( xy[ 0 ] ), Double.parseDouble( xy[ 1 ] )} );
                                }
                            }
                        }
                        loadedLinks.add( new LinkRecord( s, t, pts ) );
                    }
                }
                case "GROUP" -> {
                    if ( p.length >= 3 ) {
                        String title = new String( Base64.getDecoder().decode( p[ 1 ] ), StandardCharsets.UTF_8 );
                        List<Integer> members = new ArrayList<>();
                        if ( !p[ 2 ].isBlank() ) {
                            for ( String idStr : p[ 2 ].split( "," ) ) {
                                members.add( Integer.parseInt( idStr.trim() ) );
                            }
                        }
                        String groupColor = p.length >= 4 ? p[ 3 ].trim() : "";
                        loadedGroups.add( new GroupRecord( title, members, groupColor ) );
                    }
                }
                default -> { }
            }
        }

        if ( recordUndo ) {
            pushUndoSnapshot();
        }
        else {
            undoStack.clear();
            redoStack.clear();
        }

        restoreSnapshot( new DiagramSnapshot( loadedNodes, loadedLinks, loadedGroups, hasView ? loadedBg : docBgHex ) );
        if ( hasView ) {
            this.scale = loadedScale;
            this.tx = loadedTx;
            this.ty = loadedTy;
            this.snapToGrid = loadedSnap;
            this.showGrid = loadedGrid;
            applyDocumentBackground( loadedBg, false );
            applyView();
        }
    }

    private void scheduleSave() {
        if ( !isRestoring ) {
            saveDebounce.playFromStart();
        }
    }

    public void saveStateNow() {
        saveDebounce.stop();
        try {
            if ( autoSavePath.getParent() != null ) {
                Files.createDirectories( autoSavePath.getParent() );
            }
            Files.writeString( autoSavePath, serializeDiagram(), StandardCharsets.UTF_8 );
        }
        catch ( IOException e ) {
            e.printStackTrace();
        }
    }

    private void loadSavedDiagram() {
        if ( !Files.exists( autoSavePath ) ) {
            loadWelcomeDiagram();
            return;
        }
        try {
            if ( Files.size( autoSavePath ) > MAX_DIAGRAM_BYTES ) {
                return;
            }
            String raw = Files.readString( autoSavePath, StandardCharsets.UTF_8 );
            deserializeDiagram( raw, false );
        }
        catch ( Exception e ) {
            e.printStackTrace();
        }
    }

    private void loadWelcomeDiagram() {
        String raw = readWelcomeResource( "/welcome/diagram_doc.dat" );
        if ( raw == null ) {
            raw = readWelcomeResource( "/welcome/diagram.tcdiag" );
        }
        if ( raw == null || raw.isBlank() ) {
            raw = """
                  VIEW\t0.92\t28.0\t46.0\ttrue\ttrue\t#f8f4ead8
                  NODE\t0\t60.0\t150.0\t#4C8DFF\tSWRlYSBvciBUYXNrClN0YXJ0IGluIFR5cGUgJiBDb21tYW5k
                  NODE\t1\t290.0\t40.0\t#00E5FF\tU1NWIFZpc3VhbCBOb3RlcwpDYXB0dXJlLCBhcnJvd3MgJiBhcmVhcw==
                  NODE\t2\t290.0\t150.0\t#FFE0B2\tTm90ZVBhZCBEcmFmdApTdHlsZWQgbm90ZXMgJiBjaGVja2xpc3Rz
                  NODE\t3\t290.0\t260.0\t#B39DDB\tRGlhZ3JhbSBFZGl0b3IKRmxvd3MsIGdyb3VwcyAmIGxpbmtz
                  NODE\t4\t545.0\t95.0\t#F5A524\tQ29tbWFuZCBCYXIKVGV4dCwgc2hvcnRjdXRzICYgYnJpZGdlcw==
                  NODE\t5\t545.0\t215.0\t#2ECC9A\tU2hhcmUgJiBTaGlwCkV4cG9ydCBQTkcgb3Igc2F2ZSBkb2Nz
                  LINK\t0\t1
                  LINK\t0\t2
                  LINK\t0\t3
                  LINK\t1\t4
                  LINK\t2\t4
                  LINK\t2\t5
                  LINK\t3\t5
                  GROUP\tV29ya3NwYWNlIFRvb2xz\t1,2,3\t#4C8DFF
                  GROUP\tRGVsaXZlciAmIEF1dG9tYXRl\t4,5\t#2ECC9A
                  """;
        }
        try {
            deserializeDiagram( raw, false );
        }
        catch ( Exception e ) {
            e.printStackTrace();
        }
    }

    private static String readWelcomeResource( String path ) {
        try ( InputStream in = DiagramEditor.class.getResourceAsStream( path ) ) {
            if ( in == null ) {
                return null;
            }
            return new String( in.readAllBytes(), StandardCharsets.UTF_8 );
        }
        catch ( IOException ignored ) {
            return null;
        }
    }

    private void saveDiagramDialog( MouseEvent e ) {
        Point2D pt = e != null
                     ? globalPane.sceneToLocal( e.getSceneX(), e.getSceneY() )
                     : new Point2D( getLayoutX() + 40, getLayoutY() + 40 );
        fileDialog.showSave(
                pt, lastDialogDir, "diagram", file -> {
                lastDialogDir = file.getParentFile();
                try {
                    Files.writeString( file.toPath(), serializeDiagram(), StandardCharsets.UTF_8 );
                    currentFile = file;
                    updateHeaderTooltip();
                }
                catch ( IOException ex ) {
                    ex.printStackTrace();
                }
                }, new FileChooser.ExtensionFilter( "Type & Command Diagram (*.tcdiag)", "*.tcdiag" )
        );
    }

    private void openDiagramDialog( MouseEvent e ) {
        Point2D pt = e != null
                     ? globalPane.sceneToLocal( e.getSceneX(), e.getSceneY() )
                     : new Point2D( getLayoutX() + 40, getLayoutY() + 40 );
        fileDialog.showOpen(
                pt, lastDialogDir, file -> {
                lastDialogDir = file.getParentFile();
                try {
                    if ( Files.size( file.toPath() ) > MAX_DIAGRAM_BYTES ) {
                        Alert alert = Utils.styleAlert(
                                new Alert( Alert.AlertType.WARNING ),
                                getScene() != null ? getScene().getWindow() : null
                        );
                        alert.setTitle( "File Too Large" );
                        alert.setHeaderText( "Cannot open \"" + file.getName() + "\"" );
                        alert.setContentText( "Diagram files larger than 10 MB are not supported." );
                        alert.showAndWait();
                        return;
                    }
                    String raw = Files.readString( file.toPath(), StandardCharsets.UTF_8 );
                    deserializeDiagram( raw, true );
                    currentFile = file;
                    updateHeaderTooltip();
                    fitView();
                    scheduleSave();
                }
                catch ( Exception ex ) {
                    ex.printStackTrace();
                }
                }, new FileChooser.ExtensionFilter( "Type & Command Diagram", "*.tcdiag", "*.cbdiag" )
        );
    }

    private void confirmClearDiagram() {
        if ( nodes.isEmpty() && groups.isEmpty() ) {
            return;
        }
        Window owner = getScene() != null ? getScene().getWindow() : null;
        Alert alert = Utils.styleAlert( new Alert( Alert.AlertType.CONFIRMATION ), owner );
        alert.setTitle( "New Diagram" );
        alert.setHeaderText( "Start a new diagram?" );
        alert.setContentText( "You can undo this action with Ctrl+Z." );
        ButtonType yes = new ButtonType( "New", ButtonBar.ButtonData.YES );
        alert.getButtonTypes().setAll( yes, ButtonType.CANCEL );
        alert.showAndWait().ifPresent( response -> {
        if ( response == yes ) {
            pushUndoSnapshot();
            clear();
            currentFile = null;
            updateHeaderTooltip();
            scheduleSave();
        }
        } );
    }

    // =================================================================== context menus
    private ContextMenu createContextMenu() {
        ContextMenu m = new ContextMenu();
        m.getStyleClass().add( "kb-context-menu" );
        return m;
    }

    private void showMenu( ContextMenu m, MouseEvent e ) {
        menu = m;
        m.show( canvasPane, e.getScreenX(), e.getScreenY() );
    }

    private void showNodeMenu( NodeView nv, MouseEvent e ) {
        if ( !selNodes.contains( nv ) || selLink != null || selGroup != null ) {
            selectOnly( nv );
        }
        ContextMenu m = createContextMenu();

        MenuItem edit = new MenuItem( "Edit text  (F2)" );
        edit.setOnAction( a -> nv.startEdit() );

        Menu colorMenu = new Menu( "Color" );
        CustomMenuItem swatches = new CustomMenuItem( buildColorGrid( c -> applyColor( c ), m ), false );
        MenuItem custom = new MenuItem( "More Colors" );
        double sx = e.getSceneX();
        double sy = e.getSceneY();
        custom.setOnAction( a -> chooseCustomColor( nv.getColor(), sx, sy ) );
        colorMenu.getItems().addAll( swatches, new SeparatorMenuItem(), custom );

        MenuItem group = new MenuItem( "Group selected  (Ctrl+G)" );
        group.setOnAction( a -> groupSelection() );
        MenuItem ungroup = new MenuItem( "Ungroup  (Alt+G)" );
        ungroup.setDisable( nv.group == null );
        ungroup.setOnAction( a -> ungroupSelection() );
        MenuItem del = new MenuItem( "Delete  (Del)" );
        del.setOnAction( a -> deleteSelection() );

        m.getItems().addAll(
                edit, colorMenu, new SeparatorMenuItem(),
                group, ungroup, new SeparatorMenuItem(), del
        );
        showMenu( m, e );
    }

    private void showOtherMenu( MouseEvent e, Point2D w ) {
        ContextMenu m = createContextMenu();
        if ( pressHandle != null ) {
            LinkView l = pressHandle.link;
            Vertex v = pressHandle.vertex;
            selectLink( l );
            MenuItem rm = new MenuItem( "Remove vertex" );
            rm.setOnAction( a -> {
            pushUndoSnapshot();
            l.removeVertex( v );
            scheduleSave();
            } );
            MenuItem del = new MenuItem( "Delete link" );
            del.setOnAction( a -> {
            pushUndoSnapshot();
            clearSelection();
            removeLink( l );
            scheduleSave();
            } );
            m.getItems().addAll( rm, del );
        }
        else if ( pressLink != null ) {
            LinkView l = pressLink;
            selectLink( l );
            MenuItem insertNode = new MenuItem( "Insert Node" );
            insertNode.setOnAction( a -> insertNodeOnLink( l, w ) );
            MenuItem addVertex = new MenuItem( "Add vertex here" );
            addVertex.setOnAction( a -> {
            pushUndoSnapshot();
            l.addVertexAt( w );
            scheduleSave();
            } );
            MenuItem del = new MenuItem( "Delete link" );
            del.setOnAction( a -> {
            pushUndoSnapshot();
            clearSelection();
            removeLink( l );
            scheduleSave();
            } );
            m.getItems().addAll( insertNode, addVertex, new SeparatorMenuItem(), del );
        }
        else if ( pressGroup != null ) {
            GroupView g = pressGroup;
            selectGroup( g );
            MenuItem title = new MenuItem( "Edit title" );
            title.setOnAction( a -> g.editTitle() );

            Menu colorMenu = new Menu( "Background color" );
            CustomMenuItem swatches = new CustomMenuItem( buildColorGrid( c -> applyGroupColor( g, hex( c ) ), m ), false );
            MenuItem custom = new MenuItem( "More Colors" );
            double sx = e.getSceneX();
            double sy = e.getSceneY();
            custom.setOnAction( a -> chooseCustomGroupColor( g, sx, sy ) );
            MenuItem reset = new MenuItem( "Default" );
            reset.setDisable( g.getColorHex().isEmpty() );
            reset.setOnAction( a -> applyGroupColor( g, "" ) );
            colorMenu.getItems().addAll( swatches, new SeparatorMenuItem(), custom, reset );

            MenuItem un = new MenuItem( "Ungroup" );
            un.setOnAction( a -> ungroup( g ) );
            m.getItems().addAll( title, colorMenu, new SeparatorMenuItem(), un );
        }
        else {
            MenuItem add = new MenuItem( "Add Node" );
            add.setOnAction( a -> createNodeAtWorld( w, true ) );
            m.getItems().add( add );
        }
        showMenu( m, e );
    }

    private GridPane buildColorGrid( Consumer<Color> onPick, ContextMenu ownerMenu ) {
        GridPane grid = new GridPane();
        grid.setHgap( 6 );
        grid.setVgap( 6 );
        grid.setPadding( new Insets( 6, 8, 6, 8 ) );
        for ( int i = 0; i < PALETTE.length; i++ ) {
            Color c = PALETTE[ i ];
            Rectangle r = new Rectangle( 22, 22, c );
            r.setArcWidth( 6 );
            r.setArcHeight( 6 );
            double lum = 0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue();
            r.setStroke( lum > 0.72 ? Color.rgb( 0, 0, 0, 0.35 ) : Color.rgb( 255, 255, 255, 0.48 ) );
            r.setCursor( Cursor.HAND );
            r.setOnMouseClicked( ev -> {
            onPick.accept( c );
            ownerMenu.hide();
            ev.consume();
            } );
            grid.add( r, i % PALETTE_COLS, i / PALETTE_COLS );
        }
        return grid;
    }

    private void applyColor( Color c ) {
        if ( c == null || selNodes.isEmpty() ) {
            return;
        }
        pushUndoSnapshot();
        lastNodeColor = c;
        for ( NodeView n : selNodes ) {
            n.setColor( c );
        }
        scheduleSave();
    }

    private void applyGroupColor( GroupView g, String colorHex ) {
        if ( g == null ) {
            return;
        }
        String normalized = colorHex == null ? "" : colorHex.trim();
        if ( Objects.equals( g.getColorHex(), normalized ) ) {
            return;
        }
        pushUndoSnapshot();
        g.setColorHex( normalized );
        scheduleSave();
    }

    private void chooseCustomGroupColor( GroupView g, double sceneX, double sceneY ) {
        if ( g == null ) {
            return;
        }
        String originalHex = g.getColorHex();
        Color initial = Color.web( "#2b3242" );
        if ( !originalHex.isEmpty() ) {
            try {
                initial = Color.web( originalHex );
            }
            catch ( Exception ignored ) { }
        }
        Utils.showColorPickerPopup( this, sceneX, sceneY, initial, c -> {
        String nextHex = hex( c );
        if ( !Objects.equals( g.getColorHex(), nextHex ) ) {
            pushUndoSnapshot();
            g.setColorHex( nextHex );
            scheduleSave();
        }
        } );
    }

    private void chooseCustomColor( Color initial, double sceneX, double sceneY ) {
        if ( selNodes.isEmpty() ) {
            return;
        }
        List<NodeView> targets = new ArrayList<>( selNodes );
        Utils.showColorPickerPopup( this, sceneX, sceneY, initial, c -> {
        boolean changed = false;
        for ( NodeView n : targets ) {
            if ( !Objects.equals( n.getColor(), c ) ) {
                changed = true;
                break;
            }
        }
        if ( changed ) {
            pushUndoSnapshot();
            lastNodeColor = c;
            for ( NodeView n : targets ) {
                n.setColor( c );
            }
            scheduleSave();
        }
        } );
    }

    // =================================================================== geometry helpers
    private static double clamp( double v, double lo, double hi ) {
        return Math.max( lo, Math.min( hi, v ) );
    }

    private static String hex( Color c ) {
        return String.format(
                "#%02X%02X%02X",
                Math.round( c.getRed() * 255 ),
                Math.round( c.getGreen() * 255 ),
                Math.round( c.getBlue() * 255 )
        );
    }

    private double snap( double v ) {
        return snapToGrid ? Math.round( v / gridSize ) * gridSize : v;
    }

    private static Bounds pointBounds( Point2D p ) {
        return new BoundingBox( p.getX(), p.getY(), 0, 0 );
    }

    private double gridIn( double lo, double hi, double pref ) {
        if ( !snapToGrid ) {
            return pref;
        }
        double m = Math.min( CORNER_RADIUS, ( hi - lo ) / 4 );
        double kmin = Math.ceil( ( lo + m ) / gridSize - 1e-9 ), kmax = Math.floor( ( hi - m ) / gridSize + 1e-9 );
        if ( kmin > kmax ) {
            return pref;
        }
        return clamp( Math.round( pref / gridSize ), kmin, kmax ) * gridSize;
    }

    private List<Point2D> route( Bounds a, Bounds b ) {
        boolean sepX = a.getMaxX() < b.getMinX() || b.getMaxX() < a.getMinX();
        boolean sepY = a.getMaxY() < b.getMinY() || b.getMaxY() < a.getMinY();
        List<Point2D> p = new ArrayList<>();
        if ( !sepX && sepY ) {
            double ox0 = Math.max( a.getMinX(), b.getMinX() ), ox1 = Math.min( a.getMaxX(), b.getMaxX() );
            double x = gridIn( ox0, ox1, ( ox0 + ox1 ) / 2 );
            boolean down = a.getMaxY() < b.getMinY();
            p.add( new Point2D( x, down ? a.getMaxY() : a.getMinY() ) );
            p.add( new Point2D( x, down ? b.getMinY() : b.getMaxY() ) );
        }
        else if ( sepX && !sepY ) {
            double oy0 = Math.max( a.getMinY(), b.getMinY() ), oy1 = Math.min( a.getMaxY(), b.getMaxY() );
            double y = gridIn( oy0, oy1, ( oy0 + oy1 ) / 2 );
            boolean right = a.getMaxX() < b.getMinX();
            p.add( new Point2D( right ? a.getMaxX() : a.getMinX(), y ) );
            p.add( new Point2D( right ? b.getMinX() : b.getMaxX(), y ) );
        }
        else if ( sepX ) {
            boolean right = a.getMaxX() < b.getMinX();
            boolean down = a.getMaxY() < b.getMinY();
            double gapX = right ? ( b.getMinX() - a.getMaxX() ) : ( a.getMinX() - b.getMaxX() );
            double gapY = down ? ( b.getMinY() - a.getMaxY() ) : ( a.getMinY() - b.getMaxY() );
            if ( gapX < 28 && gapY > gapX ) {
                double ys = down ? a.getMaxY() : a.getMinY(), ye = down ? b.getMinY() : b.getMaxY();
                double xs = gridIn( a.getMinX(), a.getMaxX(), a.getMinX() + a.getWidth() / 2 );
                double xe = gridIn( b.getMinX(), b.getMaxX(), b.getMinX() + b.getWidth() / 2 );
                double ym = gridIn( Math.min( ys, ye ), Math.max( ys, ye ), ( ys + ye ) / 2 );
                if ( gapY >= 34 && Math.abs( ye - ym ) < 24 ) {
                    double targetY = down ? ye - 24 : ye + 24;
                    ym = gridIn( Math.min( ys, ye ), Math.max( ys, ye ), targetY );
                }
                p.add( new Point2D( xs, ys ) );
                p.add( new Point2D( xs, ym ) );
                p.add( new Point2D( xe, ym ) );
                p.add( new Point2D( xe, ye ) );
            }
            else {
                double xs = right ? a.getMaxX() : a.getMinX(), xe = right ? b.getMinX() : b.getMaxX();
                double ys = gridIn( a.getMinY(), a.getMaxY(), a.getMinY() + a.getHeight() / 2 );
                double ye = gridIn( b.getMinY(), b.getMaxY(), b.getMinY() + b.getHeight() / 2 );
                double xm = gridIn( Math.min( xs, xe ), Math.max( xs, xe ), ( xs + xe ) / 2 );
                if ( gapX >= 34 && Math.abs( xe - xm ) < 24 ) {
                    double targetX = right ? xe - 24 : xe + 24;
                    xm = gridIn( Math.min( xs, xe ), Math.max( xs, xe ), targetX );
                }
                p.add( new Point2D( xs, ys ) );
                p.add( new Point2D( xm, ys ) );
                p.add( new Point2D( xm, ye ) );
                p.add( new Point2D( xe, ye ) );
            }
        }
        else {
            p.add( new Point2D( a.getMinX() + a.getWidth() / 2, a.getMinY() + a.getHeight() / 2 ) );
            p.add( new Point2D( b.getMinX() + b.getWidth() / 2, b.getMinY() + b.getHeight() / 2 ) );
        }
        return p;
    }

    private List<Point2D> routeVia( Bounds a, List<Point2D> via, Bounds b ) {
        List<Bounds> stops = new ArrayList<>();
        stops.add( a );
        for ( Point2D v : via ) {
            stops.add( pointBounds( v ) );
        }
        stops.add( b );
        List<Point2D> out = new ArrayList<>();
        for ( int i = 0; i < stops.size() - 1; i++ ) {
            out.addAll( route( stops.get( i ), stops.get( i + 1 ) ) );
        }
        return simplify( out );
    }

    private static List<Point2D> simplify( List<Point2D> p ) {
        List<Point2D> out = new ArrayList<>();
        for ( Point2D q : p ) {
            if ( out.isEmpty() || out.get( out.size() - 1 ).distance( q ) > 1e-6 ) {
                out.add( q );
            }
        }
        int i = 1;
        while ( i < out.size() - 1 ) {
            Point2D a = out.get( i - 1 ), b = out.get( i ), c = out.get( i + 1 );
            double cross = ( b.getX() - a.getX() ) * ( c.getY() - b.getY() ) - ( b.getY() - a.getY() ) * ( c.getX() - b.getX() );
            double dot = ( b.getX() - a.getX() ) * ( c.getX() - b.getX() ) + ( b.getY() - a.getY() ) * ( c.getY() - b.getY() );
            if ( Math.abs( cross ) < 1e-6 && dot > 0 ) {
                out.remove( i );
            }
            else {
                i++;
            }
        }
        return out;
    }

    private static List<PathElement> pipeElements( List<Point2D> p ) {
        List<PathElement> out = new ArrayList<>();
        if ( p.size() < 2 ) {
            return out;
        }
        out.add( new MoveTo( p.get( 0 ).getX(), p.get( 0 ).getY() ) );
        for ( int i = 1; i < p.size() - 1; i++ ) {
            Point2D prev = p.get( i - 1 ), cur = p.get( i ), next = p.get( i + 1 );
            double r = Math.min( CORNER_RADIUS, Math.min( prev.distance( cur ), cur.distance( next ) ) / 2 );
            Point2D in = cur.subtract( cur.subtract( prev ).normalize().multiply( r ) );
            Point2D off = cur.add( next.subtract( cur ).normalize().multiply( r ) );
            out.add( new LineTo( in.getX(), in.getY() ) );
            out.add( new QuadCurveTo( cur.getX(), cur.getY(), off.getX(), off.getY() ) );
        }
        Point2D last = p.get( p.size() - 1 );
        out.add( new LineTo( last.getX(), last.getY() ) );
        return out;
    }

    private static Point2D closestPoint( Point2D p, List<Point2D> poly ) {
        Point2D best = p;
        double bd = Double.MAX_VALUE;
        for ( int i = 0; i < poly.size() - 1; i++ ) {
            Point2D a = poly.get( i ), b = poly.get( i + 1 );
            double dx = b.getX() - a.getX(), dy = b.getY() - a.getY(), len2 = dx * dx + dy * dy;
            double t = len2 == 0 ? 0 : clamp( ( ( p.getX() - a.getX() ) * dx + ( p.getY() - a.getY() ) * dy ) / len2, 0, 1 );
            Point2D q = new Point2D( a.getX() + t * dx, a.getY() + t * dy );
            double d = p.distance( q );
            if ( d < bd ) {
                bd = d;
                best = q;
            }
        }
        return best;
    }

    private void recordStarts( Iterable<NodeView> ns ) {
        startPos.clear();
        for ( NodeView n : ns ) {
            startPos.put( n, new Point2D( n.getLayoutX(), n.getLayoutY() ) );
        }
    }

    private void dragNodes( Point2D w ) {
        double dx = w.getX() - pressWorld.getX(), dy = w.getY() - pressWorld.getY();
        for ( Map.Entry<NodeView, Point2D> en : startPos.entrySet() ) {
            en.getKey().setLayoutX( en.getValue().getX() + dx );
            en.getKey().setLayoutY( en.getValue().getY() + dy );
        }
    }

    private void drawGrid() {
        GraphicsContext g = gridCanvas.getGraphicsContext2D();
        double w = gridCanvas.getWidth(), h = gridCanvas.getHeight();
        g.clearRect( 0, 0, w, h );
        if ( !showGrid ) {
            return;
        }
        double step = gridSize * scale;
        while ( step < 14 ) {
            step *= 2;
        }
        double ox = ( ( tx % step ) + step ) % step, oy = ( ( ty % step ) + step ) % step;
        boolean lightBg = Utils.contrastInk( parseBgColor( docBgHex ) ).getRed() < 0.5;
        g.setFill( lightBg ? Color.web( "#000000", 0.16 ) : Color.web( "#ffffff", 0.16 ) );
        for ( double x = ox; x < w; x += step ) {
            for ( double y = oy; y < h; y += step ) {
                g.fillRect( x - 1, y - 1, 2, 2 );
            }
        }
    }

    private static double distToSegment( Point2D p, Point2D a, Point2D b ) {
        double dx = b.getX() - a.getX(), dy = b.getY() - a.getY();
        double len2 = dx * dx + dy * dy;
        double t = len2 == 0 ? 0 : clamp( ( ( p.getX() - a.getX() ) * dx + ( p.getY() - a.getY() ) * dy ) / len2, 0, 1 );
        return p.distance( a.getX() + t * dx, a.getY() + t * dy );
    }

    private Bounds measureTextBounds( String str, Font font, double wrapWidth ) {
        textMeasureHelper.setFont( font );
        textMeasureHelper.setWrappingWidth( wrapWidth );
        textMeasureHelper.setText( str );
        return textMeasureHelper.getLayoutBounds();
    }

    private double measureMaxLineWidth( String str, Font font ) {
        if ( str == null || str.isEmpty() ) {
            return 0;
        }
        double max = 0;
        for ( String line : str.split( "\n", -1 ) ) {
            double w = measureTextBounds( line.isEmpty() ? " " : line, font, 0 ).getWidth();
            if ( w > max ) {
                max = w;
            }
        }
        return max;
    }

    // =================================================================== NodeView
    public final class NodeView extends StackPane {
        private final StringProperty text = new SimpleStringProperty();
        private final ObjectProperty<Color> color = new SimpleObjectProperty<>();
        private final TextArea editorArea = new TextArea();
        private boolean editing, selected, highlighted, syncingText;
        private DiagramSnapshot beforeEditSnapshot;
        GroupView group;

        NodeView( String t, Color c ) {
            Font nodeFont = Font.font( "System", FontWeight.SEMI_BOLD, 14 );

            editorArea.getStyleClass().add( "kb-diagram-node-editor" );
            editorArea.setFont( nodeFont );
            editorArea.setWrapText( true );
            editorArea.setPadding( Insets.EMPTY );
            editorArea.setEditable( false );
            editorArea.setFocusTraversable( false );
            editorArea.setMouseTransparent( true );
            win32Bridge.attachFocus( editorArea );

            setPadding( new Insets( 8, NODE_H_PAD, 8, NODE_H_PAD ) );
            setMinSize( 90, 44 );
            setMaxWidth( MAX_NODE_WIDTH );
            setAlignment( Pos.CENTER );
            setCursor( Cursor.HAND );
            getChildren().add( editorArea );

            editorArea.addEventFilter( KeyEvent.KEY_PRESSED, e -> {
            if ( !editing ) {
                return;
            }
            if ( e.getCode() == KeyCode.ESCAPE ) {
                commit( false, true );
                e.consume();
            }
            else if ( e.getCode() == KeyCode.ENTER && e.isControlDown() ) {
                commit( true, true );
                e.consume();
            }
            } );
            editorArea.textProperty().addListener( ( o, ov, nv ) -> updateEditorSize() );
            editorArea.focusedProperty().addListener( ( o, was, is ) -> {
            if ( !is && editing ) {
                commit( true, false );
            }
            } );
            editorArea.scrollTopProperty().addListener( ( o, ov, nv ) -> {
            if ( nv != null && nv.doubleValue() != 0 ) {
                Platform.runLater( () -> editorArea.setScrollTop( 0 ) );
            }
            } );
            editorArea.scrollLeftProperty().addListener( ( o, ov, nv ) -> {
            if ( nv != null && nv.doubleValue() != 0 ) {
                Platform.runLater( () -> editorArea.setScrollLeft( 0 ) );
            }
            } );
            editorArea.skinProperty().addListener( ( o, oldSkin, newSkin ) -> {
            if ( newSkin != null ) {
                hideEditorScrollBars();
                Platform.runLater( this::syncRenderedHeight );
            }
            } );
            text.addListener( ( o, ov, nv ) -> {
            if ( syncingText ) {
                return;
            }
            syncingText = true;
            try {
                String safe = nv == null ? "" : nv;
                if ( !Objects.equals( editorArea.getText(), safe ) ) {
                    editorArea.setText( safe );
                }
                updateEditorSize();
            }
            finally {
                syncingText = false;
            }
            } );

            color.addListener( o -> restyle() );
            text.set( t == null ? "" : t );
            color.set( c == null ? DEFAULT_COLOR : c );
        }

        public String getText() {
            return text.get();
        }

        public void setText( String t ) {
            text.set( t == null ? "" : t );
        }

        public StringProperty textProperty() {
            return text;
        }

        public Color getColor() {
            return color.get();
        }

        public void setColor( Color c ) {
            color.set( c );
        }

        public ObjectProperty<Color> colorProperty() {
            return color;
        }

        void setSelected( boolean s ) {
            selected = s;
            restyle();
        }

        void setHighlight( boolean h ) {
            highlighted = h;
            restyle();
        }

        void moveBy( double dx, double dy ) {
            setLayoutX( getLayoutX() + dx );
            setLayoutY( getLayoutY() + dy );
        }

        Point2D center() {
            return new Point2D( getLayoutX() + getWidth() / 2, getLayoutY() + getHeight() / 2 );
        }

        Bounds bounds() {
            return new BoundingBox( getLayoutX(), getLayoutY(), getWidth(), getHeight() );
        }

        void startEdit() {
            if ( editing ) {
                return;
            }
            if ( activeNodeEditor != null && activeNodeEditor != this ) {
                activeNodeEditor.commit( true, false );
            }
            editing = true;
            activeNodeEditor = this;
            beforeEditSnapshot = captureSnapshot();

            editorArea.setEditable( true );
            editorArea.setFocusTraversable( true );
            editorArea.setMouseTransparent( false );
            editorArea.setCursor( Cursor.TEXT );
            restyleEditorTextColor();
            updateEditorSize();

            Platform.runLater( () -> {
            if ( !editing ) {
                return;
            }
            hideEditorScrollBars();
            updateEditorSize();
            win32Bridge.requestFocus( editorArea );
            editorArea.selectAll();
            resetEditorScroll();
            } );
        }

        private void resetEditorScroll() {
            editorArea.setScrollTop( 0 );
            editorArea.setScrollLeft( 0 );
            Node sp = editorArea.lookup( ".scroll-pane" );
            if ( sp instanceof ScrollPane scrollPane ) {
                scrollPane.setVvalue( 0 );
                scrollPane.setHvalue( 0 );
            }
        }

        private void hideEditorScrollBars() {
            Node sp = editorArea.lookup( ".scroll-pane" );
            if ( sp instanceof ScrollPane scrollPane ) {
                scrollPane.setHbarPolicy( ScrollPane.ScrollBarPolicy.NEVER );
                scrollPane.setVbarPolicy( ScrollPane.ScrollBarPolicy.NEVER );
                scrollPane.setFitToWidth( true );
                if ( scrollPane.getProperties().putIfAbsent( "kbScrollLocked", Boolean.TRUE ) == null ) {
                    scrollPane.vvalueProperty().addListener( ( o, ov, nv ) -> {
                    if ( nv != null && nv.doubleValue() != 0 ) {
                        Platform.runLater( () -> scrollPane.setVvalue( 0 ) );
                    }
                    } );
                    scrollPane.hvalueProperty().addListener( ( o, ov, nv ) -> {
                    if ( nv != null && nv.doubleValue() != 0 ) {
                        Platform.runLater( () -> scrollPane.setHvalue( 0 ) );
                    }
                    } );
                }
                scrollPane.setVvalue( 0 );
                scrollPane.setHvalue( 0 );
            }
            for ( Node sb : editorArea.lookupAll( ".scroll-bar" ) ) {
                sb.setVisible( false );
                sb.setManaged( false );
                if ( sb instanceof ScrollBar bar ) {
                    bar.setPrefSize( 0, 0 );
                    bar.setMaxSize( 0, 0 );
                }
            }
        }

        private void updateEditorSize() {
            String raw = editorArea.getText();
            String safe = raw == null ? "" : raw;
            Font font = editorArea.getFont();
            double longestLineW = measureMaxLineWidth( safe, font ) + 14;
            double targetW = clamp( longestLineW, 44, MAX_NODE_CONTENT_WIDTH );

            String measureText = safe.isEmpty() ? " " : ( safe.endsWith( "\n" ) ? safe + " " : safe );
            double wrapW = Math.max( 20, targetW - 10 );
            double textH = measureTextBounds( measureText, font, wrapW ).getHeight();
            double targetH = Math.max( 24, Math.ceil( textH ) + 8 );

            editorArea.setMinSize( targetW, targetH );
            editorArea.setPrefSize( targetW, targetH );
            editorArea.setMaxSize( targetW, targetH );
            resetEditorScroll();
            autosize();
            if ( group != null ) {
                group.refresh();
            }
            Platform.runLater( this::syncRenderedHeight );
        }

        private void syncRenderedHeight() {
            hideEditorScrollBars();
            Node textNode = editorArea.lookup( ".text" );
            if ( textNode != null ) {
                double renderedH = Math.ceil( textNode.getBoundsInLocal().getHeight() ) + 8;
                double neededH = Math.max( 24, renderedH );
                if ( neededH > editorArea.getPrefHeight() + 0.5 ) {
                    editorArea.setMinHeight( neededH );
                    editorArea.setPrefHeight( neededH );
                    editorArea.setMaxHeight( neededH );
                    autosize();
                    if ( group != null ) {
                        group.refresh();
                    }
                }
            }
            resetEditorScroll();
        }

        private void commit( boolean save, boolean refocusEditor ) {
            if ( !editing ) {
                return;
            }
            editing = false;
            if ( activeNodeEditor == this ) {
                activeNodeEditor = null;
            }
            if ( save ) {
                String updated = editorArea.getText();
                if ( updated == null ) {
                    updated = "";
                }
                if ( !Objects.equals( updated, text.get() ) ) {
                    if ( beforeEditSnapshot != null ) {
                        pushSnapshot( beforeEditSnapshot );
                    }
                    syncingText = true;
                    try {
                        text.set( updated );
                    }
                    finally {
                        syncingText = false;
                    }
                    scheduleSave();
                }
            }
            else {
                syncingText = true;
                try {
                    String safe = text.get() == null ? "" : text.get();
                    editorArea.setText( safe );
                }
                finally {
                    syncingText = false;
                }
            }
            beforeEditSnapshot = null;
            editorArea.deselect();
            editorArea.positionCaret( 0 );
            editorArea.setEditable( false );
            editorArea.setFocusTraversable( false );
            editorArea.setMouseTransparent( true );
            editorArea.setCursor( null );
            updateEditorSize();
            if ( refocusEditor ) {
                canvasPane.requestFocus();
            }
        }

        private void restyleEditorTextColor() {
            Color c = color.get();
            boolean dark = c.getBrightness() < 0.5;
            String txtHex = dark ? "#FFFFFF" : "#111111";
            editorArea.getStyleClass().removeAll( "kb-node-dark", "kb-node-light" );
            editorArea.getStyleClass().add( dark ? "kb-node-dark" : "kb-node-light" );
            editorArea.setStyle( "-fx-text-fill:" + txtHex + ";-fx-text-inner-color:" + txtHex + ";" );
        }

        private void restyle() {
            Color c = color.get();
            double r = 10;
            if ( highlighted ) {
                double bw = 3;
                String hlBorder = c.getBrightness() < 0.5 ? "#FFFFFF" : "#111111";
                setStyle( "-fx-background-color: " + hex( c ) + "; "
                          + "-fx-background-insets: " + bw + "; "
                          + "-fx-background-radius: " + Math.max( 0, r - bw ) + "; "
                          + "-fx-border-color: " + hlBorder + "; -fx-border-width: " + bw + "; "
                          + "-fx-border-radius: " + r + "; -fx-border-style: dashed;" );
            }
            else {
                String outline = selected ? "#FFD54A" : hex( c.darker() );
                double bw = selected ? 3 : 1.5;
                setStyle( "-fx-background-color: " + outline + ", " + hex( c ) + "; "
                          + "-fx-background-insets: 0, " + bw + "; "
                          + "-fx-background-radius: " + r + ", " + Math.max( 0, r - bw ) + "; "
                          + "-fx-border-color: transparent; -fx-border-width: 0;" );
            }
            restyleEditorTextColor();
        }
    }

    // =================================================================== LinkView
    private static final class Vertex {
        double x, y;

        Vertex( double x, double y ) {
            this.x = x;
            this.y = y;
        }

        Point2D pt() {
            return new Point2D( x, y );
        }
    }

    private final class Handle extends Circle {
        final LinkView link;
        final Vertex vertex;

        Handle( LinkView link, Vertex vertex ) {
            super( 6.5 );
            this.link = link;
            this.vertex = vertex;
            setFill( Color.WHITE );
            setStrokeWidth( 2.5 );
            strokeProperty().bind( link.source.colorProperty() );
            setCursor( Cursor.MOVE );
        }
    }

    public final class LinkView extends Group {
        final NodeView source, target;
        private final List<Vertex> vertices = new ArrayList<>();
        private final Path curve = new Path();
        private final Path hit = new Path();
        private final Polygon arrow = new Polygon( 0, 0, -13, -5.5, -13, 5.5 );
        private final Group handles = new Group();
        private List<Point2D> routed = new ArrayList<>();
        private final InvalidationListener inv = o -> update();

        LinkView( NodeView source, NodeView target ) {
            this.source = source;
            this.target = target;

            curve.setFill( null );
            curve.setStrokeWidth( 2.5 );
            curve.setStrokeLineCap( StrokeLineCap.ROUND );
            curve.setStrokeLineJoin( StrokeLineJoin.ROUND );
            curve.strokeProperty().bind( source.colorProperty() );
            arrow.fillProperty().bind( source.colorProperty() );

            hit.setFill( null );
            hit.setStroke( Color.TRANSPARENT );
            hit.setStrokeWidth( 14 );

            handles.setVisible( false );
            getChildren().addAll( hit, curve, arrow, handles );

            for ( NodeView n : new NodeView[]{source, target} ) {
                n.layoutXProperty().addListener( inv );
                n.layoutYProperty().addListener( inv );
                n.widthProperty().addListener( inv );
                n.heightProperty().addListener( inv );
            }
            update();
        }

        void setVertices( List<Vertex> list ) {
            vertices.clear();
            vertices.addAll( list );
            rebuildHandles();
        }

        void dispose() {
            for ( NodeView n : new NodeView[]{source, target} ) {
                n.layoutXProperty().removeListener( inv );
                n.layoutYProperty().removeListener( inv );
                n.widthProperty().removeListener( inv );
                n.heightProperty().removeListener( inv );
            }
            curve.strokeProperty().unbind();
            arrow.fillProperty().unbind();
        }

        void setSelected( boolean s ) {
            curve.setStrokeWidth( s ? 4 : 2.5 );
            handles.setVisible( s );
        }

        int closestSegmentIndex( Point2D p ) {
            List<Point2D> poly = new ArrayList<>();
            poly.add( source.center() );
            for ( Vertex v : vertices ) {
                poly.add( v.pt() );
            }
            poly.add( target.center() );
            int best = 0;
            double bd = Double.MAX_VALUE;
            for ( int i = 0; i < poly.size() - 1; i++ ) {
                double d = distToSegment( p, poly.get( i ), poly.get( i + 1 ) );
                if ( d < bd ) {
                    bd = d;
                    best = i;
                }
            }
            return best;
        }

        void addVertexAt( Point2D p ) {
            int best = closestSegmentIndex( p );
            Point2D q = routed.size() >= 2 ? closestPoint( p, routed ) : p;
            vertices.add( best, new Vertex( snap( q.getX() ), snap( q.getY() ) ) );
            rebuildHandles();
        }

        void removeVertex( Vertex v ) {
            vertices.remove( v );
            rebuildHandles();
        }

        private void rebuildHandles() {
            handles.getChildren().clear();
            for ( Vertex v : vertices ) {
                handles.getChildren().add( new Handle( this, v ) );
            }
            update();
        }

        void update() {
            List<Point2D> via = new ArrayList<>();
            for ( Vertex v : vertices ) {
                via.add( v.pt() );
            }
            routed = routeVia( source.bounds(), via, target.bounds() );
            hit.getElements().setAll( pipeElements( routed ) );

            List<Point2D> curvePts = new ArrayList<>( routed );
            arrow.setVisible( routed.size() >= 2 );
            if ( routed.size() >= 2 ) {
                Point2D prev = routed.get( routed.size() - 2 );
                Point2D e = routed.get( routed.size() - 1 );
                Point2D dir = e.subtract( prev );
                double len = dir.magnitude();
                double ang = Math.atan2( dir.getY(), dir.getX() ), cos = Math.cos( ang ), sin = Math.sin( ang );
                double scaleArrow = len > 1e-3 && len < 18.0 ? Math.max( 0.45, ( len * 0.68 ) / 13.0 ) : 1.0;
                if ( len > 1e-3 ) {
                    double baseBack = Math.max( 0.0, 13.0 * scaleArrow - 0.6 );
                    Point2D attach = e.subtract( dir.multiply( baseBack / len ) );
                    curvePts.set( curvePts.size() - 1, attach );
                }
                arrow.getTransforms().setAll(
                        new Affine( cos * scaleArrow, -sin * scaleArrow, e.getX(), sin * scaleArrow, cos * scaleArrow, e.getY() )
                );
            }
            curve.getElements().setAll( pipeElements( curvePts ) );

            for ( int i = 0; i < vertices.size() && i < handles.getChildren().size(); i++ ) {
                Handle h = (Handle) handles.getChildren().get( i );
                h.setCenterX( vertices.get( i ).x );
                h.setCenterY( vertices.get( i ).y );
            }
        }
    }

    // =================================================================== GroupView
    private static final PseudoClass GROUP_SELECTED = PseudoClass.getPseudoClass( "selected" );

    public final class GroupView extends VBox {
        private static final double PAD = 22, HEADER = 28;
        final Set<NodeView> members = new LinkedHashSet<>();
        private final StringProperty title = new SimpleStringProperty();
        private final Label header = new Label();
        private final TextField field = new TextField();
        private String colorHex = "";
        private boolean selected;
        private boolean editing;
        private DiagramSnapshot beforeEditSnapshot;
        private final InvalidationListener inv = o -> refresh();

        GroupView( String initialTitle ) {
            getStyleClass().add( "kb-diagram-group" );
            title.set( initialTitle );
            header.textProperty().bind( title );
            header.getStyleClass().add( "kb-diagram-group-header" );
            header.setMaxWidth( Double.MAX_VALUE );
            header.setMinHeight( HEADER );
            header.setPrefHeight( HEADER );
            header.setMaxHeight( HEADER );
            header.setPadding( new Insets( 0, 10, 0, 10 ) );
            header.setCursor( Cursor.MOVE );
            header.setTextAlignment( TextAlignment.CENTER );
            header.setAlignment( Pos.CENTER );

            field.getStyleClass().add( "kb-diagram-group-field" );
            field.setMinHeight( HEADER );
            field.setPrefHeight( HEADER );
            field.setMaxHeight( HEADER );
            win32Bridge.attachFocus( field );
            getChildren().add( header );
            setPickOnBounds( false );
            setSelected( false );

            field.setOnAction( e -> commit( true, true ) );
            field.setOnKeyPressed( e -> {
            if ( e.getCode() == KeyCode.ESCAPE ) {
                commit( false, true );
                e.consume();
            }
            } );
            field.focusedProperty().addListener( ( o, was, is ) -> {
            if ( !is && editing ) {
                commit( true, false );
            }
            } );
        }

        public String getTitle() {
            return title.get();
        }

        public void setTitle( String t ) {
            title.set( t );
        }

        public String getColorHex() {
            return colorHex;
        }

        public void setColorHex( String hexValue ) {
            this.colorHex = hexValue == null ? "" : hexValue.trim();
            restyle();
        }

        void setSelected( boolean s ) {
            this.selected = s;
            pseudoClassStateChanged( GROUP_SELECTED, s );
            restyle();
        }

        private void restyle() {
            if ( colorHex.isEmpty() ) {
                setStyle( "" );
                header.setStyle( "" );
                return;
            }
            Color c;
            try {
                c = Color.web( colorHex );
            }
            catch ( Exception ex ) {
                colorHex = "";
                setStyle( "" );
                header.setStyle( "" );
                return;
            }
            boolean dark = c.getBrightness() < 0.5;
            String bgHex = Utils.toWebColor( c );
            String borderHex = selected ? "#ffd54a" : hex( dark ? c.brighter() : c.darker() );
            double insets = selected ? 2.5 : 2;
            double radius = selected ? 7.5 : 8;
            double bw = selected ? 2.5 : 2;
            setStyle( "-fx-background-color: " + bgHex + ";"
                      + " -fx-background-insets: " + insets + ";"
                      + " -fx-background-radius: " + radius + ";"
                      + " -fx-border-color: " + borderHex + ";"
                      + " -fx-border-width: " + bw + ";"
                      + " -fx-border-radius: 10;"
                      + " -fx-border-style: dashed;" );
            if ( selected ) {
                header.setStyle( "" );
            }
            else {
                String hdrBg = hex( c.darker() );
                Color hdrColor = Color.web( hdrBg );
                String txtHex = hdrColor.getBrightness() < 0.5 ? "#FFFFFF" : "#111111";
                String sep = dark ? "rgba(255,255,255,0.18)" : "rgba(0,0,0,0.18)";
                header.setStyle( "-fx-text-fill: " + txtHex + ";"
                                 + " -fx-background-color: " + hdrBg + ";"
                                 + " -fx-background-insets: 0;"
                                 + " -fx-background-radius: 8 8 0 0;"
                                 + " -fx-border-color: transparent transparent " + sep + " transparent;"
                                 + " -fx-border-width: 0 0 1 0;" );
            }
        }

        void addMember( NodeView n ) {
            members.add( n );
            n.group = this;
            n.layoutXProperty().addListener( inv );
            n.layoutYProperty().addListener( inv );
            n.widthProperty().addListener( inv );
            n.heightProperty().addListener( inv );
            refresh();
        }

        void removeMember( NodeView n ) {
            members.remove( n );
            n.group = null;
            n.layoutXProperty().removeListener( inv );
            n.layoutYProperty().removeListener( inv );
            n.widthProperty().removeListener( inv );
            n.heightProperty().removeListener( inv );
            refresh();
        }

        void moveBy( double dx, double dy ) {
            for ( NodeView n : members ) {
                n.moveBy( dx, dy );
            }
        }

        void refresh() {
            if ( members.isEmpty() ) {
                return;
            }
            double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
            for ( NodeView n : members ) {
                minX = Math.min( minX, n.getLayoutX() );
                minY = Math.min( minY, n.getLayoutY() );
                maxX = Math.max( maxX, n.getLayoutX() + n.getWidth() );
                maxY = Math.max( maxY, n.getLayoutY() + n.getHeight() );
            }
            double w = maxX - minX + 2 * PAD, h = maxY - minY + 2 * PAD + HEADER;
            setLayoutX( minX - PAD );
            setLayoutY( minY - PAD - HEADER );
            setMinSize( w, h );
            setPrefSize( w, h );
            setMaxSize( w, h );
            resize( w, h );
        }

        void editTitle() {
            if ( editing ) {
                return;
            }
            if ( activeGroupEditor != null && activeGroupEditor != this ) {
                activeGroupEditor.commit( true, false );
            }
            editing = true;
            activeGroupEditor = this;
            beforeEditSnapshot = captureSnapshot();
            field.setText( title.get() );
            getChildren().set( 0, field );
            Platform.runLater( () -> {
            win32Bridge.requestFocus( field );
            field.selectAll();
            } );
        }

        private void commit( boolean save, boolean refocusEditor ) {
            if ( !editing ) {
                return;
            }
            editing = false;
            if ( activeGroupEditor == this ) {
                activeGroupEditor = null;
            }
            if ( save ) {
                String next = field.getText();
                if ( !Objects.equals( next, title.get() ) ) {
                    if ( beforeEditSnapshot != null ) {
                        pushSnapshot( beforeEditSnapshot );
                    }
                    title.set( next );
                    scheduleSave();
                }
            }
            beforeEditSnapshot = null;
            getChildren().set( 0, header );
            if ( refocusEditor ) {
                canvasPane.requestFocus();
            }
        }
    }

    // =================================================================== snapshot records
    private record NodeRecord( String text, String colorHex, double x, double y ) {
    }

    private record LinkRecord( int srcIdx, int dstIdx, List<double[]> vertices ) {
    }

    private record GroupRecord( String title, List<Integer> members, String colorHex ) {
    }

    private record DiagramSnapshot( List<NodeRecord> nodes, List<LinkRecord> links, List<GroupRecord> groups, String docBgHex ) {
    }
}
