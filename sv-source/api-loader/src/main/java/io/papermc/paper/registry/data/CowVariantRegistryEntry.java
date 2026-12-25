package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.data.client.ClientTextureAsset;
import org.bukkit.entity.Cow;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@Experimental
@NonExtendable
public interface CowVariantRegistryEntry {
    ClientTextureAsset clientTextureAsset();

    CowVariantRegistryEntry.Model model();

    @Experimental
    @NonExtendable
    public interface Builder extends CowVariantRegistryEntry, RegistryBuilder<Cow.Variant> {
        @Contract(value = "_ -> this", mutates = "this")
        CowVariantRegistryEntry.Builder clientTextureAsset(ClientTextureAsset var1);

        @Contract(value = "_ -> this", mutates = "this")
        CowVariantRegistryEntry.Builder model(CowVariantRegistryEntry.Model var1);
    }

    public static enum Model {
        NORMAL,
        COLD,
        WARM;
    }
}
