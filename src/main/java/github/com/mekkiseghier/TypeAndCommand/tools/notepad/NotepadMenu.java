package github.com.mekkiseghier.TypeAndCommand.tools.notepad;

import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.collections.FXCollections;
import javafx.event.EventTarget;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.List;
import java.util.function.Consumer;

import static github.com.mekkiseghier.TypeAndCommand.tools.notepad.NotePad.Align;
import static github.com.mekkiseghier.TypeAndCommand.tools.notepad.NotePad.ListType;

public class NotepadMenu extends VBox {
    private static final double PRIMARY_BAR_H = 32;
    private static final double SECONDARY_BAR_H = 28;
    private static final double BTN_H = 22;
    private static final double SEC_BTN_H = 21;
    private static final double MORE_BTN_W = 20;
    private static final double STEP_BTN_W = BTN_H;
    private static final double SPINNER_W = 26;
    private static final double FMT_BTN_W = 17;
    private static final double COLOR_W = 19;
    private static final double SEC_ICON_W = 20;
    private static final double FONT_COMBO_PREF_W = 92;
    private static final double ALIGN_PREF_W = 68;
    private static final double LIST_PREF_W = 80;
    private static final double SINGLE_ROW_THRESHOLD = 510;
    private static final int ICON_SIZE = 10;
    private static final int STEP_ICON_SIZE = 8;
    private static final int MIN_SIZE = 8;
    private static final int MAX_SIZE = 100;
    private static final int DEFAULT_SIZE = 14;

    private final HBox primaryBar = new HBox( 2 );
    private final Region secondaryDivider = new Region();
    private final HBox secondaryBar = new HBox( 2 );
    private final Region inlineDivider = new Region();
    private final Region rowSpacer = new Region();

    private final FontIcon moreIcon = FontIcon.of( FontAwesomeSolid.CHEVRON_DOWN, ICON_SIZE );
    private final ToggleButton moreBtn = new ToggleButton();

    private final HBox sizeGroup;
    private final HBox formatGroup;
    private final HBox colorGroup;

    private final ToggleButton bold;
    private final ToggleButton italic;
    private final ToggleButton underline;
    private final ToggleButton strike;
    private final ToggleButton sup;
    private final ToggleButton sub;
    private final Button outdentBtn;
    private final Button indentBtn;
    private final Button clearBtn;

    final Spinner<Integer> fontSize = new Spinner<>( MIN_SIZE, MAX_SIZE, DEFAULT_SIZE );
    final ComboBox<String> fontFamily = new ComboBox<>();
    final ChoiceBox<Align> align = new ChoiceBox<>( FXCollections.observableArrayList( Align.values() ) );
    final ChoiceBox<ListType> listType = new ChoiceBox<>( FXCollections.observableArrayList( ListType.values() ) );
    final ColorPicker highlight = new ColorPicker( Color.YELLOW );
    final ColorPicker textFill = new ColorPicker( Color.BLACK );

    private boolean wideMode = false;
    private boolean layoutInitialized = false;

    Consumer<Command> onCommand = c -> {
    };
    private Runnable onClose = () -> {
    setVisible( false );
    setManaged( false );
    };

