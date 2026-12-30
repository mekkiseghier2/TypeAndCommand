package github.com.mekkiseghier.TypeAndCommand.util;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Labeled;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.stage.PopupWindow;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.stage.WindowEvent;
import javafx.util.Duration;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Stateless JavaFX geometry, collection, clipboard, and dialog-clamping utilities.
 */
public final class Utils {
    private static final double DIALOG_SCENE_MARGIN = 10.0;
    private static final String STYLESHEET_PATH = "/github/com/mekkiseghier/TypeAndCommand/style.css";
    private static final String KB_KEEP_FRONT_KEY = "kbKeepFront";
    private static final String DIRECT_COLOR_PICKER_KEY = "kbDirectColorPicker";
    private static final String DIALOG_GUARD_INSTALLED_KEY = "kbDialogGuardInstalled";
    private static final AtomicInteger openManagedDialogs = new AtomicInteger( 0 );
    private static Consumer<Boolean> dialogZOrderSuspender;
    private static Consumer<String> dialogFrontRaiser;

    private Utils() {
    }

    public static void registerDialogZOrderGuard( Consumer<Boolean> zOrderSuspender, Consumer<String> frontRaiser ) {
        dialogZOrderSuspender = zOrderSuspender;
        dialogFrontRaiser = frontRaiser;
    }

    public static void registerKeyboardKeepFront( javafx.scene.Parent root, Runnable action ) {
        if ( root != null && action != null ) {
            root.getProperties().put( KB_KEEP_FRONT_KEY, action );
        }
    }

    public static void keepKeyboardInFront( Node node ) {
        Node cur = node;
        while ( cur != null ) {
            Object action = cur.getProperties().get( KB_KEEP_FRONT_KEY );
            if ( action instanceof Runnable r ) {
                r.run();
                return;
            }
            cur = cur.getParent();
        }
    }

    public static <T extends Alert> T styleAlert( T alert, Window owner ) {
        return styleDialog( alert, owner );
    }

    public static <T extends Dialog<?>> T styleDialog( T dialog, Window owner ) {
        DialogPane pane = dialog.getDialogPane();
        URL cssUrl = Utils.class.getResource( STYLESHEET_PATH );
        if ( cssUrl != null ) {
            String css = cssUrl.toExternalForm();
            if ( !pane.getStylesheets().contains( css ) ) {
                pane.getStylesheets().add( css );
            }
        }
        if ( owner != null ) {
            if ( dialog.getOwner() == null ) {
                dialog.initOwner( owner );
            }
            if ( owner.getScene() != null ) {
                for ( String sheet : owner.getScene().getStylesheets() ) {
                    if ( !pane.getStylesheets().contains( sheet ) ) {
                        pane.getStylesheets().add( sheet );
                    }
                }
            }
        }
        String themeStyle = resolveThemeStyle( owner );
        if ( !themeStyle.isEmpty() ) {
            pane.setStyle( themeStyle );
        }
        dialog.setResizable( true );
        if ( pane.getPrefWidth() == Region.USE_COMPUTED_SIZE ) {
            pane.setPrefWidth( 380 );
        }
        installDialogZOrderGuard( dialog );
        return dialog;
    }

