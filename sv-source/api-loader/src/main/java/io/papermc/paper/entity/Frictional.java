package io.papermc.paper.entity;

import net.kyori.adventure.util.TriState;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Frictional {
    TriState getFrictionState();

    void setFrictionState(TriState var1);
}
