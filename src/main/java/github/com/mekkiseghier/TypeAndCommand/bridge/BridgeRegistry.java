package github.com.mekkiseghier.TypeAndCommand.bridge;

import github.com.mekkiseghier.TypeAndCommand.core.App;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Instance-owned registry of built-in app bridges, target paths, and default command kinds.
 */
public final class BridgeRegistry {

    public enum Mode { COPY, APPEND, JETBRAINS_JAR, ZBRUSH_FILE }

    @FunctionalInterface
    public interface TargetResolver {
        List<Path> resolve( App app ) throws IOException;
    }

    public static final class BridgeSpec {
        public final String id;
        public final List<String> aliases;
        public final List<String> defaultKinds;
        public final Mode mode;
        public final boolean projectBased;
        public final boolean deleteFolderOnUninstall;
        public final TargetResolver targetResolver;
        public final Map<String, String> files;

        BridgeSpec(
                String id,
                List<String> aliases,
                List<String> defaultKinds,
                Mode mode,
                boolean projectBased,
                boolean deleteFolderOnUninstall,
                TargetResolver targetResolver,
                Map<String, String> files
        ) {
            this.id = id;
            this.aliases = aliases;
            this.defaultKinds = defaultKinds;
            this.mode = mode;
            this.projectBased = projectBased;
            this.deleteFolderOnUninstall = deleteFolderOnUninstall;
            this.targetResolver = targetResolver;
            this.files = Collections.unmodifiableMap( files );
        }
    }

    private final Map<String, BridgeSpec> byKey = new LinkedHashMap<>();

    public BridgeRegistry() {
        registerAll();
    }

