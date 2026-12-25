package org.spigotmc.event.player;

import org.bukkit.Location;
import org.bukkit.Warning;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

@Warning(
    value = true,
    reason = "Listening to this event causes the player to be created early. Using the player from this event will result in undefined behavior. Prefer AsyncPlayerSpawnLocationEvent."
)
@Deprecated(since = "1.21.9", forRemoval = true)
public class PlayerSpawnLocationEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private Location spawnLocation;

    public PlayerSpawnLocationEvent(@NotNull Player player, @NotNull Location spawnLocation) {
        super(player);
        this.spawnLocation = spawnLocation;
    }

    @NotNull
    public Location getSpawnLocation() {
        return this.spawnLocation;
    }

    public void setSpawnLocation(@NotNull Location location) {
        this.spawnLocation = location.clone();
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
