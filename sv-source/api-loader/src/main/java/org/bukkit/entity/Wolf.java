package org.bukkit.entity;

import io.papermc.paper.entity.CollarColorable;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import org.bukkit.DyeColor;
import org.bukkit.Keyed;
import org.jetbrains.annotations.NotNull;

public interface Wolf extends Tameable, Sittable, CollarColorable {
    boolean isAngry();

    void setAngry(boolean var1);

    @NotNull
    @Override
    DyeColor getCollarColor();

    @Override
    void setCollarColor(@NotNull DyeColor var1);

    boolean isWet();

    float getTailAngle();

    boolean isInterested();

    void setInterested(boolean var1);

    @NotNull
    Wolf.Variant getVariant();

    void setVariant(@NotNull Wolf.Variant var1);

    @NotNull
    Wolf.SoundVariant getSoundVariant();

    void setSoundVariant(@NotNull Wolf.SoundVariant var1);

    public interface SoundVariant extends Keyed {
        Wolf.SoundVariant ANGRY = getSoundVariant("angry");
        Wolf.SoundVariant BIG = getSoundVariant("big");
        Wolf.SoundVariant CLASSIC = getSoundVariant("classic");
        Wolf.SoundVariant CUTE = getSoundVariant("cute");
        Wolf.SoundVariant GRUMPY = getSoundVariant("grumpy");
        Wolf.SoundVariant PUGLIN = getSoundVariant("puglin");
        Wolf.SoundVariant SAD = getSoundVariant("sad");

        @NotNull
        private static Wolf.SoundVariant getSoundVariant(@NotNull @Value String key) {
            return RegistryAccess.registryAccess().getRegistry(RegistryKey.WOLF_SOUND_VARIANT).getOrThrow(Key.key("minecraft", key));
        }
    }

    public interface Variant extends Keyed {
        Wolf.Variant ASHEN = getVariant("ashen");
        Wolf.Variant BLACK = getVariant("black");
        Wolf.Variant CHESTNUT = getVariant("chestnut");
        Wolf.Variant PALE = getVariant("pale");
        Wolf.Variant RUSTY = getVariant("rusty");
        Wolf.Variant SNOWY = getVariant("snowy");
        Wolf.Variant SPOTTED = getVariant("spotted");
        Wolf.Variant STRIPED = getVariant("striped");
        Wolf.Variant WOODS = getVariant("woods");

        @NotNull
        private static Wolf.Variant getVariant(@NotNull @Value String key) {
            return RegistryAccess.registryAccess().getRegistry(RegistryKey.WOLF_VARIANT).getOrThrow(Key.key("minecraft", key));
        }
    }
}
