package github.com.mekkiseghier.TypeAndCommand.bridge;

import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.ptr.IntByReference;
import github.com.mekkiseghier.TypeAndCommand.core.App;
import javafx.application.Platform;
import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

public class TypeAndCommandHub {

    public static class Result {
        public final boolean ok;
        public final String message;

        public Result( boolean ok, String message ) {
            this.ok = ok;
            this.message = message == null ? "" : message;
        }
    }

    public interface Sender {
        void send( String text ) throws IOException;

        void close();
    }

    public static class Connection {
        public final Sender sender;
        public final long pid;
        public final String hostName;
        public final String hostVersion;
        public final long connectedAt = System.currentTimeMillis();
        public App app;

        Connection( Sender sender, long pid, String hostName, String hostVersion ) {
            this.sender = sender;
            this.pid = pid;
            this.hostName = hostName;
            this.hostVersion = hostVersion;
        }
    }

    private static class Pending {
        final Connection conn;
        final Consumer<Result> callback;

        Pending( Connection conn, Consumer<Result> callback ) {
            this.conn = conn;
            this.callback = callback;
        }
    }

    private static final int MAX_FRAME = 4_000_000;
    private static final int MAX_HELLO_LENGTH = 4096;
    private static final long RESULT_TIMEOUT_SECONDS = 10;
    public static final int DEFAULT_WS_PORT = 48613;
    private static final int WS_PORT_TRIES = 10;

    private final Function<String, App> appResolver;
    private final Path baseDir;
    private final List<Connection> open = new CopyOnWriteArrayList<>();
    private final Map<String, Pending> pending = new ConcurrentHashMap<>();
    private final AtomicLong nextId = new AtomicLong( 1 );
    private final ScheduledExecutorService timeouts = Executors.newSingleThreadScheduledExecutor( r -> {
    Thread t = new Thread( r, "typeandcommand-timeouts" );
    t.setDaemon( true );
    return t;
    } );

    private ServerSocket server;
    private WsFront wsServer;
    private volatile int wsPort;
    private String token;
    private volatile boolean running;
    private volatile Runnable onChange = () -> {
    };
    private volatile Predicate<String> connectionValidator;

    public TypeAndCommandHub( Function<String, App> appResolver, Path baseDir ) {
        this.appResolver = Objects.requireNonNull( appResolver, "appResolver" );
        this.baseDir = Objects.requireNonNull( baseDir, "baseDir" );
    }

    public synchronized void start() throws IOException {
        if ( running ) {
            return;
        }
        token = loadOrCreateToken();
        server = new ServerSocket( 0, 50, InetAddress.getByName( "127.0.0.1" ) );
        running = true;
        startWebSocket();
        writeConnectionFile( server.getLocalPort(), wsPort, token );
        Thread t = new Thread( this::acceptLoop, "typeandcommand-accept" );
        t.setDaemon( true );
        t.start();
    }

    public synchronized void stop() {
        running = false;
        timeouts.shutdownNow();
        for ( Map.Entry<String, Pending> e : pending.entrySet() ) {
            if ( pending.remove( e.getKey(), e.getValue() ) ) {
                e.getValue().callback.accept( new Result( false, "Hub stopped" ) );
            }
        }
        try {
            if ( server != null ) {
                server.close();
            }
        }
        catch ( IOException ignored ) {
        }
        for ( Connection c : open ) {
            c.sender.close();
        }
        if ( wsServer != null ) {
            try {
                wsServer.stop( 500 );
            }
            catch ( InterruptedException e ) {
                Thread.currentThread().interrupt();
            }
        }
        try {
            Files.deleteIfExists( connectionFile() );
        }
        catch ( IOException ignored ) {
        }
    }

    public void setOnChange( Runnable r ) {
        this.onChange = r == null ? () -> {
        } : r;
    }

    public void setConnectionValidator( Predicate<String> validator ) {
        this.connectionValidator = validator;
    }

