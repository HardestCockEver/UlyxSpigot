package io.papermc.paper.datapack;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@NonExtendable
public interface Datapack extends DiscoveredDatapack {
    boolean isEnabled();

    void setEnabled(boolean var1);

    @Contract(pure = true, value = "-> new")
    Component computeDisplayName();

    public static enum Compatibility {
        TOO_OLD,
        TOO_NEW,
        COMPATIBLE;
    }

    public static enum Position {
        TOP,
        BOTTOM;
    }
}
