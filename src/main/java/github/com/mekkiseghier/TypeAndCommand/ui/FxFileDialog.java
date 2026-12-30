package github.com.mekkiseghier.TypeAndCommand.ui;

import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.stage.FileChooser.ExtensionFilter;
import javafx.util.StringConverter;

import javax.swing.Icon;
import javax.swing.filechooser.FileSystemView;
import java.awt.Desktop;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileFilter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.text.DateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.Date;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Pure-JavaFX Open / Save dialog rendered as a scene overlay (works seamlessly with on-screen keyboard input).
 */
public class FxFileDialog extends StackPane {

    public enum Mode { OPEN, SAVE, DIRECTORY }

    private static final double COMPACT_ICON = 20;
    private static final double LARGE_ICON = 32;
    private static final double COMPACT_ROW = 25;
    private static final double LARGE_ROW = 38;
    private static final double TREE_ICON = 18;
    private static final double TREE_ROW = 24;
    private static final int MAX_ICON_CACHE = 1024;
    private static final int MAX_TYPE_CACHE = 512;

    private static final Color FOLDER_BACK = Color.web( "#C98200" );
    private static final Color FOLDER_FRONT = Color.web( "#F5B718" );

    private static final Set<String> UNIQUE_ICON_EXTENSIONS = Set.of(
            "exe", "lnk", "ico", "url", "cur", "ani", "scr", "cpl", "appref-ms", "msi", "dll", "library-ms", "search-ms"
    );
    private static final boolean IS_WINDOWS = System.getProperty( "os.name", "" ).toLowerCase( Locale.ROOT ).contains( "win" );
    private static final Object FSV_LOCK = new Object();
    private static volatile FileSystemView fileSystemView;
    private static final ExecutorService ICON_EXECUTOR = Executors.newSingleThreadExecutor( r -> {
    Thread t = new Thread( r, "FxFileDialog-ShellIcons" );
    t.setDaemon( true );
    return t;
    } );
    private static final Map<String, Image> ICON_CACHE = new ConcurrentHashMap<>();
    private static final Set<String> MISSING_ICONS = ConcurrentHashMap.newKeySet();
    private static final Map<String, String> TYPE_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, String> DISPLAY_NAME_CACHE = new ConcurrentHashMap<>();

    private final Group host;
    private final Win32Bridge win32Bridge;
    private Mode mode;
    private boolean multiple;
    private Consumer<List<File>> onResult;

    private final BorderPane card = new BorderPane();
    private final TextField pathField = new TextField();
    private final HBox breadcrumbRow = new HBox( 1 );
    private final ScrollPane breadcrumbScroll = new ScrollPane( breadcrumbRow );
    private final TextField searchField = new TextField();
    private final Button searchClearBtn = new Button( "\u00D7" );
    private final TextField nameField = new TextField();
    private final TableView<File> table = new TableView<>();
    private final TreeView<File> tree = new TreeView<>();
    private final Map<File, String> labels = new HashMap<>();
    private final ComboBox<ExtensionFilter> filterBox = new ComboBox<>();
    private final CheckBox hiddenBox = new CheckBox( "Show hidden files" );
    private final Label countLabel = new Label();
    private final Label nameLbl = new Label( "File name" );
    private final Button backBtn = new Button();
    private final Button fwdBtn = new Button();
    private final Button upBtn = new Button();
    private final Button sizeToggleBtn = new Button();
    private final Button okBtn = new Button();
    private final Label placeholderLabel = new Label( "This folder is empty" );
    private ContextMenu activeContextMenu;

    private final Deque<File> backStack = new ArrayDeque<>();
    private final Deque<File> fwdStack = new ArrayDeque<>();
    private final Deque<Node> popups = new ArrayDeque<>();
    private final List<File> allItems = new ArrayList<>();
    private File current;
    private boolean largeIcons;
    private boolean syncing;
    private String autoText = "";
    private boolean finished;
    private boolean nested;
    private HBox bar;
    private String cssUrl;

    public FxFileDialog( Group host, Win32Bridge win32Bridge ) {
        this( host, Mode.OPEN, win32Bridge );
    }

    public FxFileDialog( Group host, Mode mode, Win32Bridge win32Bridge ) {
        this.host = Objects.requireNonNull( host, "host" );
        this.mode = Objects.requireNonNull( mode, "mode" );
        this.win32Bridge = Objects.requireNonNull( win32Bridge, "win32Bridge" );

        // Keep outer root free of .fx-scrim so rounded card corners are not squared off by dark padding
        getStyleClass().add( "fx-file-dialog" );
        getStylesheets().add( css() );

        filterBox.setConverter( new StringConverter<>() {
            @Override
            public String toString( ExtensionFilter f ) {
                return f == null ? "" : f.getDescription();
            }

            @Override
            public ExtensionFilter fromString( String s ) {
                return null;
            }
        } );
        filterBox.setMinWidth( 0 );
        filterBox.setPrefWidth( 0 );
        filterBox.setMaxWidth( Double.MAX_VALUE );

        buildTable();
        setupTree();
        fillTree();

        SplitPane split = new SplitPane( tree, table );
        split.setDividerPositions( 0.31 );
        SplitPane.setResizableWithParent( tree, false );
        tree.setMinWidth( 205 );

        HBox top = buildTopBar();
        GridPane bottom = buildBottom();

        card.getStyleClass().add( "fx-card" );
        card.setPadding( new Insets( 14 ) );
        card.setTop( top );
        card.setCenter( split );
        card.setBottom( bottom );
        BorderPane.setMargin( top, new Insets( 0, 0, 12, 0 ) );
        BorderPane.setMargin( bottom, new Insets( 12, 0, 0, 0 ) );
        card.setMinSize( 540, 340 );
        card.setPrefSize( 720, 440 );
        getChildren().add( card );

        addEventFilter( KeyEvent.KEY_PRESSED, this::handleDialogShortcut );

        searchField.textProperty().addListener( ( o, a, b ) -> {
        boolean hasText = b != null && !b.isEmpty();
        searchClearBtn.setVisible( hasText );
        applySearchFilter();
        } );

        filterBox.valueProperty().addListener( ( o, a, b ) -> {
        if ( current != null ) {
            go( current, false );
        }
        } );
        hiddenBox.selectedProperty().addListener( ( o, a, b ) -> {
        if ( current != null ) {
            fillTree();
            go( current, false );
        }
        } );

        ResizableDraggable.makeDraggableAndResizable( this, host, false, top, bottom, bar, card );
    }

    public boolean isShowing() {
        return host.getChildren().contains( this );
    }

    public void showOpen( Point2D point, File initialDir, Consumer<File> cb, ExtensionFilter... filters ) {
        switchMode( Mode.OPEN );
        if ( bringToFrontIfShowing() ) {
            return;
        }
        prepare( false, initialDir, null, List.of( filters ), l -> cb.accept( l.get( 0 ) ) );
        open( point );
    }

    public void showOpenMultiple( Point2D point, File initialDir, Consumer<List<File>> cb, ExtensionFilter... filters ) {
        switchMode( Mode.OPEN );
        if ( bringToFrontIfShowing() ) {
            return;
        }
        prepare( true, initialDir, null, List.of( filters ), cb );
        open( point );
    }

    public void showSave( Point2D point, File initialDir, String initialName, Consumer<File> cb, ExtensionFilter... filters ) {
        switchMode( Mode.SAVE );
        if ( bringToFrontIfShowing() ) {
            return;
        }
        prepare( false, initialDir, initialName, List.of( filters ), l -> cb.accept( l.get( 0 ) ) );
        open( point );
    }

    public void showDirectory( Point2D point, File initialDir, Consumer<File> cb ) {
        switchMode( Mode.DIRECTORY );
        if ( bringToFrontIfShowing() ) {
            return;
        }
        prepare( false, initialDir, null, List.of(), l -> cb.accept( l.get( 0 ) ) );
        open( point );
    }

    public File showOpenAndWait( Point2D point, File initialDir, ExtensionFilter... filters ) {
        switchMode( Mode.OPEN );
        List<File> r = runBlocking( point, false, initialDir, null, filters );
        return r.isEmpty() ? null : r.get( 0 );
    }

    public List<File> showOpenMultipleAndWait( Point2D point, File initialDir, ExtensionFilter... filters ) {
        switchMode( Mode.OPEN );
        return runBlocking( point, true, initialDir, null, filters );
    }

    public File showSaveAndWait( Point2D point, File initialDir, String initialName, ExtensionFilter... filters ) {
        switchMode( Mode.SAVE );
        List<File> r = runBlocking( point, false, initialDir, initialName, filters );
        return r.isEmpty() ? null : r.get( 0 );
    }

    public File showDirectoryAndWait( Point2D point, File initialDir ) {
        switchMode( Mode.DIRECTORY );
        List<File> r = runBlocking( point, false, initialDir, null, new ExtensionFilter[ 0 ] );
        return r.isEmpty() ? null : r.get( 0 );
    }

    private List<File> runBlocking(
            Point2D point, boolean multiple, File initialDir, String initialName, ExtensionFilter[] filters
    ) {
        List<File> out = new ArrayList<>();
        if ( bringToFrontIfShowing() ) {
            return out;
        }
        prepare( multiple, initialDir, initialName, List.of( filters ), out::addAll );
        nested = true;
        open( point );
        Platform.enterNestedEventLoop( this );
        return out;
    }

    private void switchMode( Mode m ) {
        if ( mode == m ) {
            return;
        }
        if ( isShowing() ) {
            finish( List.of() );
        }
        mode = m;
        okBtn.setText( switch ( m ) {
            case OPEN -> "Open";
            case SAVE -> "Save";
            case DIRECTORY -> "Select Folder";
        } );
        nameLbl.setText( m == Mode.DIRECTORY ? "Folder" : "File name" );
        filterBox.setDisable( m == Mode.DIRECTORY );
    }

    private boolean bringToFrontIfShowing() {
        if ( !isShowing() ) {
            return false;
        }
        toFront();
        Utils.keepKeyboardInFront( this );
        return true;
    }