    public int getWebSocketPort() {
        return wsPort;
    }

    public Path getBaseDir() {
        return baseDir;
    }

    public synchronized String getToken() {
        return token;
    }

    public void send( App app, long preferPid, String kind, String command, Consumer<Result> onResult ) {
        Connection target = pick( app, preferPid );
        if ( target == null ) {
            onResult.accept( new Result( false, "Not connected. Start the app and enable the Type & Command script in it." ) );
            return;
        }
        String id = String.valueOf( nextId.getAndIncrement() );
        pending.put( id, new Pending( target, onResult ) );
        try {
            target.sender.send( "RUN\t" + id + "\t" + kind + "\t" + command );
            timeouts.schedule( () -> {
            Pending p = pending.remove( id );
            if ( p != null ) {
                p.callback.accept( new Result( false, "No answer from the app" ) );
            }
            }, RESULT_TIMEOUT_SECONDS, TimeUnit.SECONDS );
        }
        catch ( Exception e ) {
            pending.remove( id );
            onResult.accept( new Result( false, "Could not send: " + e.getMessage() ) );
        }
    }

    private void acceptLoop() {
        while ( running ) {
            try {
                Socket s = server.accept();
                Thread t = new Thread( () -> handleClient( s ), "typeandcommand-client" );
                t.setDaemon( true );
                t.start();
            }
            catch ( IOException e ) {
                if ( !running ) {
                    break;
                }
            }
        }
    }

    private void handleClient( Socket socket ) {
        Connection conn = null;
        try {
            socket.setTcpNoDelay( true );
            socket.setSoTimeout( 5000 );
            DataInputStream in = new DataInputStream( socket.getInputStream() );
            DataOutputStream out = new DataOutputStream( socket.getOutputStream() );

            String[] hello = readFrame( in ).split( "\t", 5 );
            if ( !isValidHello( hello ) ) {
                return;
            }
            long pid = Long.parseLong( hello[ 2 ].trim() );
            String exePath = identify( pid, hello[ 3 ] );
            if ( exePath.isEmpty() ) {
                writeFrame( out, "ERROR\tTypeAndCommand could not identify the process" );
                return;
            }
            if ( connectionValidator != null && !connectionValidator.test( exePath ) ) {
                writeFrame( out, "SHUTDOWN" );
                return;
            }
            conn = new Connection( tcpSender( socket, out ), pid, hello[ 3 ], hello[ 4 ] );
            writeFrame( out, "OK" );
            socket.setSoTimeout( 0 );
            register( conn, exePath );

            while ( running ) {
                handleIncoming( conn, readFrame( in ) );
            }
        }
        catch ( Exception ignored ) {
        }
        finally {
            if ( conn != null ) {
                unregister( conn );
            }
            try {
                socket.close();
            }
            catch ( IOException ignored ) {
            }
        }
    }

    private static Sender tcpSender( Socket socket, DataOutputStream out ) {
        return new Sender() {
            @Override
            public void send( String text ) throws IOException {
                writeFrame( out, text );
            }

            @Override
            public void close() {
                try {
                    socket.close();
                }
                catch ( IOException ignored ) {
                }
            }
        };
    }

    private void startWebSocket() {
        for ( int p = DEFAULT_WS_PORT; p < DEFAULT_WS_PORT + WS_PORT_TRIES; p++ ) {
            try {
                WsFront candidate = new WsFront( p );
                candidate.setReuseAddr( true );
                candidate.start();
                wsServer = candidate;
                wsPort = p;
                return;
            }
            catch ( Exception ignored ) {
            }
        }
    }

    private static Sender wsSender( WebSocket ws ) {
        return new Sender() {
            @Override
            public void send( String text ) throws IOException {
                if ( !ws.isOpen() ) {
                    throw new IOException( "WebSocket closed" );
                }
                ws.send( text );
            }

            @Override
            public void close() {
                try {
                    ws.close();
                }
                catch ( Exception ignored ) {
                }
            }
        };
    }