    private void registerAll() {
        // ---- 3D / VFX / DCC ----
        register( spec( "blender", List.of( "blender" ), List.of( "python" ), Mode.COPY, false,
                app -> versionedSubDirs( appData( "Blender Foundation", "Blender" ), app != null ? app.path : "",
                        "Blender\\s*(\\d+\\.\\d+)", "scripts", "startup", "typeandcommand_shim.py" ),
                files( "blender/typeandcommand_shim.py", "typeandcommand_shim.py" ) ) );

        register( spec( "maya", List.of( "maya" ), List.of( "python" ), Mode.APPEND, false,
                BridgeRegistry::mayaTargets,
                files( "maya/userSetup_hook.py", "userSetup.py" ) ) );

        register( spec( "3dsmax", List.of( "3dsmax" ), List.of( "python" ), Mode.COPY, false,
                BridgeRegistry::maxTargets,
                files( "3dsmax/typeandcommand_shim.ms", "typeandcommand_shim.ms",
                        "3dsmax/typeandcommand_bridge.py", "typeandcommand_bridge.py" ) ) );

        register( spec( "houdini", List.of( "houdini", "houdinifx", "houdinicore" ), List.of( "python" ), Mode.APPEND, false,
                BridgeRegistry::houdiniTargets,
                files( "houdini/456_hook.py", "456.py" ) ) );

        register( spec( "cinema 4d", List.of( "cinema 4d" ), List.of( "python" ), Mode.COPY, true,
                app -> matchingSubDirs( appData( "Maxon" ), "Maxon Cinema 4D", true, "plugins", "TypeAndCommandBridge", "typeandcommand_bridge.pyp" ),
                files( "cinema4d/typeandcommand_bridge.pyp", "typeandcommand_bridge.pyp" ) ) );

        register( spec( "zbrush", List.of( "zbrush" ), List.of( "zscript" ), Mode.ZBRUSH_FILE, false,
                app -> List.of(),
                Map.of() ) );

        register( spec( "fusion360", List.of( "fusion360" ), List.of( "python" ), Mode.COPY, true,
                app -> List.of( appData( "Autodesk", "Autodesk Fusion 360", "API", "AddIns", "TypeAndCommandBridge", "TypeAndCommandBridge.py" ) ),
                files( "fusion360/TypeAndCommandBridge.manifest", "TypeAndCommandBridge.manifest",
                        "fusion360/TypeAndCommandBridge.py", "TypeAndCommandBridge.py" ) ) );

        register( spec( "nuke", List.of( "nuke" ), List.of( "python" ), Mode.APPEND, false,
                app -> List.of( home( ".nuke", "init.py" ) ),
                files( "nuke/init_hook.py", "init.py" ) ) );

        register( spec( "adobe substance 3d painter", List.of( "adobe substance 3d painter" ), List.of( "python" ), Mode.COPY, true,
                app -> List.of( home( "Documents", "Adobe", "Adobe Substance 3D Painter", "python", "plugins", "typeandcommand_bridge", "__init__.py" ) ),
                files( "substance_painter/typeandcommand_bridge.py", "__init__.py" ) ) );

        register( spec( "adobe substance 3d designer", List.of( "adobe substance 3d designer" ), List.of( "python" ), Mode.COPY, true,
                app -> List.of( home( "Documents", "Adobe", "Adobe Substance 3D Designer", "python", "sduserplugins", "typeandcommand_bridge", "__init__.py" ) ),
                files( "substance_designer/typeandcommand_bridge.py", "__init__.py" ) ) );

        register( spec( "krita", List.of( "krita" ), List.of( "python" ), Mode.COPY, false,
                app -> List.of( appData( "krita", "pykrita", "typeandcommand_bridge.desktop" ) ),
                files( "krita/typeandcommand_bridge.desktop", "typeandcommand_bridge.desktop",
                        "krita/__init__.py", "typeandcommand_bridge/__init__.py",
                        "krita/typeandcommand_bridge.py", "typeandcommand_bridge/typeandcommand_bridge.py" ) ) );

        register( spec( "freecad", List.of( "freecad" ), List.of( "python" ), Mode.COPY, true,
                app -> List.of( appData( "FreeCAD", "Mod", "TypeAndCommandBridge", "InitGui.py" ) ),
                files( "freecad/InitGui.py", "InitGui.py" ) ) );

        register( spec( "toolbag", List.of( "toolbag" ), List.of( "python" ), Mode.COPY, true,
                app -> List.of( home( "Documents", "Marmoset", "Toolbag", "Plugins", "TypeAndCommandBridge", "typeandcommand_bridge.py" ) ),
                files( "toolbag/typeandcommand_bridge.py", "typeandcommand_bridge.py" ) ) );

        register( spec( "resolve", List.of( "resolve" ), List.of( "python" ), Mode.COPY, false,
                app -> List.of( appData( "Blackmagic Design", "DaVinci Resolve", "Support", "Fusion", "Scripts", "Utility", "typeandcommand_bridge.py" ) ),
                files( "resolve/typeandcommand_bridge.py", "typeandcommand_bridge.py" ) ) );

        // ---- Game Engines (project-based) ----
        register( new BridgeSpec( "unity", List.of( "unity" ), List.of( "menu" ), Mode.COPY, true, false,
                app -> List.of(),
                files( "unity/TypeAndCommandBridge.cs", "Assets/Editor/TypeAndCommandBridge.cs" ) ) );

        register( new BridgeSpec( "unrealeditor", List.of( "unrealeditor", "unreal", "ue4editor", "ue5editor" ), List.of( "python" ), Mode.APPEND, true, false,
                app -> List.of(),
                files( "unrealeditor/init_unreal_hook.py", "Content/Python/init_unreal.py" ) ) );

        // ---- Code Editors ----
        register( spec( "code", List.of( "code", "vscode", "visual studio code" ), List.of( "command" ), Mode.COPY, true,
                app -> List.of( home( ".vscode", "extensions", "typeandcommand.typeandcommand-bridge-1.0.0", "package.json" ) ),
                files( "vscode/package.json", "package.json",
                        "vscode/extension.js", "extension.js" ) ) );

        register( spec( "cursor", List.of( "cursor" ), List.of( "command" ), Mode.COPY, true,
                app -> List.of( home( ".cursor", "extensions", "typeandcommand.typeandcommand-bridge-1.0.0", "package.json" ) ),
                files( "vscode/package.json", "package.json",
                        "vscode/extension.js", "extension.js" ) ) );

        register( spec( "windsurf", List.of( "windsurf" ), List.of( "command" ), Mode.COPY, true,
                app -> List.of( home( ".windsurf", "extensions", "typeandcommand.typeandcommand-bridge-1.0.0", "package.json" ) ),
                files( "vscode/package.json", "package.json",
                        "vscode/extension.js", "extension.js" ) ) );

        register( spec( "codium", List.of( "codium", "vscodium" ), List.of( "command" ), Mode.COPY, true,
                app -> List.of( home( ".vscode-oss", "extensions", "typeandcommand.typeandcommand-bridge-1.0.0", "package.json" ) ),
                files( "vscode/package.json", "package.json",
                        "vscode/extension.js", "extension.js" ) ) );

        register( spec( "code - insiders", List.of( "code - insiders", "vscode-insiders", "vscode insiders" ), List.of( "command" ), Mode.COPY, true,
                app -> List.of( home( ".vscode-insiders", "extensions", "typeandcommand.typeandcommand-bridge-1.0.0", "package.json" ) ),
                files( "vscode/package.json", "package.json",
                        "vscode/extension.js", "extension.js" ) ) );

        register( spec( "positron", List.of( "positron" ), List.of( "command" ), Mode.COPY, true,
                app -> List.of( home( ".positron", "extensions", "typeandcommand.typeandcommand-bridge-1.0.0", "package.json" ) ),
                files( "vscode/package.json", "package.json",
                        "vscode/extension.js", "extension.js" ) ) );

        register( spec( "trae", List.of( "trae" ), List.of( "command" ), Mode.COPY, true,
                app -> List.of( home( ".trae", "extensions", "typeandcommand.typeandcommand-bridge-1.0.0", "package.json" ) ),
                files( "vscode/package.json", "package.json",
                        "vscode/extension.js", "extension.js" ) ) );

        register( spec( "kiro", List.of( "kiro" ), List.of( "command" ), Mode.COPY, true,
                app -> List.of( home( ".kiro", "extensions", "typeandcommand.typeandcommand-bridge-1.0.0", "package.json" ) ),
                files( "vscode/package.json", "package.json",
                        "vscode/extension.js", "extension.js" ) ) );

        register( spec( "sublime_text", List.of( "sublime_text" ), List.of( "python" ), Mode.COPY, false,
                app -> List.of( appData( "Sublime Text", "Packages", "User", "typeandcommand_bridge.py" ) ),
                files( "sublime/typeandcommand_bridge.py", "typeandcommand_bridge.py" ) ) );

        // ---- JetBrains IDEs (including Google Android Studio) ----
        registerJetBrains( "idea64", List.of( "idea64", "intellij", "intellij idea" ), List.of( "IntelliJIdea", "IdeaIC" ) );
        registerJetBrains( "pycharm64", List.of( "pycharm64", "pycharm" ), List.of( "PyCharm", "PyCharmCE" ) );
        registerJetBrains( "webstorm64", List.of( "webstorm64", "webstorm" ), List.of( "WebStorm" ) );
        registerJetBrains( "clion64", List.of( "clion64", "clion" ), List.of( "CLion" ) );
        registerJetBrains( "rider64", List.of( "rider64", "rider" ), List.of( "Rider" ) );
        registerJetBrains( "goland64", List.of( "goland64", "goland" ), List.of( "GoLand" ) );
        registerJetBrains( "phpstorm64", List.of( "phpstorm64", "phpstorm" ), List.of( "PhpStorm" ) );
        registerJetBrains( "rubymine64", List.of( "rubymine64", "rubymine" ), List.of( "RubyMine" ) );
        registerJetBrains( "datagrip64", List.of( "datagrip64", "datagrip" ), List.of( "DataGrip" ) );
        registerJetBrains( "rustrover64", List.of( "rustrover64", "rustrover" ), List.of( "RustRover" ) );
        registerJetBrains( "aqua64", List.of( "aqua64", "aqua" ), List.of( "Aqua" ) );
        registerJetBrainsInVendor( "studio64", List.of( "studio64", "android studio", "androidstudio" ), "Google", List.of( "AndroidStudio" ) );
    }

