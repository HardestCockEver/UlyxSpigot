package io.papermc.paper.event.player;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class PlayerChangeBeaconEffectEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Block beacon;
    private @Nullable PotionEffectType primary;
    private @Nullable PotionEffectType secondary;
    private boolean consumeItem = true;
    private boolean cancelled;

    @Internal
    public PlayerChangeBeaconEffectEvent(Player player, @Nullable PotionEffectType primary, @Nullable PotionEffectType secondary, Block beacon) {
        super(player);
        this.primary = primary;
        this.secondary = secondary;
        this.beacon = beacon;
    }

    public @Nullable PotionEffectType getPrimary() {
        return this.primary;
    }

    public void setPrimary(@Nullable PotionEffectType primary) {
        this.primary = primary;
    }

    public @Nullable PotionEffectType getSecondary() {
        return this.secondary;
    }

    public void setSecondary(@Nullable PotionEffectType secondary) {
        this.secondary = secondary;
    }

    public Block getBeacon() {
        return this.beacon;
    }

    public boolean willConsumeItem() {
        return this.consumeItem;
    }

    public void setConsumeItem(boolean consumeItem) {
        this.consumeItem = consumeItem;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
