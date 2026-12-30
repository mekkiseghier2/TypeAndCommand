package github.com.mekkiseghier.TypeAndCommand.tools.ssv;

import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Slider;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.InnerShadow;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.Stop;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.Line;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Callout annotation head with target lines and editable polygon callout areas.
 */
class Note {
    static final Color DEFAULT_COLOR = Color.web( "#00e5ff" );
    static final int PALETTE_COLS = 7;
    static final Color[] PALETTE = {
            // Row 1: White, Light Gray, and soft light pastels
            Color.web( "#FFFFFF" ), Color.web( "#D1D5DB" ), Color.web( "#FFCCD5" ), Color.web( "#FFE0B2" ),
            Color.web( "#FFF59D" ), Color.web( "#D9F99D" ), Color.web( "#BAE6FD" ),
            // Row 2: Medium Gray and bright vivid colors
            Color.web( "#94A3B8" ), Color.web( "#FF5C7A" ), Color.web( "#FF8A3D" ), Color.web( "#FFEE00" ),
            Color.web( "#84CC16" ), Color.web( "#00E5FF" ), Color.web( "#B39DDB" ),
            // Row 3: Dark Gray and rich core accents
            Color.web( "#475569" ), Color.web( "#E11D48" ), Color.web( "#F5A524" ), Color.web( "#2ECC9A" ),
            Color.web( "#4C8DFF" ), Color.web( "#14B8D4" ), Color.web( "#A06BFF" )
    };
    private static final InnerShadow HEAD_INNER_SHADOW =
            new InnerShadow( BlurType.GAUSSIAN, Color.rgb( 0, 0, 0, 0.42 ), 6, 0.16, 0, 1 );
    private static final double DEFAULT_WIDTH = 100;
    private static final double DEFAULT_HEIGHT = 30;
    private static final Font NOTE_FONT = Font.font( "System", FontWeight.SEMI_BOLD, 12.5 );

    final SSV ssv;
    final StackPane head = new StackPane();
    final Region headBg = new Region();
    final Label label = new Label();
    final List<Neck> necks = new ArrayList<>();
    final ObjectProperty<Color> colorProperty = new SimpleObjectProperty<>( DEFAULT_COLOR );
    final double radius = 9;
    final double paddings = 9;
    final double factor = 1.22;
    private boolean selected = false;

    final Runnable noteSizeUpdater;
    final ContextMenu menu = new ContextMenu();
    private double pressSceneX, pressSceneY;
    private double pressLayoutX, pressLayoutY;
    private boolean movedDuringDrag = false;
    private double rightPressSceneX, rightPressSceneY;
    private boolean rightDragged = false;
    private Line rightPreviewLine = null;
    private String preEditText = null;

    Note( SSV ssv, String text, double x, double y ) {
        this(
                ssv,
                text,
                x,
                y,
                ssv.lastNoteColor != null ? ssv.lastNoteColor : DEFAULT_COLOR,
                true
        );
    }

    private Note( SSV ssv, String text, double x, double y, Color initialColor, boolean selectOnCreate ) {
        this.ssv = Objects.requireNonNull( ssv, "ssv" );
        this.noteSizeUpdater = () -> {
        String raw = label.getText();
        String base = ( raw == null || raw.isEmpty() ) ? " " : raw;
        // Include a space on trailing newline so blank last lines always allocate height
        String measured = base.endsWith( "\n" ) ? base + " " : base;
        boolean editing = head.getChildren().contains( ssv.textArea );
        double textW = ssv.getTextMeasurer().computeWidth( measured, NOTE_FONT );
        double textH = ssv.getTextMeasurer().computeHeight( measured, NOTE_FONT, 0 );
        double extraW = editing ? 14 : 4;
        double extraH = editing ? 6 : 2;
        double minW = Math.max( DEFAULT_HEIGHT, textW + 2 * paddings + extraW );
        double minH = Math.max( DEFAULT_HEIGHT, textH + 2 * paddings + extraH );

        label.setMinSize( Region.USE_PREF_SIZE, Region.USE_PREF_SIZE );
        label.setPrefSize( Region.USE_COMPUTED_SIZE, Region.USE_COMPUTED_SIZE );
        label.setMaxSize( Region.USE_COMPUTED_SIZE, Region.USE_COMPUTED_SIZE );
        head.setMinSize( minW, minH );
        head.setPrefSize( Region.USE_COMPUTED_SIZE, Region.USE_COMPUTED_SIZE );
        head.setMaxSize( Region.USE_COMPUTED_SIZE, Region.USE_COMPUTED_SIZE );
        necks.forEach( Neck::updateLine );
        };

        label.setText( text != null ? text : "" );
        label.setFont( NOTE_FONT );
        label.setWrapText( false );
        label.setTextOverrun( OverrunStyle.CLIP );
        label.setMinSize( Region.USE_PREF_SIZE, Region.USE_PREF_SIZE );
        label.setPrefSize( Region.USE_COMPUTED_SIZE, Region.USE_COMPUTED_SIZE );
        label.setMaxSize( Region.USE_COMPUTED_SIZE, Region.USE_COMPUTED_SIZE );
        label.setPadding( new Insets( paddings ) );
        label.setMouseTransparent( true );

        headBg.setMouseTransparent( true );
        headBg.setEffect( ssv.isDropShadowsEnabled() ? HEAD_INNER_SHADOW : null );
        head.getChildren().addAll( headBg, label );
        head.setMinSize( Region.USE_PREF_SIZE, Region.USE_PREF_SIZE );
        head.setPrefSize( Region.USE_COMPUTED_SIZE, Region.USE_COMPUTED_SIZE );
        head.setMaxSize( Region.USE_COMPUTED_SIZE, Region.USE_COMPUTED_SIZE );
        head.setLayoutX( selectOnCreate ? x - 20 : x );
        head.setLayoutY( selectOnCreate ? y - 20 : y );
        ssv.notes.add( this );
        ssv.notesLayer.getChildren().add( head );

        installDrag();
        installContextMenu();

        colorProperty.addListener( ( observable, oldValue, newValue ) -> applyColor( newValue ) );
        colorProperty.setValue( initialColor != null ? initialColor : DEFAULT_COLOR );
        applyColor( colorProperty.getValue() );

        label.textProperty().addListener( ( observable, oldValue, newValue ) -> {
        noteSizeUpdater.run();
        ssv.notifyViewportChanged();
        } );
        head.addEventFilter( MouseEvent.MOUSE_PRESSED, event -> ssv.noteProperty.setValue( this ) );
        if ( selectOnCreate ) {
            ssv.noteProperty.setValue( this );
        }
        noteSizeUpdater.run();
    }

