package github.com.mekkiseghier.TypeAndCommand.ui.dialogs;

import github.com.mekkiseghier.TypeAndCommand.bridge.TypeAndCommandHub;
import github.com.mekkiseghier.TypeAndCommand.bridge.TypeAndCommandInstaller;
import github.com.mekkiseghier.TypeAndCommand.bridge.CustomBridgeRunner;
import github.com.mekkiseghier.TypeAndCommand.core.App;
import github.com.mekkiseghier.TypeAndCommand.input.Key;
import github.com.mekkiseghier.TypeAndCommand.ui.FxFileDialog;
import github.com.mekkiseghier.TypeAndCommand.ui.ResizableDraggable;
import github.com.mekkiseghier.TypeAndCommand.util.AudioFX;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.Separator;
import javafx.scene.control.TextArea;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser.ExtensionFilter;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Floating panel for installing, configuring, restarting, or removing app bridges.
 */
public class BridgeConfigPane extends VBox {
    private static final PseudoClass DRAG_OVER = PseudoClass.getPseudoClass( "drag-over" );

    private final Group globalPane;
    private final TypeAndCommandInstaller installer;
    private final CustomBridgeRunner customBridgeRunner;
    private final Runnable onBridgeStatusChanged;
    private final FxFileDialog fileDialog;
    private final Key exitBtn = new Key( "\u274C", false, Color.RED, "Close" );

    private App currentApp;
    private final Label statusLabel = new Label();
    private final Label feedbackLabel = new Label();
    private final VBox bodyBox = new VBox( 8 );
    private final HBox topbar = new HBox( 8, statusLabel, exitBtn );
    private VBox activeDropZone;
    private boolean showCustomForSupported = false;
    private boolean showLogView = false;

    public BridgeConfigPane(
            Group globalPane,
            Node anchorNode,
            TypeAndCommandInstaller installer,
            CustomBridgeRunner customBridgeRunner,
            AudioFX audioFX,
            Runnable onBridgeStatusChanged
    ) {
        this( globalPane, anchorNode, installer, customBridgeRunner, onBridgeStatusChanged, audioFX, null );
    }

    public BridgeConfigPane(
            Group globalPane,
            Node anchorNode,
            TypeAndCommandInstaller installer,
            CustomBridgeRunner customBridgeRunner,
            Runnable onBridgeStatusChanged,
            AudioFX audioFX
    ) {
        this( globalPane, anchorNode, installer, customBridgeRunner, onBridgeStatusChanged, audioFX, null );
    }

    public BridgeConfigPane(
            Group globalPane,
            Node anchorNode,
            TypeAndCommandInstaller installer,
            CustomBridgeRunner customBridgeRunner,
            Runnable onBridgeStatusChanged,
            AudioFX audioFX,
            Win32Bridge win32Bridge
    ) {
        super( 8 );
        this.globalPane = globalPane;
        this.installer = Objects.requireNonNull( installer, "installer" );
        this.customBridgeRunner = customBridgeRunner;
        this.onBridgeStatusChanged = onBridgeStatusChanged != null ? onBridgeStatusChanged : () -> {
        };
        this.fileDialog = ( globalPane != null && win32Bridge != null )
                          ? new FxFileDialog( globalPane, FxFileDialog.Mode.OPEN, win32Bridge )
                          : null;

        topbar.setAlignment( Pos.CENTER_LEFT );
        topbar.setMinWidth( 0 );
        topbar.setMaxWidth( Double.MAX_VALUE );
        statusLabel.setMouseTransparent( true );
        Utils.makeWrapOnlyVertically( statusLabel );
        HBox.setHgrow( statusLabel, Priority.ALWAYS );

        bodyBox.getStyleClass().add( "kb-dialog-body" );
        bodyBox.setFillWidth( true );
        bodyBox.setMinWidth( 0 );
        bodyBox.setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        VBox.setVgrow( bodyBox, Priority.ALWAYS );

        feedbackLabel.setMouseTransparent( true );
        Utils.makeWrapOnlyVertically( feedbackLabel );

        if ( audioFX != null ) {
            exitBtn.setAudioFX( audioFX );
        }
        exitBtn.getStyleClass().add( "kb-exit-key" );
        getStyleClass().add( "kb-bridge-pane" );
        setFillWidth( true );
        setAlignment( Pos.CENTER );
        setMinWidth( 320 );
        setPrefSize( 370, Region.USE_COMPUTED_SIZE );
        setMaxSize( 680, 680 );
        setManaged( false );
        getChildren().addAll( topbar, new Separator(), bodyBox, feedbackLabel );

        if ( globalPane != null ) {
            globalPane.getChildren().add( this );
            ResizableDraggable.makeDraggableAndResizable( this, globalPane, false, topbar, bodyBox );
        }
        setVisible( false );

        exitBtn.setOnClick( event -> setVisible( false ) );
        installFileDropHandlers();
    }

