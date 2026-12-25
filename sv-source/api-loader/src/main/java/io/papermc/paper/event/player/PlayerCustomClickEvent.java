package io.papermc.paper.event.player;

import io.papermc.paper.connection.PlayerCommonConnection;
import io.papermc.paper.dialog.DialogResponseView;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.nbt.api.BinaryTagHolder;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
@NonExtendable
public abstract class PlayerCustomClickEvent extends Event {
    private final Key identifier;
    private final PlayerCommonConnection commonConnection;

    @Internal
    protected PlayerCustomClickEvent(Key identifier, PlayerCommonConnection commonConnection) {
        this.identifier = identifier;
        this.commonConnection = commonConnection;
    }

    public final Key getIdentifier() {
        return this.identifier;
    }

    public abstract @Nullable BinaryTagHolder getTag();

    public abstract @Nullable DialogResponseView getDialogResponseView();

    public final PlayerCommonConnection getCommonConnection() {
        return this.commonConnection;
    }

    @Override
    public HandlerList getHandlers() {
        return getHandlerList();
    }

    public static HandlerList getHandlerList() {
        final class Holder {
            private static final HandlerList HANDLER_LIST = new HandlerList();
        }

        return Holder.HANDLER_LIST;
    }
}
