package org.bukkit;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.util.Index;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.configuration.serialization.SerializableAs;
import org.jetbrains.annotations.NotNull;

@SerializableAs("Firework")
public final class FireworkEffect implements ConfigurationSerializable {
    private static final String FLICKER = "flicker";
    private static final String TRAIL = "trail";
    private static final String COLORS = "colors";
    private static final String FADE_COLORS = "fade-colors";
    private static final String TYPE = "type";
    private final boolean flicker;
    private final boolean trail;
    private final ImmutableList<Color> colors;
    private final ImmutableList<Color> fadeColors;
    private final FireworkEffect.Type type;
    private String string = null;

    @NotNull
    public static FireworkEffect.Builder builder() {
        return new FireworkEffect.Builder();
    }

    FireworkEffect(
        boolean flicker, boolean trail, @NotNull ImmutableList<Color> colors, @NotNull ImmutableList<Color> fadeColors, @NotNull FireworkEffect.Type type
    ) {
        this.flicker = flicker;
        this.trail = trail;
        this.colors = colors;
        this.fadeColors = fadeColors;
        this.type = type;
    }

    public boolean hasFlicker() {
        return this.flicker;
    }

    public boolean hasTrail() {
        return this.trail;
    }

    @NotNull
    public List<Color> getColors() {
        return this.colors;
    }

    @NotNull
    public List<Color> getFadeColors() {
        return this.fadeColors;
    }

    @NotNull
    public FireworkEffect.Type getType() {
        return this.type;
    }

    @NotNull
    public static ConfigurationSerializable deserialize(@NotNull Map<String, Object> map) {
        FireworkEffect.Type type = FireworkEffect.Type.valueOf((String)map.get("type"));
        return builder()
            .flicker((Boolean)map.get("flicker"))
            .trail((Boolean)map.get("trail"))
            .withColor((Iterable<?>)map.get("colors"))
            .withFade((Iterable<?>)map.get("fade-colors"))
            .with(type)
            .build();
    }

    @NotNull
    @Override
    public Map<String, Object> serialize() {
        return ImmutableMap.of("flicker", this.flicker, "trail", this.trail, "colors", this.colors, "fade-colors", this.fadeColors, "type", this.type.name());
    }

    @Override
    public String toString() {
        String string = this.string;
        return string == null ? (this.string = "FireworkEffect:" + this.serialize()) : string;
    }

    @Override
    public int hashCode() {
        int PRIME = 31;
        int TRUE = 1231;
        int FALSE = 1237;
        int hash = 1;
        hash = hash * 31 + (this.flicker ? 1231 : 1237);
        hash = hash * 31 + (this.trail ? 1231 : 1237);
        hash = hash * 31 + this.type.hashCode();
        hash = hash * 31 + this.colors.hashCode();
        return hash * 31 + this.fadeColors.hashCode();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        } else {
            return !(obj instanceof FireworkEffect that)
                ? false
                : this.flicker == that.flicker
                    && this.trail == that.trail
                    && this.type == that.type
                    && this.colors.equals(that.colors)
                    && this.fadeColors.equals(that.fadeColors);
        }
    }

    public static final class Builder {
        boolean flicker = false;
        boolean trail = false;
        final com.google.common.collect.ImmutableList.Builder<Color> colors = ImmutableList.builder();
        com.google.common.collect.ImmutableList.Builder<Color> fadeColors = null;
        FireworkEffect.Type type = FireworkEffect.Type.BALL;

        Builder() {
        }

        @NotNull
        public FireworkEffect.Builder with(@NotNull FireworkEffect.Type type) throws IllegalArgumentException {
            Preconditions.checkArgument(type != null, "Cannot have null type");
            this.type = type;
            return this;
        }

        @NotNull
        public FireworkEffect.Builder withFlicker() {
            this.flicker = true;
            return this;
        }

        @NotNull
        public FireworkEffect.Builder flicker(boolean flicker) {
            this.flicker = flicker;
            return this;
        }

        @NotNull
        public FireworkEffect.Builder withTrail() {
            this.trail = true;
            return this;
        }

        @NotNull
        public FireworkEffect.Builder trail(boolean trail) {
            this.trail = trail;
            return this;
        }

        @NotNull
        public FireworkEffect.Builder withColor(@NotNull Color color) throws IllegalArgumentException {
            Preconditions.checkArgument(color != null, "Cannot have null color");
            this.colors.add(color);
            return this;
        }

        @NotNull
        public FireworkEffect.Builder withColor(@NotNull Color... colors) throws IllegalArgumentException {
            Preconditions.checkArgument(colors != null, "Cannot have null colors");
            if (colors.length == 0) {
                return this;
            } else {
                com.google.common.collect.ImmutableList.Builder<Color> list = this.colors;

                for (Color color : colors) {
                    Preconditions.checkArgument(color != null, "Color cannot be null");
                    list.add(color);
                }

                return this;
            }
        }

        @NotNull
        public FireworkEffect.Builder withColor(@NotNull Iterable<?> colors) throws IllegalArgumentException {
            Preconditions.checkArgument(colors != null, "Cannot have null colors");
            com.google.common.collect.ImmutableList.Builder<Color> list = this.colors;

            for (Object color : colors) {
                if (!(color instanceof Color)) {
                    throw new IllegalArgumentException(color + " is not a Color in " + colors);
                }

                list.add((Color)color);
            }

            return this;
        }

        @NotNull
        public FireworkEffect.Builder withFade(@NotNull Color color) throws IllegalArgumentException {
            Preconditions.checkArgument(color != null, "Cannot have null color");
            if (this.fadeColors == null) {
                this.fadeColors = ImmutableList.builder();
            }

            this.fadeColors.add(color);
            return this;
        }

        @NotNull
        public FireworkEffect.Builder withFade(@NotNull Color... colors) throws IllegalArgumentException {
            Preconditions.checkArgument(colors != null, "Cannot have null colors");
            if (colors.length == 0) {
                return this;
            } else {
                com.google.common.collect.ImmutableList.Builder<Color> list = this.fadeColors;
                if (list == null) {
                    list = this.fadeColors = ImmutableList.builder();
                }

                for (Color color : colors) {
                    Preconditions.checkArgument(color != null, "Color cannot be null");
                    list.add(color);
                }

                return this;
            }
        }

        @NotNull
        public FireworkEffect.Builder withFade(@NotNull Iterable<?> colors) throws IllegalArgumentException {
            Preconditions.checkArgument(colors != null, "Cannot have null colors");
            com.google.common.collect.ImmutableList.Builder<Color> list = this.fadeColors;
            if (list == null) {
                list = this.fadeColors = ImmutableList.builder();
            }

            for (Object color : colors) {
                if (!(color instanceof Color)) {
                    throw new IllegalArgumentException(color + " is not a Color in " + colors);
                }

                list.add((Color)color);
            }

            return this;
        }

        @NotNull
        public FireworkEffect build() {
            return new FireworkEffect(
                this.flicker, this.trail, this.colors.build(), this.fadeColors == null ? ImmutableList.of() : this.fadeColors.build(), this.type
            );
        }
    }

    public static enum Type implements net.kyori.adventure.translation.Translatable {
        BALL("small_ball"),
        BALL_LARGE("large_ball"),
        STAR("star"),
        BURST("burst"),
        CREEPER("creeper");

        public static final Index<String, FireworkEffect.Type> NAMES = Index.create(FireworkEffect.Type.class, type -> type.name);
        private final String name;

        private Type(final String name) {
            this.name = name;
        }

        @NotNull
        public String translationKey() {
            return "item.minecraft.firework_star.shape." + this.name;
        }
    }
}
