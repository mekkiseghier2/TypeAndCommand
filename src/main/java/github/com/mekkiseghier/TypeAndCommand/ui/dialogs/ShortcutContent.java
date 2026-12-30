package github.com.mekkiseghier.TypeAndCommand.ui.dialogs;

import github.com.mekkiseghier.TypeAndCommand.core.ShortcutEntry;
import github.com.mekkiseghier.TypeAndCommand.input.Key;
import github.com.mekkiseghier.TypeAndCommand.input.KeyMap;
import github.com.mekkiseghier.TypeAndCommand.input.KeySender;
import github.com.mekkiseghier.TypeAndCommand.input.Shortcut;
import github.com.mekkiseghier.TypeAndCommand.util.AudioFX;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

/**
 * Editor body inside EntryDialog for ShortcutEntry key sequences.
 */
public class ShortcutContent extends VBox {
    private final ShortcutEntry entry;
    private final Win32Bridge win32Bridge;
    private final AudioFX audioFX;

    public ShortcutContent( ShortcutEntry shortcutEntry, Win32Bridge win32Bridge, AudioFX audioFX ) {
        super( 4 );
        this.entry = shortcutEntry;
        this.win32Bridge = win32Bridge;
        this.audioFX = audioFX;
        setFillWidth( true );
        setMinWidth( 0 );
        setMaxWidth( Double.MAX_VALUE );
        getStyleClass().add( "kb-shortcut-content" );

        shortcutEntry.getShortcuts().forEach( shortcut ->
                getChildren().add( createShortcutRow( shortcut ) ) );
        refreshDeleteButtons();
    }

    public void updateShortcutData( ShortcutEntry shortcutEntry ) {
        shortcutEntry.setShortcuts( getChildren().stream()
                .map( node -> ( (Row) node ).shortcut )
                .toList() );
    }

    private void refreshDeleteButtons() {
        boolean disableDelete = getChildren().size() <= 1;
        for ( Node node : getChildren() ) {
            if ( node instanceof Row r ) {
                r.deleteBtn.setDisable( disableDelete );
            }
        }
    }

    public Row createShortcutRow( Shortcut shortcut ) {
        TextField shortcutTf = new TextField( shortcut.toText() );
        shortcutTf.setMinWidth( 0 );
        shortcutTf.setPrefWidth( 120 );
        shortcutTf.setMaxWidth( Double.MAX_VALUE );
        shortcutTf.setEditable( false );
        shortcutTf.getStyleClass().add( "kb-shortcut-tf" );
        HBox.setHgrow( shortcutTf, Priority.ALWAYS );

        Key addShortcutBtn = new Key( FontIcon.of( FontAwesomeSolid.PLUS_CIRCLE, 16, Color.LIME ), false, "Add Shortcut" );
        Key deleteShortcutBtn = new Key( FontIcon.of( FontAwesomeSolid.MINUS_CIRCLE, 16, Color.RED ), false, "Remove Shortcut" );
        if ( audioFX != null ) {
            addShortcutBtn.setAudioFX( audioFX );
            deleteShortcutBtn.setAudioFX( audioFX );
        }
        addShortcutBtn.setCursor( Cursor.DEFAULT );
        deleteShortcutBtn.setCursor( Cursor.DEFAULT );

        Row row = new Row( shortcut, shortcutTf, deleteShortcutBtn, addShortcutBtn );
        row.getStyleClass().add( "kb-shortcut-row" );
        row.setAlignment( Pos.CENTER_LEFT );
        row.setMinWidth( 0 );
        row.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( row, Priority.ALWAYS );

        if ( win32Bridge != null ) {
            win32Bridge.attachFocus( shortcutTf );
        }

        // Capture keys like Tab/Enter/Space instead of triggering focus traversal
        shortcutTf.addEventFilter( KeyEvent.KEY_PRESSED, event -> {
        if ( !KeyMap.FX_TO_WIN.containsKey( event.getCode() ) ) {
            return;
        }
        row.shortcut = KeyMap.fromFx( event );
        shortcutTf.setText( row.shortcut.toText() );
        updateShortcutData( entry );
        event.consume();
        } );

        deleteShortcutBtn.setOnClick( event -> {
        if ( getChildren().size() <= 1 ) {
            return;
        }
        getChildren().remove( row );
        refreshDeleteButtons();
        updateShortcutData( entry );
        EntryDialog.fitHostToContent( this );
        event.consume();
        } );

        addShortcutBtn.setOnClick( event -> {
        int index = getChildren().indexOf( row );
        Row rowToAdd = createShortcutRow( Shortcut.of( KeySender.SC_A ) );
        if ( index + 1 < getChildren().size() ) {
            getChildren().add( index + 1, rowToAdd );
        }
        else {
            getChildren().add( rowToAdd );
        }
        refreshDeleteButtons();
        updateShortcutData( entry );
        EntryDialog.fitHostToContent( this );
        if ( win32Bridge != null ) {
            Platform.runLater( () -> win32Bridge.requestFocus( rowToAdd.shortcutTf ) );
        }
        event.consume();
        } );

        return row;
    }

    public static class Row extends HBox {
        Shortcut shortcut;
        final TextField shortcutTf;
        final Key deleteBtn;

        public Row( Shortcut shortcut, TextField shortcutTf, Key deleteBtn, Node... extraChildren ) {
            super( 4 );
            this.shortcut = shortcut;
            this.shortcutTf = shortcutTf;
            this.deleteBtn = deleteBtn;
            getChildren().addAll( shortcutTf, deleteBtn );
            getChildren().addAll( extraChildren );
        }
    }
}
