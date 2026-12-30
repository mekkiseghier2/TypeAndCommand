package github.com.mekkiseghier.TypeAndCommand.tools.ssv;

import javafx.beans.value.ChangeListener;
import javafx.geometry.Point2D;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.input.MouseButton;
import javafx.scene.paint.Color;
import javafx.scene.shape.Polygon;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Triangle measurement overlay displaying side pixel lengths and vertex angles on an SSV canvas.
 */
public class MeasureX {
    private static final double ANGLE_LABEL_OFFSET = 30;

    private final SSV ssv;
    private final Polygon poly = new Polygon();
    private final Point2D[] pts = new Point2D[ 3 ];
    private final List<Vx> handles = new ArrayList<>();
    private final Label[] segLabels = new Label[ 3 ];
    private final Label[] angLabels = new Label[ 3 ];
    private final ContextMenu menu = new ContextMenu();
    private final ChangeListener<Number> scaleListener = ( obs, oldVal, newVal ) -> {
    if ( newVal != null ) {
        updateLabelsScales( newVal.doubleValue() );
    }
    };
    private int stage = 1;
    private boolean selected = false;
    private boolean deleted = false;
    private Point2D pressScene;
    private Point2D[] dragStart;

    MeasureX( SSV ssv, Point2D first ) {
        this.ssv = Objects.requireNonNull( ssv, "ssv" );
        Point2D safeFirst = first != null ? first : Point2D.ZERO;
        Arrays.fill( pts, safeFirst );

        poly.setStroke( Color.web( "#d0e8ff" ) );
        poly.setStrokeWidth( 1.2 );
        poly.getStrokeDashArray().addAll( 4.0, 4.0 );
        poly.setFill( Color.web( "#00ffff44" ) );
        poly.setMouseTransparent( true );
        ssv.notesLayer.getChildren().add( poly );

        for ( int i = 0; i < 3; i++ ) {
            segLabels[ i ] = createLabel( "navy" );
            angLabels[ i ] = createLabel( "darkred" );
            ssv.verticesLayer.getChildren().addAll( segLabels[ i ], angLabels[ i ] );
        }

        MenuItem delete = new MenuItem( "Delete" );
        delete.setOnAction( ev -> delete() );
        menu.getItems().add( delete );
        menu.getStyleClass().add( "kb-context-menu" );
        installDrag();
        refresh();
        ssv.scale.xProperty().addListener( scaleListener );
        updateLabelsScales( ssv.scale.getX() );
    }

    private void updateLabelsScales( double value ) {
        double safe = Math.max( 0.05, value );
        double inv = 1.0 / safe;
        for ( Label label : segLabels ) {
            label.setScaleX( inv );
            label.setScaleY( inv );
        }
        for ( Label label : angLabels ) {
            label.setScaleX( inv );
            label.setScaleY( inv );
        }
    }

    private Label createLabel( String bg ) {
        Label l = new Label();
        l.setStyle( "-fx-background-color: " + bg + "; -fx-text-fill: white;"
                    + "-fx-padding: 1 4 1 4; -fx-font-size: 11px; -fx-background-radius: 3;" );
        l.setMouseTransparent( true );
        return l;
    }

    void updateEnd( Point2D p ) {
        if ( deleted || p == null || stage >= 3 ) {
            return;
        }
        pts[ stage ] = p;
        if ( stage == 1 ) {
            pts[ 2 ] = p;
        }
        refresh();
    }

    boolean addPoint( Point2D p ) {
        if ( deleted ) {
            return true;
        }
        if ( stage >= 3 ) {
            return true;
        }
        if ( p == null ) {
            return false;
        }
        updateEnd( p );
        stage++;
        if ( stage == 2 ) {
            pts[ 2 ] = p;
            refresh();
            return false;
        }
        finishDrawing();
        return true;
    }

    void translateBy( double dx, double dy ) {
        if ( deleted || ( dx == 0 && dy == 0 ) ) {
            return;
        }
        for ( int i = 0; i < 3; i++ ) {
            if ( pts[ i ] != null ) {
                pts[ i ] = new Point2D( pts[ i ].getX() + dx, pts[ i ].getY() + dy );
            }
        }
        refresh();
    }