    private void prepare(
            boolean multiple, File initialDir, String initialName,
            List<ExtensionFilter> filters, Consumer<List<File>> cb
    ) {
        File last = current;
        current = null;

        this.multiple = multiple;
        this.onResult = cb;
        this.finished = false;
        this.nested = false;

        getChildren().removeAll( popups );
        popups.clear();
        backStack.clear();
        fwdStack.clear();

        List<ExtensionFilter> fl = new ArrayList<>( filters );
        if ( fl.isEmpty() ) {
            fl.add( new ExtensionFilter( "All files", "*.*" ) );
        }
        filterBox.setItems( FXCollections.observableArrayList( fl ) );
        filterBox.setValue( fl.get( 0 ) );

        table.getSelectionModel().clearSelection();
        table.getSelectionModel().setSelectionMode( multiple ? SelectionMode.MULTIPLE : SelectionMode.SINGLE );

        String name = initialName == null ? "" : initialName;
        nameField.setText( name );
        autoText = name;

        File start;
        if ( initialDir != null && initialDir.isDirectory() ) {
            start = initialDir;
        }
        else if ( last != null && last.isDirectory() ) {
            start = last;
        }
        else {
            start = new File( System.getProperty( "user.home" ) );
        }
        go( start, false );
    }

    private void open( Point2D point ) {
        if ( !isShowing() ) {
            host.getChildren().add( this );
        }
        applyCss();
        layout();
        if ( point != null ) {
            relocate( point.getX(), point.getY() );
        }
        double w = getWidth() > 0 ? getWidth() : card.getPrefWidth();
        double h = getHeight() > 0 ? getHeight() : card.getPrefHeight();
        Utils.clampNodeToScene( this, w, h );
        toFront();
        Utils.keepKeyboardInFront( this );
        Platform.runLater( () -> win32Bridge.requestFocus( nameField ) );
    }

    private void finish( List<File> result ) {
        if ( finished ) {
            return;
        }
        finished = true;
        if ( activeContextMenu != null ) {
            activeContextMenu.hide();
        }
        host.getChildren().remove( this );
        if ( !result.isEmpty() && onResult != null ) {
            onResult.accept( result );
        }
        if ( nested ) {
            nested = false;
            Platform.exitNestedEventLoop( this, null );
        }
    }

    private void handleDialogShortcut( KeyEvent e ) {
        KeyCode code = e.getCode();
        if ( code == KeyCode.ESCAPE ) {
            e.consume();
            if ( !popups.isEmpty() ) {
                closePopup( popups.peek() );
            }
            else if ( searchField.isFocused() && !searchField.getText().isEmpty() ) {
                searchField.clear();
                table.requestFocus();
            }
            else {
                finish( List.of() );
            }
            return;
        }
        if ( !popups.isEmpty() ) {
            return;
        }
        if ( code == KeyCode.F5 ) {
            e.consume();
            refreshCurrent();
            return;
        }
        if ( e.isAltDown() && !e.isControlDown() && !e.isShiftDown() ) {
            if ( code == KeyCode.LEFT ) {
                e.consume();
                back();
            }
            else if ( code == KeyCode.RIGHT ) {
                e.consume();
                forward();
            }
            else if ( code == KeyCode.UP ) {
                e.consume();
                up();
            }
            return;
        }
        if ( e.isControlDown() && !e.isAltDown() ) {
            if ( e.isShiftDown() && code == KeyCode.N ) {
                e.consume();
                newFolder();
            }
            else if ( !e.isShiftDown() && code == KeyCode.L ) {
                e.consume();
                showPathEditor();
            }
            else if ( !e.isShiftDown() && code == KeyCode.F ) {
                e.consume();
                win32Bridge.requestFocus( searchField );
                searchField.selectAll();
            }
            else if ( !e.isShiftDown() && code == KeyCode.H ) {
                e.consume();
                hiddenBox.setSelected( !hiddenBox.isSelected() );
            }
            return;
        }
        boolean typing = e.getTarget() instanceof TextInputControl;
        if ( !typing && table.isFocused() ) {
            if ( code == KeyCode.F2 ) {
                e.consume();
                renameSelected();
            }
            else if ( code == KeyCode.DELETE ) {
                e.consume();
                deleteSelected();
            }
        }
    }

    private HBox buildTopBar() {
        backBtn.setGraphic( strokeIcon( "M15,5 L8,12 L15,19", 18 ) );
        fwdBtn.setGraphic( strokeIcon( "M9,5 L16,12 L9,19", 18 ) );
        upBtn.setGraphic( strokeIcon( "M12,19 L12,7 M6,12 L12,6 L18,12", 18 ) );
        backBtn.setTooltip( new Tooltip( "Back (Alt+Left)" ) );
        fwdBtn.setTooltip( new Tooltip( "Forward (Alt+Right)" ) );
        upBtn.setTooltip( new Tooltip( "Up (Alt+Up)" ) );
        for ( Button b : List.of( backBtn, fwdBtn, upBtn ) ) {
            b.getStyleClass().add( "nav-btn" );
        }
        backBtn.setOnAction( e -> back() );
        fwdBtn.setOnAction( e -> forward() );
        upBtn.setOnAction( e -> up() );

        sizeToggleBtn.getStyleClass().add( "nav-btn" );
        updateSizeToggleButton();
        sizeToggleBtn.setOnAction( e -> toggleIconSize() );

        Button refresh = new Button();
        refresh.setGraphic( strokeIcon( "M20,12 A8,8 0 1 1 17.66,6.34 M20,3 L20,8 L15,8", 17 ) );
        refresh.getStyleClass().add( "nav-btn" );
        refresh.setTooltip( new Tooltip( "Refresh (F5)" ) );
        refresh.setOnAction( e -> refreshCurrent() );

        Button newFolder = new Button();
        newFolder.setGraphic( strokeIcon( "M3,7 Q3,5 5,5 L9,5 L11,7.5 L19,7.5 Q21,7.5 21,9.5 L21,17.5 Q21,19.5 19,19.5 L5,19.5 Q3,19.5 3,17.5 Z M12,11 L12,16.5 M9.25,13.75 L14.75,13.75", 17 ) );
        newFolder.getStyleClass().add( "nav-btn" );
        newFolder.setTooltip( new Tooltip( "New folder (Ctrl+Shift+N)" ) );
        newFolder.setOnAction( e -> newFolder() );

        pathField.setPromptText( "Path..." );
        pathField.setTooltip( new Tooltip( "Address bar (Ctrl+L)" ) );
        pathField.setVisible( false );
        pathField.setManaged( false );
        pathField.setOnAction( e -> {
        File f = resolveAddressPath( pathField.getText() );
        if ( f != null && f.isDirectory() ) {
            hidePathEditor();
            go( f, true );
        }
        else {
            error( "Folder not found:\n" + pathField.getText().trim() );
            if ( current != null ) {
                pathField.setText( current.getAbsolutePath() );
            }
        }
        } );
        pathField.addEventFilter( KeyEvent.KEY_PRESSED, ev -> {
        if ( ev.getCode() == KeyCode.ESCAPE ) {
            ev.consume();
            if ( current != null ) {
                pathField.setText( current.getAbsolutePath() );
            }
            hidePathEditor();
        }
        } );
        pathField.focusedProperty().addListener( ( obs, was, is ) -> {
        if ( was && !is ) {
            hidePathEditor();
        }
        } );

        breadcrumbRow.setAlignment( Pos.CENTER_LEFT );
        breadcrumbRow.setFillHeight( false );
        breadcrumbRow.setPadding( new Insets( 0, 6, 0, 6 ) );
        breadcrumbScroll.setHbarPolicy( ScrollPane.ScrollBarPolicy.NEVER );
        breadcrumbScroll.setVbarPolicy( ScrollPane.ScrollBarPolicy.NEVER );
        breadcrumbScroll.setFitToHeight( true );
        breadcrumbScroll.setFocusTraversable( false );
        breadcrumbScroll.getStyleClass().add( "fx-breadcrumb-bar" );
        breadcrumbScroll.setTooltip( new Tooltip( "Click a folder to jump, or click empty space / Ctrl+L to edit path" ) );
        breadcrumbScroll.setOnMouseClicked( ev -> {
        if ( ev.getButton() != MouseButton.PRIMARY ) {
            return;
        }
        Node cur = ev.getTarget() instanceof Node n ? n : null;
        while ( cur != null && cur != breadcrumbScroll ) {
            if ( cur instanceof Button ) {
                return;
            }
            cur = cur.getParent();
        }
        showPathEditor();
        } );

        StackPane addressBox = new StackPane( breadcrumbScroll, pathField );
        addressBox.setMinWidth( 120 );
        addressBox.setPrefHeight( 29 );
        addressBox.setMaxHeight( 29 );

        searchField.setPromptText( "Filter..." );
        searchField.setTooltip( new Tooltip( "Filter items in this folder (Ctrl+F)" ) );
        searchField.getStyleClass().add( "search-field" );
        searchField.setMinWidth( 72 );
        searchField.setPrefWidth( 138 );
        searchField.setOnAction( e -> {
        if ( !table.getItems().isEmpty() ) {
            table.requestFocus();
            if ( table.getSelectionModel().getSelectedIndex() < 0 ) {
                table.getSelectionModel().selectFirst();
            }
        }
        } );

        searchClearBtn.getStyleClass().add( "search-clear-btn" );
        searchClearBtn.setFocusTraversable( false );
        searchClearBtn.setTooltip( new Tooltip( "Clear filter" ) );
        searchClearBtn.setVisible( false );
        searchClearBtn.managedProperty().bind( searchClearBtn.visibleProperty() );
        searchClearBtn.setOnAction( e -> searchField.clear() );

        StackPane searchBox = new StackPane( searchField, searchClearBtn );
        StackPane.setAlignment( searchClearBtn, Pos.CENTER_RIGHT );
        StackPane.setMargin( searchClearBtn, new Insets( 0, 3, 0, 0 ) );
        searchBox.setMinWidth( 96 );
        searchBox.setPrefWidth( 148 );
        searchBox.setMaxWidth( 180 );

        Button closeBtn = new Button();
        closeBtn.setGraphic( strokeIcon( "M6,6 L18,18 M18,6 L6,18", 16 ) );
        closeBtn.getStyleClass().addAll( "nav-btn", "close-btn" );
        closeBtn.setTooltip( new Tooltip( "Close (Esc)" ) );
        closeBtn.setOnAction( e -> finish( List.of() ) );

        HBox topBar = new HBox( 6, backBtn, fwdBtn, upBtn, addressBox, searchBox, sizeToggleBtn, refresh, newFolder, closeBtn );
        topBar.setAlignment( Pos.CENTER_LEFT );
        HBox.setHgrow( addressBox, Priority.ALWAYS );
        return topBar;
    }

