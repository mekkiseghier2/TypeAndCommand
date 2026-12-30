package github.com.mekkiseghier.TypeAndCommand.core;

import github.com.mekkiseghier.TypeAndCommand.licensing.LicenseManager;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.paint.Color;

import java.util.Objects;

public class TextEntry extends Entry {
    public Runnable textUpdater = null;
    public final StringProperty textProperty = new SimpleStringProperty( "" );

    public TextEntry( String name, String text ) {
        super( name );
        setText( text );
    }

    public String getText() {
        return textProperty.get();
    }

    public void setText( String text ) {
        String safe = text != null ? text : "";
        textProperty.set( safe );
        String preview = safe.length() > 80 ? safe.substring( 0, 80 ) + "..." : safe;
        setTooltip( "Text : \" " + preview + " \"" );
        if ( textUpdater != null ) {
            textUpdater.run();
        }
    }

    @Override
    public Color getColor() {
        return Color.WHITE;
    }

    @Override
    public String getType() {
        return "Text";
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
            final String payload = getText();
            runAsyncWithFocusRestore( bar, () -> typeTextBlocking( bar, payload ), restoreFocusToCMD );
        } );
    }
}
