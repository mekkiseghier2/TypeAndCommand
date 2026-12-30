package github.com.mekkiseghier.TypeAndCommand.core;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Ensures only a single Type &amp; Command instance runs per user account.
 * Uses an OS-managed {@link FileLock} so crashes never leave stale locks,
 * plus a loopback socket to bring the existing window to the front when a
 * second launch is attempted.
 */
public final class SingleInstanceGuard {
    private static final String LOCK_FILE_NAME = "app.lock";
    private static final String PORT_FILE_NAME = "instance.port";
    private static final String WAKE_MESSAGE = "SHOW";
    private static final int CONNECT_TIMEOUT_MS = 800;

    private final Path portFile;
    private FileChannel lockChannel;
    private FileLock fileLock;
    private ServerSocket wakeServer;
    private Thread wakeThread;
    private volatile Runnable onWakeRequested;
    private volatile boolean closed;

    private SingleInstanceGuard( Path portFile, FileChannel lockChannel, FileLock fileLock ) {
        this.portFile = portFile;
        this.lockChannel = lockChannel;
        this.fileLock = fileLock;
    }

    /**
     * Tries to become the sole running instance. If another instance already
     * holds the lock, signals it to show itself and returns {@code null}.
     */
    public static SingleInstanceGuard tryAcquire( Path baseDir ) {
        try {
            Files.createDirectories( baseDir );
            Path lockFile = baseDir.resolve( LOCK_FILE_NAME );
            Path portFile = baseDir.resolve( PORT_FILE_NAME );

            FileChannel channel = FileChannel.open(
                    lockFile,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.WRITE
            );
            FileLock lock;
            try {
                lock = channel.tryLock();
            }
            catch ( OverlappingFileLockException e ) {
                lock = null;
            }
            if ( lock == null ) {
                closeQuietly( channel );
                signalExistingInstance( portFile );
                return null;
            }

            SingleInstanceGuard guard = new SingleInstanceGuard( portFile, channel, lock );
            guard.startWakeServer();
            return guard;
        }
        catch ( IOException e ) {
            // If the filesystem cannot create the lock directory, allow startup rather than bricking the app.
            return new SingleInstanceGuard( baseDir.resolve( PORT_FILE_NAME ), null, null );
        }
    }

    public void setOnWakeRequested( Runnable callback ) {
        this.onWakeRequested = callback;
    }

    private void startWakeServer() {
        try {
            wakeServer = new ServerSocket( 0, 4, InetAddress.getLoopbackAddress() );
            int port = wakeServer.getLocalPort();
            Files.writeString( portFile, Integer.toString( port ), StandardCharsets.UTF_8 );
            wakeThread = new Thread( () -> {
            while ( !closed ) {
                try ( Socket client = wakeServer.accept() ) {
                    client.setSoTimeout( CONNECT_TIMEOUT_MS );
                    BufferedReader reader = new BufferedReader(
                            new InputStreamReader( client.getInputStream(), StandardCharsets.UTF_8 )
                    );
                    String line = reader.readLine();
                    if ( WAKE_MESSAGE.equals( line ) ) {
                        Runnable cb = this.onWakeRequested;
                        if ( cb != null ) {
                            cb.run();
                        }
                    }
                }
                catch ( IOException ignored ) {
                    if ( closed ) {
                        break;
                    }
                }
            }
            }, "typeandcommand-single-instance" );
            wakeThread.setDaemon( true );
            wakeThread.start();
        }
        catch ( IOException ignored ) {
            // File lock still guarantees single-instance enforcement even if loopback bind fails.
        }
    }

    private static void signalExistingInstance( Path portFile ) {
        if ( !Files.isRegularFile( portFile ) ) {
            return;
        }
        try {
            String raw = Files.readString( portFile, StandardCharsets.UTF_8 ).trim();
            int port = Integer.parseInt( raw );
            if ( port <= 0 || port > 65535 ) {
                return;
            }
            try ( Socket socket = new Socket() ) {
                socket.connect( new InetSocketAddress( InetAddress.getLoopbackAddress(), port ), CONNECT_TIMEOUT_MS );
                BufferedWriter writer = new BufferedWriter(
                        new OutputStreamWriter( socket.getOutputStream(), StandardCharsets.UTF_8 )
                );
                writer.write( WAKE_MESSAGE );
                writer.newLine();
                writer.flush();
            }
        }
        catch ( Exception ignored ) {
            // Best-effort wake signal; duplicate instance will still exit.
        }
    }

    public synchronized void release() {
        if ( closed ) {
            return;
        }
        closed = true;
        if ( wakeServer != null ) {
            try {
                wakeServer.close();
            }
            catch ( IOException ignored ) {
            }
            wakeServer = null;
        }
        try {
            Files.deleteIfExists( portFile );
        }
        catch ( IOException ignored ) {
        }
        if ( fileLock != null ) {
            try {
                fileLock.release();
            }
            catch ( IOException ignored ) {
            }
            fileLock = null;
        }
        closeQuietly( lockChannel );
        lockChannel = null;
    }

    private static void closeQuietly( FileChannel channel ) {
        if ( channel != null ) {
            try {
                channel.close();
            }
            catch ( IOException ignored ) {
            }
        }
    }
}