    private void showPathEditor() {
        breadcrumbScroll.setVisible( false );
        breadcrumbScroll.setManaged( false );
        pathField.setVisible( true );
        pathField.setManaged( true );
        if ( current != null ) {
            pathField.setText( current.getAbsolutePath() );
        }
        Platform.runLater( () -> {
        win32Bridge.requestFocus( pathField );
        pathField.selectAll();
        } );
    }

    private void hidePathEditor() {
        pathField.setVisible( false );
        pathField.setManaged( false );
        breadcrumbScroll.setVisible( true );
        breadcrumbScroll.setManaged( true );
    }

    private void updateBreadcrumbs( File dir ) {
        breadcrumbRow.getChildren().clear();
        if ( dir == null ) {
            return;
        }
        List<File> chain = new ArrayList<>();
        File cursor = dir.getAbsoluteFile();
        while ( cursor != null ) {
            chain.add( 0, cursor );
            cursor = cursor.getParentFile();
        }
        for ( int i = 0; i < chain.size(); i++ ) {
            File seg = chain.get( i );
            String rawName = seg.getName();
            String label = rawName.isEmpty() ? seg.getPath().replaceAll( "[\\\\/]+$", "" ) : rawName;
            if ( label.isEmpty() ) {
                label = seg.getPath();
            }
            if ( i > 0 ) {
                Label sep = new Label( "\u203A" );
                sep.getStyleClass().add( "fx-crumb-sep" );
                breadcrumbRow.getChildren().add( sep );
            }
            Button crumb = new Button( label );
            crumb.getStyleClass().add( "fx-crumb" );
            if ( i == chain.size() - 1 ) {
                crumb.getStyleClass().add( "fx-crumb-current" );
            }
            crumb.setFocusTraversable( false );
            crumb.setTooltip( new Tooltip( seg.getAbsolutePath() ) );
            crumb.setOnAction( ev -> {
            ev.consume();
            go( seg, true );
            } );
            breadcrumbRow.getChildren().add( crumb );
        }
        Platform.runLater( () -> breadcrumbScroll.setHvalue( 1.0 ) );
    }

    private void updateSizeToggleButton() {
        if ( largeIcons ) {
            sizeToggleBtn.setGraphic( strokeIcon( "M4,6 L20,6 M4,12 L20,12 M4,18 L20,18", 16 ) );
            sizeToggleBtn.setTooltip( new Tooltip( "Switch to compact icon rows" ) );
        }
        else {
            sizeToggleBtn.setGraphic( strokeIcon( "M4,4 L10,4 L10,10 L4,10 Z M14,4 L20,4 L20,10 L14,10 Z M4,14 L10,14 L10,20 L4,20 Z M14,14 L20,14 L20,20 L14,20 Z", 15 ) );
            sizeToggleBtn.setTooltip( new Tooltip( "Switch to larger icons" ) );
        }
    }

    private void toggleIconSize() {
        largeIcons = !largeIcons;
        table.setFixedCellSize( currentRowHeight() );
        updateSizeToggleButton();
        table.refresh();
    }

    private double currentIconSize() {
        return largeIcons ? LARGE_ICON : COMPACT_ICON;
    }

    private double currentRowHeight() {
        return largeIcons ? LARGE_ROW : COMPACT_ROW;
    }

    private void refreshCurrent() {
        if ( current == null ) {
            return;
        }
        fillTree();
        go( current, false );
    }

    private File resolveAddressPath( String raw ) {
        if ( raw == null ) {
            return null;
        }
        String t = raw.trim();
        if ( t.length() >= 2 && ( ( t.startsWith( "\"" ) && t.endsWith( "\"" ) )
                                  || ( t.startsWith( "'" ) && t.endsWith( "'" ) ) ) ) {
            t = t.substring( 1, t.length() - 1 ).trim();
        }
        if ( t.isEmpty() ) {
            return null;
        }
        if ( t.equals( "~" ) ) {
            return new File( System.getProperty( "user.home" ) );
        }
        if ( t.startsWith( "~/" ) || t.startsWith( "~\\" ) ) {
            return new File( System.getProperty( "user.home" ), t.substring( 2 ) );
        }
        return new File( t );
    }

    private class FolderItem extends TreeItem<File> {
        private boolean loaded;

        FolderItem( File dir ) {
            super( dir );
        }

        @Override
        public ObservableList<TreeItem<File>> getChildren() {
            if ( !loaded ) {
                loaded = true;
                super.getChildren().setAll( loadChildren() );
            }
            return super.getChildren();
        }

        @Override
        public boolean isLeaf() {
            return loaded && super.getChildren().isEmpty();
        }

        private List<FolderItem> loadChildren() {
            File[] kids = getValue().listFiles( (FileFilter) File::isDirectory );
            if ( kids == null ) {
                return List.of();
            }
            boolean hidden = hiddenBox.isSelected();
            return Arrays.stream( kids )
                    .filter( f -> hidden || !f.isHidden() )
                    .sorted( ( a, b ) -> a.getName().compareToIgnoreCase( b.getName() ) )
                    .map( FolderItem::new )
                    .collect( Collectors.toList() );
        }
    }

    private void setupTree() {
        tree.setShowRoot( false );
        tree.setFixedCellSize( TREE_ROW );
        tree.setCellFactory( tv -> new TreeCell<>() {
            @Override
            protected void updateItem( File f, boolean empty ) {
                super.updateItem( f, empty );
                if ( empty || f == null ) {
                    setText( null );
                    setGraphic( null );
                    setTooltip( null );
                    return;
                }
                String lbl = labelFor( f );
                setText( lbl );
                setTooltip( new Tooltip( lbl ) );
                setGraphicTextGap( 7 );
                if ( f.getParentFile() == null && !labels.containsKey( f ) ) {
                    loadDisplayNameAsync( f, name -> {
                    if ( !isEmpty() && Objects.equals( getItem(), f ) && name != null && !name.isBlank() ) {
                        setText( name );
                        setTooltip( new Tooltip( name ) );
                    }
                    } );
                }
                assignShellIcon( this, f, TREE_ICON, f.getParentFile() == null );
            }
        } );
        tree.getSelectionModel().selectedItemProperty().addListener( ( o, a, b ) -> {
        if ( !syncing && b != null && b.getValue() != null ) {
            go( b.getValue(), true );
        }
        } );
    }

    private void fillTree() {
        labels.clear();
        TreeItem<File> root = new TreeItem<>();
        root.setExpanded( true );
        File home = new File( System.getProperty( "user.home" ) );
        addTop( root, "Home", home );
        for ( String n : List.of( "Desktop", "Documents", "Downloads", "Pictures", "Music", "Videos" ) ) {
            addTop( root, n, new File( home, n ) );
        }
        File[] roots = File.listRoots();
        if ( roots != null ) {
            for ( File r : roots ) {
                addTop( root, null, r );
            }
        }
        syncing = true;
        try {
            tree.setRoot( root );
        }
        finally {
            syncing = false;
        }
    }

    private void addTop( TreeItem<File> root, String label, File dir ) {
        if ( !dir.isDirectory() ) {
            return;
        }
        if ( label != null ) {
            labels.put( dir, label );
        }
        root.getChildren().add( new FolderItem( dir ) );
    }

    private String labelFor( File f ) {
        String l = labels.get( f );
        if ( l != null ) {
            return l;
        }
        String cached = DISPLAY_NAME_CACHE.get( pathKey( f ) );
        if ( cached != null && !cached.isBlank() ) {
            return cached;
        }
        return f.getName().isEmpty() ? f.getPath() : f.getName();
    }

    private void syncTree( File dir ) {
        if ( tree.getRoot() == null ) {
            return;
        }
        Path target = dir.toPath();
        TreeItem<File> best = null;
        for ( TreeItem<File> top : tree.getRoot().getChildren() ) {
            Path p = top.getValue().toPath();
            if ( target.startsWith( p )
                 && ( best == null || p.getNameCount() > best.getValue().toPath().getNameCount() ) ) {
                best = top;
            }
        }
        if ( best == null ) {
            syncing = true;
            try {
                tree.getSelectionModel().clearSelection();
            }
            finally {
                syncing = false;
            }
            return;
        }
        syncing = true;
        try {
            TreeItem<File> item = best;
            Path rel = best.getValue().toPath().relativize( target );
            for ( Path part : rel ) {
                if ( part.toString().isEmpty() ) {
                    continue;
                }
                item.setExpanded( true );
                TreeItem<File> next = null;
                for ( TreeItem<File> c : item.getChildren() ) {
                    Path fn = c.getValue().toPath().getFileName();
                    if ( fn != null && fn.equals( part ) ) {
                        next = c;
                        break;
                    }
                }
                if ( next == null ) {
                    break;
                }
                item = next;
            }
            tree.getSelectionModel().select( item );
            tree.scrollTo( Math.max( 0, tree.getRow( item ) - 3 ) );
        }
        finally {
            syncing = false;
        }
    }

