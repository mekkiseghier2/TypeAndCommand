package github.com.mekkiseghier.TypeAndCommand.bridge;

import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Manages live TCP bridge sessions for external Shell/CLI and HTTP/REST recipes.
 */
public final class LocalBridgeManager {

    private static final int MAX_CLI_OUTPUT_CHARS = 64 * 1024;
    private static final long CLI_TIMEOUT_SECONDS = 30;

    private final Path baseDir;
    private final ScheduledExecutorService poller = Executors.newSingleThreadScheduledExecutor( r -> {
    Thread t = new Thread( r, "typeandcommand-local-bridges" );
    t.setDaemon( true );
    return t;
    } );
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout( Duration.ofSeconds( 4 ) )
            .build();
    private final Map<String, BridgeSession> active = new ConcurrentHashMap<>();
    private volatile boolean started = false;

    public LocalBridgeManager( Path baseDir ) {
        this.baseDir = Objects.requireNonNull( baseDir, "baseDir" );
    }

    public synchronized void start() {
        if ( started ) {
            return;
        }
        started = true;
        poller.scheduleWithFixedDelay( this::syncSafe, 0, 2, TimeUnit.SECONDS );
    }

    public void sync() {
        if ( !poller.isShutdown() ) {
            poller.execute( this::syncSafe );
        }
    }

    public synchronized void stopAll() {
        started = false;
        poller.shutdownNow();
        for ( String key : active.keySet() ) {
            BridgeSession removed = active.remove( key );
            if ( removed != null ) {
                removed.stop();
            }
        }
    }

    private void syncSafe() {
        try {
            List<CustomBridgeRecipe> recipes = CustomBridgeRecipe.loadAll( baseDir );
            Set<String> wanted = new HashSet<>();

            for ( CustomBridgeRecipe recipe : recipes ) {
                if ( !recipe.enabled ) {
                    continue;
                }
                String key = recipe.appName.toLowerCase();
                if ( TypeAndCommandHub.exePathOfName( key ).isEmpty() ) {
                    continue;
                }
                wanted.add( key );
                BridgeSession existing = active.get( key );
                if ( existing == null || !existing.isAlive() ) {
                    BridgeSession session = new BridgeSession( recipe, baseDir, http );
                    active.put( key, session );
                    session.start();
                }
                else {
                    existing.recipe = recipe;
                }
            }

            for ( Map.Entry<String, BridgeSession> entry : active.entrySet() ) {
                if ( !wanted.contains( entry.getKey() ) ) {
                    BridgeSession removed = active.remove( entry.getKey() );
                    if ( removed != null ) {
                        removed.stop();
                    }
                }
            }
        }
        catch ( Throwable ignored ) {
        }
    }

    private static final class BridgeSession {
        volatile CustomBridgeRecipe recipe;
        private final Path baseDir;
        private final HttpClient http;
        private volatile boolean running = true;
        private volatile Socket socket;
        private Thread thread;

        BridgeSession( CustomBridgeRecipe recipe, Path baseDir, HttpClient http ) {
            this.recipe = recipe;
            this.baseDir = baseDir;
            this.http = http;
        }

        void start() {
            thread = new Thread( this::runLoop, "cb-local-" + recipe.appName );
            thread.setDaemon( true );
            thread.start();
        }

        void stop() {
            running = false;
            closeSocket();
        }

        boolean isAlive() {
            return running && thread != null && thread.isAlive();
        }

        private void closeSocket() {
            Socket s = socket;
            socket = null;
            if ( s != null ) {
                try {
                    s.close();
                }
                catch ( IOException ignored ) {
                }
            }
        }

        private void runLoop() {
            try {
                Path connFile = baseDir.resolve( "connection.txt" );
                if ( !Files.exists( connFile ) ) {
                    return;
                }
                List<String> lines = Files.readAllLines( connFile, StandardCharsets.UTF_8 );
                if ( lines.size() < 2 ) {
                    return;
                }
                int port = Integer.parseInt( lines.get( 0 ).trim() );
                String token = lines.get( 1 ).trim();

                Socket s = new Socket( "127.0.0.1", port );
                s.setTcpNoDelay( true );
                s.setSoTimeout( 5000 );
                this.socket = s;

                DataInputStream in = new DataInputStream( s.getInputStream() );
                DataOutputStream out = new DataOutputStream( s.getOutputStream() );

                writeFrame( out, "HELLO\t" + token + "\t0\t" + recipe.appName + "\t1.0" );
                if ( !"OK".equals( readFrame( in ) ) ) {
                    return;
                }
                s.setSoTimeout( 0 );

                while ( running ) {
                    String msg = readFrame( in );
                    String[] parts = msg.split( "\t", 4 );
                    if ( parts.length == 4 && "RUN".equals( parts[ 0 ] ) ) {
                        String id = parts[ 1 ];
                        String kind = parts[ 2 ];
                        String cmd = parts[ 3 ];
                        Thread worker = new Thread( () -> executeAndReply( out, id, kind, cmd ), "cb-exec-" + id );
                        worker.setDaemon( true );
                        worker.start();
                    }
                }
            }
            catch ( Exception ignored ) {
            }
            finally {
                running = false;
                closeSocket();
            }
        }

