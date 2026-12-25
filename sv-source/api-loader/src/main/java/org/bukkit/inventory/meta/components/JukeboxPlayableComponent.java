package org.bukkit.inventory.meta.components;

import org.bukkit.JukeboxSong;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Experimental;

@Experimental
public interface JukeboxPlayableComponent extends ConfigurationSerializable {
    @Nullable
    JukeboxSong getSong();

    @NotNull
    NamespacedKey getSongKey();

    void setSong(@NotNull JukeboxSong var1);

    void setSongKey(@NotNull NamespacedKey var1);

    @Deprecated(since = "1.21.5", forRemoval = true)
    @Contract("-> true")
    default boolean isShowInTooltip() {
        return true;
    }

    @Deprecated(since = "1.21.5", forRemoval = true)
    default void setShowInTooltip(boolean show) {
    }
}
