package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Evoker extends Spellcaster {
    @Deprecated(since = "1.11.2")
    @NotNull
    Evoker.Spell getCurrentSpell();

    @Deprecated(since = "1.11.2")
    void setCurrentSpell(@Nullable Evoker.Spell var1);

    @Nullable
    Sheep getWololoTarget();

    void setWololoTarget(@Nullable Sheep var1);

    @Deprecated(since = "1.11.2")
    public static enum Spell {
        NONE,
        SUMMON,
        FANGS,
        WOLOLO,
        DISAPPEAR,
        BLINDNESS;
    }
}