    SSV.NoteSnapshot toSnapshot() {
        List<SSV.NeckSnapshot> neckSnaps = new ArrayList<>();
        for ( Neck n : necks ) {
            List<double[]> pts = null;
            if ( n.body != null ) {
                pts = new ArrayList<>();
                for ( double[] p : n.body.points ) {
                    pts.add( new double[]{p[ 0 ], p[ 1 ]} );
                }
            }
            double stripeAlpha = n.body != null ? n.body.stripeOpacity : Body.DEFAULT_STRIPE_OPACITY;
            neckSnaps.add( new SSV.NeckSnapshot( n.getVertexX(), n.getVertexY(), pts, stripeAlpha ) );
        }
        return new SSV.NoteSnapshot(
                label.getText(),
                head.getLayoutX(),
                head.getLayoutY(),
                colorProperty.getValue(),
                neckSnaps
        );
    }

    static Note fromSnapshot( SSV ssv, SSV.NoteSnapshot snap ) {
        if ( ssv == null || snap == null ) {
            return null;
        }
        Note note = new Note( ssv, snap.text != null ? snap.text : "", snap.x, snap.y, snap.color, false );
        if ( snap.necks != null ) {
            for ( SSV.NeckSnapshot ns : snap.necks ) {
                if ( ns == null ) {
                    continue;
                }
                Neck neck = new Neck( note, ns.x, ns.y );
                if ( ns.bodyPoints != null ) {
                    List<double[]> validPts = Body.sanitizePoints( ns.bodyPoints );
                    if ( validPts.size() >= 3 ) {
                        Body body = new Body( neck, validPts );
                        body.setStripeOpacity( ns.bodyStripeOpacity );
                        neck.setBody( body );
                    }
                }
                note.necks.add( neck );
            }
        }
        return note;
    }

    void translateBy( double dx, double dy ) {
        if ( dx == 0 && dy == 0 ) {
            return;
        }
        head.setLayoutX( head.getLayoutX() + dx );
        head.setLayoutY( head.getLayoutY() + dy );
        for ( Neck neck : necks ) {
            neck.followVertexMove( neck.getVertexX() + dx, neck.getVertexY() + dy );
            if ( neck.body != null ) {
                neck.body.translateBy( dx, dy );
            }
        }
    }

    void setSelected( boolean selected ) {
        if ( this.selected == selected ) {
            return;
        }
        this.selected = selected;
        applyColor( colorProperty.getValue() );
    }

    void refreshTheme() {
        applyColor( colorProperty.getValue() );
    }

    void setDropShadowsEnabled( boolean enabled ) {
        headBg.setEffect( enabled ? HEAD_INNER_SHADOW : null );
        for ( Neck neck : necks ) {
            neck.setDropShadowsEnabled( enabled );
        }
    }

    private void applyColor( Color newValue ) {
        if ( newValue == null ) {
            return;
        }
        boolean dark = ssv.isNoteDarkOnCanvas( newValue );
        Color textColor = dark ? Color.WHITE : Color.web( "#111111" );
        label.setTextFill( textColor );
        label.setStyle( "-fx-text-fill: " + Utils.toWebColor( textColor ) + ";" );
        if ( ssv.noteProperty.get() == this ) {
            ssv.applyTextAreaColor( newValue );
        }
        Color darker = newValue.darker();
        Color borderColor = selected
                            ? Color.web( "#FFD54A" )
                            : Color.color( darker.getRed(), darker.getGreen(), darker.getBlue(), Math.max( 0.0, newValue.getOpacity() ) );
        double borderWidth = selected ? 2.6 : 1.5;
        head.setBorder( null );
        head.setBackground( Background.EMPTY );
        headBg.setBackground( new Background(
                new BackgroundFill( borderColor, new CornerRadii( radius ), Insets.EMPTY ),
                new BackgroundFill(
                        newValue,
                        new CornerRadii( Math.max( 0, radius - borderWidth ) ),
                        new Insets( borderWidth )
                )
        ) );

        necks.forEach( neck -> {
        neck.setColor( newValue );
        if ( neck.body != null ) {
            neck.body.path.setStroke( newValue );
            neck.body.path.setFill( neck.body.markerPattern() );
            neck.body.handles.forEach( vx -> vx.setIdleFill( newValue ) );
        }
        } );
    }

