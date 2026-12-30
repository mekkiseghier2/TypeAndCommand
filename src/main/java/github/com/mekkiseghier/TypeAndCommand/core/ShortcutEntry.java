package github.com.mekkiseghier.TypeAndCommand.core;

import github.com.mekkiseghier.TypeAndCommand.input.KeySender;
import github.com.mekkiseghier.TypeAndCommand.input.Shortcut;
import github.com.mekkiseghier.TypeAndCommand.licensing.LicenseManager;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.paint.Color;

import java.awt.Robot;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static github.com.mekkiseghier.TypeAndCommand.input.KeySender.SC_A;

public class ShortcutEntry extends Entry {
    private List<Shortcut> shortcuts;
    public final StringProperty shortcutsTextProperty = new SimpleStringProperty( "A" );
    private transient StringProperty tooltipProperty;

    public ShortcutEntry( String name, List<Shortcut> shortcuts ) {
        super( name );
        this.shortcuts = shortcuts == null ? List.of() : List.copyOf( shortcuts );
        String formatted = getShortcutText();
        this.shortcutsTextProperty.set( formatted );
        setTooltip( "Shortcuts : " + formatted );
    }

    public ShortcutEntry() {
        this( "Shortcut 0", List.of( new Shortcut( SC_A ) ) );
    }

    @Override
    public Color getColor() {
        return Color.CYAN;
    }

    @Override
    public String getType() {
        return "Shortcut";
    }

    public StringProperty shortcutTooltipProperty() {
        if ( tooltipProperty == null ) {
            tooltipProperty = new SimpleStringProperty( this, "tooltip", "Shortcuts : " + getShortcutText() );
        }
        return tooltipProperty;
    }

    public void setShortcutsText( String shortcutsText ) {
        this.shortcutsTextProperty.set( shortcutsText != null ? shortcutsText : "" );
    }

    public void setShortcuts( List<Shortcut> shortcuts ) {
        this.shortcuts = shortcuts == null ? List.of() : List.copyOf( shortcuts );
        String formatted = getShortcutText();
        String tip = "Shortcuts : " + formatted;
        setTooltip( tip );
        if ( tooltipProperty != null ) {
            tooltipProperty.set( tip );
        }
        setShortcutsText( formatted );
    }

    public List<Shortcut> getShortcuts() {
        return shortcuts == null ? List.of() : shortcuts;
    }

    public String getShortcutText() {
        if ( shortcuts == null || shortcuts.isEmpty() ) {
            return "None";
        }
        return shortcuts.stream()
                .map( shortcut -> "[ " + shortcut.toText() + " ]" )
                .collect( Collectors.joining( "+" ) );
    }

    private void handleShortcutsBlocking( CommandBar bar, boolean settleAfterSwitch ) {
        KeySender keySender = bar.getKeySender();
        Robot robot = bar.getRobot();
        int delayMs = bar.getDelayDurationMillis();

        if ( settleAfterSwitch && robot != null ) {
            robot.delay( 35 );
        }
        for ( Shortcut s : getShortcuts() ) {
            if ( s.main == null ) {
                continue;
            }
            keySender.typeShortcut( s );
            if ( robot != null ) {
                robot.delay( delayMs );
            }
        }
    }

    @Override
    public void execute( CommandBar bar, boolean restoreFocusToCMD ) {
        if ( !LicenseManager.getInstance().isAllowed() ) {
            return;
        }
        Win32Bridge win32Bridge = bar.getWin32Bridge();
        Platform.runLater( () -> {
            setLast_usage( System.currentTimeMillis() );
            boolean workingInOwnUi = win32Bridge.isKbForeground() && !bar.filter.isFocused();
            if ( !workingInOwnUi ) {
                win32Bridge.toBackground();
            }
            final boolean settle = !workingInOwnUi;
            runAsyncWithFocusRestore( bar, () -> handleShortcutsBlocking( bar, settle ), restoreFocusToCMD );
        } );
    }
}
