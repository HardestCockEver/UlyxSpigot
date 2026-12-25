package org.bukkit.block;

import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.SkullType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Skull extends TileState {
    @Nullable
    ResolvableProfile getProfile();

    void setProfile(@Nullable ResolvableProfile var1);

    @Deprecated(since = "1.21.9")
    boolean hasOwner();

    @Deprecated(since = "1.9.4")
    @Nullable
    String getOwner();

    @Deprecated(since = "1.9.4")
    @Contract("null -> false")
    boolean setOwner(@Nullable String var1);

    @Deprecated(since = "1.21.9")
    @Nullable
    OfflinePlayer getOwningPlayer();

    @Deprecated(since = "1.21.9")
    void setOwningPlayer(@NotNull OfflinePlayer var1);

    @Deprecated(since = "1.21.9")
    void setPlayerProfile(@NotNull PlayerProfile var1);

    @Deprecated(since = "1.21.9")
    @Nullable
    PlayerProfile getPlayerProfile();

    @Deprecated
    @Nullable
    PlayerProfile getOwnerProfile();

    @Deprecated
    void setOwnerProfile(@Nullable PlayerProfile var1);

    @Nullable
    NamespacedKey getNoteBlockSound();

    void setNoteBlockSound(@Nullable NamespacedKey var1);

    @Deprecated(since = "1.13")
    @NotNull
    BlockFace getRotation();

    @Deprecated(since = "1.13")
    void setRotation(@NotNull BlockFace var1);

    @Deprecated(since = "1.13", forRemoval = true)
    @NotNull
    SkullType getSkullType();

    @Deprecated(since = "1.13", forRemoval = true)
    @Contract("_ -> fail")
    void setSkullType(SkullType var1);

    @Nullable
    Component customName();

    void customName(@Nullable Component var1);
}