    public void setEdit( boolean edit ) {
        if ( edit && !head.getChildren().contains( ssv.textArea ) ) {
            preEditText = label.getText();
            ssv.beginAnnotationUndo();
            ssv.textArea.setFont( NOTE_FONT );
            ssv.textArea.setWrapText( false );
            ssv.applyTextAreaColor( colorProperty.getValue() != null ? colorProperty.getValue() : DEFAULT_COLOR );
            label.setVisible( false );
            head.getChildren().add( ssv.textArea );
            noteSizeUpdater.run();
            Platform.runLater( () -> {
            ssv.getWin32Bridge().requestFocus( ssv.textArea );
            ssv.textArea.positionCaret( ssv.textArea.getLength() );
            } );
        }
        else if ( !edit && head.getChildren().contains( ssv.textArea ) ) {
            head.getChildren().remove( ssv.textArea );
            label.setVisible( true );
            noteSizeUpdater.run();
            boolean changed = preEditText != null && !Objects.equals( preEditText, label.getText() );
            ssv.commitAnnotationUndo( changed );
            preEditText = null;
            if ( changed ) {
                ssv.notifyViewportChanged();
            }
        }
    }

    List<Neck> getNecks() {
        return necks;
    }

    private void installDrag() {
        head.setOnMousePressed( e -> {
        if ( e.getButton() == MouseButton.PRIMARY ) {
            movedDuringDrag = false;
            ssv.beginAnnotationUndo();
            pressSceneX = e.getSceneX();
            pressSceneY = e.getSceneY();
            pressLayoutX = head.getLayoutX();
            pressLayoutY = head.getLayoutY();
            e.consume();
        }
        else if ( e.getButton() == MouseButton.SECONDARY ) {
            menu.hide();
            rightDragged = false;
            rightPressSceneX = e.getSceneX();
            rightPressSceneY = e.getSceneY();
            clearRightPreview();
            e.consume();
        }
        } );
        head.setOnMouseDragged( e -> {
        if ( e.getButton() == MouseButton.PRIMARY && head.getParent() != null ) {
            Point2D pressInParent = head.getParent().sceneToLocal( pressSceneX, pressSceneY );
            Point2D currentInParent = head.getParent().sceneToLocal( e.getSceneX(), e.getSceneY() );
            if ( pressInParent == null || currentInParent == null ) {
                return;
            }
            double dx = currentInParent.getX() - pressInParent.getX();
            double dy = currentInParent.getY() - pressInParent.getY();
            if ( Math.abs( dx ) > 0.5 || Math.abs( dy ) > 0.5 ) {
                movedDuringDrag = true;
            }
            head.relocate( pressLayoutX + dx, pressLayoutY + dy );
            head.setCursor( Cursor.MOVE );
            e.consume();
        }
        else if ( e.getButton() == MouseButton.SECONDARY ) {
            double dist = Math.hypot( e.getSceneX() - rightPressSceneX, e.getSceneY() - rightPressSceneY );
            if ( !rightDragged && dist >= 4.0 ) {
                rightDragged = true;
                Line preview = new Line();
                Color c = colorProperty.getValue();
                preview.setStroke( c != null ? c : Color.YELLOW );
                preview.setStrokeWidth( 2 );
                preview.getStrokeDashArray().addAll( 4.0, 4.0 );
                preview.setMouseTransparent( true );
                rightPreviewLine = preview;
                ssv.notesLayer.getChildren().add( preview );
                preview.toBack();
            }
            if ( rightDragged && rightPreviewLine != null ) {
                Bounds b = head.getBoundsInParent();
                Point2D end = ssv.notesLayer.sceneToLocal( e.getSceneX(), e.getSceneY() );
                if ( end != null ) {
                    rightPreviewLine.setStartX( b.getCenterX() );
                    rightPreviewLine.setStartY( b.getCenterY() );
                    rightPreviewLine.setEndX( end.getX() );
                    rightPreviewLine.setEndY( end.getY() );
                }
                head.setCursor( Cursor.CROSSHAIR );
            }
            e.consume();
        }
        } );
        head.setOnMouseClicked( e -> {
        if ( e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 ) {
            ssv.textArea.setFont( NOTE_FONT );
            label.setFont( NOTE_FONT );
            Color c = colorProperty.get();
            if ( c != null ) {
                ssv.applyTextAreaColor( c );
            }
            ssv.textArea.setText( label.getText() );
            setEdit( true );
            e.consume();
        }
        } );
        head.setOnMouseReleased( e -> {
        if ( e.getButton() == MouseButton.PRIMARY ) {
            ssv.commitAnnotationUndo( movedDuringDrag );
            if ( movedDuringDrag ) {
                ssv.notifyViewportChanged();
            }
            movedDuringDrag = false;
        }
        if ( e.getButton() == MouseButton.SECONDARY ) {
            if ( rightDragged ) {
                clearRightPreview();
                Point2D target = ssv.notesLayer.sceneToLocal( e.getSceneX(), e.getSceneY() );
                if ( target != null && !head.getBoundsInParent().contains( target ) ) {
                    ssv.recordUndoPoint();
                    Neck neck = new Neck( this, target.getX(), target.getY() );
                    necks.add( neck );
                    ssv.notifyViewportChanged();
                }
            }
            else {
                clearRightPreview();
                menu.show( (Node) e.getSource(), e.getScreenX(), e.getScreenY() );
            }
            rightDragged = false;
            e.consume();
        }
        head.setCursor( Cursor.DEFAULT );
        } );
    }

    private void clearRightPreview() {
        if ( rightPreviewLine != null ) {
            ssv.notesLayer.getChildren().remove( rightPreviewLine );
            rightPreviewLine = null;
        }
    }

