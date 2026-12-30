package github.com.mekkiseghier.TypeAndCommand.bridge;

import github.com.mekkiseghier.TypeAndCommand.core.App;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Instance service that installs, detects, and removes built-in and custom AI bridges.
 */
public final class TypeAndCommandInstaller {

    private static final String MARKER_START = "# >>> TYPEANDCOMMAND BRIDGE START >>>";
    private static final String MARKER_END = "# <<< TYPEANDCOMMAND BRIDGE END <<<";

    public static class InstallResult {
        public final boolean ok;
        public final String message;
        public final Path targetPath;

        public InstallResult( boolean ok, String message, Path targetPath ) {
            this.ok = ok;
            this.message = message;
            this.targetPath = targetPath;
        }
    }

    private final Path baseDir;
    private final BridgeRegistry registry;
    private CustomBridgeRunner customBridgeRunner;

    public TypeAndCommandInstaller( Path baseDir, BridgeRegistry registry ) {
        this.baseDir = Objects.requireNonNull( baseDir, "baseDir" );
        this.registry = Objects.requireNonNull( registry, "registry" );
    }

    public void setCustomBridgeRunner( CustomBridgeRunner customBridgeRunner ) {
        this.customBridgeRunner = customBridgeRunner;
    }

    public Path getBaseDir() {
        return baseDir;
    }

    public BridgeRegistry getRegistry() {
        return registry;
    }

    public Path sharedPythonClientPath() {
        return baseDir.resolve( "typeandcommand_tcp_client.py" );
    }

    public void ensureCoreFiles() throws IOException {
        Files.createDirectories( baseDir );
        String clientCode = readResource( "/bridges/typeandcommand_tcp_client.py" );
        Files.writeString( sharedPythonClientPath(), clientCode, StandardCharsets.UTF_8 );
    }

    public String canonicalName( App app ) {
        return app == null ? "" : registry.canonicalName( app.getName() );
    }

    public String canonicalName( String rawName ) {
        return registry.canonicalName( rawName );
    }

    public boolean requiresProjectFolder( App app ) {
        BridgeRegistry.BridgeSpec spec = registry.find( canonicalName( app ) );
        return spec != null && spec.projectBased;
    }

    public boolean isSupported( App app ) {
        return registry.find( canonicalName( app ) ) != null;
    }

    public boolean hasBridge( App app ) {
        return app != null && ( app.isConnected() || isInstalled( app ) || isCustomBridgeInstalled( app ) );
    }

    public boolean isDirectZBrushBridge( App app ) {
        return isZBrushApp( app ) && isInstalled( app );
    }

    public static boolean isZBrushApp( App app ) {
        return app != null && app.getName().trim().toLowerCase( Locale.ROOT ).startsWith( "zbrush" );
    }

    public boolean isInstalled( App app ) {
        BridgeRegistry.BridgeSpec spec = registry.find( canonicalName( app ) );
        if ( app == null || spec == null ) {
            return false;
        }
        try {
            if ( spec.mode == BridgeRegistry.Mode.ZBRUSH_FILE ) {
                return findZBrushMacroFile( app ) != null;
            }
            if ( spec.projectBased ) {
                for ( Path dir : loadProjectFolders( app, spec.id ) ) {
                    if ( isInstalledInProject( spec.id, dir ) ) {
                        return true;
                    }
                }
                return false;
            }
            List<Path> targets = spec.targetResolver.resolve( app );
            for ( Path target : targets ) {
                if ( !Files.exists( target ) ) {
                    continue;
                }
                if ( spec.mode == BridgeRegistry.Mode.APPEND ) {
                    String content = Files.readString( target, StandardCharsets.UTF_8 );
                    if ( content.contains( MARKER_START ) ) {
                        return true;
                    }
                }
                else {
                    return true;
                }
            }
        }
        catch ( IOException ignored ) {
        }
        return false;
    }

    public InstallResult install( App app ) {
        BridgeRegistry.BridgeSpec spec = registry.find( canonicalName( app ) );
        if ( app == null || spec == null ) {
            return new InstallResult( false, "Automatic install is not available for this app. Use AI Custom Bridge.", null );
        }
        if ( spec.projectBased ) {
            return new InstallResult( false, "Select a project folder to install the bridge.", null );
        }
        try {
            ensureCoreFiles();
            if ( spec.mode == BridgeRegistry.Mode.ZBRUSH_FILE ) {
                return installZBrush( app );
            }
            if ( spec.mode == BridgeRegistry.Mode.JETBRAINS_JAR ) {
                return installJetBrains( app, spec );
            }
            List<Path> targets = spec.targetResolver.resolve( app );
            if ( targets.isEmpty() ) {
                return new InstallResult( false, "Could not locate config folder for " + app.getName() + ". Launch it once first.", null );
            }

            Path lastWritten = null;
            for ( Path primaryTarget : targets ) {
                Path targetDir = primaryTarget.getParent();
                Files.createDirectories( targetDir );
                if ( spec.mode == BridgeRegistry.Mode.APPEND ) {
                    String hookPath = spec.files.keySet().iterator().next();
                    appendBlock( primaryTarget, readResource( "/bridges/" + hookPath ) );
                }
                else {
                    for ( Map.Entry<String, String> entry : spec.files.entrySet() ) {
                        String content = readResource( "/bridges/" + entry.getKey() );
                        if ( entry.getKey().endsWith( "extension.js" ) ) {
                            content = content.replace( "{{APP_NAME}}", spec.id );
                        }
                        Path out = targetDir.resolve( entry.getValue() );
                        Files.createDirectories( out.getParent() );
                        Files.writeString( out, content, StandardCharsets.UTF_8 );
                    }
                }
                lastWritten = primaryTarget;
            }
            return new InstallResult( true, "Bridge installed. Restart " + app.getName() + " to connect.", lastWritten );
        }
        catch ( IOException e ) {
            return new InstallResult( false, "Install failed: " + e.getMessage(), null );
        }
    }