    private void buildTable() {
        TableColumn<File, File> nameCol = new TableColumn<>( "Name" );
        nameCol.setCellValueFactory( c -> new ReadOnlyObjectWrapper<>( c.getValue() ) );
        nameCol.setComparator( ( a, b ) -> a.getName().compareToIgnoreCase( b.getName() ) );
        nameCol.setPrefWidth( 220 );
        nameCol.setCellFactory( c -> new TableCell<>() {
            @Override
            protected void updateItem( File f, boolean empty ) {
                super.updateItem( f, empty );
                if ( empty || f == null ) {
                    setText( null );
                    setGraphic( null );
                    setTooltip( null );
                    return;
                }
                setText( f.getName() );
                setGraphicTextGap( 10 );
                assignShellIcon( this, f, currentIconSize(), f.getParentFile() == null );
            }
        } );

        TableColumn<File, File> typeCol = new TableColumn<>( "Type" );
        typeCol.setCellValueFactory( c -> new ReadOnlyObjectWrapper<>( c.getValue() ) );
        typeCol.setComparator( ( a, b ) -> fallbackTypeDescription( a ).compareToIgnoreCase( fallbackTypeDescription( b ) ) );
        typeCol.setPrefWidth( 130 );
        typeCol.setCellFactory( c -> new TableCell<>() {
            @Override
            protected void updateItem( File f, boolean empty ) {
                super.updateItem( f, empty );
                if ( empty || f == null ) {
                    setText( null );
                    return;
                }
                String key = typeCacheKey( f );
                String cached = TYPE_CACHE.get( key );
                if ( cached != null ) {
                    setText( cached );
                    return;
                }
                setText( fallbackTypeDescription( f ) );
                loadTypeDescriptionAsync( f, key, desc -> {
                if ( !isEmpty() && Objects.equals( getItem(), f ) && desc != null && !desc.isBlank() ) {
                    setText( desc );
                }
                } );
            }
        } );

        DateFormat df = DateFormat.getDateTimeInstance( DateFormat.SHORT, DateFormat.SHORT );
        TableColumn<File, Long> dateCol = new TableColumn<>( "Date modified" );
        dateCol.setCellValueFactory( c -> new ReadOnlyObjectWrapper<>( c.getValue().lastModified() ) );
        dateCol.setPrefWidth( 138 );
        dateCol.setCellFactory( c -> new TableCell<>() {
            @Override
            protected void updateItem( Long t, boolean empty ) {
                super.updateItem( t, empty );
                setText( empty || t == null ? null : df.format( new Date( t ) ) );
            }
        } );

        TableColumn<File, Long> sizeCol = new TableColumn<>( "Size" );
        sizeCol.setCellValueFactory( c -> new ReadOnlyObjectWrapper<>( c.getValue().isFile() ? c.getValue().length() : -1L ) );
        sizeCol.setPrefWidth( 82 );
        sizeCol.setCellFactory( c -> new TableCell<>() {
            @Override
            protected void updateItem( Long s, boolean empty ) {
                super.updateItem( s, empty );
                setText( empty || s == null || s < 0 ? null : humanSize( s ) );
            }
        } );

        table.getColumns().addAll( List.of( nameCol, typeCol, dateCol, sizeCol ) );
        table.getSortOrder().add( nameCol );
        table.setFixedCellSize( currentRowHeight() );
        table.setPlaceholder( placeholderLabel );

        table.setSortPolicy( tv -> {
        Comparator<File> base = tv.getComparator();
        Comparator<File> c = ( a, b ) -> {
        boolean da = a.isDirectory(), db = b.isDirectory();
        if ( da != db ) {
            return da ? -1 : 1;
        }
        return base == null ? a.getName().compareToIgnoreCase( b.getName() ) : base.compare( a, b );
        };
        FXCollections.sort( tv.getItems(), c );
        return true;
        } );

        table.getSelectionModel().getSelectedItems().addListener( (ListChangeListener<File>) ch -> {
        updateCountLabel();
        if ( mode == Mode.DIRECTORY ) {
            File dir = table.getSelectionModel().getSelectedItem();
            if ( dir != null && dir.isDirectory() ) {
                autoText = dir.getName().isEmpty() ? dir.getPath() : dir.getName();
                nameField.setText( autoText );
            }
            return;
        }
        List<File> files = selectedFiles();
        if ( files.isEmpty() ) {
            return;
        }
        if ( mode == Mode.SAVE || !multiple ) {
            autoText = files.get( 0 ).getName();
        }
        else {
            autoText = files.stream().map( File::getName ).collect( Collectors.joining( "; " ) );
        }
        nameField.setText( autoText );
        } );

        table.setRowFactory( tv -> {
        TableRow<File> row = new TableRow<>();
        row.setOnMouseClicked( e -> {
        if ( e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && !row.isEmpty() ) {
            File f = row.getItem();
            if ( f.isDirectory() ) {
                go( f, true );
            }
            else {
                accept();
            }
        }
        } );
        row.setOnContextMenuRequested( e -> {
        if ( activeContextMenu != null ) {
            activeContextMenu.hide();
        }
        ContextMenu menu = row.isEmpty() ? buildEmptyAreaMenu() : buildItemMenu( row );
        menu.setOnHidden( ev -> {
        if ( activeContextMenu == menu ) {
            activeContextMenu = null;
        }
        } );
        activeContextMenu = menu;
        menu.show( row, e.getScreenX(), e.getScreenY() );
        e.consume();
        } );
        return row;
        } );

        table.setOnKeyPressed( e -> {
        if ( e.getCode() == KeyCode.ENTER ) {
            File s = table.getSelectionModel().getSelectedItem();
            if ( s != null && s.isDirectory() ) {
                go( s, true );
            }
            else {
                accept();
            }
            e.consume();
        }
        else if ( e.getCode() == KeyCode.BACK_SPACE ) {
            up();
            e.consume();
        }
        } );
    }

    private ContextMenu buildItemMenu( TableRow<File> row ) {
        File clicked = row.getItem();
        if ( !table.getSelectionModel().getSelectedItems().contains( clicked ) ) {
            table.getSelectionModel().clearAndSelect( row.getIndex() );
        }
        List<File> sel = selectedItems();
        boolean single = sel.size() == 1;

        ContextMenu menu = new ContextMenu();
        MenuItem openItem = new MenuItem(
                clicked.isDirectory() ? "Open folder" : ( mode == Mode.SAVE ? "Use name" : "Select" )
        );
        openItem.setOnAction( e -> {
        if ( clicked.isDirectory() ) {
            go( clicked, true );
        }
        else {
            accept();
        }
        } );

        MenuItem revealItem = new MenuItem( "Show in Explorer" );
        revealItem.setDisable( !single );
        revealItem.setOnAction( e -> openInExplorer( clicked ) );

        MenuItem copyPathItem = new MenuItem( sel.size() > 1 ? "Copy paths" : "Copy path" );
        copyPathItem.setOnAction( e -> copyPaths( sel ) );

        MenuItem renameItem = new MenuItem( "Rename" );
        renameItem.setDisable( !single );
        renameItem.setOnAction( e -> renameFile( clicked ) );

        MenuItem deleteItem = new MenuItem( sel.size() > 1 ? "Delete (" + sel.size() + " items)" : "Delete" );
        deleteItem.setOnAction( e -> deleteFiles( sel ) );

        MenuItem newFolderItem = new MenuItem( "New folder..." );
        newFolderItem.setOnAction( e -> newFolder() );

        MenuItem refreshItem = new MenuItem( "Refresh" );
        refreshItem.setOnAction( e -> refreshCurrent() );

        menu.getItems().addAll(
                openItem,
                revealItem,
                new SeparatorMenuItem(),
                renameItem,
                deleteItem,
                copyPathItem,
                new SeparatorMenuItem(),
                newFolderItem,
                refreshItem
        );
        return menu;
    }

    private ContextMenu buildEmptyAreaMenu() {
        ContextMenu menu = new ContextMenu();
        MenuItem newFolderItem = new MenuItem( "New folder..." );
        newFolderItem.setOnAction( e -> newFolder() );

        MenuItem revealFolderItem = new MenuItem( "Open folder in Explorer" );
        revealFolderItem.setDisable( current == null );
        revealFolderItem.setOnAction( e -> {
        if ( current != null ) {
            openInExplorer( current );
        }
        } );

        MenuItem refreshItem = new MenuItem( "Refresh" );
        refreshItem.setOnAction( e -> refreshCurrent() );

        menu.getItems().addAll( newFolderItem, revealFolderItem, new SeparatorMenuItem(), refreshItem );
        return menu;
    }

    private GridPane buildBottom() {
        win32Bridge.attachFocus( nameField, pathField, searchField );
        nameField.setOnAction( e -> accept() );
        nameField.setMinWidth( 0 );
        nameField.setPrefWidth( 0 );
        nameField.setMaxWidth( Double.MAX_VALUE );

        Button ok = okBtn;
        ok.setText( switch ( mode ) {
            case OPEN -> "Open";
            case SAVE -> "Save";
            case DIRECTORY -> "Select Folder";
        } );
        ok.setMinWidth( 100 );
        if ( !ok.getStyleClass().contains( "fx-primary-btn" ) ) {
            ok.getStyleClass().add( "fx-primary-btn" );
        }
        ok.setOnAction( e -> accept() );
        enterFires( ok );

        Button cancel = new Button( "Cancel" );
        cancel.setMinWidth( 100 );
        cancel.setOnAction( e -> finish( List.of() ) );
        enterFires( cancel );

        countLabel.getStyleClass().add( "muted" );
        HBox left = new HBox( 18, hiddenBox, countLabel );
        left.setAlignment( Pos.CENTER_LEFT );
        Region spacer = new Region();
        HBox.setHgrow( spacer, Priority.ALWAYS );
        spacer.setMaxWidth( Double.MAX_VALUE );
        spacer.setMouseTransparent( true );

        bar = new HBox( 8, left, spacer, ok, cancel );
        bar.setAlignment( Pos.CENTER_LEFT );
        bar.setMinWidth( 0 );
        bar.setMaxWidth( Double.MAX_VALUE );

        nameLbl.setText( mode == Mode.DIRECTORY ? "Folder" : "File name" );
        Label typeLbl = new Label( "Type" );
        nameLbl.getStyleClass().add( "muted" );
        typeLbl.getStyleClass().add( "muted" );
        nameLbl.setMinWidth( 72 );
        filterBox.setDisable( mode == Mode.DIRECTORY );

        GridPane g = new GridPane();
        g.setHgap( 10 );
        g.setVgap( 10 );
        g.setMinWidth( 0 );
        ColumnConstraints c0 = new ColumnConstraints();
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setMinWidth( 0 );
        c1.setFillWidth( true );
        c1.setHgrow( Priority.ALWAYS );
        g.getColumnConstraints().addAll( c0, c1 );
        g.add( nameLbl, 0, 0 );
        g.add( nameField, 1, 0 );
        g.add( typeLbl, 0, 1 );
        g.add( filterBox, 1, 1 );
        g.add( bar, 0, 2, 2, 1 );
        GridPane.setMargin( bar, new Insets( 4, 0, 0, 0 ) );
        return g;
    }