    private void installContextMenu() {
        MenuItem addTarget = SSV.menuItem( "Add Target", FontAwesomeSolid.CROSSHAIRS, Color.YELLOW );
        addTarget.setOnAction( ev -> ssv.beginTargeting( this ) );

        Menu colorMenu = new Menu( "Color" );
        GridPane grid = new GridPane();
        grid.setHgap( 6 );
        grid.setVgap( 6 );
        grid.setPadding( new Insets( 6, 8, 6, 8 ) );
        for ( int i = 0; i < PALETTE.length; i++ ) {
            Color c = PALETTE[ i ];
            Rectangle r = new Rectangle( 22, 22, c );
            r.setArcWidth( 6 );
            r.setArcHeight( 6 );
            double lum = 0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue();
            r.setStroke( lum > 0.72 ? Color.rgb( 0, 0, 0, 0.35 ) : Color.rgb( 255, 255, 255, 0.48 ) );
            r.setCursor( Cursor.HAND );
            r.setOnMouseClicked( ev -> {
            applyNoteColor( c );
            menu.hide();
            ev.consume();
            } );
            grid.add( r, i % PALETTE_COLS, i / PALETTE_COLS );
        }
        CustomMenuItem swatches = new CustomMenuItem( grid, false );
        MenuItem custom = new MenuItem( "More Colors" );
        custom.setOnAction( ev -> chooseCustomColor() );
        colorMenu.getItems().addAll( swatches, new SeparatorMenuItem(), custom );

        MenuItem duplicate = SSV.menuItem( "Duplicate", FontAwesomeSolid.CLONE, Color.CYAN );
        MenuItem delete = SSV.menuItem( "Delete", FontAwesomeSolid.TRASH_ALT, Color.RED );

        duplicate.setOnAction( ev -> {
        ssv.recordUndoPoint();
        duplicateEntire( 50, 50 );
        ssv.notifyViewportChanged();
        } );
        delete.setOnAction( ev -> {
        ssv.recordUndoPoint();
        deleteEntirely();
        ssv.notifyViewportChanged();
        } );
        menu.getItems().addAll( addTarget, colorMenu, new SeparatorMenuItem(), duplicate, delete );
        menu.getStyleClass().add( "kb-context-menu" );
    }

    private void applyNoteColor( Color c ) {
        if ( c == null ) {
            return;
        }
        Color cur = colorProperty.getValue();
        double alpha = cur != null ? cur.getOpacity() : 1.0;
        Color next = Color.color( c.getRed(), c.getGreen(), c.getBlue(), alpha );
        if ( Objects.equals( cur, next ) ) {
            return;
        }
        ssv.recordUndoPoint();
        colorProperty.setValue( next );
        ssv.lastNoteColor = next;
        ssv.notifyViewportChanged();
    }

    private void chooseCustomColor() {
        Color original = colorProperty.getValue() != null ? colorProperty.getValue() : DEFAULT_COLOR;
        Utils.showColorPickerPopup( head, Double.NaN, Double.NaN, original, chosen -> {
        if ( chosen != null && !Objects.equals( colorProperty.getValue(), chosen ) ) {
            ssv.recordUndoPoint();
            colorProperty.setValue( chosen );
            ssv.lastNoteColor = chosen;
            ssv.notifyViewportChanged();
        }
        } );
    }

    void deleteEntirely() {
        menu.hide();
        clearRightPreview();
        setEdit( false );
        ssv.onNoteDeleted( this );
        if ( ssv.noteProperty.get() == this ) {
            ssv.noteProperty.set( null );
        }
        for ( Neck n : new ArrayList<>( necks ) ) {
            n.deleteWithBody();
        }
        ssv.notes.remove( this );
        ssv.notesLayer.getChildren().remove( head );
    }

    Note duplicateEntire( double dx, double dy ) {
        Note copy = new Note( ssv, label.getText(), head.getLayoutX() + dx + 20, head.getLayoutY() + dy + 20 );
        Color c = colorProperty.get();
        if ( c != null ) {
            copy.colorProperty.set( c );
        }
        for ( Neck n : necks ) {
            if ( n != null ) {
                copy.necks.add( n.duplicateOnto( copy, dx, dy ) );
            }
        }
        return copy;
    }

    static class Body {
        static final double DEFAULT_STRIPE_OPACITY = 0.22;
        final Neck owner;
        final SSV ssv;
        final Path path = new Path();
        final List<double[]> points = new ArrayList<>();
        final List<Vx> handles = new ArrayList<>();
        double stripeOpacity = DEFAULT_STRIPE_OPACITY;

        final ContextMenu menu = new ContextMenu();
        final MenuItem addVertex = SSV.menuItem( "Add Vertex Here", FontAwesomeSolid.PLUS_CIRCLE, Color.LIME );
        double dragStartVertexX, dragStartVertexY;
        double pressSceneX, pressSceneY;
        List<double[]> dragStartPoints;
        boolean movedDuringDrag = false;
        boolean handleMovedDuringDrag = false;

        static List<double[]> sanitizePoints( List<double[]> pts ) {
            List<double[]> out = new ArrayList<>();
            if ( pts == null ) {
                return out;
            }
            for ( double[] p : pts ) {
                if ( p != null && p.length >= 2 && Double.isFinite( p[ 0 ] ) && Double.isFinite( p[ 1 ] ) ) {
                    out.add( new double[]{p[ 0 ], p[ 1 ]} );
                }
            }
            return out;
        }