    void transform( double scale, double ox, double oy ) {
        if ( deleted ) {
            return;
        }
        for ( int i = 0; i < 3; i++ ) {
            if ( pts[ i ] != null ) {
                pts[ i ] = new Point2D( pts[ i ].getX() * scale + ox, pts[ i ].getY() * scale + oy );
            }
        }
        refresh();
    }

    private void finishDrawing() {
        poly.setMouseTransparent( false );
        createHandles();
        setSelected( true );
        refresh();
        ssv.mode = SSV.Mode.IDLE;
    }

    private void installDrag() {
        poly.setOnMousePressed( e -> {
        if ( deleted || ssv.mode != SSV.Mode.IDLE ) {
            return;
        }
        if ( e.getButton() == MouseButton.PRIMARY ) {
            pressScene = new Point2D( e.getSceneX(), e.getSceneY() );
            dragStart = pts.clone();
            setSelected( true );
            poly.setCursor( Cursor.MOVE );
        }
        e.consume();
        } );
        poly.setOnMouseDragged( e -> {
        if ( deleted || ssv.mode != SSV.Mode.IDLE ) {
            return;
        }
        if ( dragStart == null || pressScene == null || e.getButton() != MouseButton.PRIMARY || poly.getParent() == null ) {
            return;
        }
        Point2D curLocal = poly.getParent().sceneToLocal( e.getSceneX(), e.getSceneY() );
        Point2D pressLocal = poly.getParent().sceneToLocal( pressScene );
        if ( curLocal == null || pressLocal == null ) {
            return;
        }
        Point2D delta = curLocal.subtract( pressLocal );
        for ( int i = 0; i < 3; i++ ) {
            if ( dragStart[ i ] != null ) {
                pts[ i ] = dragStart[ i ].add( delta );
            }
        }
        refresh();
        e.consume();
        } );
        poly.setOnMouseReleased( e -> {
        if ( deleted || ssv.mode != SSV.Mode.IDLE ) {
            return;
        }
        dragStart = null;
        pressScene = null;
        poly.setCursor( Cursor.DEFAULT );
        if ( e.getButton() == MouseButton.SECONDARY && e.getSource() instanceof Node src ) {
            menu.show( src, e.getScreenX(), e.getScreenY() );
        }
        e.consume();
        } );
    }

    private void createHandles() {
        ssv.verticesLayer.getChildren().removeAll( handles );
        handles.clear();
        for ( int i = 0; i < 3; i++ ) {
            final int idx = i;
            Vx h = new Vx( ssv.scale.xProperty(), 4 );
            h.setCursor( Cursor.CROSSHAIR );
            h.setOnMouseDragged( e -> {
            if ( deleted || ssv.mode != SSV.Mode.IDLE || e.getButton() != MouseButton.PRIMARY || h.getParent() == null ) {
                return;
            }
            Point2D local = h.getParent().sceneToLocal( e.getSceneX(), e.getSceneY() );
            if ( local == null ) {
                return;
            }
            pts[ idx ] = local;
            refresh();
            e.consume();
            } );
            handles.add( h );
            ssv.verticesLayer.getChildren().add( h );
        }
    }

    void delete() {
        if ( deleted ) {
            return;
        }
        deleted = true;
        menu.hide();
        ssv.scale.xProperty().removeListener( scaleListener );
        ssv.notesLayer.getChildren().remove( poly );
        ssv.verticesLayer.getChildren().removeAll( handles );
        ssv.verticesLayer.getChildren().removeAll( segLabels );
        ssv.verticesLayer.getChildren().removeAll( angLabels );
        ssv.onMeasureDeleted( this );
    }

    boolean isOwnedNode( Node n ) {
        if ( n == poly ) {
            return true;
        }
        if ( handles.contains( n ) ) {
            return true;
        }
        for ( Label l : segLabels ) {
            if ( l == n ) {
                return true;
            }
        }
        for ( Label l : angLabels ) {
            if ( l == n ) {
                return true;
            }
        }
        return false;
    }

