package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.data.client.ClientTextureAsset;
import org.bukkit.entity.Frog;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@Experimental
@NonExtendable
public interface FrogVariantRegistryEntry {
    ClientTextureAsset clientTextureAsset();

    @Experimental
    @NonExtendable
    public interface Builder extends FrogVariantRegistryEntry, RegistryBuilder<Frog.Variant> {
        @Contract(value = "_ -> this", mutates = "this")
        FrogVariantRegistryEntry.Builder clientTextureAsset(ClientTextureAsset var1);
    }
}
