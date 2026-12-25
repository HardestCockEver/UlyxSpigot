package org.bukkit.advancement;

import java.util.Collection;
import net.kyori.adventure.text.Component;
import org.bukkit.Keyed;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

public interface Advancement extends Keyed {
    @NotNull
    Collection<String> getCriteria();

    @NotNull
    AdvancementRequirements getRequirements();

    @Nullable
    AdvancementDisplay getDisplay();

    @NotNull
    Component displayName();

    @Nullable
    Advancement getParent();

    @NotNull
    @Unmodifiable Collection<Advancement> getChildren();

    @NotNull
    Advancement getRoot();
}
