package org.bukkit.plugin;

import co.aikar.timings.Timings;
import com.destroystokyo.paper.event.server.ServerExceptionEvent;
import com.destroystokyo.paper.exception.ServerEventException;
import com.destroystokyo.paper.exception.ServerPluginEnableDisableException;
import com.google.common.base.Preconditions;
import com.google.common.graph.GraphBuilder;
import com.google.common.graph.Graphs;
import com.google.common.graph.MutableGraph;
import io.papermc.paper.plugin.PermissionManager;
import io.papermc.paper.plugin.configuration.PluginMeta;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Server;
import org.bukkit.command.SimpleCommandMap;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.permissions.Permissible;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.util.FileUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated(forRemoval = true)
public final class SimplePluginManager implements PluginManager {
    private final Server server;
    private final Map<Pattern, PluginLoader> fileAssociations = new HashMap<>();
    private final List<Plugin> plugins = new ArrayList<>();
    private final Map<String, Plugin> lookupNames = new HashMap<>();
    private MutableGraph<String> dependencyGraph = GraphBuilder.directed().build();
    private File updateDirectory;
    private final SimpleCommandMap commandMap;
    public final Map<String, Permission> permissions = new HashMap<>();
    public final Map<Boolean, Set<Permission>> defaultPerms = new LinkedHashMap<>();
    public final Map<String, Map<Permissible, Boolean>> permSubs = new HashMap<>();
    public final Map<Boolean, Map<Permissible, Boolean>> defSubs = new HashMap<>();
    public PluginManager paperPluginManager;
    private boolean useTimings = false;

    public SimplePluginManager(@NotNull Server instance, @NotNull SimpleCommandMap commandMap) {
        this.server = instance;
        this.commandMap = commandMap;
        this.defaultPerms.put(true, new LinkedHashSet<>());
        this.defaultPerms.put(false, new LinkedHashSet<>());
    }

    @Override
    public void registerInterface(@NotNull Class<? extends PluginLoader> loader) throws IllegalArgumentException {
        if (PluginLoader.class.isAssignableFrom(loader)) {
            PluginLoader instance;
            try {
                Constructor<? extends PluginLoader> constructor = loader.getConstructor(Server.class);
                instance = constructor.newInstance(this.server);
            } catch (NoSuchMethodException var10) {
                String className = loader.getName();
                throw new IllegalArgumentException(String.format("Class %s does not have a public %s(Server) constructor", className, className), var10);
            } catch (Exception var11) {
                throw new IllegalArgumentException(
                    String.format("Unexpected exception %s while attempting to construct a new instance of %s", var11.getClass().getName(), loader.getName()),
                    var11
                );
            }

            Pattern[] patterns = instance.getPluginFileFilters();
            synchronized (this) {
                for (Pattern pattern : patterns) {
                    this.fileAssociations.put(pattern, instance);
                }
            }
        } else {
            throw new IllegalArgumentException(String.format("Class %s does not implement interface PluginLoader", loader.getName()));
        }
    }

    @NotNull
    @Override
    public Plugin[] loadPlugins(@NotNull File directory) {
        return this.loadPlugins(directory, Collections.emptyList());
    }

    @NotNull
    public Plugin[] loadPlugins(@NotNull File directory, @NotNull List<File> extraPluginJars) {
        List<Plugin> pluginList = new ArrayList<>();
        Collections.addAll(pluginList, this.paperPluginManager.loadPlugins(directory));

        for (File file : extraPluginJars) {
            try {
                pluginList.add(this.paperPluginManager.loadPlugin(file));
            } catch (Exception var7) {
                this.server.getLogger().log(Level.SEVERE, "Plugin loading error!", (Throwable)var7);
            }
        }

        return pluginList.toArray(new Plugin[0]);
    }

