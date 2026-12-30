package github.com.mekkiseghier.TypeAndCommand.core;

import github.com.mekkiseghier.TypeAndCommand.bridge.TypeAndCommandHub;
import github.com.mekkiseghier.TypeAndCommand.bridge.TypeAndCommandInstaller;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure per-application profile holding command groups, kinds, and active bridge connections.
 */
public class App {
    public final String path;
    public final ObservableList<TypeAndCommandHub.Connection> connections = FXCollections.observableArrayList();
    public final ObservableList<String> kinds = FXCollections.observableArrayList();
    private final Set<Path> projectFolders = new LinkedHashSet<>();
    public final ObservableList<Gui> guis = FXCollections.observableArrayList();
    public Gui selectedGui = new Gui( "Default" );

    public App( String path, List<String> defaultKinds ) {
        this.path = path == null ? "" : path;
        this.selectedGui.deletable = false;
        this.guis.add( this.selectedGui );
        if ( defaultKinds != null && !defaultKinds.isEmpty() ) {
            this.kinds.setAll( defaultKinds );
        }
        else {
            this.kinds.setAll( "command" );
        }
    }

    public boolean addKind( String kind ) {
        String k = kind == null ? "" : kind.trim();
        if ( k.isEmpty() || kinds.contains( k ) ) {
            return false;
        }
        kinds.add( k );
        return true;
    }

    public boolean removeKind( String kind ) {
        return kinds.size() > 1 && kinds.remove( kind );
    }

    public void mergeKinds( List<String> newKinds ) {
        if ( newKinds == null ) {
            return;
        }
        for ( String k : newKinds ) {
            addKind( k );
        }
    }

    public boolean isConnected() {
        return !connections.isEmpty();
    }

    public void markProjectInstalled( Path projectDir ) {
        if ( projectDir != null ) {
            projectFolders.add( projectDir.toAbsolutePath().normalize() );
        }
    }

    public Set<Path> getProjectFolders() {
        return Collections.unmodifiableSet( projectFolders );
    }

    public void clearProjectFolders() {
        projectFolders.clear();
    }

    public TypeAndCommandHub.Connection host() {
        return connections.isEmpty() ? null : connections.get( connections.size() - 1 );
    }

    public String hostStatus( TypeAndCommandInstaller installer ) {
        TypeAndCommandHub.Connection c = host();
        if ( c != null ) {
            return c.hostName + " " + c.hostVersion + ": connected"
                   + ( connections.size() > 1 ? " (" + connections.size() + " windows)" : "" );
        }
        if ( installer != null && installer.isDirectZBrushBridge( this ) ) {
            return getName() + ": direct bridge ready (Shift+F12 macro)";
        }
        if ( installer != null && installer.isInstalled( this ) ) {
            return getName() + ": bridge installed (restart app)";
        }
        if ( installer != null && installer.isCustomBridgeInstalled( this ) ) {
            return getName() + ": custom bridge installed";
        }
        if ( installer != null && installer.isSupported( this ) ) {
            return getName() + ": bridge not installed";
        }
        return getName() + ": no bridge installed";
    }

    public String getName() {
        if ( path.contains( "\\" ) ) {
            String r = path.substring( path.lastIndexOf( "\\" ) + 1 );
            if ( r.contains( "." ) ) {
                return r.substring( 0, r.lastIndexOf( "." ) );
            }
            return r;
        }
        return "undefined";
    }
}
