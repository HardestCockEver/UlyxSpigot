package io.papermc.paper.block.bed;

import org.jetbrains.annotations.ApiStatus.Experimental;

@Experimental
public sealed interface BedRuleResult permits BedRuleResultImpl {
    BedRuleResult ALLOWED = new BedRuleResultImpl(true);
    BedRuleResult TOO_MUCH_LIGHT = new BedRuleResultImpl(false);
    BedRuleResult NEVER = new BedRuleResultImpl(false);

    boolean success();
}
