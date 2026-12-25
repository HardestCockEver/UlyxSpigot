package org.bukkit.inventory.meta;

import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface SkullMeta extends ItemMeta {
    @Deprecated(since = "1.12.1")
    @Nullable
    String getOwner();

    boolean hasOwner();

    @Deprecated(since = "1.12.1")
    boolean setOwner(@Nullable String var1);

    void setPlayerProfile(@Nullable PlayerProfile var1);

    @Nullable
    PlayerProfile getPlayerProfile();

    @Nullable
    OfflinePlayer getOwningPlayer();

    boolean setOwningPlayer(@Nullable OfflinePlayer var1);

    @Deprecated
    @Nullable
    PlayerProfile getOwnerProfile();

    @Deprecated
    void setOwnerProfile(@Nullable PlayerProfile var1);

    void setNoteBlockSound(@Nullable NamespacedKey var1);

    @Nullable
    NamespacedKey getNoteBlockSound();

    @NotNull
    SkullMeta clone();
}