    private static void installDialogZOrderGuard( Dialog<?> dialog ) {
        DialogPane pane = dialog.getDialogPane();
        if ( pane == null || Boolean.TRUE.equals( pane.getProperties().get( DIALOG_GUARD_INSTALLED_KEY ) ) ) {
            return;
        }
        pane.getProperties().put( DIALOG_GUARD_INSTALLED_KEY, Boolean.TRUE );
        final AtomicBoolean counted = new AtomicBoolean( false );
        final String windowGuardKey = "kbDialogWindowGuardInstalled";

        Consumer<Window> attachToWindow = win -> {
        if ( win == null || Boolean.TRUE.equals( win.getProperties().get( windowGuardKey ) ) ) {
            return;
        }
        win.getProperties().put( windowGuardKey, Boolean.TRUE );

        win.addEventHandler( WindowEvent.WINDOW_SHOWING, e -> {
        if ( counted.compareAndSet( false, true ) ) {
            if ( openManagedDialogs.incrementAndGet() == 1 ) {
                Consumer<Boolean> suspender = dialogZOrderSuspender;
                if ( suspender != null ) {
                    suspender.accept( true );
                }
            }
        }
        if ( win instanceof Stage ds ) {
            ds.setAlwaysOnTop( true );
        }
        } );

        win.addEventHandler( WindowEvent.WINDOW_SHOWN, e -> {
        if ( win instanceof Stage ds ) {
            ds.setAlwaysOnTop( true );
            ds.toFront();
            ds.requestFocus();
        }
        Consumer<String> raiser = dialogFrontRaiser;
        String title = dialog.getTitle();
        if ( raiser != null && title != null && !title.isBlank() ) {
            raiser.accept( title );
        }
        Platform.runLater( () -> {
        if ( win.isShowing() && win instanceof Stage ds ) {
            ds.setAlwaysOnTop( true );
            ds.toFront();
            ds.requestFocus();
        }
        Consumer<String> r = dialogFrontRaiser;
        String t = dialog.getTitle();
        if ( r != null && t != null && !t.isBlank() ) {
            r.accept( t );
        }
        } );
        } );

        win.addEventHandler( WindowEvent.WINDOW_HIDDEN, e -> {
        if ( counted.compareAndSet( true, false ) ) {
            int remaining = openManagedDialogs.updateAndGet( v -> Math.max( 0, v - 1 ) );
            if ( remaining == 0 ) {
                Consumer<Boolean> suspender = dialogZOrderSuspender;
                if ( suspender != null ) {
                    suspender.accept( false );
                }
            }
        }
        } );
        };

        Consumer<Scene> attachToScene = sc -> {
        if ( sc == null ) {
            return;
        }
        attachToWindow.accept( sc.getWindow() );
        sc.windowProperty().addListener( ( o, ow, nw ) -> attachToWindow.accept( nw ) );
        };

        attachToScene.accept( pane.getScene() );
        pane.sceneProperty().addListener( ( o, os, ns ) -> attachToScene.accept( ns ) );
    }

    private static String resolveThemeStyle( Window owner ) {
        Window cur = owner;
        int guard = 0;
        while ( cur != null && guard++ < 16 ) {
            if ( cur.getScene() != null && cur.getScene().getRoot() != null ) {
                String style = cur.getScene().getRoot().getStyle();
                if ( style != null && !style.isBlank() ) {
                    return style;
                }
            }
            if ( cur instanceof PopupWindow pw ) {
                cur = pw.getOwnerWindow();
            }
            else if ( cur instanceof Stage st ) {
                cur = st.getOwner();
            }
            else {
                break;
            }
        }
        return "";
    }

    public static <T extends Labeled> T makeWrapOnlyVertically( T labeled ) {
        if ( labeled != null ) {
            labeled.setWrapText( true );
            labeled.setMinWidth( 0 );
            labeled.setPrefWidth( 0 );
            labeled.setMaxWidth( Double.MAX_VALUE );
            labeled.setMinHeight( Region.USE_PREF_SIZE );
        }
        return labeled;
    }

    public static ClipboardContent saveClipboard( Clipboard clipboard ) {
        ClipboardContent saved = new ClipboardContent();
        if ( clipboard == null ) {
            return saved;
        }
        for ( DataFormat format : clipboard.getContentTypes() ) {
            try {
                Object value = clipboard.getContent( format );
                if ( value != null ) {
                    saved.put( format, value );
                }
            }
            catch ( Exception ignored ) {
            }
        }
        return saved;
    }

    @SafeVarargs
    public static <T> List<T> mergeLists( List<T>... lists ) {
        List<T> result = new ArrayList<>();
        if ( lists != null ) {
            for ( List<T> list : lists ) {
                if ( list != null ) {
                    result.addAll( list );
                }
            }
        }
        return result;
    }

    public static void scaleOnPoint( Node node, double scaleFactor, double sceneX, double sceneY ) {
        var localPoint = node.sceneToLocal( sceneX, sceneY );
        double nextScaleX = Math.max( 0.4, Math.min( 3.0, node.getScaleX() * scaleFactor ) );
        double nextScaleY = Math.max( 0.4, Math.min( 3.0, node.getScaleY() * scaleFactor ) );
        node.setScaleX( nextScaleX );
        node.setScaleY( nextScaleY );
        var newScenePoint = node.localToScene( localPoint );
        double dx = sceneX - newScenePoint.getX();
        double dy = sceneY - newScenePoint.getY();
        node.setTranslateX( node.getTranslateX() + dx );
        node.setTranslateY( node.getTranslateY() + dy );
    }

    public static void delayAction( double delayInMillis, EventHandler<ActionEvent> eventHandler ) {
        PauseTransition pauseTransition = new PauseTransition( Duration.millis( delayInMillis ) );
        pauseTransition.setOnFinished( eventHandler );
        pauseTransition.playFromStart();
    }