    public InstallResult installInProject( App app, Path projectDir ) {
        BridgeRegistry.BridgeSpec spec = registry.find( canonicalName( app ) );
        if ( app == null || projectDir == null || spec == null || !spec.projectBased ) {
            return new InstallResult( false, "This app does not use project-folder bridges.", null );
        }
        try {
            ensureCoreFiles();
            Path normalized = projectDir.toAbsolutePath().normalize();
            Path target;
            if ( "unity".equals( spec.id ) ) {
                target = normalized.resolve( "Assets" ).resolve( "Editor" ).resolve( "TypeAndCommandBridge.cs" );
                Files.createDirectories( target.getParent() );
                Files.writeString( target, readResource( "/bridges/unity/TypeAndCommandBridge.cs" ), StandardCharsets.UTF_8 );
            }
            else {
                target = normalized.resolve( "Content" ).resolve( "Python" ).resolve( "init_unreal.py" );
                Files.createDirectories( target.getParent() );
                appendBlock( target, readResource( "/bridges/unrealeditor/init_unreal_hook.py" ) );
            }
            app.markProjectInstalled( normalized );
            recordProjectFolder( canonicalName( app ), normalized );
            return new InstallResult( true, "Bridge installed in " + normalized.getFileName() + ". Restart or focus " + app.getName() + ".", target );
        }
        catch ( IOException e ) {
            return new InstallResult( false, "Project install failed: " + e.getMessage(), null );
        }
    }

    public InstallResult uninstall( App app ) {
        BridgeRegistry.BridgeSpec spec = registry.find( canonicalName( app ) );
        if ( app == null || spec == null ) {
            return new InstallResult( false, "Nothing to uninstall.", null );
        }
        try {
            if ( spec.mode == BridgeRegistry.Mode.ZBRUSH_FILE ) {
                return uninstallZBrush( app );
            }
            if ( spec.projectBased ) {
                for ( Path dir : loadProjectFolders( app, spec.id ) ) {
                    if ( "unity".equals( spec.id ) ) {
                        Path cs = dir.resolve( "Assets" ).resolve( "Editor" ).resolve( "TypeAndCommandBridge.cs" );
                        Files.deleteIfExists( cs );
                        Files.deleteIfExists( cs.resolveSibling( "TypeAndCommandBridge.cs.meta" ) );
                    }
                    else {
                        Path py = dir.resolve( "Content" ).resolve( "Python" ).resolve( "init_unreal.py" );
                        if ( Files.exists( py ) ) {
                            removeBlock( py );
                        }
                    }
                }
                app.clearProjectFolders();
                clearRecordedProjectFolders( spec.id );
                return new InstallResult( true, "Bridge removed for " + app.getName() + ".", null );
            }

            List<Path> targets = spec.targetResolver.resolve( app );
            for ( Path primaryTarget : targets ) {
                if ( !Files.exists( primaryTarget ) ) {
                    continue;
                }
                if ( spec.mode == BridgeRegistry.Mode.APPEND ) {
                    removeBlock( primaryTarget );
                }
                else if ( spec.mode == BridgeRegistry.Mode.JETBRAINS_JAR ) {
                    Path pluginRoot = primaryTarget.getParent().getParent();
                    try {
                        deleteRecursively( pluginRoot );
                    }
                    catch ( IOException e ) {
                        return new InstallResult(
                                false,
                                "Close " + app.getName() + " first so its bridge JAR can be removed, then click Uninstall again.",
                                primaryTarget
                        );
                    }
                    try {
                        deleteRecursively( pluginRoot.resolveSibling( "crownboard-bridge" ) );
                    }
                    catch ( IOException ignored ) {
                    }
                    if ( Files.exists( primaryTarget ) ) {
                        return new InstallResult(
                                false,
                                "Close " + app.getName() + " first so its bridge JAR can be removed, then click Uninstall again.",
                                primaryTarget
                        );
                    }
                }
                else if ( spec.deleteFolderOnUninstall ) {
                    deleteRecursively( primaryTarget.getParent() );
                }
                else if ( "krita".equals( spec.id ) ) {
                    Files.deleteIfExists( primaryTarget );
                    deleteRecursively( primaryTarget.resolveSibling( "typeandcommand_bridge" ) );
                }
                else {
                    Path targetDir = primaryTarget.getParent();
                    for ( String rel : spec.files.values() ) {
                        Files.deleteIfExists( targetDir.resolve( rel ) );
                    }
                }
            }
            return new InstallResult( true, "Bridge removed for " + app.getName() + ".", null );
        }
        catch ( IOException e ) {
            return new InstallResult( false, "Uninstall failed: " + e.getMessage(), null );
        }
    }

    // ------------------------------------------------------------------ ZBrush