    private boolean canAcceptCustomDrop( App app ) {
        return app != null && ( !installer.isSupported( app ) || showCustomForSupported || installer.isCustomBridgeInstalled( app ) );
    }

    private void installFileDropHandlers() {
        setOnDragOver( event -> {
        Dragboard db = event.getDragboard();
        if ( canAcceptCustomDrop( currentApp ) && db.hasFiles() ) {
            event.acceptTransferModes( TransferMode.COPY );
            if ( activeDropZone != null ) {
                activeDropZone.pseudoClassStateChanged( DRAG_OVER, true );
            }
        }
        event.consume();
        } );

        setOnDragExited( event -> {
        if ( activeDropZone != null ) {
            activeDropZone.pseudoClassStateChanged( DRAG_OVER, false );
        }
        event.consume();
        } );

        setOnDragDropped( event -> {
        if ( activeDropZone != null ) {
            activeDropZone.pseudoClassStateChanged( DRAG_OVER, false );
        }
        Dragboard db = event.getDragboard();
        boolean ok = false;
        if ( canAcceptCustomDrop( currentApp ) && db.hasFiles() ) {
            List<File> files = db.getFiles();
            if ( files != null && !files.isEmpty() ) {
                installCustomFiles( currentApp, files );
                ok = true;
            }
        }
        event.setDropCompleted( ok );
        event.consume();
        } );
    }

    public void rebuild( App app ) {
        if ( this.currentApp != app ) {
            feedbackLabel.setText( "" );
            showCustomForSupported = app != null && installer.isCustomBridgeInstalled( app );
            showLogView = false;
        }
        this.currentApp = app;
        this.activeDropZone = null;

        if ( app == null ) {
            statusLabel.setText( "No active application." );
            bodyBox.getChildren().clear();
            Utils.fitToContentLater( this );
            return;
        }

        statusLabel.setText( app.hostStatus( installer ) );
        bodyBox.getChildren().clear();

        boolean supported = installer.isSupported( app );
        boolean customInstalled = installer.isCustomBridgeInstalled( app );
        boolean connected = app.isConnected();

        if ( supported ) {
            boolean installed = installer.isInstalled( app );
            if ( installed ) {
                Button uninstallBtn = actionButton( "Uninstall Bridge" );
                uninstallBtn.setOnAction( e -> {
                TypeAndCommandInstaller.InstallResult res = installer.uninstall( app );
                if ( res.ok && !installer.isCustomBridgeInstalled( app ) ) {
                    disconnectActiveConnections( app );
                }
                feedbackLabel.setText( res.message );
                rebuildAndRefreshUi( app );
                } );
                bodyBox.getChildren().add( uninstallBtn );

                if ( installer.requiresProjectFolder( app ) ) {
                    Button addFolderBtn = actionButton( "Add Project Folder..." );
                    addFolderBtn.setOnAction( e -> pickProjectFolder( app ) );
                    bodyBox.getChildren().add( addFolderBtn );
                }
            }
            else if ( installer.requiresProjectFolder( app ) ) {
                Button addFolderBtn = actionButton( "Install Bridge in Project Folder..." );
                addFolderBtn.setOnAction( e -> pickProjectFolder( app ) );
                bodyBox.getChildren().add( addFolderBtn );
            }
            else {
                Button installBtn = actionButton( "Install Bridge" );
                installBtn.setOnAction( e -> {
                TypeAndCommandInstaller.InstallResult res = installer.install( app );
                feedbackLabel.setText( res.message );
                rebuildAndRefreshUi( app );
                } );
                bodyBox.getChildren().add( installBtn );
            }

            Button toggleCustomBtn = actionButton( showCustomForSupported ? "Hide Custom / AI Bridge" : "Use Custom / AI Bridge..." );
            toggleCustomBtn.setMaxWidth( Double.MAX_VALUE );
            toggleCustomBtn.setOnAction( e -> {
            showCustomForSupported = !showCustomForSupported;
            rebuild( app );
            } );
            bodyBox.getChildren().addAll( new Separator(), toggleCustomBtn );

            if ( showCustomForSupported ) {
                if ( installed && customInstalled ) {
                    Label conflictNote = Utils.makeWrapOnlyVertically( new Label(
                            "Built-in bridge is still installed — uninstall it above if both conflict." ) );
                    conflictNote.getStyleClass().add( "kb-bridge-drop-hint" );
                    bodyBox.getChildren().add( conflictNote );
                }
                renderCustomBridgeSection( app, customInstalled, connected );
            }
        }
        else {
            renderCustomBridgeSection( app, customInstalled, connected );
        }
        Utils.fitToContentLater( this );
    }

