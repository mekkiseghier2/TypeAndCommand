package github.com.mekkiseghier.TypeAndCommand.ui.dialogs;

import github.com.mekkiseghier.TypeAndCommand.input.Key;
import github.com.mekkiseghier.TypeAndCommand.licensing.LicenseManager;
import github.com.mekkiseghier.TypeAndCommand.ui.ResizableDraggable;
import github.com.mekkiseghier.TypeAndCommand.util.AudioFX;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.Duration;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.InputStream;
import java.time.Year;
import java.util.function.Consumer;

/**
 * Floating resizable About dialog displaying TypeAndCommand version, creator attribution,
 * GitHub Discussions community link, and free-edition license details.
 */
public class AboutDialog extends VBox {

    private static final String APP_NAME = "Type & Command";
    private static final String FALLBACK_VERSION = "1.0.0";
    private static final String CREATOR_NAME = "Mekki Seghier";
    private static final String GITHUB_URL = "https://github.com/mekkiseghier2/TypeAndCommand/discussions";

    private final AudioFX audioFX;
    private final Consumer<String> urlOpener;
    private final Label licenseStatusLabel = new Label();
    private final Label feedbackLabel = new Label();
    private final PauseTransition feedbackClearTimer = new PauseTransition( Duration.seconds( 2.2 ) );

    public AboutDialog(
            Group globalPane,
            AudioFX audioFX,
            Runnable onCloseRequested,
            Runnable onOpenLicenses,
            Consumer<String> urlOpener
    ) {
        super( 8 );
        this.audioFX = audioFX;
        this.urlOpener = urlOpener;

        Key closeKey = new Key( "\u274C", false, Color.RED, "Close" );
        if ( audioFX != null ) {
            closeKey.setAudioFX( audioFX );
        }
        closeKey.getStyleClass().add( "kb-exit-key" );
        closeKey.setOnClick( e -> {
        if ( onCloseRequested != null ) {
            onCloseRequested.run();
        }
        else {
            setVisible( false );
        }
        } );

        Label titleLabel = Utils.makeWrapOnlyVertically( new Label( "About " + APP_NAME ) );
        titleLabel.getStyleClass().add( "kb-entry-title" );
        HBox.setHgrow( titleLabel, Priority.ALWAYS );
        titleLabel.setAlignment( Pos.CENTER_LEFT );
        titleLabel.setMouseTransparent( true );

        HBox topBar = new HBox( 8, titleLabel, closeKey );
        topBar.setAlignment( Pos.CENTER_LEFT );
        topBar.setMinWidth( 0 );
        topBar.setMaxWidth( Double.MAX_VALUE );

        Node appIcon = buildAppIconNode();

        Label appTitleLabel = Utils.makeWrapOnlyVertically( new Label( APP_NAME ) );
        appTitleLabel.getStyleClass().add( "kb-about-app-name" );

        Label versionLabel = Utils.makeWrapOnlyVertically(
                new Label( "Version " + resolveVersion() + "  •  Windows Desktop" )
        );
        versionLabel.getStyleClass().add( "kb-about-version" );

        VBox heroText = new VBox( 2, appTitleLabel, versionLabel );
        heroText.setFillWidth( true );
        heroText.setMinWidth( 0 );
        heroText.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( heroText, Priority.ALWAYS );

        HBox heroRow = new HBox( 12, appIcon, heroText );
        heroRow.setAlignment( Pos.CENTER_LEFT );
        heroRow.setMinWidth( 0 );
        heroRow.setMaxWidth( Double.MAX_VALUE );

        Label taglineLabel = Utils.makeWrapOnlyVertically(
                new Label(
                        "Floating programmable on-screen keyboard, smart command bar, application bridges, "
                        + "screenshot viewer, notepad, diagram editor, and productivity timer suite."
                )
        );
        taglineLabel.getStyleClass().add( "kb-about-description" );

        VBox heroCard = new VBox( 8, heroRow, taglineLabel );
        heroCard.getStyleClass().add( "kb-about-card" );
        heroCard.setFillWidth( true );
        heroCard.setMinWidth( 0 );
        heroCard.setMaxWidth( Double.MAX_VALUE );

        Label creatorHeading = Utils.makeWrapOnlyVertically( new Label( "Creator & Designer" ) );
        creatorHeading.getStyleClass().add( "kb-about-section-title" );

        Label creatorNameLabel = Utils.makeWrapOnlyVertically( new Label( CREATOR_NAME ) );
        creatorNameLabel.getStyleClass().add( "kb-about-creator-name" );

        Hyperlink githubLink = new Hyperlink( "Community & Bridges: " + GITHUB_URL );
        githubLink.getStyleClass().add( "kb-licenses-link" );
        githubLink.setFocusTraversable( false );
        Utils.makeWrapOnlyVertically( githubLink );
        githubLink.setOnAction( e -> {
        githubLink.setVisited( false );
        openOrCopyUrl( GITHUB_URL );
        } );

        VBox creatorCard = new VBox( 4, creatorHeading, creatorNameLabel, githubLink );
        creatorCard.getStyleClass().add( "kb-about-card" );
        creatorCard.setFillWidth( true );
        creatorCard.setMinWidth( 0 );
        creatorCard.setMaxWidth( Double.MAX_VALUE );

        Label licenseHeading = Utils.makeWrapOnlyVertically( new Label( "Application License" ) );
        licenseHeading.getStyleClass().add( "kb-about-section-title" );

        Utils.makeWrapOnlyVertically( licenseStatusLabel );
        licenseStatusLabel.getStyleClass().add( "kb-about-license-status" );

        Button licensesBtn = new Button( "Third-Party Licenses" );
        licensesBtn.setFocusTraversable( false );
        licensesBtn.setMinWidth( Region.USE_PREF_SIZE );
        licensesBtn.setOnAction( e -> {
        if ( this.audioFX != null ) {
            this.audioFX.play( AudioFX.Effect.CLICK );
        }
        if ( onOpenLicenses != null ) {
            onOpenLicenses.run();
        }
        } );

        FlowPane actionButtons = new FlowPane( 8, 6, licensesBtn );
        actionButtons.setAlignment( Pos.CENTER_LEFT );
        actionButtons.setMinWidth( 0 );
        actionButtons.setMaxWidth( Double.MAX_VALUE );

        VBox licenseCard = new VBox( 6, licenseHeading, licenseStatusLabel, actionButtons );
        licenseCard.getStyleClass().add( "kb-about-card" );
        licenseCard.setFillWidth( true );
        licenseCard.setMinWidth( 0 );
        licenseCard.setMaxWidth( Double.MAX_VALUE );

        int year = Math.max( 2027, Year.now().getValue() );
        Label copyrightLabel = Utils.makeWrapOnlyVertically(
                new Label( "\u00A9 " + year + " " + CREATOR_NAME + ". All rights reserved." )
        );
        copyrightLabel.getStyleClass().add( "kb-about-copyright" );

        Utils.makeWrapOnlyVertically( feedbackLabel );
        feedbackLabel.getStyleClass().add( "kb-licenses-feedback" );
        HBox.setHgrow( feedbackLabel, Priority.ALWAYS );

        HBox footerBox = new HBox( 8, copyrightLabel, feedbackLabel );
        footerBox.setAlignment( Pos.CENTER_LEFT );
        footerBox.setMinWidth( 0 );
        footerBox.setMaxWidth( Double.MAX_VALUE );

        feedbackClearTimer.setOnFinished( e -> feedbackLabel.setText( "" ) );

        VBox bodyBox = new VBox( 10, heroCard, creatorCard, licenseCard );
        bodyBox.getStyleClass().add( "kb-dialog-body" );
        bodyBox.setFillWidth( true );
        bodyBox.setMinWidth( 0 );
        bodyBox.setMaxWidth( Double.MAX_VALUE );
        VBox.setVgrow( bodyBox, Priority.ALWAYS );

        getStyleClass().addAll( "kb-dialog-shell", "kb-about-dialog" );
        setFillWidth( true );
        setMinSize( 320, 260 );
        setPrefSize( 430, Region.USE_COMPUTED_SIZE );
        setMaxSize( 740, 680 );
        setManaged( false );
        setVisible( false );
        getChildren().addAll( topBar, new Separator(), bodyBox, footerBox );

        bindLicenseState();

        if ( globalPane != null ) {
            globalPane.getChildren().add( this );
            ResizableDraggable.makeDraggableAndResizable( this, globalPane, false, topBar, bodyBox );
        }
    }

