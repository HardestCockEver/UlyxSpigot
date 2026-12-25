package org.bukkit.entity;

import org.bukkit.boss.BossBar;
import org.jetbrains.annotations.Nullable;

public interface Boss extends Entity {
    @Nullable
    BossBar getBossBar();
}
