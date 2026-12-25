package org.bukkit.inventory.meta.trim;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import net.kyori.adventure.text.Component;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Translatable;
import org.jetbrains.annotations.NotNull;

public interface TrimMaterial extends Keyed, Translatable {
    TrimMaterial AMETHYST = getTrimMaterial("amethyst");
    TrimMaterial COPPER = getTrimMaterial("copper");
    TrimMaterial DIAMOND = getTrimMaterial("diamond");
    TrimMaterial EMERALD = getTrimMaterial("emerald");
    TrimMaterial GOLD = getTrimMaterial("gold");
    TrimMaterial IRON = getTrimMaterial("iron");
    TrimMaterial LAPIS = getTrimMaterial("lapis");
    TrimMaterial NETHERITE = getTrimMaterial("netherite");
    TrimMaterial QUARTZ = getTrimMaterial("quartz");
    TrimMaterial REDSTONE = getTrimMaterial("redstone");
    TrimMaterial RESIN = getTrimMaterial("resin");

    @NotNull
    private static TrimMaterial getTrimMaterial(@NotNull @Value String key) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.TRIM_MATERIAL).getOrThrow(Key.key("minecraft", key));
    }

    @NotNull Component description();

    @Deprecated(forRemoval = true)
    @NotNull
    @Override
    String getTranslationKey();

    @Deprecated(forRemoval = true, since = "1.20.4")
    @Override
    @NotNull NamespacedKey getKey();

    @Deprecated(forRemoval = true, since = "1.20.4")
    @Override
    default @NotNull Key key() {
        return Keyed.super.key();
    }
}
