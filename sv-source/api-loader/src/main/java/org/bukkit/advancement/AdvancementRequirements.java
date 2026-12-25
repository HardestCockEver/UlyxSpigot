package org.bukkit.advancement;

import java.util.List;
import org.jetbrains.annotations.NotNull;

public interface AdvancementRequirements {
    @NotNull
    List<AdvancementRequirement> getRequirements();
}
