package org.bukkit.map;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class MapCursorCollection {
    private List<MapCursor> cursors = new ArrayList<>();

    public int size() {
        return this.cursors.size();
    }

    @NotNull
    public MapCursor getCursor(int index) {
        return this.cursors.get(index);
    }

    public boolean removeCursor(@NotNull MapCursor cursor) {
        return this.cursors.remove(cursor);
    }

    @NotNull
    public MapCursor addCursor(@NotNull MapCursor cursor) {
        this.cursors.add(cursor);
        return cursor;
    }

    @NotNull
    public MapCursor addCursor(int x, int y, byte direction) {
        return this.addCursor(x, y, direction, (byte)0, true);
    }

    @Deprecated(since = "1.6.2")
    @NotNull
    public MapCursor addCursor(int x, int y, byte direction, byte type) {
        return this.addCursor(x, y, direction, type, true);
    }

    @Deprecated(since = "1.6.2")
    @NotNull
    public MapCursor addCursor(int x, int y, byte direction, byte type, boolean visible) {
        return this.addCursor(new MapCursor((byte)x, (byte)y, direction, type, visible));
    }

    @Deprecated(since = "1.13")
    @NotNull
    public MapCursor addCursor(int x, int y, byte direction, byte type, boolean visible, @Nullable String caption) {
        return this.addCursor(new MapCursor((byte)x, (byte)y, direction, type, visible, caption));
    }

    @Deprecated
    @NotNull
    public MapCursor addCursor(int x, int y, byte direction, byte type, boolean visible, @Nullable Component caption) {
        return this.addCursor(new MapCursor((byte)x, (byte)y, direction, type, visible, caption));
    }
}
