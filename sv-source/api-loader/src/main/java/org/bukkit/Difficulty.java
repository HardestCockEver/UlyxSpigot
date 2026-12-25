package org.bukkit;

import com.google.common.collect.Maps;
import java.util.Locale;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public enum Difficulty implements net.kyori.adventure.translation.Translatable {
    PEACEFUL(0),
    EASY(1),
    NORMAL(2),
    HARD(3);

    private final int value;
    private static final Map<Integer, Difficulty> BY_ID = Maps.newHashMap();

    private Difficulty(final int value) {
        this.value = value;
    }

    @Internal
    public int getValue() {
        return this.value;
    }

    @NotNull
    public String translationKey() {
        return "options.difficulty." + this.name().toLowerCase(Locale.ENGLISH);
    }

    @Internal
    @Nullable
    public static Difficulty getByValue(int value) {
        return BY_ID.get(value);
    }

    static {
        for (Difficulty diff : values()) {
            BY_ID.put(diff.value, diff);
        }
    }
}
