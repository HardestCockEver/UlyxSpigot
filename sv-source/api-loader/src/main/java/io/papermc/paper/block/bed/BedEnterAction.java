package io.papermc.paper.block.bed;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@NonExtendable
@Experimental
public interface BedEnterAction {
    BedRuleResult canSleep();

    BedRuleResult canSetSpawn();

    @Nullable BedEnterProblem problem();

    @Nullable Component errorMessage();
}