    @NotNull
    @Override
    public Plugin[] loadPlugins(@NotNull File[] files) {
        Preconditions.checkArgument(files != null, "File list cannot be null");
        List<Plugin> result = new ArrayList<>();
        Set<Pattern> filters = this.fileAssociations.keySet();
        Map<String, File> plugins = new HashMap<>();
        Set<String> loadedPlugins = new HashSet<>();
        Map<String, String> pluginsProvided = new HashMap<>();
        Map<String, Collection<String>> dependencies = new HashMap<>();
        Map<String, Collection<String>> softDependencies = new HashMap<>();

        for (File file : files) {
            PluginLoader loader = null;

            for (Pattern filter : filters) {
                Matcher match = filter.matcher(file.getName());
                if (match.find()) {
                    loader = this.fileAssociations.get(filter);
                }
            }

            if (loader != null) {
                PluginDescriptionFile description = null;

                try {
                    description = loader.getPluginDescription(file);
                    String name = description.getName();
                    if (name.equalsIgnoreCase("bukkit") || name.equalsIgnoreCase("minecraft") || name.equalsIgnoreCase("mojang")) {
                        this.server.getLogger().log(Level.SEVERE, "Could not load '" + file.getPath() + "': Restricted Name");
                        continue;
                    }

                    if (description.rawName.indexOf(32) != -1) {
                        this.server.getLogger().log(Level.SEVERE, "Could not load '" + file.getPath() + "': uses the space-character (0x20) in its name");
                        continue;
                    }
                } catch (InvalidDescriptionException var25) {
                    this.server.getLogger().log(Level.SEVERE, "Could not load '" + file.getPath() + "'", (Throwable)var25);
                    continue;
                }

                File replacedFile = plugins.put(description.getName(), file);
                if (replacedFile != null) {
                    this.server
                        .getLogger()
                        .severe(
                            String.format("Ambiguous plugin name `%s' for files `%s' and `%s'", description.getName(), file.getPath(), replacedFile.getPath())
                        );
                }

                String removedProvided = pluginsProvided.remove(description.getName());
                if (removedProvided != null) {
                    this.server
                        .getLogger()
                        .warning(String.format("Ambiguous plugin name `%s'. It is also provided by `%s'", description.getName(), removedProvided));
                }

                for (String provided : description.getProvides()) {
                    File pluginFile = plugins.get(provided);
                    if (pluginFile != null) {
                        this.server
                            .getLogger()
                            .warning(String.format("`%s provides `%s' while this is also the name of `%s'", file.getPath(), provided, pluginFile.getPath()));
                    } else {
                        String replacedPlugin = pluginsProvided.put(provided, description.getName());
                        if (replacedPlugin != null) {
                            this.server
                                .getLogger()
                                .warning(String.format("`%s' is provided by both `%s' and `%s'", provided, description.getName(), replacedPlugin));
                        }
                    }
                }

                Collection<String> softDependencySet = description.getSoftDepend();
                if (softDependencySet != null && !softDependencySet.isEmpty()) {
                    if (softDependencies.containsKey(description.getName())) {
                        softDependencies.get(description.getName()).addAll(softDependencySet);
                    } else {
                        softDependencies.put(description.getName(), new LinkedList<>(softDependencySet));
                    }

                    for (String depend : softDependencySet) {
                        this.dependencyGraph.putEdge(description.getName(), depend);
                    }
                }

                Collection<String> dependencySet = description.getDepend();
                if (dependencySet != null && !dependencySet.isEmpty()) {
                    dependencies.put(description.getName(), new LinkedList<>(dependencySet));

                    for (String depend : dependencySet) {
                        this.dependencyGraph.putEdge(description.getName(), depend);
                    }
                }

                Collection<String> loadBeforeSet = description.getLoadBefore();
                if (loadBeforeSet != null && !loadBeforeSet.isEmpty()) {
                    for (String loadBeforeTarget : loadBeforeSet) {
                        if (softDependencies.containsKey(loadBeforeTarget)) {
                            softDependencies.get(loadBeforeTarget).add(description.getName());
                        } else {
                            Collection<String> shortSoftDependency = new LinkedList<>();
                            shortSoftDependency.add(description.getName());
                            softDependencies.put(loadBeforeTarget, shortSoftDependency);
                        }

                        this.dependencyGraph.putEdge(loadBeforeTarget, description.getName());
                    }
                }
            }
        }

        while (!plugins.isEmpty()) {
            boolean missingDependency = true;
            Iterator<Entry<String, File>> pluginIterator = plugins.entrySet().iterator();

            while (pluginIterator.hasNext()) {
                Entry<String, File> entry = pluginIterator.next();
                String plugin = entry.getKey();
                if (dependencies.containsKey(plugin)) {
                    Iterator<String> dependencyIterator = dependencies.get(plugin).iterator();

                    while (dependencyIterator.hasNext()) {
                        String dependency = dependencyIterator.next();
                        if (loadedPlugins.contains(dependency)) {
                            dependencyIterator.remove();
                        } else if (!plugins.containsKey(dependency) && !pluginsProvided.containsKey(dependency)) {
                            missingDependency = false;
                            pluginIterator.remove();
                            softDependencies.remove(plugin);
                            dependencies.remove(plugin);
                            this.server
                                .getLogger()
                                .log(
                                    Level.SEVERE,
                                    "Could not load '" + entry.getValue().getPath() + "'",
                                    (Throwable)(new UnknownDependencyException(
                                        "Unknown dependency " + dependency + ". Please download and install " + dependency + " to run this plugin."
                                    ))
                                );
                            break;
                        }
                    }

                    if (dependencies.containsKey(plugin) && dependencies.get(plugin).isEmpty()) {
                        dependencies.remove(plugin);
                    }
                }

                if (softDependencies.containsKey(plugin)) {
                    Iterator<String> softDependencyIterator = softDependencies.get(plugin).iterator();

                    while (softDependencyIterator.hasNext()) {
                        String softDependency = softDependencyIterator.next();
                        if (!plugins.containsKey(softDependency) && !pluginsProvided.containsKey(softDependency)) {
                            softDependencyIterator.remove();
                        }
                    }

                    if (softDependencies.get(plugin).isEmpty()) {
                        softDependencies.remove(plugin);
                    }
                }

                if (!dependencies.containsKey(plugin) && !softDependencies.containsKey(plugin) && plugins.containsKey(plugin)) {
                    File file = plugins.get(plugin);
                    pluginIterator.remove();
                    missingDependency = false;

                    try {
                        Plugin loadedPlugin = this.loadPlugin(file);
                        if (loadedPlugin != null) {
                            result.add(loadedPlugin);
                            loadedPlugins.add(loadedPlugin.getName());
                            loadedPlugins.addAll(loadedPlugin.getDescription().getProvides());
                        } else {
                            this.server.getLogger().log(Level.SEVERE, "Could not load '" + file.getPath() + "'");
                        }
                    } catch (InvalidPluginException var23) {
                        this.server.getLogger().log(Level.SEVERE, "Could not load '" + file.getPath() + "'", (Throwable)var23);
                    }
                }
            }

            if (missingDependency) {
                pluginIterator = plugins.entrySet().iterator();

                while (pluginIterator.hasNext()) {
                    Entry<String, File> entryx = pluginIterator.next();
                    String pluginx = entryx.getKey();
                    if (!dependencies.containsKey(pluginx)) {
                        softDependencies.remove(pluginx);
                        missingDependency = false;
                        File file = entryx.getValue();
                        pluginIterator.remove();

                        try {
                            Plugin loadedPlugin = this.loadPlugin(file);
                            if (loadedPlugin != null) {
                                result.add(loadedPlugin);
                                loadedPlugins.add(loadedPlugin.getName());
                                loadedPlugins.addAll(loadedPlugin.getDescription().getProvides());
                            } else {
                                this.server.getLogger().log(Level.SEVERE, "Could not load '" + file.getPath() + "'");
                            }
                            break;
                        } catch (InvalidPluginException var24) {
                            this.server.getLogger().log(Level.SEVERE, "Could not load '" + file.getPath() + "'", (Throwable)var24);
                        }
                    }
                }

                if (missingDependency) {
                    softDependencies.clear();
                    dependencies.clear();
                    Iterator<File> failedPluginIterator = plugins.values().iterator();

                    while (failedPluginIterator.hasNext()) {
                        File file = failedPluginIterator.next();
                        failedPluginIterator.remove();
                        this.server.getLogger().log(Level.SEVERE, "Could not load '" + file.getPath() + "': circular dependency detected");
                    }
                }
            }
        }

        return result.toArray(new Plugin[result.size()]);
    }

