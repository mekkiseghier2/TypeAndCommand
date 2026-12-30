package github.com.mekkiseghier.TypeAndCommand.input;

import github.com.mekkiseghier.TypeAndCommand.util.AudioFX;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import javafx.animation.AnimationTimer;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.css.PseudoClass;
import javafx.event.EventHandler;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.Tooltip;
import javafx.scene.effect.Effect;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import org.kordamp.ikonli.javafx.FontIcon;

import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Custom keyboard key and interactive tool button backed by key.css custom properties.
 */
public class Key extends Pane {
    private static final long MIN_DELAY_MS = 50;
    private static final long ACCELERATION_MS = 150;
    private static final Color DEFAULT_ICON_COLOR = Color.web( "#cbd5e1" );
    private static final String DEFAULT_TERTIARY_FAMILY = "Segoe UI";
    private static final String DEFAULT_BG_HEX = "#4e5668";
    private static final String DEFAULT_TOOL_BG_HEX = "#3f4656";
    private static final String DEFAULT_ACCENT_HEX = "#60a5fa";

    private static final PseudoClass PRESSED_PSEUDO_CLASS = PseudoClass.getPseudoClass( "pressed" );
    private static final PseudoClass ON_PSEUDO_CLASS = PseudoClass.getPseudoClass( "on" );
    private static final PseudoClass LIGHT_PSEUDO_CLASS = PseudoClass.getPseudoClass( "light" );
    private static final String KEY_CSS = loadStylesheet( "/github/com/mekkiseghier/TypeAndCommand/key.css" );
    private static final Map<String, Font> FONT_CACHE = new HashMap<>();
    private static final Map<String, double[]> FIT_CACHE = new HashMap<>();

    public Color s_tcp = Color.web( "#0f172a" );
    public Color tcp = Color.web( "#f1f5f9" );
    public Color tcs = Color.web( "#d9b86c" );
    public Color tct = Color.web( "#d48a8a" );
    private Color onColor = Color.web( DEFAULT_ACCENT_HEX );
    public boolean switch_Key = false;
    public final BooleanProperty onProperty = new SimpleBooleanProperty( false );
    public final List<Key> to_be_turned_off_keys = new ArrayList<>();
    public String primaryText;
    public EventHandler<MouseEvent> clickListener;
    public String secondaryText = "";
    public String tertiaryText = "";

    public double radius = 6;
    public final Label primaryLabel = new Label();
    public final Label secondaryLabel = new Label();
    public final Label tertiaryLabel = new Label();
    public ScanCodeEntry primaryScanCodeEntry;
    public ScanCodeEntry secondaryScanCodeEntry;
    public String primarySecondaryFamily = "Segoe UI";

    private final Map<String, String> cssVars = new LinkedHashMap<>();
    private AudioFX audioFX;
    private Tooltip installedTooltip;
    private AnimationTimer holdTimer;
    private boolean isHolding = false;
    private long nextFireTimeNs;
    private long repeatDelayMs = 500;
    private boolean primaryCentered = false;
    private final Rectangle clipRect = new Rectangle();
    private final Text fitProbe = new Text();
    private double basePrimarySize = 20;
    private double baseSecondarySize = 14;
    private double baseTertiarySize = 14;
    private double baseSecondaryX = 25;
    private double baseTertiaryX = 25;
    private boolean secondaryTopRight = false;
    private boolean secondaryBottomRight = false;
    private double secondaryPadX = 3.0;
    private double secondaryPadY = 1.5;
    private boolean tertiaryBottomRight = false;
    private double tertiaryPadX = 3.0;
    private double tertiaryPadY = 1.5;
    private boolean graphicSwapped = false;
    private boolean swapSecondaryGraphicOnSwitch = false;
    private Node basePrimaryGraphic = null;
    private Node baseSecondaryGraphic = null;
    private boolean fittingLabels = false;

    public Key( String primaryText, String secondaryText ) {
        this.primaryText = primaryText != null ? primaryText : "";
        this.secondaryText = secondaryText != null ? secondaryText : "";
        init();
        addHandlers();
    }

    public Key( String primaryText, String secondaryText, ScanCodeEntry primaryScanCodeEntry ) {
        this( primaryText, secondaryText );
        this.primaryScanCodeEntry = primaryScanCodeEntry;
    }

    public Key( String primaryText, ScanCodeEntry primaryScanCodeEntry ) {
        this( primaryText, "" );
        this.primaryScanCodeEntry = primaryScanCodeEntry;
        this.secondaryScanCodeEntry = primaryScanCodeEntry;
    }

    public Key( String primaryText, ScanCodeEntry primaryScanCodeEntry, ScanCodeEntry secondaryScanCodeEntry ) {
        this( primaryText, "", primaryScanCodeEntry );
        this.secondaryScanCodeEntry = secondaryScanCodeEntry;
    }

    public Key( String primaryText, boolean switchKey, Color bgc, boolean darker, double fontSize ) {
        this( primaryText, "" );
        primaryLabel.setAlignment( Pos.CENTER );
        setBackgroundColor( bgc, darker, 50 ).tcp( tcp ).fsp( fontSize ).a().s( 25, 25 ).centerPrimary().fwn();
        setSwitch_Key( switchKey );
        if ( switchKey ) {
            bgcs( Color.web( DEFAULT_ACCENT_HEX ) );
        }
    }

    public Key( String primaryText, boolean switchKey, Color color, String toolTip ) {
        this( primaryText, "" );
        primaryLabel.setAlignment( Pos.CENTER );
        setBackgroundColor( Color.web( DEFAULT_TOOL_BG_HEX ), true, 50 ).tcp( color ).fsp( 14 ).a().s( 25, 25 ).centerPrimary();
        setSwitch_Key( switchKey );
        if ( switchKey ) {
            bgcs( color );
        }
        tt( toolTip );
    }

    public Key( FontIcon fontIcon, boolean switchKey, String toolTip ) {
        this( "", "" );
        primaryLabel.setAlignment( Pos.CENTER );
        setBackgroundColor( Color.web( DEFAULT_TOOL_BG_HEX ), true, 50 ).fsp( 14 ).a().s( 25, 25 ).centerPrimary();
        setSwitch_Key( switchKey );
        fontIcon.setIconColor( DEFAULT_ICON_COLOR );
        if ( switchKey ) {
            bgcs( Color.web( DEFAULT_ACCENT_HEX ) );
            onProperty.addListener( ( obs, oldVal, newVal ) ->
                    tintGraphic( primaryLabel.getGraphic(), newVal ? contrastInkForOnFace( onColor ) : this.tcp )
            );
        }
        tt( toolTip );
        primaryLabel.setGraphic( fontIcon );
        basePrimaryGraphic = fontIcon;
    }

