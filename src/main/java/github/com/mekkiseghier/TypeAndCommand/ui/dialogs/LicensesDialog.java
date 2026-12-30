package github.com.mekkiseghier.TypeAndCommand.ui.dialogs;

import github.com.mekkiseghier.TypeAndCommand.input.Key;
import github.com.mekkiseghier.TypeAndCommand.ui.ResizableDraggable;
import github.com.mekkiseghier.TypeAndCommand.util.AudioFX;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.util.List;
import java.util.function.Consumer;

/**
 * Floating resizable dialog displaying open-source library notices and visual/audio asset attributions.
 */
public class LicensesDialog extends VBox {

    private record CreditItem( String title, String detail, String sourceLabel, String url, String license ) {
    }

    private static final List<CreditItem> LIBRARIES = List.of(
            new CreditItem(
                    "OpenJFX / JavaFX (21)",
                    "Modules: javafx-controls, javafx-fxml, javafx-web, javafx-media, javafx-swing",
                    "https://openjfx.io",
                    "https://openjfx.io",
                    "GNU General Public License v2.0 with Classpath Exception (GPL-2.0-with-classpath-exception)"
            ),
            new CreditItem(
                    "Java Native Access — JNA & JNA Platform (5.16.0)",
                    "Windows Win32 native interop (net.java.dev.jna:jna, jna-platform)",
                    "https://github.com/java-native-access/jna",
                    "https://github.com/java-native-access/jna",
                    "Dual-licensed under Apache License 2.0 or GNU LGPL 2.1+"
            ),
            new CreditItem(
                    "RichTextFX (0.11.7)",
                    "Rich text editor component (org.fxmisc.richtext:richtextfx & bundled FXMisc dependencies)",
                    "https://github.com/FXMisc/RichTextFX",
                    "https://github.com/FXMisc/RichTextFX",
                    "BSD 2-Clause License"
            ),
            new CreditItem(
                    "Ikonli & FontAwesome6 Pack (12.4.0)",
                    "Vector icon integration (org.kordamp.ikonli:ikonli-javafx, ikonli-fontawesome6-pack)",
                    "https://kordamp.org/ikonli/",
                    "https://kordamp.org/ikonli/",
                    "Apache License 2.0 (Font Awesome 6 Free icons: CC BY 4.0 / SIL OFL 1.1 / MIT)"
            ),
            new CreditItem(
                    "Java-WebSocket (1.5.7)",
                    "WebSocket bridge server support (org.java-websocket:Java-WebSocket)",
                    "https://github.com/TooTallNate/Java-WebSocket",
                    "https://github.com/TooTallNate/Java-WebSocket",
                    "MIT License"
            ),
            new CreditItem(
                    "SLF4J Simple (2.0.13)",
                    "Logging binding for Java-WebSocket (org.slf4j:slf4j-simple)",
                    "https://www.slf4j.org",
                    "https://www.slf4j.org",
                    "MIT License"
            ),
            new CreditItem(
                    "JSON-java / org.json (20250107)",
                    "Bundled JSON library (org.json:json)",
                    "https://github.com/stleary/JSON-java",
                    "https://github.com/stleary/JSON-java",
                    "Public Domain (The JSON License)"
            ),
            new CreditItem(
                    ".NET 8 Runtime & Windows Store SDK (Windows.Services.Store)",
                    "Native Microsoft Store licensing helper (StoreLicenseHelper)",
                    "https://dotnet.microsoft.com",
                    "https://dotnet.microsoft.com",
                    "MIT License (.NET Runtime) / Microsoft Software License Terms (Windows SDK)"
            )
    );

    private static final List<CreditItem> VISUAL_ASSETS = List.of(
            new CreditItem(
                    "Country Flag Icons",
                    null,
                    "Flagpedia.net (https://flagpedia.net)",
                    "https://flagpedia.net",
                    "Public Domain (derived from Wikimedia Commons vector flags)"
            )
    );

