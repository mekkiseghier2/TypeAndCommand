package github.com.mekkiseghier.TypeAndCommand.tools.notepad;

import github.com.mekkiseghier.TypeAndCommand.input.Key;
import github.com.mekkiseghier.TypeAndCommand.tools.ssv.SSV;
import github.com.mekkiseghier.TypeAndCommand.ui.FxFileDialog;
import github.com.mekkiseghier.TypeAndCommand.ui.ResizableDraggable;
import github.com.mekkiseghier.TypeAndCommand.util.AudioFX;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.Background;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeType;
import javafx.stage.FileChooser;
import org.fxmisc.flowless.VirtualizedScrollPane;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Floating rich-text NotePad window with document menu, formatting popup, and find/replace.
 */
public class NotePad extends BorderPane {
    private static final int ICON_SIZE = 11;
    private static final long MAX_DOCUMENT_BYTES = 10L * 1024 * 1024;
    private static final PseudoClass DARK_BG = PseudoClass.getPseudoClass( "dark-bg" );
    private static final PseudoClass TRANSLUCENT_BG = PseudoClass.getPseudoClass( "translucent-bg" );
    private static final PseudoClass DRAG_OVER = PseudoClass.getPseudoClass( "drag-over" );
    private static final Set<String> TEXT_EXTENSIONS = Set.of(
            "tcnote", "cbnote", "txt", "md", "csv", "json", "xml", "html", "htm", "css",
            "js", "ts", "java", "py", "log", "ini", "cfg", "properties",
            "yaml", "yml", "sql", "bat", "ps1", "sh"
    );
    private static final List<Map.Entry<String, String>> BG_COLORS = List.of(
            Map.entry( "White", "#FFFFFF" ),
            Map.entry( "Black", "#000000" ),
            Map.entry( "Dark Slate", "#1E1F22" ),
            Map.entry( "Sky Blue", "#B3E5FC" ),
            Map.entry( "Soft Yellow", "#FFF475" ),
            Map.entry( "Mint Green", "#B9F6CA" ),
            Map.entry( "Soft Pink", "#F8BBD0" ),
            Map.entry( "Lavender", "#E1BEE7" ),
            Map.entry( "Peach", "#FFE0B2" ),
            Map.entry( "White (5%)", "#FFFFFF0D" )
    );

    private final Group globalPane;
    private final Key notePadBtn;
    private final Path autoSavePath;

    private final Key exitBtn = new Key( "\u274C", false, Color.RED, "Close Notepad" );
    private final FontIcon maxMinIcon = FontIcon.of( FontAwesomeSolid.EXPAND, ICON_SIZE, Color.web( "#e6e8ef" ) );
    private final Key maxMinBtn = new Key( maxMinIcon, false, "Maximize" );
    private final Key undo = new Key( FontIcon.of( FontAwesomeSolid.UNDO, ICON_SIZE, Color.LIME ), false, "Undo (Ctrl+Z)" );
    private final Key redo = new Key( FontIcon.of( FontAwesomeSolid.REDO, ICON_SIZE, Color.LIME ), false, "Redo (Ctrl+Y / Ctrl+Shift+Z)" );
    private final Key docMenuBtn = new Key( FontIcon.of( FontAwesomeSolid.BARS, ICON_SIZE, Color.web( "#e6e8ef" ) ), false, "Document Menu" );
    private final Key formatBtn = new Key( FontIcon.of( FontAwesomeSolid.FONT, ICON_SIZE, Color.web( "#e6e8ef" ) ), true, "Toggle Formatting Bar" );

    private final StackPane stackPane = new StackPane();
    private final Label titleLabel = new Label( "NotePad" );
    private final StackPane topSpacer = new StackPane( titleLabel );
    private final HBox topBar = new HBox( 5, docMenuBtn, formatBtn, topSpacer, undo, redo, maxMinBtn, exitBtn );
    private final VBox topContainer = new VBox( 0 );
    private final Tooltip headerTooltip = new Tooltip();

    private final NotePadTextArea notePadTextArea;
    private final NotepadMenu menu;
    private final FindReplacePane findPane;
    private final VirtualizedScrollPane<NotePadTextArea> scroll;
    private final FxFileDialog fileDialog;
    private File currentFile;
    private boolean maximized = false;
    private boolean syncingFormatBtn = false;
    private final double[] restoreBounds = new double[]{0, 0, 380, 360};

