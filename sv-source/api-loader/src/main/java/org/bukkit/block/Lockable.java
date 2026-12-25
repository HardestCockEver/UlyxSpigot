package org.bukkit.block;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Experimental;

public interface Lockable {
    boolean isLocked();

    @Deprecated(since = "1.21.2")
    @NotNull
    String getLock();

    @Deprecated(since = "1.21.2")
    void setLock(@Nullable String var1);

    @Experimental
    void setLockItem(@Nullable ItemStack var1);
}
