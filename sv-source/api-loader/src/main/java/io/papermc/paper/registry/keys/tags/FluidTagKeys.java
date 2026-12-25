package io.papermc.paper.registry.keys.tags;

import io.papermc.paper.annotation.GeneratedClass;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Key;
import org.bukkit.Fluid;
import org.jspecify.annotations.NullMarked;

@NullMarked
@GeneratedClass
public final class FluidTagKeys {
    public static final TagKey<Fluid> LAVA = create(Key.key("lava"));
    public static final TagKey<Fluid> WATER = create(Key.key("water"));

    private FluidTagKeys() {
    }

    public static TagKey<Fluid> create(Key key) {
        return TagKey.create(RegistryKey.FLUID, key);
    }
}