    public BridgeSpec find( String rawName ) {
        String key = canonicalName( rawName );
        return byKey.get( key );
    }

    public String canonicalName( String rawName ) {
        if ( rawName == null ) {
            return "";
        }
        String n = rawName.trim().toLowerCase( Locale.ROOT );
        if ( n.endsWith( ".exe" ) ) {
            n = n.substring( 0, n.length() - 4 );
        }
        if ( n.startsWith( "blender" ) ) return "blender";
        if ( n.startsWith( "3dsmax" ) ) return "3dsmax";
        if ( n.startsWith( "zbrush" ) ) return "zbrush";
        if ( n.startsWith( "cinema 4d" ) ) return "cinema 4d";
        if ( n.startsWith( "fusion360" ) ) return "fusion360";
        if ( n.startsWith( "nuke" ) ) return "nuke";
        if ( n.contains( "substance" ) && n.contains( "painter" ) ) return "adobe substance 3d painter";
        if ( n.contains( "substance" ) && n.contains( "designer" ) ) return "adobe substance 3d designer";
        if ( n.startsWith( "toolbag" ) ) return "toolbag";
        if ( n.equals( "resolve" ) || n.startsWith( "davinci" ) ) return "resolve";
        if ( n.startsWith( "unrealeditor" ) || n.startsWith( "ue4editor" ) || n.startsWith( "ue5editor" ) ) return "unrealeditor";
        if ( n.equals( "sublime_text" ) || n.startsWith( "sublime" ) ) return "sublime_text";
        if ( n.startsWith( "windsurf" ) ) return "windsurf";
        if ( n.startsWith( "vscodium" ) || n.startsWith( "codium" ) ) return "codium";
        if ( n.startsWith( "code - insiders" ) || n.startsWith( "vscode-insiders" ) ) return "code - insiders";
        if ( n.startsWith( "positron" ) ) return "positron";
        if ( n.startsWith( "trae" ) ) return "trae";
        if ( n.startsWith( "kiro" ) ) return "kiro";
        if ( n.startsWith( "rustrover" ) ) return "rustrover64";
        if ( n.startsWith( "aqua" ) ) return "aqua64";
        if ( n.startsWith( "studio64" ) || n.startsWith( "android studio" ) || n.startsWith( "androidstudio" ) ) return "studio64";
        BridgeSpec spec = byKey.get( n );
        return spec != null ? spec.id : n;
    }

