package org.bukkit.advancement;

import java.util.Collection;
import java.util.Date;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface AdvancementProgress {
    @NotNull
    Advancement getAdvancement();

    boolean isDone();

    boolean awardCriteria(@NotNull String var1);

    boolean revokeCriteria(@NotNull String var1);

    @Nullable
    Date getDateAwarded(@NotNull String var1);

    @NotNull
    Collection<String> getRemainingCriteria();

    @NotNull
    Collection<String> getAwardedCriteria();
}