    public NotepadMenu() {
        super( 0 );
        getStyleClass().addAll( "np-pane", "np-menu-pane" );
        setPadding( Insets.EMPTY );
        setMinWidth( 0 );
        setPrefWidth( Region.USE_COMPUTED_SIZE );
        setMaxWidth( Double.MAX_VALUE );
        setFillWidth( true );
        setPickOnBounds( true );

        bold = toggle( Command.BOLD, FontAwesomeSolid.BOLD, "Bold (Ctrl+B)", false, FMT_BTN_W, BTN_H, "np-format-btn" );
        italic = toggle( Command.ITALIC, FontAwesomeSolid.ITALIC, "Italic (Ctrl+I)", false, FMT_BTN_W, BTN_H, "np-format-btn" );
        underline = toggle( Command.UNDERLINE, FontAwesomeSolid.UNDERLINE, "Underline (Ctrl+U)", false, FMT_BTN_W, BTN_H, "np-format-btn" );
        strike = toggle( Command.STRIKETHROUGH, FontAwesomeSolid.STRIKETHROUGH, "Strikethrough (Ctrl+Shift+X)", false, FMT_BTN_W, BTN_H, "np-format-btn" );

        sup = toggle( Command.SUPERSCRIPT, FontAwesomeSolid.SUPERSCRIPT, "Superscript (Ctrl+Shift+=)", true, SEC_ICON_W, SEC_BTN_H, "np-sec-btn" );
        sub = toggle( Command.SUBSCRIPT, FontAwesomeSolid.SUBSCRIPT, "Subscript (Ctrl+=)", true, SEC_ICON_W, SEC_BTN_H, "np-sec-btn" );

        sup.selectedProperty().addListener( ( o, a, n ) -> {
        if ( n ) {
            sub.setSelected( false );
        }
        } );
        sub.selectedProperty().addListener( ( o, a, n ) -> {
        if ( n ) {
            sup.setSelected( false );
        }
        } );

        outdentBtn = iconBtn( Command.OUTDENT, FontAwesomeSolid.OUTDENT, "Outdent (Ctrl+[)", SEC_ICON_W, SEC_BTN_H );
        indentBtn = iconBtn( Command.INDENT, FontAwesomeSolid.INDENT, "Indent (Ctrl+])", SEC_ICON_W, SEC_BTN_H );
        clearBtn = iconBtn( Command.CLEAR_FORMATTING, FontAwesomeSolid.REMOVE_FORMAT, "Clear Formatting (Ctrl+Space)", SEC_ICON_W, SEC_BTN_H );

        setupOverflowToggle();
        setupSpinner();
        setupSelectors();
        setupColorPickers();

        Button shrinkBtn = stepButton( FontAwesomeSolid.MINUS, "Decrease Font Size (Ctrl+Shift+<)", -1, "np-step-minus" );
        Button growBtn = stepButton( FontAwesomeSolid.PLUS, "Increase Font Size (Ctrl+Shift+>)", +1, "np-step-plus" );
        sizeGroup = new HBox( 1, shrinkBtn, fontSize, growBtn );
        sizeGroup.getStyleClass().add( "np-size-group" );
        sizeGroup.setAlignment( Pos.CENTER_LEFT );
        sizeGroup.setMinWidth( Region.USE_PREF_SIZE );
        sizeGroup.setMaxWidth( Region.USE_PREF_SIZE );

        formatGroup = new HBox( 1, bold, italic, underline, strike );
        formatGroup.setAlignment( Pos.CENTER_LEFT );
        formatGroup.setMinWidth( Region.USE_PREF_SIZE );
        formatGroup.setMaxWidth( Region.USE_PREF_SIZE );

        colorGroup = new HBox( 1, textFill, highlight );
        colorGroup.getStyleClass().add( "np-color-group" );
        colorGroup.setAlignment( Pos.CENTER_LEFT );
        colorGroup.setMinWidth( Region.USE_PREF_SIZE );
        colorGroup.setMaxWidth( Region.USE_PREF_SIZE );

        inlineDivider.getStyleClass().add( "np-toolbar-vdivider" );
        inlineDivider.setMinSize( 1, 16 );
        inlineDivider.setPrefSize( 1, 16 );
        inlineDivider.setMaxSize( 1, 16 );

        rowSpacer.setMinWidth( 0 );
        rowSpacer.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( rowSpacer, Priority.ALWAYS );

        HBox.setHgrow( fontFamily, Priority.ALWAYS );

        primaryBar.getStyleClass().add( "np-toolbar-primary" );
        primaryBar.setAlignment( Pos.CENTER_LEFT );
        primaryBar.setMinWidth( 0 );
        primaryBar.setMaxWidth( Double.MAX_VALUE );
        primaryBar.setMinHeight( PRIMARY_BAR_H );
        primaryBar.setPrefHeight( PRIMARY_BAR_H );
        primaryBar.setMaxHeight( PRIMARY_BAR_H );

        secondaryDivider.getStyleClass().add( "np-toolbar-divider" );
        secondaryDivider.setMinHeight( 1 );
        secondaryDivider.setPrefHeight( 1 );
        secondaryDivider.setMaxHeight( 1 );
        secondaryDivider.setMaxWidth( Double.MAX_VALUE );

        secondaryBar.getStyleClass().add( "np-toolbar-secondary" );
        secondaryBar.setAlignment( Pos.CENTER_LEFT );
        secondaryBar.setMinWidth( 0 );
        secondaryBar.setMaxWidth( Double.MAX_VALUE );
        secondaryBar.setMinHeight( SECONDARY_BAR_H );
        secondaryBar.setPrefHeight( SECONDARY_BAR_H );
        secondaryBar.setMaxHeight( SECONDARY_BAR_H );

        getChildren().addAll( primaryBar, secondaryDivider, secondaryBar );

        applyLayoutMode( false );
        layoutInitialized = true;

        widthProperty().addListener( ( obs, oldW, newW ) -> {
        if ( newW != null && newW.doubleValue() > 0 ) {
            updateLayoutForWidth( newW.doubleValue() );
        }
        } );
        Platform.runLater( () -> {
        if ( getWidth() > 0 ) {
            updateLayoutForWidth( getWidth() );
        }
        } );
    }

