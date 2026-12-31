package github.com.mekkiseghier.TypeAndCommand.ui;

import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Labeled;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Makes a Region draggable, optionally resizable and scalable, pinnable,
 * and smoothly fade on long press of its frame or drag targets.
 */
public final class ResizableDraggable {

    private static final double RESIZE_MARGIN = 5.0;
    private static final double MIN_WIDTH = 80;
    private static final double MIN_HEIGHT = 60;
    private static final double MIN_VISIBLE_HANDLE_X = 48;
    private static final double MIN_VISIBLE_HANDLE_Y = 32;
    private static final double FADE_CANCEL_MOVE_PX = 4.0;

    private final Region inner;
    private final Node parent;
    private final boolean resizable;
    private final boolean scalable;
    private final boolean constrainToParent;

    private DragMode dragMode = DragMode.NONE;
    private double clickX, clickY;
    private double startX, startY;
    private double startW, startH;

    private static volatile boolean globalFadeEnabled = true;
    private static volatile Consumer<Boolean> globalFadeHandler;
    private static final List<WeakReference<ResizableDraggable>> INSTANCES = new ArrayList<>();

    private boolean pinned = false;
    private boolean fadeOnPress = true;
    private boolean holdingFade = false;
    private boolean suppressSceneReset = false;
    private FadeTransition fadeOut;
    private FadeTransition fadeIn;
    private final List<Node> targets = new ArrayList<>();

    private ResizableDraggable(
            Region inner,
            Node parent,
            boolean resizable,
            boolean scalable,
            boolean constrainToParent,
            Node... targets
    ) {
        this.inner = inner;
        this.parent = parent;
        this.resizable = resizable;
        this.scalable = scalable;
        this.constrainToParent = constrainToParent;
        this.targets.add( inner );
        if ( targets != null ) {
            this.targets.addAll( List.of( targets ) );
        }
        INSTANCES.removeIf( ref -> ref.get() == null );
        INSTANCES.add( new WeakReference<>( this ) );
        install();
    }

    public boolean isTargetValid( Event event ) {
        if ( !( event.getTarget() instanceof Node eventTarget ) ) {
            return false;
        }
        for ( Node target : targets ) {
            if ( eventTarget == target ) {
                return true;
            }
            if ( target instanceof Labeled ) {
                Node ancestor = eventTarget.getParent();
                while ( ancestor != null ) {
                    if ( ancestor == target ) {
                        return true;
                    }
                    ancestor = ancestor.getParent();
                }
            }
        }
        return false;
    }

    public static ResizableDraggable makeDraggableAndResizable(
            Region inner, Node parent, boolean scalable, Node... targets ) {
        return makeDraggableAndResizable( inner, parent, scalable, false, targets );
    }

    public static ResizableDraggable makeDraggableAndResizable(
            Region inner, Node parent, boolean scalable, boolean constrainToParent, Node... targets ) {
        return new ResizableDraggable( inner, parent, true, scalable, constrainToParent, targets );
    }

    public static ResizableDraggable makeDraggable( Region inner, Node parent, Node... targets ) {
        return makeDraggable( inner, parent, false, targets );
    }

    public static ResizableDraggable makeDraggable(
            Region inner, Node parent, boolean constrainToParent, Node... targets ) {
        return new ResizableDraggable( inner, parent, false, false, constrainToParent, targets );
    }

    public void pin() {
        pinned = true;
        dragMode = DragMode.NONE;
        inner.setCursor( Cursor.DEFAULT );
    }

    public void unpin() {
        pinned = false;
    }

    public boolean isPinned() {
        return pinned;
    }

    public static boolean isGlobalFadeEnabled() {
        return globalFadeEnabled;
    }

    public static void setGlobalFadeEnabled( boolean enabled ) {
        globalFadeEnabled = enabled;
        if ( !enabled ) {
            Consumer<Boolean> handler = globalFadeHandler;
            if ( handler != null ) {
                handler.accept( false );
            }
            INSTANCES.removeIf( ref -> {
            ResizableDraggable rd = ref.get();
            if ( rd == null ) {
                return true;
            }
            rd.holdingFade = false;
            rd.cancelFadeAndRestoreImmediate();
            return false;
            } );
        }
    }

    public static void setGlobalFadeHandler( Consumer<Boolean> handler ) {
        globalFadeHandler = handler;
    }