        Body( Neck owner, List<double[]> pts ) {
            this.owner = Objects.requireNonNull( owner, "owner" );
            this.ssv = owner.note.ssv;
            points.addAll( sanitizePoints( pts ) );
            Color stroke = owner.note.colorProperty.getValue();
            path.setStroke( stroke != null ? stroke : Color.YELLOW );
            path.getStrokeDashArray().addAll( 7.0, 4.0 );
            path.setStrokeWidth( 1.6 );
            path.setStrokeLineCap( StrokeLineCap.ROUND );
            path.setStrokeLineJoin( StrokeLineJoin.ROUND );

            path.setFill( markerPattern() );

            rebuildPath();
            ssv.notesLayer.getChildren().add( path );
            rebuildHandles();
            installInteraction();
            path.toBack();
        }

        void setStripeOpacity( double alpha ) {
            stripeOpacity = Double.isFinite( alpha ) ? Math.max( 0.0, Math.min( 1.0, alpha ) ) : DEFAULT_STRIPE_OPACITY;
            path.setFill( markerPattern() );
        }

        private void installInteraction() {
            Label opacityTitle = new Label( "Opacity" );
            opacityTitle.getStyleClass().add( "kb-menu-action-label" );
            Slider opacitySlider = new Slider( 0, 1, stripeOpacity );
            opacitySlider.setPrefWidth( 110 );
            opacitySlider.setMinWidth( 90 );
            opacitySlider.setMaxWidth( 130 );
            Label opacityValue = new Label( Math.round( stripeOpacity * 100 ) + "%" );
            opacityValue.getStyleClass().add( "kb-ssv-opacity-label" );
            opacityValue.setMinWidth( 36 );
            opacityValue.setAlignment( Pos.CENTER_RIGHT );
            HBox opacityRow = new HBox( 8, opacityTitle, opacitySlider, opacityValue );
            opacityRow.setAlignment( Pos.CENTER_LEFT );
            opacityRow.setPadding( new Insets( 4, 8, 4, 8 ) );
            boolean[] syncingOpacity = {false};
            boolean[] opacityUndoRecorded = {false};
            opacitySlider.setOnMousePressed( ev -> opacityUndoRecorded[ 0 ] = false );
            opacitySlider.valueProperty().addListener( ( o, ov, nv ) -> {
            double alpha = Math.max( 0.0, Math.min( 1.0, nv.doubleValue() ) );
            opacityValue.setText( Math.round( alpha * 100 ) + "%" );
            if ( syncingOpacity[ 0 ] ) {
                return;
            }
            if ( !opacityUndoRecorded[ 0 ] ) {
                ssv.recordUndoPoint();
                opacityUndoRecorded[ 0 ] = true;
            }
            setStripeOpacity( alpha );
            ssv.notifyViewportChanged();
            } );
            opacitySlider.setOnScroll( ev -> {
            double step = ev.getDeltaY() > 0 ? 0.05 : -0.05;
            double next = Math.max( 0.0, Math.min( 1.0, opacitySlider.getValue() + step ) );
            opacityUndoRecorded[ 0 ] = false;
            opacitySlider.setValue( next );
            ev.consume();
            } );
            menu.setOnShowing( ev -> {
            opacityUndoRecorded[ 0 ] = false;
            syncingOpacity[ 0 ] = true;
            try {
                opacitySlider.setValue( stripeOpacity );
                opacityValue.setText( Math.round( stripeOpacity * 100 ) + "%" );
            }
            finally {
                syncingOpacity[ 0 ] = false;
            }
            } );
            CustomMenuItem opacityItem = new CustomMenuItem( opacityRow, false );

            MenuItem deleteBranchMI = SSV.menuItem( "Delete", FontAwesomeSolid.TRASH_ALT, Color.RED );

            deleteBranchMI.setOnAction( ev -> {
            ssv.recordUndoPoint();
            deleteOnly();
            ssv.notifyViewportChanged();
            } );
            menu.getItems().addAll( addVertex, opacityItem, new SeparatorMenuItem(), deleteBranchMI );
            menu.getStyleClass().add( "kb-context-menu" );
            installDrag();
        }

        private void installDrag() {
            path.setOnMousePressed( e -> {
            ssv.noteProperty.setValue( owner.note );
            if ( e.getButton() != MouseButton.PRIMARY ) {
                return;
            }
            movedDuringDrag = false;
            ssv.beginAnnotationUndo();
            dragStartVertexX = owner.getVertexX();
            dragStartVertexY = owner.getVertexY();
            pressSceneX = e.getSceneX();
            pressSceneY = e.getSceneY();
            dragStartPoints = new ArrayList<>();
            for ( double[] p : points ) {
                dragStartPoints.add( new double[]{p[ 0 ], p[ 1 ]} );
            }
            path.setCursor( Cursor.MOVE );
            e.consume();
            } );
            path.setOnMouseDragged( e -> {
            if ( e.getButton() != MouseButton.PRIMARY || dragStartPoints == null || path.getParent() == null ) {
                return;
            }
            Point2D pressInParent = path.getParent().sceneToLocal( pressSceneX, pressSceneY );
            Point2D currentInParent = path.getParent().sceneToLocal( e.getSceneX(), e.getSceneY() );
            if ( pressInParent == null || currentInParent == null ) {
                return;
            }
            double dx = currentInParent.getX() - pressInParent.getX();
            double dy = currentInParent.getY() - pressInParent.getY();
            if ( Math.abs( dx ) > 0.5 || Math.abs( dy ) > 0.5 ) {
                movedDuringDrag = true;
            }
            int count = Math.min( points.size(), dragStartPoints.size() );
            for ( int i = 0; i < count; i++ ) {
                points.get( i )[ 0 ] = dragStartPoints.get( i )[ 0 ] + dx;
                points.get( i )[ 1 ] = dragStartPoints.get( i )[ 1 ] + dy;
            }
            rebuildPath();
            rebuildHandlePositions();
            owner.followVertexMove( dragStartVertexX + dx, dragStartVertexY + dy );
            e.consume();
            } );
            path.setOnMouseReleased( event -> {
            dragStartPoints = null;
            if ( event.getButton() == MouseButton.PRIMARY ) {
                ssv.commitAnnotationUndo( movedDuringDrag );
                if ( movedDuringDrag ) {
                    ssv.notifyViewportChanged();
                }
                movedDuringDrag = false;
            }
            if ( event.getButton() == MouseButton.SECONDARY ) {
                int segIndex = nearestSegment( event.getX(), event.getY() );
                addVertex.setOnAction( ev -> insertVertexAtMidpoint( segIndex ) );
                menu.show( (Node) event.getSource(), event.getScreenX(), event.getScreenY() );
            }
            path.setCursor( Cursor.DEFAULT );
            event.consume();
            } );
        }

