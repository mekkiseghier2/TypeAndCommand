package github.com.mekkiseghier.TypeAndCommand.ui.dialogs;

import github.com.mekkiseghier.TypeAndCommand.bridge.TypeAndCommandHub;
import github.com.mekkiseghier.TypeAndCommand.core.App;
import github.com.mekkiseghier.TypeAndCommand.input.Key;
import github.com.mekkiseghier.TypeAndCommand.ui.ResizableDraggable;
import github.com.mekkiseghier.TypeAndCommand.util.AudioFX;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Group;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.IndexRange;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Separator;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Independent floating, pinnable, resizable pane displaying bridge command suggestions.
 */
public class CommandSuggestionsPane extends VBox {

    public record SuggestionItem( String label, String command ) {
    }

    private final Win32Bridge win32Bridge;
    private final TypeAndCommandHub hub;

    private final Label titleLabel = new Label( "Suggestions" );
    private final ToggleButton pinBtn = new ToggleButton();
    private final Key exitBtn = new Key( "\u274C", false, Color.RED, "Close" );
    private final HBox topBar = new HBox( 6, titleLabel, pinBtn, exitBtn );

    private final TextField filterField = new TextField();
    private final Button refreshBtn = new Button( "\u21BB" );
    private final HBox filterRow = new HBox( 6, filterField, refreshBtn );
    private final Label infoLabel = new Label();

    private final ObservableList<SuggestionItem> allSuggestions = FXCollections.observableArrayList();
    private final FilteredList<SuggestionItem> filteredSuggestions = new FilteredList<>( allSuggestions );
    private final ListView<SuggestionItem> suggestionsList = new ListView<>( filteredSuggestions );
    private final VBox bodyBox = new VBox( 8, filterRow, infoLabel, suggestionsList );

    private final Map<String, List<SuggestionItem>> cacheByApp = new HashMap<>();

    private App currentApp;
    private ComboBox<String> activeKindCombo;
    private TextArea activeCommandArea;
    private LongSupplier activePreferPidSupplier;
    private boolean loading = false;
    private boolean positionedOnce = false;

    public CommandSuggestionsPane(
            Group globalPane,
            Win32Bridge win32Bridge,
            AudioFX audioFX,
            TypeAndCommandHub hub
    ) {
        super( 8 );
        this.win32Bridge = win32Bridge;
        this.hub = hub;

        titleLabel.getStyleClass().add( "kb-entry-title" );
        titleLabel.setAlignment( Pos.CENTER_LEFT );
        titleLabel.setMouseTransparent( true );
        Utils.makeWrapOnlyVertically( titleLabel );
        HBox.setHgrow( titleLabel, Priority.ALWAYS );

        pinBtn.getStyleClass().add( "kb-pin-btn" );
        pinBtn.setGraphic( FontIcon.of( FontAwesomeSolid.THUMBTACK, 11, Color.web( "#eeeeee" ) ) );
        pinBtn.setTooltip( new Tooltip( "Keep Window Open" ) );
        pinBtn.setFocusTraversable( false );

        if ( audioFX != null ) {
            exitBtn.setAudioFX( audioFX );
        }
        exitBtn.getStyleClass().add( "kb-exit-key" );
        exitBtn.setOnClick( e -> {
        pinBtn.setSelected( false );
        setVisible( false );
        } );

        topBar.setAlignment( Pos.CENTER_LEFT );
        topBar.setMinWidth( 0 );
        topBar.setMaxWidth( Double.MAX_VALUE );

        filterField.setPromptText( "Filter commands..." );
        filterField.setMinWidth( 0 );
        filterField.setPrefWidth( 0 );
        filterField.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( filterField, Priority.ALWAYS );
        filterField.textProperty().addListener( ( o, oldV, newV ) -> updateFilter() );

        refreshBtn.setMinWidth( Region.USE_PREF_SIZE );
        refreshBtn.setTooltip( new Tooltip( "Reload Suggestions" ) );
        refreshBtn.setOnAction( e -> fetchSuggestions( true ) );
        filterRow.setAlignment( Pos.CENTER_LEFT );
        filterRow.setMinWidth( 0 );
        filterRow.setMaxWidth( Double.MAX_VALUE );

        infoLabel.getStyleClass().add( "kb-suggestions-info" );
        Utils.makeWrapOnlyVertically( infoLabel );

        suggestionsList.getStyleClass().add( "kb-suggestions-list" );
        suggestionsList.setMinWidth( 0 );
        suggestionsList.setPrefSize( 0, 0 );
        suggestionsList.setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        VBox.setVgrow( suggestionsList, Priority.ALWAYS );
        suggestionsList.setCellFactory( lv -> createWrappedCell() );
        suggestionsList.setOnKeyPressed( ev -> {
        if ( ev.getCode() == KeyCode.ENTER ) {
            SuggestionItem selected = suggestionsList.getSelectionModel().getSelectedItem();
            if ( selected != null ) {
                applySuggestion( selected );
                ev.consume();
            }
        }
        } );

        bodyBox.getStyleClass().add( "kb-dialog-body" );
        bodyBox.setFillWidth( true );
        bodyBox.setMinWidth( 0 );
        bodyBox.setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        VBox.setVgrow( bodyBox, Priority.ALWAYS );

        getStyleClass().addAll( "kb-bridge-pane", "kb-suggestions-pane" );
        setFillWidth( true );
        setMinSize( 280, 260 );
        setPrefSize( 280, 520 );
        setMaxSize( 680, 720 );
        setManaged( false );
        getChildren().addAll( topBar, new Separator(), bodyBox );

        if ( globalPane != null ) {
            globalPane.getChildren().add( this );
            ResizableDraggable.makeDraggableAndResizable( this, globalPane, false, topBar );
        }
        setVisible( false );

        if ( win32Bridge != null ) {
            win32Bridge.attachFocus( filterField );
        }
    }

