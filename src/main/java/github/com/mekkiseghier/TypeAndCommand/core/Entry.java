package github.com.mekkiseghier.TypeAndCommand.core;

import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.paint.Color;

import java.awt.Robot;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public abstract class Entry {
    public final StringProperty nameProperty = new SimpleStringProperty( "Button 0" );
    public final StringProperty descriptionProperty = new SimpleStringProperty( "" );
    public final StringProperty tooltipProperty = new SimpleStringProperty( "[ A ]" );
    private long last_usage;

    protected Entry( String name ) {
        setName( name );
        this.last_usage = System.currentTimeMillis();
    }

    public abstract Color getColor();

    public abstract String getType();

    public abstract void execute( CommandBar commandBar, boolean restoreFocusToCMD );

    protected static void restoreFocusToCommandline( CommandBar bar, boolean byCmd ) {
        if ( !byCmd || bar == null ) {
            return;
        }
        Runnable task = () -> {
        bar.filter.setText( "" );
        bar.activateCommandLine();
        };
        if ( Platform.isFxApplicationThread() ) {
            task.run();
        }
        else {
            Platform.runLater( task );
        }
    }

    protected static void runAsyncWithFocusRestore( CommandBar bar, Runnable workerTask, boolean restoreFocusToCMD ) {
        bar.getCommandsExecutor().submit( () -> {
        try {
            workerTask.run();
        }
        catch ( Throwable t ) {
            t.printStackTrace();
        }
        finally {
            restoreFocusToCommandline( bar, restoreFocusToCMD );
        }
        } );
    }

    public String getName() {
        return nameProperty.getValue();
    }

    public void setName( String name ) {
        nameProperty.setValue( name );
    }

    public String getDescription() {
        String d = descriptionProperty.getValue();
        return d != null ? d : "";
    }

    public void setDescription( String description ) {
        descriptionProperty.setValue( description != null ? description : "" );
    }

    public String getTooltip() {
        return tooltipProperty.getValue();
    }

    public void setTooltip( String tooltip ) {
        tooltipProperty.setValue( tooltip );
    }

    public long getLast_usage() {
        return last_usage;
    }

    public void setLast_usage( long last_usage ) {
        this.last_usage = last_usage;
    }

    public void typeText( CommandBar bar, String text ) {
        if ( bar == null || text == null || text.isEmpty() || bar.getRobot() == null ) {
            return;
        }
        if ( Platform.isFxApplicationThread() ) {
            bar.getCommandsExecutor().submit( () -> typeTextBlocking( bar, text ) );
            return;
        }
        typeTextBlocking( bar, text );
    }

    private static final Object PASTE_LOCK = new Object();

    protected void typeTextBlocking( CommandBar bar, String text ) {
        Robot robot = bar != null ? bar.getRobot() : null;
        if ( text == null || text.isEmpty() || robot == null ) {
            return;
        }
        synchronized ( PASTE_LOCK ) {
            final ClipboardContent[] saved = new ClipboardContent[ 1 ];
            final CountDownLatch ready = new CountDownLatch( 1 );
            Platform.runLater( () -> {
            try {
                Clipboard clipboard = Clipboard.getSystemClipboard();
                saved[ 0 ] = Utils.saveClipboard( clipboard );
                ClipboardContent content = new ClipboardContent();
                content.putString( text );
                clipboard.setContent( content );
            }
            finally {
                ready.countDown();
            }
            } );
            try {
                if ( !ready.await( 2, TimeUnit.SECONDS ) ) {
                    return;
                }
            }
            catch ( InterruptedException e ) {
                Thread.currentThread().interrupt();
                return;
            }

            robot.delay( 50 );
            boolean isMac = System.getProperty( "os.name" ).toLowerCase().contains( "mac" );
            int modifier = isMac ? java.awt.event.KeyEvent.VK_META : java.awt.event.KeyEvent.VK_CONTROL;
            robot.keyPress( modifier );
            robot.keyPress( java.awt.event.KeyEvent.VK_V );
            robot.keyRelease( java.awt.event.KeyEvent.VK_V );
            robot.keyRelease( modifier );
            robot.delay( Math.max( bar.getPasteSettleMs(), 120 ) );

            if ( saved[ 0 ] != null ) {
                final ClipboardContent old = saved[ 0 ];
                CountDownLatch restored = new CountDownLatch( 1 );
                Platform.runLater( () -> {
                try {
                    Clipboard clipboard = Clipboard.getSystemClipboard();
                    String current = clipboard.hasString() ? clipboard.getString() : null;
                    if ( !text.equals( current ) ) {
                        return;
                    }
                    if ( old.isEmpty() ) {
                        clipboard.clear();
                    }
                    else {
                        clipboard.setContent( old );
                    }
                }
                finally {
                    restored.countDown();
                }
                } );
                try {
                    restored.await( 1, TimeUnit.SECONDS );
                }
                catch ( InterruptedException e ) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }
}