    public ResizableDraggable setFadeOnPress( boolean fadeOnPress ) {
        this.fadeOnPress = fadeOnPress;
        if ( !fadeOnPress ) {
            if ( holdingFade ) {
                holdingFade = false;
                Consumer<Boolean> handler = globalFadeHandler;
                if ( handler != null ) {
                    handler.accept( false );
                }
            }
            cancelFadeAndRestoreImmediate();
        }
        return this;
    }

    public boolean isFadeOnPress() {
        return fadeOnPress;
    }

    public ResizableDraggable setClipToBounds( boolean clip ) {
        if ( clip ) {
            Rectangle r = new Rectangle();
            r.widthProperty().bind( inner.widthProperty() );
            r.heightProperty().bind( inner.heightProperty() );
            inner.setClip( r );
        }
        else {
            inner.setClip( null );
        }
        return this;
    }

    private void cancelFadeAndRestoreImmediate() {
        if ( fadeOut != null ) {
            fadeOut.stop();
        }
        if ( fadeIn != null ) {
            fadeIn.stop();
        }
        inner.setOpacity( 1.0 );
    }

    private void cancelHoldFadeForMove() {
        holdingFade = false;
        Consumer<Boolean> handler = globalFadeHandler;
        if ( handler != null ) {
            handler.accept( false );
            return;
        }
        fadeOut.stop();
        if ( inner.getOpacity() < 0.999 ) {
            fadeIn.stop();
            fadeIn.setFromValue( inner.getOpacity() );
            fadeIn.playFromStart();
        }
    }

    private void resetGesture() {
        dragMode = DragMode.NONE;
        if ( holdingFade ) {
            holdingFade = false;
            Consumer<Boolean> handler = globalFadeHandler;
            if ( handler != null ) {
                handler.accept( false );
                return;
            }
        }
        cancelFadeAndRestoreImmediate();
    }

    private void bringToFrontSafely() {
        List<Node> children = null;
        if ( parent instanceof Pane p ) {
            children = p.getChildren();
        }
        else if ( parent instanceof Group g ) {
            children = g.getChildren();
        }
        if ( children != null && !children.isEmpty() && children.get( children.size() - 1 ) == inner ) {
            return;
        }
        suppressSceneReset = true;
        try {
            inner.toFront();
            Utils.keepKeyboardInFront( inner );
        }
        finally {
            suppressSceneReset = false;
        }
    }

