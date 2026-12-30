package github.com.mekkiseghier.TypeAndCommand.core;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Per-application button group model with observable name and entries.
 */
public class Gui {
    public final ObservableList<Entry> entries = FXCollections.observableArrayList();
    public final StringProperty nameProperty = new SimpleStringProperty( "Untitled" );
    public boolean deletable = true;

    public Gui( String name ) {
        setName( name );
    }

    public String getName() {
        return nameProperty.get();
    }

    public void setName( String name ) {
        nameProperty.set( name != null ? name : "Untitled" );
    }
}