    public static void tintGraphic( Node node, Color color ) {
        if ( node == null || color == null ) {
            return;
        }
        if ( node instanceof FontIcon fi ) {
            fi.setIconColor( color );
        }
        else if ( node instanceof Shape sh ) {
            sh.setFill( color );
        }
    }

    public Key setPrimaryGraphic( Node graphic ) {
        this.basePrimaryGraphic = graphic;
        primaryLabel.setGraphic( graphic );
        tintGraphic( graphic, isOn() ? Utils.contrastInk( onColor ) : tcp );
        return this;
    }

    public Key setSecondaryGraphic( Node graphic ) {
        return setSecondaryGraphic( graphic, false );
    }

    public Key setSecondaryGraphic( Node graphic, boolean swapOnSwitch ) {
        this.baseSecondaryGraphic = graphic;
        this.swapSecondaryGraphicOnSwitch = swapOnSwitch;
        secondaryLabel.setGraphic( graphic );
        tintGraphic( graphic, tcs );
        positionSecondaryLabel();
        return this;
    }

    public Key anchorSecondaryTopRight( double padX, double padY ) {
        this.secondaryTopRight = true;
        this.secondaryBottomRight = false;
        this.secondaryPadX = padX;
        this.secondaryPadY = padY;
        positionSecondaryLabel();
        return this;
    }

    public Key anchorSecondaryBottomRight( double padX, double padY ) {
        this.secondaryTopRight = false;
        this.secondaryBottomRight = true;
        this.secondaryPadX = padX;
        this.secondaryPadY = padY;
        positionSecondaryLabel();
        return this;
    }

    public Key anchorTertiaryBottomRight( double padX, double padY ) {
        this.tertiaryBottomRight = true;
        this.tertiaryPadX = padX;
        this.tertiaryPadY = padY;
        positionTertiaryLabel();
        return this;
    }

    private void positionSecondaryLabel() {
        if ( !secondaryTopRight && !secondaryBottomRight ) {
            return;
        }
        double keyW = getWidth() > 0 ? getWidth() : getPrefWidth();
        double keyH = getHeight() > 0 ? getHeight() : getPrefHeight();
        if ( keyW <= 0 || keyH <= 0 ) {
            return;
        }
        double availW = Math.max( 1, keyW - secondaryPadX * 2 );
        double labelH = Math.max( 10, keyH - secondaryPadY * 2 );
        setLabelBoundsIfChanged( secondaryLabel, secondaryPadX, secondaryPadY, availW, labelH );
        secondaryLabel.setAlignment( secondaryBottomRight ? Pos.BOTTOM_RIGHT : Pos.TOP_RIGHT );
        secondaryLabel.setTextAlignment( TextAlignment.RIGHT );
        String disp = secondaryLabel.getText();
        double ty = 0.0;
        if ( secondaryTopRight && disp != null && !disp.isEmpty() ) {
            if ( "_".equals( disp ) ) {
                String ter = tertiaryLabel.getText();
                if ( ter == null || ter.isEmpty() ) {
                    secondaryLabel.setAlignment( Pos.BOTTOM_RIGHT );
                    ty = -3.0;
                }
                else {
                    ty = 4.0;
                }
            }
            else if ( hasStackedArabicMarks( disp ) ) {
                ty = 1.5;
            }
            else if ( hasLowerArabicMark( disp ) ) {
                ty = -1.5;
            }
            else if ( hasUpperArabicMark( disp ) ) {
                ty = 0.5;
            }
            else if ( "\u00B0".equals( disp ) ) {
                ty = 0.5;
            }
        }
        if ( Math.abs( secondaryLabel.getTranslateY() - ty ) > 0.01 ) {
            secondaryLabel.setTranslateY( ty );
        }
    }

    private void positionTertiaryLabel() {
        if ( !tertiaryBottomRight ) {
            return;
        }
        double keyW = getWidth() > 0 ? getWidth() : getPrefWidth();
        double keyH = getHeight() > 0 ? getHeight() : getPrefHeight();
        if ( keyW <= 0 || keyH <= 0 ) {
            return;
        }
        double availW = Math.max( 1, keyW - tertiaryPadX * 2 );
        double labelH = Math.max( 10, keyH - tertiaryPadY * 2 );
        setLabelBoundsIfChanged( tertiaryLabel, tertiaryPadX, tertiaryPadY, availW, labelH );
        tertiaryLabel.setAlignment( Pos.BOTTOM_RIGHT );
        tertiaryLabel.setTextAlignment( TextAlignment.RIGHT );
        String disp = tertiaryLabel.getText();
        double ty = 0.0;
        if ( disp != null && !disp.isEmpty() ) {
            if ( hasLowerArabicMark( disp ) ) {
                ty = -2.5;
            }
            else if ( hasStackedArabicMarks( disp ) ) {
                ty = 0.5;
            }
            else if ( "\u00B0".equals( disp ) ) {
                ty = -1.0;
            }
        }
        if ( Math.abs( tertiaryLabel.getTranslateY() - ty ) > 0.01 ) {
            tertiaryLabel.setTranslateY( ty );
        }
    }

    private static void setLabelBoundsIfChanged( Label label, double x, double y, double w, double h ) {
        if ( Math.abs( label.getMinWidth() - w ) > 0.01 ) {
            label.setMinWidth( w );
        }
        if ( Math.abs( label.getPrefWidth() - w ) > 0.01 ) {
            label.setPrefWidth( w );
        }
        if ( Math.abs( label.getMaxWidth() - w ) > 0.01 ) {
            label.setMaxWidth( w );
        }
        if ( Math.abs( label.getMinHeight() - h ) > 0.01 ) {
            label.setMinHeight( h );
        }
        if ( Math.abs( label.getPrefHeight() - h ) > 0.01 ) {
            label.setPrefHeight( h );
        }
        if ( Math.abs( label.getMaxHeight() - h ) > 0.01 ) {
            label.setMaxHeight( h );
        }
        if ( Math.abs( label.getLayoutX() - x ) > 0.01 ) {
            label.setLayoutX( x );
        }
        if ( Math.abs( label.getLayoutY() - y ) > 0.01 ) {
            label.setLayoutY( y );
        }
    }

    public Key setAudioFX( AudioFX audioFX ) {
        this.audioFX = audioFX;
        return this;
    }

    @Override
    public String getUserAgentStylesheet() {
        return KEY_CSS;
    }

    private static String loadStylesheet( String resource ) {
        URL url = Key.class.getResource( resource );
        return url != null ? url.toExternalForm() : null;
    }

