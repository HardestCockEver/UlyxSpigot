package org.bukkit.entity;

import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Interaction extends Entity {
    float getInteractionWidth();

    void setInteractionWidth(float var1);

    float getInteractionHeight();

    void setInteractionHeight(float var1);

    boolean isResponsive();

    void setResponsive(boolean var1);

    @Nullable
    Interaction.PreviousInteraction getLastAttack();

    @Nullable
    Interaction.PreviousInteraction getLastInteraction();

    public interface PreviousInteraction {
        @NotNull
        OfflinePlayer getPlayer();

        long getTimestamp();
    }
}
