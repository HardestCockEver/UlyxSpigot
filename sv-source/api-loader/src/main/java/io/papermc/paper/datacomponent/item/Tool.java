package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import io.papermc.paper.registry.set.RegistryKeySet;
import java.util.Collection;
import java.util.List;
import net.kyori.adventure.util.TriState;
import org.bukkit.block.BlockType;
import org.checkerframework.checker.index.qual.NonNegative;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
@NonExtendable
public interface Tool {
    @Contract(value = "-> new", pure = true)
    static Tool.Builder tool() {
        return ItemComponentTypesBridge.bridge().tool();
    }

    static Tool.Rule rule(RegistryKeySet<BlockType> blocks, @Nullable Float speed, TriState correctForDrops) {
        return ItemComponentTypesBridge.bridge().rule(blocks, speed, correctForDrops);
    }

    @Contract(pure = true)
    float defaultMiningSpeed();

    @Contract(pure = true)
    @NonNegative int damagePerBlock();

    @Contract(pure = true)
    @Unmodifiable List<Tool.Rule> rules();

    @Contract(pure = true)
    boolean canDestroyBlocksInCreative();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<Tool> {
        @Contract(value = "_ -> this", mutates = "this")
        Tool.Builder damagePerBlock(@NonNegative int var1);

        @Contract(value = "_ -> this", mutates = "this")
        Tool.Builder defaultMiningSpeed(float var1);

        @Contract(value = "_ -> this", mutates = "this")
        Tool.Builder addRule(Tool.Rule var1);

        @Contract(value = "_ -> this", mutates = "this")
        Tool.Builder canDestroyBlocksInCreative(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        Tool.Builder addRules(Collection<Tool.Rule> var1);
    }

    @Experimental
    @NonExtendable
    public interface Rule {
        RegistryKeySet<BlockType> blocks();

        @Nullable Float speed();

        TriState correctForDrops();
    }
}
