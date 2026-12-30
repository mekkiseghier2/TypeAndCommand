package github.com.mekkiseghier.TypeAndCommand.bridge;

import github.com.mekkiseghier.TypeAndCommand.core.App;
import javafx.beans.property.ObjectProperty;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Instance-owned process lifecycle manager for custom Python bridge scripts.
 */
public final class CustomBridgeRunner {

    private static final long MAX_LOG_BYTES = 256 * 1024;
    private static final long MAX_LOG_TAIL_BYTES = 64 * 1024;
    private static final long MAX_APPEND_LOG_BYTES = 1024 * 1024;
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern( "yyyy-MM-dd HH:mm:ss" );

    private final TypeAndCommandInstaller installer;
    private final ObjectProperty<App> activeAppProperty;
    private final Map<String, Process> running = new ConcurrentHashMap<>();
    private final Map<String, String> lastErrors = new ConcurrentHashMap<>();
    private final AtomicBoolean started = new AtomicBoolean( false );
    private final Thread shutdownHook;

    public CustomBridgeRunner( TypeAndCommandInstaller installer, ObjectProperty<App> activeAppProperty ) {
        this.installer = Objects.requireNonNull( installer, "installer" );
        this.activeAppProperty = Objects.requireNonNull( activeAppProperty, "activeAppProperty" );
        this.shutdownHook = new Thread( this::stopAll, "typeandcommand-custom-shutdown" );
    }

    public Path logsDir() {
        return installer.getBaseDir().resolve( "logs" );
    }

    public Path logFileFor( String canonical ) {
        String safe = ( canonical == null ? "bridge" : canonical ).trim().toLowerCase( Locale.ROOT )
                .replaceAll( "[^a-z0-9._-]+", "_" );
        if ( safe.isEmpty() ) {
            safe = "bridge";
        }
        return logsDir().resolve( safe + ".log" );
    }

    public String getLastError( App app ) {
        if ( app == null ) {
            return "";
        }
        String err = lastErrors.get( installer.canonicalName( app ) );
        return err != null ? err : "";
    }

    public void clearError( App app ) {
        if ( app != null ) {
            lastErrors.remove( installer.canonicalName( app ) );
        }
    }

    public boolean hasLog( App app ) {
        if ( app == null ) {
            return false;
        }
        Path logFile = logFileFor( installer.canonicalName( app ) );
        try {
            return Files.isRegularFile( logFile ) && Files.size( logFile ) > 0;
        }
        catch ( IOException ignored ) {
            return false;
        }
    }

    public String readRecentLog( App app, int maxLines ) {
        if ( app == null || maxLines <= 0 ) {
            return "";
        }
        Path logFile = logFileFor( installer.canonicalName( app ) );
        if ( !Files.isRegularFile( logFile ) ) {
            return "";
        }
        try ( RandomAccessFile raf = new RandomAccessFile( logFile.toFile(), "r" ) ) {
            long len = raf.length();
            if ( len <= 0 ) {
                return "";
            }
            long start = Math.max( 0L, len - MAX_LOG_TAIL_BYTES );
            int toRead = (int) ( len - start );
            byte[] bytes = new byte[ toRead ];
            raf.seek( start );
            raf.readFully( bytes );

            CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput( CodingErrorAction.REPLACE )
                    .onUnmappableCharacter( CodingErrorAction.REPLACE );
            String tail = decoder.decode( ByteBuffer.wrap( bytes ) ).toString();
            String[] lines = tail.split( "\\R", -1 );
            int first = ( start > 0 && lines.length > 1 ) ? 1 : 0;
            int end = lines.length;
            while ( end > first && lines[ end - 1 ].isEmpty() ) {
                end--;
            }
            if ( end <= first ) {
                return "";
            }
            int from = Math.max( first, end - maxLines );
            StringBuilder sb = new StringBuilder();
            for ( int i = from; i < end; i++ ) {
                if ( i > from ) {
                    sb.append( '\n' );
                }
                sb.append( lines[ i ] );
            }
            return sb.toString().trim();
        }
        catch ( IOException ignored ) {
            return "";
        }
    }

    public void clearLog( App app ) {
        if ( app == null ) {
            return;
        }
        String canonical = installer.canonicalName( app );
        lastErrors.remove( canonical );
        try {
            Files.deleteIfExists( logFileFor( canonical ) );
        }
        catch ( IOException ignored ) {
        }
    }

    public void start() {
        if ( started.compareAndSet( false, true ) ) {
            Runtime.getRuntime().addShutdownHook( shutdownHook );
            activeAppProperty.addListener( ( obs, oldApp, newApp ) -> ensureRunning( newApp ) );
            ensureRunning( activeAppProperty.get() );
        }
    }

    public void ensureRunning( App app ) {
        if ( app == null ) {
            return;
        }
        String canonical = installer.canonicalName( app );
        if ( canonical.isEmpty() ) {
            return;
        }
        Path target = installer.findCustomLaunchTarget( canonical );
        if ( target == null || !Files.exists( target ) ) {
            return;
        }
        Path customDir = installer.customBridgeDir( canonical );
        boolean inAppDir = customDir != null && target.toAbsolutePath().normalize().startsWith( customDir.toAbsolutePath().normalize() );
        if ( !inAppDir ) {
            try {
                String code = Files.readString( target, StandardCharsets.UTF_8 );
                if ( !code.contains( "TYPEANDCOMMAND_AUTOLAUNCH" ) ) {
                    return;
                }
            }
            catch ( IOException e ) {
                return;
            }
        }

        Process existing = running.get( canonical );
        if ( existing != null && existing.isAlive() ) {
            return;
        }
        if ( app.isConnected() ) {
            return;
        }

        startProcess( canonical, target );
    }

