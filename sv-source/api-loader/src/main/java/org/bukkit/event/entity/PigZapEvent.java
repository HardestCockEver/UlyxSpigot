package org.bukkit.event.entity;

import com.destroystokyo.paper.event.entity.EntityZapEvent;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.Pig;
import org.bukkit.entity.PigZombie;
import org.bukkit.event.Cancellable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PigZapEvent extends EntityZapEvent implements Cancellable {
    private final PigZombie zombifiedPiglin;
    private final LightningStrike bolt;
    private boolean cancelled;

    @Internal
    public PigZapEvent(@NotNull Pig pig, @NotNull LightningStrike bolt, @NotNull PigZombie zombifiedPiglin) {
        super(pig, bolt, zombifiedPiglin);
        this.bolt = bolt;
        this.zombifiedPiglin = zombifiedPiglin;
    }

    @NotNull
    public Pig getEntity() {
        return (Pig)this.entity;
    }

    @NotNull
    public LightningStrike getLightning() {
        return this.bolt;
    }

    @Deprecated(since = "1.13.2")
    @NotNull
    public PigZombie getPigZombie() {
        return this.zombifiedPiglin;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }
}
