package org.bukkit;

import com.destroystokyo.paper.entity.ai.MobGoals;
import io.papermc.paper.ban.BanListType;
import io.papermc.paper.configuration.ServerConfiguration;
import io.papermc.paper.datapack.DatapackManager;
import io.papermc.paper.math.Position;
import io.papermc.paper.threadedregions.scheduler.AsyncScheduler;
import io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler;
import io.papermc.paper.threadedregions.scheduler.RegionScheduler;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.InetAddress;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Logger;
import net.kyori.adventure.audience.ForwardingAudience;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.md_5.bungee.api.chat.BaseComponent;
import org.bukkit.advancement.Advancement;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarFlag;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.boss.KeyedBossBar;
import org.bukkit.command.CommandException;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityFactory;
import org.bukkit.entity.Player;
import org.bukkit.entity.SpawnCategory;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.help.HelpMap;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemCraftResult;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.Recipe;
import org.bukkit.loot.LootTable;
import org.bukkit.map.MapCursor;
import org.bukkit.map.MapView;
import org.bukkit.packs.ResourcePack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.ServicesManager;
import org.bukkit.plugin.messaging.Messenger;
import org.bukkit.plugin.messaging.PluginMessageRecipient;
import org.bukkit.potion.PotionBrewer;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.ScoreboardManager;
import org.bukkit.structure.StructureManager;
import org.bukkit.util.CachedServerIcon;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.Internal;

public interface Server extends PluginMessageRecipient, ForwardingAudience {
    String BROADCAST_CHANNEL_ADMINISTRATIVE = "bukkit.broadcast.admin";
    String BROADCAST_CHANNEL_USERS = "bukkit.broadcast.user";

    @NotNull
    File getPluginsFolder();

    @NotNull
    String getName();

    @NotNull
    String getVersion();

    @NotNull
    String getBukkitVersion();

    @NotNull
    String getMinecraftVersion();

    @NotNull
    Collection<? extends Player> getOnlinePlayers();

    int getMaxPlayers();

    void setMaxPlayers(int var1);

    int getPort();

    int getViewDistance();

    int getSimulationDistance();

    @NotNull
    String getIp();

    @NotNull
    String getWorldType();

    boolean getGenerateStructures();

    int getMaxWorldSize();

    boolean getAllowEnd();

    boolean getAllowNether();

    boolean isLoggingIPs();

    @NotNull
    List<String> getInitialEnabledPacks();

    @NotNull
    List<String> getInitialDisabledPacks();

    @NotNull
    ServerTickManager getServerTickManager();

    @Nullable
    ResourcePack getServerResourcePack();

    @NotNull
    String getResourcePack();

    @NotNull
    String getResourcePackHash();

    @NotNull
    String getResourcePackPrompt();

    boolean isResourcePackRequired();

    boolean hasWhitelist();

    void setWhitelist(boolean var1);

    boolean isWhitelistEnforced();

    void setWhitelistEnforced(boolean var1);

    @NotNull
    Set<OfflinePlayer> getWhitelistedPlayers();

    void reloadWhitelist();

    @Deprecated
    default int broadcastMessage(@NotNull String message) {
        return this.broadcast(message, "bukkit.broadcast.user");
    }

    @Deprecated
    default void broadcast(@NotNull BaseComponent component) {
        this.spigot().broadcast(component);
    }

    @Deprecated
    default void broadcast(@NotNull BaseComponent... components) {
        this.spigot().broadcast(components);
    }

    default void sendRichMessage(@NotNull String message) {
        this.sendMessage(MiniMessage.miniMessage().deserialize(message, this));
    }

    default void sendRichMessage(@NotNull String message, @NotNull TagResolver... resolvers) {
        this.sendMessage(MiniMessage.miniMessage().deserialize(message, this, resolvers));
    }

    default void sendPlainMessage(@NotNull String message) {
        this.sendMessage(Component.text(message));
    }

    @NotNull
    String getUpdateFolder();

    @NotNull
    File getUpdateFolderFile();

    long getConnectionThrottle();

    @Deprecated(since = "1.18.1")
    default int getTicksPerAnimalSpawns() {
        return this.getTicksPerSpawns(SpawnCategory.ANIMAL);
    }

