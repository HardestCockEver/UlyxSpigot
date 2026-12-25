package org.bukkit.projectiles;

import java.util.function.Consumer;
import org.bukkit.entity.Projectile;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ProjectileSource {
    @NotNull
    default <T extends Projectile> T launchProjectile(@NotNull Class<? extends T> projectile) {
        return this.launchProjectile(projectile, null);
    }

    @NotNull
    default <T extends Projectile> T launchProjectile(@NotNull Class<? extends T> projectile, @Nullable Vector velocity) {
        return this.launchProjectile(projectile, velocity, null);
    }

    @NotNull
    <T extends Projectile> T launchProjectile(@NotNull Class<? extends T> var1, @Nullable Vector var2, @Nullable Consumer<? super T> var3);
}
