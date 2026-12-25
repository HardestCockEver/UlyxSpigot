package org.bukkit.plugin;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableMap.Builder;
import io.papermc.paper.plugin.configuration.PluginMeta;
import java.io.InputStream;
import java.io.Reader;
import java.io.Writer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.regex.Pattern;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.AbstractConstruct;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.Tag;
import org.yaml.snakeyaml.representer.Representer;

public final class PluginDescriptionFile implements PluginMeta {
    private static final Pattern VALID_NAME = Pattern.compile("^[A-Za-z0-9 _.-]+$");
    private static final ThreadLocal<Yaml> YAML = new ThreadLocal<Yaml>() {
        @NotNull
        protected Yaml initialValue() {
            DumperOptions dumperOptions = new DumperOptions();
            return new Yaml(new SafeConstructor(new LoaderOptions()) {
                {
                    this.yamlConstructors.put(null, new AbstractConstruct() {
                        @NotNull
                        public Object construct(@NotNull final Node node) {
                            return !node.getTag().startsWith("!@") ? SafeConstructor.undefinedConstructor.construct(node) : new PluginAwareness() {
                                @Override
                                public String toString() {
                                    return node.toString();
                                }
                            };
                        }
                    });

                    for (final PluginAwareness.Flags flag : PluginAwareness.Flags.values()) {
                        this.yamlConstructors.put(new Tag("!@" + flag.name()), new AbstractConstruct() {
                            @NotNull
                            public PluginAwareness.Flags construct(@NotNull Node node) {
                                return flag;
                            }
                        });
                    }
                }
            }, new Representer(dumperOptions), dumperOptions, new PluginDescriptionResolver());
        }
    };
    String rawName = null;
    private String name = null;
    private List<String> provides = ImmutableList.of();
    private String main = null;
    private String classLoaderOf = null;
    private List<String> depend = ImmutableList.of();
    private List<String> softDepend = ImmutableList.of();
    private List<String> loadBefore = ImmutableList.of();
    private String version = null;
    private Map<String, Map<String, Object>> commands = ImmutableMap.of();
    private String description = null;
    private List<String> authors = null;
    private List<String> contributors = null;
    private String website = null;
    private String prefix = null;
    private PluginLoadOrder order = PluginLoadOrder.POSTWORLD;
    private List<Permission> permissions = null;
    private Map<?, ?> lazyPermissions = null;
    private PermissionDefault defaultPerm = PermissionDefault.OP;
    private Set<PluginAwareness> awareness = ImmutableSet.of();
    private String apiVersion = null;
    private List<String> libraries = ImmutableList.of();
    private String paperPluginLoader;

    @Internal
    @Nullable
    public String getPaperPluginLoader() {
        return this.paperPluginLoader;
    }

    @Internal
    public PluginDescriptionFile(
        String rawName,
        String name,
        List<String> provides,
        String main,
        String classLoaderOf,
        List<String> depend,
        List<String> softDepend,
        List<String> loadBefore,
        String version,
        Map<String, Map<String, Object>> commands,
        String description,
        List<String> authors,
        List<String> contributors,
        String website,
        String prefix,
        PluginLoadOrder order,
        List<Permission> permissions,
        PermissionDefault defaultPerm,
        Set<PluginAwareness> awareness,
        String apiVersion,
        List<String> libraries
    ) {
        this.rawName = rawName;
        this.name = name;
        this.provides = provides;
        this.main = main;
        this.classLoaderOf = classLoaderOf;
        this.depend = depend;
        this.softDepend = softDepend;
        this.loadBefore = loadBefore;
        this.version = version;
        this.commands = commands;
        this.description = description;
        this.authors = authors;
        this.contributors = contributors;
        this.website = website;
        this.prefix = prefix;
        this.order = order;
        this.permissions = permissions;
        this.defaultPerm = defaultPerm;
        this.awareness = awareness;
        this.apiVersion = apiVersion;
        this.libraries = libraries;
    }

    @NotNull
    @Override
    public String getMainClass() {
        return this.main;
    }

    @NotNull
    @Override
    public PluginLoadOrder getLoadOrder() {
        return this.order;
    }

    @Nullable
    @Override
    public String getLoggerPrefix() {
        return this.prefix;
    }

    @NotNull
    @Override
    public List<String> getPluginDependencies() {
        return this.depend;
    }

