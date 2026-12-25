package org.bukkit.event.player;

import net.kyori.adventure.text.Component;
import org.bukkit.advancement.Advancement;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerAdvancementDoneEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Advancement advancement;
    private Component message;

    @Deprecated(since = "1.21.5", forRemoval = true)
    @Internal
    public PlayerAdvancementDoneEvent(@NotNull Player player, @NotNull Advancement advancement) {
        this(player, advancement, null);
    }

    @Internal
    public PlayerAdvancementDoneEvent(@NotNull Player player, @NotNull Advancement advancement, @Nullable Component message) {
        super(player);
        this.advancement = advancement;
        this.message = message;
    }

    @NotNull
    public Advancement getAdvancement() {
        return this.advancement;
    }

    @Nullable
    public Component message() {
        return this.message;
    }

    public void message(@Nullable Component message) {
        this.message = message;
    }

    @NotNull
    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
