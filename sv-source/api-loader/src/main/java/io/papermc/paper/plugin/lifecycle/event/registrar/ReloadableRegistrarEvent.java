package io.papermc.paper.plugin.lifecycle.event.registrar;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@NonExtendable
public interface ReloadableRegistrarEvent<R extends Registrar> extends RegistrarEvent<R> {
    @Contract(pure = true)
    ReloadableRegistrarEvent.Cause cause();

    public static enum Cause {
        INITIAL,
        RELOAD;
    }
}