        void translateBy( double dx, double dy ) {
            for ( double[] p : points ) {
                p[ 0 ] += dx;
                p[ 1 ] += dy;
            }
            rebuildPath();
            rebuildHandlePositions();
        }

        void setSelected( boolean sel ) {
            handles.forEach( h -> h.setVisible( sel ) );
        }

        private void rebuildPath() {
            path.getElements().clear();
            if ( points.isEmpty() ) {
                return;
            }
            path.getElements().add( new MoveTo( points.get( 0 )[ 0 ], points.get( 0 )[ 1 ] ) );
            for ( int i = 1; i < points.size(); i++ ) {
                path.getElements().add( new LineTo( points.get( i )[ 0 ], points.get( i )[ 1 ] ) );
            }
            if ( points.size() >= 3 ) {
                path.getElements().add( new ClosePath() );
            }
        }

        private void rebuildHandles() {
            ssv.verticesLayer.getChildren().removeAll( handles );
            handles.clear();
            Color fill = owner.getCallout().colorProperty.get();
            for ( int i = 0; i < points.size(); i++ ) {
                final int idx = i;
                Vx h = new Vx( ssv.scale.xProperty(), points.get( i )[ 0 ], points.get( i )[ 1 ], 4 );
                if ( fill != null ) {
                    h.setIdleFill( fill );
                }
                h.setOnMousePressed( e -> {
                if ( e.getButton() == MouseButton.PRIMARY ) {
                    handleMovedDuringDrag = false;
                    ssv.beginAnnotationUndo();
                }
                e.consume();
                } );
                h.setOnMouseDragged( e -> {
                if ( e.getButton() != MouseButton.PRIMARY || idx < 0 || idx >= points.size() ) {
                    return;
                }
                Point2D p = ssv.verticesLayer.sceneToLocal( e.getSceneX(), e.getSceneY() );
                if ( p == null ) {
                    return;
                }
                handleMovedDuringDrag = true;
                points.get( idx )[ 0 ] = p.getX();
                points.get( idx )[ 1 ] = p.getY();
                h.setCenterX( p.getX() );
                h.setCenterY( p.getY() );
                rebuildPath();
                e.consume();
                } );

                ContextMenu handleMenu = new ContextMenu();
                handleMenu.getStyleClass().add( "kb-context-menu" );
                MenuItem deleteVertexMI = SSV.menuItem( "Delete", FontAwesomeSolid.TRASH_ALT, Color.RED );

                deleteVertexMI.setOnAction( ev -> removeVertex( idx ) );
                handleMenu.getItems().add( deleteVertexMI );

                h.setOnMouseReleased( e -> {
                if ( e.getButton() == MouseButton.PRIMARY ) {
                    ssv.commitAnnotationUndo( handleMovedDuringDrag );
                    if ( handleMovedDuringDrag ) {
                        ssv.notifyViewportChanged();
                    }
                    handleMovedDuringDrag = false;
                }
                if ( e.getButton() == MouseButton.SECONDARY ) {
                    handleMenu.show( h, e.getScreenX(), e.getScreenY() );
                }
                h.setCursor( Cursor.DEFAULT );
                } );

                handles.add( h );
                ssv.verticesLayer.getChildren().add( h );
            }
        }

        private void rebuildHandlePositions() {
            int count = Math.min( handles.size(), points.size() );
            for ( int i = 0; i < count; i++ ) {
                handles.get( i ).setCenterX( points.get( i )[ 0 ] );
                handles.get( i ).setCenterY( points.get( i )[ 1 ] );
            }
        }

        private void removeVertex( int idx ) {
            if ( points.size() <= 3 || idx < 0 || idx >= points.size() ) {
                return;
            }
            ssv.recordUndoPoint();
            points.remove( idx );
            rebuildPath();
            rebuildHandles();
            ssv.notifyViewportChanged();
        }

        private void insertVertexAtMidpoint( int segIndex ) {
            if ( points.isEmpty() || segIndex < 0 || segIndex >= points.size() ) {
                return;
            }
            ssv.recordUndoPoint();
            double[] a = points.get( segIndex );
            double[] b = points.get( ( segIndex + 1 ) % points.size() );
            points.add( segIndex + 1, new double[]{( a[ 0 ] + b[ 0 ] ) / 2, ( a[ 1 ] + b[ 1 ] ) / 2} );
            rebuildPath();
            rebuildHandles();
            ssv.notifyViewportChanged();
        }

