package github.com.mekkiseghier.TypeAndCommand.ui.dialogs;

import github.com.mekkiseghier.TypeAndCommand.bridge.BridgeEntryImporter;
import github.com.mekkiseghier.TypeAndCommand.bridge.TypeAndCommandHub;
import github.com.mekkiseghier.TypeAndCommand.bridge.TypeAndCommandInstaller;
import github.com.mekkiseghier.TypeAndCommand.core.App;
import github.com.mekkiseghier.TypeAndCommand.input.Key;
import github.com.mekkiseghier.TypeAndCommand.ui.ResizableDraggable;
import github.com.mekkiseghier.TypeAndCommand.util.AudioFX;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import javafx.beans.property.ObjectProperty;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.Objects;

/**
 * Floating panel to generate AI entry prompts and import JSON button batches from clipboard.
 */
public class AiEntriesPane extends VBox {
    private final TypeAndCommandInstaller installer;
    private final BridgeEntryImporter entryImporter;
    private final Key exitBtn = new Key( "\u274C", false, Color.RED, "Close" );

    private App app;
    private final Label titleLabel = new Label( "Add Entries via AI" );
    private final ChoiceBox<String> entryTypeChoice = new ChoiceBox<>();
    private final Label feedbackLabel = new Label();
    private final Button copyPromptBtn = new Button( "Copy AI Prompt" );
    private final Button addFromClipBtn = new Button( "Add from Clipboard" );
    private final ListChangeListener<TypeAndCommandHub.Connection> connListener = c -> refreshTypes();

    private final HBox topbar = new HBox( 8, titleLabel, exitBtn );
    private final HBox containerRow = new HBox( 8, copyPromptBtn, addFromClipBtn );
    private final VBox container = new VBox( 8, entryTypeChoice, containerRow );

    public AiEntriesPane(
            Group globalPane,
            ObjectProperty<App> activeAppProperty,
            TypeAndCommandInstaller installer,
            BridgeEntryImporter entryImporter,
            AudioFX audioFX
    ) {
        super( 8 );
        this.installer = Objects.requireNonNull( installer, "installer" );
        this.entryImporter = Objects.requireNonNull( entryImporter, "entryImporter" );

        entryTypeChoice.setMinWidth( 0 );
        entryTypeChoice.setPrefWidth( 0 );
        entryTypeChoice.setMaxWidth( Double.MAX_VALUE );
        feedbackLabel.getStyleClass().add( "kb-ai-feedback" );
        Utils.makeWrapOnlyVertically( feedbackLabel );
        feedbackLabel.setMouseTransparent( true );
        feedbackLabel.setPadding( new Insets( 4, 4, 0, 4 ) );

        if ( audioFX != null ) {
            exitBtn.setAudioFX( audioFX );
        }
        exitBtn.getStyleClass().add( "kb-exit-key" );
        copyPromptBtn.setMinWidth( 0 );
        copyPromptBtn.setPrefWidth( 0 );
        copyPromptBtn.setTextOverrun( OverrunStyle.ELLIPSIS );
        addFromClipBtn.setMinWidth( 0 );
        addFromClipBtn.setPrefWidth( 0 );
        addFromClipBtn.setTextOverrun( OverrunStyle.ELLIPSIS );
        HBox.setHgrow( copyPromptBtn, Priority.ALWAYS );
        HBox.setHgrow( addFromClipBtn, Priority.ALWAYS );
        copyPromptBtn.setMaxWidth( Double.MAX_VALUE );
        addFromClipBtn.setMaxWidth( Double.MAX_VALUE );

        copyPromptBtn.setOnAction( e -> {
        if ( app == null ) {
            return;
        }
        String prompt = entryImporter.buildAiPrompt( app, entryTypeChoice.getValue() );
        ClipboardContent content = new ClipboardContent();
        content.putString( prompt );
        Clipboard.getSystemClipboard().setContent( content );
        feedbackLabel.setText( "Prompt copied! Describe what you want in your AI chat, then copy its ```json block." );
        Utils.fitToContentLater( this );
        } );

        addFromClipBtn.setOnAction( e -> {
        if ( app == null ) {
            return;
        }
        String clip = Clipboard.getSystemClipboard().getString();
        String result = entryImporter.importFromClipboard( app, clip, entryTypeChoice.getValue() );
        feedbackLabel.setText( result );
        Utils.fitToContentLater( this );
        } );

        topbar.setAlignment( Pos.CENTER_LEFT );
        topbar.setMinWidth( 0 );
        topbar.setMaxWidth( Double.MAX_VALUE );
        Utils.makeWrapOnlyVertically( titleLabel );
        HBox.setHgrow( titleLabel, Priority.ALWAYS );
        titleLabel.setMouseTransparent( true );

        container.getStyleClass().add( "kb-dialog-body" );
        container.setAlignment( Pos.CENTER );
        container.setFillWidth( true );
        container.setMinWidth( 0 );
        container.setMaxWidth( Double.MAX_VALUE );
        containerRow.setAlignment( Pos.CENTER );
        containerRow.setMinWidth( 0 );
        containerRow.setMaxWidth( Double.MAX_VALUE );

        exitBtn.setOnClick( event -> setVisible( false ) );

        getStyleClass().add( "kb-ai-pane" );
        setFillWidth( true );
        setMinWidth( 320 );
        setPrefSize( 360, Region.USE_COMPUTED_SIZE );
        setMaxSize( 640, 640 );
        setManaged( false );
        getChildren().addAll( topbar, container, feedbackLabel );

        if ( globalPane != null ) {
            globalPane.getChildren().add( this );
            ResizableDraggable.makeDraggableAndResizable( this, globalPane, false, topbar, container );
        }
        setVisible( false );

        if ( activeAppProperty != null ) {
            activeAppProperty.addListener( ( obs, oldApp, newApp ) -> setApp( newApp ) );
            setApp( activeAppProperty.get() );
        }
    }

    public final void setApp( App newApp ) {
        if ( this.app != null ) {
            this.app.connections.removeListener( connListener );
        }
        this.app = newApp;
        if ( this.app != null ) {
            this.app.connections.addListener( connListener );
        }
        feedbackLabel.setText( "" );
        refreshTypes();
    }

    public void refreshTypes() {
        boolean hasApp = app != null;
        boolean hasBridge = installer.hasBridge( app );

        String prev = entryTypeChoice.getValue();
        entryTypeChoice.getItems().clear();
        entryTypeChoice.getItems().add( "All" );
        if ( hasBridge ) {
            entryTypeChoice.getItems().add( "Command" );
        }
        entryTypeChoice.getItems().addAll( "Shortcut", "Text" );

        if ( prev != null && entryTypeChoice.getItems().contains( prev ) ) {
            entryTypeChoice.setValue( prev );
        }
        else {
            entryTypeChoice.setValue( "All" );
        }

        titleLabel.setText( hasApp ? "Add Entries via AI — " + app.getName() : "Add Entries via AI" );
        entryTypeChoice.setDisable( !hasApp );
        copyPromptBtn.setDisable( !hasApp );
        addFromClipBtn.setDisable( !hasApp );
        Utils.fitToContentLater( this );
    }
}
