package org.bukkit.packs;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ResourcePack {
    @NotNull
    UUID getId();

    @NotNull
    String getUrl();

    @Nullable
    String getHash();

    @Nullable
    String getPrompt();

    boolean isRequired();
}
