package org.bukkit.plugin;

import java.io.File;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.bukkit.event.Event;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true)
public interface PluginLoader {
    @NotNull
    Plugin loadPlugin(@NotNull File var1) throws InvalidPluginException, UnknownDependencyException;

    @NotNull
    PluginDescriptionFile getPluginDescription(@NotNull File var1) throws InvalidDescriptionException;

    @NotNull
    Pattern[] getPluginFileFilters();

    @NotNull
    Map<Class<? extends Event>, Set<RegisteredListener>> createRegisteredListeners(@NotNull Listener var1, @NotNull Plugin var2);

    void enablePlugin(@NotNull Plugin var1);

    void disablePlugin(@NotNull Plugin var1);
}
