package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;

public interface Spellcaster extends Illager {
    @NotNull
    Spellcaster.Spell getSpell();

    void setSpell(@NotNull Spellcaster.Spell var1);

    public static enum Spell {
        NONE,
        SUMMON_VEX,
        FANGS,
        WOLOLO,
        DISAPPEAR,
        BLINDNESS;
    }
}
