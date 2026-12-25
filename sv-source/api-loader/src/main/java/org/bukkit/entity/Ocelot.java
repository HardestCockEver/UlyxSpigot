package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Ocelot extends Animals {
    boolean isTrusting();

    void setTrusting(boolean var1);

    @Deprecated(since = "1.19.4")
    @NotNull
    Ocelot.Type getCatType();

    @Deprecated(since = "1.19.4")
    void setCatType(@NotNull Ocelot.Type var1);

    @Deprecated(since = "1.14")
    public static enum Type {
        WILD_OCELOT(0),
        BLACK_CAT(1),
        RED_CAT(2),
        SIAMESE_CAT(3);

        private static final Ocelot.Type[] types = new Ocelot.Type[values().length];
        private final int id;

        private Type(int id) {
            this.id = id;
        }

        @Deprecated(since = "1.6.2", forRemoval = true)
        public int getId() {
            return this.id;
        }

        @Deprecated(since = "1.6.2", forRemoval = true)
        @Nullable
        public static Ocelot.Type getType(int id) {
            return id >= types.length ? null : types[id];
        }

        static {
            for (Ocelot.Type type : values()) {
                types[type.getId()] = type;
            }
        }
    }
}