    public boolean isPinned() {
        return pinBtn.isSelected();
    }

    public void bindTarget(
            App app,
            ComboBox<String> kindCombo,
            TextArea commandArea,
            LongSupplier preferPidSupplier
    ) {
        boolean appChanged = this.currentApp != app;
        this.currentApp = app;
        this.activeKindCombo = kindCombo;
        this.activeCommandArea = commandArea;
        this.activePreferPidSupplier = preferPidSupplier;

        if ( app != null ) {
            titleLabel.setText( "Suggestions \u2014 " + app.getName() );
        }
        else {
            titleLabel.setText( "Suggestions" );
        }

        if ( isVisible() && app != null ) {
            if ( appChanged ) {
                fetchSuggestions( false );
            }
            else {
                updateFilter();
            }
        }
    }

    public void clearTarget() {
        this.activeKindCombo = null;
        this.activeCommandArea = null;
        this.activePreferPidSupplier = null;
        if ( !isPinned() ) {
            setVisible( false );
        }
    }

    public void openBeside( Node anchor ) {
        if ( currentApp == null ) {
            return;
        }
        titleLabel.setText( "Suggestions \u2014 " + currentApp.getName() );
        if ( !positionedOnce || !isVisible() ) {
            Utils.showBeside( this, anchor, 10 );
            positionedOnce = true;
        }
        else {
            setVisible( true );
            toFront();
            Utils.keepKeyboardInFront( this );
        }
        fetchSuggestions( false );
        Platform.runLater( () -> {
        if ( win32Bridge != null ) {
            win32Bridge.requestFocus( filterField );
        }
        else {
            filterField.requestFocus();
        }
        } );
    }

    public void onProtocolChanged() {
        if ( isVisible() ) {
            updateFilter();
        }
    }

    public void hideIfUnpinned() {
        if ( !isPinned() ) {
            setVisible( false );
        }
    }

    private ListCell<SuggestionItem> createWrappedCell() {
        Label title = Utils.makeWrapOnlyVertically( new Label() );
        title.getStyleClass().add( "kb-suggestion-cell-title" );

        Label cmd = Utils.makeWrapOnlyVertically( new Label() );
        cmd.getStyleClass().add( "kb-suggestion-cell-cmd" );

        VBox cellBox = new VBox( 2, title, cmd );
        cellBox.setFillWidth( true );
        cellBox.setMinWidth( 0 );
        cellBox.prefWidthProperty().bind( Bindings.max( 0, suggestionsList.widthProperty().subtract( 28 ) ) );
        cellBox.maxWidthProperty().bind( Bindings.max( 0, suggestionsList.widthProperty().subtract( 28 ) ) );

        ListCell<SuggestionItem> cell = new ListCell<>() {
            @Override
            protected void updateItem( SuggestionItem item, boolean empty ) {
                super.updateItem( item, empty );
                if ( empty || item == null ) {
                    setGraphic( null );
                    setText( null );
                    setTooltip( null );
                }
                else {
                    String titleText = item.label.isEmpty() ? item.command : item.label;
                    title.setText( titleText );

                    boolean showCmd = !item.command.isEmpty() && !item.command.equals( titleText );
                    cmd.setVisible( showCmd );
                    cmd.setManaged( showCmd );
                    cmd.setText( showCmd ? item.command : "" );

                    setGraphic( cellBox );
                    setText( null );
                    setTooltip( new Tooltip( item.command ) );
                }
            }
        };
        cell.setContentDisplay( ContentDisplay.GRAPHIC_ONLY );
        cell.setMinWidth( 0 );
        cell.setPrefWidth( 0 );
        cell.setMaxWidth( Double.MAX_VALUE );
        cell.setOnMouseClicked( ev -> {
        if ( !cell.isEmpty() && cell.getItem() != null ) {
            applySuggestion( cell.getItem() );
        }
        } );
        return cell;
    }