    private class WsFront extends WebSocketServer {
        WsFront( int port ) {
            super( new InetSocketAddress( InetAddress.getLoopbackAddress(), port ) );
        }

        @Override
        public void onOpen( WebSocket ws, ClientHandshake hs ) {
        }

        @Override
        public void onMessage( WebSocket ws, String msg ) {
            if ( msg == null ) {
                return;
            }
            Connection c = ws.getAttachment();
            if ( c == null ) {
                synchronized ( ws ) {
                    c = ws.getAttachment();
                    if ( c != null ) {
                        handleIncoming( c, msg );
                        return;
                    }
                    if ( msg.length() > MAX_HELLO_LENGTH ) {
                        ws.close();
                        return;
                    }
                    String[] hello = msg.split( "\t", 5 );
                    if ( !isValidHello( hello ) ) {
                        ws.close();
                        return;
                    }
                    long pid;
                    try {
                        pid = Long.parseLong( hello[ 2 ].trim() );
                    }
                    catch ( NumberFormatException e ) {
                        ws.close();
                        return;
                    }
                    String exePath = identify( pid, hello[ 3 ] );
                    if ( exePath.isEmpty() ) {
                        ws.send( "ERROR\tTypeAndCommand could not identify the process" );
                        ws.close();
                        return;
                    }
                    if ( connectionValidator != null && !connectionValidator.test( exePath ) ) {
                        ws.send( "SHUTDOWN" );
                        ws.close();
                        return;
                    }
                    c = new Connection( wsSender( ws ), pid, hello[ 3 ], hello[ 4 ] );
                    ws.setAttachment( c );
                    ws.send( "OK" );
                    register( c, exePath );
                    return;
                }
            }
            handleIncoming( c, msg );
        }

        @Override
        public void onClose( WebSocket ws, int code, String reason, boolean remote ) {
            Connection c;
            synchronized ( ws ) {
                c = ws.getAttachment();
                ws.setAttachment( null );
            }
            if ( c != null ) {
                unregister( c );
            }
        }

        @Override
        public void onError( WebSocket ws, Exception ex ) {
        }

        @Override
        public void onStart() {
        }
    }

    private boolean isValidHello( String[] hello ) {
        return hello.length >= 5
               && "HELLO".equals( hello[ 0 ] )
               && token != null
               && MessageDigest.isEqual(
                token.getBytes( StandardCharsets.UTF_8 ),
                hello[ 1 ].getBytes( StandardCharsets.UTF_8 )
        );
    }

    private static String identify( long pid, String appName ) {
        return pid != 0 ? exePathOfPid( (int) pid ) : exePathOfName( appName );
    }

    private void handleIncoming( Connection conn, String msg ) {
        if ( msg != null && msg.startsWith( "KINDS\t" ) ) {
            String raw = msg.substring( "KINDS\t".length() );
            String singleKind = null;
            for ( String part : raw.split( "," ) ) {
                String k = part.trim();
                if ( !k.isEmpty() ) {
                    singleKind = k;
                    break;
                }
            }
            if ( singleKind != null && conn != null ) {
                String finalKind = singleKind;
                Platform.runLater( () -> {
                if ( conn.app != null ) {
                    conn.app.kinds.setAll( finalKind );
                }
                } );
            }
            return;
        }
        handleResult( msg );
    }

    private void handleResult( String msg ) {
        if ( msg == null ) {
            return;
        }
        String[] parts = msg.split( "\t", 4 );
        if ( parts.length >= 3 && "RESULT".equals( parts[ 0 ] ) ) {
            Pending p = pending.remove( parts[ 1 ] );
            if ( p != null ) {
                p.callback.accept( new Result( "OK".equals( parts[ 2 ] ), parts.length > 3 ? parts[ 3 ] : "" ) );
            }
        }
    }