    private static long millisToNanos( long ms ) {
        return ms * 1_000_000L;
    }

    private void setCssVar( String name, String value ) {
        if ( Objects.equals( cssVars.get( name ), value ) ) {
            return;
        }
        cssVars.put( name, value );
        StringBuilder sb = new StringBuilder();
        cssVars.forEach( ( k, v ) -> sb.append( k ).append( ": " ).append( v ).append( "; " ) );
        setStyle( sb.toString() );
    }

    public Key s_tcp( Color s_tcp ) {
        this.s_tcp = s_tcp;
        setCssVar( "-key-s-tcp", Utils.toWebColor( s_tcp ) );
        return this;
    }

    public Key setBackgroundColor( Color color, boolean darker, double radius ) {
        this.radius = radius;
        pseudoClassStateChanged( LIGHT_PSEUDO_CLASS, !darker );
        if ( radius >= 50 ) {
            if ( !getStyleClass().contains( "key-round" ) ) {
                getStyleClass().add( "key-round" );
            }
        }
        else {
            getStyleClass().remove( "key-round" );
            if ( radius != 6 ) {
                setCssVar( "-fx-background-radius", radius + "" );
            }
        }
        setCssVar( "-key-color", Utils.toWebColor( color ) );
        updateClip();
        return this;
    }

    public Key applyAutoContrast( Color bg ) {
        Color rawBg = bg != null ? bg : Color.web( DEFAULT_TOOL_BG_HEX );
        boolean lightBg = Utils.contrastInk( rawBg ).getRed() < 0.5;
        Color renderedFace = rawBg.deriveColor( 0, 1.0, lightBg ? 0.99 : 0.72, 1.0 );
        Color rawInk = Utils.contrastInk( renderedFace );
        boolean lightFace = rawInk.getRed() < 0.5;
        Color ink = lightFace ? Color.web( "#1e293b" ) : rawInk;
        Color[] secCandidates = lightFace
                                ? new Color[]{ Color.web( "#334155" ), Color.web( "#1e293b" ), Color.web( "#0c4a6e" ), Color.web( "#115e59" ), Color.web( "#3730a3" ) }
                                : new Color[]{ Color.web( "#fef08a" ), Color.web( "#bae6fd" ), Color.web( "#bbf7d0" ), Color.web( "#fbcfe8" ), Color.web( "#fde68a" ) };
        Color[] terCandidates = lightFace
                                ? new Color[]{ Color.web( "#0369a1" ), Color.web( "#5b21b6" ), Color.web( "#0f766e" ), Color.web( "#92400e" ), Color.web( "#9d174d" ) }
                                : new Color[]{ Color.web( "#fecdd3" ), Color.web( "#a5f3fc" ), Color.web( "#fed7aa" ), Color.web( "#ddd6fe" ), Color.web( "#fca5a5" ) };
        Color sec = pickAccentInk( renderedFace, ink, secCandidates, null );
        Color ter = pickAccentInk( renderedFace, ink, terCandidates, sec );
        tcp( ink );
        tcs( sec );
        tct( ter );
        tintGraphic( primaryLabel.getGraphic(), isOn() ? contrastInkForOnFace( onColor ) : ink );
        tintGraphic( secondaryLabel.getGraphic(), sec );
        tintGraphic( tertiaryLabel.getGraphic(), ter );
        return this;
    }

    private static Color contrastInkForOnFace( Color rawOn ) {
        if ( rawOn == null ) {
            return Color.web( "#0f172a" );
        }
        Color midFace = rawOn.deriveColor( 0, 1.0, 0.90, 1.0 );
        return Utils.contrastInk( midFace );
    }

    public Key applyGroupColors( Color bg, Color primary, Color secondary, Color tertiary ) {
        Color safeBg = bg != null ? bg : Color.web( DEFAULT_TOOL_BG_HEX );
        boolean darker = Utils.contrastInk( safeBg ).getRed() >= 0.5;
        setBackgroundColor( safeBg, darker, radius );
        Color p = primary != null ? primary : Utils.contrastInk( safeBg );
        Color s = secondary != null ? secondary : p;
        Color t = tertiary != null ? tertiary : s;
        tcp( p ).tcs( s ).tct( t );
        tintGraphic( primaryLabel.getGraphic(), isOn() ? contrastInkForOnFace( onColor ) : p );
        tintGraphic( secondaryLabel.getGraphic(), s );
        tintGraphic( tertiaryLabel.getGraphic(), t );
        return this;
    }

    private static Color pickAccentInk( Color face, Color primary, Color[] candidates, Color avoid ) {
        double fh = face.getHue();
        double fs = face.getSaturation();
        double ah = avoid != null ? avoid.getHue() : -1;
        Color best = null;
        double bestScore = -1;
        for ( Color c : candidates ) {
            double cr = Utils.contrastRatio( face, c );
            if ( cr < 4.5 ) {
                continue;
            }
            double distFace = fs >= 0.22 ? hueDistance( fh, c.getHue() ) : 180.0;
            double distAvoid = avoid != null ? hueDistance( ah, c.getHue() ) : 180.0;
            if ( fs >= 0.22 && distFace < 40.0 ) {
                continue;
            }
            if ( avoid != null && distAvoid < 35.0 ) {
                continue;
            }
            double score = cr + Math.min( distFace, 120.0 ) * 0.02 + Math.min( distAvoid, 120.0 ) * 0.01;
            if ( score > bestScore ) {
                bestScore = score;
                best = c;
            }
        }
        if ( best != null ) {
            return best;
        }
        for ( Color c : candidates ) {
            double cr = Utils.contrastRatio( face, c );
            if ( cr < 4.5 ) {
                continue;
            }
            double distFace = fs >= 0.22 ? hueDistance( fh, c.getHue() ) : 180.0;
            if ( fs >= 0.22 && distFace < 30.0 ) {
                continue;
            }
            if ( cr > bestScore ) {
                bestScore = cr;
                best = c;
            }
        }
        return best != null ? best : primary;
    }

    private static double hueDistance( double h1, double h2 ) {
        double d = Math.abs( h1 - h2 ) % 360.0;
        return Math.min( d, 360.0 - d );
    }

    public Color getOnColor() {
        return onColor;
    }

    public Key bgcs( Color color ) {
        if ( color != null ) {
            this.onColor = color;
            Color onInk = contrastInkForOnFace( color );
            s_tcp( onInk );
            setCssVar( "-key-on-color", Utils.toWebColor( color ) );
            if ( isOn() ) {
                tintGraphic( primaryLabel.getGraphic(), onInk );
            }
        }
        return this;
    }

