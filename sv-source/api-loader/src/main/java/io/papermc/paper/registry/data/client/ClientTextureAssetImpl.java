package io.papermc.paper.registry.data.client;

import net.kyori.adventure.key.Key;
import org.intellij.lang.annotations.Subst;
import org.jspecify.annotations.NullMarked;

@NullMarked
record ClientTextureAssetImpl(Key identifier, Key texturePath) implements ClientTextureAsset {
    static Key pathFromIdentifier(@Subst("") Key identifier) {
        return Key.key(identifier.namespace(), "textures/" + identifier.value() + ".png");
    }
}
