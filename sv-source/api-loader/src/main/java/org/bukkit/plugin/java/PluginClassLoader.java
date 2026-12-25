package org.bukkit.plugin.java;

import com.destroystokyo.paper.utils.PaperPluginLogger;
import com.google.common.base.Preconditions;
import com.google.common.io.ByteStreams;
import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.provider.classloader.ConfiguredPluginClassLoader;
import io.papermc.paper.plugin.provider.classloader.PaperClassLoaderStorage;
import io.papermc.paper.plugin.provider.classloader.PluginClassLoaderGroup;
import io.papermc.paper.plugin.provider.entrypoint.DependencyContext;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.InaccessibleObjectException;
import java.lang.reflect.InvocationTargetException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.security.CodeSigner;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.configuration.serialization.ConfigurationSerialization;
import org.bukkit.plugin.InvalidPluginException;
import org.bukkit.plugin.PluginDescriptionFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

@Internal
public final class PluginClassLoader extends URLClassLoader implements ConfiguredPluginClassLoader {
    private final JavaPluginLoader loader;
    private final Map<String, Class<?>> classes = new ConcurrentHashMap<>();
    private final PluginDescriptionFile description;
    private final File dataFolder;
    private final File file;
    private final JarFile jar;
    private final Manifest manifest;
    private final URL url;
    private final ClassLoader libraryLoader;
    final JavaPlugin plugin;
    private JavaPlugin pluginInit;
    private IllegalStateException pluginState;
    private final Set<String> seenIllegalAccess = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private Logger logger;
    private PluginClassLoaderGroup classLoaderGroup;
    public DependencyContext dependencyContext;

    @Internal
    public PluginClassLoader(
        @Nullable ClassLoader parent,
        @NotNull PluginDescriptionFile description,
        @NotNull File dataFolder,
        @NotNull File file,
        @Nullable ClassLoader libraryLoader,
        JarFile jarFile,
        DependencyContext dependencyContext
    ) throws IOException, InvalidPluginException, MalformedURLException {
        super(file.getName(), new URL[]{file.toURI().toURL()}, parent);
        this.loader = null;
        this.description = description;
        this.dataFolder = dataFolder;
        this.file = file;
        this.jar = jarFile;
        this.manifest = this.jar.getManifest();
        this.url = file.toURI().toURL();
        this.libraryLoader = libraryLoader;
        this.logger = PaperPluginLogger.getLogger(description);
        this.dependencyContext = dependencyContext;
        this.classLoaderGroup = PaperClassLoaderStorage.instance().registerSpigotGroup(this);

        Class<?> jarClass;
        try {
            jarClass = Class.forName(description.getMain(), true, this);
        } catch (ClassNotFoundException var19) {
            throw new InvalidPluginException("Cannot find main class `" + description.getMain() + "'", var19);
        }

        Class<? extends JavaPlugin> pluginClass;
        try {
            pluginClass = jarClass.asSubclass(JavaPlugin.class);
        } catch (ClassCastException var18) {
            throw new InvalidPluginException("main class `" + description.getMain() + "' must extend JavaPlugin", var18);
        }

        Constructor<? extends JavaPlugin> pluginConstructor;
        try {
            pluginConstructor = pluginClass.getDeclaredConstructor();
        } catch (NoSuchMethodException var17) {
            throw new InvalidPluginException("main class `" + description.getMain() + "' must have a no-args constructor", var17);
        }

        try {
            pluginConstructor.setAccessible(true);
        } catch (SecurityException | InaccessibleObjectException var16) {
            throw new InvalidPluginException("main class `" + description.getMain() + "' constructor inaccessible", var16);
        }

        try {
            this.plugin = pluginConstructor.newInstance();
        } catch (IllegalAccessException var12) {
            throw new InvalidPluginException("main class `" + description.getMain() + "' constructor inaccessible", var12);
        } catch (InstantiationException var13) {
            throw new InvalidPluginException("main class `" + description.getMain() + "' must not be abstract", var13);
        } catch (IllegalArgumentException var14) {
            throw new InvalidPluginException("Could not invoke main class `" + description.getMain() + "' constructor", var14);
        } catch (InvocationTargetException | ExceptionInInitializerError var15) {
            throw new InvalidPluginException("Exception initializing main class `" + description.getMain() + "'", var15);
        }
    }

    @Override
    public URL getResource(String name) {
        URL resource = this.findResource(name);
        return resource == null && this.libraryLoader != null ? this.libraryLoader.getResource(name) : resource;
    }

    @Override
    public Enumeration<URL> getResources(String name) throws IOException {
        ArrayList<URL> resources = new ArrayList<>();
        this.addEnumeration(resources, this.findResources(name));
        if (this.libraryLoader != null) {
            this.addEnumeration(resources, this.libraryLoader.getResources(name));
        }

        return Collections.enumeration(resources);
    }

