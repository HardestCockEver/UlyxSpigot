package org.bukkit.entity;

import com.google.common.base.Preconditions;
import io.papermc.paper.entity.CollarColorable;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.Locale;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import org.bukkit.DyeColor;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.util.OldEnum;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.ScheduledForRemoval;

public interface Cat extends Tameable, Sittable, CollarColorable {
    @NotNull
    Cat.Type getCatType();

    void setCatType(@NotNull Cat.Type var1);

    @NotNull
    @Override
    DyeColor getCollarColor();

    @Override
    void setCollarColor(@NotNull DyeColor var1);

    void setLyingDown(boolean var1);

    boolean isLyingDown();

    void setHeadUp(boolean var1);

    boolean isHeadUp();

    public interface Type extends OldEnum<Cat.Type>, Keyed {
        Cat.Type ALL_BLACK = getType("all_black");
        Cat.Type BLACK = getType("black");
        Cat.Type BRITISH_SHORTHAIR = getType("british_shorthair");
        Cat.Type CALICO = getType("calico");
        Cat.Type JELLIE = getType("jellie");
        Cat.Type PERSIAN = getType("persian");
        Cat.Type RAGDOLL = getType("ragdoll");
        Cat.Type RED = getType("red");
        Cat.Type SIAMESE = getType("siamese");
        Cat.Type TABBY = getType("tabby");
        Cat.Type WHITE = getType("white");

        @NotNull
        private static Cat.Type getType(@NotNull @Value String key) {
            return RegistryAccess.registryAccess().getRegistry(RegistryKey.CAT_VARIANT).getOrThrow(Key.key("minecraft", key));
        }

        @Deprecated(since = "1.21", forRemoval = true)
        @NotNull
        @ScheduledForRemoval(inVersion = "1.22")
        static Cat.Type valueOf(@NotNull String name) {
            NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
            Cat.Type type = key == null ? null : RegistryAccess.registryAccess().getRegistry(RegistryKey.CAT_VARIANT).get(key);
            Preconditions.checkArgument(type != null, "No cat type found with the name %s", name);
            return type;
        }

        @Deprecated(since = "1.21", forRemoval = true)
        @NotNull
        @ScheduledForRemoval(inVersion = "1.22")
        static Cat.Type[] values() {
            return RegistryAccess.registryAccess().getRegistry(RegistryKey.CAT_VARIANT).stream().toArray(Cat.Type[]::new);
        }
    }
}