    public static String toWebColor( Color color ) {
        if ( color == null ) {
            return "#000000FF";
        }
        return String.format(
                "#%02X%02X%02X%02X",
                Math.round( color.getRed() * 255 ),
                Math.round( color.getGreen() * 255 ),
                Math.round( color.getBlue() * 255 ),
                Math.round( color.getOpacity() * 255 )
        );
    }

    public static String toRgba( Color color, double opacity ) {
        if ( color == null ) {
            return "rgba(36, 40, 51, " + opacity + ")";
        }
        return String.format(
                java.util.Locale.ROOT,
                "rgba(%d, %d, %d, %.2f)",
                Math.round( color.getRed() * 255 ),
                Math.round( color.getGreen() * 255 ),
                Math.round( color.getBlue() * 255 ),
                Math.clamp( opacity, 0.0, 1.0 )
        );
    }

    private static final Color DARK_INK = Color.web( "#111318" );
    private static final Color LIGHT_INK = Color.web( "#f8fafc" );

    private static double linearize( double c ) {
        return c <= 0.03928 ? c / 12.92 : Math.pow( ( c + 0.055 ) / 1.055, 2.4 );
    }

    public static double relativeLuminance( Color color ) {
        if ( color == null ) {
            return 0.0;
        }
        return 0.2126 * linearize( color.getRed() )
               + 0.7152 * linearize( color.getGreen() )
               + 0.0722 * linearize( color.getBlue() );
    }

    public static double contrastRatio( Color a, Color b ) {
        double l1 = relativeLuminance( a );
        double l2 = relativeLuminance( b );
        double lighter = Math.max( l1, l2 );
        double darker = Math.min( l1, l2 );
        return ( lighter + 0.05 ) / ( darker + 0.05 );
    }

    public static Color contrastInk( Color bg ) {
        if ( bg == null ) {
            return LIGHT_INK;
        }
        return contrastRatio( bg, DARK_INK ) >= contrastRatio( bg, LIGHT_INK ) ? DARK_INK : LIGHT_INK;
    }

    public static void showAboveAnchor( Region dialog, Node anchor, double offsetY ) {
        if ( dialog == null ) {
            return;
        }
        dialog.setManaged( false );
        dialog.setVisible( true );
        dialog.toFront();

        fitDialogSize( dialog );

        double width = dialog.getWidth() > 0 ? dialog.getWidth() : dialog.prefWidth( -1 );
        double height = dialog.getHeight() > 0 ? dialog.getHeight() : dialog.prefHeight( width );

        double sceneW = sceneWidth( dialog );
        double sceneH = sceneHeight( dialog );

        double x;
        double y;
        if ( anchor != null ) {
            Bounds anchorBounds = anchor.localToScene( anchor.getBoundsInLocal() );
            if ( dialog.getParent() != null ) {
                anchorBounds = dialog.getParent().sceneToLocal( anchorBounds );
            }
            x = anchorBounds.getCenterX() - 0.5 * width;
            y = anchorBounds.getMinY() - height + offsetY;
            if ( y < DIALOG_SCENE_MARGIN ) {
                y = anchorBounds.getMaxY() - offsetY;
            }
        }
        else {
            x = ( sceneW - width ) * 0.5;
            y = ( sceneH - height ) * 0.5;
        }

        double maxX = Math.max( DIALOG_SCENE_MARGIN, sceneW - width - DIALOG_SCENE_MARGIN );
        double maxY = Math.max( DIALOG_SCENE_MARGIN, sceneH - height - DIALOG_SCENE_MARGIN );

        x = Math.max( DIALOG_SCENE_MARGIN, Math.min( x, maxX ) );
        y = Math.max( DIALOG_SCENE_MARGIN, Math.min( y, maxY ) );
        dialog.relocate( x, y );
        keepKeyboardInFront( dialog );
    }

