package io.papermc.paper.event.entity;

import org.bukkit.entity.FishHook;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class FishHookStateChangeEvent extends EntityEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final FishHook.HookState newHookState;

    @Internal
    public FishHookStateChangeEvent(FishHook entity, FishHook.HookState newHookState) {
        super(entity);
        this.newHookState = newHookState;
    }

    public FishHook.HookState getNewHookState() {
        return this.newHookState;
    }

    public FishHook getEntity() {
        return (FishHook)super.getEntity();
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