    @Nullable
    @Override
    public synchronized Plugin loadPlugin(@NotNull File file) throws InvalidPluginException, UnknownDependencyException {
        Preconditions.checkArgument(file != null, "File cannot be null");

        try {
            return this.paperPluginManager.loadPlugin(file);
        } catch (InvalidDescriptionException var3) {
            return null;
        }
    }

    private void checkUpdate(@NotNull File file) {
        if (this.updateDirectory != null && this.updateDirectory.isDirectory()) {
            File updateFile = new File(this.updateDirectory, file.getName());
            if (updateFile.isFile() && FileUtil.copy(updateFile, file)) {
                updateFile.delete();
            }
        }
    }

    @Nullable
    @Override
    public synchronized Plugin getPlugin(@NotNull String name) {
        return this.paperPluginManager.getPlugin(name);
    }

    @NotNull
    @Override
    public synchronized Plugin[] getPlugins() {
        return this.paperPluginManager.getPlugins();
    }

    @Override
    public boolean isPluginEnabled(@NotNull String name) {
        return this.paperPluginManager.isPluginEnabled(name);
    }

    @Override
    public boolean isPluginEnabled(@Nullable Plugin plugin) {
        return this.paperPluginManager.isPluginEnabled(plugin);
    }

    @Override
    public void enablePlugin(@NotNull Plugin plugin) {
        this.paperPluginManager.enablePlugin(plugin);
    }

