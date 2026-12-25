package org.bukkit.entity;

import java.util.UUID;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Projectile extends Entity {
    @Nullable
    ProjectileSource getShooter();

    void setShooter(@Nullable ProjectileSource var1);

    @Deprecated(since = "1.20.2", forRemoval = true)
    boolean doesBounce();

    @Deprecated(since = "1.20.2", forRemoval = true)
    void setBounce(boolean var1);

    boolean hasLeftShooter();

    void setHasLeftShooter(boolean var1);

    boolean hasBeenShot();

    void setHasBeenShot(boolean var1);

    boolean canHitEntity(@NotNull Entity var1);

    void hitEntity(@NotNull Entity var1);

    void hitEntity(@NotNull Entity var1, @NotNull Vector var2);

    @Nullable
    UUID getOwnerUniqueId();
}
