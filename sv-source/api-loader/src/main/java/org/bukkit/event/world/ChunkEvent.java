package org.bukkit.event.world;

import org.bukkit.Chunk;
import org.jetbrains.annotations.NotNull;

public abstract class ChunkEvent extends WorldEvent {
    protected Chunk chunk;

    protected ChunkEvent(@NotNull Chunk chunk) {
        super(chunk.getWorld());
        this.chunk = chunk;
    }

    @NotNull
    public Chunk getChunk() {
        return this.chunk;
    }
}
