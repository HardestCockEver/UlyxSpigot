package org.bukkit.advancement;

import org.bukkit.ChatColor;
import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true)
public enum AdvancementDisplayType {
    TASK(ChatColor.GREEN),
    CHALLENGE(ChatColor.DARK_PURPLE),
    GOAL(ChatColor.GREEN);

    private final ChatColor color;

    private AdvancementDisplayType(ChatColor color) {
        this.color = color;
    }

    @NotNull
    public ChatColor getColor() {
        return this.color;
    }
}