    @NotNull
    @Override
    public List<String> getPluginSoftDependencies() {
        return this.softDepend;
    }

    @NotNull
    @Override
    public List<String> getLoadBeforePlugins() {
        return this.loadBefore;
    }

    @NotNull
    @Override
    public List<String> getProvidedPlugins() {
        return this.provides;
    }

    public PluginDescriptionFile(@NotNull InputStream stream) throws InvalidDescriptionException {
        this.loadMap(this.asMap(YAML.get().load(stream)));
    }

    public PluginDescriptionFile(@NotNull Reader reader) throws InvalidDescriptionException {
        this.loadMap(this.asMap(YAML.get().load(reader)));
    }

    public PluginDescriptionFile(@NotNull String pluginName, @NotNull String pluginVersion, @NotNull String mainClass) {
        this.name = this.rawName = pluginName;
        if (!VALID_NAME.matcher(this.name).matches()) {
            throw new IllegalArgumentException("name '" + this.name + "' contains invalid characters.");
        } else {
            this.name = this.name.replace(' ', '_');
            this.version = pluginVersion;
            this.main = mainClass;
        }
    }

    @NotNull
    @Override
    public String getName() {
        return this.name;
    }

    @NotNull
    public List<String> getProvides() {
        return this.provides;
    }

    @NotNull
    @Override
    public String getVersion() {
        return this.version;
    }

    @NotNull
    public String getMain() {
        return this.main;
    }

    @Nullable
    @Override
    public String getDescription() {
        return this.description;
    }

    @NotNull
    public PluginLoadOrder getLoad() {
        return this.order;
    }

    @NotNull
    @Override
    public List<String> getAuthors() {
        return this.authors;
    }

    @NotNull
    @Override
    public List<String> getContributors() {
        return this.contributors;
    }

    @Nullable
    @Override
    public String getWebsite() {
        return this.website;
    }

    @NotNull
    public List<String> getDepend() {
        return this.depend;
    }

    @NotNull
    public List<String> getSoftDepend() {
        return this.softDepend;
    }

    @NotNull
    public List<String> getLoadBefore() {
        return this.loadBefore;
    }

    @Nullable
    public String getPrefix() {
        return this.prefix;
    }

    @NotNull
    public Map<String, Map<String, Object>> getCommands() {
        return this.commands;
    }

    @NotNull
    @Override
    public List<Permission> getPermissions() {
        if (this.permissions == null) {
            if (this.lazyPermissions == null) {
                this.permissions = ImmutableList.of();
            } else {
                this.permissions = ImmutableList.copyOf(
                    Permission.loadPermissions(
                        this.lazyPermissions, "Permission node '%s' in plugin description file for " + this.getFullName() + " is invalid", this.defaultPerm
                    )
                );
                this.lazyPermissions = null;
            }
        }

        return this.permissions;
    }

    @NotNull
    @Override
    public PermissionDefault getPermissionDefault() {
        return this.defaultPerm;
    }

    @NotNull
    public Set<PluginAwareness> getAwareness() {
        return this.awareness;
    }

    @NotNull
    public String getFullName() {
        return this.name + " v" + this.version;
    }

    @Nullable
    @Override
    public String getAPIVersion() {
        return this.apiVersion;
    }

    @NotNull
    public List<String> getLibraries() {
        return this.libraries;
    }

    @Deprecated(since = "1.7.2", forRemoval = true)
    @Nullable
    public String getClassLoaderOf() {
        return this.classLoaderOf;
    }

    public void save(@NotNull Writer writer) {
        YAML.get().dump(this.saveMap(), writer);
    }

