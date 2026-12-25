package org.bukkit;

import com.google.common.base.Preconditions;
import io.papermc.paper.registry.RegistryKey;
import java.util.Locale;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import org.bukkit.util.OldEnum;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.ScheduledForRemoval;

public interface Fluid extends OldEnum<Fluid>, Keyed {
    Fluid EMPTY = getFluid("empty");
    Fluid FLOWING_LAVA = getFluid("flowing_lava");
    Fluid FLOWING_WATER = getFluid("flowing_water");
    Fluid LAVA = getFluid("lava");
    Fluid WATER = getFluid("water");

    @NotNull
    private static Fluid getFluid(@NotNull @Value String key) {
        return Registry.FLUID.getOrThrow(Key.key("minecraft", key));
    }

    @Deprecated(since = "1.21.3", forRemoval = true)
    @NotNull
    @ScheduledForRemoval(inVersion = "1.22")
    static Fluid valueOf(@NotNull String name) {
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        Fluid fluid = key == null ? null : Bukkit.getUnsafe().get(RegistryKey.FLUID, key);
        Preconditions.checkArgument(fluid != null, "No fluid found with the name %s", name);
        return fluid;
    }

    @Deprecated(since = "1.21.3", forRemoval = true)
    @NotNull
    @ScheduledForRemoval(inVersion = "1.22")
    static Fluid[] values() {
        return Registry.FLUID.stream().toArray(Fluid[]::new);
    }
}
