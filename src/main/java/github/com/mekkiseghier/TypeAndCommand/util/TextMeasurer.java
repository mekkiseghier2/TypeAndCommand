package github.com.mekkiseghier.TypeAndCommand.util;

import javafx.scene.text.Font;
import javafx.scene.text.Text;

/**
 * Lightweight FX-thread text bounds measurement helper.
 */
public final class TextMeasurer {
    private final Text helper = new Text();

    public double computeWidth( String text, Font font ) {
        helper.setText( text == null ? "" : text );
        helper.setFont( font );
        helper.setWrappingWidth( 0 );
        return helper.getLayoutBounds().getWidth();
    }

    public double computeHeight( String text, Font font, double wrappingWidth ) {
        helper.setText( text == null ? "" : text );
        helper.setFont( font );
        helper.setWrappingWidth( wrappingWidth );
        return helper.getLayoutBounds().getHeight();
    }
}
