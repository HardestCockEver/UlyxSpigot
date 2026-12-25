package org.bukkit.inventory.meta.components;

import java.util.Collection;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Experimental;

@Experimental
public interface ToolComponent extends ConfigurationSerializable {
    float getDefaultMiningSpeed();

    void setDefaultMiningSpeed(float var1);

    int getDamagePerBlock();

    void setDamagePerBlock(int var1);

    @NotNull
    List<ToolComponent.ToolRule> getRules();

    void setRules(@NotNull List<ToolComponent.ToolRule> var1);

    @NotNull
    ToolComponent.ToolRule addRule(@NotNull Material var1, @Nullable Float var2, @Nullable Boolean var3);

    @NotNull
    ToolComponent.ToolRule addRule(@NotNull Collection<Material> var1, @Nullable Float var2, @Nullable Boolean var3);

    @NotNull
    ToolComponent.ToolRule addRule(@NotNull Tag<Material> var1, @Nullable Float var2, @Nullable Boolean var3);

    boolean removeRule(@NotNull ToolComponent.ToolRule var1);

    public interface ToolRule extends ConfigurationSerializable {
        @NotNull
        Collection<Material> getBlocks();

        void setBlocks(@NotNull Material var1);

        void setBlocks(@NotNull Collection<Material> var1);

        void setBlocks(@NotNull Tag<Material> var1);

        @Nullable
        Float getSpeed();

        void setSpeed(@Nullable Float var1);

        @Nullable
        Boolean isCorrectForDrops();

        void setCorrectForDrops(@Nullable Boolean var1);
    }
}
