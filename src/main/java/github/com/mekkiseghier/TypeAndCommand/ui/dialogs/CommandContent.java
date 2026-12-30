package github.com.mekkiseghier.TypeAndCommand.ui.dialogs;

import com.sun.jna.platform.win32.WinDef;
import github.com.mekkiseghier.TypeAndCommand.bridge.TypeAndCommandHub;
import github.com.mekkiseghier.TypeAndCommand.core.App;
import github.com.mekkiseghier.TypeAndCommand.core.CommandEntry;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.WeakListChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.Objects;

/**
 * Editor body inside EntryDialog for bridge CommandEntry instances.
 */
public class CommandContent extends VBox {
    private final Win32Bridge win32Bridge;
    private final CommandEntry commandEntry;

    private final ComboBox<String> kindCombo = new ComboBox<>( FXCollections.observableArrayList() );
    private final TextArea commandArea = new TextArea();
    private final Label status = new Label();
    private final Label result = new Label();
    private final Label kindLabel = new Label( "Protocol" );
    private final Region spacer = new Region();
    private final HBox kindRow = new HBox( 8, kindLabel, spacer, kindCombo );

    private final Label commandLabel = new Label( "Script / Command" );
    private final Button suggestionsBtn = new Button( "Suggestions..." );
    private final Region cmdHeaderSpacer = new Region();
    private final HBox cmdHeader = new HBox( 8, commandLabel, cmdHeaderSpacer, suggestionsBtn );

    private final Button test = new Button( "Test" );
    private final VBox testBox = new VBox( 6, test, status, result );

    // Strong reference kept so WeakListChangeListener is not GC'd while this node is alive
    private final ListChangeListener<String> kindsListener;

