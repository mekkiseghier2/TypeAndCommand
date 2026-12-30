package github.com.mekkiseghier.TypeAndCommand.tools.ssv;

import javafx.beans.property.DoubleProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.scene.Cursor;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.StrokeType;

/**
 * Scale-compensated draggable handle vertex for SSV annotations and measurements.
 */
public class Vx extends Circle {
    private static final Color SELECTED_FILL = Color.LIME;

    private Color idleFill = Color.CRIMSON;
    @SuppressWarnings( "FieldCanBeLocal" )
    private final ChangeListener<Number> scaleListener = ( obs, o, n ) -> {
    if ( n != null ) {
        updateCompensation( n.doubleValue() );
    }
    };

    public Vx( DoubleProperty scaleXProperty, double radius ) {
        this( scaleXProperty, 0, 0, radius );
    }

    public Vx( DoubleProperty scaleXProperty, double x, double y, double radius ) {
        super( Double.isFinite( x ) ? x : 0, Double.isFinite( y ) ? y : 0, Math.max( 0.5, Double.isFinite( radius ) ? radius : 4 ), Color.CRIMSON );
        init( scaleXProperty );
    }

    private void init( DoubleProperty scaleXProperty ) {
        if ( scaleXProperty != null ) {
            scaleXProperty.addListener( new WeakChangeListener<>( scaleListener ) );
            updateCompensation( scaleXProperty.get() );
        }
        setStroke( Color.web( "#f8fafc", 0.92 ) );
        setStrokeWidth( 1.1 );
        setStrokeType( StrokeType.OUTSIDE );
        addHandlers();
        setCursor( Cursor.CROSSHAIR );
    }

    private void updateCompensation( double factor ) {
        double safe = Double.isFinite( factor ) ? Math.max( 0.05, factor ) : 1.0;
        setScaleX( 1.0 / safe );
        setScaleY( 1.0 / safe );
    }

    public void setIdleFill( Color idleFill ) {
        if ( idleFill == null ) {
            return;
        }
        this.idleFill = idleFill;
        setFill( idleFill );
    }

    private void addHandlers() {
        setOnMouseEntered( event -> setFill( SELECTED_FILL ) );
        setOnMouseExited( event -> setFill( idleFill ) );
    }
}
