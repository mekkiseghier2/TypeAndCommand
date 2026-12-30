package github.com.mekkiseghier.TypeAndCommand.bridge;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Stores no-code external bridge configurations (Shell/CLI or HTTP/REST) in ~/.typeandcommand/recipes/.
 */
public class CustomBridgeRecipe {

    public enum Mode {
        SHELL_CLI( "Shell / CLI Command" ),
        HTTP_REST( "Local HTTP / REST API" );

        public final String label;

        Mode( String label ) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public String appName = "";
    public Mode mode = Mode.SHELL_CLI;
    public boolean enabled = true;

    public String shellRunner = "cmd";
    public String shellArgTemplate = "{cmd}";

    public String httpBaseUrl = "http://127.0.0.1:8080";
    public String httpMethod = "POST";

    public List<String> kinds = new ArrayList<>( List.of( "command" ) );

    public static Path recipesDir( Path baseDir ) {
        return baseDir.resolve( "recipes" );
    }

    public Path recipeFile( Path baseDir ) {
        return recipesDir( baseDir ).resolve( safeFileName( appName ) + ".properties" );
    }

    private static String safeFileName( String name ) {
        return ( name == null ? "custom" : name ).trim().toLowerCase().replaceAll( "[^a-z0-9._-]+", "_" );
    }

    public List<String> effectiveKinds() {
        if ( kinds != null ) {
            for ( String k : kinds ) {
                if ( k != null && !k.trim().isEmpty() ) {
                    return List.of( k.trim() );
                }
            }
        }
        return List.of( mode == Mode.HTTP_REST ? "http" : "command" );
    }

    public void save( Path baseDir ) throws IOException {
        Files.createDirectories( recipesDir( baseDir ) );
        Properties p = new Properties();
        p.setProperty( "appName", appName.trim().toLowerCase() );
        p.setProperty( "mode", mode.name() );
        p.setProperty( "enabled", String.valueOf( enabled ) );
        p.setProperty( "shellRunner", shellRunner == null ? "cmd" : shellRunner );
        p.setProperty( "shellArgTemplate", shellArgTemplate == null ? "{cmd}" : shellArgTemplate );
        p.setProperty( "httpBaseUrl", httpBaseUrl == null ? "" : httpBaseUrl );
        p.setProperty( "httpMethod", httpMethod == null ? "POST" : httpMethod );
        p.setProperty( "kinds", String.join( ",", effectiveKinds() ) );

        try ( Writer w = Files.newBufferedWriter( recipeFile( baseDir ), StandardCharsets.UTF_8 ) ) {
            p.store( w, "TypeAndCommand External Bridge Recipe" );
        }
    }

    public static void delete( Path baseDir, String appName ) throws IOException {
        if ( baseDir == null || appName == null || appName.trim().isEmpty() ) {
            return;
        }
        Files.deleteIfExists( recipesDir( baseDir ).resolve( safeFileName( appName ) + ".properties" ) );
    }

    public static CustomBridgeRecipe find( Path baseDir, String appName ) {
        if ( baseDir == null || appName == null || appName.trim().isEmpty() ) {
            return null;
        }
        String canonical = appName.trim().toLowerCase();
        Path file = recipesDir( baseDir ).resolve( safeFileName( canonical ) + ".properties" );
        if ( Files.exists( file ) ) {
            return load( file );
        }
        for ( CustomBridgeRecipe r : loadAll( baseDir ) ) {
            if ( r.appName.equalsIgnoreCase( canonical ) ) {
                return r;
            }
        }
        return null;
    }

    public static List<CustomBridgeRecipe> loadAll( Path baseDir ) {
        if ( baseDir == null ) {
            return Collections.emptyList();
        }
        Path dir = recipesDir( baseDir );
        if ( !Files.isDirectory( dir ) ) {
            return Collections.emptyList();
        }
        List<CustomBridgeRecipe> list = new ArrayList<>();
        try ( Stream<Path> s = Files.list( dir ) ) {
            for ( Path p : s.filter( f -> f.getFileName().toString().endsWith( ".properties" ) ).collect( Collectors.toList() ) ) {
                CustomBridgeRecipe r = load( p );
                if ( r != null ) {
                    list.add( r );
                }
            }
        }
        catch ( IOException ignored ) {
        }
        return list;
    }

    private static CustomBridgeRecipe load( Path file ) {
        Properties p = new Properties();
        try ( Reader reader = Files.newBufferedReader( file, StandardCharsets.UTF_8 ) ) {
            p.load( reader );
        }
        catch ( IOException e ) {
            return null;
        }
        CustomBridgeRecipe r = new CustomBridgeRecipe();
        r.appName = p.getProperty( "appName", "" ).trim().toLowerCase();
        if ( r.appName.isEmpty() ) {
            return null;
        }
        try {
            r.mode = Mode.valueOf( p.getProperty( "mode", Mode.SHELL_CLI.name() ) );
        }
        catch ( IllegalArgumentException ignored ) {
        }
        r.enabled = Boolean.parseBoolean( p.getProperty( "enabled", "true" ) );
        r.shellRunner = p.getProperty( "shellRunner", "cmd" );
        r.shellArgTemplate = p.getProperty( "shellArgTemplate", "{cmd}" );
        r.httpBaseUrl = p.getProperty( "httpBaseUrl", "http://127.0.0.1:8080" );
        r.httpMethod = p.getProperty( "httpMethod", "POST" );
        String kindsRaw = p.getProperty( "kinds", "" );
        if ( !kindsRaw.trim().isEmpty() ) {
            Arrays.stream( kindsRaw.split( "," ) )
                    .map( String::trim )
                    .filter( s -> !s.isEmpty() )
                    .findFirst()
                    .ifPresent( first -> r.kinds = new ArrayList<>( List.of( first ) ) );
        }
        return r;
    }
}