    private void renderCustomBridgeSection( App app, boolean customInstalled, boolean connected ) {
        int fileCount = customInstalled ? installer.countCustomBridgeFiles( app ) : 0;

        Label dropTitle = Utils.makeWrapOnlyVertically( new Label( customInstalled
                                                                   ? "Drop bridge file(s) or folder to replace"
                                                                   : "Drop bridge file(s) or folder here" ) );
        dropTitle.getStyleClass().add( "kb-bridge-drop-title" );

        Label dropHint = Utils.makeWrapOnlyVertically( new Label( customInstalled
                                                                  ? fileCount + ( fileCount == 1 ? " file installed" : " files installed" ) + " (any language/format)"
                                                                  : "Supports Python + helpers (.ms, .cs, .js, .ps1, etc.)" ) );
        dropHint.getStyleClass().add( "kb-bridge-drop-hint" );

        VBox dropZone = new VBox( 3, dropTitle, dropHint );
        dropZone.getStyleClass().add( "kb-bridge-dropzone" );
        dropZone.setAlignment( Pos.CENTER );
        dropZone.setFillWidth( true );
        dropZone.setMinWidth( 0 );
        dropZone.setMaxWidth( Double.MAX_VALUE );
        dropZone.setMouseTransparent( true );
        this.activeDropZone = dropZone;

        Button copyPromptBtn = actionButton( "Copy AI Prompt" );
        copyPromptBtn.setOnAction( e -> {
        String prompt = installer.buildAiPrompt( app );
        ClipboardContent cc = new ClipboardContent();
        cc.putString( prompt );
        Clipboard.getSystemClipboard().setContent( cc );
        feedbackLabel.setText( "Bridge AI prompt (with protocol) copied." );
        Utils.fitToContentLater( this );
        } );

        Button pasteClipboardBtn = actionButton( "Paste from Clipboard" );
        pasteClipboardBtn.setOnAction( e -> {
        String clip = Clipboard.getSystemClipboard().getString();
        TypeAndCommandInstaller.InstallResult res = installer.installCustomFromAiResponse( app, clip );
        feedbackLabel.setText( res.message );
        rebuildAndRefreshUi( app );
        } );

        Button chooseFilesBtn = actionButton( customInstalled ? "Replace File(s)..." : "Choose File(s)..." );
        chooseFilesBtn.setOnAction( e -> pickCustomBridgeFiles( app ) );

        Button chooseFolderBtn = actionButton( customInstalled ? "Replace Folder..." : "Choose Folder..." );
        chooseFolderBtn.setOnAction( e -> pickCustomBridgeFolder( app ) );

        bodyBox.getChildren().addAll(
                dropZone,
                buttonPairRow( copyPromptBtn, pasteClipboardBtn ),
                buttonPairRow( chooseFilesBtn, chooseFolderBtn )
        );

        if ( customInstalled || connected ) {
            Button restartBtn = actionButton( "Restart Bridge" );
            restartBtn.setOnAction( e -> {
            if ( customBridgeRunner != null ) {
                customBridgeRunner.restart( app );
            }
            feedbackLabel.setText( "Bridge restarted." );
            onBridgeStatusChanged.run();
            rebuild( app );
            } );

            Button removeBtn = actionButton( "Remove Bridge" );
            removeBtn.getStyleClass().add( "kb-danger-btn" );
            removeBtn.setOnAction( e -> {
            if ( customBridgeRunner != null ) {
                customBridgeRunner.stop( app );
                customBridgeRunner.clearLog( app );
            }
            TypeAndCommandInstaller.InstallResult res = installer.uninstallCustom( app );
            if ( res.ok && !installer.isInstalled( app ) ) {
                disconnectActiveConnections( app );
            }
            feedbackLabel.setText( res.message );
            showCustomForSupported = false;
            showLogView = false;
            rebuildAndRefreshUi( app );
            } );

            bodyBox.getChildren().add( buttonPairRow( restartBtn, removeBtn ) );
        }

        if ( customBridgeRunner != null && ( customInstalled || !customBridgeRunner.getLastError( app ).isEmpty() ) ) {
            String lastErr = customBridgeRunner.getLastError( app );
            boolean hasLog = customBridgeRunner.hasLog( app ) || !lastErr.isEmpty();

            if ( !lastErr.isEmpty() ) {
                Label errLabel = Utils.makeWrapOnlyVertically( new Label( lastErr ) );
                errLabel.getStyleClass().add( "kb-bridge-drop-hint" );
                bodyBox.getChildren().add( errLabel );
            }

            if ( hasLog ) {
                Button copyFixBtn = actionButton( "Copy Error for AI" );
                copyFixBtn.setOnAction( e -> {
                String logText = customBridgeRunner.readRecentLog( app, 60 );
                String combined = !lastErr.isEmpty() && !logText.contains( lastErr )
                                  ? lastErr + "\n\n" + logText
                                  : ( logText.isEmpty() ? lastErr : logText );
                String prompt = installer.buildAiFixPrompt( app, combined, installer.readCustomBridgeScript( app ) );
                ClipboardContent cc = new ClipboardContent();
                cc.putString( prompt );
                Clipboard.getSystemClipboard().setContent( cc );
                feedbackLabel.setText( "Fix prompt (script + log + protocol) copied." );
                Utils.fitToContentLater( this );
                } );

                Button toggleLogBtn = actionButton( showLogView ? "Hide Log" : "View Log" );
                toggleLogBtn.setOnAction( e -> {
                showLogView = !showLogView;
                rebuild( app );
                } );

                bodyBox.getChildren().add( buttonPairRow( copyFixBtn, toggleLogBtn ) );

                if ( showLogView ) {
                    String logText = customBridgeRunner.readRecentLog( app, 60 );
                    TextArea logArea = new TextArea( logText.isEmpty() ? lastErr : logText );
                    logArea.setEditable( false );
                    logArea.setWrapText( true );
                    logArea.setPrefRowCount( 6 );
                    logArea.setMinWidth( 0 );
                    logArea.setPrefWidth( 0 );
                    logArea.setMaxWidth( Double.MAX_VALUE );
                    logArea.setMinHeight( 90 );
                    logArea.setPrefHeight( 120 );
                    bodyBox.getChildren().add( logArea );
                }
            }
        }
    }

