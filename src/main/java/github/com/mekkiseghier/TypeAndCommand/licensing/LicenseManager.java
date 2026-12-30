package github.com.mekkiseghier.TypeAndCommand.licensing;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.util.function.LongSupplier;

/**
 * Thread-safe singleton license state for the free edition of Type &amp; Command.
 *
 * All features are permanently unlocked with no trial timer, online checks, or Store helper subprocess.
 */
public final class LicenseManager {

    public enum LicenseState {
        TRIAL,
        EXPIRED,
        PREMIUM,
        UNKNOWN
    }

    private static final LicenseManager INSTANCE = new LicenseManager();

    public static final int TRIAL_REMINDER_START_DAYS_LEFT = 0;

    private final ObjectProperty<LicenseState> state = new SimpleObjectProperty<>( LicenseState.PREMIUM );
    private final IntegerProperty trialDaysRemaining = new SimpleIntegerProperty( 0 );
    private final StringProperty lastError = new SimpleStringProperty( "" );
    private final BooleanProperty busy = new SimpleBooleanProperty( false );
    private final BooleanProperty initialCheckCompleted = new SimpleBooleanProperty( true );
    private final BooleanProperty dailyTrialNoticeVisible = new SimpleBooleanProperty( false );

    private LicenseManager() {
    }

    public static LicenseManager getInstance() {
        return INSTANCE;
    }

    /**
     * Always returns {@code true} in the free edition of Type &amp; Command.
     */
    public boolean isAllowed() {
        return true;
    }

    public ReadOnlyObjectProperty<LicenseState> stateProperty() {
        return state;
    }

    public LicenseState getState() {
        return LicenseState.PREMIUM;
    }

    public ReadOnlyIntegerProperty trialDaysRemainingProperty() {
        return trialDaysRemaining;
    }

    public int getTrialDaysRemaining() {
        return 0;
    }

    public ReadOnlyStringProperty lastErrorProperty() {
        return lastError;
    }

    public ReadOnlyBooleanProperty busyProperty() {
        return busy;
    }

    public ReadOnlyBooleanProperty initialCheckCompletedProperty() {
        return initialCheckCompleted;
    }

    public ReadOnlyBooleanProperty dailyTrialNoticeVisibleProperty() {
        return dailyTrialNoticeVisible;
    }

    public boolean isDailyTrialNoticeVisible() {
        return false;
    }

    public void showDailyTrialNotice() {
        // No trial reminders in the free edition.
    }

    public void dismissDailyTrialNotice() {
        // No trial reminders in the free edition.
    }

    public void startMonitoring( LongSupplier hwndProvider ) {
        // No background license verification needed in the free edition.
    }

    public void refreshNow() {
        // Always unlocked.
    }

    public void purchaseAsync() {
        // Free edition; no purchase flow needed.
    }

    public void shutdown() {
        // No scheduler threads running.
    }

    public boolean isDevSimulationAllowed() {
        return false;
    }
}
