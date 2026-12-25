package io.papermc.paper.configuration;

import com.google.common.base.Preconditions;
import com.google.common.base.Suppliers;
import com.google.common.collect.Table;
import com.mojang.logging.LogUtils;
import io.leangen.geantyref.GenericTypeReflector;
import io.leangen.geantyref.TypeToken;
import io.papermc.paper.configuration.Configurations.ContextKey;
import io.papermc.paper.configuration.Configurations.ContextMap;
import io.papermc.paper.configuration.legacy.RequiresSpigotInitialization.Factory;
import io.papermc.paper.configuration.mapping.Definition;
import io.papermc.paper.configuration.mapping.InnerClassFieldDiscoverer;
import io.papermc.paper.configuration.mapping.MergeMap;
import io.papermc.paper.configuration.serializer.ComponentSerializer;
import io.papermc.paper.configuration.serializer.EnumValueSerializer;
import io.papermc.paper.configuration.serializer.IdentifierSerializer;
import io.papermc.paper.configuration.serializer.NbtPathSerializer;
import io.papermc.paper.configuration.serializer.ServerboundPacketClassSerializer;
import io.papermc.paper.configuration.serializer.StringRepresentableSerializer;
import io.papermc.paper.configuration.serializer.collection.TableSerializer;
import io.papermc.paper.configuration.serializer.collection.map.MapSerializer;
import io.papermc.paper.configuration.serializer.collection.map.FastutilMapSerializer.SomethingToPrimitive;
import io.papermc.paper.configuration.serializer.collection.map.FastutilMapSerializer.SomethingToSomething;
import io.papermc.paper.configuration.serializer.registry.RegistryHolderSerializer;
import io.papermc.paper.configuration.serializer.registry.RegistryValueSerializer;
import io.papermc.paper.configuration.transformation.Transformations;
import io.papermc.paper.configuration.transformation.Transformations.DefaultsAware;
import io.papermc.paper.configuration.transformation.global.LegacyPaperConfig;
import io.papermc.paper.configuration.transformation.global.versioned.V29_LogIPs;
import io.papermc.paper.configuration.transformation.global.versioned.V30_PacketIds;
import io.papermc.paper.configuration.transformation.global.versioned.V31_AllowNetherPropertiesToConfig;
import io.papermc.paper.configuration.transformation.world.FeatureSeedsGeneration;
import io.papermc.paper.configuration.transformation.world.LegacyPaperWorldConfig;
import io.papermc.paper.configuration.transformation.world.versioned.V29_ZeroWorldHeight;
import io.papermc.paper.configuration.transformation.world.versioned.V30_RenameFilterNbtFromSpawnEgg;
import io.papermc.paper.configuration.type.BooleanOrDefault;
import io.papermc.paper.configuration.type.DespawnRange;
import io.papermc.paper.configuration.type.Duration;
import io.papermc.paper.configuration.type.DurationOrDisabled;
import io.papermc.paper.configuration.type.EngineMode;
import io.papermc.paper.configuration.type.fallback.FallbackValueSerializer;
import io.papermc.paper.configuration.type.number.IntOr.Default;
import io.papermc.paper.configuration.type.number.IntOr.Disabled;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2LongMap;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import org.apache.commons.lang3.RandomStringUtils;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.spigotmc.SpigotConfig;
import org.spigotmc.SpigotWorldConfig;
import org.spongepowered.configurate.BasicConfigurationNode;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.ConfigurationOptions;
import org.spongepowered.configurate.NodePath;
import org.spongepowered.configurate.objectmapping.ObjectMapper;
import org.spongepowered.configurate.transformation.ConfigurationTransformation;
import org.spongepowered.configurate.transformation.TransformAction;
import org.spongepowered.configurate.transformation.ConfigurationTransformation.VersionedBuilder;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader.Builder;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class PaperConfigurations extends Configurations<GlobalConfiguration, WorldConfiguration> {
    private static final Logger LOGGER = LogUtils.getClassLogger();
    static final String GLOBAL_CONFIG_FILE_NAME = "paper-global.yml";
    static final String WORLD_DEFAULTS_CONFIG_FILE_NAME = "paper-world-defaults.yml";
    static final String WORLD_CONFIG_FILE_NAME = "paper-world.yml";
    public static final String CONFIG_DIR = "config";
    private static final String BACKUP_DIR = "legacy-backup";
    private static final String GLOBAL_HEADER = String.format(
        "This is the global configuration file for Paper.\nAs you can see, there's a lot to configure. Some options may impact gameplay, so use\nwith caution, and make sure you know what each option does before configuring.\n\nIf you need help with the configuration or have any questions related to Paper,\njoin us in our Discord or check the docs page.\n\nThe world configuration options have been moved inside\ntheir respective world folder. The files are named %s\n\nFile Reference: https://docs.papermc.io/paper/reference/global-configuration/\nDocs: https://docs.papermc.io/\nDiscord: https://discord.gg/papermc\nWebsite: https://papermc.io/",
        "paper-world.yml"
    );
    private static final String WORLD_DEFAULTS_HEADER = "This is the world defaults configuration file for Paper.\nAs you can see, there's a lot to configure. Some options may impact gameplay, so use\nwith caution, and make sure you know what each option does before configuring.\n\nIf you need help with the configuration or have any questions related to Paper,\njoin us in our Discord or check the docs page.\n\nConfiguration options here apply to all worlds, unless you specify overrides inside\nthe world-specific config file inside each world folder.\n\nFile Reference: https://docs.papermc.io/paper/reference/world-configuration/\nDocs: https://docs.papermc.io/\nDiscord: https://discord.gg/papermc\nWebsite: https://papermc.io/";
    private static final Function<ContextMap, String> WORLD_HEADER = map -> String.format(
        "This is a world configuration file for Paper.\nThis file may start empty but can be filled with settings to override ones in the %s/%s\n\nFor more information, see https://docs.papermc.io/paper/reference/configuration/#per-world-configuration\n\nWorld: %s (%s)",
        "config",
        "paper-world-defaults.yml",
        map.require(Configurations.WORLD_NAME),
        map.require(Configurations.WORLD_KEY)
    );
    private static final String MOVED_NOTICE = "The global and world default configuration files have moved to %s\nand the world-specific configuration file has been moved inside\nthe respective world folder.\n\nSee https://docs.papermc.io/paper/configuration for more information.\n";
    @VisibleForTesting
    public static final Supplier<SpigotWorldConfig> SPIGOT_WORLD_DEFAULTS = Suppliers.memoize(
        () -> new SpigotWorldConfig(RandomStringUtils.randomAlphabetic(255)) {
            public void init() {
                SpigotConfig.readConfig(SpigotWorldConfig.class, this);
            }
        }
    );
    public static final ContextKey<Supplier<SpigotWorldConfig>> SPIGOT_WORLD_CONFIG_CONTEXT_KEY = new ContextKey(
        new TypeToken<Supplier<SpigotWorldConfig>>() {}, "spigot world config"
    );
    private static final List<DefaultsAware> DEFAULT_AWARE_TRANSFORMATIONS = List.of(FeatureSeedsGeneration::apply);
    private final Map<String, WorldConfiguration> ulyxWorldConfigCache = new ConcurrentHashMap<>();

    public PaperConfigurations(Path globalFolder) {
        super(globalFolder, GlobalConfiguration.class, WorldConfiguration.class, "paper-global.yml", "paper-world-defaults.yml", "paper-world.yml");
    }

    protected int globalConfigVersion() {
        return 31;
    }

    protected int worldConfigVersion() {
        return 31;
    }

    protected Builder createLoaderBuilder() {
        return (Builder)super.createLoaderBuilder().defaultOptions(PaperConfigurations::defaultOptions);
    }

    private static ConfigurationOptions defaultOptions(ConfigurationOptions options) {
        return options.serializers(
            builder -> builder.register(MapSerializer.TYPE, new MapSerializer(false))
                .register(new EnumValueSerializer())
                .register(new ComponentSerializer())
                .register(Default.SERIALIZER)
                .register(Disabled.SERIALIZER)
                .register(io.papermc.paper.configuration.type.number.DoubleOr.Default.SERIALIZER)
                .register(io.papermc.paper.configuration.type.number.DoubleOr.Disabled.SERIALIZER)
                .register(BooleanOrDefault.SERIALIZER)
                .register(Duration.SERIALIZER)
                .register(DurationOrDisabled.SERIALIZER)
                .register(NbtPathSerializer.SERIALIZER)
                .register(IdentifierSerializer.INSTANCE)
        );
    }

    protected org.spongepowered.configurate.objectmapping.ObjectMapper.Factory.Builder createGlobalObjectMapperFactoryBuilder() {
        return defaultGlobalFactoryBuilder(super.createGlobalObjectMapperFactoryBuilder());
    }

    private static org.spongepowered.configurate.objectmapping.ObjectMapper.Factory.Builder defaultGlobalFactoryBuilder(
        org.spongepowered.configurate.objectmapping.ObjectMapper.Factory.Builder builder
    ) {
        return builder.addDiscoverer(InnerClassFieldDiscoverer.globalConfig(defaultFieldProcessors()));
    }

    protected Builder createGlobalLoaderBuilder(RegistryAccess registryAccess) {
        return (Builder)super.createGlobalLoaderBuilder(registryAccess).defaultOptions(options -> defaultGlobalOptions(registryAccess, options));
    }

    private static ConfigurationOptions defaultGlobalOptions(RegistryAccess registryAccess, ConfigurationOptions options) {
        return options.header(GLOBAL_HEADER)
            .serializers(
                builder -> builder.register(new ServerboundPacketClassSerializer())
                    .register(new RegistryValueSerializer(new TypeToken<DataComponentType<?>>() {}, registryAccess, Registries.DATA_COMPONENT_TYPE, false))
            );
    }

    public GlobalConfiguration initializeGlobalConfiguration(RegistryAccess registryAccess) throws ConfigurateException {
        GlobalConfiguration configuration = (GlobalConfiguration)super.initializeGlobalConfiguration(registryAccess);
        GlobalConfiguration.set(configuration);
        return configuration;
    }

    protected io.papermc.paper.configuration.Configurations.ContextMap.Builder createDefaultContextMap(RegistryAccess registryAccess) {
        return super.createDefaultContextMap(registryAccess).put(SPIGOT_WORLD_CONFIG_CONTEXT_KEY, SPIGOT_WORLD_DEFAULTS);
    }

    protected org.spongepowered.configurate.objectmapping.ObjectMapper.Factory.Builder createWorldObjectMapperFactoryBuilder(ContextMap contextMap) {
        return super.createWorldObjectMapperFactoryBuilder(contextMap)
            .addNodeResolver(new Factory((SpigotWorldConfig)((Supplier)contextMap.require(SPIGOT_WORLD_CONFIG_CONTEXT_KEY)).get()))
            .addNodeResolver(new io.papermc.paper.configuration.NestedSetting.Factory())
            .addDiscoverer(InnerClassFieldDiscoverer.worldConfig(createWorldConfigInstance(contextMap), defaultFieldProcessors()));
    }

    private static WorldConfiguration createWorldConfigInstance(ContextMap contextMap) {
        return new WorldConfiguration(
            (SpigotWorldConfig)((Supplier)contextMap.require(SPIGOT_WORLD_CONFIG_CONTEXT_KEY)).get(), (Identifier)contextMap.require(Configurations.WORLD_KEY)
        );
    }

    protected Builder createWorldConfigLoaderBuilder(ContextMap contextMap) {
        RegistryAccess access = (RegistryAccess)contextMap.require(Configurations.REGISTRY_ACCESS);
        return (Builder)super.createWorldConfigLoaderBuilder(contextMap)
            .defaultOptions(
                options -> options.header(
                        ((String)contextMap.require(Configurations.WORLD_NAME)).equals("__world_defaults__")
                            ? "This is the world defaults configuration file for Paper.\nAs you can see, there's a lot to configure. Some options may impact gameplay, so use\nwith caution, and make sure you know what each option does before configuring.\n\nIf you need help with the configuration or have any questions related to Paper,\njoin us in our Discord or check the docs page.\n\nConfiguration options here apply to all worlds, unless you specify overrides inside\nthe world-specific config file inside each world folder.\n\nFile Reference: https://docs.papermc.io/paper/reference/world-configuration/\nDocs: https://docs.papermc.io/\nDiscord: https://discord.gg/papermc\nWebsite: https://papermc.io/"
                            : WORLD_HEADER.apply(contextMap)
                    )
                    .serializers(
                        serializers -> serializers.register(
                                new TypeToken<Reference2IntMap<?>>() {}, new SomethingToPrimitive<Reference2IntMap<?>>(Reference2IntOpenHashMap::new, int.class)
                            )
                            .register(new TypeToken<Reference2LongMap<?>>() {}, new SomethingToPrimitive<Reference2LongMap<?>>(Reference2LongOpenHashMap::new, long.class))
                            .register(new TypeToken<Reference2ObjectMap<?, ?>>() {}, new SomethingToSomething<Reference2ObjectMap<?, ?>>(Reference2ObjectOpenHashMap::new))
                            .register(new TypeToken<Table<?, ?, ?>>() {}, new TableSerializer())
                            .register(DespawnRange.class, DespawnRange.SERIALIZER)
                            .register(StringRepresentableSerializer::isValidFor, new StringRepresentableSerializer())
                            .register(EngineMode.SERIALIZER)
                            .register(
                                FallbackValueSerializer.create(
                                    (SpigotWorldConfig)((Supplier)contextMap.require(SPIGOT_WORLD_CONFIG_CONTEXT_KEY)).get(), MinecraftServer::getServer
                                )
                            )
                            .register(new RegistryValueSerializer(new TypeToken<EntityType<?>>() {}, access, Registries.ENTITY_TYPE, true))
                            .register(new RegistryValueSerializer(Item.class, access, Registries.ITEM, true))
                            .register(new RegistryValueSerializer(Block.class, access, Registries.BLOCK, true))
                            .register(new RegistryHolderSerializer(new TypeToken<ConfiguredFeature<?, ?>>() {}, access, Registries.CONFIGURED_FEATURE, false))
                    )
            );
    }

    protected void applyWorldConfigTransformations(ContextMap contextMap, ConfigurationNode node, @Nullable ConfigurationNode defaultsNode) throws ConfigurateException {
        org.spongepowered.configurate.transformation.ConfigurationTransformation.Builder builder = ConfigurationTransformation.builder();

        for (NodePath path : RemovedConfigurations.REMOVED_WORLD_PATHS) {
            builder.addAction(path, TransformAction.remove());
        }

        builder.build().apply(node);
        VersionedBuilder versionedBuilder = Transformations.versionedBuilder();
        V29_ZeroWorldHeight.apply(versionedBuilder);
        V30_RenameFilterNbtFromSpawnEgg.apply(versionedBuilder);
        versionedBuilder.build().apply(node);
    }

    protected void applyGlobalConfigTransformations(ConfigurationNode node) throws ConfigurateException {
        org.spongepowered.configurate.transformation.ConfigurationTransformation.Builder builder = ConfigurationTransformation.builder();

        for (NodePath path : RemovedConfigurations.REMOVED_GLOBAL_PATHS) {
            builder.addAction(path, TransformAction.remove());
        }

        builder.build().apply(node);
        VersionedBuilder versionedBuilder = Transformations.versionedBuilder();
        V29_LogIPs.apply(versionedBuilder);
        V30_PacketIds.apply(versionedBuilder);
        V31_AllowNetherPropertiesToConfig.apply(versionedBuilder);
        versionedBuilder.build().apply(node);
    }

    protected void applyDefaultsAwareWorldConfigTransformations(ContextMap contextMap, ConfigurationNode worldNode, ConfigurationNode defaultsNode) throws ConfigurateException {
        org.spongepowered.configurate.transformation.ConfigurationTransformation.Builder builder = ConfigurationTransformation.builder();
        DEFAULT_AWARE_TRANSFORMATIONS.forEach(transform -> transform.apply(builder, contextMap, defaultsNode));
        builder.build().apply(worldNode);
    }

    public WorldConfiguration createWorldConfig(ContextMap contextMap) {
        String levelName = (String)contextMap.require(Configurations.WORLD_NAME);

        try {
            if (UlyxConfig.isPerformanceCacheWorldConfigurations()) {
                WorldConfiguration cached = this.ulyxWorldConfigCache.get(levelName);
                if (cached != null) {
                    return cached;
                } else {
                    WorldConfiguration created = (WorldConfiguration)super.createWorldConfig(contextMap);
                    this.ulyxWorldConfigCache.put(levelName, created);
                    return created;
                }
            } else {
                return (WorldConfiguration)super.createWorldConfig(contextMap);
            }
        } catch (IOException var5) {
            throw new RuntimeException("Could not create world config for " + levelName, var5);
        }
    }

    protected boolean isConfigType(Type type) {
        return ConfigurationPart.class.isAssignableFrom(GenericTypeReflector.erase(type));
    }

    public void reloadConfigs(MinecraftServer server) {
        try {
            this.ulyxWorldConfigCache.clear();
            this.initializeGlobalConfiguration(server.registryAccess(), reloader(super.globalConfigClass, GlobalConfiguration.get()));
            this.initializeWorldDefaultsConfiguration(server.registryAccess());

            for (ServerLevel level : server.getAllLevels()) {
                this.createWorldConfig(createWorldContextMap(level), reloader(super.worldConfigClass, level.paperConfig()));
            }
        } catch (Exception var4) {
            throw new RuntimeException("Could not reload paper configuration files", var4);
        }
    }

    private static List<Definition<?, ?, ? extends io.papermc.paper.configuration.mapping.FieldProcessor.Factory<?, ?>>> defaultFieldProcessors() {
        return List.of(MergeMap.DEFINITION);
    }

    private static ContextMap createWorldContextMap(ServerLevel level) {
        return createWorldContextMap(
            level.levelStorageAccess.levelDirectory.path(),
            level.serverLevelData.getLevelName(),
            level.dimension().identifier(),
            level.spigotConfig,
            level.registryAccess(),
            level.getGameRules()
        );
    }

    public static ContextMap createWorldContextMap(
        Path dir, String levelName, Identifier worldKey, SpigotWorldConfig spigotConfig, RegistryAccess registryAccess, GameRules gameRules
    ) {
        return ContextMap.builder()
            .put(Configurations.WORLD_DIRECTORY, dir)
            .put(Configurations.WORLD_NAME, levelName)
            .put(Configurations.WORLD_KEY, worldKey)
            .put(SPIGOT_WORLD_CONFIG_CONTEXT_KEY, Suppliers.ofInstance(spigotConfig))
            .put(Configurations.REGISTRY_ACCESS, registryAccess)
            .put(Configurations.GAME_RULES, gameRules)
            .build();
    }

    public static PaperConfigurations setup(Path legacyConfig, Path configDir, Path worldFolder, File spigotConfig) throws Exception {
        Path legacy = Files.isSymbolicLink(legacyConfig) ? Files.readSymbolicLink(legacyConfig) : legacyConfig;
        if (needsConverting(legacyConfig)) {
            String legacyFileName = legacyConfig.getFileName().toString();

            try {
                if (Files.exists(configDir) && !Files.isDirectory(configDir)) {
                    throw new RuntimeException(
                        "Paper needs to create a '"
                            + configDir.toAbsolutePath()
                            + "' folder. You already have a non-directory named '"
                            + configDir.toAbsolutePath()
                            + "'. Please remove it and restart the server."
                    );
                }

                Path backupDir = configDir.resolve("legacy-backup");
                if (Files.exists(backupDir) && !Files.isDirectory(backupDir)) {
                    throw new RuntimeException(
                        "Paper needs to create a 'legacy-backup' directory in the '"
                            + configDir.toAbsolutePath()
                            + "' folder. You already have a non-directory named 'legacy-backup'. Please remove it and restart the server."
                    );
                }

                createDirectoriesSymlinkAware(backupDir);
                String backupFileName = legacyFileName + ".old";
                Path legacyConfigBackup = backupDir.resolve(backupFileName);
                if (Files.exists(legacyConfigBackup) && !Files.isRegularFile(legacyConfigBackup)) {
                    throw new RuntimeException(
                        "Paper needs to create a '"
                            + backupFileName
                            + "' file in the '"
                            + backupDir.toAbsolutePath()
                            + "' folder. You already have a non-file named '"
                            + backupFileName
                            + "'. Please remove it and restart the server."
                    );
                }

                Files.move(legacyConfig.toRealPath(), legacyConfigBackup, StandardCopyOption.REPLACE_EXISTING);
                if (Files.isSymbolicLink(legacyConfig)) {
                    Files.delete(legacyConfig);
                }

                Path replacementFile = legacy.resolveSibling(legacyFileName + "-README.txt");
                if (Files.notExists(replacementFile)) {
                    Files.createFile(replacementFile);
                    Files.writeString(
                        replacementFile,
                        String.format(
                            "The global and world default configuration files have moved to %s\nand the world-specific configuration file has been moved inside\nthe respective world folder.\n\nSee https://docs.papermc.io/paper/configuration for more information.\n",
                            configDir.toAbsolutePath()
                        )
                    );
                }

                convert(legacyConfigBackup, configDir, worldFolder, spigotConfig);
            } catch (IOException var11) {
                throw new RuntimeException("Could not convert '" + legacyFileName + "' to the new configuration format", var11);
            }
        }

        try {
            createDirectoriesSymlinkAware(configDir);
            return new PaperConfigurations(configDir);
        } catch (IOException var10) {
            throw new RuntimeException("Could not setup PaperConfigurations", var10);
        }
    }

    private static void convert(Path legacyConfig, Path configDir, Path worldFolder, File spigotConfig) throws Exception {
        createDirectoriesSymlinkAware(configDir);
        YamlConfigurationLoader legacyLoader = ConfigurationLoaders.naturallySortedWithoutHeader(legacyConfig);
        YamlConfigurationLoader globalLoader = ConfigurationLoaders.naturallySortedWithoutHeader(configDir.resolve("paper-global.yml"));
        YamlConfigurationLoader worldDefaultsLoader = ConfigurationLoaders.naturallySortedWithoutHeader(configDir.resolve("paper-world-defaults.yml"));
        ConfigurationNode legacy = legacyLoader.load();
        Preconditions.checkState(!legacy.virtual(), "can't be virtual");
        int version = legacy.node(new Object[]{"config-version"}).getInt();
        ConfigurationNode legacyWorldSettings = legacy.node(new Object[]{"world-settings"}).copy();
        Preconditions.checkState(!legacyWorldSettings.virtual(), "can't be virtual");
        legacy.removeChild("world-settings");
        YamlConfiguration spigotConfiguration = loadLegacyConfigFile(spigotConfig);
        LegacyPaperConfig.transformation(spigotConfiguration).apply(legacy);
        spigotConfiguration.save(spigotConfig);
        legacy.mergeFrom(legacy.node(new Object[]{"settings"}));
        legacy.removeChild("settings");
        LegacyPaperConfig.toNewFormat().apply(legacy);
        globalLoader.save(legacy);
        ConfigurationNode worldDefaults = legacyWorldSettings.node(new Object[]{"default"}).copy();
        Preconditions.checkState(!worldDefaults.virtual());
        worldDefaults.node(new Object[]{"config-version"}).raw(version);
        legacyWorldSettings.removeChild("default");
        LegacyPaperWorldConfig.transformation().apply(worldDefaults);
        LegacyPaperWorldConfig.toNewFormat().apply(worldDefaults);
        worldDefaultsLoader.save(worldDefaults);
        legacyWorldSettings.childrenMap().forEach((world, legacyWorldNode) -> {
            try {
                legacyWorldNode.node(new Object[]{"config-version"}).raw(version);
                LegacyPaperWorldConfig.transformation().apply(legacyWorldNode);
                LegacyPaperWorldConfig.toNewFormat().apply(legacyWorldNode);
                ConfigurationLoaders.naturallySortedWithoutHeader(worldFolder.resolve(world.toString()).resolve("paper-world.yml")).save(legacyWorldNode);
            } catch (ConfigurateException var5x) {
                var5x.printStackTrace();
            }
        });
    }

    private static boolean needsConverting(Path legacyConfig) {
        return Files.exists(legacyConfig) && Files.isRegularFile(legacyConfig);
    }

    @Deprecated
    public YamlConfiguration createLegacyObject(MinecraftServer server) {
        YamlConfiguration global = YamlConfiguration.loadConfiguration(super.globalFolder.resolve(super.globalConfigFileName).toFile());
        ConfigurationSection worlds = global.createSection("__________WORLDS__________");
        worlds.set("__defaults__", YamlConfiguration.loadConfiguration(super.globalFolder.resolve(super.defaultWorldConfigFileName).toFile()));

        for (ServerLevel level : server.getAllLevels()) {
            worlds.set(level.getWorld().getName(), YamlConfiguration.loadConfiguration(this.getWorldConfigFile(level).toFile()));
        }

        return global;
    }

    @Deprecated
    public static YamlConfiguration loadLegacyConfigFile(File configFile) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        if (configFile.exists()) {
            try {
                config.load(configFile);
            } catch (Exception var3) {
                throw new Exception("Failed to load configuration file: " + configFile.getName(), var3);
            }
        }

        return config;
    }

    @VisibleForTesting
    static ConfigurationNode createForTesting(RegistryAccess registryAccess) {
        org.spongepowered.configurate.objectmapping.ObjectMapper.Factory factory = defaultGlobalFactoryBuilder(ObjectMapper.factoryBuilder()).build();
        ConfigurationOptions options = defaultGlobalOptions(registryAccess, defaultOptions(ConfigurationOptions.defaults()))
            .serializers(
                builder -> builder.register(type -> ConfigurationPart.class.isAssignableFrom(GenericTypeReflector.erase(type)), factory.asTypeSerializer())
            );
        return BasicConfigurationNode.root(options);
    }

    static void createDirectoriesSymlinkAware(Path path) throws IOException {
        if (!Files.isDirectory(path)) {
            Files.createDirectories(path);
        }
    }
}