    @Deprecated(since = "1.18.1")
    default int getTicksPerMonsterSpawns() {
        return this.getTicksPerSpawns(SpawnCategory.MONSTER);
    }

    @Deprecated(since = "1.18.1")
    default int getTicksPerWaterSpawns() {
        return this.getTicksPerSpawns(SpawnCategory.WATER_ANIMAL);
    }

    @Deprecated(since = "1.18.1")
    default int getTicksPerWaterAmbientSpawns() {
        return this.getTicksPerSpawns(SpawnCategory.WATER_AMBIENT);
    }

    @Deprecated(since = "1.18.1")
    default int getTicksPerWaterUndergroundCreatureSpawns() {
        return this.getTicksPerSpawns(SpawnCategory.WATER_UNDERGROUND_CREATURE);
    }

    @Deprecated(since = "1.18.1")
    default int getTicksPerAmbientSpawns() {
        return this.getTicksPerSpawns(SpawnCategory.AMBIENT);
    }

    int getTicksPerSpawns(@NotNull SpawnCategory var1);

    @Nullable
    Player getPlayer(@NotNull String var1);

    @Nullable
    Player getPlayerExact(@NotNull String var1);

    @NotNull
    List<Player> matchPlayer(@NotNull String var1);

    @Nullable
    Player getPlayer(@NotNull UUID var1);

    @Nullable
    UUID getPlayerUniqueId(@NotNull String var1);

    @NotNull
    PluginManager getPluginManager();

    @NotNull
    BukkitScheduler getScheduler();

    @NotNull
    ServicesManager getServicesManager();

    @NotNull
    List<World> getWorlds();

    boolean isTickingWorlds();

    @Nullable
    World createWorld(@NotNull WorldCreator var1);

    boolean unloadWorld(@NotNull String var1, boolean var2);

    boolean unloadWorld(@NotNull World var1, boolean var2);

    @NotNull
    World getRespawnWorld();

    void setRespawnWorld(@NotNull World var1);

    @Nullable
    World getWorld(@NotNull String var1);

    @Nullable
    World getWorld(@NotNull UUID var1);

    @Nullable
    default World getWorld(@NotNull NamespacedKey worldKey) {
        return this.getWorld((Key)worldKey);
    }

    @Nullable
    World getWorld(@NotNull Key var1);

    @NotNull
    WorldBorder createWorldBorder();

    @Nullable
    MapView getMap(int var1);

    @NotNull
    MapView createMap(@NotNull World var1);

    @Deprecated
    @NotNull
    default ItemStack createExplorerMap(@NotNull World world, @NotNull Location location, @NotNull StructureType structureType) {
        return this.createExplorerMap(world, location, structureType, 100, true);
    }

    @Deprecated
    @NotNull
    ItemStack createExplorerMap(@NotNull World var1, @NotNull Location var2, @NotNull StructureType var3, int var4, boolean var5);

    @Nullable
    default ItemStack createExplorerMap(@NotNull World world, @NotNull Location location, @NotNull StructureType structureType, @NotNull MapCursor.Type mapIcon) {
        return this.createExplorerMap(world, location, structureType, mapIcon, 100, true);
    }

    @Nullable
    ItemStack createExplorerMap(@NotNull World var1, @NotNull Location var2, @NotNull StructureType var3, @NotNull MapCursor.Type var4, int var5, boolean var6);

    void reload();

    void reloadData();

    void updateResources();

    void updateRecipes();

    @NotNull
    @Internal
    Logger getLogger();

    @Nullable
    PluginCommand getPluginCommand(@NotNull String var1);

    void savePlayers();

    boolean dispatchCommand(@NotNull CommandSender var1, @NotNull String var2) throws CommandException;

    @Contract("null -> false")
    default boolean addRecipe(@Nullable Recipe recipe) {
        return this.addRecipe(recipe, false);
    }

    @Contract("null, _ -> false")
    boolean addRecipe(@Nullable Recipe var1, boolean var2);

    @NotNull
    List<Recipe> getRecipesFor(@NotNull ItemStack var1);

    @Nullable
    Recipe getRecipe(@NotNull NamespacedKey var1);

    @Nullable
    Recipe getCraftingRecipe(@NotNull ItemStack[] var1, @NotNull World var2);