    private <T> void addEnumeration(ArrayList<T> list, Enumeration<T> enumeration) {
        while (enumeration.hasMoreElements()) {
            list.add(enumeration.nextElement());
        }
    }

    @Override
    public Class<?> loadClass(@NotNull String name, boolean resolve, boolean checkGlobal, boolean checkLibraries) throws ClassNotFoundException {
        return this.loadClass0(name, resolve, checkGlobal, checkLibraries);
    }

    @Override
    public PluginMeta getConfiguration() {
        return this.description;
    }

    @Override
    public void init(JavaPlugin plugin) {
        this.initialize(plugin);
    }

    @Override
    public JavaPlugin getPlugin() {
        return this.plugin;
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        return this.loadClass0(name, resolve, true, true);
    }

    Class<?> loadClass0(@NotNull String name, boolean resolve, boolean checkGlobal, boolean checkLibraries) throws ClassNotFoundException {
        try {
            Class<?> result = super.loadClass(name, resolve);
            if (checkGlobal || result.getClassLoader() == this) {
                return result;
            }
        } catch (ClassNotFoundException var7) {
        }

        if (checkLibraries && this.libraryLoader != null) {
            try {
                return this.libraryLoader.loadClass(name);
            } catch (ClassNotFoundException var6) {
            }
        }

        if (checkGlobal) {
            Class<?> result = this.classLoaderGroup.getClassByName(name, resolve, this);
            if (result != null) {
                return result;
            }
        }

        throw new ClassNotFoundException(name);
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        if (!name.startsWith("org.bukkit.") && !name.startsWith("net.minecraft.")) {
            Class<?> result = this.classes.get(name);
            if (result == null) {
                String path = name.replace('.', '/').concat(".class");

                JarEntry entry;
                try {
                    entry = this.jar.getJarEntry(path);
                } catch (IllegalStateException var12) {
                    if (this.plugin == null) {
                        throw var12;
                    }

                    throw new IllegalStateException("The plugin classloader for " + this.plugin.getName() + " has thrown a zip file error.", var12);
                }

                if (entry != null) {
                    byte[] classBytes;
                    try (InputStream is = this.jar.getInputStream(entry)) {
                        classBytes = ByteStreams.toByteArray(is);
                    } catch (IOException var11) {
                        throw new ClassNotFoundException(name, var11);
                    }

                    classBytes = Bukkit.getServer().getUnsafe().processClass(this.description, path, classBytes);
                    int dot = name.lastIndexOf(46);
                    if (dot != -1) {
                        String pkgName = name.substring(0, dot);
                        if (this.getPackage(pkgName) == null) {
                            try {
                                if (this.manifest != null) {
                                    this.definePackage(pkgName, this.manifest, this.url);
                                } else {
                                    this.definePackage(pkgName, null, null, null, null, null, null, null);
                                }
                            } catch (IllegalArgumentException var13) {
                                if (this.getPackage(pkgName) == null) {
                                    throw new IllegalStateException("Cannot find package " + pkgName);
                                }
                            }
                        }
                    }

                    CodeSigner[] signers = entry.getCodeSigners();
                    CodeSource source = new CodeSource(this.url, signers);
                    result = this.defineClass(name, classBytes, 0, classBytes.length, source);
                }

                if (result == null) {
                    result = super.findClass(name);
                }

                this.classes.put(name, result);
                this.setClass(name, result);
            }

            return result;
        } else {
            throw new ClassNotFoundException(name);
        }
    }

    @Override
    public void close() throws IOException {
        try {
            for (Class<?> clazz : this.getClasses()) {
                this.removeClass(clazz);
            }

            super.close();
        } finally {
            this.jar.close();
        }
    }

    @NotNull
    Collection<Class<?>> getClasses() {
        return this.classes.values();
    }

    public synchronized void initialize(@NotNull JavaPlugin javaPlugin) {
        Preconditions.checkArgument(javaPlugin != null, "Initializing plugin cannot be null");
        Preconditions.checkArgument(javaPlugin.getClass().getClassLoader() == this, "Cannot initialize plugin outside of this class loader");
        if (this.plugin == null && this.pluginInit == null) {
            this.pluginState = new IllegalStateException("Initial initialization");
            this.pluginInit = javaPlugin;
            javaPlugin.init(Bukkit.getServer(), this.description, this.dataFolder, this.file, this, this.description, this.logger);
        } else {
            throw new IllegalArgumentException("Plugin already initialized!", this.pluginState);
        }
    }

    @Override
    public String toString() {
        JavaPlugin currPlugin = this.plugin != null ? this.plugin : this.pluginInit;
        return "PluginClassLoader{plugin="
            + currPlugin
            + ", pluginEnabled="
            + (currPlugin == null ? "uninitialized" : currPlugin.isEnabled())
            + ", url="
            + this.file
            + "}";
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

    @Nullable
    @Override
    public PluginClassLoaderGroup getGroup() {
        return this.classLoaderGroup;
    }

    static {
        ClassLoader.registerAsParallelCapable();
    }
}