    public void restart( App app ) {
        if ( app == null ) {
            return;
        }
        stop( app );
        ensureRunning( app );
    }

    public void stop( App app ) {
        if ( app == null ) {
            return;
        }
        String canonical = installer.canonicalName( app );
        for ( TypeAndCommandHub.Connection c : app.connections ) {
            try {
                c.sender.send( "SHUTDOWN" );
            }
            catch ( IOException ignored ) {
            }
            c.sender.close();
        }

        Process proc = running.remove( canonical );
        if ( proc != null && proc.isAlive() ) {
            try {
                if ( !proc.waitFor( 350, TimeUnit.MILLISECONDS ) ) {
                    proc.destroy();
                    if ( !proc.waitFor( 350, TimeUnit.MILLISECONDS ) ) {
                        proc.destroyForcibly();
                    }
                }
            }
            catch ( InterruptedException e ) {
                Thread.currentThread().interrupt();
                proc.destroyForcibly();
            }
        }
    }

    public void stopAll() {
        for ( String key : running.keySet() ) {
            Process proc = running.remove( key );
            if ( proc != null && proc.isAlive() ) {
                proc.destroyForcibly();
            }
        }
    }

    private void startProcess( String canonical, Path script ) {
        try {
            installer.ensureCoreFiles();
        }
        catch ( IOException ignored ) {
        }

        Path logFile = prepareLogFile( canonical, script );
        lastErrors.remove( canonical );

        String name = script.getFileName().toString().toLowerCase( Locale.ROOT );
        List<String> launchErrors = new ArrayList<>();
        Process proc;
        if ( name.endsWith( ".ps1" ) ) {
            proc = launchCommand( script, logFile, launchErrors, "powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", script.toAbsolutePath().toString() );
        }
        else if ( name.endsWith( ".bat" ) || name.endsWith( ".cmd" ) ) {
            proc = launchCommand( script, logFile, launchErrors, "cmd.exe", "/c", script.toAbsolutePath().toString() );
        }
        else {
            String absScript = script.toAbsolutePath().toString();
            proc = launchCommand( script, logFile, launchErrors, "pythonw", absScript );
            if ( proc == null ) {
                proc = launchCommand( script, logFile, launchErrors, "python", absScript );
            }
            if ( proc == null ) {
                proc = launchCommand( script, logFile, launchErrors, "py", absScript );
            }
        }

        if ( proc == null ) {
            String msg = launchErrors.isEmpty()
                         ? "Failed to start bridge process."
                         : "Could not launch bridge (" + String.join( "; ", launchErrors ) + "). Verify Python is installed and on PATH.";
            lastErrors.put( canonical, msg );
            appendLogLine( logFile, "LAUNCH ERROR: " + msg );
            return;
        }

        running.put( canonical, proc );
        final Process watched = proc;
        watched.onExit().thenAccept( exited -> {
        // Only record exit error if this process wasn't explicitly stopped/replaced.
        if ( !running.remove( canonical, exited ) ) {
            return;
        }
        int code = exited.exitValue();
        if ( code != 0 ) {
            String msg = "Bridge exited with code " + code + ". Check log for traceback.";
            lastErrors.put( canonical, msg );
            appendLogLine( logFile, "EXIT ERROR: " + msg );
        }
        } );
    }

    private Path prepareLogFile( String canonical, Path script ) {
        Path logFile = logFileFor( canonical );
        try {
            Files.createDirectories( logFile.getParent() );
            boolean truncate = Files.exists( logFile ) && Files.size( logFile ) > MAX_LOG_BYTES;
            String header = ( truncate ? "" : "\n" )
                            + "=== [" + LocalDateTime.now().format( LOG_TIME ) + "] Launching "
                            + script.getFileName() + " ===\n";
            if ( truncate ) {
                Files.writeString( logFile, header, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE );
            }
            else {
                Files.writeString( logFile, header, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.WRITE );
            }
        }
        catch ( IOException ignored ) {
        }
        return logFile;
    }

    private static void appendLogLine( Path logFile, String line ) {
        if ( logFile == null || line == null ) {
            return;
        }
        try {
            Files.createDirectories( logFile.getParent() );
            if ( Files.exists( logFile ) && Files.size( logFile ) > MAX_APPEND_LOG_BYTES ) {
                return;
            }
            Files.writeString( logFile, line + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.WRITE );
        }
        catch ( IOException ignored ) {
        }
    }

    private Process launchCommand( Path script, Path logFile, List<String> errors, String... command ) {
        try {
            ProcessBuilder pb = new ProcessBuilder( command );
            pb.directory( script.getParent().toFile() );
            String basePath = installer.getBaseDir().toAbsolutePath().toString();
            String scriptDir = script.getParent().toAbsolutePath().toString();
            String existing = pb.environment().get( "PYTHONPATH" );
            String pythonPath = basePath + File.pathSeparator + scriptDir
                                + ( existing != null && !existing.isEmpty() ? File.pathSeparator + existing : "" );
            pb.environment().put( "PYTHONPATH", pythonPath );
            pb.environment().put( "PYTHONUNBUFFERED", "1" );
            pb.redirectInput( ProcessBuilder.Redirect.PIPE );
            pb.redirectErrorStream( true );
            if ( logFile != null ) {
                pb.redirectOutput( ProcessBuilder.Redirect.appendTo( logFile.toFile() ) );
            }
            else {
                pb.redirectOutput( ProcessBuilder.Redirect.DISCARD );
            }
            return pb.start();
        }
        catch ( IOException e ) {
            errors.add( command[ 0 ] + ": " + e.getMessage() );
            return null;
        }
    }
}
