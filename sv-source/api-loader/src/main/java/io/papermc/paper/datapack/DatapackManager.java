package io.papermc.paper.datapack;

import java.util.Collection;
import org.jetbrains.annotations.Unmodifiable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface DatapackManager {
    void refreshPacks();

    @Nullable Datapack getPack(String var1);

    @Unmodifiable Collection<Datapack> getPacks();

    @Unmodifiable Collection<Datapack> getEnabledPacks();
}