    @NotNull
    default ItemStack craftItem(@NotNull ItemStack[] craftingMatrix, @NotNull World world, @NotNull Player player) {
        return this.craftItemResult(craftingMatrix, world, player).getResult();
    }

    @NotNull
    default ItemStack craftItem(@NotNull ItemStack[] craftingMatrix, @NotNull World world) {
        return this.craftItemResult(craftingMatrix, world).getResult();
    }

    @NotNull
    ItemCraftResult craftItemResult(@NotNull ItemStack[] var1, @NotNull World var2, @NotNull Player var3);

    @NotNull
    ItemCraftResult craftItemResult(@NotNull ItemStack[] var1, @NotNull World var2);

    @NotNull
    Iterator<Recipe> recipeIterator();

    void clearRecipes();

    void resetRecipes();

    default boolean removeRecipe(@NotNull NamespacedKey key) {
        return this.removeRecipe(key, false);
    }

    boolean removeRecipe(@NotNull NamespacedKey var1, boolean var2);

    @NotNull
    Map<String, String[]> getCommandAliases();

    int getSpawnRadius();

    void setSpawnRadius(int var1);

    @Deprecated(since = "1.19.3", forRemoval = true)
    default boolean shouldSendChatPreviews() {
        return false;
    }

    boolean isEnforcingSecureProfiles();

    boolean isAcceptingTransfers();

    boolean getHideOnlinePlayers();

    boolean getOnlineMode();

    @NotNull
    ServerConfiguration getServerConfig();

    boolean getAllowFlight();

    boolean isHardcore();

    void shutdown();

    @Deprecated
    default int broadcast(@NotNull String message, @NotNull String permission) {
        return this.broadcast(LegacyComponentSerializer.legacySection().deserialize(message), permission);
    }

    default int broadcast(@NotNull Component message) {
        return this.broadcast(message, "bukkit.broadcast.user");
    }

    int broadcast(@NotNull Component var1, @NotNull String var2);

    @NotNull
    OfflinePlayer getOfflinePlayer(@NotNull String var1);

    @Nullable
    OfflinePlayer getOfflinePlayerIfCached(@NotNull String var1);

    @NotNull
    OfflinePlayer getOfflinePlayer(@NotNull UUID var1);

    @Deprecated(since = "1.18.1")
    @NotNull
    PlayerProfile createPlayerProfile(@Nullable UUID var1, @Nullable String var2);

    @Deprecated(since = "1.18.1")
    @NotNull
    PlayerProfile createPlayerProfile(@NotNull UUID var1);

    @Deprecated(since = "1.18.1")
    @NotNull
    PlayerProfile createPlayerProfile(@NotNull String var1);

    @NotNull
    Set<String> getIPBans();

    @Deprecated(since = "1.20.1")
    void banIP(@NotNull String var1);

    @Deprecated(since = "1.20.1")
    void unbanIP(@NotNull String var1);

    void banIP(@NotNull InetAddress var1);

    void unbanIP(@NotNull InetAddress var1);

    @NotNull
    Set<OfflinePlayer> getBannedPlayers();

    @Deprecated
    @NotNull
    <T extends BanList<?>> T getBanList(@NotNull BanList.Type var1);

    @NotNull
    <B extends BanList<E>, E> B getBanList(@NotNull BanListType<B> var1);

    @NotNull
    Set<OfflinePlayer> getOperators();

    @NotNull
    GameMode getDefaultGameMode();

    void setDefaultGameMode(@NotNull GameMode var1);

    boolean forcesDefaultGameMode();

    @NotNull
    ConsoleCommandSender getConsoleSender();

    @NotNull
    CommandSender createCommandSender(@NotNull Consumer<? super Component> var1);

    @NotNull
    File getWorldContainer();

    @NotNull
    OfflinePlayer[] getOfflinePlayers();

    @NotNull
    Messenger getMessenger();

    @NotNull
    HelpMap getHelpMap();

    @NotNull
    Inventory createInventory(@Nullable InventoryHolder var1, @NotNull InventoryType var2);

    @NotNull
    Inventory createInventory(@Nullable InventoryHolder var1, @NotNull InventoryType var2, @NotNull Component var3);

    @Deprecated
    @NotNull
    Inventory createInventory(@Nullable InventoryHolder var1, @NotNull InventoryType var2, @NotNull String var3);

