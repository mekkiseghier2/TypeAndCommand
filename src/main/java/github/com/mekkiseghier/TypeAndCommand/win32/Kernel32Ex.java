package github.com.mekkiseghier.TypeAndCommand.win32;

import com.sun.jna.Native;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.win32.W32APIOptions;

public interface Kernel32Ex extends Kernel32 {
    Kernel32Ex INSTANCE = Native.load( "kernel32", Kernel32Ex.class, W32APIOptions.UNICODE_OPTIONS );

    int GetLocaleInfoW( int Locale, int LCType, char[] lpLCData, int cchData );

    int LCIDToLocaleName( int Locale, char[] lpName, int cchName, int dwFlags );

    int GetCurrentThreadId();
}