    private InstallResult installZBrush( App app ) throws IOException {
        Path zbDir = ( app.path != null && !app.path.isEmpty() ) ? Paths.get( app.path ).getParent() : null;
        String macroTpl = readResource( "/bridges/zbrush/TypeAndCommandExec.txt" );
        String macroCode = macroTpl
                .replace( "{{ZSCRIPT_FILE}}", baseDir.resolve( "zbrush_run.txt" ).toString().replace( '\\', '/' ) );

        Path zbDataFolder = findNewestZBrushDataFolder();
        LinkedHashSet<Path> macroRoots = new LinkedHashSet<>();
        if ( zbDataFolder != null ) {
            macroRoots.add( zbDataFolder );
        }
        if ( zbDir != null ) {
            macroRoots.add( zbDir );
        }
        LinkedHashSet<Path> macroTargets = new LinkedHashSet<>();
        for ( Path macroRoot : macroRoots ) {
            macroTargets.add( zBrushMacroPath( macroRoot ) );
        }
        if ( macroTargets.isEmpty() ) {
            macroTargets.add( resolveWritableZBrushMacroTarget( null ) );
        }

        for ( Path macroRoot : macroRoots ) {
            Path legacyMacro = zBrushLegacyMacroPath( macroRoot );
            Files.deleteIfExists( legacyMacro );
            Files.deleteIfExists( legacyMacro.resolveSibling( "TypeAndCommandExec.zsc" ) );
        }
        for ( Path macroTarget : macroTargets ) {
            Files.createDirectories( macroTarget.getParent() );
            Files.deleteIfExists( macroTarget.resolveSibling( "TypeAndCommandExec.zsc" ) );
            Files.deleteIfExists( macroTarget.resolveSibling( "TypeAndCommandMacro.txt" ) );
            Files.deleteIfExists( macroTarget.resolveSibling( "TypeAndCommandMacro.zsc" ) );
            Files.writeString( macroTarget, macroCode, StandardCharsets.UTF_8 );
        }
        Files.deleteIfExists( baseDir.resolve( "zbrush_cmd.txt" ) );
        Files.deleteIfExists( baseDir.resolve( "zbrush_val.txt" ) );

        if ( customBridgeRunner != null ) {
            customBridgeRunner.stop( app );
        }
        Files.deleteIfExists( baseDir.resolve( "custom_bridges" ).resolve( "typeandcommand_zbrush_bridge.py" ) );
        Path macroTarget = macroTargets.iterator().next();
        String locations = String.join( ", ", macroTargets.stream().map( p -> p.getParent().toString() ).toList() );
        return new InstallResult(
                true,
                "ZBrush bridge installed (no Python needed) in " + locations
                + ". In ZBrush: Macro -> Reload All Macros, then open the TypeAndCommand category in the Macro palette. Ctrl+Alt+Click TypeAndCommandExec -> press Shift+F12 -> Preferences -> Hotkeys -> Store (one-time).",
                macroTarget
        );
    }

    private InstallResult uninstallZBrush( App app ) throws IOException {
        if ( customBridgeRunner != null ) {
            customBridgeRunner.stop( app );
        }
        Files.deleteIfExists( baseDir.resolve( "custom_bridges" ).resolve( "typeandcommand_zbrush_bridge.py" ) );
        Files.deleteIfExists( baseDir.resolve( "zbrush_cmd.txt" ) );
        Files.deleteIfExists( baseDir.resolve( "zbrush_val.txt" ) );
        Files.deleteIfExists( baseDir.resolve( "zbrush_run.txt" ) );
        LinkedHashSet<Path> macros = new LinkedHashSet<>();
        Path newestZbData = findNewestZBrushDataFolder();
        if ( newestZbData != null ) {
            macros.add( zBrushMacroPath( newestZbData ) );
            macros.add( zBrushLegacyMacroPath( newestZbData ) );
        }
        Path zbDir = app != null && app.path != null && !app.path.isEmpty() ? Paths.get( app.path ).getParent() : null;
        if ( zbDir != null ) {
            macros.add( zBrushMacroPath( zbDir ) );
            macros.add( zBrushLegacyMacroPath( zbDir ) );
        }
        for ( Path macro : macros ) {
            Files.deleteIfExists( macro );
            Files.deleteIfExists( macro.resolveSibling( "TypeAndCommandExec.zsc" ) );
            Files.deleteIfExists( macro.resolveSibling( "TypeAndCommandMacro.txt" ) );
            Files.deleteIfExists( macro.resolveSibling( "TypeAndCommandMacro.zsc" ) );
        }
        return new InstallResult( true, "ZBrush bridge removed.", null );
    }

    private Path resolveWritableZBrushMacroTarget( Path zbDir ) {
        Path newestZbData = findNewestZBrushDataFolder();
        if ( newestZbData != null ) {
            return zBrushMacroPath( newestZbData );
        }
        if ( zbDir != null ) {
            Path primary = zBrushMacroPath( zbDir );
            try {
                Files.createDirectories( primary.getParent() );
                if ( Files.isWritable( primary.getParent() ) ) {
                    return primary;
                }
            }
            catch ( IOException ignored ) {
            }
        }
        return zbDir != null
               ? zBrushMacroPath( zbDir )
               : baseDir.resolve( "TypeAndCommandExec.txt" );
    }

