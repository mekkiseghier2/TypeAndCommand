package github.com.mekkiseghier.TypeAndCommand.tools.notepad;

import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.event.EventTarget;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

class FindReplacePane extends VBox {
    private static final double ICON_W = 28;
    private static final double H = 22;
    private static final double GAP = 3;
    private static final double SCENE_MARGIN = 6;

    private final NotePadTextArea note;
    private final TextField findField = new TextField();
    private final TextField replaceField = new TextField();
    private final ToggleButton matchCase = new ToggleButton( "Aa" );
    private final ToggleButton wholeWord = new ToggleButton( "W" );
    private final Label status = new Label();
    private final Region spacer = new Region();
    private final HBox topRow;
    private final HBox findRow;
    private final HBox replaceRow;

    private Node anchor;
    private boolean moved;
    private boolean busy;
    private double dragDx, dragDy;

    FindReplacePane( NotePadTextArea note, Win32Bridge win32Bridge ) {
        super( GAP );
        if ( win32Bridge != null ) {
            win32Bridge.attachFocus( findField, replaceField );
        }
        this.note = note;
        getStyleClass().addAll( "np-pane", "np-find-pane" );

        setMinWidth( 256 );
        setPrefWidth( 272 );
        setMaxWidth( 340 );

        findField.setPromptText( "Find" );
        replaceField.setPromptText( "Replace with" );
        spacer.setMouseTransparent( true );

        List.of( spacer, findField, replaceField ).forEach( p -> {
            HBox.setHgrow( p, Priority.ALWAYS );
            p.setMinWidth( 60 );
            p.setMaxWidth( Double.MAX_VALUE );
        } );
        sizeIcon( matchCase, "Match case" );
        sizeIcon( wholeWord, "Whole word" );
        Button up = icon( "\u25B2", "Previous match (Shift+Enter)", "lime", () -> step( false ) );
        Button down = icon( "\u25BC", "Next match (Enter)", "lime", () -> step( true ) );
        Button close = icon( "\u2715", "Close (Esc)", "red", this::close );

        Button replace = named( "Replace", "Replace this match and go to the next", 60, this::replaceOne );
        Button all = named( "All", "Replace all matches", ICON_W + 8, this::replaceEverything );

        topRow = new HBox( GAP, up, down, spacer, close );
        findRow = new HBox( GAP, findField, matchCase, wholeWord );
        replaceRow = new HBox( GAP, replaceField, replace, all );
        getChildren().addAll( topRow, findRow, replaceRow, status );
        setReplaceVisible( false );
        setPadding( new Insets( 6 ) );

        findField.textProperty().addListener( ( o, a, b ) -> search( true ) );
        matchCase.selectedProperty().addListener( ( o, a, b ) -> search( true ) );
        wholeWord.selectedProperty().addListener( ( o, a, b ) -> search( true ) );
        note.selectionProperty().addListener( ( o, a, b ) -> {
            if ( isVisible() && !busy && !query().isEmpty() ) {
                showResult( note.searchState( query(), matchCase.isSelected(), wholeWord.isSelected() ) );
            }
        } );

        findField.setOnKeyPressed( e -> {
            if ( e.getCode() == KeyCode.ENTER ) {
                step( !e.isShiftDown() );
                e.consume();
            }
        } );
        replaceField.setOnKeyPressed( e -> {
            if ( e.getCode() == KeyCode.ENTER ) {
                replaceOne();
                e.consume();
            }
        } );
        addEventFilter( KeyEvent.KEY_PRESSED, e -> {
            if ( e.getCode() == KeyCode.ESCAPE ) {
                close();
                e.consume();
            }
            else if ( e.isShortcutDown() && e.getCode() == KeyCode.H ) {
                open( true );
                e.consume();
            }
            else if ( e.isShortcutDown() && e.getCode() == KeyCode.F ) {
                focusFind();
                e.consume();
            }
        } );

        setOnMousePressed( e -> {
            if ( isFrameTarget( e.getTarget() ) && getParent() != null ) {
                Point2D p = getParent().sceneToLocal( e.getSceneX(), e.getSceneY() );
                dragDx = p.getX() - getLayoutX();
                dragDy = p.getY() - getLayoutY();
                toFront();
                Utils.keepKeyboardInFront( this );
                e.consume();
            }
        } );
        setOnMouseDragged( e -> {
            if ( isFrameTarget( e.getTarget() ) && getParent() != null ) {
                Point2D p = getParent().sceneToLocal( e.getSceneX(), e.getSceneY() );
                relocate(
                        clamp( p.getX() - dragDx, SCENE_MARGIN, hostWidth() - getWidth() - SCENE_MARGIN ),
                        clamp( p.getY() - dragDy, SCENE_MARGIN, hostHeight() - getHeight() - SCENE_MARGIN )
                );
                moved = true;
                e.consume();
            }
        } );
    }

    boolean isFrameTarget( EventTarget target ) {
        return target == this || target == findRow || target == replaceRow || target == topRow || target == spacer;
    }

    void setAnchor( Node anchor ) {
        this.anchor = anchor;
    }