        private int nearestSegment( double x, double y ) {
            int best = 0;
            double bestDist = Double.MAX_VALUE;
            for ( int i = 0; i < points.size(); i++ ) {
                double[] a = points.get( i );
                double[] b = points.get( ( i + 1 ) % points.size() );
                double dist = distToSegment( x, y, a[ 0 ], a[ 1 ], b[ 0 ], b[ 1 ] );
                if ( dist < bestDist ) {
                    bestDist = dist;
                    best = i;
                }
            }
            return best;
        }

        private double distToSegment( double px, double py, double ax, double ay, double bx, double by ) {
            double dx = bx - ax;
            double dy = by - ay;
            double len2 = dx * dx + dy * dy;
            if ( len2 == 0 ) {
                return Math.hypot( px - ax, py - ay );
            }
            double t = Math.max( 0, Math.min( 1, ( ( px - ax ) * dx + ( py - ay ) * dy ) / len2 ) );
            return Math.hypot( px - ( ax + t * dx ), py - ( ay + t * dy ) );
        }

        void deleteOnly() {
            menu.hide();
            ssv.notesLayer.getChildren().remove( path );
            ssv.verticesLayer.getChildren().removeAll( handles );
            handles.clear();
            owner.setBody( null );
        }

        Body duplicateOnto( Neck newOwner, double dx, double dy ) {
            List<double[]> shifted = new ArrayList<>();
            for ( double[] p : points ) {
                shifted.add( new double[]{p[ 0 ] + dx, p[ 1 ] + dy} );
            }
            Body copy = new Body( newOwner, shifted );
            copy.setStripeOpacity( stripeOpacity );
            return copy;
        }

        private Paint markerPattern() {
            Color base = owner.getCallout().colorProperty.get();
            if ( base == null ) {
                base = Note.DEFAULT_COLOR;
            }
            Color stripe = Color.color(
                    base.getRed(),
                    base.getGreen(),
                    base.getBlue(),
                    Math.max( 0.0, Math.min( 1.0, base.getOpacity() * stripeOpacity ) )
            );
            return new LinearGradient(
                    0, 0, 10, 10, false, CycleMethod.REPEAT,
                    new Stop( 0.0, stripe ),
                    new Stop( 0.45, stripe ),
                    new Stop( 0.45, Color.TRANSPARENT ),
                    new Stop( 1.0, Color.TRANSPARENT )
            );
        }
    }

    static class Neck {
        private static final double SHAFT_WIDTH = 4.4;
        private static final double HEAD_LENGTH = 16.0;
        private static final double HEAD_HALF_WIDTH = 7.5;
        private static final Color HOVER_FILL = Color.LIME;
        private static final InnerShadow ARROW_INNER_SHADOW =
                new InnerShadow( BlurType.GAUSSIAN, Color.rgb( 0, 0, 0, 0.45 ), 3.5, 0.2, 0, 0.6 );

        final Note note;
        final SSV ssv;
        final Line line = new Line();
        final Polygon arrowHead = new Polygon();
        final ContextMenu menu = new ContextMenu();
        final MenuItem defineArea = SSV.menuItem( "Define Area", FontAwesomeSolid.DRAW_POLYGON, Color.YELLOW );
        private final ChangeListener<Number> headBoundsListener = ( o, ov, nv ) -> updateLine();
        Body body;
        private double tipX, tipY;
        private Color idleFill = Note.DEFAULT_COLOR;
        double pressSceneX, pressSceneY, startCX, startCY;
        boolean movedDuringDrag = false;

        Neck( Note note, double targetX, double targetY ) {
            this.note = Objects.requireNonNull( note, "note" );
            this.ssv = note.ssv;
            this.tipX = Double.isFinite( targetX ) ? targetX : 0;
            this.tipY = Double.isFinite( targetY ) ? targetY : 0;

            Color stroke = note.colorProperty.getValue();
            Color safeStroke = stroke != null ? stroke : Note.DEFAULT_COLOR;
            line.setFill( null );
            line.setStrokeWidth( SHAFT_WIDTH );
            line.setStrokeLineCap( StrokeLineCap.ROUND );
            line.setEffect( ssv.isDropShadowsEnabled() ? ARROW_INNER_SHADOW : null );
            line.setMouseTransparent( true );

            arrowHead.setStroke( null );
            arrowHead.setStrokeWidth( 0 );
            arrowHead.setEffect( ssv.isDropShadowsEnabled() ? ARROW_INNER_SHADOW : null );
            arrowHead.setCursor( Cursor.CROSSHAIR );
            setColor( safeStroke );

            ssv.verticesLayer.getChildren().add( arrowHead );
            ssv.notesLayer.getChildren().add( line );
            line.toBack();

            note.head.layoutXProperty().addListener( headBoundsListener );
            note.head.layoutYProperty().addListener( headBoundsListener );
            note.head.widthProperty().addListener( headBoundsListener );
            note.head.heightProperty().addListener( headBoundsListener );
            updateLine();

            installArrowHeadDrag();
            installArrowHeadContextMenu();
        }

        void setDropShadowsEnabled( boolean enabled ) {
            line.setEffect( enabled ? ARROW_INNER_SHADOW : null );
            arrowHead.setEffect( enabled ? ARROW_INNER_SHADOW : null );
        }

        void setColor( Color color ) {
            Color safe = color != null ? color : Note.DEFAULT_COLOR;
            idleFill = safe;
            line.setStroke( safe );
            arrowHead.setFill( safe );
        }

