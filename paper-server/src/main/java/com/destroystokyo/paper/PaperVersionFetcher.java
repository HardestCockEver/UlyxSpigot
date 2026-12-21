package com.destroystokyo.paper;

import com.destroystokyo.paper.util.VersionFetcher;
import net.kyori.adventure.text.Component;

/** Retain the upstream entry points; upstream build numbers cannot identify fork updates. */
public class PaperVersionFetcher implements VersionFetcher {
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("UlyxSpigot");
    private static final String PROJECT = "https://github.com/HardestCockEver/UlyxSpigot";

    @Override public long getCacheTime() { return 720000L; }

    @Override public Component getVersionMessage() {
        return Component.text("UlyxSpigot updates: " + PROJECT);
    }

    public static void getUpdateStatusStartupMessage() {
        LOGGER.info("Check for UlyxSpigot updates at {}", PROJECT);
    }
}
