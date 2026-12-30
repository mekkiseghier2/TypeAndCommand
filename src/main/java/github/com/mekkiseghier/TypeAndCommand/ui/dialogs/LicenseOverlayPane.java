package github.com.mekkiseghier.TypeAndCommand.ui.dialogs;

import github.com.mekkiseghier.TypeAndCommand.licensing.LicenseManager;
import github.com.mekkiseghier.TypeAndCommand.licensing.LicenseManager.LicenseState;
import github.com.mekkiseghier.TypeAndCommand.ui.ResizableDraggable;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

/**
 * Retained no-op licensing overlay placeholder for the free edition of Type &amp; Command.
 * Remains permanently hidden since all features are unlocked.
 */
public final class LicenseOverlayPane extends VBox {

    private final FontIcon statusIcon = FontIcon.of( FontAwesomeSolid.CHECK_CIRCLE, 18, Color.web( "#4ade80" ) );
    private final Label titleLabel = new Label();
    private final Label messageLabel = new Label();
    private final Label detailLabel = new Label();

    private final Button upgradeBtn = new Button( "Free Edition" );
    private final Button retryBtn = new Button( "Retry" );
    private final Button dismissBtn = new Button( "Continue" );
    private final Button exitBtn = new Button( "Exit" );

    private final VBox bodyBox = new VBox( 10 );
    private final HBox headerBox = new HBox( 10 );
    private boolean positionedOnce = false;

    public LicenseOverlayPane( Group globalPane, Runnable onExitRequested ) {
        setSpacing( 10 );
        setFillWidth( true );
        setMinWidth( 340 );
        setPrefWidth( 400 );
        setMaxWidth( 460 );
        setManaged( false );
        setVisible( false );
        getStyleClass().add( "kb-license-pane" );

        Utils.makeWrapOnlyVertically( titleLabel );
        titleLabel.getStyleClass().add( "kb-license-title" );
        titleLabel.setMouseTransparent( true );
        HBox.setHgrow( titleLabel, Priority.ALWAYS );

        headerBox.getChildren().setAll( statusIcon, titleLabel );
        headerBox.setAlignment( Pos.CENTER_LEFT );
        headerBox.setMinWidth( 0 );
        headerBox.setMaxWidth( Double.MAX_VALUE );
        headerBox.getStyleClass().add( "kb-license-header" );

        Utils.makeWrapOnlyVertically( messageLabel );
        messageLabel.getStyleClass().add( "kb-license-message" );

        Utils.makeWrapOnlyVertically( detailLabel );
        detailLabel.getStyleClass().add( "kb-license-detail" );

        upgradeBtn.getStyleClass().add( "kb-license-upgrade-btn" );
        upgradeBtn.setFocusTraversable( false );
        upgradeBtn.setOnAction( e -> LicenseManager.getInstance().purchaseAsync() );

        retryBtn.getStyleClass().add( "kb-license-retry-btn" );
        retryBtn.setFocusTraversable( false );
        retryBtn.setOnAction( e -> LicenseManager.getInstance().refreshNow() );

        dismissBtn.getStyleClass().add( "kb-license-retry-btn" );
        dismissBtn.setFocusTraversable( false );
        dismissBtn.setOnAction( e -> LicenseManager.getInstance().dismissDailyTrialNotice() );

        exitBtn.getStyleClass().add( "kb-danger-btn" );
        exitBtn.setFocusTraversable( false );
        exitBtn.setOnAction( e -> {
        if ( onExitRequested != null ) {
            onExitRequested.run();
        }
        } );

        FlowPane actionsBox = new FlowPane( 8, 6, upgradeBtn, retryBtn, dismissBtn, exitBtn );
        actionsBox.setAlignment( Pos.CENTER_RIGHT );
        actionsBox.setMinWidth( 0 );
        actionsBox.setMaxWidth( Double.MAX_VALUE );

        bodyBox.getStyleClass().add( "kb-license-body" );
        bodyBox.getChildren().setAll( messageLabel, detailLabel, actionsBox );
        bodyBox.setFillWidth( true );
        bodyBox.setMinWidth( 0 );
        bodyBox.setMaxWidth( Double.MAX_VALUE );

        getChildren().setAll( headerBox, bodyBox );

        if ( !globalPane.getChildren().contains( this ) ) {
            globalPane.getChildren().add( this );
        }
        ResizableDraggable.makeDraggable( this, globalPane, false, headerBox, bodyBox );

        LicenseManager lm = LicenseManager.getInstance();
        lm.stateProperty().addListener( ( obs, oldV, newV ) -> syncWithLicenseState() );
        lm.trialDaysRemainingProperty().addListener( ( obs, oldV, newV ) -> syncWithLicenseState() );
        lm.dailyTrialNoticeVisibleProperty().addListener( ( obs, oldV, newV ) -> syncWithLicenseState() );
        lm.lastErrorProperty().addListener( ( obs, oldV, newV ) -> syncWithLicenseState() );
        lm.busyProperty().addListener( ( obs, oldV, newV ) -> syncWithLicenseState() );
        lm.initialCheckCompletedProperty().addListener( ( obs, oldV, newV ) -> syncWithLicenseState() );
    }

    public void syncWithLicenseState() {
        if ( Platform.isFxApplicationThread() ) {
            setVisible( false );
        }
        else {
            Platform.runLater( () -> setVisible( false ) );
        }
    }
}
