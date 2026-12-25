package org.bukkit.profile;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated(since = "1.18.1")
public interface PlayerProfile extends Cloneable, ConfigurationSerializable {
    @Deprecated(since = "1.18.1")
    @Nullable
    UUID getUniqueId();

    @Nullable
    String getName();

    @NotNull
    PlayerTextures getTextures();

    void setTextures(@Nullable PlayerTextures var1);

    boolean isComplete();

    @NotNull
    CompletableFuture<? extends PlayerProfile> update();

    @NotNull
    PlayerProfile clone();
}
