package org.bukkit.plugin;

import io.papermc.paper.plugin.PermissionManager;
import io.papermc.paper.plugin.configuration.PluginMeta;
import java.io.File;
import java.util.Set;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.permissions.Permissible;
import org.bukkit.permissions.Permission;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.Internal;

public interface PluginManager extends PermissionManager {
    @Deprecated(forRemoval = true)
    void registerInterface(@NotNull Class<? extends PluginLoader> var1) throws IllegalArgumentException;

    @Nullable
    Plugin getPlugin(@NotNull String var1);

    @NotNull
    Plugin[] getPlugins();

    boolean isPluginEnabled(@NotNull String var1);

    @Contract("null -> false")
    boolean isPluginEnabled(@Nullable Plugin var1);

    @Nullable
    Plugin loadPlugin(@NotNull File var1) throws InvalidPluginException, InvalidDescriptionException, UnknownDependencyException;

    @NotNull
    Plugin[] loadPlugins(@NotNull File var1);

    @NotNull
    Plugin[] loadPlugins(@NotNull File[] var1);

    void disablePlugins();

    void clearPlugins();

    void callEvent(@NotNull Event var1) throws IllegalStateException;

    void registerEvents(@NotNull Listener var1, @NotNull Plugin var2);

    void registerEvent(
        @NotNull Class<? extends Event> var1, @NotNull Listener var2, @NotNull EventPriority var3, @NotNull EventExecutor var4, @NotNull Plugin var5
    );

    void registerEvent(
        @NotNull Class<? extends Event> var1,
        @NotNull Listener var2,
        @NotNull EventPriority var3,
        @NotNull EventExecutor var4,
        @NotNull Plugin var5,
        boolean var6
    );

    void enablePlugin(@NotNull Plugin var1);

    void disablePlugin(@NotNull Plugin var1);

    @Nullable
    @Override
    Permission getPermission(@NotNull String var1);

    @Override
    void addPermission(@NotNull Permission var1);

    @Override
    void removePermission(@NotNull Permission var1);

    @Override
    void removePermission(@NotNull String var1);

    @NotNull
    @Override
    Set<Permission> getDefaultPermissions(boolean var1);

    @Override
    void recalculatePermissionDefaults(@NotNull Permission var1);

    @Override
    void subscribeToPermission(@NotNull String var1, @NotNull Permissible var2);

    @Override
    void unsubscribeFromPermission(@NotNull String var1, @NotNull Permissible var2);

    @NotNull
    @Override
    Set<Permissible> getPermissionSubscriptions(@NotNull String var1);

    @Override
    void subscribeToDefaultPerms(boolean var1, @NotNull Permissible var2);

    @Override
    void unsubscribeFromDefaultPerms(boolean var1, @NotNull Permissible var2);

    @NotNull
    @Override
    Set<Permissible> getDefaultPermSubscriptions(boolean var1);

    @NotNull
    @Override
    Set<Permission> getPermissions();

    boolean useTimings();

    @Internal
    boolean isTransitiveDependency(PluginMeta var1, PluginMeta var2);

    @Experimental
    void overridePermissionManager(@NotNull Plugin var1, @Nullable PermissionManager var2);
}