    @NotNull
    Inventory createInventory(@Nullable InventoryHolder var1, int var2) throws IllegalArgumentException;

    @NotNull
    Inventory createInventory(@Nullable InventoryHolder var1, int var2, @NotNull Component var3) throws IllegalArgumentException;

    @Deprecated
    @NotNull
    Inventory createInventory(@Nullable InventoryHolder var1, int var2, @NotNull String var3) throws IllegalArgumentException;

    @Deprecated(since = "1.21.4")
    @NotNull
    Merchant createMerchant(@Nullable Component var1);

    @Deprecated
    @NotNull
    Merchant createMerchant(@Nullable String var1);

    int getMaxChainedNeighborUpdates();

    @NotNull
    Merchant createMerchant();

    @Deprecated(since = "1.18.1")
    default int getMonsterSpawnLimit() {
        return this.getSpawnLimit(SpawnCategory.MONSTER);
    }

    @Deprecated(since = "1.18.1")
    default int getAnimalSpawnLimit() {
        return this.getSpawnLimit(SpawnCategory.ANIMAL);
    }

    @Deprecated(since = "1.18.1")
    default int getWaterAnimalSpawnLimit() {
        return this.getSpawnLimit(SpawnCategory.WATER_ANIMAL);
    }

    @Deprecated(since = "1.18.1")
    default int getWaterAmbientSpawnLimit() {
        return this.getSpawnLimit(SpawnCategory.WATER_AMBIENT);
    }

    @Deprecated(since = "1.18.1")
    default int getWaterUndergroundCreatureSpawnLimit() {
        return this.getSpawnLimit(SpawnCategory.WATER_UNDERGROUND_CREATURE);
    }

    @Deprecated(since = "1.18.1")
    default int getAmbientSpawnLimit() {
        return this.getSpawnLimit(SpawnCategory.AMBIENT);
    }

    int getSpawnLimit(@NotNull SpawnCategory var1);

    boolean isPrimaryThread();

    @NotNull Component motd();

    void motd(@NotNull Component var1);

    @Nullable Component shutdownMessage();

    @Deprecated
    @NotNull
    String getMotd();

    @Deprecated
    void setMotd(@NotNull String var1);

    @NotNull
    @Experimental
    ServerLinks getServerLinks();

    @Deprecated
    @Nullable
    String getShutdownMessage();

    @NotNull
    Warning.WarningState getWarningState();

    @NotNull
    ItemFactory getItemFactory();

    @NotNull
    EntityFactory getEntityFactory();

    @NotNull
    ScoreboardManager getScoreboardManager();

    @NotNull
    Criteria getScoreboardCriteria(@NotNull String var1);

    @Nullable
    CachedServerIcon getServerIcon();

    @NotNull
    CachedServerIcon loadServerIcon(@NotNull File var1) throws IllegalArgumentException, Exception;

    @NotNull
    CachedServerIcon loadServerIcon(@NotNull BufferedImage var1) throws IllegalArgumentException, Exception;

    void setIdleTimeout(int var1);

    int getIdleTimeout();

    int getPauseWhenEmptyTime();

    void setPauseWhenEmptyTime(int var1);

    @NotNull
    ChunkGenerator.ChunkData createChunkData(@NotNull World var1);

    @NotNull
    BossBar createBossBar(@Nullable String var1, @NotNull BarColor var2, @NotNull BarStyle var3, @NotNull BarFlag... var4);

    @NotNull
    KeyedBossBar createBossBar(@NotNull NamespacedKey var1, @Nullable String var2, @NotNull BarColor var3, @NotNull BarStyle var4, @NotNull BarFlag... var5);

    @NotNull
    Iterator<KeyedBossBar> getBossBars();

    @Nullable
    KeyedBossBar getBossBar(@NotNull NamespacedKey var1);

    boolean removeBossBar(@NotNull NamespacedKey var1);

    @Nullable
    Entity getEntity(@NotNull UUID var1);

    double @NotNull [] getTPS();

    long @NotNull [] getTickTimes();

    double getAverageTickTime();

    @NotNull
    CommandMap getCommandMap();

    @Nullable
    Advancement getAdvancement(@NotNull NamespacedKey var1);

    @NotNull
    Iterator<Advancement> advancementIterator();

