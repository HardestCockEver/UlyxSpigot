package org.bukkit.plugin.java;

import co.aikar.timings.TimedEventExecutor;
import com.google.common.base.Preconditions;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.logging.Level;
import java.util.regex.Pattern;
import org.bukkit.Server;
import org.bukkit.Warning;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.configuration.serialization.ConfigurationSerialization;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.plugin.AuthorNagException;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.InvalidDescriptionException;
import org.bukkit.plugin.InvalidPluginException;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.PluginLoader;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.plugin.SimplePluginManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.yaml.snakeyaml.error.YAMLException;

@Deprecated(forRemoval = true)
public final class JavaPluginLoader implements PluginLoader {
    final Server server;
    private final Pattern[] fileFilters = new Pattern[]{Pattern.compile("\\.jar$")};
    private final List<PluginClassLoader> loaders = new CopyOnWriteArrayList<>();
    private final LibraryLoader libraryLoader;

    @Deprecated(since = "1.4.5")
    public JavaPluginLoader(@NotNull Server instance) {
        Preconditions.checkArgument(instance != null, "Server cannot be null");
        this.server = instance;
        LibraryLoader libraryLoader = null;

        try {
            libraryLoader = new LibraryLoader(this.server.getLogger());
        } catch (NoClassDefFoundError var4) {
            this.server.getLogger().warning("Could not initialize LibraryLoader (missing dependencies?)");
        }

        this.libraryLoader = libraryLoader;
    }

    @NotNull
    @Override
    public Plugin loadPlugin(@NotNull File file) throws InvalidPluginException {
        throw new UnsupportedOperationException();
    }

    @NotNull
    @Override
    public PluginDescriptionFile getPluginDescription(@NotNull File file) throws InvalidDescriptionException {
        Preconditions.checkArgument(file != null, "File cannot be null");
        JarFile jar = null;
        InputStream stream = null;

        PluginDescriptionFile var5;
        try {
            jar = new JarFile(file);
            JarEntry entry = jar.getJarEntry("plugin.yml");
            if (entry == null) {
                throw new InvalidDescriptionException(new FileNotFoundException("Jar does not contain plugin.yml"));
            }

            stream = jar.getInputStream(entry);
            var5 = new PluginDescriptionFile(stream);
        } catch (IOException var18) {
            throw new InvalidDescriptionException(var18);
        } catch (YAMLException var19) {
            throw new InvalidDescriptionException(var19);
        } finally {
            if (jar != null) {
                try {
                    jar.close();
                } catch (IOException var17) {
                }
            }

            if (stream != null) {
                try {
                    stream.close();
                } catch (IOException var16) {
                }
            }
        }

        return var5;
    }

    @NotNull
    @Override
    public Pattern[] getPluginFileFilters() {
        return (Pattern[])this.fileFilters.clone();
    }

    @Nullable
    Class<?> getClassByName(String name, boolean resolve, PluginDescriptionFile description) {
        for (PluginClassLoader loader : this.loaders) {
            try {
                return loader.loadClass0(
                    name, resolve, false, ((SimplePluginManager)this.server.getPluginManager()).isTransitiveDepend(description, loader.plugin.getDescription())
                );
            } catch (ClassNotFoundException var7) {
            }
        }

        return null;
    }

    void setClass(@NotNull String name, @NotNull Class<?> clazz) {
        if (ConfigurationSerializable.class.isAssignableFrom(clazz)) {
            Class<? extends ConfigurationSerializable> serializable = clazz.asSubclass(ConfigurationSerializable.class);
            ConfigurationSerialization.registerClass(serializable);
        }
    }

    private void removeClass(@NotNull Class<?> clazz) {
        if (ConfigurationSerializable.class.isAssignableFrom(clazz)) {
            Class<? extends ConfigurationSerializable> serializable = clazz.asSubclass(ConfigurationSerializable.class);
            ConfigurationSerialization.unregisterClass(serializable);
        }
    }

