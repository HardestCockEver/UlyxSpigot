package io.papermc.paper.registry.keys;

import io.papermc.paper.annotation.GeneratedClass;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.Wolf;
import org.jspecify.annotations.NullMarked;

@NullMarked
@GeneratedClass
public final class WolfVariantKeys {
    public static final TypedKey<Wolf.Variant> ASHEN = create(Key.key("ashen"));
    public static final TypedKey<Wolf.Variant> BLACK = create(Key.key("black"));
    public static final TypedKey<Wolf.Variant> CHESTNUT = create(Key.key("chestnut"));
    public static final TypedKey<Wolf.Variant> PALE = create(Key.key("pale"));
    public static final TypedKey<Wolf.Variant> RUSTY = create(Key.key("rusty"));
    public static final TypedKey<Wolf.Variant> SNOWY = create(Key.key("snowy"));
    public static final TypedKey<Wolf.Variant> SPOTTED = create(Key.key("spotted"));
    public static final TypedKey<Wolf.Variant> STRIPED = create(Key.key("striped"));
    public static final TypedKey<Wolf.Variant> WOODS = create(Key.key("woods"));

    private WolfVariantKeys() {
    }

    public static TypedKey<Wolf.Variant> create(Key key) {
        return TypedKey.create(RegistryKey.WOLF_VARIANT, key);
    }
}