    public void switchText( boolean switchOn ) {
        if ( baseSecondaryGraphic != null && swapSecondaryGraphicOnSwitch ) {
            if ( switchOn != graphicSwapped ) {
                graphicSwapped = switchOn;
                if ( switchOn ) {
                    primaryLabel.setText( "" );
                    primaryLabel.setGraphic( baseSecondaryGraphic );
                    tintGraphic( baseSecondaryGraphic, isOn() ? Utils.contrastInk( onColor ) : tcp );
                    secondaryLabel.setGraphic( null );
                    secondaryLabel.setText( primaryText );
                }
                else {
                    primaryLabel.setGraphic( basePrimaryGraphic );
                    primaryLabel.setText( primaryText );
                    if ( basePrimaryGraphic != null ) {
                        tintGraphic( basePrimaryGraphic, isOn() ? Utils.contrastInk( onColor ) : tcp );
                    }
                    secondaryLabel.setText( "" );
                    secondaryLabel.setGraphic( baseSecondaryGraphic );
                    tintGraphic( baseSecondaryGraphic, tcs );
                }
                positionSecondaryLabel();
                fitAllLabelsToKey();
            }
            return;
        }
        if ( secondaryText != null && !secondaryText.isEmpty() ) {
            String primDisp = formatForKeycap( switchOn ? secondaryText : primaryText );
            String secDisp = formatForKeycap( switchOn ? primaryText : secondaryText );
            double primTy = hasStackedArabicMarks( primDisp ) ? 2.0 : 0.0;
            boolean changed = false;
            if ( !Objects.equals( primaryLabel.getText(), primDisp ) ) {
                primaryLabel.setText( primDisp );
                changed = true;
            }
            if ( Math.abs( primaryLabel.getTranslateY() - primTy ) > 0.01 ) {
                primaryLabel.setTranslateY( primTy );
            }
            if ( !Objects.equals( secondaryLabel.getText(), secDisp ) ) {
                secondaryLabel.setText( secDisp );
                changed = true;
            }
            if ( changed ) {
                positionSecondaryLabel();
                fitAllLabelsToKey();
            }
            return;
        }
        if ( primaryText != null && !primaryText.isEmpty() ) {
            String lower = primaryText.toLowerCase();
            String upper = primaryText.toUpperCase();
            if ( !lower.equals( upper ) ) {
                String primDisp = formatForKeycap( switchOn ? upper : lower );
                if ( !Objects.equals( primaryLabel.getText(), primDisp ) ) {
                    primaryLabel.setText( primDisp );
                    if ( Math.abs( primaryLabel.getTranslateY() ) > 0.01 ) {
                        primaryLabel.setTranslateY( 0.0 );
                    }
                    fitAllLabelsToKey();
                }
            }
        }
    }

    public void setPrimaryText( String primaryText ) {
        String next = primaryText != null ? primaryText : "";
        String disp = formatForKeycap( next );
        if ( Objects.equals( this.primaryText, next ) && Objects.equals( this.primaryLabel.getText(), disp ) ) {
            return;
        }
        this.primaryText = next;
        this.primaryLabel.setText( disp );
        double ty = hasStackedArabicMarks( disp ) ? 2.0 : 0.0;
        if ( Math.abs( this.primaryLabel.getTranslateY() - ty ) > 0.01 ) {
            this.primaryLabel.setTranslateY( ty );
        }
        fitLabelToKey( primaryLabel, basePrimarySize, 2.0, 2.0, 8.0 );
    }

    public void setSecondaryText( String secondaryText ) {
        String next = secondaryText != null ? secondaryText : "";
        String disp = formatForKeycap( next );
        if ( Objects.equals( this.secondaryText, next ) && Objects.equals( this.secondaryLabel.getText(), disp ) ) {
            return;
        }
        this.secondaryText = next;
        this.secondaryLabel.setText( disp );
        positionSecondaryLabel();
        fitLabelToKey( secondaryLabel, baseSecondarySize, 2.0, 1.0, 5.5 );
    }

    public void setTertiaryText( String tertiaryText ) {
        String next = tertiaryText != null ? tertiaryText : "";
        String disp = formatForKeycap( next );
        if ( Objects.equals( this.tertiaryText, next ) && Objects.equals( this.tertiaryLabel.getText(), disp ) ) {
            return;
        }
        this.tertiaryText = next;
        this.tertiaryLabel.setText( disp );
        positionTertiaryLabel();
        fitLabelToKey( tertiaryLabel, baseTertiarySize, 2.0, 1.0, 6.0 );
    }

    public Key add_keys_to_be_turned_off( Key... disablers ) {
        return add_keys_to_be_turned_off( List.of( disablers ) );
    }

    public Key add_keys_to_be_turned_off( List<Key> disablers ) {
        to_be_turned_off_keys.addAll( disablers );
        return this;
    }

    public Key setSwitch_Key( boolean switch_Key ) {
        this.switch_Key = switch_Key;
        return this;
    }

    public void startHoldTimer( MouseEvent event ) {
        if ( switch_Key || isHolding || isDisabled() || !isVisible() || getScene() == null ) {
            return;
        }
        isHolding = true;
        repeatDelayMs = 500;
        nextFireTimeNs = System.nanoTime() + millisToNanos( repeatDelayMs );
        holdTimer = new AnimationTimer() {
            @Override
            public void handle( long nowNs ) {
                if ( !isHolding || isDisabled() || !isVisible() || getScene() == null ) {
                    stopHoldTimer();
                    return;
                }
                if ( nowNs >= nextFireTimeNs ) {
                    if ( clickListener != null ) {
                        clickListener.handle( event );
                    }
                    if ( audioFX != null ) {
                        audioFX.play( AudioFX.Effect.CLICK );
                    }
                    repeatDelayMs = Math.max( repeatDelayMs - ACCELERATION_MS, MIN_DELAY_MS );
                    nextFireTimeNs = nowNs + millisToNanos( repeatDelayMs );
                }
            }
        };
        holdTimer.start();
    }

    public void stopHoldTimer() {
        isHolding = false;
        if ( holdTimer != null ) {
            holdTimer.stop();
            holdTimer = null;
        }
    }

    public Key setOnClick( EventHandler<MouseEvent> listener ) {
        this.clickListener = listener;
        return this;
    }

