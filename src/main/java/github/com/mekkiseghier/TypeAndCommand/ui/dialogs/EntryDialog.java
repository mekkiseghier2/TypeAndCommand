package github.com.mekkiseghier.TypeAndCommand.ui.dialogs;

import github.com.mekkiseghier.TypeAndCommand.core.CommandBar;
import github.com.mekkiseghier.TypeAndCommand.core.CommandEntry;
import github.com.mekkiseghier.TypeAndCommand.core.Entry;
import github.com.mekkiseghier.TypeAndCommand.core.ShortcutEntry;
import github.com.mekkiseghier.TypeAndCommand.core.TextEntry;
import github.com.mekkiseghier.TypeAndCommand.input.Key;
import github.com.mekkiseghier.TypeAndCommand.ui.ResizableDraggable;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.application.Platform;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.TextAlignment;

import java.util.Objects;

/**
 * Floating configuration dialog for editing Text, Shortcut, and Command entries.
 */
public class EntryDialog extends VBox {
    private static final double MIN_DIALOG_WIDTH = 280;
    private static final double MAX_DIALOG_WIDTH = 960;
    private static final double MAX_DIALOG_HEIGHT = 860;

    private final Win32Bridge win32Bridge;
    private final CommandBar commandBar;
    private final CommandSuggestionsPane suggestionsPane;
    private final Key exitBtn = new Key( "\u274C", false, Color.RED, "Close" );
    private final Label titleLabel = new Label();
    private final Label namingLabel = new Label( "Name" );
    private final TextField namingField = new TextField( "Button" );
    private final Label descriptionLabel = new Label( "Description" );
    private final TextField descriptionField = new TextField();
    private final Button deleteBtn = new Button( "Delete" );
    private final HBox namingBox = new HBox( 8, namingLabel, namingField );
    private final HBox descriptionBox = new HBox( 8, descriptionLabel, descriptionField );
    private final HBox footerBox = new HBox( deleteBtn );
    private final VBox bodyContainer = new VBox( 10 );
    private final HBox topBar = new HBox( 8, titleLabel, exitBtn );
    public final SimpleObjectProperty<Entry> entryProperty = new SimpleObjectProperty<>();

    private final Label textLabel = new Label( "Text" );
    private final TextArea textArea = new TextArea();
    private final VBox textVBox = new VBox( 8, textLabel, textArea );

    private boolean syncing = false;

    public EntryDialog( Group globalPane, Win32Bridge win32Bridge, CommandBar commandBar ) {
        super( 8 );
        this.win32Bridge = Objects.requireNonNull( win32Bridge, "win32Bridge" );
        this.commandBar = Objects.requireNonNull( commandBar, "commandBar" );
        this.suggestionsPane = new CommandSuggestionsPane(
                globalPane, win32Bridge, commandBar.getAudioFX(), commandBar.getHub()
        );

        titleLabel.getStyleClass().add( "kb-entry-title" );
        Utils.makeWrapOnlyVertically( titleLabel );
        HBox.setHgrow( titleLabel, Priority.ALWAYS );
        titleLabel.setTextAlignment( TextAlignment.CENTER );
        titleLabel.setAlignment( Pos.CENTER );
        titleLabel.setMouseTransparent( true );

        topBar.setAlignment( Pos.CENTER_LEFT );
        topBar.setMinWidth( 0 );
        topBar.setMaxWidth( Double.MAX_VALUE );
        if ( commandBar.getAudioFX() != null ) {
            exitBtn.setAudioFX( commandBar.getAudioFX() );
        }
        exitBtn.getStyleClass().add( "kb-exit-key" );

        deleteBtn.getStyleClass().add( "kb-danger-btn" );
        deleteBtn.setMinWidth( Region.USE_PREF_SIZE );
        footerBox.setAlignment( Pos.CENTER_RIGHT );
        footerBox.setMinWidth( 0 );
        footerBox.setMaxWidth( Double.MAX_VALUE );

        namingLabel.setMinWidth( 72 );
        namingBox.setAlignment( Pos.CENTER_LEFT );
        namingBox.setMinWidth( 0 );
        namingBox.setMaxWidth( Double.MAX_VALUE );
        namingField.setMinWidth( 0 );
        namingField.setPrefWidth( 0 );
        namingField.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( namingField, Priority.ALWAYS );

        descriptionLabel.setMinWidth( 72 );
        descriptionBox.setAlignment( Pos.CENTER_LEFT );
        descriptionBox.setMinWidth( 0 );
        descriptionBox.setMaxWidth( Double.MAX_VALUE );
        descriptionField.setPromptText( "Optional description / keywords..." );
        descriptionField.setMinWidth( 0 );
        descriptionField.setPrefWidth( 0 );
        descriptionField.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( descriptionField, Priority.ALWAYS );

        textArea.setPrefRowCount( 3 );
        textArea.setMinWidth( 0 );
        textArea.setMinHeight( 56 );
        textArea.setPrefHeight( 72 );
        textArea.setPrefWidth( 280 );
        textArea.setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        VBox.setVgrow( textArea, Priority.ALWAYS );
        textVBox.setFillWidth( true );
        textVBox.setMinWidth( 0 );
        textVBox.setPrefHeight( USE_COMPUTED_SIZE );
        textVBox.setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        VBox.setVgrow( textVBox, Priority.ALWAYS );

        bodyContainer.getStyleClass().add( "kb-dialog-body" );
        bodyContainer.setFillWidth( true );
        bodyContainer.setMinWidth( 0 );
        bodyContainer.setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        VBox.setVgrow( bodyContainer, Priority.ALWAYS );

        getStyleClass().add( "kb-dialog-shell" );
        getChildren().addAll( topBar, bodyContainer );
        if ( globalPane != null ) {
            globalPane.getChildren().add( this );
            ResizableDraggable.makeDraggableAndResizable( this, globalPane, false, topBar, bodyContainer );
        }
        setVisible( false );
        setMinWidth( MIN_DIALOG_WIDTH );
        setPrefSize( USE_COMPUTED_SIZE, USE_COMPUTED_SIZE );
        setMaxSize( MAX_DIALOG_WIDTH, MAX_DIALOG_HEIGHT );
        setManaged( false );

        exitBtn.setOnClick( e -> hideDialog() );
        deleteBtn.setOnAction( e -> {
        Entry current = entryProperty.getValue();
        if ( current != null ) {
            if ( commandBar.getGuiProperty().get() != null ) {
                commandBar.getGuiProperty().get().entries.remove( current );
            }
            else if ( commandBar.getActiveAppProperty().get() != null ) {
                commandBar.getActiveAppProperty().get().selectedGui.entries.remove( current );
            }
            commandBar.entries.remove( current );
            commandBar.updateSuggestionUI();
        }
        hideDialog();
        } );

        namingField.textProperty().addListener( ( ov, o, n ) -> {
        if ( !syncing && entryProperty.getValue() != null ) {
            entryProperty.getValue().setName( n );
        }
        } );
        descriptionField.textProperty().addListener( ( ov, o, n ) -> {
        if ( !syncing && entryProperty.getValue() != null ) {
            entryProperty.getValue().setDescription( n );
        }
        } );
        textArea.textProperty().addListener( ( ov, o, n ) -> {
        if ( !syncing && entryProperty.getValue() instanceof TextEntry te ) {
            te.setText( n );
        }
        } );

        entryProperty.addListener( ( ov, o, n ) -> {
        if ( n != null ) {
            show( n );
        }
        } );

        win32Bridge.attachFocus( namingField, descriptionField, textArea );
    }

