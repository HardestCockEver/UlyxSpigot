package io.papermc.paper.event.player;

import com.destroystokyo.paper.profile.PlayerProfile;
import net.kyori.adventure.text.Component;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class PlayerServerFullCheckEvent extends Event {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final PlayerProfile profile;
    private Component kickMessage;
    private boolean allow;

    @Internal
    public PlayerServerFullCheckEvent(PlayerProfile profile, Component kickMessage, boolean shouldKick) {
        this.profile = profile;
        this.kickMessage = kickMessage;
        this.allow = !shouldKick;
    }

    @Contract(pure = true)
    public Component kickMessage() {
        return this.kickMessage;
    }

    public void deny(Component kickMessage) {
        this.kickMessage = kickMessage;
        this.allow = false;
    }

    public PlayerProfile getPlayerProfile() {
        return this.profile;
    }

    public void allow(boolean allow) {
        this.allow = allow;
    }

    public boolean isAllowed() {
        return this.allow;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
