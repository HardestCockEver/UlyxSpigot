package org.bukkit.block;

import java.util.HashMap;
import java.util.Map;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public enum PistonMoveReaction {
    MOVE(0),
    BREAK(1),
    BLOCK(2),
    IGNORE(3),
    PUSH_ONLY(4);

    private int id;
    private static Map<Integer, PistonMoveReaction> byId = new HashMap<>();

    private PistonMoveReaction(int id) {
        this.id = id;
    }

    @Internal
    public int getId() {
        return this.id;
    }

    @Internal
    @Nullable
    public static PistonMoveReaction getById(int id) {
        return byId.get(id);
    }

    static {
        for (PistonMoveReaction reaction : values()) {
            byId.put(reaction.id, reaction);
        }
    }
}
