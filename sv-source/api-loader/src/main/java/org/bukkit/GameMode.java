package org.bukkit;

import com.google.common.collect.Maps;
import java.util.Locale;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public enum GameMode implements net.kyori.adventure.translation.Translatable {
    CREATIVE(1),
    SURVIVAL(0),
    ADVENTURE(2),
    SPECTATOR(3);

    private final int value;
    private static final Map<Integer, GameMode> BY_ID = Maps.newHashMap();
    private final String translationKey;

    @NotNull
    public String translationKey() {
        return this.translationKey;
    }

    private GameMode(final int value) {
        this.value = value;
        this.translationKey = "gameMode." + this.name().toLowerCase(Locale.ENGLISH);
    }

    @Internal
    public int getValue() {
        return this.value;
    }

    @Internal
    @Nullable
    public static GameMode getByValue(int value) {
        return BY_ID.get(value);
    }

    public boolean isInvulnerable() {
        return this == CREATIVE || this == SPECTATOR;
    }

    static {
        for (GameMode mode : values()) {
            BY_ID.put(mode.getValue(), mode);
        }
    }
}