    private void install() {
        fadeOut = new FadeTransition( Duration.millis( 220 ), inner );
        fadeOut.setDelay( Duration.millis( 120 ) );
        fadeOut.setToValue( 0.1 );
        fadeOut.setInterpolator( Interpolator.EASE_IN );

        fadeIn = new FadeTransition( Duration.millis( 160 ), inner );
        fadeIn.setToValue( 1.0 );
        fadeIn.setInterpolator( Interpolator.EASE_IN );

        if ( resizable ) {
            inner.addEventFilter( MouseEvent.MOUSE_MOVED, e -> {
            if ( pinned || !isTargetValid( e ) ) {
                inner.setCursor( Cursor.DEFAULT );
                return;
            }
            DragMode mode = detectResizeMode( e.getX(), e.getY() );
            inner.setCursor( switch ( mode ) {
                case RESIZE_N, RESIZE_S -> Cursor.V_RESIZE;
                case RESIZE_E, RESIZE_W -> Cursor.H_RESIZE;
                case RESIZE_NE, RESIZE_SW -> Cursor.NE_RESIZE;
                case RESIZE_NW, RESIZE_SE -> Cursor.NW_RESIZE;
                default -> Cursor.MOVE;
            } );
            } );
        }
        else {
            inner.setCursor( Cursor.MOVE );
        }

        inner.addEventFilter( MouseEvent.MOUSE_PRESSED, e -> {
        bringToFrontSafely();
        if ( pinned || !isTargetValid( e ) || e.getButton() != MouseButton.PRIMARY ) {
            return;
        }

        clickX = e.getScreenX();
        clickY = e.getScreenY();

        startX = inner.getLayoutX();
        startY = inner.getLayoutY();

        if ( resizable ) {
            startW = inner.getWidth() > 0 ? inner.getWidth() : inner.getPrefWidth();
            startH = inner.getHeight() > 0 ? inner.getHeight() : inner.getPrefHeight();

            dragMode = detectResizeMode( e.getX(), e.getY() );
            if ( dragMode == DragMode.NONE ) {
                dragMode = DragMode.MOVE;
            }
        }
        else {
            dragMode = DragMode.MOVE;
        }

        if ( globalFadeEnabled && fadeOnPress && dragMode == DragMode.MOVE ) {
            holdingFade = true;
            Consumer<Boolean> handler = globalFadeHandler;
            if ( handler != null ) {
                handler.accept( true );
            }
            else {
                fadeIn.stop();
                fadeOut.stop();
                fadeOut.setFromValue( inner.getOpacity() );
                fadeOut.playFromStart();
            }
        }
        else if ( globalFadeHandler == null ) {
            cancelFadeAndRestoreImmediate();
        }
        e.consume();
        } );

        inner.addEventFilter( MouseEvent.MOUSE_DRAGGED, e -> {
        if ( pinned || dragMode == DragMode.NONE || e.getButton() != MouseButton.PRIMARY ) {
            return;
        }

        double dx = e.getScreenX() - clickX;
        double dy = e.getScreenY() - clickY;

        if ( dragMode == DragMode.MOVE ) {
            if ( holdingFade && Math.hypot( dx, dy ) >= FADE_CANCEL_MOVE_PX ) {
                cancelHoldFadeForMove();
            }
            moveTo( dx, dy );
            e.consume();
            return;
        }
        if ( !resizable ) {
            return;
        }

        double newX = startX;
        double newY = startY;
        double newW = startW;
        double newH = startH;

        if ( dragMode.east ) {
            newW = clampWidth( startW + dx );
        }
        if ( dragMode.west ) {
            newW = clampWidth( startW - dx );
            newX = startX + ( startW - newW );
        }
        if ( dragMode.south ) {
            newH = clampHeight( startH + dy );
        }
        if ( dragMode.north ) {
            newH = clampHeight( startH - dy );
            newY = startY + ( startH - newH );
        }
        if ( !dragMode.north && !dragMode.south ) {
            double requiredH = inner.minHeight( newW );
            if ( requiredH > newH ) {
                newH = clampHeight( requiredH );
            }
        }

        inner.setLayoutX( newX );
        inner.setLayoutY( newY );
        inner.setPrefSize( newW, newH );
        inner.resize( newW, newH );
        inner.requestLayout();
        if ( parent instanceof Parent p ) {
            p.requestLayout();
        }
        e.consume();
        } );

        inner.addEventFilter( MouseEvent.MOUSE_RELEASED, e -> {
        if ( e.getButton() == MouseButton.PRIMARY ) {
            boolean wasHoldingFade = holdingFade;
            holdingFade = false;
            Consumer<Boolean> handler = globalFadeHandler;
            if ( handler != null ) {
                if ( wasHoldingFade ) {
                    handler.accept( false );
                }
            }
            else {
                fadeOut.stop();
                if ( inner.getOpacity() < 0.999 ) {
                    fadeIn.stop();
                    fadeIn.setFromValue( inner.getOpacity() );
                    fadeIn.playFromStart();
                }
            }
        }
        boolean wasDragging = dragMode != DragMode.NONE;
        dragMode = DragMode.NONE;
        if ( resizable && !pinned ) {
            inner.setCursor( Cursor.DEFAULT );
        }
        if ( wasDragging ) {
            e.consume();
        }
        } );

        inner.visibleProperty().addListener( ( obs, wasVisible, isVisible ) -> {
        if ( !isVisible ) {
            resetGesture();
        }
        } );

        inner.sceneProperty().addListener( ( obs, oldScene, newScene ) -> {
        if ( newScene == null && !suppressSceneReset ) {
            resetGesture();
        }
        } );

        if ( scalable ) {
            inner.addEventFilter( ScrollEvent.SCROLL, e -> {
            if ( pinned || !isTargetValid( e ) ) {
                return;
            }

            double factor = e.getDeltaY() > 0 ? 1.05 : 1 / 1.05;

            double w = inner.getWidth();
            double h = inner.getHeight();
            double mx = e.getX();
            double my = e.getY();
            double oldScaleX = inner.getScaleX();
            double oldScaleY = inner.getScaleY();
            double nextScaleX = clamp( oldScaleX * factor, 0.4, 3.0 );
            double nextScaleY = clamp( oldScaleY * factor, 0.4, 3.0 );
            double actualFactor = nextScaleX / oldScaleX;

            inner.setScaleX( nextScaleX );
            inner.setScaleY( nextScaleY );

            inner.setLayoutX( inner.getLayoutX() - ( mx - w / 2 ) * oldScaleX * ( actualFactor - 1 ) );
            inner.setLayoutY( inner.getLayoutY() - ( my - h / 2 ) * oldScaleY * ( actualFactor - 1 ) );

            e.consume();
            } );
        }
    }