    public static void showBeside( Region dialog, Node anchor, double gap ) {
        if ( dialog == null ) {
            return;
        }
        dialog.setManaged( false );
        dialog.setVisible( true );
        dialog.toFront();
        keepKeyboardInFront( dialog );

        fitDialogSize( dialog );

        double width = dialog.getWidth() > 0 ? dialog.getWidth() : dialog.prefWidth( -1 );
        double height = dialog.getHeight() > 0 ? dialog.getHeight() : dialog.prefHeight( width );

        double sceneW = sceneWidth( dialog );
        double sceneH = sceneHeight( dialog );

        double x;
        double y;
        if ( anchor != null && anchor.isVisible() ) {
            Bounds anchorBounds = anchor.localToScene( anchor.getBoundsInLocal() );
            if ( dialog.getParent() != null ) {
                anchorBounds = dialog.getParent().sceneToLocal( anchorBounds );
            }
            double rightX = anchorBounds.getMaxX() + gap;
            double leftX = anchorBounds.getMinX() - width - gap;
            if ( rightX + width + DIALOG_SCENE_MARGIN <= sceneW ) {
                x = rightX;
            }
            else if ( leftX >= DIALOG_SCENE_MARGIN ) {
                x = leftX;
            }
            else {
                x = rightX;
            }
            y = anchorBounds.getMinY();
        }
        else {
            x = ( sceneW - width ) * 0.5;
            y = ( sceneH - height ) * 0.5;
        }

        double maxX = Math.max( DIALOG_SCENE_MARGIN, sceneW - width - DIALOG_SCENE_MARGIN );
        double maxY = Math.max( DIALOG_SCENE_MARGIN, sceneH - height - DIALOG_SCENE_MARGIN );

        x = Math.max( DIALOG_SCENE_MARGIN, Math.min( x, maxX ) );
        y = Math.max( DIALOG_SCENE_MARGIN, Math.min( y, maxY ) );
        dialog.relocate( x, y );
    }

    public static void fitToContentLater( Region dialog ) {
        if ( dialog == null ) {
            return;
        }
        Platform.runLater( () -> fitToContent( dialog ) );
    }

    public static void fitToContent( Region dialog ) {
        if ( dialog == null || !dialog.isVisible() ) {
            return;
        }
        fitDialogSize( dialog );
        clampToScene( dialog );
    }

    public static void clampToScene( Region dialog ) {
        if ( dialog == null ) {
            return;
        }
        double sceneW = sceneWidth( dialog );
        double sceneH = sceneHeight( dialog );
        double w = dialog.getWidth() > 0 ? dialog.getWidth() : dialog.prefWidth( -1 );
        double h = dialog.getHeight() > 0 ? dialog.getHeight() : dialog.prefHeight( w );

        double maxX = Math.max( DIALOG_SCENE_MARGIN, sceneW - w - DIALOG_SCENE_MARGIN );
        double maxY = Math.max( DIALOG_SCENE_MARGIN, sceneH - h - DIALOG_SCENE_MARGIN );
        double x = Math.max( DIALOG_SCENE_MARGIN, Math.min( dialog.getLayoutX(), maxX ) );
        double y = Math.max( DIALOG_SCENE_MARGIN, Math.min( dialog.getLayoutY(), maxY ) );
        dialog.relocate( x, y );
    }

    public static void clampNodeToScene( Node node, double assumedWidth, double assumedHeight ) {
        if ( node == null ) {
            return;
        }
        double sceneW = sceneWidth( node );
        double sceneH = sceneHeight( node );
        double maxX = Math.max( DIALOG_SCENE_MARGIN, sceneW - assumedWidth - DIALOG_SCENE_MARGIN );
        double maxY = Math.max( DIALOG_SCENE_MARGIN, sceneH - assumedHeight - DIALOG_SCENE_MARGIN );
        double x = Math.max( DIALOG_SCENE_MARGIN, Math.min( node.getLayoutX(), maxX ) );
        double y = Math.max( DIALOG_SCENE_MARGIN, Math.min( node.getLayoutY(), maxY ) );
        node.relocate( x, y );
    }

    private static void fitDialogSize( Region dialog ) {
        double explicitPrefW = dialog.getPrefWidth();
        double currentW = dialog.isVisible() && dialog.getWidth() > 0 ? dialog.getWidth() : explicitPrefW;

        dialog.setPrefHeight( Region.USE_COMPUTED_SIZE );
        dialog.applyCss();
        dialog.layout();

        double sceneW = sceneWidth( dialog );
        double sceneH = sceneHeight( dialog );

        double maxW = dialog.getMaxWidth() > 0 && dialog.getMaxWidth() < Double.MAX_VALUE
                      ? Math.min( dialog.getMaxWidth(), sceneW - 2 * DIALOG_SCENE_MARGIN )
                      : Math.max( 120, sceneW - 2 * DIALOG_SCENE_MARGIN );
        double maxH = dialog.getMaxHeight() > 0 && dialog.getMaxHeight() < Double.MAX_VALUE
                      ? Math.min( dialog.getMaxHeight(), sceneH - 2 * DIALOG_SCENE_MARGIN )
                      : Math.max( 100, sceneH - 2 * DIALOG_SCENE_MARGIN );

        double minW = dialog.getMinWidth() >= 0 ? dialog.getMinWidth() : dialog.minWidth( -1 );
        double targetW = currentW > 0 ? currentW : dialog.prefWidth( -1 );
        double width = Math.min( Math.max( minW, targetW ), maxW );

        dialog.setPrefWidth( width );
        dialog.applyCss();
        dialog.layout();

        double minH = dialog.getMinHeight() >= 0 ? dialog.getMinHeight() : dialog.minHeight( width );
        double prefH = dialog.prefHeight( width );
        double height = Math.min( Math.max( minH, prefH ), maxH );

        dialog.setPrefHeight( height );
        dialog.resize( width, height );
        dialog.layout();
    }