    int getStage() {
        return stage;
    }

    private void refresh() {
        if ( deleted || pts[ 0 ] == null || pts[ 1 ] == null || pts[ 2 ] == null ) {
            return;
        }
        poly.getPoints().setAll(
                pts[ 0 ].getX(), pts[ 0 ].getY(),
                pts[ 1 ].getX(), pts[ 1 ].getY(),
                pts[ 2 ].getX(), pts[ 2 ].getY()
        );
        for ( int i = 0; i < handles.size() && i < pts.length; i++ ) {
            handles.get( i ).setCenterX( pts[ i ].getX() );
            handles.get( i ).setCenterY( pts[ i ].getY() );
        }
        for ( int i = 0; i < 3; i++ ) {
            updateSegmentLabel( i );
            updateAngleLabel( i );
        }
    }

    private void updateSegmentLabel( int i ) {
        Point2D a = pts[ i ];
        Point2D b = pts[ ( i + 1 ) % 3 ];
        if ( a == null || b == null ) {
            segLabels[ i ].setVisible( false );
            return;
        }
        double len = a.distance( b );
        boolean valid = ( stage >= 2 || i == 0 ) && Double.isFinite( len ) && len > 1e-6;
        boolean show = valid && ( stage < 3 || selected );
        segLabels[ i ].setVisible( show );
        if ( !show ) {
            return;
        }
        segLabels[ i ].setText( String.format( java.util.Locale.US, "%.0f px", len ) );
        place( segLabels[ i ], a.midpoint( b ) );
    }

    private void updateAngleLabel( int i ) {
        Point2D v = pts[ i ];
        Point2D prev = pts[ ( i + 2 ) % 3 ];
        Point2D next = pts[ ( i + 1 ) % 3 ];
        if ( v == null || prev == null || next == null ) {
            angLabels[ i ].setVisible( false );
            return;
        }
        Point2D u = prev.subtract( v );
        Point2D w = next.subtract( v );
        double lu = u.magnitude();
        double lw = w.magnitude();
        boolean valid = stage >= 2 && Double.isFinite( lu ) && Double.isFinite( lw ) && lu > 1e-6 && lw > 1e-6;
        boolean show = valid && ( stage < 3 || selected );
        angLabels[ i ].setVisible( show );
        if ( !show ) {
            return;
        }

        double cos = u.dotProduct( w ) / ( lu * lw );
        double deg = Math.toDegrees( Math.acos( Math.max( -1, Math.min( 1, cos ) ) ) );
        if ( !Double.isFinite( deg ) ) {
            angLabels[ i ].setVisible( false );
            return;
        }
        angLabels[ i ].setText( String.format( java.util.Locale.US, "%.1f°", deg ) );

        Point2D bis = u.normalize().add( w.normalize() );
        if ( bis.magnitude() < 1e-9 ) {
            bis = new Point2D( -u.getY(), u.getX() );
        }
        if ( bis.magnitude() < 1e-9 ) {
            angLabels[ i ].setVisible( false );
            return;
        }
        double off = Math.min( ANGLE_LABEL_OFFSET, 0.4 * Math.min( lu, lw ) );
        place( angLabels[ i ], v.add( bis.normalize().multiply( off ) ) );
    }

    private void place( Label l, Point2D p ) {
        if ( l == null || p == null || !Double.isFinite( p.getX() ) || !Double.isFinite( p.getY() ) ) {
            return;
        }
        if ( l.getScene() != null ) {
            l.applyCss();
        }
        l.setLayoutX( p.getX() - l.prefWidth( -1 ) / 2 );
        l.setLayoutY( p.getY() - l.prefHeight( -1 ) / 2 );
    }

    public void setSelected( boolean sel ) {
        this.selected = sel;
        handles.forEach( h -> h.setVisible( sel ) );
        poly.toFront();
        refresh();
        for ( Label label : segLabels ) {
            if ( label.isVisible() ) {
                label.toFront();
            }
        }
        for ( Label angLabel : angLabels ) {
            if ( angLabel.isVisible() ) {
                angLabel.toFront();
            }
        }
    }
}
