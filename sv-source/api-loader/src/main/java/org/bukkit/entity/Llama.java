package org.bukkit.entity;

import com.destroystokyo.paper.entity.RangedEntity;
import org.bukkit.inventory.LlamaInventory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Llama extends ChestedHorse, RangedEntity {
    @NotNull
    Llama.Color getColor();

    void setColor(@NotNull Llama.Color var1);

    int getStrength();

    void setStrength(int var1);

    @NotNull
    LlamaInventory getInventory();

    boolean inCaravan();

    void joinCaravan(@NotNull Llama var1);

    void leaveCaravan();

    @Nullable
    Llama getCaravanHead();

    boolean hasCaravanTail();

    @Nullable
    Llama getCaravanTail();

    public static enum Color {
        CREAMY,
        WHITE,
        BROWN,
        GRAY;
    }
}
