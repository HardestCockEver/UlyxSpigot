package org.bukkit.entity;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ExperienceOrb extends Entity {
    int getExperience();

    void setExperience(int var1);

    int getCount();

    void setCount(int var1);

    @Deprecated
    default boolean isFromBottle() {
        return this.getSpawnReason() == ExperienceOrb.SpawnReason.EXP_BOTTLE;
    }

    @Nullable
    UUID getTriggerEntityId();

    @Nullable
    UUID getSourceEntityId();

    @NotNull
    ExperienceOrb.SpawnReason getSpawnReason();

    public static enum SpawnReason {
        PLAYER_DEATH,
        ENTITY_DEATH,
        FURNACE,
        BREED,
        VILLAGER_TRADE,
        FISHING,
        BLOCK_BREAK,
        CUSTOM,
        EXP_BOTTLE,
        GRINDSTONE,
        UNKNOWN;
    }
}