    private void register( Connection c, String exePath ) {
        open.add( c );
        Platform.runLater( () -> {
        c.app = appResolver.apply( exePath );
        c.app.connections.add( c );
        onChange.run();
        } );
    }

    private void unregister( Connection c ) {
        open.remove( c );
        Platform.runLater( () -> {
        if ( c.app != null ) {
            c.app.connections.remove( c );
        }
        onChange.run();
        } );
        for ( Map.Entry<String, Pending> e : pending.entrySet() ) {
            if ( e.getValue().conn == c && pending.remove( e.getKey(), e.getValue() ) ) {
                e.getValue().callback.accept( new Result( false, "The app disconnected" ) );
            }
        }
    }

    private Connection pick( App app, long preferPid ) {
        if ( app == null ) {
            return null;
        }
        Connection best = null;
        for ( Connection c : app.connections ) {
            if ( preferPid != 0 && c.pid == preferPid ) {
                return c;
            }
            if ( best == null || c.connectedAt > best.connectedAt ) {
                best = c;
            }
        }
        return best;
    }

    public static String exePathOfPid( int pid ) {
        WinNT.HANDLE process = Kernel32.INSTANCE.OpenProcess( WinNT.PROCESS_QUERY_LIMITED_INFORMATION, false, pid );
        if ( process == null ) {
            return "";
        }
        try {
            char[] buffer = new char[ 1024 ];
            IntByReference size = new IntByReference( buffer.length );
            if ( Kernel32.INSTANCE.QueryFullProcessImageName( process, 0, buffer, size ) ) {
                return new String( buffer, 0, size.getValue() );
            }
        }
        finally {
            Kernel32.INSTANCE.CloseHandle( process );
        }
        return "";
    }

    public static String exePathOfName( String appName ) {
        if ( appName == null || appName.trim().isEmpty() ) {
            return "";
        }
        String wanted = "\\" + appName.trim().toLowerCase() + ".exe";
        return ProcessHandle.allProcesses()
                .map( p -> p.info().command().orElse( "" ) )
                .filter( cmd -> cmd.toLowerCase().endsWith( wanted ) )
                .findFirst()
                .orElse( "" );
    }

    private static void writeFrame( DataOutputStream out, String text ) throws IOException {
        byte[] bytes = text.getBytes( StandardCharsets.UTF_8 );
        synchronized ( out ) {
            out.writeInt( bytes.length );
            out.write( bytes );
            out.flush();
        }
    }

    private static String readFrame( DataInputStream in ) throws IOException {
        int length = in.readInt();
        if ( length < 0 || length > MAX_FRAME ) {
            throw new IOException( "Bad frame length" );
        }
        byte[] bytes = new byte[ length ];
        in.readFully( bytes );
        return new String( bytes, StandardCharsets.UTF_8 );
    }

    private static String newToken() {
        byte[] bytes = new byte[ 16 ];
        new SecureRandom().nextBytes( bytes );
        StringBuilder sb = new StringBuilder();
        for ( byte b : bytes ) {
            sb.append( String.format( "%02x", b ) );
        }
        return sb.toString();
    }

    private String loadOrCreateToken() throws IOException {
        Path file = tokenFile();
        if ( Files.exists( file ) ) {
            String existing = Files.readString( file, StandardCharsets.UTF_8 ).trim();
            if ( existing.length() >= 32 ) {
                return existing;
            }
        }
        String created = newToken();
        Files.createDirectories( file.getParent() );
        Files.writeString( file, created, StandardCharsets.UTF_8 );
        return created;
    }

    private Path tokenFile() {
        return baseDir.resolve( "token.txt" );
    }

    private Path connectionFile() {
        return baseDir.resolve( "connection.txt" );
    }

    private void writeConnectionFile( int tcpPort, int wsPort, String token ) throws IOException {
        Path file = connectionFile();
        Files.createDirectories( file.getParent() );
        Files.writeString( file, tcpPort + "\n" + token + "\n" + wsPort + "\n", StandardCharsets.UTF_8 );
    }
}
