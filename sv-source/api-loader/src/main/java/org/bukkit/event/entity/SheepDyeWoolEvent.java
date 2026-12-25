package org.bukkit.event.entity;

import io.papermc.paper.event.entity.EntityDyeEvent;
import org.bukkit.DyeColor;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class SheepDyeWoolEvent extends EntityDyeEvent {
    @Deprecated(since = "1.17.1", forRemoval = true)
    @Internal
    public SheepDyeWoolEvent(@NotNull Sheep sheep, @NotNull DyeColor color) {
        this(sheep, color, null);
    }

    @Internal
    public SheepDyeWoolEvent(@NotNull Sheep sheep, @NotNull DyeColor color, @Nullable Player player) {
        super(sheep, color, player);
    }

    @NotNull
    public Sheep getEntity() {
        return (Sheep)this.entity;
    }
}
