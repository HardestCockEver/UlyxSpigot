package io.papermc.paper.registry.keys;

import io.papermc.paper.annotation.GeneratedClass;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.Wolf;
import org.jspecify.annotations.NullMarked;

@NullMarked
@GeneratedClass
public final class WolfSoundVariantKeys {
    public static final TypedKey<Wolf.SoundVariant> ANGRY = create(Key.key("angry"));
    public static final TypedKey<Wolf.SoundVariant> BIG = create(Key.key("big"));
    public static final TypedKey<Wolf.SoundVariant> CLASSIC = create(Key.key("classic"));
    public static final TypedKey<Wolf.SoundVariant> CUTE = create(Key.key("cute"));
    public static final TypedKey<Wolf.SoundVariant> GRUMPY = create(Key.key("grumpy"));
    public static final TypedKey<Wolf.SoundVariant> PUGLIN = create(Key.key("puglin"));
    public static final TypedKey<Wolf.SoundVariant> SAD = create(Key.key("sad"));

    private WolfSoundVariantKeys() {
    }

    public static TypedKey<Wolf.SoundVariant> create(Key key) {
        return TypedKey.create(RegistryKey.WOLF_SOUND_VARIANT, key);
    }
}
