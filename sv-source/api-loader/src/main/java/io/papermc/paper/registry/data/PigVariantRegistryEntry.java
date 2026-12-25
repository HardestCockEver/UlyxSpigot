package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.data.client.ClientTextureAsset;
import org.bukkit.entity.Pig;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@Experimental
@NonExtendable
public interface PigVariantRegistryEntry {
    ClientTextureAsset clientTextureAsset();

    PigVariantRegistryEntry.Model model();

    @Experimental
    @NonExtendable
    public interface Builder extends PigVariantRegistryEntry, RegistryBuilder<Pig.Variant> {
        @Contract(value = "_ -> this", mutates = "this")
        PigVariantRegistryEntry.Builder clientTextureAsset(ClientTextureAsset var1);

        @Contract(value = "_ -> this", mutates = "this")
        PigVariantRegistryEntry.Builder model(PigVariantRegistryEntry.Model var1);
    }

    public static enum Model {
        NORMAL,
        COLD;
    }
}