    public static double sceneWidth( Node node ) {
        if ( node != null && node.getScene() != null && node.getScene().getWidth() > 0 ) {
            return node.getScene().getWidth();
        }
        return Screen.getPrimary().getBounds().getWidth();
    }

    public static double sceneHeight( Node node ) {
        if ( node != null && node.getScene() != null && node.getScene().getHeight() > 0 ) {
            return node.getScene().getHeight();
        }
        return Screen.getPrimary().getBounds().getHeight();
    }

    /**
     * Opens a JavaFX ColorPicker palette popup (with its built-in advanced "Custom Color..." dialog)
     * anchored on the scene root rather than inside a MenuItem/ContextMenu, avoiding the known
     * JavaFX crash when launching CustomColorDialog from a menu popup.
     * Colors selected from either the palette or the advanced dialog are applied directly via {@code onPicked}.
     */
    public static void showColorPickerPopup(
            Node anchorNode,
            double sceneX,
            double sceneY,
            Color initialColor,
            Consumer<Color> onPicked
    ) {
        if ( anchorNode == null || onPicked == null ) {
            return;
        }
        Platform.runLater( () -> {
        Scene scene = anchorNode.getScene();
        if ( scene == null || scene.getRoot() == null ) {
            return;
        }
        Parent root = scene.getRoot();
        ObservableList<Node> children;
        if ( root instanceof Group g ) {
            children = g.getChildren();
        }
        else if ( root instanceof Pane p ) {
            children = p.getChildren();
        }
        else {
            return;
        }

        ColorPicker cp = root.getProperties().get( DIRECT_COLOR_PICKER_KEY ) instanceof ColorPicker existing
                         ? existing
                         : null;
        if ( cp == null ) {
            cp = new ColorPicker();
            cp.setManaged( false );
            cp.setMouseTransparent( true );
            cp.setPickOnBounds( false );
            cp.setFocusTraversable( false );
            cp.setOpacity( 0.0 );
            cp.setMinSize( 1, 1 );
            cp.setPrefSize( 1, 1 );
            cp.setMaxSize( 1, 1 );
            root.getProperties().put( DIRECT_COLOR_PICKER_KEY, cp );
        }
        if ( !children.contains( cp ) ) {
            children.add( cp );
        }
        if ( cp.isShowing() ) {
            cp.hide();
        }

        double ax;
        double ay;
        if ( Double.isFinite( sceneX ) && Double.isFinite( sceneY ) ) {
            Point2D local = root.sceneToLocal( sceneX, sceneY );
            ax = local != null ? local.getX() : sceneX;
            ay = local != null ? local.getY() : sceneY;
        }
        else {
            Bounds sb = anchorNode.localToScene( anchorNode.getBoundsInLocal() );
            Bounds lb = sb != null ? root.sceneToLocal( sb ) : null;
            if ( lb != null ) {
                ax = lb.getCenterX();
                ay = lb.getCenterY();
            }
            else {
                ax = sceneWidth( root ) * 0.5;
                ay = sceneHeight( root ) * 0.5;
            }
        }
        double maxX = Math.max( DIALOG_SCENE_MARGIN, sceneWidth( root ) - 20 );
        double maxY = Math.max( DIALOG_SCENE_MARGIN, sceneHeight( root ) - 20 );
        ax = Math.max( DIALOG_SCENE_MARGIN, Math.min( ax, maxX ) );
        ay = Math.max( DIALOG_SCENE_MARGIN, Math.min( ay, maxY ) );
        cp.resizeRelocate( ax, ay, 1, 1 );

        Color safeInitial = initialColor != null ? initialColor : Color.WHITE;
        cp.setOnAction( null );
        cp.setValue( safeInitial );
        cp.applyCss();
        cp.layout();

        final ColorPicker activePicker = cp;
        activePicker.setOnAction( e -> {
        Color chosen = activePicker.getValue();
        if ( chosen != null ) {
            onPicked.accept( chosen );
        }
        } );

        // Defer one more pulse so any closing ContextMenu finishes dismissing before opening the popup
        Platform.runLater( () -> {
        if ( activePicker.getScene() != null && activePicker.getScene().getWindow() != null ) {
            activePicker.show();
        }
        } );
        } );
    }
}