    public List<String> defaultKindsFor( String appName, Path baseDir ) {
        BridgeSpec spec = find( appName );
        if ( spec != null ) {
            return spec.defaultKinds;
        }
        CustomBridgeRecipe custom = CustomBridgeRecipe.find( baseDir, canonicalName( appName ) );
        if ( custom != null ) {
            return custom.effectiveKinds();
        }
        return List.of( "command" );
    }

    private void register( BridgeSpec spec ) {
        byKey.put( spec.id, spec );
        for ( String alias : spec.aliases ) {
            byKey.put( alias.toLowerCase( Locale.ROOT ), spec );
        }
    }

    private void registerJetBrains( String id, List<String> aliases, List<String> folderPrefixes ) {
        registerJetBrainsInVendor( id, aliases, "JetBrains", folderPrefixes );
    }

    private void registerJetBrainsInVendor( String id, List<String> aliases, String vendorFolder, List<String> folderPrefixes ) {
        register( new BridgeSpec(
                id, aliases, List.of( "action" ), Mode.JETBRAINS_JAR, false, true,
                app -> {
                List<Path> out = new ArrayList<>();
                for ( Path dir : listSubDirs( appData( vendorFolder ) ) ) {
                    String name = dir.getFileName().toString();
                    for ( String p : folderPrefixes ) {
                        if ( name.startsWith( p ) ) {
                            out.add( dir.resolve( "plugins" ).resolve( "typeandcommand-bridge" ).resolve( "lib" ).resolve( "typeandcommand-bridge.jar" ) );
                            break;
                        }
                    }
                }
                return out;
                },
                files( "jetbrains/TypeAndCommandJetBrainsBridge.java", "lib/typeandcommand-bridge.jar" )
        ) );
    }

    private static BridgeSpec spec(
            String id, List<String> aliases, List<String> kinds, Mode mode,
            boolean deleteFolderOnUninstall, TargetResolver resolver, Map<String, String> files
    ) {
        return new BridgeSpec( id, aliases, kinds, mode, false, deleteFolderOnUninstall, resolver, files );
    }

    private static Map<String, String> files( String... kv ) {
        Map<String, String> map = new LinkedHashMap<>();
        for ( int i = 0; i + 1 < kv.length; i += 2 ) {
            map.put( kv[ i ], kv[ i + 1 ] );
        }
        return map;
    }

