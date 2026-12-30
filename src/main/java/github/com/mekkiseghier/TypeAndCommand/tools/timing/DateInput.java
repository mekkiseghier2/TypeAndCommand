package github.com.mekkiseghier.TypeAndCommand.tools.timing;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.chrono.IsoChronology;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses and formats user-entered dates across locale digit scripts and separator styles.
 */
final class DateInput {

    enum Order {
        DAY_FIRST, MONTH_FIRST, YEAR_FIRST
    }

    private static final Pattern Y_M_D = Pattern.compile( "([1-9]\\d{3})/(\\d{1,2})/(\\d{1,2})" );
    private static final Pattern D_M_Y = Pattern.compile( "(\\d{1,2})/(\\d{1,2})/([1-9]\\d{3})" );

    private DateInput() {
    }

    static Order localeOrder() {
        String pattern;
        try {
            pattern = DateTimeFormatterBuilder.getLocalizedDateTimePattern(
                    FormatStyle.SHORT, null, IsoChronology.INSTANCE, Locale.getDefault( Locale.Category.FORMAT )
            );
        }
        catch ( RuntimeException e ) {
            return Order.DAY_FIRST;
        }
        for ( char c : pattern.toCharArray() ) {
            if ( c == 'd' ) {
                return Order.DAY_FIRST;
            }
            if ( c == 'M' || c == 'L' ) {
                return Order.MONTH_FIRST;
            }
            if ( c == 'y' || c == 'u' ) {
                return Order.YEAR_FIRST;
            }
        }
        return Order.DAY_FIRST;
    }

    static LocalDate parse( String raw, Order order ) {
        if ( raw == null ) {
            return null;
        }
        String s = normalize( raw );

        Matcher m = Y_M_D.matcher( s );
        if ( m.matches() ) {
            return date( num( m, 1 ), num( m, 2 ), num( m, 3 ) );
        }

        m = D_M_Y.matcher( s );
        if ( m.matches() ) {
            int a = num( m, 1 );
            int b = num( m, 2 );
            int year = num( m, 3 );
            LocalDate first;
            LocalDate second;
            if ( order == Order.MONTH_FIRST ) {
                first = date( year, a, b );
                second = date( year, b, a );
            }
            else {
                first = date( year, b, a );
                second = date( year, a, b );
            }
            return first != null ? first : second;
        }
        return null;
    }

    static String format( LocalDate date, Order order ) {
        if ( date == null ) {
            return "";
        }
        int d = date.getDayOfMonth();
        int mo = date.getMonthValue();
        int y = date.getYear();
        return switch ( order ) {
            case MONTH_FIRST -> String.format( Locale.ROOT, "%02d/%02d/%04d", mo, d, y );
            case YEAR_FIRST -> String.format( Locale.ROOT, "%04d/%02d/%02d", y, mo, d );
            default -> String.format( Locale.ROOT, "%02d/%02d/%04d", d, mo, y );
        };
    }

    static String normalize( String raw ) {
        StringBuilder sb = new StringBuilder();
        boolean lastWasSeparator = false;
        for ( char c : raw.trim().toCharArray() ) {
            if ( Character.isDigit( c ) ) {
                sb.append( (char) ( '0' + Character.digit( c, 10 ) ) );
                lastWasSeparator = false;
            }
            else if ( c == '/' || c == '-' || c == '.' || Character.isWhitespace( c ) ) {
                if ( !lastWasSeparator ) {
                    sb.append( '/' );
                }
                lastWasSeparator = true;
            }
            else {
                sb.append( c );
                lastWasSeparator = false;
            }
        }
        return sb.toString();
    }

    private static int num( Matcher m, int group ) {
        return Integer.parseInt( m.group( group ) );
    }

    private static LocalDate date( int year, int month, int day ) {
        try {
            return LocalDate.of( year, month, day );
        }
        catch ( DateTimeException e ) {
            return null;
        }
    }
}
