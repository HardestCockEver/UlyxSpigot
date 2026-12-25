package org.bukkit.block.data.type;

import org.bukkit.block.data.Orientable;
import org.jetbrains.annotations.NotNull;

public interface CreakingHeart extends Orientable {
    @Deprecated(since = "1.21.5", forRemoval = true)
    default boolean isActive() {
        return this.getCreakingHeartState() != CreakingHeart.State.UPROOTED;
    }

    @Deprecated(since = "1.21.5", forRemoval = true)
    default void setActive(boolean active) {
        this.setCreakingHeartState(active ? CreakingHeart.State.AWAKE : CreakingHeart.State.UPROOTED);
    }

    @NotNull
    CreakingHeart.State getCreakingHeartState();

    void setCreakingHeartState(@NotNull CreakingHeart.State var1);

    boolean isNatural();

    void setNatural(boolean var1);

    public static enum State {
        UPROOTED,
        DORMANT,
        AWAKE;
    }
}
