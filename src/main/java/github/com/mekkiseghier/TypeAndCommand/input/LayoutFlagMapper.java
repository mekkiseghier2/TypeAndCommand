package github.com.mekkiseghier.TypeAndCommand.input;

import github.com.mekkiseghier.TypeAndCommand.win32.Kernel32Ex;
import javafx.scene.image.Image;

import java.io.InputStream;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves and caches country flag icons per Win32 keyboard layout ID.
 */
public final class LayoutFlagMapper {
    private final Map<Long, String> flagMap = new ConcurrentHashMap<>();
    private final Map<String, Optional<Image>> imageCache = new ConcurrentHashMap<>();

    public void register( KeyboardLayout layout ) {
        if ( layout == null ) {
            return;
        }
        long id = layout.getId();
        int langId = (int) ( id & 0xFFFF );

        char[] buf = new char[ 85 ];
        int len = Kernel32Ex.INSTANCE.LCIDToLocaleName( langId, buf, buf.length, 0 );

        String countryCode = "";
        if ( len > 0 ) {
            int cleanLen = ( len <= buf.length && buf[ len - 1 ] == '\0' ) ? len - 1 : len;
            String localeName = new String( buf, 0, Math.max( 0, cleanLen ) ).trim();
            int hyphen = localeName.indexOf( '-' );
            if ( hyphen != -1 && hyphen < localeName.length() - 1 ) {
                countryCode = localeName.substring( hyphen + 1 ).toLowerCase();
                int lastHyphen = countryCode.lastIndexOf( '-' );
                if ( lastHyphen != -1 ) {
                    countryCode = countryCode.substring( lastHyphen + 1 );
                }
            }
        }

        if ( !countryCode.matches( "[a-z]{2}" ) ) {
            countryCode = getFallbackCode( langId );
        }

        flagMap.put( id, countryCode + ".png" );
    }

    public String getFlagFileName( KeyboardLayout layout ) {
        return layout != null ? flagMap.getOrDefault( layout.getId(), "un.png" ) : "un.png";
    }

    public Image getFlagImage( KeyboardLayout layout, String flagsDir ) {
        return getFlagImage( layout, flagsDir, 0, 0 );
    }

    public Image getFlagImage( KeyboardLayout layout, String flagsDir, double requestedWidth, double requestedHeight ) {
        String fileName = getFlagFileName( layout );
        String path = flagsDir + fileName;
        String key = requestedWidth > 0 && requestedHeight > 0
                     ? path + "@" + (int) Math.round( requestedWidth ) + "x" + (int) Math.round( requestedHeight )
                     : path;
        return imageCache.computeIfAbsent( key, k -> {
        try ( InputStream is = LayoutFlagMapper.class.getResourceAsStream( path ) ) {
            if ( is != null ) {
                Image img = requestedWidth > 0 && requestedHeight > 0
                            ? new Image( is, requestedWidth, requestedHeight, true, true )
                            : new Image( is );
                return Optional.of( img );
            }
            System.err.println( "Flag image not found: " + path );
        }
        catch ( Exception e ) {
            System.err.println( "Error loading flag: " + fileName );
        }
        return Optional.empty();
        } ).orElse( null );
    }

    private static String getFallbackCode( int langId ) {
        return switch ( langId ) {
            case 0x0401 -> "sa";
            case 0x0402 -> "bg";
            case 0x0403 -> "es";
            case 0x0404 -> "tw";
            case 0x0405 -> "cz";
            case 0x0406 -> "dk";
            case 0x0407 -> "de";
            case 0x0408 -> "gr";
            case 0x0409 -> "us";
            case 0x040A -> "es";
            case 0x040B -> "fi";
            case 0x040C -> "fr";
            case 0x040D -> "il";
            case 0x040E -> "hu";
            case 0x040F -> "is";
            case 0x0410 -> "it";
            case 0x0411 -> "jp";
            case 0x0412 -> "kr";
            case 0x0413 -> "nl";
            case 0x0414 -> "no";
            case 0x0415 -> "pl";
            case 0x0416 -> "br";
            case 0x0418 -> "ro";
            case 0x0419 -> "ru";
            case 0x041A -> "hr";
            case 0x041B -> "sk";
            case 0x041C -> "al";
            case 0x041D -> "se";
            case 0x041E -> "th";
            case 0x041F -> "tr";
            case 0x0420 -> "pk";
            case 0x0421 -> "id";
            case 0x0422 -> "ua";
            case 0x0423 -> "by";
            case 0x0424 -> "si";
            case 0x0425 -> "ee";
            case 0x0426 -> "lv";
            case 0x0427 -> "lt";
            case 0x0429 -> "ir";
            case 0x042A -> "vn";
            case 0x042B -> "am";
            case 0x042C -> "az";
            case 0x042F -> "mk";
            case 0x0436 -> "za";
            case 0x0438 -> "fo";
            case 0x043E -> "my";
            case 0x0439, 0x0445, 0x0446, 0x0447, 0x0449, 0x044A, 0x044B, 0x044E -> "in";
            case 0x0450 -> "mn";
            case 0x0451 -> "cn";
            case 0x0461 -> "np";
            case 0x0464 -> "ph";
            case 0x0C01 -> "eg";
            case 0x0C09 -> "au";
            case 0x0C0A -> "es";
            case 0x0C0C -> "ca";
            case 0x0809 -> "gb";
            case 0x080C -> "be";
            case 0x0816 -> "pt";
            case 0x1009 -> "ca";
            case 0x100C -> "ch";
            case 0x1401 -> "dz";
            case 0x1801 -> "ma";
            default -> "us";
        };
    }
}
