package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.data.client.ClientTextureAsset;
import org.bukkit.entity.Cat;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@Experimental
@NonExtendable
public interface CatTypeRegistryEntry {
    ClientTextureAsset clientTextureAsset();

    @Experimental
    @NonExtendable
    public interface Builder extends CatTypeRegistryEntry, RegistryBuilder<Cat.Type> {
        @Contract(value = "_ -> this", mutates = "this")
        CatTypeRegistryEntry.Builder clientTextureAsset(ClientTextureAsset var1);
    }
}