        double getVertexX() {
            return tipX;
        }

        double getVertexY() {
            return tipY;
        }

        Note getCallout() {
            return note;
        }

        void setBody( Body b ) {
            this.body = b;
        }

        private void updateLine() {
            Bounds b = note.head.getBoundsInParent();
            double sx = b.getCenterX();
            double sy = b.getCenterY();
            double dx = tipX - sx;
            double dy = tipY - sy;
            double dist = Math.hypot( dx, dy );
            double ux = dist > 0.001 ? dx / dist : 1.0;
            double uy = dist > 0.001 ? dy / dist : 0.0;

            double shaftRetreat = HEAD_LENGTH * 0.72;
            double ex = dist > shaftRetreat ? tipX - ux * shaftRetreat : sx;
            double ey = dist > shaftRetreat ? tipY - uy * shaftRetreat : sy;
            line.setStartX( sx );
            line.setStartY( sy );
            line.setEndX( ex );
            line.setEndY( ey );

            double baseX = tipX - ux * HEAD_LENGTH;
            double baseY = tipY - uy * HEAD_LENGTH;
            double px = -uy * HEAD_HALF_WIDTH;
            double py = ux * HEAD_HALF_WIDTH;
            arrowHead.getPoints().setAll(
                    tipX, tipY,
                    baseX + px, baseY + py,
                    baseX - px, baseY - py
            );
        }

        private void installArrowHeadDrag() {
            arrowHead.setOnMouseEntered( e -> arrowHead.setFill( HOVER_FILL ) );
            arrowHead.setOnMouseExited( e -> arrowHead.setFill( idleFill ) );
            arrowHead.setOnMousePressed( e -> {
            if ( e.getButton() != MouseButton.PRIMARY ) {
                return;
            }
            movedDuringDrag = false;
            ssv.beginAnnotationUndo();
            pressSceneX = e.getSceneX();
            pressSceneY = e.getSceneY();
            startCX = tipX;
            startCY = tipY;
            e.consume();
            } );
            arrowHead.setOnMouseDragged( e -> {
            if ( e.getButton() != MouseButton.PRIMARY || arrowHead.getParent() == null ) {
                return;
            }
            Point2D pressInParent = arrowHead.getParent().sceneToLocal( pressSceneX, pressSceneY );
            Point2D currentInParent = arrowHead.getParent().sceneToLocal( e.getSceneX(), e.getSceneY() );
            if ( pressInParent == null || currentInParent == null ) {
                return;
            }
            double dx = currentInParent.getX() - pressInParent.getX();
            double dy = currentInParent.getY() - pressInParent.getY();
            if ( Math.abs( dx ) > 0.5 || Math.abs( dy ) > 0.5 ) {
                movedDuringDrag = true;
            }
            tipX = startCX + dx;
            tipY = startCY + dy;
            updateLine();
            e.consume();
            } );
            arrowHead.setOnMouseReleased( e -> {
            if ( e.getButton() == MouseButton.PRIMARY ) {
                ssv.commitAnnotationUndo( movedDuringDrag );
                if ( movedDuringDrag ) {
                    ssv.notifyViewportChanged();
                }
                movedDuringDrag = false;
            }
            if ( e.getButton() == MouseButton.SECONDARY ) {
                if ( body == null ) {
                    if ( !menu.getItems().contains( defineArea ) ) {
                        menu.getItems().add( 0, defineArea );
                    }
                }
                else {
                    menu.getItems().remove( defineArea );
                }
                menu.show( (Node) e.getSource(), e.getScreenX(), e.getScreenY() );
            }
            e.consume();
            } );
        }

        private void installArrowHeadContextMenu() {
            MenuItem duplicateBranch = SSV.menuItem( "Duplicate", FontAwesomeSolid.CLONE, Color.CYAN );
            MenuItem delete = SSV.menuItem( "Delete", FontAwesomeSolid.TRASH_ALT, Color.RED );

            defineArea.setOnAction( ev -> ssv.beginDrawingArea( this ) );

            duplicateBranch.setOnAction( ev -> {
            ssv.recordUndoPoint();
            note.getNecks().add( duplicateOnto( note, 20, 20 ) );
            ssv.notifyViewportChanged();
            } );

            delete.setOnAction( ev -> {
            ssv.recordUndoPoint();
            deleteWithBody();
            ssv.notifyViewportChanged();
            } );
            menu.getItems().addAll( duplicateBranch, delete );
            menu.getStyleClass().add( "kb-context-menu" );
        }

        void deleteWithBody() {
            menu.hide();
            ssv.onNeckDeleted( this );
            note.head.layoutXProperty().removeListener( headBoundsListener );
            note.head.layoutYProperty().removeListener( headBoundsListener );
            note.head.widthProperty().removeListener( headBoundsListener );
            note.head.heightProperty().removeListener( headBoundsListener );
            if ( body != null ) {
                body.deleteOnly();
            }
            ssv.verticesLayer.getChildren().remove( arrowHead );
            ssv.notesLayer.getChildren().remove( line );
            note.getNecks().remove( this );
        }

        Neck duplicateOnto( Note newHead, double dx, double dy ) {
            Neck copy = new Neck( newHead, tipX + dx, tipY + dy );
            if ( body != null ) {
                copy.setBody( body.duplicateOnto( copy, dx, dy ) );
            }
            return copy;
        }

        void followVertexMove( double x, double y ) {
            tipX = x;
            tipY = y;
            updateLine();
        }
    }
}