    private static final List<CreditItem> AUDIO_ASSETS = List.of(
            new CreditItem(
                    "Suspens sound effect by Raclure",
                    null,
                    "https://freesound.org/s/405551/",
                    "https://freesound.org/s/405551/",
                    "Creative Commons 0 (CC0 1.0)"
            ),
            new CreditItem(
                    "pop up sound by D4XX",
                    null,
                    "https://freesound.org/s/541887/",
                    "https://freesound.org/s/541887/",
                    "Creative Commons 0 (CC0 1.0)"
            ),
            new CreditItem(
                    "plastic9.wav by Reitanna",
                    null,
                    "https://freesound.org/s/323765/",
                    "https://freesound.org/s/323765/",
                    "Creative Commons 0 (CC0 1.0)"
            ),
            new CreditItem(
                    "typewriter.wav by BMacZero",
                    null,
                    "https://freesound.org/s/160678/",
                    "https://freesound.org/s/160678/",
                    "Creative Commons 0 (CC0 1.0)"
            ),
            new CreditItem(
                    "tic.wav by fellur",
                    null,
                    "https://freesound.org/s/429720/",
                    "https://freesound.org/s/429720/",
                    "Creative Commons 0 (CC0 1.0)"
            ),
            new CreditItem(
                    "Retro \"Accomplished\" SFX by suntemple",
                    null,
                    "https://freesound.org/s/253177/",
                    "https://freesound.org/s/253177/",
                    "Creative Commons 0 (CC0 1.0)"
            ),
            new CreditItem(
                    "EDM-Kick.wav by tarane468",
                    null,
                    "https://freesound.org/s/347536/",
                    "https://freesound.org/s/347536/",
                    "Creative Commons 0 (CC0 1.0)"
            ),
            new CreditItem(
                    "campana.wav by juliandmc4",
                    null,
                    "https://freesound.org/s/443593/",
                    "https://freesound.org/s/443593/",
                    "Creative Commons 0 (CC0 1.0)"
            ),
            new CreditItem(
                    "Ringing Timer.wav by LilMati",
                    null,
                    "https://freesound.org/s/489598/",
                    "https://freesound.org/s/489598/",
                    "Creative Commons 0 (CC0 1.0)"
            )
    );

    private final AudioFX audioFX;
    private final Consumer<String> urlOpener;
    private final Label feedbackLabel = new Label();
    private final PauseTransition feedbackClearTimer = new PauseTransition( Duration.seconds( 2.2 ) );

    public LicensesDialog( Group globalPane, AudioFX audioFX, Runnable onCloseRequested, Consumer<String> urlOpener ) {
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

        Label titleLabel = Utils.makeWrapOnlyVertically( new Label( "Open Source & Asset Licenses" ) );
        titleLabel.getStyleClass().add( "kb-entry-title" );
        HBox.setHgrow( titleLabel, Priority.ALWAYS );
        titleLabel.setAlignment( Pos.CENTER_LEFT );
        titleLabel.setMouseTransparent( true );

        HBox topBar = new HBox( 8, titleLabel, closeKey );
        topBar.setAlignment( Pos.CENTER_LEFT );
        topBar.setMinWidth( 0 );
        topBar.setMaxWidth( Double.MAX_VALUE );

        Label introLabel = Utils.makeWrapOnlyVertically(
                new Label( "Type & Command uses the following third-party libraries, visual assets, and audio assets:" )
        );
        introLabel.getStyleClass().add( "kb-licenses-intro" );

        VBox contentBox = new VBox( 12 );
        contentBox.getStyleClass().add( "kb-licenses-list" );
        contentBox.setFillWidth( true );
        contentBox.setMinWidth( 0 );
        contentBox.setMaxWidth( Double.MAX_VALUE );
        contentBox.getChildren().addAll(
                buildSection( "Third-Party Libraries", LIBRARIES ),
                buildSection( "Visual Assets", VISUAL_ASSETS ),
                buildSection( "Audio Assets", AUDIO_ASSETS )
        );

        ScrollPane scrollPane = new ScrollPane( contentBox );
        scrollPane.setFitToWidth( true );
        scrollPane.setHbarPolicy( ScrollPane.ScrollBarPolicy.NEVER );
        scrollPane.setVbarPolicy( ScrollPane.ScrollBarPolicy.AS_NEEDED );
        scrollPane.getStyleClass().add( "kb-transparent-scroll" );
        scrollPane.setMinSize( 0, 140 );
        scrollPane.setPrefHeight( 340 );
        scrollPane.setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        VBox.setVgrow( scrollPane, Priority.ALWAYS );

        Button copyAllBtn = new Button( "Copy All Notices" );
        copyAllBtn.setFocusTraversable( false );
        copyAllBtn.setMinWidth( Region.USE_PREF_SIZE );
        copyAllBtn.setOnAction( e -> {
        if ( this.audioFX != null ) {
            this.audioFX.play( AudioFX.Effect.CLICK );
        }
        copyToClipboard( buildPlainTextNotice() );
        showFeedback( "Copied all license notices to clipboard." );
        } );

        Utils.makeWrapOnlyVertically( feedbackLabel );
        feedbackLabel.getStyleClass().add( "kb-licenses-feedback" );
        HBox.setHgrow( feedbackLabel, Priority.ALWAYS );
        feedbackLabel.setAlignment( Pos.CENTER_LEFT );

        HBox footer = new HBox( 10, feedbackLabel, copyAllBtn );
        footer.setAlignment( Pos.CENTER_LEFT );
        footer.setMinWidth( 0 );
        footer.setMaxWidth( Double.MAX_VALUE );

        feedbackClearTimer.setOnFinished( e -> feedbackLabel.setText( "" ) );

        VBox bodyBox = new VBox( 8, introLabel, scrollPane );
        bodyBox.getStyleClass().add( "kb-dialog-body" );
        bodyBox.setFillWidth( true );
        bodyBox.setMinWidth( 0 );
        bodyBox.setMaxSize( Double.MAX_VALUE, Double.MAX_VALUE );
        VBox.setVgrow( bodyBox, Priority.ALWAYS );

        getStyleClass().addAll( "kb-dialog-shell", "kb-licenses-dialog" );
        setFillWidth( true );
        setMinSize( 340, 260 );
        setPrefSize( 470, Region.USE_COMPUTED_SIZE );
        setMaxSize( 860, 760 );
        setManaged( false );
        setVisible( false );
        getChildren().addAll( topBar, new Separator(), bodyBox, footer );

        if ( globalPane != null ) {
            globalPane.getChildren().add( this );
            ResizableDraggable.makeDraggableAndResizable( this, globalPane, false, topBar, bodyBox );
        }
    }

