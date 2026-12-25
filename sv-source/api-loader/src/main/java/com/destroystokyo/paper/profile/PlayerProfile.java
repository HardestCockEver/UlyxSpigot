package com.destroystokyo.paper.profile;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.object.PlayerHeadObjectContents;
import net.kyori.adventure.text.object.PlayerHeadObjectContents.Builder;
import net.kyori.adventure.text.object.PlayerHeadObjectContents.SkinSource;
import org.bukkit.profile.PlayerTextures;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface PlayerProfile extends org.bukkit.profile.PlayerProfile, SkinSource {
    @Override
    @Nullable String getName();

    @Deprecated(forRemoval = true, since = "1.18.1")
    String setName(@Nullable String var1);

    @Nullable UUID getId();

    @Deprecated(forRemoval = true, since = "1.18.1")
    @Nullable UUID setId(@Nullable UUID var1);

    @Override
    PlayerTextures getTextures();

    @Override
    void setTextures(@Nullable PlayerTextures var1);

    Set<ProfileProperty> getProperties();

    boolean hasProperty(@Nullable String var1);

    void setProperty(ProfileProperty var1);

    void setProperties(Collection<ProfileProperty> var1);

    boolean removeProperty(@Nullable String var1);

    default boolean removeProperty(ProfileProperty property) {
        return this.removeProperty(property.getName());
    }

    default boolean removeProperties(Collection<ProfileProperty> properties) {
        boolean removed = false;

        for (ProfileProperty property : properties) {
            if (this.removeProperty(property)) {
                removed = true;
            }
        }

        return removed;
    }

    void clearProperties();

    @Override
    boolean isComplete();

    boolean completeFromCache();

    boolean completeFromCache(boolean var1);

    boolean completeFromCache(boolean var1, boolean var2);

    default boolean complete() {
        return this.complete(true);
    }

    boolean complete(boolean var1);

    boolean complete(boolean var1, boolean var2);

    @Override
    CompletableFuture<PlayerProfile> update();

    default boolean hasTextures() {
        return this.hasProperty("textures");
    }

    PlayerProfile clone();

    default void applySkinToPlayerHeadContents(Builder builder) {
        if (this.getProperties().isEmpty() && this.getName() != null != (this.getId() != null)) {
            if (this.getId() != null) {
                builder.id(this.getId());
            } else {
                builder.name(this.getName());
            }
        } else {
            builder.id(this.getId())
                .name(this.getName())
                .profileProperties(
                    this.getProperties().stream().map(prop -> PlayerHeadObjectContents.property(prop.getName(), prop.getValue(), prop.getSignature())).toList()
                );
        }
    }
}