    public CommandContent(
            CommandEntry commandEntry,
            App app,
            TypeAndCommandHub hub,
            Win32Bridge win32Bridge,
            BooleanProperty hostConnected,
            StringProperty hostStatus,
            CommandSuggestionsPane suggestionsPane,
            Node anchorHost,
            Node... children
    ) {
        super( 8, children );
        this.commandEntry = Objects.requireNonNull( commandEntry, "commandEntry" );
        Objects.requireNonNull( app, "app" );
        this.win32Bridge = win32Bridge;

        kindCombo.setItems( app.kinds );
        kindCombo.setMinWidth( 0 );
        kindCombo.setPrefWidth( 0 );
        kindCombo.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( kindCombo, Priority.ALWAYS );

        Runnable syncKindUi = () -> {
        int count = app.kinds.size();
        boolean multi = count > 1;
        kindRow.setVisible( multi );
        kindRow.setManaged( multi );
        String single = count > 0 ? app.kinds.get( 0 ) : "";
        commandLabel.setText( !multi && !single.isEmpty()
                              ? "Script / Command (" + single + ")"
                              : "Script / Command" );
        };

        if ( !app.kinds.isEmpty() ) {
            String saved = commandEntry.getKind();
            kindCombo.setValue( app.kinds.contains( saved ) ? saved : app.kinds.get( 0 ) );
            commandEntry.setKind( kindCombo.getValue() );
        }
        syncKindUi.run();

        kindCombo.valueProperty().addListener( ( o, oldV, newV ) -> {
        if ( newV != null ) {
            commandEntry.setKind( newV );
            if ( suggestionsPane != null ) {
                suggestionsPane.onProtocolChanged();
            }
        }
        } );

        kindsListener = ch -> {
        if ( !app.kinds.isEmpty() && !app.kinds.contains( kindCombo.getValue() ) ) {
            kindCombo.setValue( app.kinds.get( 0 ) );
        }
        syncKindUi.run();
        };
        app.kinds.addListener( new WeakListChangeListener<>( kindsListener ) );

        Utils.makeWrapOnlyVertically( commandLabel );
        HBox.setHgrow( commandLabel, Priority.ALWAYS );
        cmdHeader.setAlignment( Pos.CENTER_LEFT );
        cmdHeader.setMinWidth( 0 );
        cmdHeader.setMaxWidth( Double.MAX_VALUE );
        cmdHeader.getChildren().remove( cmdHeaderSpacer );

        suggestionsBtn.setMinWidth( Region.USE_PREF_SIZE );
        suggestionsBtn.setTooltip( new Tooltip( "Browse Command Suggestions" ) );
        suggestionsBtn.setOnAction( e -> {
        if ( suggestionsPane != null ) {
            suggestionsPane.bindTarget( app, kindCombo, commandArea, this::resolvePreferPid );
            suggestionsPane.openBeside( anchorHost != null ? anchorHost : this );
        }
        } );

        commandArea.getStyleClass().add( "kb-command-area" );
        commandArea.setText( commandEntry.getCommand() );
        commandArea.setPromptText( "Enter a command, action ID, or multi-line script..." );
        commandArea.setWrapText( true );
        commandArea.setPrefRowCount( 4 );
        commandArea.setMinWidth( 0 );
        commandArea.setPrefWidth( 320 );
        commandArea.setMinHeight( 64 );
        commandArea.setPrefHeight( 96 );
        commandArea.setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        VBox.setVgrow( commandArea, Priority.ALWAYS );
        commandArea.textProperty().addListener( ( o, oldV, newV ) -> commandEntry.setCommand( newV ) );

        if ( win32Bridge != null ) {
            win32Bridge.attachFocus( commandArea );
        }
        if ( suggestionsPane != null ) {
            suggestionsPane.bindTarget( app, kindCombo, commandArea, this::resolvePreferPid );
        }

        kindLabel.setMinWidth( Region.USE_PREF_SIZE );
        if ( hostStatus != null ) {
            status.textProperty().bind( hostStatus );
        }
        if ( hostConnected != null ) {
            Runnable syncStatusStyle = () -> {
            status.getStyleClass().removeAll( "kb-cmd-ok", "kb-cmd-err" );
            status.getStyleClass().add( hostConnected.get() ? "kb-cmd-ok" : "kb-cmd-err" );
            };
            hostConnected.addListener( ( o, ov, nv ) -> syncStatusStyle.run() );
            syncStatusStyle.run();
        }
        Utils.makeWrapOnlyVertically( status );

        result.getStyleClass().add( "kb-cmd-info" );
        Utils.makeWrapOnlyVertically( result );

        kindRow.setAlignment( Pos.CENTER_LEFT );
        kindRow.setMinWidth( 0 );
        kindRow.setMaxWidth( Double.MAX_VALUE );
        kindRow.getChildren().remove( spacer );

        test.setMinWidth( Region.USE_PREF_SIZE );
        test.setOnAction( ev -> commandEntry.send( app, hub, win32Bridge, r -> Platform.runLater( () -> {
        String msg = r == null || r.message == null ? "" : r.message;
        boolean ok = r != null && r.ok;
        result.setText( ( ok ? "OK: " : "Error: " ) + msg );
        result.getStyleClass().removeAll( "kb-cmd-info", "kb-cmd-ok", "kb-cmd-err" );
        result.getStyleClass().add( ok ? "kb-cmd-ok" : "kb-cmd-err" );
        EntryDialog.fitHostToContent( this );
        } ) ) );

        testBox.getStyleClass().add( "kb-command-test-box" );
        testBox.setFillWidth( true );
        testBox.setMinWidth( 0 );
        testBox.setMaxWidth( Double.MAX_VALUE );
        testBox.setMinHeight( Region.USE_PREF_SIZE );

        setFillWidth( true );
        setMinWidth( 0 );
        setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        VBox.setVgrow( this, Priority.ALWAYS );
        getChildren().addAll( kindRow, cmdHeader, commandArea, testBox );
    }

    private long resolvePreferPid() {
        if ( win32Bridge == null ) {
            return 0;
        }
        WinDef.HWND target = win32Bridge.hwndProperty().getValue();
        if ( target == null ) {
            return 0;
        }
        int targetPid = win32Bridge.getWindowPid( target );
        if ( commandEntry.appPath.equalsIgnoreCase( TypeAndCommandHub.exePathOfPid( targetPid ) ) ) {
            return targetPid;
        }
        return 0;
    }
}