    private void loadMap(@NotNull Map<?, ?> map) throws InvalidDescriptionException {
        try {
            this.name = this.rawName = map.get("name").toString();
            if (!VALID_NAME.matcher(this.name).matches()) {
                throw new InvalidDescriptionException("name '" + this.name + "' contains invalid characters.");
            }

            this.name = this.name.replace(' ', '_');
        } catch (NullPointerException var26) {
            throw new InvalidDescriptionException(var26, "name is not defined");
        } catch (ClassCastException var27) {
            throw new InvalidDescriptionException(var27, "name is of wrong type");
        }

        this.provides = makePluginNameList(map, "provides");

        try {
            this.version = map.get("version").toString();
        } catch (NullPointerException var18) {
            throw new InvalidDescriptionException(var18, "version is not defined");
        } catch (ClassCastException var19) {
            throw new InvalidDescriptionException(var19, "version is of wrong type");
        }

        try {
            this.main = map.get("main").toString();
            if (this.main.startsWith("org.bukkit.")) {
                throw new InvalidDescriptionException("main may not be within the org.bukkit namespace");
            }
        } catch (NullPointerException var16) {
            throw new InvalidDescriptionException(var16, "main is not defined");
        } catch (ClassCastException var17) {
            throw new InvalidDescriptionException(var17, "main is of wrong type");
        }

        if (map.get("commands") != null) {
            Builder<String, Map<String, Object>> commandsBuilder = ImmutableMap.builder();

            try {
                for (Entry<?, ?> command : ((Map)map.get("commands")).entrySet()) {
                    Builder<String, Object> commandBuilder = ImmutableMap.builder();
                    if (command.getValue() != null) {
                        for (Entry<?, ?> commandEntry : ((Map)command.getValue()).entrySet()) {
                            if (commandEntry.getValue() instanceof Iterable) {
                                com.google.common.collect.ImmutableList.Builder<Object> commandSubList = ImmutableList.builder();

                                for (Object commandSubListItem : (Iterable)commandEntry.getValue()) {
                                    if (commandSubListItem != null) {
                                        commandSubList.add(commandSubListItem);
                                    }
                                }

                                commandBuilder.put(commandEntry.getKey().toString(), commandSubList.build());
                            } else if (commandEntry.getValue() != null) {
                                commandBuilder.put(commandEntry.getKey().toString(), commandEntry.getValue());
                            }
                        }
                    }

                    commandsBuilder.put(command.getKey().toString(), commandBuilder.build());
                }
            } catch (ClassCastException var25) {
                throw new InvalidDescriptionException(var25, "commands are of wrong type");
            }

            this.commands = commandsBuilder.build();
        }

        if (map.get("class-loader-of") != null) {
            this.classLoaderOf = map.get("class-loader-of").toString();
        }

        this.depend = makePluginNameList(map, "depend");
        this.softDepend = makePluginNameList(map, "softdepend");
        this.loadBefore = makePluginNameList(map, "loadbefore");
        if (map.get("website") != null) {
            this.website = map.get("website").toString();
        }

        if (map.get("description") != null) {
            this.description = map.get("description").toString();
        }

        if (map.get("load") != null) {
            try {
                this.order = PluginLoadOrder.valueOf(((String)map.get("load")).toUpperCase(Locale.ROOT).replaceAll("\\W", ""));
            } catch (ClassCastException var14) {
                throw new InvalidDescriptionException(var14, "load is of wrong type");
            } catch (IllegalArgumentException var15) {
                throw new InvalidDescriptionException(var15, "load is not a valid choice");
            }
        }

        if (map.get("authors") != null) {
            com.google.common.collect.ImmutableList.Builder<String> authorsBuilder = ImmutableList.builder();
            if (map.get("author") != null) {
                authorsBuilder.add(map.get("author").toString());
            }

            try {
                for (Object o : (Iterable)map.get("authors")) {
                    authorsBuilder.add(o.toString());
                }
            } catch (ClassCastException var23) {
                throw new InvalidDescriptionException(var23, "authors are of wrong type");
            } catch (NullPointerException var24) {
                throw new InvalidDescriptionException(var24, "authors are improperly defined");
            }

            this.authors = authorsBuilder.build();
        } else if (map.get("author") != null) {
            this.authors = ImmutableList.of(map.get("author").toString());
        } else {
            this.authors = ImmutableList.of();
        }

        if (map.get("contributors") != null) {
            com.google.common.collect.ImmutableList.Builder<String> contributorsBuilder = ImmutableList.builder();

            try {
                for (Object o : (Iterable)map.get("contributors")) {
                    contributorsBuilder.add(o.toString());
                }
            } catch (ClassCastException var22) {
                throw new InvalidDescriptionException(var22, "contributors are of wrong type");
            }

            this.contributors = contributorsBuilder.build();
        } else {
            this.contributors = ImmutableList.of();
        }

        if (map.get("default-permission") != null) {
            try {
                this.defaultPerm = PermissionDefault.getByName(map.get("default-permission").toString());
            } catch (ClassCastException var12) {
                throw new InvalidDescriptionException(var12, "default-permission is of wrong type");
            } catch (IllegalArgumentException var13) {
                throw new InvalidDescriptionException(var13, "default-permission is not a valid choice");
            }
        }

        if (map.get("awareness") instanceof Iterable) {
            Set<PluginAwareness> awareness = new HashSet<>();

            try {
                for (Object o : (Iterable)map.get("awareness")) {
                    awareness.add((PluginAwareness)o);
                }
            } catch (ClassCastException var21) {
                throw new InvalidDescriptionException(var21, "awareness has wrong type");
            }

            this.awareness = ImmutableSet.copyOf(awareness);
        }

        if (map.get("api-version") != null) {
            this.apiVersion = map.get("api-version").toString();
        }

        if (map.get("libraries") != null) {
            com.google.common.collect.ImmutableList.Builder<String> contributorsBuilder = ImmutableList.builder();

            try {
                for (Object o : (Iterable)map.get("libraries")) {
                    contributorsBuilder.add(o.toString());
                }
            } catch (ClassCastException var20) {
                throw new InvalidDescriptionException(var20, "libraries are of wrong type");
            }

            this.libraries = contributorsBuilder.build();
        } else {
            this.libraries = ImmutableList.of();
        }

        if (map.containsKey("paper-plugin-loader")) {
            this.paperPluginLoader = map.get("paper-plugin-loader").toString();
        }

        if (map.containsKey("paper-skip-libraries")) {
            String skip = map.get("paper-skip-libraries").toString();
            if (skip.equalsIgnoreCase("true")) {
                this.libraries = ImmutableList.of();
            }
        }

        try {
            this.lazyPermissions = (Map<?, ?>)map.get("permissions");
        } catch (ClassCastException var11) {
            throw new InvalidDescriptionException(var11, "permissions are of the wrong type");
        }

        if (map.get("prefix") != null) {
            this.prefix = map.get("prefix").toString();
        }
    }

