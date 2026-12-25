package org.bukkit.event.entity;

import org.bukkit.entity.Villager;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class VillagerCareerChangeEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private Villager.Profession profession;
    private final VillagerCareerChangeEvent.ChangeReason reason;
    private boolean cancelled;

    @Internal
    public VillagerCareerChangeEvent(
        @NotNull Villager villager, @NotNull Villager.Profession profession, @NotNull VillagerCareerChangeEvent.ChangeReason reason
    ) {
        super(villager);
        this.profession = profession;
        this.reason = reason;
    }

    @NotNull
    public Villager getEntity() {
        return (Villager)this.entity;
    }

    @NotNull
    public Villager.Profession getProfession() {
        return this.profession;
    }

    public void setProfession(@NotNull Villager.Profession profession) {
        this.profession = profession;
    }

    @NotNull
    public VillagerCareerChangeEvent.ChangeReason getReason() {
        return this.reason;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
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

    public static enum ChangeReason {
        LOSING_JOB,
        EMPLOYED;
    }
}
