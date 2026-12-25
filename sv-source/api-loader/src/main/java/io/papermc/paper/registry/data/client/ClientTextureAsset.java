package io.papermc.paper.registry.data.client;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@Experimental
@NonExtendable
public interface ClientTextureAsset {
    Key identifier();

    Key texturePath();

    @Contract("_,_ -> new")
    static ClientTextureAsset clientTextureAsset(Key identifier, Key texturePath) {
        return new ClientTextureAssetImpl(identifier, texturePath);
    }

    @Contract("_ -> new")
    static ClientTextureAsset clientTextureAsset(Key identifier) {
        return new ClientTextureAssetImpl(identifier, ClientTextureAssetImpl.pathFromIdentifier(identifier));
    }

    @Contract("_ -> new")
    static ClientTextureAsset clientTextureAsset(@KeyPattern String identifier) {
        return clientTextureAsset(Key.key(identifier));
    }
}
