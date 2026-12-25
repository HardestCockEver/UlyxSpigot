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

public interface TrimPattern extends Keyed, Translatable {
    TrimPattern BOLT = getTrimPattern("bolt");
    TrimPattern COAST = getTrimPattern("coast");
    TrimPattern DUNE = getTrimPattern("dune");
    TrimPattern EYE = getTrimPattern("eye");
    TrimPattern FLOW = getTrimPattern("flow");
    TrimPattern HOST = getTrimPattern("host");
    TrimPattern RAISER = getTrimPattern("raiser");
    TrimPattern RIB = getTrimPattern("rib");
    TrimPattern SENTRY = getTrimPattern("sentry");
    TrimPattern SHAPER = getTrimPattern("shaper");
    TrimPattern SILENCE = getTrimPattern("silence");
    TrimPattern SNOUT = getTrimPattern("snout");
    TrimPattern SPIRE = getTrimPattern("spire");
    TrimPattern TIDE = getTrimPattern("tide");
    TrimPattern VEX = getTrimPattern("vex");
    TrimPattern WARD = getTrimPattern("ward");
    TrimPattern WAYFINDER = getTrimPattern("wayfinder");
    TrimPattern WILD = getTrimPattern("wild");

    @NotNull
    private static TrimPattern getTrimPattern(@NotNull @Value String key) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.TRIM_PATTERN).getOrThrow(Key.key("minecraft", key));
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