    private void setupOverflowToggle() {
        moreBtn.getStyleClass().add( "np-more-btn" );
        moreBtn.setGraphic( moreIcon );
        fixSize( moreBtn, MORE_BTN_W, BTN_H );
        moreBtn.setFocusTraversable( false );
        moreBtn.setCursor( Cursor.HAND );
        moreBtn.setSelected( false );
        moreBtn.setTooltip( new Tooltip( "Show More Formatting Options" ) );
        moreBtn.selectedProperty().addListener( ( o, was, open ) -> {
        moreIcon.setIconCode( open ? FontAwesomeSolid.CHEVRON_UP : FontAwesomeSolid.CHEVRON_DOWN );
        moreBtn.getTooltip().setText( open ? "Hide More Formatting Options" : "Show More Formatting Options" );
        syncSecondaryVisibility();
        } );
    }

    private void updateLayoutForWidth( double width ) {
        boolean shouldBeWide = width >= SINGLE_ROW_THRESHOLD;
        if ( !layoutInitialized || shouldBeWide != wideMode ) {
            applyLayoutMode( shouldBeWide );
        }
    }

    private void applyLayoutMode( boolean wide ) {
        this.wideMode = wide;
        primaryBar.getChildren().clear();
        secondaryBar.getChildren().clear();

        if ( wide ) {
            HBox.setHgrow( fontFamily, Priority.SOMETIMES );
            fontFamily.setMaxSize( 140, BTN_H );
            HBox.setHgrow( align, Priority.NEVER );
            HBox.setHgrow( listType, Priority.NEVER );
            align.setMaxSize( ALIGN_PREF_W, BTN_H );
            listType.setMaxSize( LIST_PREF_W, BTN_H );
            primaryBar.getChildren().addAll(
                    fontFamily,
                    sizeGroup,
                    formatGroup,
                    colorGroup,
                    rowSpacer,
                    inlineDivider,
                    align,
                    listType,
                    outdentBtn,
                    indentBtn,
                    sup,
                    sub,
                    clearBtn
            );
            moreBtn.setVisible( false );
            moreBtn.setManaged( false );
        }
        else {
            HBox.setHgrow( fontFamily, Priority.ALWAYS );
            fontFamily.setMaxSize( Double.MAX_VALUE, BTN_H );
            HBox.setHgrow( align, Priority.ALWAYS );
            HBox.setHgrow( listType, Priority.ALWAYS );
            align.setMaxSize( Double.MAX_VALUE, SEC_BTN_H );
            listType.setMaxSize( Double.MAX_VALUE, SEC_BTN_H );
            moreBtn.setVisible( true );
            moreBtn.setManaged( true );
            primaryBar.getChildren().addAll(
                    fontFamily,
                    sizeGroup,
                    formatGroup,
                    colorGroup,
                    moreBtn
            );
            secondaryBar.getChildren().addAll(
                    align,
                    listType,
                    outdentBtn,
                    indentBtn,
                    sup,
                    sub,
                    clearBtn
            );
        }
        syncSecondaryVisibility();
    }