    private void go( File dir, boolean record ) {
        if ( dir == null ) {
            return;
        }
        dir = dir.getAbsoluteFile();
        File[] kids = dir.isDirectory() ? dir.listFiles() : null;
        if ( kids == null ) {
            error( "Cannot open folder:\n" + dir );
            if ( current != null ) {
                pathField.setText( current.getAbsolutePath() );
            }
            return;
        }
        boolean changedDir = current == null || !current.equals( dir );
        List<File> prevSelected = changedDir ? List.of() : selectedItems();
        if ( record && current != null && !current.equals( dir ) ) {
            backStack.push( current );
            fwdStack.clear();
        }
        current = dir;
        pathField.setText( dir.getPath() );
        updateBreadcrumbs( dir );
        if ( changedDir && !searchField.getText().isEmpty() ) {
            searchField.clear();
        }

        if ( mode == Mode.DIRECTORY ) {
            autoText = dir.getName().isEmpty() ? dir.getPath() : dir.getName();
            nameField.setText( autoText );
        }
        else if ( mode == Mode.OPEN && nameField.getText().equals( autoText ) ) {
            nameField.clear();
            autoText = "";
        }

        boolean hidden = hiddenBox.isSelected();
        allItems.clear();
        for ( File f : kids ) {
            if ( !hidden && f.isHidden() ) {
                continue;
            }
            if ( mode == Mode.DIRECTORY ) {
                if ( f.isDirectory() ) {
                    allItems.add( f );
                }
            }
            else if ( f.isDirectory() || matches( f ) ) {
                allItems.add( f );
            }
        }
        applySearchFilter();
        if ( changedDir ) {
            table.scrollTo( 0 );
        }
        else if ( !prevSelected.isEmpty() ) {
            for ( File f : prevSelected ) {
                int idx = table.getItems().indexOf( f );
                if ( idx >= 0 ) {
                    table.getSelectionModel().select( idx );
                }
            }
        }
        updateNavButtons();
        syncTree( dir );
    }

    private void applySearchFilter() {
        String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase( Locale.ROOT );
        List<File> shown;
        if ( query.isEmpty() ) {
            shown = allItems;
            placeholderLabel.setText( "This folder is empty" );
        }
        else {
            shown = new ArrayList<>();
            for ( File f : allItems ) {
                if ( f.getName().toLowerCase( Locale.ROOT ).contains( query ) ) {
                    shown.add( f );
                }
            }
            placeholderLabel.setText( "No items match \"" + searchField.getText().trim() + "\"" );
        }
        table.getItems().setAll( shown );
        table.sort();
        updateCountLabel();
    }

    private void updateCountLabel() {
        int shown = table.getItems().size();
        int total = allItems.size();
        int sel = selectedItems().size();
        String base = ( shown != total )
                      ? shown + " / " + total + ( total == 1 ? " item" : " items" )
                      : total + ( total == 1 ? " item" : " items" );
        countLabel.setText( sel > 1 ? base + " (" + sel + " selected)" : base );
    }

    private void back() {
        if ( backStack.isEmpty() ) {
            return;
        }
        fwdStack.push( current );
        go( backStack.pop(), false );
    }

    private void forward() {
        if ( fwdStack.isEmpty() ) {
            return;
        }
        backStack.push( current );
        go( fwdStack.pop(), false );
    }

    private void up() {
        File p = current == null ? null : current.getParentFile();
        if ( p != null ) {
            go( p, true );
        }
    }

    private void updateNavButtons() {
        backBtn.setDisable( backStack.isEmpty() );
        fwdBtn.setDisable( fwdStack.isEmpty() );
        upBtn.setDisable( current == null || current.getParentFile() == null );
    }

    private void newFolder() {
        if ( current == null ) {
            return;
        }
        prompt( "New folder", "Folder name:", "New folder", -1, n -> {
        if ( !isValidItemName( n ) ) {
            error( "Invalid folder name:\n" + n );
            return;
        }
        File f = new File( current, n );
        if ( f.mkdir() ) {
            fillTree();
            go( current, false );
            int idx = table.getItems().indexOf( f );
            if ( idx >= 0 ) {
                table.getSelectionModel().clearAndSelect( idx );
                table.scrollTo( idx );
            }
        }
        else {
            error( "Could not create folder:\n" + f );
        }
        } );
    }

    private void renameSelected() {
        File f = table.getSelectionModel().getSelectedItem();
        if ( f != null ) {
            renameFile( f );
        }
    }

    private void renameFile( File target ) {
        if ( target == null || target.getParentFile() == null ) {
            return;
        }
        String oldName = target.getName();
        int selectEnd = -1;
        if ( target.isFile() ) {
            int dot = oldName.lastIndexOf( '.' );
            if ( dot > 0 ) {
                selectEnd = dot;
            }
        }
        prompt( "Rename", "New name:", oldName, selectEnd, newName -> {
        if ( newName.equals( oldName ) ) {
            return;
        }
        if ( !isValidItemName( newName ) ) {
            error( "Invalid name:\n" + newName );
            return;
        }
        File dest = new File( target.getParentFile(), newName );
        if ( dest.exists() ) {
            error( "An item named \"" + newName + "\" already exists." );
            return;
        }
        if ( target.renameTo( dest ) ) {
            if ( target.isDirectory() ) {
                fillTree();
            }
            go( current, false );
            int idx = table.getItems().indexOf( dest );
            if ( idx >= 0 ) {
                table.getSelectionModel().clearAndSelect( idx );
                table.scrollTo( idx );
            }
        }
        else {
            error( "Could not rename:\n" + oldName );
        }
        } );
    }

    private void deleteSelected() {
        List<File> sel = selectedItems();
        if ( !sel.isEmpty() ) {
            deleteFiles( sel );
        }
    }

    private void deleteFiles( List<File> files ) {
        if ( files == null || files.isEmpty() ) {
            return;
        }
        boolean canTrash = Desktop.isDesktopSupported()
                           && Desktop.getDesktop().isSupported( Desktop.Action.MOVE_TO_TRASH );
        String msg = files.size() == 1
                     ? ( canTrash ? "Move \"" + files.get( 0 ).getName() + "\" to the Recycle Bin?"
                                  : "Permanently delete \"" + files.get( 0 ).getName() + "\"?" )
                     : ( canTrash ? "Move " + files.size() + " selected items to the Recycle Bin?"
                                  : "Permanently delete " + files.size() + " selected items?" );
        confirm( canTrash ? "Move to Recycle Bin" : "Confirm Delete", msg, () -> {
        List<String> failed = new ArrayList<>();
        boolean hadDir = false;
        for ( File f : files ) {
            if ( f.isDirectory() ) {
                hadDir = true;
            }
            boolean ok = false;
            if ( canTrash ) {
                try {
                    ok = Desktop.getDesktop().moveToTrash( f );
                }
                catch ( Exception ignored ) {
                    ok = false;
                }
            }
            if ( !ok ) {
                try {
                    ok = Files.deleteIfExists( f.toPath() );
                }
                catch ( IOException ignored ) {
                    ok = false;
                }
            }
            if ( !ok ) {
                failed.add( f.getName() );
            }
        }
        if ( hadDir ) {
            fillTree();
        }
        go( current, false );
        if ( !failed.isEmpty() ) {
            error( "Could not delete:\n" + String.join( "\n", failed ) );
        }
        } );
    }

    private void copyPaths( List<File> files ) {
        if ( files == null || files.isEmpty() ) {
            return;
        }
        String text = files.stream().map( File::getAbsolutePath ).collect( Collectors.joining( System.lineSeparator() ) );
        ClipboardContent content = new ClipboardContent();
        content.putString( text );
        Clipboard.getSystemClipboard().setContent( content );
    }

    private void openInExplorer( File target ) {
        if ( target == null || !target.exists() ) {
            return;
        }
        ICON_EXECUTOR.execute( () -> {
        try {
            if ( IS_WINDOWS && target.isFile() ) {
                new ProcessBuilder( "explorer.exe", "/select," + target.getAbsolutePath() ).start();
            }
            else if ( Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported( Desktop.Action.OPEN ) ) {
                Desktop.getDesktop().open( target.isDirectory() ? target : target.getParentFile() );
            }
            else {
                Platform.runLater( () -> error( "Opening system file manager is not supported here." ) );
            }
        }
        catch ( Exception ex ) {
            Platform.runLater( () -> error( "Could not open in Explorer:\n" + target ) );
        }
        } );
    }

    private static boolean isValidItemName( String name ) {
        if ( name == null || name.isBlank() || name.equals( "." ) || name.equals( ".." ) ) {
            return false;
        }
        for ( int i = 0; i < name.length(); i++ ) {
            char c = name.charAt( i );
            if ( c < 32 || ( IS_WINDOWS && "<>:\"/\\|?*".indexOf( c ) >= 0 )
                 || ( !IS_WINDOWS && c == '/' ) ) {
                return false;
            }
        }
        return !IS_WINDOWS || ( !name.endsWith( "." ) && !name.endsWith( " " ) );
    }

