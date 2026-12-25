package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import io.papermc.paper.datacomponent.item.blocksattacks.DamageReduction;
import io.papermc.paper.datacomponent.item.blocksattacks.ItemDamageFunction;
import io.papermc.paper.registry.tag.TagKey;
import java.util.List;
import net.kyori.adventure.key.Key;
import org.bukkit.damage.DamageType;
import org.checkerframework.checker.index.qual.NonNegative;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
@NonExtendable
public interface BlocksAttacks {
    @Contract(value = "-> new", pure = true)
    static BlocksAttacks.Builder blocksAttacks() {
        return ItemComponentTypesBridge.bridge().blocksAttacks();
    }

    @Contract(pure = true)
    @NonNegative float blockDelaySeconds();

    @Contract(pure = true)
    @NonNegative float disableCooldownScale();

    @Contract(pure = true)
    List<DamageReduction> damageReductions();

    @Contract(pure = true)
    ItemDamageFunction itemDamage();

    @Contract(pure = true)
    @Nullable TagKey<DamageType> bypassedBy();

    @Contract(pure = true)
    @Nullable Key blockSound();

    @Contract(pure = true)
    @Nullable Key disableSound();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<BlocksAttacks> {
        @Contract(value = "_ -> this", mutates = "this")
        BlocksAttacks.Builder blockDelaySeconds(@NonNegative float var1);

        @Contract(value = "_ -> this", mutates = "this")
        BlocksAttacks.Builder disableCooldownScale(@NonNegative float var1);

        @Contract(value = "_ -> this", mutates = "this")
        BlocksAttacks.Builder addDamageReduction(DamageReduction var1);

        @Contract(value = "_ -> this", mutates = "this")
        BlocksAttacks.Builder damageReductions(List<DamageReduction> var1);

        @Contract(value = "_ -> this", mutates = "this")
        BlocksAttacks.Builder itemDamage(ItemDamageFunction var1);

        @Contract(value = "_ -> this", mutates = "this")
        BlocksAttacks.Builder bypassedBy(@Nullable TagKey<DamageType> var1);

        @Contract(value = "_ -> this", mutates = "this")
        BlocksAttacks.Builder blockSound(@Nullable Key var1);

        @Contract(value = "_ -> this", mutates = "this")
        BlocksAttacks.Builder disableSound(@Nullable Key var1);
    }
}