    void open( boolean replace ) {
        setReplaceVisible( replace );
        String selected = note.getSelectedText();
        if ( !selected.isEmpty() && selected.indexOf( '\n' ) < 0 ) {
            findField.setText( selected );
        }
        setVisible( true );
        toFront();
        Utils.keepKeyboardInFront( this );
        applyCss();
        autosize();
        place();
        focusFind();
        search( true );
    }

    void close() {
        setVisible( false );
        note.requestFocus();
    }

    void next() {
        step( true );
    }

    void previous() {
        step( false );
    }

    private String query() {
        return findField.getText();
    }

    private void search( boolean includeCurrent ) {
        if ( query().isEmpty() ) {
            setStatus( "", false );
            return;
        }
        showResult( note.find( query(), matchCase.isSelected(), wholeWord.isSelected(), true, includeCurrent ) );
    }

    private void step( boolean forward ) {
        if ( query().isEmpty() ) {
            return;
        }
        showResult( note.find( query(), matchCase.isSelected(), wholeWord.isSelected(), forward, false ) );
    }

    private void replaceOne() {
        if ( query().isEmpty() ) {
            return;
        }
        showResult( note.replaceCurrent( query(), replaceField.getText(), matchCase.isSelected(), wholeWord.isSelected() ) );
    }

    private void replaceEverything() {
        if ( query().isEmpty() ) {
            return;
        }
        busy = true;
        int n;
        try {
            n = note.replaceAll( query(), replaceField.getText(), matchCase.isSelected(), wholeWord.isSelected() );
        }
        finally {
            busy = false;
        }
        setStatus( n == 0 ? "No results" : "Replaced " + n, n == 0 );
    }

    private void showResult( int[] state ) {
        if ( state[ 1 ] == 0 ) {
            setStatus( "No results", true );
        }
        else {
            setStatus( ( state[ 0 ] == 0 ? "\u2013" : String.valueOf( state[ 0 ] ) ) + " of " + state[ 1 ], false );
        }
    }

    private void setStatus( String text, boolean bad ) {
        status.setText( text );
        status.getStyleClass().remove( "bad" );
        if ( bad ) {
            status.getStyleClass().add( "bad" );
        }
    }

    private void setReplaceVisible( boolean on ) {
        replaceRow.setVisible( on );
        replaceRow.setManaged( on );
        autosize();
    }

    private void focusFind() {
        findField.requestFocus();
        findField.selectAll();
    }

    private double hostWidth() {
        if ( getParent() instanceof Region r && r.getWidth() > 0 ) {
            return r.getWidth();
        }
        return Utils.sceneWidth( this );
    }

    private double hostHeight() {
        if ( getParent() instanceof Region r && r.getHeight() > 0 ) {
            return r.getHeight();
        }
        return Utils.sceneHeight( this );
    }

    private void place() {
        if ( getParent() == null ) {
            return;
        }
        double w = Math.max( getWidth(), prefWidth( -1 ) );
        double h = Math.max( getHeight(), prefHeight( w ) );
        double maxW = hostWidth();
        double maxH = hostHeight();

        if ( moved ) {
            relocate( clamp( getLayoutX(), SCENE_MARGIN, maxW - w - SCENE_MARGIN ),
                      clamp( getLayoutY(), SCENE_MARGIN, maxH - h - SCENE_MARGIN ) );
            return;
        }

        if ( anchor != null && anchor.getScene() != null ) {
            Bounds b = getParent().sceneToLocal( anchor.localToScene( anchor.getBoundsInLocal() ) );
            double rightX = b.getMaxX() + 6;
            double leftX = b.getMinX() - w - 6;
            double x = ( rightX + w <= maxW - SCENE_MARGIN ) ? rightX : ( leftX >= SCENE_MARGIN ? leftX : b.getMaxX() - w - 8 );
            double y = b.getMinY();
            relocate( clamp( x, SCENE_MARGIN, maxW - w - SCENE_MARGIN ),
                      clamp( y, SCENE_MARGIN, maxH - h - SCENE_MARGIN ) );
        }
        else {
            relocate( Math.max( SCENE_MARGIN, maxW - w - 12 ), 8 );
        }
    }

    private static double clamp( double v, double lo, double hi ) {
        return Math.max( lo, Math.min( v, Math.max( lo, hi ) ) );
    }

    private static void sizeIcon( ButtonBase b, String tip ) {
        b.setMinSize( ICON_W, H );
        b.setPrefSize( ICON_W, H );
        b.setFocusTraversable( false );
        b.setTooltip( new Tooltip( tip ) );
    }

    private static Button icon( String symbol, String tip, String colorClass, Runnable action ) {
        Button b = new Button( symbol );
        b.getStyleClass().add( colorClass );
        sizeIcon( b, tip );
        b.setOnAction( e -> action.run() );
        return b;
    }

    private static Button named( String text, String tip, double width, Runnable action ) {
        Button b = new Button( text );
        b.getStyleClass().add( "blue" );
        sizeIcon( b, tip );
        b.setMinWidth( width );
        b.setPrefWidth( width );
        b.setOnAction( e -> action.run() );
        return b;
    }
}
