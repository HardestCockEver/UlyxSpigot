package org.bukkit.block.banner;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import io.papermc.paper.registry.RegistryKey;
import java.util.Map;
import java.util.NoSuchElementException;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.configuration.serialization.SerializableAs;
import org.jetbrains.annotations.NotNull;

@SerializableAs("Pattern")
public class Pattern implements ConfigurationSerializable {
    private static final String COLOR = "color";
    private static final String PATTERN = "pattern";
    private final DyeColor color;
    private final PatternType pattern;

    public Pattern(@NotNull DyeColor color, @NotNull PatternType pattern) {
        this.color = color;
        this.pattern = pattern;
    }

    public Pattern(@NotNull Map<String, Object> map) {
        this.color = DyeColor.legacyValueOf(getString(map, "color"));
        String value = getString(map, "pattern");
        PatternType patternType = PatternType.getByIdentifier(value);
        if (patternType == null) {
            patternType = Bukkit.getUnsafe().get(RegistryKey.BANNER_PATTERN, NamespacedKey.fromString(value));
        }

        Preconditions.checkNotNull(patternType, "Pattern type for key %s cannot be null", value);
        this.pattern = patternType;
    }

    private static String getString(@NotNull Map<?, ?> map, @NotNull Object key) {
        Object str = map.get(key);
        if (str instanceof String) {
            return (String)str;
        } else {
            throw new NoSuchElementException(map + " does not contain " + key);
        }
    }

    @NotNull
    @Override
    public Map<String, Object> serialize() {
        return ImmutableMap.of("color", this.color.toString(), "pattern", this.pattern.getKey().toString());
    }

    @NotNull
    public DyeColor getColor() {
        return this.color;
    }

    @NotNull
    public PatternType getPattern() {
        return this.pattern;
    }

    @Override
    public int hashCode() {
        int hash = 3;
        hash = 97 * hash + (this.color != null ? this.color.hashCode() : 0);
        return 97 * hash + (this.pattern != null ? this.pattern.hashCode() : 0);
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        } else if (this.getClass() != obj.getClass()) {
            return false;
        } else {
            Pattern other = (Pattern)obj;
            return this.color == other.color && this.pattern == other.pattern;
        }
    }
}