    private void syncSecondaryVisibility() {
        boolean showSecondary = !wideMode && moreBtn.isSelected();
        secondaryDivider.setVisible( showSecondary );
        secondaryDivider.setManaged( showSecondary );
        secondaryBar.setVisible( showSecondary );
        secondaryBar.setManaged( showSecondary );
    }

    private static boolean isInsideNode( EventTarget target, Node container ) {
        if ( !( target instanceof Node n ) ) {
            return false;
        }
        while ( n != null ) {
            if ( n == container ) {
                return true;
            }
            n = n.getParent();
        }
        return false;
    }

    private void setupSpinner() {
        fontSize.getStyleClass().add( "np-size-spinner" );
        fontSize.setEditable( true );
        fontSize.setMinSize( SPINNER_W, BTN_H );
        fontSize.setPrefSize( SPINNER_W, BTN_H );
        fontSize.setMaxSize( SPINNER_W, BTN_H );
        fontSize.setTooltip( new Tooltip( "Font Size" ) );
        fontSize.setFocusTraversable( false );
        fontSize.getEditor().setTextFormatter(
                new TextFormatter<>( c -> c.getControlNewText().matches( "\\d{0,3}" ) ? c : null )
        );
        fontSize.focusedProperty().addListener( ( o, was, is ) -> {
        if ( !is ) {
            commitSize();
        }
        } );
        fontSize.getEditor().setOnAction( e -> commitSize() );
        fontSize.setOnScroll( e -> {
        if ( e.getDeltaY() > 0 ) {
            fontSize.increment();
        }
        else if ( e.getDeltaY() < 0 ) {
            fontSize.decrement();
        }
        e.consume();
        } );
    }

    private void setupSelectors() {
        List<String> families = FXCollections.observableArrayList( Font.getFamilies() );
        fontFamily.getStyleClass().add( "np-font-family" );
        fontFamily.setItems( FXCollections.observableArrayList( families ) );
        fontFamily.setValue( resolveDefaultFamily( families ) );
        fontFamily.setTooltip( new Tooltip( "Font Family" ) );
        fontFamily.setMinSize( 0, BTN_H );
        fontFamily.setPrefSize( FONT_COMBO_PREF_W, BTN_H );
        fontFamily.setMaxSize( Double.MAX_VALUE, BTN_H );
        fontFamily.setFocusTraversable( false );

        align.getStyleClass().add( "np-align-choice" );
        align.setValue( Align.LEFT );
        align.setTooltip( new Tooltip( "Text Alignment (Ctrl+L / E / R / J)" ) );
        align.setMinSize( 0, SEC_BTN_H );
        align.setPrefSize( ALIGN_PREF_W, SEC_BTN_H );
        align.setMaxSize( 110, SEC_BTN_H );
        align.setFocusTraversable( false );

        listType.getStyleClass().add( "np-list-choice" );
        listType.setValue( ListType.NONE );
        listType.setTooltip( new Tooltip( "List Style (Ctrl+Shift+L / Ctrl+Shift+7)" ) );
        listType.setMinSize( 0, SEC_BTN_H );
        listType.setPrefSize( LIST_PREF_W, SEC_BTN_H );
        listType.setMaxSize( 120, SEC_BTN_H );
        listType.setFocusTraversable( false );
    }

    static String resolveDefaultFamily( List<String> families ) {
        for ( String f : families ) {
            if ( f.equalsIgnoreCase( "Arial" ) ) {
                return f;
            }
        }
        return families.contains( Font.getDefault().getFamily() )
               ? Font.getDefault().getFamily()
               : ( families.isEmpty() ? "Arial" : families.get( 0 ) );
    }

    private void setupColorPickers() {
        setupPicker( textFill, "Text color" );
        setupPicker( highlight, "Highlight color" );
    }

    static void setupPicker( ColorPicker cp, String tip ) {
        cp.getStyleClass().add( ColorPicker.STYLE_CLASS_BUTTON );
        cp.getStyleClass().add( "np-color-picker" );
        cp.setMinSize( COLOR_W, BTN_H );
        cp.setPrefSize( COLOR_W, BTN_H );
        cp.setMaxSize( COLOR_W, BTN_H );
        cp.setTooltip( new Tooltip( tip ) );
        cp.setFocusTraversable( false );
    }

