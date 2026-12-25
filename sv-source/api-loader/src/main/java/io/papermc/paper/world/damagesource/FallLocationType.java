package io.papermc.paper.world.damagesource;

import net.kyori.adventure.translation.Translatable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
public sealed interface FallLocationType extends Translatable permits FallLocationTypeImpl {
    FallLocationType GENERIC = new FallLocationTypeImpl("generic");
    FallLocationType LADDER = new FallLocationTypeImpl("ladder");
    FallLocationType VINES = new FallLocationTypeImpl("vines");
    FallLocationType WEEPING_VINES = new FallLocationTypeImpl("weeping_vines");
    FallLocationType TWISTING_VINES = new FallLocationTypeImpl("twisting_vines");
    FallLocationType SCAFFOLDING = new FallLocationTypeImpl("scaffolding");
    FallLocationType OTHER_CLIMBABLE = new FallLocationTypeImpl("other_climbable");
    FallLocationType WATER = new FallLocationTypeImpl("water");

    String id();

    String translationKey();
}
