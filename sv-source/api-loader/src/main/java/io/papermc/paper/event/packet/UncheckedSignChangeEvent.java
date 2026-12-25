package io.papermc.paper.event.packet;

import io.papermc.paper.math.BlockPosition;
import java.util.Collections;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
public class UncheckedSignChangeEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final BlockPosition editedBlockPosition;
    private final Side side;
    private final List<Component> lines;
    private boolean cancelled;

    @Internal
    public UncheckedSignChangeEvent(Player editor, BlockPosition editedBlockPosition, Side side, List<Component> lines) {
        super(editor);
        this.editedBlockPosition = editedBlockPosition;
        this.side = side;
        this.lines = lines;
    }

    public BlockPosition getEditedBlockPosition() {
        return this.editedBlockPosition;
    }

    public Side getSide() {
        return this.side;
    }

    public @Unmodifiable List<Component> lines() {
        return Collections.unmodifiableList(this.lines);
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