    @NotNull
    BlockData createBlockData(@NotNull Material var1);

    @NotNull
    BlockData createBlockData(@NotNull Material var1, @Nullable Consumer<? super BlockData> var2);

    @NotNull
    BlockData createBlockData(@NotNull String var1) throws IllegalArgumentException;

    @NotNull
    @Contract("null, null -> fail")
    BlockData createBlockData(@Nullable Material var1, @Nullable String var2) throws IllegalArgumentException;

    @Nullable
    <T extends Keyed> Tag<T> getTag(@NotNull String var1, @NotNull NamespacedKey var2, @NotNull Class<T> var3);

    @NotNull
    <T extends Keyed> Iterable<Tag<T>> getTags(@NotNull String var1, @NotNull Class<T> var2);

    @Nullable
    LootTable getLootTable(@NotNull NamespacedKey var1);

    @NotNull
    List<Entity> selectEntities(@NotNull CommandSender var1, @NotNull String var2) throws IllegalArgumentException;

    @NotNull
    StructureManager getStructureManager();

    @Deprecated(since = "1.20.6")
    @Nullable
    <T extends Keyed> Registry<T> getRegistry(@NotNull Class<T> var1);

    @Deprecated(since = "1.7.2")
    @NotNull
    UnsafeValues getUnsafe();

    @Deprecated(since = "1.21.4", forRemoval = true)
    @NotNull
    Server.Spigot spigot();

    void restart();

    void reloadPermissions();

    boolean reloadCommandAliases();

    boolean suggestPlayerNamesWhenNullTabCompletions();

    @Deprecated
    @NotNull
    String getPermissionMessage();

    @NotNull
    Component permissionMessage();

    @NotNull
    PlayerProfile createProfile(@NotNull UUID var1);

    @NotNull
    PlayerProfile createProfile(@NotNull String var1);

    @NotNull
    PlayerProfile createProfile(@Nullable UUID var1, @Nullable String var2);

    @NotNull
    PlayerProfile createProfileExact(@Nullable UUID var1, @Nullable String var2);

    int getCurrentTick();

    boolean isStopping();

    @NotNull
    MobGoals getMobGoals();

    @NotNull
    DatapackManager getDatapackManager();

    @NotNull
    PotionBrewer getPotionBrewer();

    @NotNull
    RegionScheduler getRegionScheduler();

    @NotNull
    AsyncScheduler getAsyncScheduler();

    @NotNull
    GlobalRegionScheduler getGlobalRegionScheduler();

    boolean isOwnedByCurrentRegion(@NotNull World var1, @NotNull Position var2);

    boolean isOwnedByCurrentRegion(@NotNull World var1, @NotNull Position var2, int var3);

    boolean isOwnedByCurrentRegion(@NotNull Location var1);

    boolean isOwnedByCurrentRegion(@NotNull Location var1, int var2);

    default boolean isOwnedByCurrentRegion(@NotNull Block block) {
        return this.isOwnedByCurrentRegion(block.getLocation());
    }

    boolean isOwnedByCurrentRegion(@NotNull World var1, int var2, int var3);

    boolean isOwnedByCurrentRegion(@NotNull World var1, int var2, int var3, int var4);

    boolean isOwnedByCurrentRegion(@NotNull World var1, int var2, int var3, int var4, int var5);

    boolean isOwnedByCurrentRegion(@NotNull Entity var1);

    boolean isGlobalTickThread();

    boolean isPaused();

    void allowPausing(@NotNull Plugin var1, boolean var2);

    public static class Spigot {
        @Deprecated(since = "1.21.4", forRemoval = true)
        @NotNull
        public YamlConfiguration getConfig() {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated(since = "1.21.4", forRemoval = true)
        @NotNull
        public YamlConfiguration getBukkitConfig() {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated(since = "1.21.4", forRemoval = true)
        @NotNull
        public YamlConfiguration getSpigotConfig() {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated(since = "1.21.4", forRemoval = true)
        @NotNull
        public YamlConfiguration getPaperConfig() {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        public void broadcast(@NotNull BaseComponent component) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        public void broadcast(@NotNull BaseComponent... components) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated(since = "1.21.4", forRemoval = true)
        public void restart() {
            throw new UnsupportedOperationException("Not supported yet.");
        }
    }
}