    @Override
    public void disablePlugins() {
        this.paperPluginManager.disablePlugins();
    }

    @Override
    public void disablePlugin(@NotNull Plugin plugin) {
        this.paperPluginManager.disablePlugin(plugin);
    }

    private void handlePluginException(String msg, Throwable ex, Plugin plugin) {
        this.server.getLogger().log(Level.SEVERE, msg, ex);
        this.callEvent(new ServerExceptionEvent(new ServerPluginEnableDisableException(msg, ex, plugin)));
    }

    @Override
    public void clearPlugins() {
        this.paperPluginManager.clearPlugins();
    }

    @Override
    public void callEvent(@NotNull Event event) {
        this.paperPluginManager.callEvent(event);
    }

    private void fireEvent(@NotNull Event event) {
        HandlerList handlers = event.getHandlers();
        RegisteredListener[] listeners = handlers.getRegisteredListeners();

        for (RegisteredListener registration : listeners) {
            if (registration.getPlugin().isEnabled()) {
                try {
                    registration.callEvent(event);
                } catch (AuthorNagException var10) {
                    Plugin plugin = registration.getPlugin();
                    if (plugin.isNaggable()) {
                        plugin.setNaggable(false);
                        this.server
                            .getLogger()
                            .log(
                                Level.SEVERE,
                                String.format(
                                    "Nag author(s): '%s' of '%s' about the following: %s",
                                    plugin.getDescription().getAuthors(),
                                    plugin.getDescription().getFullName(),
                                    var10.getMessage()
                                )
                            );
                    }
                } catch (Throwable var11) {
                    String msg = "Could not pass event " + event.getEventName() + " to " + registration.getPlugin().getDescription().getFullName();
                    this.server.getLogger().log(Level.SEVERE, msg, var11);
                    if (!(event instanceof ServerExceptionEvent)) {
                        this.callEvent(
                            new ServerExceptionEvent(new ServerEventException(msg, var11, registration.getPlugin(), registration.getListener(), event))
                        );
                    }
                }
            }
        }
    }

    @Override
    public void registerEvents(@NotNull Listener listener, @NotNull Plugin plugin) {
        this.paperPluginManager.registerEvents(listener, plugin);
    }

    @Override
    public void registerEvent(
        @NotNull Class<? extends Event> event,
        @NotNull Listener listener,
        @NotNull EventPriority priority,
        @NotNull EventExecutor executor,
        @NotNull Plugin plugin
    ) {
        this.registerEvent(event, listener, priority, executor, plugin, false);
    }

    @Override
    public void registerEvent(
        @NotNull Class<? extends Event> event,
        @NotNull Listener listener,
        @NotNull EventPriority priority,
        @NotNull EventExecutor executor,
        @NotNull Plugin plugin,
        boolean ignoreCancelled
    ) {
        Preconditions.checkArgument(listener != null, "Listener cannot be null");
        Preconditions.checkArgument(priority != null, "Priority cannot be null");
        Preconditions.checkArgument(executor != null, "Executor cannot be null");
        Preconditions.checkArgument(plugin != null, "Plugin cannot be null");
        this.paperPluginManager.registerEvent(event, listener, priority, executor, plugin, ignoreCancelled);
    }

    @NotNull
    private HandlerList getEventListeners(@NotNull Class<? extends Event> type) {
        try {
            Method method = this.getRegistrationClass(type).getDeclaredMethod("getHandlerList");
            method.setAccessible(true);
            if (!Modifier.isStatic(method.getModifiers())) {
                throw new IllegalAccessException("getHandlerList must be static");
            } else {
                return (HandlerList)method.invoke(null);
            }
        } catch (Exception var3) {
            throw new IllegalPluginAccessException("Error while registering listener for event type " + type.toString() + ": " + var3.toString());
        }
    }

    @NotNull
    private Class<? extends Event> getRegistrationClass(@NotNull Class<? extends Event> clazz) {
        try {
            clazz.getDeclaredMethod("getHandlerList");
            return clazz;
        } catch (NoSuchMethodException var3) {
            if (clazz.getSuperclass() != null && !clazz.getSuperclass().equals(Event.class) && Event.class.isAssignableFrom(clazz.getSuperclass())) {
                return this.getRegistrationClass(clazz.getSuperclass().asSubclass(Event.class));
            } else {
                throw new IllegalPluginAccessException("Unable to find handler list for event " + clazz.getName() + ". Static getHandlerList method required!");
            }
        }
    }

    @Nullable
    @Override
    public Permission getPermission(@NotNull String name) {
        return this.paperPluginManager.getPermission(name);
    }