    public NotePad( Group globalPane, Win32Bridge win32Bridge, Key notePadBtn, AudioFX audioFX, Path savePath ) {
        this.globalPane = Objects.requireNonNull( globalPane, "globalPane" );
        this.notePadBtn = notePadBtn;
        this.autoSavePath = savePath != null
                            ? savePath
                            : Path.of( System.getProperty( "user.home" ), ".typeandcommand", "notepad_doc.dat" );
        Objects.requireNonNull( win32Bridge, "win32Bridge" );

        this.notePadTextArea = new NotePadTextArea( win32Bridge, this.autoSavePath );
        this.menu = notePadTextArea.getNotepadMenu();
        this.findPane = new FindReplacePane( notePadTextArea, win32Bridge );
        this.scroll = new VirtualizedScrollPane<>(
                notePadTextArea, ScrollPane.ScrollBarPolicy.NEVER, ScrollPane.ScrollBarPolicy.ALWAYS
        );
        this.fileDialog = new FxFileDialog( globalPane, FxFileDialog.Mode.OPEN, win32Bridge );

        if ( audioFX != null ) {
            exitBtn.setAudioFX( audioFX );
            maxMinBtn.setAudioFX( audioFX );
            formatBtn.setAudioFX( audioFX );
            undo.setAudioFX( audioFX );
            redo.setAudioFX( audioFX );
        }

        menu.setManaged( true );
        menu.setVisible( true );
        menu.setOnClose( this::hideMenu );
        setMinSize( 260, 180 );
        findPane.setManaged( false );
        findPane.setVisible( false );
        findPane.setAnchor( this );

        if ( !globalPane.getChildren().contains( findPane ) ) {
            globalPane.getChildren().add( findPane );
        }

        topContainer.getStyleClass().add( "kb-notepad-top-container" );
        topContainer.setMinWidth( 0 );
        topContainer.setMaxWidth( Double.MAX_VALUE );
        topContainer.setFillWidth( true );
        topContainer.getChildren().setAll( topBar, menu );

        stackPane.getStyleClass().add( "kb-notepad-editor-wrap" );
        stackPane.setMaxHeight( Double.MAX_VALUE );
        stackPane.getChildren().add( scroll );
        notePadTextArea.setOnBackgroundChanged( background -> {
        stackPane.setBackground( background );
        scroll.setBackground( Background.EMPTY );
        boolean isDark = false;
        boolean isTranslucent = false;
        if ( background != null && !background.getFills().isEmpty()
             && background.getFills().get( 0 ).getFill() instanceof Color bgColor ) {
            double lum = 0.299 * bgColor.getRed() + 0.587 * bgColor.getGreen() + 0.114 * bgColor.getBlue();
            isDark = lum < 0.45;
            isTranslucent = bgColor.getOpacity() < 0.999;
        }
        stackPane.pseudoClassStateChanged( DARK_BG, isDark );
        pseudoClassStateChanged( TRANSLUCENT_BG, isTranslucent );
        } );

        setTop( topContainer );
        setCenter( stackPane );

        getStyleClass().add( "kb-notepad" );
        setVisible( false );
        setPrefSize( 380, 360 );

        if ( !globalPane.getChildren().contains( this ) ) {
            globalPane.getChildren().add( this );
        }
        ResizableDraggable.makeDraggableAndResizable( this, globalPane, false, topBar, topSpacer, titleLabel );

        Platform.runLater( () -> {
        if ( getScene() != null ) {
            applyCss();
            layout();
            setLayoutX( ( getScene().getWidth() - getWidth() ) / 2 );
            setLayoutY( ( getScene().getHeight() - getHeight() ) / 2 );
            Utils.clampToScene( this );
        }
        } );

        visibleProperty().addListener( ( obs, wasVisible, isVisible ) -> {
        if ( !isVisible ) {
            notePadTextArea.hideContextMenu();
            findPane.setVisible( false );
        }
        } );

        notePadTextArea.setOnFindRequested( this::showFind );

        addEventFilter( KeyEvent.KEY_PRESSED, e -> {
        if ( !isVisible() ) {
            return;
        }
        if ( e.isShortcutDown() && !e.isAltDown() ) {
            if ( e.getCode() == KeyCode.S ) {
                saveDocument( e.isShiftDown(), null );
                e.consume();
            }
            else if ( e.getCode() == KeyCode.N && !e.isShiftDown() ) {
                requestNewDocument();
                e.consume();
            }
            else if ( e.getCode() == KeyCode.O && !e.isShiftDown() ) {
                requestOpenDocument();
                e.consume();
            }
        }
        } );

        notePadTextArea.addEventFilter( KeyEvent.KEY_PRESSED, e -> {
        if ( e.isShortcutDown() && e.getCode() == KeyCode.F ) {
            showFind( false );
            e.consume();
        }
        else if ( e.isShortcutDown() && e.getCode() == KeyCode.H ) {
            showFind( true );
            e.consume();
        }
        else if ( e.getCode() == KeyCode.F3 ) {
            if ( e.isShiftDown() ) {
                findPane.previous();
            }
            else {
                findPane.next();
            }
            e.consume();
        }
        } );

        notePadTextArea.dirtyProperty().addListener( ( obs, oldDirty, newDirty ) -> updateTitleTooltip() );
        setupBarTools();
        installDragAndDrop();
        updateTitleTooltip();
    }

