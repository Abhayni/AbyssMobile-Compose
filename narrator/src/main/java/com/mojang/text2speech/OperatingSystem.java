package com.mojang.text2speech;

/**
 * The library's own system switch. Mods and loaders name it, and once the
 * silent narrator took the library's place (1.10.16) its absence stopped the
 * game with ClassNotFoundException. On the phone there is no voice to pick.
 */
public enum OperatingSystem {
    LINUX,
    WINDOWS,
    MAC_OS,
    UNSUPPORTED;

    public static OperatingSystem get() {
        return UNSUPPORTED;
    }
}
