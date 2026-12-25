package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.data.client.ClientTextureAsset;
import org.bukkit.entity.Wolf;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@Experimental
@NonExtendable
public interface WolfVariantRegistryEntry {
    ClientTextureAsset angryClientTextureAsset();

    ClientTextureAsset wildClientTextureAsset();

    ClientTextureAsset tameClientTextureAsset();

    @Experimental
    @NonExtendable
    public interface Builder extends WolfVariantRegistryEntry, RegistryBuilder<Wolf.Variant> {
        @Contract(value = "_ -> this", mutates = "this")
        WolfVariantRegistryEntry.Builder angryClientTextureAsset(ClientTextureAsset var1);

        @Contract(value = "_ -> this", mutates = "this")
        WolfVariantRegistryEntry.Builder wildClientTextureAsset(ClientTextureAsset var1);

        @Contract(value = "_ -> this", mutates = "this")
        WolfVariantRegistryEntry.Builder tameClientTextureAsset(ClientTextureAsset var1);
    }
}
