package com.destroystokyo.paper.event.entity;

import org.bukkit.entity.Slime;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class SlimeWanderEvent extends SlimePathfindEvent {
    @Internal
    public SlimeWanderEvent(Slime slime) {
        super(slime);
    }
}
