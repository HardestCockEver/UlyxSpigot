package io.papermc.paper.world.damagesource;

import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.LivingEntity;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
@NonExtendable
public interface CombatTracker {
    LivingEntity getEntity();

    List<CombatEntry> getCombatEntries();

    void setCombatEntries(List<CombatEntry> var1);

    @Nullable CombatEntry computeMostSignificantFall();

    boolean isInCombat();

    boolean isTakingDamage();

    int getCombatDuration();

    void addCombatEntry(CombatEntry var1);

    Component getDeathMessage();

    void resetCombatState();

    @Nullable FallLocationType calculateFallLocationType();
}