    public static Path findZBrushMacroFile( App app ) {
        Path newestZbData = findNewestZBrushDataFolder();
        if ( newestZbData != null ) {
            for ( Path candidate : List.of( zBrushMacroPath( newestZbData ), zBrushLegacyMacroPath( newestZbData ) ) ) {
                if ( Files.exists( candidate ) ) {
                    return candidate;
                }
            }
        }
        if ( app != null && app.path != null && !app.path.isEmpty() ) {
            Path zbDir = Paths.get( app.path ).getParent();
            if ( zbDir != null ) {
                for ( Path candidate : List.of( zBrushMacroPath( zbDir ), zBrushLegacyMacroPath( zbDir ) ) ) {
                    if ( Files.exists( candidate ) ) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    private static Path zBrushMacroPath( Path zbData ) {
        return zbData.resolve( "ZStartup" ).resolve( "Macros" ).resolve( "TypeAndCommand" ).resolve( "TypeAndCommandExec.txt" );
    }

    private static Path zBrushLegacyMacroPath( Path zbData ) {
        return zbData.resolve( "ZStartup" ).resolve( "Macros" ).resolve( "TypeAndCommandExec.txt" );
    }

    private static Path findNewestZBrushDataFolder() {
        Path pubDocs = Paths.get( System.getenv( "PUBLIC" ) != null ? System.getenv( "PUBLIC" ) : "C:\\Users\\Public", "Documents" );
        if ( !Files.isDirectory( pubDocs ) ) {
            return null;
        }
        try ( Stream<Path> s = Files.list( pubDocs ) ) {
            return s.filter( p -> Files.isDirectory( p )
                            && p.getFileName().toString().toLowerCase( Locale.ROOT ).startsWith( "zbrushdata" ) )
                    .sorted( Comparator.comparing( p -> p.getFileName().toString().toLowerCase( Locale.ROOT ), Comparator.reverseOrder() ) )
                    .findFirst()
                    .orElse( null );
        }
        catch ( IOException ignored ) {
            return null;
        }
    }

    // ------------------------------------------------------------------ JetBrains

    private InstallResult installJetBrains( App app, BridgeRegistry.BridgeSpec spec ) throws IOException {
        List<Path> targets = spec.targetResolver.resolve( app );
        if ( targets.isEmpty() ) {
            return new InstallResult( false, "No JetBrains config directory found. Launch the IDE once first.", null );
        }

        byte[] precompiledJar = null;
        try ( InputStream is = TypeAndCommandInstaller.class.getResourceAsStream( "/bridges/jetbrains/typeandcommand-bridge.jar" ) ) {
            if ( is != null ) {
                precompiledJar = is.readAllBytes();
            }
        }
        if ( precompiledJar != null && precompiledJar.length > 0 ) {
            return writeStampedJetBrainsJar( app, spec, targets, precompiledJar );
        }

        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if ( compiler == null ) {
            return new InstallResult( false, "Pre-compiled JetBrains bridge JAR missing and JDK compiler unavailable.", null );
        }

        Path tmp = Files.createTempDirectory( "tc-jb-" );
        try {
            Path srcDir = tmp.resolve( "src" );
            Path outDir = tmp.resolve( "out" );
            Files.createDirectories( srcDir.resolve( "com/intellij/ide" ) );
            Files.createDirectories( srcDir.resolve( "com/mekkiseghier/typeandcommand/jetbrains" ) );
            Files.createDirectories( outDir );

            Path stubJava = srcDir.resolve( "com/intellij/ide/AppLifecycleListener.java" );
            Path bridgeJava = srcDir.resolve( "com/mekkiseghier/typeandcommand/jetbrains/TypeAndCommandJetBrainsBridge.java" );
            Files.writeString( stubJava, readResource( "/bridges/jetbrains/AppLifecycleListener.java" ), StandardCharsets.UTF_8 );
            Files.writeString( bridgeJava, readResource( "/bridges/jetbrains/TypeAndCommandJetBrainsBridge.java" ), StandardCharsets.UTF_8 );

            int rc = compiler.run( null, null, null,
                    "--release", "17",
                    "-d", outDir.toString(),
                    stubJava.toString(),
                    bridgeJava.toString() );
            if ( rc != 0 ) {
                return new InstallResult( false, "JetBrains plugin compilation failed (exit " + rc + ").", null );
            }

            byte[] pluginXml = readResource( "/bridges/jetbrains/plugin.xml" ).getBytes( StandardCharsets.UTF_8 );
            byte[] appMeta = spec.id.getBytes( StandardCharsets.UTF_8 );
            Path lastJar = null;
            for ( Path jarTarget : targets ) {
                try {
                    deleteRecursively( jarTarget.getParent().getParent().resolveSibling( "crownboard-bridge" ) );
                }
                catch ( IOException ignored ) {
                }
                Files.createDirectories( jarTarget.getParent() );
                try ( JarOutputStream jos = new JarOutputStream( Files.newOutputStream( jarTarget ) ) ) {
                    jos.putNextEntry( new JarEntry( "META-INF/plugin.xml" ) );
                    jos.write( pluginXml );
                    jos.closeEntry();

                    jos.putNextEntry( new JarEntry( "META-INF/typeandcommand_app.txt" ) );
                    jos.write( appMeta );
                    jos.closeEntry();

                    try ( Stream<Path> walk = Files.walk( outDir ) ) {
                        for ( Path cls : (Iterable<Path>) walk.filter( Files::isRegularFile )::iterator ) {
                            String rel = outDir.relativize( cls ).toString().replace( '\\', '/' );
                            if ( rel.startsWith( "com/mekkiseghier/" ) ) {
                                jos.putNextEntry( new JarEntry( rel ) );
                                jos.write( Files.readAllBytes( cls ) );
                                jos.closeEntry();
                            }
                        }
                    }
                }
                catch ( IOException e ) {
                    return new InstallResult(
                            false,
                            "Close " + app.getName() + " first so its bridge JAR can be written, then click Install again.",
                            jarTarget
                    );
                }
                lastJar = jarTarget;
            }
            return new InstallResult( true, "Bridge installed. Restart " + app.getName() + " to connect.", lastJar );
        }
        finally {
            try {
                deleteRecursively( tmp );
            }
            catch ( IOException ignored ) {
            }
        }
    }

    private InstallResult writeStampedJetBrainsJar(
            App app, BridgeRegistry.BridgeSpec spec, List<Path> targets, byte[] precompiledJar
    ) {
        byte[] appMeta = spec.id.getBytes( StandardCharsets.UTF_8 );
        Path lastJar = null;
        for ( Path jarTarget : targets ) {
            try {
                deleteRecursively( jarTarget.getParent().getParent().resolveSibling( "crownboard-bridge" ) );
            }
            catch ( IOException ignored ) {
            }
            try {
                Files.createDirectories( jarTarget.getParent() );
                try ( ZipInputStream zis = new ZipInputStream( new ByteArrayInputStream( precompiledJar ) );
                        JarOutputStream jos = new JarOutputStream( Files.newOutputStream( jarTarget ) ) ) {
                    ZipEntry entry;
                    while ( ( entry = zis.getNextEntry() ) != null ) {
                        String entryName = entry.getName();
                        if ( "META-INF/typeandcommand_app.txt".equals( entryName ) ) {
                            zis.closeEntry();
                            continue;
                        }
                        jos.putNextEntry( new JarEntry( entryName ) );
                        if ( !entry.isDirectory() ) {
                            zis.transferTo( jos );
                        }
                        jos.closeEntry();
                        zis.closeEntry();
                    }
                    jos.putNextEntry( new JarEntry( "META-INF/typeandcommand_app.txt" ) );
                    jos.write( appMeta );
                    jos.closeEntry();
                }
            }
            catch ( IOException e ) {
                return new InstallResult(
                        false,
                        "Close " + app.getName() + " first so its bridge JAR can be written, then click Install again.",
                        jarTarget
                );
            }
            lastJar = jarTarget;
        }
        return new InstallResult( true, "Bridge installed. Restart " + app.getName() + " to connect.", lastJar );
    }

    // ------------------------------------------------------------------ custom bridges

    public Path customBridgeDir( String exeName ) {
        if ( exeName == null || exeName.trim().isEmpty() ) {
            return null;
        }
        String safe = canonicalName( exeName ).replaceAll( "[^a-z0-9_]+", "_" );
        return baseDir.resolve( "custom_bridges" ).resolve( safe );
    }

    private Path legacyCustomBridgeScript( String exeName ) {
        if ( exeName == null || exeName.trim().isEmpty() ) {
            return null;
        }
        String safe = canonicalName( exeName ).replaceAll( "[^a-z0-9_]+", "_" );
        return baseDir.resolve( "custom_bridges" ).resolve( "typeandcommand_" + safe + "_bridge.py" );
    }

    public Path findCustomBridgeScript( String exeName ) {
        if ( exeName == null || exeName.trim().isEmpty() ) {
            return null;
        }
        String safe = canonicalName( exeName ).replaceAll( "[^a-z0-9_]+", "_" );
        Path dir = customBridgeDir( exeName );
        if ( dir != null && Files.isDirectory( dir ) ) {
            Path pyEntry = findPythonEntryInDir( dir, safe );
            if ( pyEntry != null ) {
                return pyEntry;
            }
        }
        Path legacy = legacyCustomBridgeScript( exeName );
        if ( legacy != null && Files.exists( legacy ) ) {
            return legacy;
        }
        return dir != null ? dir.resolve( "typeandcommand_" + safe + "_bridge.py" ) : legacy;
    }

    public Path findCustomLaunchTarget( String exeName ) {
        if ( exeName == null || exeName.trim().isEmpty() ) {
            return null;
        }
        String safe = canonicalName( exeName ).replaceAll( "[^a-z0-9_]+", "_" );
        Path dir = customBridgeDir( exeName );
        if ( dir != null && Files.isDirectory( dir ) ) {
            Path pyEntry = findPythonEntryInDir( dir, safe );
            if ( pyEntry != null ) {
                return pyEntry;
            }
            Path scriptEntry = findShellLauncherInDir( dir, safe );
            if ( scriptEntry != null ) {
                return scriptEntry;
            }
        }
        Path legacy = legacyCustomBridgeScript( exeName );
        return ( legacy != null && Files.exists( legacy ) ) ? legacy : null;
    }

    public boolean isCustomBridgeInstalled( App app ) {
        String canonical = canonicalName( app );
        if ( canonical.isEmpty() ) {
            return false;
        }
        Path dir = customBridgeDir( canonical );
        if ( dir != null && Files.isDirectory( dir ) ) {
            try ( Stream<Path> walk = Files.walk( dir ) ) {
                if ( walk.anyMatch( Files::isRegularFile ) ) {
                    return true;
                }
            }
            catch ( IOException ignored ) {
            }
        }
        BridgeRegistry.BridgeSpec spec = registry.find( canonical );
        if ( spec != null && spec.mode == BridgeRegistry.Mode.ZBRUSH_FILE ) {
            return false;
        }
        Path legacy = legacyCustomBridgeScript( canonical );
        return legacy != null && Files.exists( legacy );
    }

    public int countCustomBridgeFiles( App app ) {
        String canonical = canonicalName( app );
        if ( canonical.isEmpty() ) {
            return 0;
        }
        int count = 0;
        Path dir = customBridgeDir( canonical );
        if ( dir != null && Files.isDirectory( dir ) ) {
            try ( Stream<Path> walk = Files.walk( dir ) ) {
                count += (int) walk.filter( Files::isRegularFile ).count();
            }
            catch ( IOException ignored ) {
            }
        }
        Path legacy = legacyCustomBridgeScript( canonical );
        if ( legacy != null && Files.exists( legacy ) ) {
            count++;
        }
        return count;
    }

    private static final String PROTOCOL_SPEC = """
            TypeAndCommandClient Python contract (~/.typeandcommand/typeandcommand_tcp_client.py):
              TypeAndCommandClient(app_name, app_version, run_on_main, handle_command, use_exe_lookup=False, kinds=None)
              - .start() runs the reconnect loop in a daemon thread.
              - .stop() closes the socket cleanly.
              - handle_command(kind, command):
                  * If kind == '__list__', optionally return newline-separated 'Label\\tcommand' lines for autocomplete.
                  * On success: return 'OK', a short string, or None.
                  * On failure: return {'ok': False, 'error': 'short reason'} (or raise an exception).

            Raw loopback wire protocol (use if writing a non-Python bridge in JS/C#/Lua/PowerShell/etc.):
              - Read ~/.typeandcommand/connection.txt: line 1 = TCP port (127.0.0.1), line 2 = auth token.
              - Framing: 4-byte big-endian unsigned length prefix + UTF-8 payload (max 1,000,000 bytes).
              - Client -> Hub handshake: HELLO\\t<token>\\t<pid_or_0>\\t<app_name>\\t<app_version>
              - Hub -> Client handshake reply: OK
              - Client -> Hub (optional): KINDS\\t<single_kind>
              - Hub -> Client execute: RUN\\t<cmd_id>\\t<kind>\\t<command>
              - Client -> Hub result: RESULT\\t<cmd_id>\\tOK\\t<msg>  or  RESULT\\t<cmd_id>\\tERROR\\t<err>
              - Hub -> Client exit: SHUTDOWN (close socket and exit if standalone helper).
            """;

    public String buildAiPrompt( App app ) {
        String exe = canonicalName( app );
        String displayName = app != null ? app.getName() : exe;
        return "Create a TypeAndCommand custom bridge for \"" + displayName + "\" (" + exe + ".exe on Windows).\n"
               + "You can write ONE standalone Python 3 script, OR a bridge folder containing a Python entry script plus any helper files (e.g. .ms, .cs, .js, .ps1, .ahk, .json) in the same folder.\n\n"
               + "Requirements:\n"
               + "1) Add ~/.typeandcommand to sys.path (fallback if PYTHONPATH isn't set) and import TypeAndCommandClient from typeandcommand_tcp_client.\n"
               + "2) Name the main Python file bridge.py or typeandcommand_" + exe + "_bridge.py (and put # TYPEANDCOMMAND_AUTOLAUNCH on line 1).\n"
               + "3) Instantiate with ONE single command kind (to keep every bridge simple):\n"
               + "   client = TypeAndCommandClient('" + exe + "', '1.0', lambda fn: fn(), handle_command, use_exe_lookup=True, kinds=['command'])\n"
               + "   (Replace 'command' with the single native kind appropriate for this app, e.g. 'python', 'zscript', 'action', or 'command'.)\n"
               + "4) Implement handle_command(kind, command) to execute commands for " + exe + ".exe cleanly (loading any helper files relative to Path(__file__).parent).\n"
               + "   Print clear diagnostic errors to stderr if anything fails so TypeAndCommand can capture them.\n"
               + "5) Call client.start(), keep the main thread alive with a sleep loop, and call client.stop() on KeyboardInterrupt.\n\n"
               + PROTOCOL_SPEC;
    }

    public String buildAiFixPrompt( App app, String errorLog, String currentScript ) {
        String exe = canonicalName( app );
        String displayName = app != null ? app.getName() : exe;
        String safeLog = errorLog == null ? "" : errorLog.trim();
        if ( safeLog.length() > 6000 ) {
            safeLog = safeLog.substring( safeLog.length() - 6000 );
        }
        String safeScript = currentScript == null ? "" : currentScript.trim();
        if ( safeScript.length() > 14000 ) {
            safeScript = safeScript.substring( 0, 14000 ) + "\n# ... (truncated)";
        }
        StringBuilder sb = new StringBuilder();
        sb.append( "Fix my TypeAndCommand custom bridge for \"" ).append( displayName ).append( "\" (" ).append( exe ).append( ".exe on Windows).\n" );
        sb.append( "Return ONE complete fixed Python 3 script inside a ```python code block (keep # TYPEANDCOMMAND_AUTOLAUNCH on line 1).\n\n" );
        sb.append( PROTOCOL_SPEC ).append( "\n" );
        if ( !safeLog.isEmpty() ) {
            sb.append( "Captured error / log output:\n```text\n" ).append( safeLog ).append( "\n```\n\n" );
        }
        if ( !safeScript.isEmpty() ) {
            sb.append( "Current bridge script:\n```python\n" ).append( safeScript ).append( "\n```\n" );
        }
        return sb.toString();
    }

    public String readCustomBridgeScript( App app ) {
        if ( app == null ) {
            return "";
        }
        Path target = findCustomLaunchTarget( canonicalName( app ) );
        if ( target == null || !Files.isRegularFile( target ) ) {
            return "";
        }
        try {
            return Files.readString( target, StandardCharsets.UTF_8 );
        }
        catch ( IOException ignored ) {
            return "";
        }
    }

    public InstallResult installCustomFromPaths( App app, List<Path> sources ) {
        if ( app == null ) {
            return new InstallResult( false, "No active app.", null );
        }
        if ( sources == null || sources.isEmpty() ) {
            return new InstallResult( false, "No bridge file or folder selected.", null );
        }
        List<Path> validSources = new ArrayList<>();
        for ( Path src : sources ) {
            if ( src != null && Files.exists( src ) ) {
                validSources.add( src.toAbsolutePath().normalize() );
            }
        }
        if ( validSources.isEmpty() ) {
            return new InstallResult( false, "Selected bridge path does not exist.", null );
        }

        String canonical = canonicalName( app );
        Path targetDir = customBridgeDir( canonical ).toAbsolutePath().normalize();
        for ( Path src : validSources ) {
            if ( src.equals( targetDir ) || targetDir.startsWith( src ) ) {
                return new InstallResult( false, "Bridge is already inside the installed bridge folder.", targetDir );
            }
        }

        Path staging = null;
        try {
            ensureCoreFiles();
            staging = Files.createTempDirectory( "tc-bridge-stage-" );
            boolean unwrapSingleDir = validSources.size() == 1 && Files.isDirectory( validSources.get( 0 ) );
            if ( unwrapSingleDir ) {
                copyDirectoryContents( validSources.get( 0 ), staging );
            }
            else {
                for ( Path src : validSources ) {
                    if ( Files.isDirectory( src ) ) {
                        copyDirectoryContents( src, staging.resolve( src.getFileName() ) );
                    }
                    else {
                        Files.copy( src, staging.resolve( src.getFileName() ), StandardCopyOption.REPLACE_EXISTING );
                    }
                }
            }

            int copiedCount;
            try ( Stream<Path> walk = Files.walk( staging ) ) {
                copiedCount = (int) walk.filter( Files::isRegularFile ).count();
            }
            if ( copiedCount == 0 ) {
                return new InstallResult( false, "Selected folder contains no files.", null );
            }

            if ( customBridgeRunner != null ) {
                customBridgeRunner.stop( app );
            }
            deleteRecursively( targetDir );
            Path legacy = legacyCustomBridgeScript( canonical );
            if ( legacy != null ) {
                Files.deleteIfExists( legacy );
            }

            Files.createDirectories( targetDir );
            copyDirectoryContents( staging, targetDir );

            if ( customBridgeRunner != null ) {
                customBridgeRunner.restart( app );
            }

            Path entry = findCustomLaunchTarget( canonical );
            String entryNote = entry != null
                               ? " Entry: " + entry.getFileName() + "."
                               : " (No auto-launch script detected; helper files copied.)";
            return new InstallResult(
                    true,
                    "Installed " + copiedCount + ( copiedCount == 1 ? " bridge file" : " bridge files" )
                    + " for " + app.getName() + "." + entryNote,
                    entry != null ? entry : targetDir
            );
        }
        catch ( IOException e ) {
            return new InstallResult( false, "Could not install custom bridge: " + e.getMessage(), null );
        }
        finally {
            if ( staging != null ) {
                try {
                    deleteRecursively( staging );
                }
                catch ( IOException ignored ) {
                }
            }
        }
    }

    public InstallResult installCustomFromAiResponse( App app, String aiResponse ) {
        if ( app == null ) {
            return new InstallResult( false, "No active app.", null );
        }
        String code = extractPythonBlock( aiResponse );
        if ( code == null || code.trim().isEmpty() ) {
            return new InstallResult( false, "No Python script or ```python code block found in clipboard.", null );
        }
        try {
            ensureCoreFiles();
            String canonical = canonicalName( app );
            Path targetDir = customBridgeDir( canonical );
            if ( customBridgeRunner != null ) {
                customBridgeRunner.stop( app );
            }
            deleteRecursively( targetDir );
            Files.createDirectories( targetDir );
            Path target = targetDir.resolve( "typeandcommand_" + canonical.replaceAll( "[^a-z0-9_]+", "_" ) + "_bridge.py" );
            if ( !code.contains( "TYPEANDCOMMAND_AUTOLAUNCH" ) ) {
                code = "# TYPEANDCOMMAND_AUTOLAUNCH\n" + code;
            }
            Files.writeString( target, code, StandardCharsets.UTF_8 );
            if ( customBridgeRunner != null ) {
                customBridgeRunner.restart( app );
            }
            return new InstallResult( true, "Custom bridge installed and started for " + app.getName() + ".", target );
        }
        catch ( IOException e ) {
            return new InstallResult( false, "Could not save custom bridge: " + e.getMessage(), null );
        }
    }

    public InstallResult uninstallCustom( App app ) {
        if ( app == null ) {
            return new InstallResult( false, "No active app.", null );
        }
        if ( customBridgeRunner != null ) {
            customBridgeRunner.stop( app );
        }
        String canonical = canonicalName( app );
        Path dir = customBridgeDir( canonical );
        Path legacy = legacyCustomBridgeScript( canonical );
        try {
            deleteRecursively( dir );
            if ( legacy != null ) {
                Files.deleteIfExists( legacy );
            }
            return new InstallResult( true, "Custom bridge removed for " + app.getName() + ".", null );
        }
        catch ( IOException e ) {
            return new InstallResult( false, "Failed to remove custom bridge: " + e.getMessage(), null );
        }
    }

    private static Path findPythonEntryInDir( Path dir, String safeName ) {
        List<String> preferred = List.of(
                "typeandcommand_" + safeName + "_bridge.py",
                "typeandcommand_bridge.py",
                "bridge.py",
                "main.py",
                "run.py",
                "__main__.py"
        );
        for ( String name : preferred ) {
            Path candidate = dir.resolve( name );
            if ( Files.isRegularFile( candidate ) ) {
                return candidate;
            }
        }
        List<Path> pyFiles = new ArrayList<>();
        try ( Stream<Path> walk = Files.walk( dir ) ) {
            walk.filter( Files::isRegularFile )
                    .filter( p -> p.getFileName().toString().toLowerCase( Locale.ROOT ).endsWith( ".py" ) )
                    .sorted()
                    .forEach( pyFiles::add );
        }
        catch ( IOException ignored ) {
        }
        for ( Path py : pyFiles ) {
            try {
                String txt = Files.readString( py, StandardCharsets.UTF_8 );
                if ( txt.contains( "TYPEANDCOMMAND_AUTOLAUNCH" ) || txt.contains( "TypeAndCommandClient" ) ) {
                    return py;
                }
            }
            catch ( IOException ignored ) {
            }
        }
        return pyFiles.size() == 1 ? pyFiles.get( 0 ) : null;
    }

    private static Path findShellLauncherInDir( Path dir, String safeName ) {
        List<String> preferred = List.of(
                "typeandcommand_" + safeName + "_bridge.bat",
                "typeandcommand_" + safeName + "_bridge.cmd",
                "typeandcommand_" + safeName + "_bridge.ps1",
                "bridge.bat",
                "bridge.cmd",
                "bridge.ps1",
                "run.bat",
                "run.cmd",
                "run.ps1"
        );
        for ( String name : preferred ) {
            Path candidate = dir.resolve( name );
            if ( Files.isRegularFile( candidate ) ) {
                return candidate;
            }
        }
        List<Path> launchers = new ArrayList<>();
        try ( Stream<Path> s = Files.list( dir ) ) {
            s.filter( Files::isRegularFile )
                    .filter( p -> {
                    String n = p.getFileName().toString().toLowerCase( Locale.ROOT );
                    return n.endsWith( ".bat" ) || n.endsWith( ".cmd" ) || n.endsWith( ".ps1" );
                    } )
                    .sorted()
                    .forEach( launchers::add );
        }
        catch ( IOException ignored ) {
        }
        return launchers.size() == 1 ? launchers.get( 0 ) : null;
    }

    private static void copyDirectoryContents( Path srcDir, Path destDir ) throws IOException {
        Files.createDirectories( destDir );
        try ( Stream<Path> walk = Files.walk( srcDir ) ) {
            for ( Path source : (Iterable<Path>) walk::iterator ) {
                Path rel = srcDir.relativize( source );
                Path target = destDir.resolve( rel.toString() );
                if ( Files.isDirectory( source ) ) {
                    Files.createDirectories( target );
                }
                else {
                    if ( target.getParent() != null ) {
                        Files.createDirectories( target.getParent() );
                    }
                    Files.copy( source, target, StandardCopyOption.REPLACE_EXISTING );
                }
            }
        }
    }

    private static final Pattern PYTHON_SYNTAX_HINT = Pattern.compile(
            "(?m)^\\s*(?:import\\s+[A-Za-z_]|from\\s+[A-Za-z_\\.]\\S*\\s+import\\s+|def\\s+[A-Za-z_]\\w*\\s*\\(|class\\s+[A-Za-z_]|#!.*python)"
    );

    private static String extractPythonBlock( String text ) {
        if ( text == null ) {
            return null;
        }
        Matcher m = Pattern.compile( "```(?:python|py)?\\s*\\R([\\s\\S]*?)```", Pattern.CASE_INSENSITIVE ).matcher( text );
        if ( m.find() ) {
            return m.group( 1 ).trim();
        }
        String trimmed = text.trim();
        if ( trimmed.contains( "TypeAndCommandClient" )
             || trimmed.contains( "TYPEANDCOMMAND_AUTOLAUNCH" )
             || PYTHON_SYNTAX_HINT.matcher( trimmed ).find() ) {
            return trimmed;
        }
        return null;
    }

    // ------------------------------------------------------------------ project folder persistence

    public void recordProjectFolder( String canonicalApp, Path folder ) {
        if ( canonicalApp == null || canonicalApp.isEmpty() || folder == null ) {
            return;
        }
        try {
            Files.createDirectories( baseDir );
            Path file = baseDir.resolve( "project_folders.txt" );
            Set<String> lines = new LinkedHashSet<>();
            if ( Files.exists( file ) ) {
                lines.addAll( Files.readAllLines( file, StandardCharsets.UTF_8 ) );
            }
            lines.add( canonicalApp + "\t" + folder.toAbsolutePath().normalize() );
            Files.write( file, lines, StandardCharsets.UTF_8 );
        }
        catch ( IOException ignored ) {
        }
    }

    private void clearRecordedProjectFolders( String canonicalApp ) {
        try {
            Path file = baseDir.resolve( "project_folders.txt" );
            if ( !Files.exists( file ) ) {
                return;
            }
            List<String> kept = new ArrayList<>();
            for ( String line : Files.readAllLines( file, StandardCharsets.UTF_8 ) ) {
                if ( !line.startsWith( canonicalApp + "\t" ) ) {
                    kept.add( line );
                }
            }
            Files.write( file, kept, StandardCharsets.UTF_8 );
        }
        catch ( IOException ignored ) {
        }
    }

    private Set<Path> loadProjectFolders( App app, String canonicalApp ) {
        Set<Path> dirs = new LinkedHashSet<>( app.getProjectFolders() );
        try {
            Path file = baseDir.resolve( "project_folders.txt" );
            if ( Files.exists( file ) ) {
                for ( String line : Files.readAllLines( file, StandardCharsets.UTF_8 ) ) {
                    if ( line.startsWith( canonicalApp + "\t" ) ) {
                        dirs.add( Paths.get( line.substring( canonicalApp.length() + 1 ).trim() ) );
                    }
                }
            }
        }
        catch ( IOException ignored ) {
        }
        return dirs;
    }

    private static boolean isInstalledInProject( String canonicalApp, Path dir ) {
        if ( dir == null || !Files.isDirectory( dir ) ) {
            return false;
        }
        if ( "unity".equals( canonicalApp ) ) {
            return Files.exists( dir.resolve( "Assets" ).resolve( "Editor" ).resolve( "TypeAndCommandBridge.cs" ) );
        }
        if ( "unrealeditor".equals( canonicalApp ) ) {
            Path py = dir.resolve( "Content" ).resolve( "Python" ).resolve( "init_unreal.py" );
            if ( !Files.exists( py ) ) {
                return false;
            }
            try {
                return Files.readString( py, StandardCharsets.UTF_8 ).contains( MARKER_START );
            }
            catch ( IOException e ) {
                return false;
            }
        }
        return false;
    }

    private static String readResource( String resourcePath ) throws IOException {
        try ( InputStream is = TypeAndCommandInstaller.class.getResourceAsStream( resourcePath ) ) {
            if ( is == null ) {
                throw new IOException( "Missing resource: " + resourcePath );
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[ 4096 ];
            int r;
            while ( ( r = is.read( buf ) ) != -1 ) {
                baos.write( buf, 0, r );
            }
            return baos.toString( StandardCharsets.UTF_8 );
        }
    }

    private static void appendBlock( Path file, String body ) throws IOException {
        String existing = Files.exists( file ) ? Files.readString( file, StandardCharsets.UTF_8 ) : "";
        String cleaned = stripMarkedBlock( existing );
        String block = "\n" + MARKER_START + "\n" + body.trim() + "\n" + MARKER_END + "\n";
        Files.writeString( file, cleaned + block, StandardCharsets.UTF_8 );
    }

    private static void removeBlock( Path file ) throws IOException {
        String existing = Files.readString( file, StandardCharsets.UTF_8 );
        String cleaned = stripMarkedBlock( existing );
        if ( cleaned.trim().isEmpty() ) {
            Files.deleteIfExists( file );
        }
        else {
            Files.writeString( file, cleaned, StandardCharsets.UTF_8 );
        }
    }

    private static String stripMarkedBlock( String text ) {
        int start = text.indexOf( MARKER_START );
        if ( start < 0 ) {
            return text;
        }
        int end = text.indexOf( MARKER_END, start );
        if ( end < 0 ) {
            return text.substring( 0, start );
        }
        return text.substring( 0, start ) + text.substring( end + MARKER_END.length() );
    }

    private static void deleteRecursively( Path root ) throws IOException {
        if ( root == null || !Files.exists( root ) ) {
            return;
        }
        IOException failure = null;
        List<Path> paths;
        try ( Stream<Path> walk = Files.walk( root ) ) {
            paths = walk.sorted( Comparator.reverseOrder() ).toList();
        }
        for ( Path p : paths ) {
            try {
                Files.deleteIfExists( p );
            }
            catch ( IOException e ) {
                if ( failure == null ) {
                    failure = e;
                }
            }
        }
        if ( failure != null ) {
            throw failure;
        }
    }
}