    private void moveTo( double dx, double dy ) {
        double nx = startX + dx;
        double ny = startY + dy;

        double innerW = inner.getWidth() > 0 ? inner.getWidth() : inner.prefWidth( -1 );
        double innerH = inner.getHeight() > 0 ? inner.getHeight() : inner.prefHeight( -1 );

        if ( constrainToParent && parent != null ) {
            Bounds b = parent.getLayoutBounds();
            nx = clamp( nx, -innerW + MIN_VISIBLE_HANDLE_X, Math.max( 0, b.getWidth() - MIN_VISIBLE_HANDLE_X ) );
            ny = clamp( ny, 0, Math.max( 0, b.getHeight() - MIN_VISIBLE_HANDLE_Y ) );
        }
        else {
            double sceneW = Utils.sceneWidth( inner );
            double sceneH = Utils.sceneHeight( inner );
            nx = clamp( nx, -innerW + MIN_VISIBLE_HANDLE_X, sceneW - MIN_VISIBLE_HANDLE_X );
            ny = clamp( ny, 0, sceneH - MIN_VISIBLE_HANDLE_Y );
        }

        inner.setLayoutX( nx );
        inner.setLayoutY( ny );
        if ( parent instanceof Parent p ) {
            p.requestLayout();
        }
    }

    private double clampWidth( double w ) {
        double contentMin = inner.getMinWidth() == Region.USE_PREF_SIZE ? 0 : inner.minWidth( -1 );
        double minW = Math.max( MIN_WIDTH, contentMin );
        double rawMax = inner.getMaxWidth();
        double maxW = ( rawMax > 0 && rawMax < Double.MAX_VALUE ) ? Math.max( minW, rawMax ) : Double.MAX_VALUE;
        return clamp( w, minW, maxW );
    }

    private double clampHeight( double h ) {
        double contentMin = inner.getMinHeight() == Region.USE_PREF_SIZE ? 0 : inner.minHeight( -1 );
        double minH = Math.max( MIN_HEIGHT, contentMin );
        double rawMax = inner.getMaxHeight();
        double maxH = ( rawMax > 0 && rawMax < Double.MAX_VALUE ) ? Math.max( minH, rawMax ) : Double.MAX_VALUE;
        return clamp( h, minH, maxH );
    }

    private DragMode detectResizeMode( double x, double y ) {
        double w = inner.getWidth();
        double h = inner.getHeight();

        boolean left = x <= RESIZE_MARGIN;
        boolean right = x >= w - RESIZE_MARGIN;
        boolean top = y <= RESIZE_MARGIN;
        boolean bottom = y >= h - RESIZE_MARGIN;

        if ( left && top ) return DragMode.RESIZE_NW;
        if ( right && top ) return DragMode.RESIZE_NE;
        if ( left && bottom ) return DragMode.RESIZE_SW;
        if ( right && bottom ) return DragMode.RESIZE_SE;
        if ( top ) return DragMode.RESIZE_N;
        if ( bottom ) return DragMode.RESIZE_S;
        if ( left ) return DragMode.RESIZE_W;
        if ( right ) return DragMode.RESIZE_E;

        return DragMode.NONE;
    }

    private static double clamp( double v, double min, double max ) {
        return Math.max( min, Math.min( max, v ) );
    }

    private enum DragMode {
        NONE( false, false, false, false ),
        MOVE( false, false, false, false ),
        RESIZE_N( true, false, false, false ),
        RESIZE_S( false, true, false, false ),
        RESIZE_E( false, false, true, false ),
        RESIZE_W( false, false, false, true ),
        RESIZE_NE( true, false, true, false ),
        RESIZE_NW( true, false, false, true ),
        RESIZE_SE( false, true, true, false ),
        RESIZE_SW( false, true, false, true );

        final boolean north, south, east, west;

        DragMode( boolean north, boolean south, boolean east, boolean west ) {
            this.north = north;
            this.south = south;
            this.east = east;
            this.west = west;
        }
    }
}
