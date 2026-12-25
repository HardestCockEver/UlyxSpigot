package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.data.client.ClientTextureAsset;
import org.bukkit.entity.Chicken;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@Experimental
@NonExtendable
public interface ChickenVariantRegistryEntry {
    ClientTextureAsset clientTextureAsset();

    ChickenVariantRegistryEntry.Model model();

    @Experimental
    @NonExtendable
    public interface Builder extends ChickenVariantRegistryEntry, RegistryBuilder<Chicken.Variant> {
        @Contract(value = "_ -> this", mutates = "this")
        ChickenVariantRegistryEntry.Builder clientTextureAsset(ClientTextureAsset var1);

        @Contract(value = "_ -> this", mutates = "this")
        ChickenVariantRegistryEntry.Builder model(ChickenVariantRegistryEntry.Model var1);
    }

    public static enum Model {
        NORMAL,
        COLD;
    }
}
