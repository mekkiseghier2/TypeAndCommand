package github.com.mekkiseghier.TypeAndCommand.input;

/**
 * Simple holder for a key's unshifted, shifted, and AltGr labels.
 */
public class KeyTexts {
    public final String primary;
    public final String secondary;
    public final String tertiary;

    public KeyTexts( String primary, String secondary, String tertiary ) {
        this.primary = primary != null ? primary : "";
        this.tertiary = tertiary != null ? tertiary : "";
        if ( secondary == null || secondary.equals( this.primary.toUpperCase() ) ) {
            this.secondary = null;
        }
        else {
            this.secondary = secondary;
        }
    }
}