    public void show( Entry entry ) {
        if ( entry == null ) {
            return;
        }
        syncing = true;
        try {
            if ( !isVisible() ) {
                setPrefSize( USE_COMPUTED_SIZE, USE_COMPUTED_SIZE );
            }
            else {
                setPrefHeight( USE_COMPUTED_SIZE );
            }

            String name = entry.getName();
            String description = entry.getDescription();
            if ( ( description == null || description.isBlank() )
                 && name != null && !name.isBlank()
                 && !name.trim().matches( "(?i)^(Shortcut|Text|Command)\\s+\\d+$" ) ) {
                description = name.trim();
                entry.setDescription( description );
            }
            namingField.setText( name );
            descriptionField.setText( description );
            titleLabel.setText( entry.getType() + " Configuration" );
            titleLabel.setTextFill( entry.getColor() );

            bodyContainer.getChildren().clear();
            bodyContainer.getChildren().addAll( namingBox, descriptionBox );
            if ( entry instanceof TextEntry textEntry ) {
                suggestionsPane.clearTarget();
                textArea.setText( textEntry.getText() );
                bodyContainer.getChildren().add( textVBox );
                Platform.runLater( () -> win32Bridge.requestFocus( textArea ) );
            }
            else if ( entry instanceof ShortcutEntry shortcutEntry ) {
                suggestionsPane.clearTarget();
                ShortcutContent content = new ShortcutContent( shortcutEntry, win32Bridge, commandBar.getAudioFX() );
                ScrollPane scroll = new ScrollPane( content );
                scroll.getStyleClass().add( "kb-transparent-scroll" );
                scroll.setFitToWidth( true );
                scroll.setMinWidth( 0 );
                scroll.setHbarPolicy( ScrollPane.ScrollBarPolicy.NEVER );
                scroll.setVbarPolicy( ScrollPane.ScrollBarPolicy.AS_NEEDED );
                scroll.setMaxHeight( 260 );
                scroll.setPrefHeight( USE_COMPUTED_SIZE );
                VBox.setVgrow( scroll, Priority.ALWAYS );
                bodyContainer.getChildren().add( scroll );
            }
            else if ( entry instanceof CommandEntry commandEntry ) {
                CommandContent cmdContent = new CommandContent(
                        commandEntry,
                        commandBar.resolveApp( commandEntry.appPath ),
                        commandBar.getHub(),
                        win32Bridge,
                        commandBar.getHostConnected(),
                        commandBar.getHostStatus(),
                        suggestionsPane,
                        this
                );
                VBox.setVgrow( cmdContent, Priority.ALWAYS );
                bodyContainer.getChildren().add( cmdContent );
            }
            else {
                throw new IllegalStateException( "Unexpected entry type: " + entry );
            }
            bodyContainer.getChildren().add( footerBox );
        }
        finally {
            syncing = false;
        }
    }

    public void hideDialog() {
        setVisible( false );
        suggestionsPane.hideIfUnpinned();
    }

    public CommandSuggestionsPane getSuggestionsPane() {
        return suggestionsPane;
    }

    public void fitToContent() {
        Utils.fitToContent( this );
    }

    public static void fitHostToContent( Node child ) {
        Platform.runLater( () -> {
        Node cur = child;
        while ( cur != null ) {
            if ( cur instanceof EntryDialog ed ) {
                ed.fitToContent();
                return;
            }
            cur = cur.getParent();
        }
        } );
    }
}