    private static Path home( String... sub ) {
        return Paths.get( System.getProperty( "user.home" ), sub );
    }

    private static Path appData( String... sub ) {
        String root = System.getenv( "APPDATA" );
        return root == null ? home( sub ) : Paths.get( root, sub );
    }

    private static Path localAppData( String... sub ) {
        String root = System.getenv( "LOCALAPPDATA" );
        return root == null ? home( sub ) : Paths.get( root, sub );
    }

    private static Path appendSub( Path base, String... sub ) {
        Path p = base;
        for ( String s : sub ) {
            p = p.resolve( s );
        }
        return p;
    }

    private static List<Path> versionedSubDirs( Path root, String exePath, String regex, String... sub ) throws IOException {
        List<Path> out = new ArrayList<>();
        String ver = extractVersion( exePath, regex );
        if ( ver != null && Files.isDirectory( root.resolve( ver ) ) ) {
            out.add( appendSub( root.resolve( ver ), sub ) );
            return out;
        }
        for ( Path d : listSubDirs( root ) ) {
            out.add( appendSub( d, sub ) );
        }
        return out;
    }

    private static List<Path> matchingSubDirs( Path root, String match, boolean startsWith, String... sub ) throws IOException {
        List<Path> out = new ArrayList<>();
        for ( Path d : listSubDirs( root ) ) {
            String f = d.getFileName().toString();
            boolean hit = startsWith ? f.startsWith( match ) : f.toLowerCase( Locale.ROOT ).contains( match.toLowerCase( Locale.ROOT ) );
            if ( hit ) {
                out.add( appendSub( d, sub ) );
            }
        }
        return out;
    }

    private static List<Path> mayaTargets( App app ) throws IOException {
        Path root = home( "Documents", "maya" );
        String ver = extractVersion( app != null ? app.path : "", "Maya(\\d{4})" );
        List<Path> out = new ArrayList<>();
        if ( ver != null && Files.isDirectory( root.resolve( ver ) ) ) {
            out.add( root.resolve( ver ).resolve( "scripts" ).resolve( "userSetup.py" ) );
            return out;
        }
        for ( Path d : listSubDirs( root ) ) {
            if ( d.getFileName().toString().matches( "\\d{4}" ) ) {
                out.add( d.resolve( "scripts" ).resolve( "userSetup.py" ) );
            }
        }
        return out;
    }

    private static List<Path> maxTargets( App app ) throws IOException {
        Path root = localAppData( "Autodesk", "3dsMax" );
        String ver = extractVersion( app != null ? app.path : "", "3ds Max\\s*(\\d{4})" );
        List<Path> out = new ArrayList<>();
        for ( Path d : listSubDirs( root ) ) {
            if ( ver == null || d.getFileName().toString().startsWith( ver ) ) {
                out.add( d.resolve( "ENU" ).resolve( "scripts" ).resolve( "startup" ).resolve( "typeandcommand_shim.ms" ) );
            }
        }
        return out;
    }

    private static List<Path> houdiniTargets( App app ) throws IOException {
        Path docs = home( "Documents" );
        String ver = extractVersion( app != null ? app.path : "", "Houdini\\s*(\\d+\\.\\d+)" );
        List<Path> out = new ArrayList<>();
        for ( Path d : listSubDirs( docs ) ) {
            String folder = d.getFileName().toString();
            if ( folder.startsWith( "houdini" ) && ( ver == null || folder.equals( "houdini" + ver ) ) ) {
                out.add( d.resolve( "scripts" ).resolve( "456.py" ) );
            }
        }
        return out;
    }

    private static String extractVersion( String text, String regex ) {
        if ( text == null || text.isEmpty() ) {
            return null;
        }
        Matcher m = Pattern.compile( regex, Pattern.CASE_INSENSITIVE ).matcher( text );
        return m.find() ? m.group( 1 ) : null;
    }

    public static List<Path> listSubDirs( Path parent ) throws IOException {
        List<Path> dirs = new ArrayList<>();
        if ( parent == null || !Files.isDirectory( parent ) ) {
            return dirs;
        }
        try ( Stream<Path> s = Files.list( parent ) ) {
            s.filter( Files::isDirectory ).forEach( dirs::add );
        }
        return dirs;
    }
}