    private void accept() {
        String text = nameField.getText().trim();

        if ( mode == Mode.DIRECTORY ) {
            if ( text.isEmpty() ) {
                if ( current != null && current.isDirectory() ) {
                    finish( List.of( current ) );
                }
                return;
            }
            File selected = table.getSelectionModel().getSelectedItem();
            if ( selected != null && selected.isDirectory() && text.equals( autoText ) ) {
                finish( List.of( selected ) );
                return;
            }
            if ( current != null && text.equals( autoText )
                 && text.equals( current.getName().isEmpty() ? current.getPath() : current.getName() ) ) {
                finish( List.of( current ) );
                return;
            }
            File f = resolve( text );
            if ( f == null ) {
                return;
            }
            if ( !f.isDirectory() ) {
                error( "Folder not found:\n" + f );
                return;
            }
            finish( List.of( f ) );
            return;
        }

        if ( mode == Mode.OPEN ) {
            if ( multiple && !text.isEmpty() && text.equals( autoText ) ) {
                List<File> files = selectedFiles();
                if ( !files.isEmpty() ) {
                    finish( files );
                    return;
                }
            }
            if ( text.isEmpty() ) {
                File s = table.getSelectionModel().getSelectedItem();
                if ( s != null && s.isDirectory() ) {
                    go( s, true );
                }
                return;
            }
            File f = resolve( text );
            if ( f == null ) {
                return;
            }
            if ( f.isDirectory() ) {
                go( f, true );
                nameField.clear();
                return;
            }
            if ( !f.isFile() ) {
                error( "File not found:\n" + f );
                return;
            }
            finish( List.of( f ) );
        }
        else {
            if ( text.isEmpty() ) {
                error( "Enter a file name." );
                return;
            }
            File f = resolve( text );
            if ( f == null ) {
                return;
            }
            if ( f.isDirectory() ) {
                go( f, true );
                nameField.clear();
                return;
            }
            File target = withDefaultExtension( f );
            File parent = target.getParentFile();
            if ( parent == null || !parent.isDirectory() ) {
                error( "Folder does not exist:\n" + parent );
                return;
            }
            if ( target.exists() ) {
                confirm( "Confirm Save",
                        target.getName() + " already exists.\nDo you want to replace it?",
                        () -> finish( List.of( target ) ) );
                return;
            }
            finish( List.of( target ) );
        }
    }

    private File resolve( String text ) {
        try {
            File f = new File( text );
            File r = f.isAbsolute() ? f : new File( current, text );
            r.toPath();
            return r;
        }
        catch ( InvalidPathException e ) {
            error( "Invalid file name:\n" + text );
            return null;
        }
    }

    private File withDefaultExtension( File f ) {
        ExtensionFilter flt = filterBox.getValue();
        if ( flt == null || f.getName().contains( "." ) ) {
            return f;
        }
        for ( String p : flt.getExtensions() ) {
            if ( p.startsWith( "*." ) && !p.equals( "*.*" ) && p.length() > 2 ) {
                return new File( f.getParentFile(), f.getName() + p.substring( 1 ) );
            }
        }
        return f;
    }

    private StackPane popup( String title, Node body, Button... buttons ) {
        Label t = new Label( title );
        t.getStyleClass().add( "popup-title" );
        HBox btns = new HBox( 8, buttons );
        btns.setAlignment( Pos.CENTER_RIGHT );

        VBox box = new VBox( 12, t, body, btns );
        box.getStyleClass().add( "popup-card" );
        box.setPrefWidth( 360 );
        box.setMaxSize( Region.USE_PREF_SIZE, Region.USE_PREF_SIZE );

        StackPane overlay = new StackPane( box );
        overlay.getStyleClass().add( "fx-scrim" );
        getChildren().add( overlay );
        popups.push( overlay );
        return overlay;
    }

    private void closePopup( Node overlay ) {
        popups.remove( overlay );
        getChildren().remove( overlay );
        if ( popups.isEmpty() ) {
            Platform.runLater( () -> win32Bridge.requestFocus( nameField ) );
        }
    }

    private void error( String msg ) {
        Label l = new Label( msg );
        l.setWrapText( true );
        Button ok = new Button( "OK" );
        ok.setMinWidth( 80 );
        enterFires( ok );
        StackPane p = popup( "Error", l, ok );
        ok.setOnAction( e -> closePopup( p ) );
        Platform.runLater( ok::requestFocus );
    }

    private void confirm( String title, String msg, Runnable onYes ) {
        Label l = new Label( msg );
        l.setWrapText( true );
        Button yes = new Button( "Yes" );
        Button no = new Button( "No" );
        yes.setMinWidth( 80 );
        no.setMinWidth( 80 );
        enterFires( yes );
        enterFires( no );
        StackPane p = popup( title, l, yes, no );
        yes.setOnAction( e -> {
        closePopup( p );
        onYes.run();
        } );
        no.setOnAction( e -> closePopup( p ) );
        Platform.runLater( no::requestFocus );
    }

    private void prompt( String title, String label, String initial, int selectEnd, Consumer<String> onOk ) {
        Label l = new Label( label );
        TextField field = new TextField( initial );
        win32Bridge.attachFocus( field );
        VBox body = new VBox( 6, l, field );
        Button ok = new Button( "OK" );
        Button cancel = new Button( "Cancel" );
        ok.setMinWidth( 80 );
        cancel.setMinWidth( 80 );
        enterFires( ok );
        enterFires( cancel );
        StackPane p = popup( title, body, ok, cancel );
        Runnable submit = () -> {
        String s = field.getText().trim();
        if ( s.isEmpty() ) {
            return;
        }
        closePopup( p );
        onOk.accept( s );
        };
        ok.setOnAction( e -> submit.run() );
        field.setOnAction( e -> submit.run() );
        cancel.setOnAction( e -> closePopup( p ) );
        Platform.runLater( () -> {
        win32Bridge.requestFocus( field );
        if ( selectEnd > 0 && selectEnd < field.getLength() ) {
            field.selectRange( 0, selectEnd );
        }
        else {
            field.selectAll();
        }
        } );
    }

    private static void enterFires( Button b ) {
        b.setOnKeyPressed( e -> {
        if ( e.getCode() == KeyCode.ENTER ) {
            b.fire();
            e.consume();
        }
        } );
    }

    private List<File> selectedItems() {
        return table.getSelectionModel().getSelectedItems().stream()
                .filter( Objects::nonNull )
                .collect( Collectors.toList() );
    }

    private List<File> selectedFiles() {
        return table.getSelectionModel().getSelectedItems().stream()
                .filter( f -> f != null && f.isFile() )
                .collect( Collectors.toList() );
    }

    private boolean matches( File f ) {
        ExtensionFilter flt = filterBox.getValue();
        if ( flt == null ) {
            return true;
        }
        String name = f.getName().toLowerCase();
        for ( String p : flt.getExtensions() ) {
            if ( p.equals( "*" ) || p.equals( "*.*" ) ) {
                return true;
            }
            String suffix = ( p.startsWith( "*" ) ? p.substring( 1 ) : p ).toLowerCase();
            if ( name.endsWith( suffix ) ) {
                return true;
            }
        }
        return false;
    }

    private static String humanSize( long bytes ) {
        if ( bytes < 1024 ) {
            return bytes + " B";
        }
        String[] units = { "KB", "MB", "GB", "TB" };
        double v = bytes;
        int i = -1;
        do {
            v /= 1024;
            i++;
        }
        while ( v >= 1024 && i < units.length - 1 );
        return String.format( "%.1f %s", v, units[ i ] );
    }

    private static Node sized( Node content, double size ) {
        double s = size / 24.0;
        content.setScaleX( s );
        content.setScaleY( s );
        StackPane p = new StackPane( new Group( content ) );
        p.setMinSize( size, size );
        p.setPrefSize( size, size );
        p.setMaxSize( size, size );
        return p;
    }

    private static SVGPath shape( String d, Color fill ) {
        SVGPath p = new SVGPath();
        p.setContent( d );
        p.setFill( fill );
        return p;
    }

    private static FileSystemView fsv() {
        FileSystemView v = fileSystemView;
        if ( v == null ) {
            synchronized ( FSV_LOCK ) {
                v = fileSystemView;
                if ( v == null ) {
                    v = FileSystemView.getFileSystemView();
                    fileSystemView = v;
                }
            }
        }
        return v;
    }

    private static String pathKey( File f ) {
        return f.getAbsolutePath().toLowerCase( Locale.ROOT );
    }

    private static String extensionOf( File f ) {
        String name = f.getName();
        int dot = name.lastIndexOf( '.' );
        if ( dot < 0 || dot == name.length() - 1 ) {
            return "";
        }
        return name.substring( dot + 1 ).toLowerCase( Locale.ROOT );
    }

    private static String iconCacheKey( File f, int reqPx ) {
        String sizeTag = reqPx + "@";
        if ( f.getParentFile() == null ) {
            return sizeTag + "root:" + pathKey( f );
        }
        if ( f.isDirectory() ) {
            if ( new File( f, "desktop.ini" ).exists() ) {
                return sizeTag + "dir:" + pathKey( f );
            }
            return sizeTag + "dir:<default>";
        }
        String ext = extensionOf( f );
        if ( UNIQUE_ICON_EXTENSIONS.contains( ext ) ) {
            return sizeTag + "file:" + pathKey( f );
        }
        return sizeTag + ( ext.isEmpty() ? "ext:<none>" : "ext:" + ext );
    }

    private static String typeCacheKey( File f ) {
        if ( f.getParentFile() == null ) {
            return "root:" + pathKey( f );
        }
        if ( f.isDirectory() ) {
            return "dir:<default>";
        }
        String ext = extensionOf( f );
        return ext.isEmpty() ? "ext:<none>" : "ext:" + ext;
    }

    private static String fallbackTypeDescription( File f ) {
        if ( f.getParentFile() == null ) {
            return "Drive";
        }
        if ( f.isDirectory() ) {
            return "Folder";
        }
        String ext = extensionOf( f );
        return ext.isEmpty() ? "File" : ext.toUpperCase( Locale.ROOT ) + " File";
    }

    private static ImageView imageViewFor( Image img, double size ) {
        ImageView iv = new ImageView( img );
        iv.setFitWidth( size );
        iv.setFitHeight( size );
        iv.setPreserveRatio( true );
        iv.setSmooth( true );
        return iv;
    }

    private static Node fallbackGraphic( File f, double size, boolean isDrive ) {
        if ( isDrive ) {
            return driveIcon( size );
        }
        return f.isDirectory() ? folderIcon( size ) : fileIcon( size );
    }

