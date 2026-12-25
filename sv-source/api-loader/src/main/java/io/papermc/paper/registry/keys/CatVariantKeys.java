package io.papermc.paper.registry.keys;

import io.papermc.paper.annotation.GeneratedClass;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.Cat;
import org.jspecify.annotations.NullMarked;

@NullMarked
@GeneratedClass
public final class CatVariantKeys {
    public static final TypedKey<Cat.Type> ALL_BLACK = create(Key.key("all_black"));
    public static final TypedKey<Cat.Type> BLACK = create(Key.key("black"));
    public static final TypedKey<Cat.Type> BRITISH_SHORTHAIR = create(Key.key("british_shorthair"));
    public static final TypedKey<Cat.Type> CALICO = create(Key.key("calico"));
    public static final TypedKey<Cat.Type> JELLIE = create(Key.key("jellie"));
    public static final TypedKey<Cat.Type> PERSIAN = create(Key.key("persian"));
    public static final TypedKey<Cat.Type> RAGDOLL = create(Key.key("ragdoll"));
    public static final TypedKey<Cat.Type> RED = create(Key.key("red"));
    public static final TypedKey<Cat.Type> SIAMESE = create(Key.key("siamese"));
    public static final TypedKey<Cat.Type> TABBY = create(Key.key("tabby"));
    public static final TypedKey<Cat.Type> WHITE = create(Key.key("white"));

    private CatVariantKeys() {
    }

    public static TypedKey<Cat.Type> create(Key key) {
        return TypedKey.create(RegistryKey.CAT_VARIANT, key);
    }
}
