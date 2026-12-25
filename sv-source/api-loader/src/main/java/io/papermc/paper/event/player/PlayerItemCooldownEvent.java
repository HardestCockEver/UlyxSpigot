package io.papermc.paper.event.player;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class PlayerItemCooldownEvent extends PlayerItemGroupCooldownEvent {
    private final Material type;

    @Internal
    public PlayerItemCooldownEvent(Player player, Material type, NamespacedKey cooldownGroup, int cooldown) {
        super(player, cooldownGroup, cooldown);
        this.type = type;
    }

    public Material getType() {
        return this.type;
    }
}
