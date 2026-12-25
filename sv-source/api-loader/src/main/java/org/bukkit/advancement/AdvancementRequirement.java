package org.bukkit.advancement;

import java.util.List;
import org.jetbrains.annotations.NotNull;

public interface AdvancementRequirement {
    @NotNull
    List<String> getRequiredCriteria();

    boolean isStrict();
}