    public Key addHandlers() {
        onProperty.addListener( ( obs, oldVal, newVal ) ->
                pseudoClassStateChanged( ON_PSEUDO_CLASS, newVal )
        );

        disabledProperty().addListener( ( obs, oldVal, disabled ) -> {
        if ( disabled ) {
            stopHoldTimer();
            pseudoClassStateChanged( PRESSED_PSEUDO_CLASS, false );
        }
        } );
        visibleProperty().addListener( ( obs, oldVal, visible ) -> {
        if ( !visible ) {
            stopHoldTimer();
            pseudoClassStateChanged( PRESSED_PSEUDO_CLASS, false );
        }
        } );
        sceneProperty().addListener( ( obs, oldScene, newScene ) -> {
        if ( newScene == null ) {
            stopHoldTimer();
            pseudoClassStateChanged( PRESSED_PSEUDO_CLASS, false );
        }
        } );

        setOnMouseEntered( e -> {
        if ( isDisabled() ) {
            return;
        }
        } );

        setOnMouseExited( event -> {
        pseudoClassStateChanged( PRESSED_PSEUDO_CLASS, false );
        if ( !switch_Key ) {
            stopHoldTimer();
        }
        event.consume();
        } );

        addEventFilter( MouseEvent.MOUSE_PRESSED, event -> {
        if ( isDisabled() ) {
            return;
        }
        for ( Key key : to_be_turned_off_keys ) {
            key.setOn( false );
        }
        if ( switch_Key ) {
            switchInternaly();
        }
        else {
            pseudoClassStateChanged( PRESSED_PSEUDO_CLASS, true );
            startHoldTimer( event );
        }
        if ( audioFX != null ) {
            audioFX.play( AudioFX.Effect.CLICK );
        }
        if ( clickListener != null ) {
            clickListener.handle( event );
        }
        event.consume();
        } );

        addEventFilter( MouseEvent.MOUSE_RELEASED, event -> {
        if ( !switch_Key ) {
            stopHoldTimer();
        }
        pseudoClassStateChanged( PRESSED_PSEUDO_CLASS, false );
        event.consume();
        } );

        return this;
    }



    public Key switchExternaly() {
        return setOn( !isOn() );
    }

    public Key switchInternaly() {
        return setOn( !isOn() );
    }

    public Key setOnInternaly( boolean on ) {
        return setOn( on );
    }

    public Key setOnExternaly( boolean on ) {
        return setOn( on );
    }

    public boolean isOn() {
        return onProperty.getValue();
    }

    public Key setOn( boolean on ) {
        onProperty.setValue( on );
        return this;
    }

    public Key init() {
        getStyleClass().add( "key" );
        setPrefSize( 40, 40 );
        setBackgroundColor( Color.web( DEFAULT_BG_HEX ), true, radius );

        primaryLabel.getStyleClass().addAll( "key-label", "key-primary" );
        primaryLabel.setText( primaryText );
        primaryLabel.setFont( Font.font( primarySecondaryFamily, FontWeight.NORMAL, basePrimarySize ) );
        primaryLabel.setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        primaryLabel.setTextOverrun( OverrunStyle.CLIP );
        primaryLabel.setMouseTransparent( true );
        primaryLabel.setAlignment( Pos.CENTER_LEFT );
        primaryLabel.setLayoutX( 5 );
        primaryLabel.setLayoutY( 5 );

        secondaryLabel.getStyleClass().addAll( "key-label", "key-secondary" );
        secondaryLabel.setText( secondaryText );
        secondaryLabel.setFont( Font.font( DEFAULT_TERTIARY_FAMILY, baseSecondarySize ) );
        secondaryLabel.setTextOverrun( OverrunStyle.CLIP );
        secondaryLabel.setMouseTransparent( true );
        secondaryLabel.setLayoutX( 25 );
        secondaryLabel.setLayoutY( 1 );

        tertiaryLabel.getStyleClass().addAll( "key-label", "key-tertiary" );
        tertiaryLabel.setText( tertiaryText );
        tertiaryLabel.setFont( Font.font( DEFAULT_TERTIARY_FAMILY, baseTertiarySize ) );
        tertiaryLabel.setTextOverrun( OverrunStyle.CLIP );
        tertiaryLabel.setMouseTransparent( true );
        tertiaryLabel.setLayoutX( 25 );
        tertiaryLabel.setLayoutY( 14 );

        setClip( clipRect );
        widthProperty().addListener( ( o, ov, nv ) -> {
        updateClip();
        positionSecondaryLabel();
        positionTertiaryLabel();
        fitAllLabelsToKey();
        } );
        heightProperty().addListener( ( o, ov, nv ) -> {
        updateClip();
        positionSecondaryLabel();
        positionTertiaryLabel();
        fitAllLabelsToKey();
        } );

        getChildren().addAll( primaryLabel, secondaryLabel, tertiaryLabel );
        updateClip();
        tcp( tcp ).tcs( tcs ).tct( tct );
        return this;
    }

    private void updateClip() {
        double w = getWidth() > 0 ? getWidth() : getPrefWidth();
        double h = getHeight() > 0 ? getHeight() : getPrefHeight();
        if ( w <= 0 || h <= 0 ) {
            return;
        }
        if ( Math.abs( clipRect.getWidth() - w ) > 0.01 ) {
            clipRect.setWidth( w );
        }
        if ( Math.abs( clipRect.getHeight() - h ) > 0.01 ) {
            clipRect.setHeight( h );
        }
        // Keep sharp scissor bounds so Prism uses a hardware clip rect instead of an offscreen Blend_SRC_IN mask per key.
        if ( clipRect.getArcWidth() != 0 ) {
            clipRect.setArcWidth( 0 );
        }
        if ( clipRect.getArcHeight() != 0 ) {
            clipRect.setArcHeight( 0 );
        }
    }

    private static boolean containsArabicOrRtl( String text ) {
        if ( text == null || text.isEmpty() ) {
            return false;
        }
        for ( int i = 0; i < text.length(); i++ ) {
            char c = text.charAt( i );
            if ( ( c >= 0x0600 && c <= 0x06FF )
                 || ( c >= 0x0750 && c <= 0x077F )
                 || ( c >= 0x08A0 && c <= 0x08FF )
                 || ( c >= 0xFB50 && c <= 0xFDFF )
                 || ( c >= 0xFE70 && c <= 0xFEFF ) ) {
                return true;
            }
        }
        return false;
    }

    private static boolean isArabicCombiningMark( char c ) {
        return ( c >= 0x0610 && c <= 0x061A )
               || ( c >= 0x064B && c <= 0x065F )
               || c == 0x0670
               || ( c >= 0x06D6 && c <= 0x06DC )
               || ( c >= 0x06DF && c <= 0x06E4 )
               || ( c >= 0x06E7 && c <= 0x06E8 )
               || ( c >= 0x06EA && c <= 0x06ED );
    }