    private void bindLicenseState() {
        LicenseManager lm = LicenseManager.getInstance();
        lm.stateProperty().addListener( ( o, ov, nv ) -> refreshLicenseInfo() );
        refreshLicenseInfo();
    }

    private void refreshLicenseInfo() {
        licenseStatusLabel.setText( "Free Edition — All features unlocked, no trial or subscription." );
    }

    private Node buildAppIconNode() {
        for ( String path : new String[]{
                "/icons/icon-64.png", "/icons/icon-128.png", "/icons/icon-48.png", "/icons/icon-32.png",
                "/icons/kb64.png", "/icons/kb128.png", "/icons/kb48.png"
        } ) {
            try ( InputStream is = AboutDialog.class.getResourceAsStream( path ) ) {
                if ( is != null ) {
                    ImageView iv = new ImageView( new Image( is ) );
                    iv.setFitWidth( 44 );
                    iv.setFitHeight( 44 );
                    iv.setPreserveRatio( true );
                    iv.setSmooth( true );
                    return iv;
                }
            }
            catch ( Exception ignored ) {
            }
        }
        FontIcon fallback = FontIcon.of( FontAwesomeSolid.KEYBOARD, 34, Color.web( "#9ecfff" ) );
        VBox box = new VBox( fallback );
        box.setAlignment( Pos.CENTER );
        box.getStyleClass().add( "kb-about-icon-badge" );
        return box;
    }

    private static String resolveVersion() {
        Package pkg = AboutDialog.class.getPackage();
        if ( pkg != null && pkg.getImplementationVersion() != null && !pkg.getImplementationVersion().isBlank() ) {
            return pkg.getImplementationVersion().trim();
        }
        return FALLBACK_VERSION;
    }

    private void openOrCopyUrl( String url ) {
        if ( urlOpener != null ) {
            try {
                urlOpener.accept( url );
                return;
            }
            catch ( Exception ignored ) {
            }
        }
        ClipboardContent content = new ClipboardContent();
        content.putString( url );
        Clipboard.getSystemClipboard().setContent( content );
        feedbackLabel.setText( "Copied link to clipboard." );
        feedbackClearTimer.playFromStart();
    }
}
