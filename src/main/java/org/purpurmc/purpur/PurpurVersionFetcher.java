package org.purpurmc.purpur;

import com.destroystokyo.paper.util.VersionFetcher;
import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.framework.qual.DefaultQualifier;

/** Retain Purpur's VersionFetcher contract without querying upstream Purpur builds. */
@DefaultQualifier(NonNull.class)
public class PurpurVersionFetcher implements VersionFetcher {
    private static final String PROJECT;

    static {
        PROJECT = "https://github.com/HardestCockEver/UlyxSpigot";
    }

    public PurpurVersionFetcher() {
    }

    public int distance() {
        return -2;
    }

    @Override
    public long getCacheTime() {
        return 720000L;
    }

    @Override
    public Component getVersionMessage() {
        return Component.text("UlyxSpigot updates: " + PROJECT);
    }
}