    private void disconnectActiveConnections( App app ) {
        if ( app == null ) {
            return;
        }
        List<TypeAndCommandHub.Connection> snapshot = new ArrayList<>( app.connections );
        app.connections.clear();
        for ( TypeAndCommandHub.Connection c : snapshot ) {
            if ( c != null && c.sender != null ) {
                try {
                    c.sender.send( "SHUTDOWN" );
                }
                catch ( IOException ignored ) {
                }
                c.sender.close();
            }
        }
    }

    private void rebuildAndRefreshUi( App app ) {
        onBridgeStatusChanged.run();
        rebuild( app );
    }

    private static Button actionButton( String text ) {
        Button b = new Button( text );
        b.setMinWidth( 0 );
        b.setMaxWidth( Double.MAX_VALUE );
        b.setTextOverrun( OverrunStyle.ELLIPSIS );
        return b;
    }

    private static HBox buttonPairRow( Button left, Button right ) {
        left.setPrefWidth( 0 );
        right.setPrefWidth( 0 );
        HBox.setHgrow( left, Priority.ALWAYS );
        HBox.setHgrow( right, Priority.ALWAYS );
        HBox row = new HBox( 8, left, right );
        row.setMinWidth( 0 );
        row.setMaxWidth( Double.MAX_VALUE );
        return row;
    }

    private void installCustomFiles( App app, List<File> files ) {
        List<Path> paths = new ArrayList<>( files.size() );
        for ( File f : files ) {
            if ( f != null ) {
                paths.add( f.toPath() );
            }
        }
        TypeAndCommandInstaller.InstallResult res = installer.installCustomFromPaths( app, paths );
        feedbackLabel.setText( res.message );
        rebuildAndRefreshUi( app );
    }

    private Point2D dialogAnchor() {
        if ( globalPane == null || getScene() == null ) {
            return null;
        }
        Bounds b = globalPane.sceneToLocal( localToScene( getBoundsInLocal() ) );
        return new Point2D( b.getMinX() + 12, b.getMinY() + 12 );
    }

    private void pickCustomBridgeFiles( App app ) {
        if ( fileDialog == null ) {
            return;
        }
        fileDialog.showOpenMultiple(
                dialogAnchor(), null, files -> {
                if ( files != null && !files.isEmpty() ) {
                    installCustomFiles( app, files );
                }
                },
                new ExtensionFilter( "All Bridge Files", "*.*" ),
                new ExtensionFilter( "Python Scripts", "*.py" )
        );
    }

    private void pickCustomBridgeFolder( App app ) {
        if ( fileDialog == null ) {
            return;
        }
        fileDialog.showDirectory(
                dialogAnchor(), null, dir -> {
                if ( dir != null ) {
                    installCustomFiles( app, List.of( dir ) );
                }
                }
        );
    }

    private void pickProjectFolder( App app ) {
        if ( fileDialog == null ) {
            return;
        }
        fileDialog.showDirectory(
                dialogAnchor(), null, dir -> {
                if ( dir != null ) {
                    TypeAndCommandInstaller.InstallResult res = installer.installInProject( app, dir.toPath() );
                    feedbackLabel.setText( res.message );
                    rebuildAndRefreshUi( app );
                }
                }
        );
    }
}