    private void commitSize() {
        try {
            int v = Integer.parseInt( fontSize.getEditor().getText().trim() );
            fontSize.getValueFactory().setValue( Math.max( MIN_SIZE, Math.min( MAX_SIZE, v ) ) );
        }
        catch ( NumberFormatException ignored ) {
        }
        fontSize.getEditor().setText( String.valueOf( fontSize.getValue() ) );
    }

    private Button stepButton( FontAwesomeSolid icon, String tip, int dir, String styleClass ) {
        Button b = new Button();
        b.getStyleClass().addAll( "np-step-btn", styleClass );
        b.setGraphic( FontIcon.of( icon, STEP_ICON_SIZE ) );
        fixSize( b, STEP_BTN_W, BTN_H );
        b.setFocusTraversable( false );
        b.setTooltip( new Tooltip( tip ) );
        b.setOnAction( e -> {
        commitSize();
        if ( dir < 0 ) {
            fontSize.decrement();
        }
        else {
            fontSize.increment();
        }
        } );
        return b;
    }

    private Button iconBtn( Command c, FontAwesomeSolid icon, String tip, double w, double h ) {
        Button b = new Button();
        b.getStyleClass().add( "np-sec-btn" );
        b.setGraphic( FontIcon.of( icon, ICON_SIZE ) );
        fixSize( b, w, h );
        b.setFocusTraversable( false );
        b.setTooltip( new Tooltip( tip ) );
        b.setOnAction( e -> onCommand.accept( c ) );
        return b;
    }

    private ToggleButton toggle(
            Command c, FontAwesomeSolid icon, String tip, boolean scriptToggle,
            double w, double h, String styleClass
    ) {
        ToggleButton b = new ToggleButton();
        b.getStyleClass().add( styleClass );
        if ( scriptToggle ) {
            b.getStyleClass().add( "np-script-toggle" );
        }
        b.setGraphic( FontIcon.of( icon, ICON_SIZE ) );
        fixSize( b, w, h );
        b.setFocusTraversable( false );
        b.setTooltip( new Tooltip( tip ) );
        b.setOnAction( e -> onCommand.accept( c ) );
        return b;
    }

    private static void fixSize( ButtonBase b, double w, double h ) {
        b.setMinSize( w, h );
        b.setPrefSize( w, h );
        b.setMaxSize( w, h );
    }

    boolean isAutoHide() {
        return false;
    }

    void setOnClose( Runnable handler ) {
        this.onClose = handler == null ? () -> {
        setVisible( false );
        setManaged( false );
        } : handler;
    }

    boolean ownsTarget( EventTarget target ) {
        return isInsideNode( target, this );
    }

    boolean hasOpenPopup() {
        return fontFamily.isShowing()
               || align.isShowing()
               || listType.isShowing()
               || highlight.isShowing()
               || textFill.isShowing();
    }

    public void setOnCommand( Consumer<Command> handler ) {
        this.onCommand = handler == null ? c -> {
        } : handler;
    }

    public ToggleButton boldButton() {
        return bold;
    }

    public ToggleButton italicButton() {
        return italic;
    }

    public ToggleButton underlineButton() {
        return underline;
    }

    public ToggleButton strikethroughButton() {
        return strike;
    }

    public ToggleButton superscriptButton() {
        return sup;
    }

    public ToggleButton subscriptButton() {
        return sub;
    }

    public ObjectProperty<String> fontFamilyProperty() {
        return fontFamily.valueProperty();
    }

    public ObjectProperty<Integer> fontSizeProperty() {
        return fontSize.getValueFactory().valueProperty();
    }

    public ObjectProperty<ListType> listTypeProperty() {
        return listType.valueProperty();
    }

    public ObjectProperty<Align> paragraphAlignmentProperty() {
        return align.valueProperty();
    }

    public enum Command {
        UNDO, REDO, INDENT, OUTDENT, COPY, PASTE, CUT, SELECT_ALL, FIND, REPLACE,
        BOLD, ITALIC, UNDERLINE, STRIKETHROUGH, SUPERSCRIPT, SUBSCRIPT, CLEAR_FORMATTING
    }
}