    private void applySuggestion( SuggestionItem item ) {
        if ( item == null || activeCommandArea == null ) {
            return;
        }
        String activeKind = activeKindCombo != null ? activeKindCombo.getValue() : null;
        if ( isBlockProtocol( activeKind ) ) {
            pasteIntoTextArea( activeCommandArea, item.command );
        }
        else {
            activeCommandArea.setText( item.command );
            activeCommandArea.positionCaret( item.command.length() );
        }
    }

    private static void pasteIntoTextArea( TextArea area, String snippet ) {
        if ( area == null || snippet == null ) {
            return;
        }
        IndexRange sel = area.getSelection();
        if ( sel != null && sel.getLength() > 0 ) {
            area.replaceSelection( snippet );
        }
        else {
            int caret = Math.max( 0, Math.min( area.getCaretPosition(), area.getLength() ) );
            area.insertText( caret, snippet );
        }
    }

    private static boolean isBlockProtocol( String kind ) {
        if ( kind == null ) {
            return false;
        }
        String k = kind.trim().toLowerCase( Locale.ROOT );
        return k.equals( "python" )
               || k.equals( "mel" )
               || k.equals( "maxscript" )
               || k.equals( "hscript" )
               || k.equals( "zscript" )
               || k.equals( "tcl" )
               || k.equals( "powershell" )
               || k.equals( "bash" )
               || k.equals( "sh" )
               || k.equals( "script" )
               || k.equals( "lua" )
               || k.equals( "js" )
               || k.equals( "javascript" );
    }

    private void fetchSuggestions( boolean force ) {
        if ( currentApp == null ) {
            infoLabel.setText( "No active application." );
            return;
        }
        String appKey = currentApp.path == null ? currentApp.getName() : currentApp.path;
        if ( !force && cacheByApp.containsKey( appKey ) ) {
            setCatalog( cacheByApp.get( appKey ) );
            return;
        }
        if ( hub == null ) {
            infoLabel.setText( "Bridge hub is unavailable." );
            return;
        }
        if ( !currentApp.isConnected() ) {
            allSuggestions.clear();
            infoLabel.setText( "Connect " + currentApp.getName() + " bridge first to load suggestions." );
            return;
        }
        if ( loading ) {
            return;
        }

        loading = true;
        refreshBtn.setDisable( true );
        infoLabel.setText( "Loading suggestions from " + currentApp.getName() + "..." );

        App requestedApp = currentApp;
        long preferPid = activePreferPidSupplier != null ? activePreferPidSupplier.getAsLong() : 0L;
        hub.send( requestedApp, preferPid, "__list__", "", r -> Platform.runLater( () -> {
        loading = false;
        refreshBtn.setDisable( false );
        if ( currentApp != requestedApp ) {
            return;
        }
        if ( r == null || !r.ok ) {
            cacheByApp.remove( appKey );
            allSuggestions.clear();
            String raw = ( r == null || r.message == null ) ? "" : r.message.trim();
            boolean rawException = raw.isEmpty() || raw.contains( "Exception" ) || raw.contains( "Error" );
            infoLabel.setText( rawException
                               ? "No suggestions available for this bridge."
                               : "Suggestions unavailable: " + raw );
            return;
        }

        List<SuggestionItem> parsed = parseSuggestions( r.message );
        cacheByApp.put( appKey, parsed );
        setCatalog( parsed );
        } ) );
    }

    private void setCatalog( List<SuggestionItem> items ) {
        allSuggestions.setAll( items );
        updateFilter();
    }

    private void updateFilter() {
        String query = filterField.getText() == null ? "" : filterField.getText().trim().toLowerCase( Locale.ROOT );

        filteredSuggestions.setPredicate( item -> {
        if ( query.isEmpty() ) {
            return true;
        }
        return item.label.toLowerCase( Locale.ROOT ).contains( query )
               || item.command.toLowerCase( Locale.ROOT ).contains( query );
        } );

        if ( allSuggestions.isEmpty() ) {
            infoLabel.setText( "No suggestions provided by this bridge." );
        }
        else {
            infoLabel.setText( "Showing " + filteredSuggestions.size() + " of " + allSuggestions.size() + " (click to fill / paste)" );
        }
    }

    private static List<SuggestionItem> parseSuggestions( String raw ) {
        List<SuggestionItem> out = new ArrayList<>();
        if ( raw == null || raw.isBlank() ) {
            return out;
        }
        for ( String line : raw.split( "\\r?\\n" ) ) {
            if ( line.isBlank() ) {
                continue;
            }
            String[] parts = line.split( "\t", 3 );
            if ( parts.length == 3 ) {
                String lbl = parts[ 1 ].trim();
                String cmd = parts[ 2 ].trim();
                if ( !cmd.isEmpty() ) {
                    out.add( new SuggestionItem( lbl, cmd ) );
                }
            }
            else if ( parts.length == 2 ) {
                String lbl = parts[ 0 ].trim();
                String cmd = parts[ 1 ].trim();
                if ( !cmd.isEmpty() ) {
                    out.add( new SuggestionItem( lbl, cmd ) );
                }
            }
        }
        return out;
    }
}
