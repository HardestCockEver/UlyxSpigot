package com.destroystokyo.paper.event.entity;

import org.bukkit.entity.Slime;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class SlimeSwimEvent extends SlimeWanderEvent {
    @Internal
    public SlimeSwimEvent(Slime slime) {
        super(slime);
    }
}