    private static void assignShellIcon( javafx.scene.control.IndexedCell<File> cell, File f, double size, boolean isDrive ) {
        int reqPx = (int) Math.max( 32, Math.round( size * 2 ) );
        String key = iconCacheKey( f, reqPx );
        Image cached = ICON_CACHE.get( key );
        if ( cached != null ) {
            cell.setGraphic( imageViewFor( cached, size ) );
            return;
        }
        cell.setGraphic( fallbackGraphic( f, size, isDrive ) );
        if ( MISSING_ICONS.contains( key ) ) {
            return;
        }
        ICON_EXECUTOR.execute( () -> {
        Image loaded = ICON_CACHE.get( key );
        if ( loaded == null && !MISSING_ICONS.contains( key ) ) {
            loaded = loadNativeIcon( f, reqPx );
            if ( loaded != null ) {
                if ( ICON_CACHE.size() >= MAX_ICON_CACHE ) {
                    ICON_CACHE.clear();
                }
                ICON_CACHE.put( key, loaded );
            }
            else {
                MISSING_ICONS.add( key );
            }
        }
        Image finalImg = loaded;
        if ( finalImg != null ) {
            Platform.runLater( () -> {
            if ( !cell.isEmpty() && Objects.equals( cell.getItem(), f ) ) {
                cell.setGraphic( imageViewFor( finalImg, size ) );
            }
            } );
        }
        } );
    }

    private static Image loadNativeIcon( File f, int reqPx ) {
        try {
            synchronized ( FSV_LOCK ) {
                FileSystemView view = fsv();
                Icon icon = null;
                try {
                    icon = view.getSystemIcon( f, reqPx, reqPx );
                }
                catch ( Throwable ignored ) {
                    icon = null;
                }
                if ( icon == null || icon.getIconWidth() <= 0 || icon.getIconHeight() <= 0 ) {
                    icon = view.getSystemIcon( f );
                }
                if ( icon == null || icon.getIconWidth() <= 0 || icon.getIconHeight() <= 0 ) {
                    return null;
                }
                int w = icon.getIconWidth();
                int h = icon.getIconHeight();
                BufferedImage bi = new BufferedImage( w, h, BufferedImage.TYPE_INT_ARGB );
                Graphics2D g2 = bi.createGraphics();
                try {
                    g2.setRenderingHint( RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC );
                    g2.setRenderingHint( RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON );
                    g2.setRenderingHint( RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY );
                    icon.paintIcon( null, g2, 0, 0 );
                }
                finally {
                    g2.dispose();
                }
                return SwingFXUtils.toFXImage( bi, null );
            }
        }
        catch ( Throwable ignored ) {
            return null;
        }
    }

    private static void loadTypeDescriptionAsync( File f, String key, Consumer<String> onLoaded ) {
        ICON_EXECUTOR.execute( () -> {
        String desc = TYPE_CACHE.get( key );
        if ( desc == null ) {
            try {
                synchronized ( FSV_LOCK ) {
                    desc = fsv().getSystemTypeDescription( f );
                }
            }
            catch ( Throwable ignored ) {
                desc = null;
            }
            if ( desc == null || desc.isBlank() ) {
                desc = fallbackTypeDescription( f );
            }
            if ( TYPE_CACHE.size() >= MAX_TYPE_CACHE ) {
                TYPE_CACHE.clear();
            }
            TYPE_CACHE.put( key, desc );
        }
        String result = desc;
        Platform.runLater( () -> onLoaded.accept( result ) );
        } );
    }

    private static void loadDisplayNameAsync( File f, Consumer<String> onLoaded ) {
        String key = pathKey( f );
        String cached = DISPLAY_NAME_CACHE.get( key );
        if ( cached != null ) {
            onLoaded.accept( cached );
            return;
        }
        ICON_EXECUTOR.execute( () -> {
        String name = null;
        try {
            synchronized ( FSV_LOCK ) {
                name = fsv().getSystemDisplayName( f );
            }
        }
        catch ( Throwable ignored ) {
            name = null;
        }
        if ( name != null && !name.isBlank() ) {
            DISPLAY_NAME_CACHE.put( key, name );
            String result = name;
            Platform.runLater( () -> onLoaded.accept( result ) );
        }
        } );
    }

    private static Node folderIcon( double size ) {
        SVGPath back = shape( "M2,6 Q2,4 4,4 L9.5,4 L12,6.5 L20,6.5 Q22,6.5 22,8.5 L22,18 Q22,20 20,20 L4,20 Q2,20 2,18 Z", FOLDER_BACK );
        SVGPath front = shape( "M2,10 Q2,8.5 3.5,8.5 L20.5,8.5 Q22,8.5 22,10 L22,18 Q22,20 20,20 L4,20 Q2,20 2,18 Z", FOLDER_FRONT );
        return sized( new Group( back, front ), size );
    }

    private static Node fileIcon( double size ) {
        SVGPath page = shape( "M6,2 L14,2 L19,7 L19,21 Q19,22 18,22 L6,22 Q5,22 5,21 L5,3 Q5,2 6,2 Z", Color.web( "#AEB8C6" ) );
        SVGPath fold = shape( "M14,2 L14,6 Q14,7 15,7 L19,7 Z", Color.web( "#7F8A99" ) );
        return sized( new Group( page, fold ), size );
    }

    private static Node driveIcon( double size ) {
        SVGPath body = shape( "M3,13 L5.2,6 Q5.6,5 6.7,5 L17.3,5 Q18.4,5 18.8,6 L21,13 L21,18 Q21,19 20,19 L4,19 Q3,19 3,18 Z", Color.web( "#8FA3BA" ) );
        Circle led = new Circle( 17.5, 16, 1.2, Color.web( "#5CD68A" ) );
        return sized( new Group( body, led ), size );
    }

    private static Node strokeIcon( String d, double size ) {
        SVGPath p = new SVGPath();
        p.setContent( d );
        p.setFill( null );
        p.setStrokeWidth( 2 );
        p.setStrokeLineCap( StrokeLineCap.ROUND );
        p.setStrokeLineJoin( StrokeLineJoin.ROUND );
        p.getStyleClass().add( "fx-stroke-icon" );
        return sized( p, size );
    }

    private String css() {
        if ( cssUrl == null ) {
            try {
                Path p = Files.createTempFile( "fxfiledialog", ".css" );
                Files.writeString( p, CSS, StandardCharsets.UTF_8 );
                p.toFile().deleteOnExit();
                cssUrl = p.toUri().toString();
            }
            catch ( IOException e ) {
                cssUrl = "data:text/css;base64,"
                         + Base64.getEncoder().encodeToString( CSS.getBytes( StandardCharsets.UTF_8 ) );
            }
        }
        return cssUrl;
    }