    @NotNull
    @Override
    public Map<Class<? extends Event>, Set<RegisteredListener>> createRegisteredListeners(@NotNull Listener listener, @NotNull Plugin plugin) {
        Preconditions.checkArgument(plugin != null, "Plugin can not be null");
        Preconditions.checkArgument(listener != null, "Listener can not be null");
        Map<Class<? extends Event>, Set<RegisteredListener>> ret = new HashMap<>();

        Set<Method> methods;
        try {
            Method[] publicMethods = listener.getClass().getMethods();
            Method[] privateMethods = listener.getClass().getDeclaredMethods();
            methods = new HashSet<>(publicMethods.length + privateMethods.length, 1.0F);

            for (Method method : publicMethods) {
                methods.add(method);
            }

            for (Method method : privateMethods) {
                methods.add(method);
            }
        } catch (NoClassDefFoundError var14) {
            plugin.getLogger()
                .severe(
                    "Plugin "
                        + plugin.getDescription().getFullName()
                        + " has failed to register events for "
                        + listener.getClass()
                        + " because "
                        + var14.getMessage()
                        + " does not exist."
                );
            return ret;
        }

        for (final Method method : methods) {
            EventHandler eh = method.getAnnotation(EventHandler.class);
            if (eh != null && !method.isBridge() && !method.isSynthetic()) {
                Class<?> checkClass;
                if (method.getParameterTypes().length == 1 && Event.class.isAssignableFrom(checkClass = method.getParameterTypes()[0])) {
                    final Class<? extends Event> eventClass = checkClass.asSubclass(Event.class);
                    method.setAccessible(true);
                    Set<RegisteredListener> eventSet = ret.get(eventClass);
                    if (eventSet == null) {
                        eventSet = new HashSet<>();
                        ret.put(eventClass, eventSet);
                    }

                    for (Class<?> clazz = eventClass; Event.class.isAssignableFrom(clazz); clazz = clazz.getSuperclass()) {
                        if (clazz.getAnnotation(Deprecated.class) != null) {
                            Warning warning = clazz.getAnnotation(Warning.class);
                            Warning.WarningState warningState = this.server.getWarningState();
                            if (warningState.printFor(warning)) {
                                plugin.getLogger()
                                    .log(
                                        Level.WARNING,
                                        String.format(
                                            "\"%s\" has registered a listener for %s on method \"%s\", but the event is Deprecated. \"%s\"; please notify the authors %s.",
                                            plugin.getDescription().getFullName(),
                                            clazz.getName(),
                                            method.toGenericString(),
                                            warning != null && warning.reason().length() != 0 ? warning.reason() : "Server performance will be affected",
                                            Arrays.toString(plugin.getDescription().getAuthors().toArray())
                                        ),
                                        (Throwable)(warningState == Warning.WarningState.ON ? new AuthorNagException(null) : null)
                                    );
                            }
                            break;
                        }
                    }

                    EventExecutor executor = new TimedEventExecutor(new EventExecutor() {
                        @Override
                        public void execute(@NotNull Listener listener, @NotNull Event event) throws EventException {
                            try {
                                if (eventClass.isAssignableFrom(event.getClass())) {
                                    method.invoke(listener, event);
                                }
                            } catch (InvocationTargetException var4) {
                                throw new EventException(var4.getCause());
                            } catch (Throwable var5) {
                                throw new EventException(var5);
                            }
                        }
                    }, plugin, method, eventClass);
                    eventSet.add(new RegisteredListener(listener, executor, eh.priority(), plugin, eh.ignoreCancelled()));
                } else {
                    plugin.getLogger()
                        .severe(
                            plugin.getDescription().getFullName()
                                + " attempted to register an invalid EventHandler method signature \""
                                + method.toGenericString()
                                + "\" in "
                                + listener.getClass()
                        );
                }
            }
        }

        return ret;
    }

    @Override
    public void enablePlugin(@NotNull Plugin plugin) {
        Preconditions.checkArgument(plugin instanceof JavaPlugin, "Plugin is not associated with this PluginLoader");
        if (!plugin.isEnabled()) {
            plugin.getLogger().info("Enabling " + plugin.getDescription().getFullName());
            JavaPlugin jPlugin = (JavaPlugin)plugin;
            PluginClassLoader pluginLoader = (PluginClassLoader)jPlugin.getClassLoader();
            if (!this.loaders.contains(pluginLoader)) {
                this.loaders.add(pluginLoader);
                this.server.getLogger().log(Level.WARNING, "Enabled plugin with unregistered PluginClassLoader " + plugin.getDescription().getFullName());
            }

            try {
                jPlugin.setEnabled(true);
            } catch (Throwable var5) {
                this.server
                    .getLogger()
                    .log(Level.SEVERE, "Error occurred while enabling " + plugin.getDescription().getFullName() + " (Is it up to date?)", var5);
            }

            this.server.getPluginManager().callEvent(new PluginEnableEvent(plugin));
        }
    }

    @Override
    public void disablePlugin(@NotNull Plugin plugin) {
        Preconditions.checkArgument(plugin instanceof JavaPlugin, "Plugin is not associated with this PluginLoader");
        if (plugin.isEnabled()) {
            String message = String.format("Disabling %s", plugin.getDescription().getFullName());
            plugin.getLogger().info(message);
            this.server.getPluginManager().callEvent(new PluginDisableEvent(plugin));
            JavaPlugin jPlugin = (JavaPlugin)plugin;
            ClassLoader cloader = jPlugin.getClassLoader();

            try {
                jPlugin.setEnabled(false);
            } catch (Throwable var10) {
                this.server
                    .getLogger()
                    .log(Level.SEVERE, "Error occurred while disabling " + plugin.getDescription().getFullName() + " (Is it up to date?)", var10);
            }

            if (cloader instanceof PluginClassLoader loader) {
                this.loaders.remove(loader);

                for (Class<?> clazz : loader.getClasses()) {
                    this.removeClass(clazz);
                }

                try {
                    loader.close();
                } catch (IOException var9) {
                }
            }
        }
    }
}