    @Override
    public void addPermission(@NotNull Permission perm) {
        this.paperPluginManager.addPermission(perm);
    }

    @Deprecated(since = "1.12")
    public void addPermission(@NotNull Permission perm, boolean dirty) {
        this.paperPluginManager.addPermission(perm);
    }

    @NotNull
    @Override
    public Set<Permission> getDefaultPermissions(boolean op) {
        return this.paperPluginManager.getDefaultPermissions(op);
    }

    @Override
    public void removePermission(@NotNull Permission perm) {
        this.paperPluginManager.removePermission(perm);
    }

    @Override
    public void removePermission(@NotNull String name) {
        this.paperPluginManager.removePermission(name);
    }

    @Override
    public void recalculatePermissionDefaults(@NotNull Permission perm) {
        this.paperPluginManager.recalculatePermissionDefaults(perm);
    }

    private void calculatePermissionDefault(@NotNull Permission perm, boolean dirty) {
        if (perm.getDefault() == PermissionDefault.OP || perm.getDefault() == PermissionDefault.TRUE) {
            this.defaultPerms.get(true).add(perm);
            if (dirty) {
                this.dirtyPermissibles(true);
            }
        }

        if (perm.getDefault() == PermissionDefault.NOT_OP || perm.getDefault() == PermissionDefault.TRUE) {
            this.defaultPerms.get(false).add(perm);
            if (dirty) {
                this.dirtyPermissibles(false);
            }
        }
    }

    @Deprecated(since = "1.12")
    public void dirtyPermissibles() {
        this.dirtyPermissibles(true);
        this.dirtyPermissibles(false);
    }

    private void dirtyPermissibles(boolean op) {
        for (Permissible p : this.getDefaultPermSubscriptions(op)) {
            p.recalculatePermissions();
        }
    }

    @Override
    public void subscribeToPermission(@NotNull String permission, @NotNull Permissible permissible) {
        this.paperPluginManager.subscribeToPermission(permission, permissible);
    }

    @Override
    public void unsubscribeFromPermission(@NotNull String permission, @NotNull Permissible permissible) {
        this.paperPluginManager.unsubscribeFromPermission(permission, permissible);
    }

    @NotNull
    @Override
    public Set<Permissible> getPermissionSubscriptions(@NotNull String permission) {
        return this.paperPluginManager.getPermissionSubscriptions(permission);
    }

    @Override
    public void subscribeToDefaultPerms(boolean op, @NotNull Permissible permissible) {
        this.paperPluginManager.subscribeToDefaultPerms(op, permissible);
    }

    @Override
    public void unsubscribeFromDefaultPerms(boolean op, @NotNull Permissible permissible) {
        this.paperPluginManager.unsubscribeFromDefaultPerms(op, permissible);
    }

    @NotNull
    @Override
    public Set<Permissible> getDefaultPermSubscriptions(boolean op) {
        return this.paperPluginManager.getDefaultPermSubscriptions(op);
    }

    @NotNull
    @Override
    public Set<Permission> getPermissions() {
        return this.paperPluginManager.getPermissions();
    }

    public boolean isTransitiveDepend(@NotNull PluginDescriptionFile plugin, @NotNull PluginDescriptionFile depend) {
        Preconditions.checkArgument(plugin != null, "plugin");
        Preconditions.checkArgument(depend != null, "depend");
        if (this.dependencyGraph.nodes().contains(plugin.getName())) {
            Set<String> reachableNodes = Graphs.reachableNodes(this.dependencyGraph, plugin.getName());
            if (reachableNodes.contains(depend.getName())) {
                return true;
            }

            for (String provided : depend.getProvides()) {
                if (reachableNodes.contains(provided)) {
                    return true;
                }
            }
        }

        return false;
    }

    @Override
    public boolean useTimings() {
        return this.paperPluginManager.useTimings();
    }

    @Deprecated(forRemoval = true)
    public void useTimings(boolean use) {
        Timings.setTimingsEnabled(use);
    }

    @Override
    public void clearPermissions() {
        this.paperPluginManager.clearPermissions();
    }

    @Override
    public boolean isTransitiveDependency(PluginMeta pluginMeta, PluginMeta dependencyConfig) {
        return this.paperPluginManager.isTransitiveDependency(pluginMeta, dependencyConfig);
    }

    @Override
    public void overridePermissionManager(@NotNull Plugin plugin, @Nullable PermissionManager permissionManager) {
        this.paperPluginManager.overridePermissionManager(plugin, permissionManager);
    }

    @Override
    public void addPermissions(@NotNull List<Permission> perm) {
        this.paperPluginManager.addPermissions(perm);
    }
}