    private static String formatForKeycap( String raw ) {
        if ( raw == null || raw.isEmpty() ) {
            return "";
        }
        return isArabicCombiningMark( raw.charAt( 0 ) ) ? "\u0640" + raw : raw;
    }

    private static int countArabicCombiningMarks( String text ) {
        if ( text == null || text.isEmpty() ) {
            return 0;
        }
        int count = 0;
        for ( int i = 0; i < text.length(); i++ ) {
            if ( isArabicCombiningMark( text.charAt( i ) ) ) {
                count++;
            }
        }
        return count;
    }

    private static boolean hasStackedArabicMarks( String text ) {
        return countArabicCombiningMarks( text ) >= 2;
    }

    private static boolean hasUpperArabicMark( String text ) {
        if ( text == null ) {
            return false;
        }
        for ( int i = 0; i < text.length(); i++ ) {
            char c = text.charAt( i );
            if ( c == '\u064B' || c == '\u064C' || c == '\u064E' || c == '\u064F'
                 || c == '\u0651' || c == '\u0652' || c == '\u0670' ) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasLowerArabicMark( String text ) {
        if ( text == null ) {
            return false;
        }
        for ( int i = 0; i < text.length(); i++ ) {
            char c = text.charAt( i );
            if ( c == '\u064D' || c == '\u0650' ) {
                return true;
            }
        }
        return false;
    }

    private void fitAllLabelsToKey() {
        if ( fittingLabels ) {
            return;
        }
        fittingLabels = true;
        try {
            fitLabelToKey( primaryLabel, basePrimarySize, 2.0, 2.0, 8.0 );
            fitLabelToKey( secondaryLabel, baseSecondarySize, 2.0, 1.0, 5.5 );
            fitLabelToKey( tertiaryLabel, baseTertiarySize, 2.0, 1.0, 6.0 );
        }
        finally {
            fittingLabels = false;
        }
    }

    private void fitLabelToKey( Label label, double baseSize, double padRight, double padBottom, double minSize ) {
        if ( label == null || baseSize <= 0 ) {
            return;
        }
        String text = label.getText();
        if ( text == null || text.isEmpty() ) {
            return;
        }
        double keyW = getWidth() > 0 ? getWidth() : getPrefWidth();
        double keyH = getHeight() > 0 ? getHeight() : getPrefHeight();
        if ( keyW <= 0 || keyH <= 0 ) {
            return;
        }

        boolean isAnchoredSecondary = label == secondaryLabel && ( secondaryTopRight || secondaryBottomRight );
        boolean isAnchoredTertiary = label == tertiaryLabel && tertiaryBottomRight;
        if ( isAnchoredSecondary || isAnchoredTertiary ) {
            double padX = isAnchoredSecondary ? secondaryPadX : tertiaryPadX;
            double availCornerW = Math.max( 1, keyW - padX * 2 );
            boolean stacked = hasStackedArabicMarks( text );
            boolean isTinyHint = baseSize <= 7.5;
            double effectiveMin = isTinyHint ? minSize : ( isAnchoredSecondary ? Math.max( minSize, 9.0 ) : Math.max( minSize, 8.5 ) );
            double scale = stacked ? 0.90 : 1.0;
            double targetCornerSize = Math.max( effectiveMin, baseSize * scale );
            Font cur = label.getFont();
            String st = cur.getStyle() != null ? cur.getStyle().toLowerCase() : "";
            FontWeight wt = parseFontWeight( st );
            FontPosture pt = st.contains( "italic" ) ? FontPosture.ITALIC : FontPosture.REGULAR;
            String fam = cur.getFamily();
            String cacheKey = "C|" + text + "|" + fam + "|" + wt + "|" + pt + "|"
                              + Math.round( targetCornerSize * 2 ) + "|" + Math.round( effectiveMin * 2 ) + "|"
                              + Math.round( availCornerW );
            double[] cached = FIT_CACHE.get( cacheKey );
            double sz;
            if ( cached != null ) {
                sz = cached[ 0 ];
            }
            else {
                fitProbe.setText( text );
                sz = targetCornerSize;
                while ( sz > effectiveMin ) {
                    fitProbe.setFont( cachedFont( fam, wt, pt, sz ) );
                    if ( fitProbe.getLayoutBounds().getWidth() <= availCornerW ) {
                        break;
                    }
                    sz = Math.max( effectiveMin, sz - 0.5 );
                }
                cacheFitResult( cacheKey, new double[]{ sz, 0 } );
            }
            if ( Math.abs( cur.getSize() - sz ) > 0.05 ) {
                label.setFont( cachedFont( fam, wt, pt, sz ) );
            }
            if ( isAnchoredSecondary ) {
                positionSecondaryLabel();
            }
            else {
                positionTertiaryLabel();
            }
            return;
        }

        boolean isCornerLabel = label == secondaryLabel || label == tertiaryLabel;
        double baseX = label == secondaryLabel ? baseSecondaryX : ( label == tertiaryLabel ? baseTertiaryX : label.getLayoutX() );
        double availW = primaryCentered && label == primaryLabel
                        ? Math.max( 1, keyW - padRight * 2 )
                        : Math.max( 1, keyW - Math.max( 0, baseX ) - padRight );
        double availH = primaryCentered && label == primaryLabel
                        ? Math.max( 1, keyH - padBottom * 2 )
                        : Math.max( 1, keyH - Math.max( 0, label.getLayoutY() ) - padBottom );

        boolean stacked = hasStackedArabicMarks( text );
        boolean arabic = containsArabicOrRtl( text );
        double targetSize = stacked
                            ? Math.max( minSize, baseSize * 0.88 )
                            : ( arabic ? Math.max( minSize, baseSize * 0.94 ) : baseSize );

        Font current = label.getFont();
        String style = current.getStyle() != null ? current.getStyle().toLowerCase() : "";
        FontWeight weight = parseFontWeight( style );
        FontPosture posture = style.contains( "italic" ) ? FontPosture.ITALIC : FontPosture.REGULAR;
        String family = current.getFamily();

        String cacheKey = "N|" + text + "|" + family + "|" + weight + "|" + posture + "|"
                          + Math.round( targetSize * 2 ) + "|" + Math.round( minSize * 2 ) + "|"
                          + Math.round( availW ) + "|" + Math.round( availH );
        double[] cached = FIT_CACHE.get( cacheKey );
        double size;
        double measuredW;
        if ( cached != null ) {
            size = cached[ 0 ];
            measuredW = cached[ 1 ];
        }
        else {
            fitProbe.setText( text );
            size = targetSize;
            while ( size > minSize ) {
                fitProbe.setFont( cachedFont( family, weight, posture, size ) );
                measuredW = fitProbe.getLayoutBounds().getWidth();
                double th = fitProbe.getLayoutBounds().getHeight();
                if ( measuredW <= availW && th <= availH ) {
                    break;
                }
                size = Math.max( minSize, size - 0.5 );
            }
            fitProbe.setFont( cachedFont( family, weight, posture, size ) );
            measuredW = fitProbe.getLayoutBounds().getWidth();
            cacheFitResult( cacheKey, new double[]{ size, measuredW } );
        }

        if ( isCornerLabel ) {
            double floorX = Math.max( 14.0, keyW * 0.44 );
            double targetX = baseX;
            if ( measuredW > availW && baseX > floorX ) {
                targetX = Math.max( floorX, Math.min( baseX, keyW - measuredW - padRight ) );
            }
            if ( Math.abs( label.getLayoutX() - targetX ) > 0.01 ) {
                label.setLayoutX( targetX );
            }
            availW = Math.max( 1, keyW - Math.max( 0, targetX ) - padRight );
        }

        if ( !( primaryCentered && label == primaryLabel ) ) {
            if ( Math.abs( label.getMaxWidth() - availW ) > 0.01 ) {
                label.setMaxWidth( availW );
            }
            if ( Math.abs( label.getMaxHeight() - availH ) > 0.01 ) {
                label.setMaxHeight( availH );
            }
        }

        if ( Math.abs( current.getSize() - size ) > 0.05 ) {
            label.setFont( cachedFont( family, weight, posture, size ) );
        }
    }

    public Key tcp( String color ) {
        return tcp( Color.web( color ) );
    }

    public Key tcp( Color color ) {
        tcp = color;
        setCssVar( "-key-tcp", Utils.toWebColor( color ) );
        tintGraphic( primaryLabel.getGraphic(), isOn() ? Utils.contrastInk( onColor ) : color );
        return this;
    }

    public Key tcs( String color ) {
        return tcs( Color.web( color ) );
    }

    public Key tcs( Color color ) {
        tcs = color;
        setCssVar( "-key-tcs", Utils.toWebColor( color ) );
        tintGraphic( secondaryLabel.getGraphic(), color );
        return this;
    }

    public Key tct( String color ) {
        return tct( Color.web( color ) );
    }

    public Key tct( Color color ) {
        tct = color;
        setCssVar( "-key-tct", Utils.toWebColor( color ) );
        return this;
    }

    private static Font cachedFont( String family, FontWeight weight, FontPosture posture, double size ) {
        double snapped = Math.round( size * 2.0 ) / 2.0;
        String key = family + "|" + weight + "|" + posture + "|" + snapped;
        Font cached = FONT_CACHE.get( key );
        if ( cached != null ) {
            return cached;
        }
        if ( FONT_CACHE.size() > 512 ) {
            FONT_CACHE.clear();
        }
        Font created = Font.font( family, weight, posture, snapped );
        FONT_CACHE.put( key, created );
        return created;
    }

    private static void cacheFitResult( String key, double[] result ) {
        if ( FIT_CACHE.size() > 1024 ) {
            FIT_CACHE.clear();
        }
        FIT_CACHE.put( key, result );
    }

    private static void updateFont( Labeled label, String newFamily, FontWeight newWeight, Double newSize ) {
        Font current = label.getFont();
        String style = current.getStyle() != null ? current.getStyle().toLowerCase() : "";
        FontWeight weight = newWeight != null ? newWeight : parseFontWeight( style );
        FontPosture posture = style.contains( "italic" ) ? FontPosture.ITALIC : FontPosture.REGULAR;
        String family = newFamily != null ? newFamily : current.getFamily();
        double size = newSize != null ? newSize : current.getSize();
        Font next = cachedFont( family, weight, posture, size );
        if ( !next.equals( current ) ) {
            label.setFont( next );
        }
    }

    private static FontWeight parseFontWeight( String weight ) {
        String w = weight.trim().toLowerCase();
        if ( w.contains( "extra bold" ) || w.contains( "extrabold" ) || w.equals( "800" ) ) {
            return FontWeight.EXTRA_BOLD;
        }
        if ( w.contains( "semi bold" ) || w.contains( "semibold" ) || w.equals( "600" ) ) {
            return FontWeight.SEMI_BOLD;
        }
        if ( w.contains( "extra light" ) || w.contains( "extralight" ) || w.equals( "200" ) ) {
            return FontWeight.EXTRA_LIGHT;
        }
        if ( w.contains( "bold" ) || w.equals( "700" ) ) {
            return FontWeight.BOLD;
        }
        if ( w.contains( "black" ) || w.equals( "900" ) ) {
            return FontWeight.BLACK;
        }
        if ( w.contains( "medium" ) || w.equals( "500" ) ) {
            return FontWeight.MEDIUM;
        }
        if ( w.contains( "light" ) || w.equals( "300" ) ) {
            return FontWeight.LIGHT;
        }
        if ( w.contains( "thin" ) || w.equals( "100" ) ) {
            return FontWeight.THIN;
        }
        return FontWeight.NORMAL;
    }

    public Key ffp( String fontFamily ) {
        updateFont( primaryLabel, fontFamily, null, null );
        return this;
    }

    public Key fsp( double fontSize ) {
        this.basePrimarySize = fontSize;
        updateFont( primaryLabel, null, null, fontSize );
        fitLabelToKey( primaryLabel, basePrimarySize, 2.0, 2.0, 8.0 );
        return this;
    }

    public Key fss( double fontSize ) {
        this.baseSecondarySize = fontSize;
        updateFont( secondaryLabel, null, null, fontSize );
        fitLabelToKey( secondaryLabel, baseSecondarySize, 2.0, 1.0, 5.5 );
        return this;
    }

    public Key fst( double fontSize ) {
        this.baseTertiarySize = fontSize;
        updateFont( tertiaryLabel, null, null, fontSize );
        fitLabelToKey( tertiaryLabel, baseTertiarySize, 2.0, 1.0, 6.0 );
        return this;
    }

    public Key fw( String weight ) {
        FontWeight parsed = parseFontWeight( weight );
        updateFont( primaryLabel, null, parsed, null );
        updateFont( secondaryLabel, null, parsed, null );
        updateFont( tertiaryLabel, null, parsed, null );
        fitAllLabelsToKey();
        return this;
    }

    public Key fw() {
        updateFont( primaryLabel, null, FontWeight.BOLD, null );
        updateFont( secondaryLabel, null, FontWeight.BOLD, null );
        updateFont( tertiaryLabel, null, FontWeight.BOLD, null );
        fitAllLabelsToKey();
        return this;
    }

    public Key fwp() {
        updateFont( primaryLabel, null, FontWeight.BOLD, null );
        fitLabelToKey( primaryLabel, basePrimarySize, 2.0, 2.0, 8.0 );
        return this;
    }

    public Key fwpSemi() {
        updateFont( primaryLabel, null, FontWeight.SEMI_BOLD, null );
        updateFont( secondaryLabel, null, FontWeight.NORMAL, null );
        updateFont( tertiaryLabel, null, FontWeight.NORMAL, null );
        fitAllLabelsToKey();
        return this;
    }

    public Key fwn() {
        updateFont( primaryLabel, null, FontWeight.NORMAL, null );
        updateFont( secondaryLabel, null, FontWeight.NORMAL, null );
        updateFont( tertiaryLabel, null, FontWeight.NORMAL, null );
        fitAllLabelsToKey();
        return this;
    }

    public Key lp( double x, double y ) {
        primaryLabel.setLayoutX( x );
        primaryLabel.setLayoutY( y );
        fitLabelToKey( primaryLabel, basePrimarySize, 2.0, 2.0, 8.0 );
        return this;
    }

    public Key ls( double x, double y ) {
        this.secondaryTopRight = false;
        this.secondaryBottomRight = false;
        this.baseSecondaryX = x;
        secondaryLabel.setLayoutX( x );
        secondaryLabel.setLayoutY( y );
        fitLabelToKey( secondaryLabel, baseSecondarySize, 2.0, 1.0, 5.5 );
        return this;
    }

    public Key lt( double x, double y ) {
        this.baseTertiaryX = x;
        tertiaryLabel.setLayoutX( x );
        tertiaryLabel.setLayoutY( y );
        fitLabelToKey( tertiaryLabel, baseTertiarySize, 2.0, 1.0, 7.0 );
        return this;
    }

    public Key lpx( double x ) {
        primaryLabel.setLayoutX( x );
        return this;
    }

    public Key lpy( double y ) {
        primaryLabel.setLayoutY( y );
        return this;
    }

    public Key lsx( double x ) {
        this.baseSecondaryX = x;
        secondaryLabel.setLayoutX( x );
        return this;
    }

    public Key lsy( double y ) {
        secondaryLabel.setLayoutY( y );
        return this;
    }

    public Key ltx( double x ) {
        this.baseTertiaryX = x;
        tertiaryLabel.setLayoutX( x );
        return this;
    }

    public Key lty( double y ) {
        tertiaryLabel.setLayoutY( y );
        return this;
    }

    public Key a() {
        primaryLabel.setAlignment( Pos.CENTER );
        return this;
    }

    public Key centerPrimary() {
        primaryLabel.setAlignment( Pos.CENTER );
        primaryLabel.setTextAlignment( TextAlignment.CENTER );
        primaryLabel.setLayoutX( 0 );
        primaryLabel.setLayoutY( 0 );
        Runnable sync = () -> {
        double w = getWidth() > 0 ? getWidth() : getPrefWidth();
        double h = getHeight() > 0 ? getHeight() : getPrefHeight();
        if ( w > 0 ) {
            primaryLabel.setMinWidth( w );
            primaryLabel.setPrefWidth( w );
            primaryLabel.setMaxWidth( w );
        }
        if ( h > 0 ) {
            primaryLabel.setMinHeight( h );
            primaryLabel.setPrefHeight( h );
            primaryLabel.setMaxHeight( h );
        }
        primaryLabel.setLayoutX( 0 );
        primaryLabel.setLayoutY( 0 );
        };
        sync.run();
        if ( !primaryCentered ) {
            primaryCentered = true;
            widthProperty().addListener( ( o, ov, nv ) -> sync.run() );
            heightProperty().addListener( ( o, ov, nv ) -> sync.run() );
        }
        return this;
    }

    public Key alignPrimaryLeft( double padX ) {
        double safePad = Math.max( 0, padX );
        primaryLabel.setAlignment( Pos.CENTER_LEFT );
        primaryLabel.setTextAlignment( TextAlignment.LEFT );
        Runnable sync = () -> {
        double w = getWidth() > 0 ? getWidth() : getPrefWidth();
        double h = getHeight() > 0 ? getHeight() : getPrefHeight();
        double innerW = Math.max( 0, w - safePad * 2 );
        if ( w > 0 ) {
            primaryLabel.setMinWidth( innerW );
            primaryLabel.setPrefWidth( innerW );
            primaryLabel.setMaxWidth( innerW );
        }
        if ( h > 0 ) {
            primaryLabel.setMinHeight( h );
            primaryLabel.setPrefHeight( h );
            primaryLabel.setMaxHeight( h );
        }
        primaryLabel.setLayoutX( safePad );
        primaryLabel.setLayoutY( 0 );
        };
        sync.run();
        if ( !primaryCentered ) {
            primaryCentered = true;
            widthProperty().addListener( ( o, ov, nv ) -> sync.run() );
            heightProperty().addListener( ( o, ov, nv ) -> sync.run() );
        }
        return this;
    }

    public Key h( double height ) {
        setPrefHeight( height );
        primaryLabel.setPrefHeight( height );
        return this;
    }

    public Key w( double width ) {
        setPrefWidth( width );
        primaryLabel.setPrefWidth( width );
        return this;
    }

    public Key tt( String tooltipText ) {
        return tt( tooltipText, null );
    }

    public Key tt( String tooltipText, String tooltipTextColor ) {
        if ( installedTooltip == null ) {
            installedTooltip = new Tooltip( tooltipText );
            Tooltip.install( this, installedTooltip );
        }
        else {
            installedTooltip.setText( tooltipText );
        }
        if ( tooltipTextColor != null && !tooltipTextColor.isEmpty() ) {
            installedTooltip.setStyle( "-fx-text-fill:" + tooltipTextColor + ";" );
        }
        else {
            installedTooltip.setStyle( "" );
        }
        return this;
    }

    public Key s( double width, double height ) {
        primaryLabel.setPrefSize( width, height );
        setPrefSize( width, height );
        setMinSize( width, height );
        return this;
    }

    public Key e( Effect effect ) {
        setEffect( effect );
        return this;
    }

    public Key bgi( double... insets ) {
        StringBuilder sb = new StringBuilder();
        for ( int i = 0; i < insets.length; i++ ) {
            if ( i > 0 ) {
                sb.append( ", " );
            }
            sb.append( insets[ i ] );
        }
        setCssVar( "-fx-background-insets", sb.toString() );
        return this;
    }
}
