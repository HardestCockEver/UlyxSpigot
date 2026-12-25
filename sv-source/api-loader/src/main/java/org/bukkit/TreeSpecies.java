package org.bukkit;

import com.google.common.collect.Maps;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

@Deprecated(since = "1.19", forRemoval = true)
public enum TreeSpecies {
    GENERIC(0),
    REDWOOD(1),
    BIRCH(2),
    JUNGLE(3),
    ACACIA(4),
    DARK_OAK(5);

    private final byte data;
    private static final Map<Byte, TreeSpecies> BY_DATA = Maps.newHashMap();

    private TreeSpecies(final int data) {
        this.data = (byte)data;
    }

    @Deprecated(since = "1.6.2")
    public byte getData() {
        return this.data;
    }

    @Deprecated(since = "1.6.2")
    @Nullable
    public static TreeSpecies getByData(byte data) {
        return BY_DATA.get(data);
    }

    static {
        for (TreeSpecies species : values()) {
            BY_DATA.put(species.data, species);
        }
    }
}
