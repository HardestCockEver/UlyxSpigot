package io.papermc.paper.registry.keys;

import io.papermc.paper.annotation.GeneratedClass;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.Pig;
import org.jspecify.annotations.NullMarked;

@NullMarked
@GeneratedClass
public final class PigVariantKeys {
    public static final TypedKey<Pig.Variant> COLD = create(Key.key("cold"));
    public static final TypedKey<Pig.Variant> TEMPERATE = create(Key.key("temperate"));
    public static final TypedKey<Pig.Variant> WARM = create(Key.key("warm"));

    private PigVariantKeys() {
    }

    public static TypedKey<Pig.Variant> create(Key key) {
        return TypedKey.create(RegistryKey.PIG_VARIANT, key);
    }
}
