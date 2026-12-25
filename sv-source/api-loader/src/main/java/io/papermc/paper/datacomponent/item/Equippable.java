package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.BuildableDataComponent;
import io.papermc.paper.datacomponent.DataComponentBuilder;
import io.papermc.paper.registry.set.RegistryKeySet;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
@NonExtendable
public interface Equippable extends BuildableDataComponent<Equippable, Equippable.Builder> {
    @Contract(value = "_ -> new", pure = true)
    static Equippable.Builder equippable(EquipmentSlot slot) {
        return ItemComponentTypesBridge.bridge().equippable(slot);
    }

    @Contract(pure = true)
    EquipmentSlot slot();

    @Contract(pure = true)
    Key equipSound();

    @Contract(pure = true)
    @Nullable Key assetId();

    @Contract(pure = true)
    @Nullable Key cameraOverlay();

    @Contract(pure = true)
    @Nullable RegistryKeySet<EntityType> allowedEntities();

    @Contract(pure = true)
    boolean dispensable();

    @Contract(pure = true)
    boolean swappable();

    @Contract(pure = true)
    boolean damageOnHurt();

    @Contract(pure = true)
    boolean equipOnInteract();

    @Contract(pure = true)
    boolean canBeSheared();

    @Contract(pure = true)
    Key shearSound();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<Equippable> {
        @Contract(value = "_ -> this", mutates = "this")
        Equippable.Builder equipSound(Key var1);

        @Contract(value = "_ -> this", mutates = "this")
        Equippable.Builder assetId(@Nullable Key var1);

        @Contract(value = "_ -> this", mutates = "this")
        Equippable.Builder cameraOverlay(@Nullable Key var1);

        @Contract(value = "_ -> this", mutates = "this")
        Equippable.Builder allowedEntities(@Nullable RegistryKeySet<EntityType> var1);

        @Contract(value = "_ -> this", mutates = "this")
        Equippable.Builder dispensable(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        Equippable.Builder swappable(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        Equippable.Builder damageOnHurt(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        Equippable.Builder equipOnInteract(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        Equippable.Builder canBeSheared(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        Equippable.Builder shearSound(Key var1);
    }
}
