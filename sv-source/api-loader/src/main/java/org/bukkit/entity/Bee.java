package org.bukkit.entity;

import net.kyori.adventure.util.TriState;
import org.bukkit.Location;
import org.checkerframework.checker.index.qual.NonNegative;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Bee extends Animals {
    @Nullable
    Location getHive();

    void setHive(@Nullable Location var1);

    @Nullable
    Location getFlower();

    void setFlower(@Nullable Location var1);

    boolean hasNectar();

    void setHasNectar(boolean var1);

    boolean hasStung();

    void setHasStung(boolean var1);

    int getAnger();

    void setAnger(int var1);

    int getCannotEnterHiveTicks();

    void setCannotEnterHiveTicks(int var1);

    void setRollingOverride(@NotNull TriState var1);

    @NotNull
    TriState getRollingOverride();

    boolean isRolling();

    void setCropsGrownSincePollination(int var1);

    int getCropsGrownSincePollination();

    void setTicksSincePollination(int var1);

    int getTicksSincePollination();

    void setTimeSinceSting(@NonNegative int var1);

    int getTimeSinceSting();
}
