package io.papermc.paper.datacomponent.item;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import io.papermc.paper.datacomponent.DataComponentBuilder;
import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.object.PlayerHeadObjectContents.SkinSource;
import org.bukkit.profile.PlayerTextures;
import org.intellij.lang.annotations.Pattern;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
@NonExtendable
public interface ResolvableProfile extends SkinSource {
    @Contract(value = "_ -> new", pure = true)
    static ResolvableProfile resolvableProfile(PlayerProfile profile) {
        return ItemComponentTypesBridge.bridge().resolvableProfile(profile);
    }

    @Contract(value = "-> new", pure = true)
    static ResolvableProfile.Builder resolvableProfile() {
        return ItemComponentTypesBridge.bridge().resolvableProfile();
    }

    @Contract(pure = true)
    @Nullable UUID uuid();

    @Contract(pure = true)
    @Nullable String name();

    @Contract(pure = true)
    @Unmodifiable Collection<ProfileProperty> properties();

    @Contract(pure = true)
    boolean dynamic();

    @Contract(pure = true)
    CompletableFuture<PlayerProfile> resolve();

    @Contract(pure = true)
    ResolvableProfile.SkinPatch skinPatch();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<ResolvableProfile> {
        @Contract(value = "_ -> this", mutates = "this")
        ResolvableProfile.Builder name(@Pattern("^[!-~]{0,16}$") @Nullable String var1);

        @Contract(value = "_ -> this", mutates = "this")
        ResolvableProfile.Builder uuid(@Nullable UUID var1);

        @Contract(value = "_ -> this", mutates = "this")
        ResolvableProfile.Builder addProperty(ProfileProperty var1);

        @Contract(value = "_ -> this", mutates = "this")
        ResolvableProfile.Builder addProperties(Collection<ProfileProperty> var1);

        @Contract(value = "_ -> this", mutates = "this")
        ResolvableProfile.Builder skinPatch(ResolvableProfile.SkinPatch var1);

        @Contract(value = "_ -> this", mutates = "this")
        ResolvableProfile.Builder skinPatch(Consumer<ResolvableProfile.SkinPatchBuilder> var1);
    }

    @Experimental
    @NonExtendable
    public interface SkinPatch {
        static ResolvableProfile.SkinPatch empty() {
            final class Holder {
                static final ResolvableProfile.SkinPatch INSTANCE = ItemComponentTypesBridge.bridge().emptySkinPatch();
            }

            return Holder.INSTANCE;
        }

        @Contract(value = "-> new", pure = true)
        static ResolvableProfile.SkinPatchBuilder skinPatch() {
            return ItemComponentTypesBridge.bridge().skinPatch();
        }

        @Nullable Key body();

        @Nullable Key cape();

        @Nullable Key elytra();

        PlayerTextures.@Nullable SkinModel model();

        default boolean isEmpty() {
            return this.body() == null && this.cape() == null && this.elytra() == null && this.model() == null;
        }
    }

    @Experimental
    @NonExtendable
    public interface SkinPatchBuilder extends DataComponentBuilder<ResolvableProfile.SkinPatch> {
        @Contract(value = "_ -> this", mutates = "this")
        ResolvableProfile.SkinPatchBuilder body(@Nullable Key var1);

        @Contract(value = "_ -> this", mutates = "this")
        ResolvableProfile.SkinPatchBuilder cape(@Nullable Key var1);

        @Contract(value = "_ -> this", mutates = "this")
        ResolvableProfile.SkinPatchBuilder elytra(@Nullable Key var1);

        @Contract(value = "_ -> this", mutates = "this")
        ResolvableProfile.SkinPatchBuilder model(PlayerTextures.@Nullable SkinModel var1);
    }
}
