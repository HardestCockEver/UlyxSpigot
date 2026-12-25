package org.bukkit;

import com.google.common.collect.Maps;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

@Deprecated(forRemoval = true, since = "1.13")
public enum GrassSpecies {
    DEAD(0),
    NORMAL(1),
    FERN_LIKE(2);

    private final byte data;
    private static final Map<Byte, GrassSpecies> BY_DATA = Maps.newHashMap();

    private GrassSpecies(final int data) {
        this.data = (byte)data;
    }

    @Deprecated(since = "1.6.2")
    public byte getData() {
        return this.data;
    }

    @Deprecated(since = "1.6.2")
    @Nullable
    public static GrassSpecies getByData(byte data) {
        return BY_DATA.get(data);
    }

    static {
        for (GrassSpecies grassSpecies : values()) {
            BY_DATA.put(grassSpecies.getData(), grassSpecies);
        }
    }
}