    private VBox buildSection( String sectionTitle, List<CreditItem> items ) {
        Label header = Utils.makeWrapOnlyVertically( new Label( sectionTitle ) );
        header.getStyleClass().add( "kb-licenses-section-title" );

        VBox section = new VBox( 6 );
        section.setFillWidth( true );
        section.setMinWidth( 0 );
        section.getChildren().addAll( header, new Separator() );

        for ( CreditItem item : items ) {
            section.getChildren().add( buildCreditCard( item ) );
        }
        return section;
    }

    private VBox buildCreditCard( CreditItem item ) {
        VBox card = new VBox( 3 );
        card.getStyleClass().add( "kb-licenses-card" );
        card.setFillWidth( true );
        card.setMinWidth( 0 );

        Label title = Utils.makeWrapOnlyVertically( new Label( item.title() ) );
        title.getStyleClass().add( "kb-licenses-item-title" );
        card.getChildren().add( title );

        if ( item.detail() != null && !item.detail().isBlank() ) {
            Label detail = Utils.makeWrapOnlyVertically( new Label( item.detail() ) );
            detail.getStyleClass().add( "kb-licenses-item-meta" );
            card.getChildren().add( detail );
        }

        if ( item.url() != null && !item.url().isBlank() ) {
            Hyperlink sourceLink = new Hyperlink( "Source: " + item.sourceLabel() );
            sourceLink.getStyleClass().add( "kb-licenses-link" );
            sourceLink.setFocusTraversable( false );
            Utils.makeWrapOnlyVertically( sourceLink );
            sourceLink.setOnAction( e -> {
            sourceLink.setVisited( false );
            openOrCopyUrl( item.url() );
            } );
            card.getChildren().add( sourceLink );
        }

        Label license = Utils.makeWrapOnlyVertically( new Label( "License: " + item.license() ) );
        license.getStyleClass().add( "kb-licenses-item-license" );
        card.getChildren().add( license );

        return card;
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
        copyToClipboard( url );
        showFeedback( "Copied link: " + url );
    }

    private void copyToClipboard( String text ) {
        ClipboardContent content = new ClipboardContent();
        content.putString( text );
        Clipboard.getSystemClipboard().setContent( content );
    }

    private void showFeedback( String message ) {
        feedbackLabel.setText( message );
        feedbackClearTimer.playFromStart();
    }

    private String buildPlainTextNotice() {
        StringBuilder sb = new StringBuilder();
        sb.append( "Type & Command — Third-Party Libraries & Asset Licenses\n" );
        sb.append( "========================================================\n\n" );
        appendSectionText( sb, "Third-Party Libraries", LIBRARIES );
        appendSectionText( sb, "Visual Assets", VISUAL_ASSETS );
        appendSectionText( sb, "Audio Assets", AUDIO_ASSETS );
        return sb.toString().trim();
    }

    private static void appendSectionText( StringBuilder sb, String title, List<CreditItem> items ) {
        sb.append( title ).append( '\n' );
        sb.append( "-".repeat( title.length() ) ).append( '\n' );
        for ( CreditItem item : items ) {
            sb.append( "- " ).append( item.title() ).append( '\n' );
            if ( item.detail() != null && !item.detail().isBlank() ) {
                sb.append( "  " ).append( item.detail() ).append( '\n' );
            }
            if ( item.sourceLabel() != null && !item.sourceLabel().isBlank() ) {
                sb.append( "  Source: " ).append( item.sourceLabel() ).append( '\n' );
            }
            sb.append( "  License: " ).append( item.license() ).append( "\n\n" );
        }
    }
}
