package github.com.mekkiseghier.TypeAndCommand.input;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.WinDef.HKL;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;

public final class KeyboardLayout {
    private final HKL hkl;
    private final long id;
    private final String name;
    private final Map<ScanCodeEntry, KeyTexts> texts;

    public KeyboardLayout( HKL hkl, String name, Map<ScanCodeEntry, KeyTexts> texts ) {
        this.hkl = Objects.requireNonNull( hkl, "hkl" );
        this.id = Pointer.nativeValue( Objects.requireNonNull( hkl.getPointer(), "hkl pointer" ) );
        this.name = name != null ? name : "";
        this.texts = texts != null ? Collections.unmodifiableMap( texts ) : Collections.emptyMap();
    }

    public HKL getHkl() {
        return hkl;
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Map<ScanCodeEntry, KeyTexts> getTexts() {
        return texts;
    }

    @Override
    public boolean equals( Object o ) {
        if ( this == o ) {
            return true;
        }
        if ( !( o instanceof KeyboardLayout other ) ) {
            return false;
        }
        return this.id == other.id;
    }

    @Override
    public int hashCode() {
        return Long.hashCode( id );
    }

    @Override
    public String toString() {
        return name;
    }
}
