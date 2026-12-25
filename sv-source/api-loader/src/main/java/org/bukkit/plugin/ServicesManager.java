package org.bukkit.plugin;

import java.util.Collection;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ServicesManager {
    <T> void register(@NotNull Class<T> var1, @NotNull T var2, @NotNull Plugin var3, @NotNull ServicePriority var4);

    void unregisterAll(@NotNull Plugin var1);

    void unregister(@NotNull Class<?> var1, @NotNull Object var2);

    void unregister(@NotNull Object var1);

    @Nullable
    <T> T load(@NotNull Class<T> var1);

    @Nullable
    <T> RegisteredServiceProvider<T> getRegistration(@NotNull Class<T> var1);

    @NotNull
    List<RegisteredServiceProvider<?>> getRegistrations(@NotNull Plugin var1);

    @NotNull
    <T> Collection<RegisteredServiceProvider<T>> getRegistrations(@NotNull Class<T> var1);

    @NotNull
    Collection<Class<?>> getKnownServices();

    <T> boolean isProvidedFor(@NotNull Class<T> var1);
}