    @NotNull
    private static List<String> makePluginNameList(@NotNull Map<?, ?> map, @NotNull String key) throws InvalidDescriptionException {
        Object value = map.get(key);
        if (value == null) {
            return ImmutableList.of();
        } else {
            com.google.common.collect.ImmutableList.Builder<String> builder = ImmutableList.builder();

            try {
                for (Object entry : (Iterable)value) {
                    builder.add(entry.toString().replace(' ', '_'));
                }
            } catch (ClassCastException var6) {
                throw new InvalidDescriptionException(var6, key + " is of wrong type");
            } catch (NullPointerException var7) {
                throw new InvalidDescriptionException(var7, "invalid " + key + " format");
            }

            return builder.build();
        }
    }

    @NotNull
    private Map<String, Object> saveMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("name", this.name);
        if (this.provides != null) {
            map.put("provides", this.provides);
        }

        map.put("main", this.main);
        map.put("version", this.version);
        map.put("order", this.order.toString());
        map.put("default-permission", this.defaultPerm.toString());
        if (this.commands != null) {
            map.put("command", this.commands);
        }

        if (this.depend != null) {
            map.put("depend", this.depend);
        }

        if (this.softDepend != null) {
            map.put("softdepend", this.softDepend);
        }

        if (this.website != null) {
            map.put("website", this.website);
        }

        if (this.description != null) {
            map.put("description", this.description);
        }

        if (this.authors.size() == 1) {
            map.put("author", this.authors.get(0));
        } else if (this.authors.size() > 1) {
            map.put("authors", this.authors);
        }

        if (this.contributors != null) {
            map.put("contributors", this.contributors);
        }

        if (this.apiVersion != null) {
            map.put("api-version", this.apiVersion);
        }

        if (this.libraries != null) {
            map.put("libraries", this.libraries);
        }

        if (this.classLoaderOf != null) {
            map.put("class-loader-of", this.classLoaderOf);
        }

        if (this.prefix != null) {
            map.put("prefix", this.prefix);
        }

        return map;
    }

    @NotNull
    private Map<?, ?> asMap(@NotNull Object object) throws InvalidDescriptionException {
        if (object instanceof Map) {
            return (Map<?, ?>)object;
        } else {
            throw new InvalidDescriptionException("Plugin description file is empty or not properly structured. Is " + object + "but should be a map.");
        }
    }

    @Internal
    @NotNull
    public String getRawName() {
        return this.rawName;
    }
}
