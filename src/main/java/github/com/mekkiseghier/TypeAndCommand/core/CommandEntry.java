package github.com.mekkiseghier.TypeAndCommand.core;

import com.sun.jna.platform.win32.WinDef;
import github.com.mekkiseghier.TypeAndCommand.bridge.TypeAndCommandHub;
import github.com.mekkiseghier.TypeAndCommand.bridge.TypeAndCommandInstaller;
import github.com.mekkiseghier.TypeAndCommand.input.KeySender;
import github.com.mekkiseghier.TypeAndCommand.licensing.LicenseManager;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.control.Alert;
import javafx.scene.paint.Color;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.Consumer;

public class CommandEntry extends Entry {
    public final String appPath;
    public final StringProperty kindProperty = new SimpleStringProperty( "command" );
    public final StringProperty commandProperty = new SimpleStringProperty( "" );

    public CommandEntry( String appPath, String kind, String command ) {
        super( "Command 0" );
        this.appPath = appPath != null ? appPath : "";
        this.kindProperty.set( kind != null ? kind : "command" );
        this.commandProperty.set( command != null ? command : "" );
        updateTooltip();
    }

    public String getKind() {
        return kindProperty.get();
    }

    public void setKind( String kind ) {
        kindProperty.set( kind != null ? kind : "command" );
        updateTooltip();
    }

    public String getCommand() {
        return commandProperty.get();
    }

    public void setCommand( String command ) {
        commandProperty.set( command != null ? command : "" );
        updateTooltip();
    }

    @Override
    public Color getColor() {
        return Color.YELLOW;
    }

    @Override
    public String getType() {
        return "Command";
    }

    public void updateTooltip() {
        String cmd = getCommand().replace( "\r", "" ).replace( '\n', ' ' ).trim();
        if ( cmd.length() > 140 ) {
            cmd = cmd.substring( 0, 140 ) + "...";
        }
        setTooltip( "Type: " + getKind() + "\nCommand: \"" + cmd + "\"" );
    }

    public void send( App app, TypeAndCommandHub hub, Win32Bridge win32Bridge, Consumer<TypeAndCommandHub.Result> onResult ) {
        if ( !LicenseManager.getInstance().isAllowed() ) {
            onResult.accept( new TypeAndCommandHub.Result( false, "Trial has expired or license is not active." ) );
            return;
        }
        if ( hub == null ) {
            onResult.accept( new TypeAndCommandHub.Result( false, "Hub is not initialized." ) );
            return;
        }
        if ( app != null && !app.isConnected() && TypeAndCommandInstaller.isZBrushApp( app ) ) {
            sendDirectZBrush( app, hub, win32Bridge, onResult );
            return;
        }
        long preferPid = 0;
        if ( win32Bridge != null ) {
            WinDef.HWND target = win32Bridge.hwndProperty().getValue();
            if ( target != null ) {
                int targetPid = win32Bridge.getWindowPid( target );
                if ( appPath.equalsIgnoreCase( TypeAndCommandHub.exePathOfPid( targetPid ) ) ) {
                    preferPid = targetPid;
                }
            }
        }
        hub.send( app, preferPid, getKind(), getCommand(), onResult );
    }

    private void sendDirectZBrush(
            App app, TypeAndCommandHub hub, Win32Bridge win32Bridge, Consumer<TypeAndCommandHub.Result> onResult
    ) {
        String raw = getCommand() == null ? "" : getCommand().trim();
        if ( raw.isEmpty() ) {
            onResult.accept( new TypeAndCommandHub.Result( false, "Empty ZScript." ) );
            return;
        }
        if ( TypeAndCommandInstaller.findZBrushMacroFile( app ) == null ) {
            onResult.accept( new TypeAndCommandHub.Result( false, "ZBrush bridge macro is not installed. Click the bridge icon and choose Install Bridge." ) );
            return;
        }
        if ( win32Bridge == null ) {
            onResult.accept( new TypeAndCommandHub.Result( false, "Win32 bridge is unavailable." ) );
            return;
        }

        String low = raw.toLowerCase( Locale.ROOT );
        String body = ( low.contains( "[ibutton" ) || low.startsWith( "[if" ) )
                      ? raw
                      : "[If, 1,\n" + raw + "\n]";
        Path zscriptFile = hub.getBaseDir().resolve( "zbrush_run.txt" );

        Thread runner = new Thread( () -> {
        try {
            Files.createDirectories( zscriptFile.getParent() );
            Files.writeString( zscriptFile, body, StandardCharsets.UTF_8 );

            WinDef.HWND hwnd = null;
            WinDef.HWND current = win32Bridge.hwndProperty().getValue();
            if ( current != null ) {
                String currentExe = TypeAndCommandHub.exePathOfPid( win32Bridge.getWindowPid( current ) )
                        .toLowerCase( Locale.ROOT );
                if ( currentExe.endsWith( "\\zbrush.exe" ) || ( !appPath.isEmpty() && currentExe.equals( appPath.toLowerCase( Locale.ROOT ) ) ) ) {
                    hwnd = current;
                }
            }
            if ( hwnd == null ) {
                hwnd = win32Bridge.findVisibleWindowByExe( appPath.isEmpty() ? "zbrush.exe" : appPath );
            }
            if ( hwnd == null ) {
                onResult.accept( new TypeAndCommandHub.Result( false, "ZBrush window not found." ) );
                return;
            }
            if ( !win32Bridge.bringToForeground( hwnd ) ) {
                onResult.accept( new TypeAndCommandHub.Result( false, "Could not focus ZBrush window." ) );
                return;
            }
            Thread.sleep( 35 );
            new KeySender( win32Bridge ).typeShortcut( KeySender.SC_F12, KeySender.SC_LSHIFT );
            onResult.accept( new TypeAndCommandHub.Result( true, "OK" ) );
        }
        catch ( InterruptedException e ) {
            Thread.currentThread().interrupt();
            onResult.accept( new TypeAndCommandHub.Result( false, "ZBrush trigger interrupted." ) );
        }
        catch ( Exception e ) {
            onResult.accept( new TypeAndCommandHub.Result( false, "ZBrush bridge error: " + e.getMessage() ) );
        }
        }, "typeandcommand-zbrush-trigger" );
        runner.setDaemon( true );
        runner.start();
    }

    @Override
    public void execute( CommandBar bar, boolean restoreFocusToCMD ) {
        if ( !LicenseManager.getInstance().isAllowed() ) {
            return;
        }
        setLast_usage( System.currentTimeMillis() );
        App targetApp = bar.resolveApp( appPath );
        send( targetApp, bar.getHub(), bar.getWin32Bridge(), r -> Platform.runLater( () -> {
        if ( r == null || !r.ok ) {
            Alert alert = Utils.styleAlert( new Alert( Alert.AlertType.ERROR ), bar.getStage() );
            alert.setTitle( "Command Error" );
            alert.setHeaderText( "Failed to execute \"" + getName() + "\"" );
            String msg = ( r == null || r.message == null || r.message.isBlank() )
                         ? "Unknown error."
                         : r.message;
            alert.setContentText( msg );
            alert.showAndWait();

            if ( restoreFocusToCMD ) {
                bar.activateCommandLine();
            }
        }
        } ) );
    }
}
