package io.papermc.paper.registry.keys;

import io.papermc.paper.annotation.GeneratedClass;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.Chicken;
import org.jspecify.annotations.NullMarked;

@NullMarked
@GeneratedClass
public final class ChickenVariantKeys {
    public static final TypedKey<Chicken.Variant> COLD = create(Key.key("cold"));
    public static final TypedKey<Chicken.Variant> TEMPERATE = create(Key.key("temperate"));
    public static final TypedKey<Chicken.Variant> WARM = create(Key.key("warm"));

    private ChickenVariantKeys() {
    }

    public static TypedKey<Chicken.Variant> create(Key key) {
        return TypedKey.create(RegistryKey.CHICKEN_VARIANT, key);
    }
}
