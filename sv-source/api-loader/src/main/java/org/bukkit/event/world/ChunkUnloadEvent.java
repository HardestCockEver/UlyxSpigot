package org.bukkit.event.world;

import org.bukkit.Chunk;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class ChunkUnloadEvent extends ChunkEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private boolean saveChunk;

    @Internal
    public ChunkUnloadEvent(@NotNull Chunk chunk) {
        this(chunk, true);
    }

    @Internal
    public ChunkUnloadEvent(@NotNull Chunk chunk, boolean save) {
        super(chunk);
        this.saveChunk = save;
    }

    public boolean isSaveChunk() {
        return this.saveChunk;
    }

    public void setSaveChunk(boolean saveChunk) {
        this.saveChunk = saveChunk;
    }

    @NotNull
    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
