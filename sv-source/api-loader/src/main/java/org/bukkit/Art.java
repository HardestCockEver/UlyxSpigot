package org.bukkit;

import com.google.common.base.Preconditions;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.Locale;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import net.kyori.adventure.text.Component;
import org.bukkit.util.OldEnum;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.ScheduledForRemoval;

public interface Art extends OldEnum<Art>, Keyed {
    Art ALBAN = getArt("alban");
    Art AZTEC = getArt("aztec");
    Art AZTEC2 = getArt("aztec2");
    Art BACKYARD = getArt("backyard");
    Art BAROQUE = getArt("baroque");
    Art BOMB = getArt("bomb");
    Art BOUQUET = getArt("bouquet");
    Art BURNING_SKULL = getArt("burning_skull");
    Art BUST = getArt("bust");
    Art CAVEBIRD = getArt("cavebird");
    Art CHANGING = getArt("changing");
    Art COTAN = getArt("cotan");
    Art COURBET = getArt("courbet");
    Art CREEBET = getArt("creebet");
    Art DENNIS = getArt("dennis");
    Art DONKEY_KONG = getArt("donkey_kong");
    Art EARTH = getArt("earth");
    Art ENDBOSS = getArt("endboss");
    Art FERN = getArt("fern");
    Art FIGHTERS = getArt("fighters");
    Art FINDING = getArt("finding");
    Art FIRE = getArt("fire");
    Art GRAHAM = getArt("graham");
    Art HUMBLE = getArt("humble");
    Art KEBAB = getArt("kebab");
    Art LOWMIST = getArt("lowmist");
    Art MATCH = getArt("match");
    Art MEDITATIVE = getArt("meditative");
    Art ORB = getArt("orb");
    Art OWLEMONS = getArt("owlemons");
    Art PASSAGE = getArt("passage");
    Art PIGSCENE = getArt("pigscene");
    Art PLANT = getArt("plant");
    Art POINTER = getArt("pointer");
    Art POND = getArt("pond");
    Art POOL = getArt("pool");
    Art PRAIRIE_RIDE = getArt("prairie_ride");
    Art SEA = getArt("sea");
    Art SKELETON = getArt("skeleton");
    Art SKULL_AND_ROSES = getArt("skull_and_roses");
    Art STAGE = getArt("stage");
    Art SUNFLOWERS = getArt("sunflowers");
    Art SUNSET = getArt("sunset");
    Art TIDES = getArt("tides");
    Art UNPACKED = getArt("unpacked");
    Art VOID = getArt("void");
    Art WANDERER = getArt("wanderer");
    Art WASTELAND = getArt("wasteland");
    Art WATER = getArt("water");
    Art WIND = getArt("wind");
    Art WITHER = getArt("wither");

    @NotNull
    private static Art getArt(@NotNull @Value String key) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.PAINTING_VARIANT).getOrThrow(Key.key("minecraft", key));
    }

    int getBlockWidth();

    int getBlockHeight();

    @Deprecated(since = "1.6.2", forRemoval = true)
    int getId();

    @Deprecated(since = "1.21", forRemoval = true)
    @NotNull
    @Override
    NamespacedKey getKey();

    @Deprecated(since = "1.21", forRemoval = true)
    @Override
    default @NotNull Key key() {
        return Keyed.super.key();
    }

    @Nullable Component title();

    @Nullable Component author();

    @NotNull Key assetId();

    @Deprecated(since = "1.6.2", forRemoval = true)
    @Nullable
    static Art getById(int id) {
        for (Art art : RegistryAccess.registryAccess().getRegistry(RegistryKey.PAINTING_VARIANT)) {
            if (id == art.getId()) {
                return art;
            }
        }

        return null;
    }

    @Deprecated(since = "1.21.3")
    @Nullable
    static Art getByName(@NotNull String name) {
        Preconditions.checkArgument(name != null, "Name cannot be null");
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        return key == null ? null : Bukkit.getUnsafe().get(RegistryKey.PAINTING_VARIANT, key);
    }

    @Deprecated(since = "1.21.3", forRemoval = true)
    @NotNull
    @ScheduledForRemoval(inVersion = "1.22")
    static Art valueOf(@NotNull String name) {
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        Art art = key == null ? null : Bukkit.getUnsafe().get(RegistryKey.PAINTING_VARIANT, key);
        Preconditions.checkArgument(art != null, "No art found with the name %s", name);
        return art;
    }

    @Deprecated(since = "1.21.3", forRemoval = true)
    @NotNull
    @ScheduledForRemoval(inVersion = "1.22")
    static Art[] values() {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.PAINTING_VARIANT).stream().toArray(Art[]::new);
    }
}
