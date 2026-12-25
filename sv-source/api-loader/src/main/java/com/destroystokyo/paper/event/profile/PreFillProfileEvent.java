package com.destroystokyo.paper.event.profile;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import java.util.Collection;
import org.bukkit.Bukkit;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class PreFillProfileEvent extends Event {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final PlayerProfile profile;

    @Internal
    public PreFillProfileEvent(PlayerProfile profile) {
        super(!Bukkit.isPrimaryThread());
        this.profile = profile;
    }

    public PlayerProfile getPlayerProfile() {
        return this.profile;
    }

    public void setProperties(Collection<ProfileProperty> properties) {
        this.profile.setProperties(properties);
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