    public void setButtonsColor( Color color ) {
        if ( color == null ) {
            return;
        }
        boolean darker = Utils.contrastInk( color ).getRed() >= 0.5;
        for ( Key k : List.of( docMenuBtn, formatBtn, undo, redo, maxMinBtn ) ) {
            k.setBackgroundColor( color, darker, k.radius ).applyAutoContrast( color );
        }
    }

    public void refreshDocumentBackground() {
        notePadTextArea.refreshBackground();
    }

    public void shutdown() {
        notePadTextArea.hideContextMenu();
        findPane.setVisible( false );
        notePadTextArea.shutdown();
    }

    private void bindCommandKey( Key key, NotepadMenu.Command command ) {
        key.setOnClick( event -> getMenu().onCommand.accept( command ) );
        key.s( 24, 24 );
    }

    public void setupBarTools() {
        exitBtn.getStyleClass().add( "kb-exit-key" );
        exitBtn.setOnClick( event -> {
        notePadTextArea.hideContextMenu();
        findPane.setVisible( false );
        if ( notePadBtn != null ) {
            notePadBtn.setOnExternaly( false );
        }
        } );

        maxMinBtn.s( 24, 24 );
        maxMinBtn.setOnClick( event -> {
        maxMinBtn.stopHoldTimer();
        toggleMaximize();
        } );

        setupDocMenu();

        formatBtn.s( 24, 24 );
        formatBtn.onProperty.addListener( ( obs, oldOn, on ) -> {
        if ( syncingFormatBtn ) {
            return;
        }
        if ( on ) {
            showMenu();
        }
        else {
            hideMenu();
        }
        } );
        syncFormatBtn( menu.isVisible() );

        titleLabel.getStyleClass().add( "kb-notepad-title" );
        titleLabel.setMaxWidth( Double.MAX_VALUE );
        titleLabel.setAlignment( Pos.CENTER );

        topSpacer.setMinWidth( 24 );
        topSpacer.setMaxWidth( Double.MAX_VALUE );
        topSpacer.setAlignment( Pos.CENTER );
        HBox.setHgrow( topSpacer, Priority.ALWAYS );

        bindCommandKey( undo, NotepadMenu.Command.UNDO );
        bindCommandKey( redo, NotepadMenu.Command.REDO );

        topBar.getStyleClass().add( "kb-notepad-top-bar" );
        topBar.setAlignment( Pos.CENTER_LEFT );
        topBar.setMaxWidth( Double.MAX_VALUE );
        topBar.setOnMouseClicked( e -> {
        if ( e.getButton() != MouseButton.PRIMARY || e.getClickCount() != 2 ) {
            return;
        }
        Node target = e.getTarget() instanceof Node n ? n : null;
        if ( target != null && List.of( docMenuBtn, formatBtn, undo, redo, maxMinBtn, exitBtn )
                .stream().anyMatch( control -> isDescendantOf( target, control ) ) ) {
            return;
        }
        toggleMaximize();
        e.consume();
        } );
        Tooltip.install( titleLabel, headerTooltip );
    }

