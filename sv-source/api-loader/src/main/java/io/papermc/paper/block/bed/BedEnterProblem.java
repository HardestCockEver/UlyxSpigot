package io.papermc.paper.block.bed;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@NonExtendable
@Experimental
public interface BedEnterProblem {
    BedEnterProblem TOO_FAR_AWAY = BedEnterActionBridge.instance().createTooFarAwayProblem();
    BedEnterProblem OBSTRUCTED = BedEnterActionBridge.instance().createObstructedProblem();
    BedEnterProblem NOT_SAFE = BedEnterActionBridge.instance().createNotSafeProblem();
    BedEnterProblem EXPLOSION = BedEnterActionBridge.instance().createExplosionProblem();
    BedEnterProblem OTHER = BedEnterActionBridge.instance().createOtherProblem();

    @Nullable Component errorMessage();
}
