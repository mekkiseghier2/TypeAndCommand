package github.com.mekkiseghier.TypeAndCommand.tools.notepad;

import javafx.scene.text.TextAlignment;

 enum ParAlign {
    LEFT, CENTER, RIGHT, JUSTIFY
}

enum ListKind {
    NONE, BULLET, DASH, NUMBER, LETTER, ROMAN
}

/**
 * Immutable paragraph-level formatting: alignment, indent level, and list type.
 */
record ParStyle( ParAlign align, int indent, ListKind list ) {

    static final ParStyle DEFAULT = new ParStyle( ParAlign.LEFT, 0, ListKind.NONE );
    static final int MAX_INDENT = 8;
    static final double INDENT_PX = 28;

    ParStyle {
        indent = Math.max( 0, Math.min( MAX_INDENT, indent ) );
    }

    ParStyle withAlign( ParAlign a ) {
        return new ParStyle( a, indent, list );
    }

    ParStyle withIndent( int i ) {
        return new ParStyle( align, i, list );
    }

    ParStyle withList( ListKind l ) {
        return new ParStyle( align, indent, l );
    }

    boolean isDefault() {
        return equals( DEFAULT );
    }

    TextAlignment textAlignment() {
        return switch ( align ) {
            case LEFT -> TextAlignment.LEFT;
            case CENTER -> TextAlignment.CENTER;
            case RIGHT -> TextAlignment.RIGHT;
            case JUSTIFY -> TextAlignment.JUSTIFY;
        };
    }
}
