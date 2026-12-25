package com.destroystokyo.paper.event.profile;

import com.destroystokyo.paper.profile.ProfileProperty;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class PreLookupProfileEvent extends Event {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final String name;
    private @Nullable UUID uuid;
    private Set<ProfileProperty> properties = new HashSet<>();

    @Internal
    public PreLookupProfileEvent(String name) {
        super(!Bukkit.isPrimaryThread());
        this.name = name;
    }

    public String getName() {
        return this.name;
    }

    public @Nullable UUID getUUID() {
        return this.uuid;
    }

    public void setUUID(@Nullable UUID uuid) {
        this.uuid = uuid;
    }

    @Deprecated(forRemoval = true, since = "1.21.9")
    public Set<ProfileProperty> getProfileProperties() {
        return this.properties;
    }

    @Deprecated(forRemoval = true, since = "1.21.9")
    public void setProfileProperties(Set<ProfileProperty> properties) {
        this.properties = new HashSet<>();
        this.properties.addAll(properties);
    }

    @Deprecated(forRemoval = true, since = "1.21.9")
    public void addProfileProperties(Set<ProfileProperty> properties) {
        this.properties.addAll(properties);
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