    private static final String CSS = """
        .fx-file-dialog {
            -fx-base: -kb-surface;
            -fx-background: transparent;
            -fx-control-inner-background: -kb-fd-surface;
            -fx-control-inner-background-alt: -kb-fd-surface;
            -fx-text-base-color: -text;
            -fx-text-inner-color: -text;
            -fx-accent: -accent;
            -fx-focus-color: -accent;
            -fx-faint-focus-color: transparent;
            -fx-selection-bar: -accent;
            -fx-selection-bar-non-focused: -kb-menu-hover-bg;
            -fx-table-cell-border-color: transparent;
            -fx-font-family: "Segoe UI", "Inter", "Helvetica Neue", sans-serif;
            -fx-font-size: 13px;
            -kb-fd-surface: -kb-surface;
            -kb-fd-header: -kb-surface;
            -kb-fd-border: -kb-border-subtle;
            -kb-fd-prompt: -text-dim;
        }
        .fx-stroke-icon { -fx-fill: transparent; -fx-stroke: -btn-text; }
        .fx-scrim { -fx-background-color: rgba(0, 0, 0, 0.45); -fx-background-radius: 12; }
        .fx-card {
            -fx-background-color: -kb-outline, -kb-outer;
            -fx-background-insets: 0, 1;
            -fx-background-radius: 12, 11;
            -fx-effect: dropshadow(gaussian, rgba(0, 0, 0, 0.45), 16, 0.25, 0, 4);
        }
        .muted { -fx-text-fill: -text-dim; }
        .label { -fx-text-fill: -text; }
        .dialog-title { -fx-text-fill: -text; -fx-font-size: 16px; -fx-font-weight: bold; }
        .text-field {
            -fx-background-color: -kb-fd-border, -kb-fd-surface;
            -fx-background-insets: 0, 1;
            -fx-background-radius: 5, 4;
            -fx-border-color: transparent;
            -fx-text-fill: -text;
            -fx-text-inner-color: -text;
            -fx-prompt-text-fill: -kb-fd-prompt;
            -fx-highlight-fill: -accent;
            -fx-highlight-text-fill: -accent-text;
            -fx-padding: 4 6 4 10;
        }
        .text-field:focused { -fx-background-color: -accent, -kb-fd-surface; }
        .fx-breadcrumb-bar {
            -fx-background-color: -kb-fd-border, -kb-fd-surface;
            -fx-background-insets: 0, 1;
            -fx-background-radius: 5, 4;
            -fx-border-color: transparent;
            -fx-padding: 0;
            -fx-cursor: text;
        }
        .fx-breadcrumb-bar > .viewport {
            -fx-background-color: transparent;
        }
        .fx-file-dialog .fx-crumb {
            -fx-background-color: transparent;
            -fx-background-insets: 0;
            -fx-background-radius: 4;
            -fx-border-color: transparent;
            -fx-text-fill: -text;
            -fx-font-weight: normal;
            -fx-font-size: 12.5px;
            -fx-padding: 2 5 2 5;
            -fx-cursor: hand;
        }
        .fx-file-dialog .fx-crumb:hover {
            -fx-background-color: -kb-menu-hover-bg;
            -fx-text-fill: -kb-menu-hover-text;
        }
        .fx-file-dialog .fx-crumb.fx-crumb-current {
            -fx-font-weight: bold;
        }
        .fx-file-dialog .fx-crumb-sep {
            -fx-text-fill: -text-dim;
            -fx-font-size: 13px;
            -fx-padding: 0 1 1 1;
        }
        .button {
            -fx-background-color: -btn-outline, linear-gradient(to bottom, -btn-top, -btn-bottom);
            -fx-background-insets: 0, 1;
            -fx-background-radius: 5, 4;
            -fx-border-color: transparent;
            -fx-text-fill: -btn-text;
            -fx-font-weight: bold;
            -fx-padding: 4 10 4 10;
            -fx-cursor: hand;
        }
        .button:hover { -fx-background-color: -btn-outline, linear-gradient(to bottom, -btn-hover-top, -btn-hover-bottom); }
        .button:pressed { -fx-background-color: -btn-outline, linear-gradient(to bottom, -btn-bottom, -btn-top); }
        .button:focused { -fx-background-color: -accent, linear-gradient(to bottom, -btn-top, -btn-bottom); }
        .button:disabled { -fx-opacity: 0.4; }
        .button.fx-primary-btn {
            -fx-background-color: derive(-accent, -24%), linear-gradient(to bottom, derive(-accent, 14%), -accent);
            -fx-text-fill: -accent-text;
        }
        .button.fx-primary-btn:hover {
            -fx-background-color: derive(-accent, -28%), linear-gradient(to bottom, derive(-accent, 22%), derive(-accent, 4%));
        }
        .button.fx-primary-btn:pressed {
            -fx-background-color: derive(-accent, -30%), linear-gradient(to bottom, derive(-accent, -8%), -accent);
        }
        .button.fx-primary-btn:focused {
            -fx-background-color: derive(-accent, -36%), linear-gradient(to bottom, derive(-accent, 14%), -accent);
        }
        .nav-btn { -fx-padding: 4 2 4 2; -fx-min-width: 34px; -fx-pref-width: 34px; -fx-pref-height: 29px; }
        .search-field { -fx-padding: 4 22 4 9; }
        .search-clear-btn {
            -fx-background-color: transparent;
            -fx-background-insets: 0;
            -fx-background-radius: 10;
            -fx-text-fill: -text-dim;
            -fx-font-size: 13px;
            -fx-font-weight: bold;
            -fx-padding: 0 5 1 5;
            -fx-min-width: 18px;
            -fx-min-height: 18px;
            -fx-cursor: hand;
        }
        .search-clear-btn:hover { -fx-background-color: -kb-menu-hover-bg; -fx-text-fill: -text; }
        .search-clear-btn:pressed { -fx-background-color: -kb-border-subtle; }
        .search-clear-btn:focused { -fx-background-color: transparent; }
        .nav-btn.close-btn {
            -fx-min-width: 28px;
            -fx-pref-width: 28px;
            -fx-max-width: 28px;
            -fx-min-height: 28px;
            -fx-pref-height: 28px;
            -fx-max-height: 28px;
            -fx-padding: 0;
            -fx-background-color: rgba(127, 29, 29, 0.55), linear-gradient(to bottom, #ef4444, #dc2626);
            -fx-background-insets: 0, 1;
            -fx-background-radius: 50, 50;
        }
        .nav-btn.close-btn:hover {
            -fx-background-color: rgba(153, 27, 27, 0.65), linear-gradient(to bottom, #f87171, #ef4444);
        }
        .nav-btn.close-btn:pressed {
            -fx-background-color: rgba(127, 29, 29, 0.72), linear-gradient(to bottom, #dc2626, #b91c1c);
        }
        .nav-btn.close-btn .fx-stroke-icon { -fx-stroke: white; }
        .combo-box-base {
            -fx-background-color: -btn-outline, linear-gradient(to bottom, -btn-top, -btn-bottom);
            -fx-background-insets: 0, 1;
            -fx-background-radius: 6, 5;
            -fx-border-color: transparent;
        }
        .combo-box-base:hover { -fx-background-color: -btn-outline, linear-gradient(to bottom, -btn-hover-top, -btn-hover-bottom); }
        .combo-box-base:focused { -fx-background-color: -accent, linear-gradient(to bottom, -btn-top, -btn-bottom); }
        .combo-box-base .arrow-button { -fx-background-color: transparent; }
        .combo-box-base .arrow { -fx-background-color: -btn-text; }
        .combo-box .list-cell {
            -fx-background-color: transparent;
            -fx-text-fill: -btn-text;
            -fx-font-weight: bold;
            -fx-padding: 4 4 4 10;
        }
        .combo-box-popup > .list-view {
            -fx-background-color: -kb-outline, -kb-menu-bg;
            -fx-background-insets: 0, 1;
            -fx-background-radius: 6, 5;
            -fx-border-color: transparent;
            -fx-padding: 4;
        }
        .combo-box-popup .list-cell {
            -fx-background-color: transparent;
            -fx-background-radius: 4;
            -fx-text-fill: -text;
            -fx-padding: 4 8;
        }
        .combo-box-popup .list-cell:hover,
        .combo-box-popup .list-cell:filled:selected {
            -fx-background-color: -kb-menu-hover-bg;
            -fx-text-fill: -kb-menu-hover-text;
        }
        .check-box { -fx-text-fill: -text; }
        .check-box .box {
            -fx-background-color: -kb-fd-border, -kb-fd-surface;
            -fx-background-insets: 0, 1;
            -fx-background-radius: 5, 4;
            -fx-border-color: transparent;
        }
        .check-box:selected .box { -fx-background-color: -accent, -accent; }
        .check-box .mark { -fx-background-color: transparent; }
        .check-box:selected .mark { -fx-background-color: -accent-text; }
        .split-pane { -fx-background-color: transparent; -fx-padding: 0; }
        .split-pane > .split-pane-divider { -fx-background-color: transparent; -fx-padding: 0 4 0 4; }
        .tree-view {
            -fx-background-color: -kb-fd-border, -kb-fd-surface;
            -fx-background-insets: 0, 1;
            -fx-background-radius: 10, 9;
            -fx-border-color: transparent;
            -fx-padding: 6 2 6 2;
        }
        .fx-file-dialog .tree-cell {
            -fx-background-color: transparent;
            -fx-background-insets: 1 2 1 2;
            -fx-background-radius: 8;
            -fx-text-fill: -text;
            -fx-font-weight: normal;
            -fx-indent: 14;
            -fx-padding: 0 6 0 2;
        }
        .tree-cell:empty { -fx-background-color: transparent; }
        .tree-cell:filled:hover { -fx-background-color: -kb-menu-hover-bg; -fx-text-fill: -kb-menu-hover-text; }
        .tree-cell:filled:selected { -fx-background-color: -accent; -fx-text-fill: -accent-text; }
        .tree-cell .tree-disclosure-node { -fx-padding: 0 3 0 4; }
        .tree-cell .tree-disclosure-node .arrow { -fx-background-color: -text-dim; -fx-translate-y: 7; }
        .tree-cell:filled:hover .tree-disclosure-node .arrow { -fx-background-color: -kb-menu-hover-text; }
        .tree-cell:selected .tree-disclosure-node .arrow { -fx-background-color: -accent-text; }
        .table-view {
            -fx-background-color: -kb-fd-border, -kb-fd-surface;
            -fx-background-insets: 0, 1;
            -fx-background-radius: 10, 9;
            -fx-border-color: transparent;
            -fx-padding: 0;
        }
        .table-view .column-header-background {
            -fx-background-color: -kb-fd-header;
            -fx-background-radius: 9 9 0 0;
        }
        .table-view .column-header,
        .table-view .filler {
            -fx-background-color: transparent;
            -fx-background-insets: 0;
            -fx-size: 38px;
            -fx-padding: 0 4 0 4;
            -fx-border-color: transparent transparent -kb-fd-border transparent;
            -fx-border-width: 0 0 1 0;
        }
        .table-view .column-header .label {
            -fx-text-fill: -text-dim;
            -fx-font-size: 12px;
            -fx-alignment: CENTER-LEFT;
        }
        .table-view .column-header .arrow { -fx-background-color: -text-dim; }
        .table-view .placeholder .label { -fx-text-fill: -text-dim; }
        .fx-file-dialog .table-row-cell {
            -fx-background-color: transparent;
            -fx-background-insets: 2;
            -fx-background-radius: 8;
            -fx-border-color: transparent;
            -fx-font-weight: normal;
        }
        .table-row-cell:empty { -fx-background-color: transparent; }
        .table-row-cell:filled:hover { -fx-background-color: -kb-menu-hover-bg; }
        .table-row-cell:filled:hover .table-cell { -fx-text-fill: -kb-menu-hover-text; }
        .table-row-cell:filled:selected { -fx-background-color: -accent; }
        .fx-file-dialog .table-cell {
            -fx-background-color: transparent;
            -fx-border-color: transparent;
            -fx-text-fill: -text;
            -fx-font-weight: normal;
            -fx-alignment: CENTER-LEFT;
            -fx-padding: 2;
        }
        .table-row-cell:filled:selected .table-cell { -fx-text-fill: -accent-text; }
        .scroll-bar { -fx-background-color: transparent; }
        .scroll-bar .track { -fx-background-color: transparent; -fx-border-color: transparent; }
        .scroll-bar .thumb { -fx-background-color: -kb-border-subtle; -fx-background-radius: 6; -fx-background-insets: 2; }
        .scroll-bar .thumb:hover { -fx-background-color: -text-dim; }
        .scroll-bar .increment-button,
        .scroll-bar .decrement-button { -fx-background-color: transparent; -fx-padding: 0; }
        .scroll-bar .increment-arrow,
        .scroll-bar .decrement-arrow { -fx-shape: " "; -fx-padding: 0; }
        .scroll-pane > .corner, .table-view .corner, .tree-view .corner { -fx-background-color: transparent; }
        .popup-card {
            -fx-background-color: -kb-outline, -kb-outer;
            -fx-background-insets: 0, 1;
            -fx-background-radius: 10, 9;
            -fx-padding: 12;
            -fx-effect: dropshadow(gaussian, rgba(0, 0, 0, 0.4), 14, 0.25, 0, 4);
        }
        .popup-card .label { -fx-text-fill: -text; }
        .popup-card .popup-title {
            -fx-font-size: 15px;
            -fx-font-weight: bold;
            -fx-text-alignment: center;
            -fx-alignment: center;
        }
        .kb-no-shadows .fx-card,
        .kb-no-shadows .popup-card {
            -fx-effect: none;
        }
        """;
}