        private void executeAndReply( DataOutputStream out, String id, String kind, String cmd ) {
            try {
                CustomBridgeRecipe current = this.recipe;
                String output = current.mode == CustomBridgeRecipe.Mode.HTTP_REST
                                ? runHttp( current, cmd )
                                : runShell( current, cmd );
                String clean = output.replace( '\r', ' ' ).replace( '\n', ' ' ).trim();
                writeFrame( out, "RESULT\t" + id + "\tOK\t" + ( clean.isEmpty() ? "OK" : clean ) );
            }
            catch ( Exception e ) {
                String err = ( e.getMessage() == null ? e.toString() : e.getMessage() )
                        .replace( '\r', ' ' ).replace( '\n', ' ' );
                try {
                    writeFrame( out, "RESULT\t" + id + "\tERROR\t" + err );
                }
                catch ( IOException ignored ) {
                }
            }
        }

        private static String runShell( CustomBridgeRecipe r, String cmd ) throws IOException, InterruptedException {
            String runner = ( r.shellRunner == null || r.shellRunner.trim().isEmpty() ) ? "cmd" : r.shellRunner.trim();
            String template = ( r.shellArgTemplate == null || r.shellArgTemplate.trim().isEmpty() ) ? "{cmd}" : r.shellArgTemplate;
            String expanded = template.contains( "{cmd}" ) ? template.replace( "{cmd}", cmd ) : template + " " + cmd;

            ProcessBuilder pb;
            if ( "cmd".equalsIgnoreCase( runner ) || "cmd.exe".equalsIgnoreCase( runner ) ) {
                pb = new ProcessBuilder( "cmd.exe", "/c", expanded );
            }
            else if ( "powershell".equalsIgnoreCase( runner ) || "powershell.exe".equalsIgnoreCase( runner ) ) {
                pb = new ProcessBuilder( "powershell.exe", "-NoProfile", "-Command", expanded );
            }
            else {
                pb = new ProcessBuilder( runner, expanded );
            }
            pb.redirectErrorStream( true );
            Process p = pb.start();
            StringBuilder sb = new StringBuilder();
            AtomicBoolean truncated = new AtomicBoolean( false );
            Thread reader = new Thread( () -> {
            try ( BufferedReader br = new BufferedReader( new InputStreamReader( p.getInputStream(), StandardCharsets.UTF_8 ) ) ) {
                char[] buf = new char[ 4096 ];
                int n;
                while ( ( n = br.read( buf ) ) != -1 ) {
                    synchronized ( sb ) {
                        if ( sb.length() < MAX_CLI_OUTPUT_CHARS ) {
                            int take = Math.min( n, MAX_CLI_OUTPUT_CHARS - sb.length() );
                            sb.append( buf, 0, take );
                            if ( take < n && truncated.compareAndSet( false, true ) ) {
                                sb.append( " ... [output truncated]" );
                            }
                        }
                        else if ( truncated.compareAndSet( false, true ) ) {
                            sb.append( " ... [output truncated]" );
                        }
                    }
                }
            }
            catch ( IOException ignored ) {
            }
            }, "typeandcommand-cli-drain" );
            reader.setDaemon( true );
            reader.start();

            if ( !p.waitFor( CLI_TIMEOUT_SECONDS, TimeUnit.SECONDS ) ) {
                p.destroyForcibly();
                reader.join( 1000 );
                throw new IOException( "Command timed out after " + CLI_TIMEOUT_SECONDS + "s" );
            }
            reader.join( 2000 );
            String output;
            synchronized ( sb ) {
                output = sb.toString().replaceAll( "\\s+", " " ).trim();
            }
            int exit = p.exitValue();
            if ( exit != 0 ) {
                throw new IOException( "Exit " + exit + ( output.isEmpty() ? "" : ": " + output ) );
            }
            return output;
        }

        private String runHttp( CustomBridgeRecipe r, String cmd ) throws IOException, InterruptedException {
            String raw = cmd == null ? "" : cmd.trim();
            String pathPart = raw;
            String body = "";
            int pipe = raw.indexOf( '|' );
            if ( pipe >= 0 ) {
                pathPart = raw.substring( 0, pipe ).trim();
                body = raw.substring( pipe + 1 );
            }

            String url;
            if ( pathPart.startsWith( "http://" ) || pathPart.startsWith( "https://" ) ) {
                url = pathPart;
            }
            else {
                String base = r.httpBaseUrl == null ? "http://127.0.0.1:8080" : r.httpBaseUrl.trim();
                if ( base.endsWith( "/" ) && pathPart.startsWith( "/" ) ) {
                    url = base + pathPart.substring( 1 );
                }
                else if ( !base.endsWith( "/" ) && !pathPart.startsWith( "/" ) && !pathPart.isEmpty() ) {
                    url = base + "/" + pathPart;
                }
                else {
                    url = base + pathPart;
                }
            }

            HttpRequest.Builder req = HttpRequest.newBuilder()
                    .uri( URI.create( url ) )
                    .timeout( Duration.ofSeconds( 8 ) );

            if ( "GET".equalsIgnoreCase( r.httpMethod ) ) {
                req.GET();
            }
            else {
                if ( body.trim().startsWith( "{" ) ) {
                    req.header( "Content-Type", "application/json" );
                }
                req.POST( HttpRequest.BodyPublishers.ofString( body, StandardCharsets.UTF_8 ) );
            }

            HttpResponse<String> resp = http.send( req.build(), HttpResponse.BodyHandlers.ofString( StandardCharsets.UTF_8 ) );
            if ( resp.statusCode() < 200 || resp.statusCode() >= 300 ) {
                throw new IOException( "HTTP " + resp.statusCode() + ": " + resp.body() );
            }
            return resp.body() == null ? "OK" : resp.body();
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
            int len = in.readInt();
            if ( len < 0 || len > 1_000_000 ) {
                throw new IOException( "Invalid frame length" );
            }
            byte[] buf = new byte[ len ];
            in.readFully( buf );
            return new String( buf, StandardCharsets.UTF_8 );
        }
    }
}