    private static boolean isDescendantOf( Node node, Node ancestor ) {
        for ( Node current = node; current != null; current = current.getParent() ) {
            if ( current == ancestor ) {
                return true;
            }
        }
        return false;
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

    private void setupDocMenu() {




        CustomMenuItem newItem = docMenuItem( "New", "Ctrl+N", FontAwesomeSolid.FILE, Color.WHITE );
        newItem.setOnAction( e -> requestNewDocument() );

        CustomMenuItem openItem = docMenuItem( "Open...", "Ctrl+O", FontAwesomeSolid.FOLDER_OPEN, Color.GOLD );
        openItem.setOnAction( e -> requestOpenDocument() );

        CustomMenuItem saveItem = docMenuItem( "Save", "Ctrl+S", FontAwesomeSolid.SAVE, Color.LIGHTSKYBLUE );
        saveItem.setOnAction( e -> saveDocument( false, null ) );

        CustomMenuItem saveAsItem = docMenuItem( "Save As...", "Ctrl+Shift+S", FontAwesomeSolid.FILE_EXPORT, Color.LIGHTGREEN );
        saveAsItem.setOnAction( e -> saveDocument( true, null ) );

        FontIcon bgIcon = FontIcon.of( FontAwesomeSolid.FILL_DRIP, 12, Color.WHITE );
        bgIcon.setStroke( Color.BLACK );
        bgIcon.setStrokeWidth( 1.0 );
        bgIcon.setStrokeType( StrokeType.OUTSIDE );
        Menu bgMenu = new Menu( "Background", bgIcon );
        for ( Map.Entry<String, String> entry : BG_COLORS ) {
            String name = entry.getKey();
            String hex = entry.getValue();
            Node swatch = SSV.createColorSwatch( hex, 12 );
            HBox row = new HBox( 8, swatch, new Label( name ) );
            row.setAlignment( Pos.CENTER_LEFT );
            row.setMinWidth( 0 );
            row.setPrefWidth( 176 );
            row.setMaxWidth( 176 );
            row.getStyleClass().add( "kb-compact-menu-row" );
            CustomMenuItem colorItem = new CustomMenuItem( row );
            colorItem.setHideOnClick( true );
            colorItem.setOnAction( e -> notePadTextArea.setNoteColor( hex ) );
            bgMenu.getItems().add( colorItem );
        }
        bgMenu.getItems().add( new SeparatorMenuItem() );
        MenuItem customColorItem = new MenuItem( "More Colors" );
        customColorItem.setOnAction( e -> showCustomBackgroundColorDialog() );
        bgMenu.getItems().add( customColorItem );
        ContextMenu contextMenu = new ContextMenu();
        contextMenu.setMaxWidth( 200 );

        contextMenu.getItems().setAll(
                newItem, openItem, saveItem, saveAsItem, new SeparatorMenuItem(), bgMenu
        );
        contextMenu.getStyleClass().addAll( "kb-context-menu", "kb-compact-menu" );
        docMenuBtn.setOnClick( e -> {
        if ( contextMenu.isShowing() ) {
            contextMenu.hide();
        }
        else {
            contextMenu.show( docMenuBtn, Side.BOTTOM, 0, 0 );
        }
        } );
    }

    private void showCustomBackgroundColorDialog() {
        Color original = notePadTextArea.getBackgroundColor();
        if ( original.getOpacity() < NotePadTextArea.MIN_BG_OPACITY ) {
            original = Color.color( original.getRed(), original.getGreen(), original.getBlue(), 1.0 );
        }
        Utils.showColorPickerPopup(
                docMenuBtn, Double.NaN, Double.NaN, original,
                chosen -> notePadTextArea.setNoteColor( Utils.toWebColor( chosen ) )
        );
    }

    private static CustomMenuItem docMenuItem( String text, String shortcut, Ikon iconCode, Color iconColor ) {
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

    private void updateTitleTooltip() {
        String name = currentFile != null ? currentFile.getName() : "Untitled";

        Path path = currentFile != null ? currentFile.toPath().toAbsolutePath() : autoSavePath.toAbsolutePath();
        headerTooltip.setText( "NotePad \u2014 " + name + "\nSave path: " + path );
    }

    private void confirmDiscardOrSave( Runnable proceed ) {
        if ( !notePadTextArea.isDirty() ) {
            proceed.run();
            return;
        }
        String name = currentFile != null ? currentFile.getName() : "Untitled";
        Alert alert = Utils.styleAlert(
                new Alert( Alert.AlertType.CONFIRMATION ),
                getScene() != null ? getScene().getWindow() : null
        );
        alert.setTitle( "Unsaved Changes" );
        alert.setHeaderText( "Save changes to \"" + name + "\"?" );
        alert.setContentText( "Your unsaved edits will be lost if you continue without saving." );

        ButtonType saveBtn = new ButtonType( "Save", ButtonBar.ButtonData.YES );
        ButtonType discardBtn = new ButtonType( "Don't Save", ButtonBar.ButtonData.NO );
        ButtonType cancelBtn = ButtonType.CANCEL;
        alert.getButtonTypes().setAll( saveBtn, discardBtn, cancelBtn );

        java.util.Optional<ButtonType> result = alert.showAndWait();
        if ( result.isPresent() ) {
            if ( result.get() == saveBtn ) {
                saveDocument( false, proceed );
            }
            else if ( result.get() == discardBtn ) {
                proceed.run();
            }
        }
    }

    private void requestNewDocument() {
        confirmDiscardOrSave( this::newDocument );
    }

    private void requestOpenDocument() {
        confirmDiscardOrSave( this::openDocument );
    }

    private void newDocument() {
        currentFile = null;
        notePadTextArea.newDocument();
        updateTitleTooltip();
    }

    private Point2D docMenuAnchor() {
        Bounds b = globalPane.sceneToLocal( docMenuBtn.localToScene( docMenuBtn.getBoundsInLocal() ) );
        return new Point2D( b.getMinX(), b.getMaxY() + 6 );
    }

    private void openDocument() {
        fileDialog.showOpen(
                docMenuAnchor(),
                currentFile != null ? currentFile.getParentFile() : null,
                this::loadDocumentFile,
                new FileChooser.ExtensionFilter( "Type & Command Notes & Text", "*.tcnote", "*.cbnote", "*.txt" ),
                new FileChooser.ExtensionFilter( "All Files", "*.*" )
        );
    }

    private void loadDocumentFile( File file ) {
        if ( file == null || !file.isFile() ) {
            return;
        }
        try {
            long size = Files.size( file.toPath() );
            if ( size > MAX_DOCUMENT_BYTES ) {
                Alert alert = Utils.styleAlert(
                        new Alert( Alert.AlertType.WARNING ),
                        getScene() != null ? getScene().getWindow() : null
                );
                alert.setTitle( "File Too Large" );
                alert.setHeaderText( "Cannot open \"" + file.getName() + "\"" );
                alert.setContentText( "Files larger than 10 MB are not supported in NotePad." );
                alert.showAndWait();
                return;
            }
            String raw = Files.readString( file.toPath(), StandardCharsets.UTF_8 );
            if ( NotePadTextArea.isSupportedDocument( raw ) ) {
                notePadTextArea.deserializeDocument( raw );
            }
            else {
                notePadTextArea.loadPlainText( raw );
            }
            currentFile = file;
            notePadTextArea.scheduleAutoSave();
            updateTitleTooltip();
        }
        catch ( IOException ex ) {
            ex.printStackTrace();
        }
    }

    private static File firstSupportedTextFile( Dragboard db ) {
        if ( db == null || !db.hasFiles() ) {
            return null;
        }
        for ( File file : db.getFiles() ) {
            if ( file != null && file.isFile() && isSupportedTextFile( file ) ) {
                return file;
            }
        }
        return null;
    }

    private static boolean isSupportedTextFile( File file ) {
        String name = file.getName();
        int dot = name.lastIndexOf( '.' );
        if ( dot < 0 || dot == name.length() - 1 ) {
            return false;
        }
        String ext = name.substring( dot + 1 ).toLowerCase( Locale.ROOT );
        return TEXT_EXTENSIONS.contains( ext );
    }

    private void installDragAndDrop() {
        addEventFilter( DragEvent.DRAG_OVER, e -> {
        Dragboard db = e.getDragboard();
        boolean acceptFile = firstSupportedTextFile( db ) != null;
        boolean acceptExternalText = e.getGestureSource() == null && !db.hasFiles() && db.hasString();
        boolean accept = acceptFile || acceptExternalText;
        pseudoClassStateChanged( DRAG_OVER, accept );
        if ( accept ) {
            e.acceptTransferModes( TransferMode.COPY );
            e.consume();
        }
        } );

        addEventFilter( DragEvent.DRAG_EXITED, e -> pseudoClassStateChanged( DRAG_OVER, false ) );

        addEventFilter( DragEvent.DRAG_DROPPED, e -> {
        Dragboard db = e.getDragboard();
        boolean completed = false;
        File textFile = firstSupportedTextFile( db );
        if ( textFile != null ) {
            Platform.runLater( () -> confirmDiscardOrSave( () -> loadDocumentFile( textFile ) ) );
            completed = true;
        }
        else if ( e.getGestureSource() == null && !db.hasFiles() && db.hasString() ) {
            String droppedText = db.getString();
            if ( droppedText != null ) {
                notePadTextArea.replaceSelection( droppedText );
                notePadTextArea.scheduleAutoSave();
                notePadTextArea.requestFocus();
                completed = true;
            }
        }
        pseudoClassStateChanged( DRAG_OVER, false );
        e.setDropCompleted( completed );
        if ( completed ) {
            e.consume();
        }
        } );
    }

    private void saveDocument( boolean saveAs, Runnable afterSave ) {
        if ( !saveAs && currentFile != null ) {
            if ( writeToFile( currentFile ) && afterSave != null ) {
                afterSave.run();
            }
            return;
        }
        String defaultName = currentFile != null ? stripExtension( currentFile.getName() ) : "note";
        fileDialog.showSave(
                docMenuAnchor(),
                currentFile != null ? currentFile.getParentFile() : null,
                defaultName,
                file -> {
                currentFile = file;
                if ( writeToFile( file ) && afterSave != null ) {
                    afterSave.run();
                }
                },
                new FileChooser.ExtensionFilter( "Type & Command Note (*.tcnote)", "*.tcnote" ),
                new FileChooser.ExtensionFilter( "Plain Text (*.txt)", "*.txt" )
        );
    }

    private boolean writeToFile( File file ) {
        try {
            String out = file.getName().toLowerCase().endsWith( ".txt" )
                         ? notePadTextArea.getText()
                         : notePadTextArea.serializeDocument();
            Path target = file.toPath();
            Path parent = target.getParent();
            if ( parent != null ) {
                Files.createDirectories( parent );
            }
            Path tmp = Files.createTempFile( parent, target.getFileName().toString() + ".", ".tmp" );
            try {
                Files.writeString( tmp, out, StandardCharsets.UTF_8 );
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
            notePadTextArea.markSaved();
            notePadTextArea.scheduleAutoSave();
            updateTitleTooltip();
            return true;
        }
        catch ( IOException ex ) {
            ex.printStackTrace();
            return false;
        }
    }

    private static String stripExtension( String name ) {
        int dot = name.lastIndexOf( '.' );
        return dot > 0 ? name.substring( 0, dot ) : name;
    }

    void showFind( boolean replace ) {
        if ( menu.isAutoHide() ) {
            hideMenu();
        }
        findPane.open( replace );
    }

    FindReplacePane getFindPane() {
        return findPane;
    }

    NotePadTextArea getNotePad() {
        return notePadTextArea;
    }

    NotepadMenu getMenu() {
        return menu;
    }

    private void syncFormatBtn( boolean visible ) {
        syncingFormatBtn = true;
        try {
            formatBtn.setOnExternaly( visible );
        }
        finally {
            syncingFormatBtn = false;
        }
    }

    void showMenu() {
        menu.setManaged( true );
        menu.setVisible( true );
        syncFormatBtn( true );
        Utils.keepKeyboardInFront( this );
    }

    void showMenuAt( double sceneX, double sceneY ) {
        showMenu();
    }

    void hideMenu() {
        menu.setVisible( false );
        menu.setManaged( false );
        syncFormatBtn( false );
    }

    public enum ListType {
        NONE( "No list" ),
        BULLETS( "\u2022 Bullets" ),
        NUMBERED( "1. Numbered" ),
        LETTERED( "a. Lettered" ),
        ROMAN( "i. Roman" );

        private final String label;

        ListType( String label ) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum Align {
        LEFT( "\u2261 Left" ),
        CENTER( "\u2261 Center" ),
        RIGHT( "\u2261 Right" ),
        JUSTIFY( "\u2261 Justify" );

        private final String label;

        Align( String label ) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }
}
