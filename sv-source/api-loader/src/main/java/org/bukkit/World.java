package org.bukkit;

import io.papermc.paper.math.Position;
import io.papermc.paper.raytracing.PositionedRayTraceConfigurationBuilder;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.audience.ForwardingAudience;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.boss.DragonBattle;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.SpawnCategory;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.generator.structure.GeneratedStructure;
import org.bukkit.generator.structure.Structure;
import org.bukkit.inventory.ItemStack;
import org.bukkit.material.MaterialData;
import org.bukkit.metadata.Metadatable;
import org.bukkit.persistence.PersistentDataHolder;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.PluginMessageRecipient;
import org.bukkit.util.BiomeSearchResult;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.StructureSearchResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.ApiStatus.Obsolete;

public interface World extends RegionAccessor, WorldInfo, PluginMessageRecipient, Metadatable, PersistentDataHolder, Keyed, ForwardingAudience {
    boolean isVoidDamageEnabled();

    void setVoidDamageEnabled(boolean var1);

    float getVoidDamageAmount();

    void setVoidDamageAmount(float var1);

    double getVoidDamageMinBuildHeightOffset();

    void setVoidDamageMinBuildHeightOffset(double var1);

    int getEntityCount();

    int getTileEntityCount();

    int getTickableTileEntityCount();

    int getChunkCount();

    int getPlayerCount();

    boolean hasStructureAt(@NotNull Position var1, @NotNull Structure var2);

    default boolean isPositionLoaded(@NotNull Position position) {
        return this.isChunkLoaded(position.blockX() >> 4, position.blockZ() >> 4);
    }

    @NotNull
    Block getBlockAt(int var1, int var2, int var3);

    @NotNull
    default Block getBlockAt(@NotNull Location location) {
        return this.getBlockAt(location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    @Deprecated(since = "1.18.1")
    @NotNull
    default Block getBlockAtKey(long key) {
        int x = Block.getBlockKeyX(key);
        int y = Block.getBlockKeyY(key);
        int z = Block.getBlockKeyZ(key);
        return this.getBlockAt(x, y, z);
    }

    @Deprecated(since = "1.18.1")
    @NotNull
    default Location getLocationAtKey(long key) {
        int x = Block.getBlockKeyX(key);
        int y = Block.getBlockKeyY(key);
        int z = Block.getBlockKeyZ(key);
        return new Location(this, x, y, z);
    }

    @NotNull
    default Block getHighestBlockAt(int x, int z) {
        return this.getBlockAt(x, this.getHighestBlockYAt(x, z), z);
    }

    @NotNull
    default Block getHighestBlockAt(@NotNull Location location) {
        return this.getHighestBlockAt(location.getBlockX(), location.getBlockZ());
    }

    @NotNull
    default Block getHighestBlockAt(int x, int z, @NotNull HeightMap heightMap) {
        return this.getBlockAt(x, this.getHighestBlockYAt(x, z, heightMap), z);
    }

    @NotNull
    default Block getHighestBlockAt(@NotNull Location location, @NotNull HeightMap heightMap) {
        return this.getHighestBlockAt(location.getBlockX(), location.getBlockZ(), heightMap);
    }

    @NotNull
    Chunk getChunkAt(int var1, int var2);

    @NotNull
    Chunk getChunkAt(int var1, int var2, boolean var3);

    @NotNull
    default Chunk getChunkAt(@NotNull Location location) {
        return this.getChunkAt(location.getBlockX() >> 4, location.getBlockZ() >> 4);
    }

    @NotNull
    Chunk getChunkAt(@NotNull Block var1);

    @NotNull
    default Chunk getChunkAt(long chunkKey) {
        return this.getChunkAt(chunkKey, true);
    }

    @NotNull
    default Chunk getChunkAt(long chunkKey, boolean generate) {
        return this.getChunkAt((int)chunkKey, (int)(chunkKey >> 32), generate);
    }

    default boolean isChunkGenerated(long chunkKey) {
        return this.isChunkGenerated((int)chunkKey, (int)(chunkKey >> 32));
    }

    boolean isChunkLoaded(@NotNull Chunk var1);

    @NotNull
    Chunk[] getLoadedChunks();

    void loadChunk(@NotNull Chunk var1);

    boolean isChunkLoaded(int var1, int var2);

    boolean isChunkGenerated(int var1, int var2);

    @Deprecated(since = "1.14")
    boolean isChunkInUse(int var1, int var2);

    default void loadChunk(int x, int z) {
        this.loadChunk(x, z, true);
    }

    boolean loadChunk(int var1, int var2, boolean var3);

    default boolean unloadChunk(@NotNull Chunk chunk) {
        return this.unloadChunk(chunk.getX(), chunk.getZ());
    }

    default boolean unloadChunk(int x, int z) {
        return this.unloadChunk(x, z, true);
    }

    boolean unloadChunk(int var1, int var2, boolean var3);

    boolean unloadChunkRequest(int var1, int var2);

    @Deprecated(since = "1.13", forRemoval = true)
    default boolean regenerateChunk(int x, int z) {
        throw new UnsupportedOperationException("Not supported in this Minecraft version! This is not a bug.");
    }

    boolean refreshChunk(int var1, int var2);

    @NotNull
    Collection<Player> getPlayersSeeingChunk(@NotNull Chunk var1);

    @NotNull
    Collection<Player> getPlayersSeeingChunk(int var1, int var2);

    boolean isChunkForceLoaded(int var1, int var2);

    void setChunkForceLoaded(int var1, int var2, boolean var3);

    @NotNull
    Collection<Chunk> getForceLoadedChunks();

    boolean addPluginChunkTicket(int var1, int var2, @NotNull Plugin var3);

    boolean removePluginChunkTicket(int var1, int var2, @NotNull Plugin var3);

    void removePluginChunkTickets(@NotNull Plugin var1);

    @NotNull
    Collection<Plugin> getPluginChunkTickets(int var1, int var2);

    @NotNull
    Map<Plugin, Collection<Chunk>> getPluginChunkTickets();

    @NotNull
    Collection<Chunk> getIntersectingChunks(@NotNull BoundingBox var1);

    @NotNull
    default Item dropItem(@NotNull Location location, @NotNull ItemStack item) {
        return this.dropItem(location, item, null);
    }

    @NotNull
    Item dropItem(@NotNull Location var1, @NotNull ItemStack var2, @Nullable Consumer<? super Item> var3);

    @NotNull
    default Item dropItemNaturally(@NotNull Location location, @NotNull ItemStack item) {
        return this.dropItemNaturally(location, item, null);
    }

    @NotNull
    Item dropItemNaturally(@NotNull Location var1, @NotNull ItemStack var2, @Nullable Consumer<? super Item> var3);

    @NotNull
    default Arrow spawnArrow(@NotNull Location location, @NotNull Vector direction, float speed, float spread) {
        return this.spawnArrow(location, direction, speed, spread, Arrow.class);
    }

    @NotNull
    <T extends AbstractArrow> T spawnArrow(@NotNull Location var1, @NotNull Vector var2, float var3, float var4, @NotNull Class<T> var5);

    @Deprecated(since = "1.21.6")
    boolean generateTree(@NotNull Location var1, @NotNull TreeType var2);

    @Deprecated(since = "1.17.1")
    boolean generateTree(@NotNull Location var1, @NotNull TreeType var2, @NotNull BlockChangeDelegate var3);

    @NotNull
    LightningStrike strikeLightning(@NotNull Location var1);

    @NotNull
    LightningStrike strikeLightningEffect(@NotNull Location var1);

    @Nullable
    Location findLightningRod(@NotNull Location var1);

    @Nullable
    Location findLightningTarget(@NotNull Location var1);

    @NotNull
    @Override
    List<Entity> getEntities();

    @NotNull
    @Override
    List<LivingEntity> getLivingEntities();

    @Deprecated(since = "1.1")
    @NotNull
    <T extends Entity> Collection<T> getEntitiesByClass(@NotNull Class<T>... var1);

    @NotNull
    @Override
    <T extends Entity> Collection<T> getEntitiesByClass(@NotNull Class<T> var1);

    @NotNull
    @Override
    Collection<Entity> getEntitiesByClasses(@NotNull Class<?>... var1);

    @NotNull
    default Collection<LivingEntity> getNearbyLivingEntities(@NotNull Location loc, double radius) {
        return this.getNearbyEntitiesByType(LivingEntity.class, loc, radius, radius, radius);
    }

    @NotNull
    default Collection<LivingEntity> getNearbyLivingEntities(@NotNull Location loc, double xzRadius, double yRadius) {
        return this.getNearbyEntitiesByType(LivingEntity.class, loc, xzRadius, yRadius, xzRadius);
    }

    @NotNull
    default Collection<LivingEntity> getNearbyLivingEntities(@NotNull Location loc, double xRadius, double yRadius, double zRadius) {
        return this.getNearbyEntitiesByType(LivingEntity.class, loc, xRadius, yRadius, zRadius);
    }

    @NotNull
    default Collection<LivingEntity> getNearbyLivingEntities(@NotNull Location loc, double radius, @Nullable Predicate<? super LivingEntity> predicate) {
        return this.getNearbyEntitiesByType(LivingEntity.class, loc, radius, radius, radius, predicate);
    }

    @NotNull
    default Collection<LivingEntity> getNearbyLivingEntities(
        @NotNull Location loc, double xzRadius, double yRadius, @Nullable Predicate<? super LivingEntity> predicate
    ) {
        return this.getNearbyEntitiesByType(LivingEntity.class, loc, xzRadius, yRadius, xzRadius, predicate);
    }

    @NotNull
    default Collection<LivingEntity> getNearbyLivingEntities(
        @NotNull Location loc, double xRadius, double yRadius, double zRadius, @Nullable Predicate<? super LivingEntity> predicate
    ) {
        return this.getNearbyEntitiesByType(LivingEntity.class, loc, xRadius, yRadius, zRadius, predicate);
    }

    @NotNull
    default Collection<Player> getNearbyPlayers(@NotNull Location loc, double radius) {
        return this.getNearbyEntitiesByType(Player.class, loc, radius, radius, radius);
    }

    @NotNull
    default Collection<Player> getNearbyPlayers(@NotNull Location loc, double xzRadius, double yRadius) {
        return this.getNearbyEntitiesByType(Player.class, loc, xzRadius, yRadius, xzRadius);
    }

    @NotNull
    default Collection<Player> getNearbyPlayers(@NotNull Location loc, double xRadius, double yRadius, double zRadius) {
        return this.getNearbyEntitiesByType(Player.class, loc, xRadius, yRadius, zRadius);
    }

    @NotNull
    default Collection<Player> getNearbyPlayers(@NotNull Location loc, double radius, @Nullable Predicate<? super Player> predicate) {
        return this.getNearbyEntitiesByType(Player.class, loc, radius, radius, radius, predicate);
    }

    @NotNull
    default Collection<Player> getNearbyPlayers(@NotNull Location loc, double xzRadius, double yRadius, @Nullable Predicate<? super Player> predicate) {
        return this.getNearbyEntitiesByType(Player.class, loc, xzRadius, yRadius, xzRadius, predicate);
    }

    @NotNull
    default Collection<Player> getNearbyPlayers(
        @NotNull Location loc, double xRadius, double yRadius, double zRadius, @Nullable Predicate<? super Player> predicate
    ) {
        return this.getNearbyEntitiesByType(Player.class, loc, xRadius, yRadius, zRadius, predicate);
    }

    @NotNull
    default <T extends Entity> Collection<T> getNearbyEntitiesByType(@Nullable Class<? extends T> clazz, @NotNull Location loc, double radius) {
        return this.getNearbyEntitiesByType(clazz, loc, radius, radius, radius, null);
    }

    @NotNull
    default <T extends Entity> Collection<T> getNearbyEntitiesByType(@Nullable Class<? extends T> clazz, @NotNull Location loc, double xzRadius, double yRadius) {
        return this.getNearbyEntitiesByType(clazz, loc, xzRadius, yRadius, xzRadius, null);
    }

    @NotNull
    default <T extends Entity> Collection<T> getNearbyEntitiesByType(
        @Nullable Class<? extends T> clazz, @NotNull Location loc, double xRadius, double yRadius, double zRadius
    ) {
        return this.getNearbyEntitiesByType(clazz, loc, xRadius, yRadius, zRadius, null);
    }

    @NotNull
    default <T extends Entity> Collection<T> getNearbyEntitiesByType(
        @Nullable Class<? extends T> clazz, @NotNull Location loc, double radius, @Nullable Predicate<? super T> predicate
    ) {
        return this.getNearbyEntitiesByType(clazz, loc, radius, radius, radius, predicate);
    }

    @NotNull
    default <T extends Entity> Collection<T> getNearbyEntitiesByType(
        @Nullable Class<? extends T> clazz, @NotNull Location loc, double xzRadius, double yRadius, @Nullable Predicate<? super T> predicate
    ) {
        return this.getNearbyEntitiesByType(clazz, loc, xzRadius, yRadius, xzRadius, predicate);
    }

    @NotNull
    default <T extends Entity> Collection<T> getNearbyEntitiesByType(
        @Nullable Class<? extends T> clazz, @NotNull Location loc, double xRadius, double yRadius, double zRadius, @Nullable Predicate<? super T> predicate
    ) {
        List<T> nearby = new ArrayList<>();

        for (Entity entity : this.getNearbyEntities(loc, xRadius, yRadius, zRadius)) {
            if ((clazz == null || clazz.isInstance(entity)) && (predicate == null || predicate.test((T)entity))) {
                nearby.add((T)entity);
            }
        }

        return nearby;
    }

    @Deprecated(since = "1.13.1")
    default void getChunkAtAsync(int x, int z, @NotNull World.ChunkLoadCallback cb) {
        this.getChunkAtAsync(x, z, (Consumer<? super Chunk>)cb);
    }

    @Deprecated(since = "1.13.1")
    default void getChunkAtAsync(@NotNull Location loc, @NotNull World.ChunkLoadCallback cb) {
        this.getChunkAtAsync(loc.getBlockX() >> 4, loc.getBlockZ() >> 4, cb);
    }

    @Deprecated(since = "1.13.1")
    default void getChunkAtAsync(@NotNull Block block, @NotNull World.ChunkLoadCallback cb) {
        this.getChunkAtAsync(block.getX() >> 4, block.getZ() >> 4, cb);
    }

    default void getChunkAtAsync(int x, int z, @NotNull Consumer<? super Chunk> cb) {
        this.getChunkAtAsync(x, z, true, cb);
    }

    default void getChunkAtAsync(int x, int z, boolean gen, @NotNull Consumer<? super Chunk> cb) {
        this.getChunkAtAsync(x, z, gen, false, cb);
    }

    void getChunkAtAsync(int var1, int var2, boolean var3, boolean var4, @NotNull Consumer<? super Chunk> var5);

    void getChunksAtAsync(int var1, int var2, int var3, int var4, boolean var5, @NotNull Runnable var6);

    default void getChunkAtAsync(@NotNull Location loc, @NotNull Consumer<? super Chunk> cb) {
        this.getChunkAtAsync((int)Math.floor(loc.getX()) >> 4, (int)Math.floor(loc.getZ()) >> 4, true, cb);
    }

    default void getChunkAtAsync(@NotNull Location loc, boolean gen, @NotNull Consumer<? super Chunk> cb) {
        this.getChunkAtAsync((int)Math.floor(loc.getX()) >> 4, (int)Math.floor(loc.getZ()) >> 4, gen, cb);
    }

    default void getChunkAtAsync(@NotNull Block block, @NotNull Consumer<? super Chunk> cb) {
        this.getChunkAtAsync(block.getX() >> 4, block.getZ() >> 4, true, cb);
    }

    default void getChunkAtAsync(@NotNull Block block, boolean gen, @NotNull Consumer<? super Chunk> cb) {
        this.getChunkAtAsync(block.getX() >> 4, block.getZ() >> 4, gen, cb);
    }

    @NotNull
    default CompletableFuture<Chunk> getChunkAtAsync(@NotNull Location loc) {
        return this.getChunkAtAsync((int)Math.floor(loc.getX()) >> 4, (int)Math.floor(loc.getZ()) >> 4, true);
    }

    @NotNull
    default CompletableFuture<Chunk> getChunkAtAsync(@NotNull Location loc, boolean gen) {
        return this.getChunkAtAsync((int)Math.floor(loc.getX()) >> 4, (int)Math.floor(loc.getZ()) >> 4, gen);
    }

    @NotNull
    default CompletableFuture<Chunk> getChunkAtAsync(@NotNull Block block) {
        return this.getChunkAtAsync(block.getX() >> 4, block.getZ() >> 4, true);
    }

    @NotNull
    default CompletableFuture<Chunk> getChunkAtAsync(@NotNull Block block, boolean gen) {
        return this.getChunkAtAsync(block.getX() >> 4, block.getZ() >> 4, gen);
    }

    @NotNull
    default CompletableFuture<Chunk> getChunkAtAsync(int x, int z) {
        return this.getChunkAtAsync(x, z, true);
    }

    @NotNull
    default CompletableFuture<Chunk> getChunkAtAsync(int x, int z, boolean gen) {
        return this.getChunkAtAsync(x, z, gen, false);
    }

    @NotNull
    default CompletableFuture<Chunk> getChunkAtAsyncUrgently(@NotNull Location loc) {
        return this.getChunkAtAsync((int)Math.floor(loc.getX()) >> 4, (int)Math.floor(loc.getZ()) >> 4, true, true);
    }

    @NotNull
    default CompletableFuture<Chunk> getChunkAtAsyncUrgently(@NotNull Location loc, boolean gen) {
        return this.getChunkAtAsync((int)Math.floor(loc.getX()) >> 4, (int)Math.floor(loc.getZ()) >> 4, gen, true);
    }

    @NotNull
    default CompletableFuture<Chunk> getChunkAtAsyncUrgently(@NotNull Block block) {
        return this.getChunkAtAsync(block.getX() >> 4, block.getZ() >> 4, true, true);
    }

    @NotNull
    default CompletableFuture<Chunk> getChunkAtAsyncUrgently(@NotNull Block block, boolean gen) {
        return this.getChunkAtAsync(block.getX() >> 4, block.getZ() >> 4, gen, true);
    }

    @NotNull
    default CompletableFuture<Chunk> getChunkAtAsyncUrgently(int x, int z) {
        return this.getChunkAtAsync(x, z, true, true);
    }

    @NotNull
    default CompletableFuture<Chunk> getChunkAtAsync(int x, int z, boolean gen, boolean urgent) {
        CompletableFuture<Chunk> ret = new CompletableFuture<>();
        this.getChunkAtAsync(x, z, gen, urgent, ret::complete);
        return ret;
    }

    @NotNull
    List<Player> getPlayers();

    @NotNull
    default Iterable<? extends Audience> audiences() {
        return this.getPlayers();
    }

    @NotNull
    default Collection<Entity> getNearbyEntities(@NotNull Location location, double x, double y, double z) {
        return this.getNearbyEntities(location, x, y, z, null);
    }

    @Nullable
    Entity getEntity(@NotNull UUID var1);

    @NotNull
    Collection<Entity> getNearbyEntities(@NotNull Location var1, double var2, double var4, double var6, @Nullable Predicate<? super Entity> var8);

    @NotNull
    default Collection<Entity> getNearbyEntities(@NotNull BoundingBox boundingBox) {
        return this.getNearbyEntities(boundingBox, null);
    }

    @NotNull
    Collection<Entity> getNearbyEntities(@NotNull BoundingBox var1, @Nullable Predicate<? super Entity> var2);

    @Nullable
    default RayTraceResult rayTraceEntities(@NotNull Location start, @NotNull Vector direction, double maxDistance) {
        return this.rayTraceEntities(start, direction, maxDistance, null);
    }

    @Nullable
    default RayTraceResult rayTraceEntities(@NotNull Location start, @NotNull Vector direction, double maxDistance, double raySize) {
        return this.rayTraceEntities(start, direction, maxDistance, raySize, null);
    }

    @Nullable
    default RayTraceResult rayTraceEntities(@NotNull Location start, @NotNull Vector direction, double maxDistance, @Nullable Predicate<? super Entity> filter) {
        return this.rayTraceEntities(start, direction, maxDistance, 0.0, filter);
    }

    @Nullable
    default RayTraceResult rayTraceEntities(
        @NotNull Location start, @NotNull Vector direction, double maxDistance, double raySize, @Nullable Predicate<? super Entity> filter
    ) {
        return this.rayTraceEntities((Position)start, direction, maxDistance, raySize, filter);
    }

    @Nullable
    RayTraceResult rayTraceEntities(@NotNull Position var1, @NotNull Vector var2, double var3, double var5, @Nullable Predicate<? super Entity> var7);

    @Nullable
    default RayTraceResult rayTraceBlocks(@NotNull Location start, @NotNull Vector direction, double maxDistance) {
        return this.rayTraceBlocks(start, direction, maxDistance, FluidCollisionMode.NEVER);
    }

    @Nullable
    default RayTraceResult rayTraceBlocks(
        @NotNull Location start, @NotNull Vector direction, double maxDistance, @NotNull FluidCollisionMode fluidCollisionMode
    ) {
        return this.rayTraceBlocks(start, direction, maxDistance, fluidCollisionMode, false);
    }

    @Nullable
    default RayTraceResult rayTraceBlocks(
        @NotNull Location start, @NotNull Vector direction, double maxDistance, @NotNull FluidCollisionMode fluidCollisionMode, boolean ignorePassableBlocks
    ) {
        return this.rayTraceBlocks(start, direction, maxDistance, fluidCollisionMode, ignorePassableBlocks, null);
    }

    @Nullable
    RayTraceResult rayTraceBlocks(
        @NotNull Position var1, @NotNull Vector var2, double var3, @NotNull FluidCollisionMode var5, boolean var6, @Nullable Predicate<? super Block> var7
    );

    @Nullable
    default RayTraceResult rayTrace(
        @NotNull Location start,
        @NotNull Vector direction,
        double maxDistance,
        @NotNull FluidCollisionMode fluidCollisionMode,
        boolean ignorePassableBlocks,
        double raySize,
        @Nullable Predicate<? super Entity> filter
    ) {
        return this.rayTrace(start, direction, maxDistance, fluidCollisionMode, ignorePassableBlocks, raySize, filter, null);
    }

    @Nullable
    RayTraceResult rayTrace(
        @NotNull Position var1,
        @NotNull Vector var2,
        double var3,
        @NotNull FluidCollisionMode var5,
        boolean var6,
        double var7,
        @Nullable Predicate<? super Entity> var9,
        @Nullable Predicate<? super Block> var10
    );

    @Nullable
    RayTraceResult rayTrace(@NotNull Consumer<PositionedRayTraceConfigurationBuilder> var1);

    @NotNull
    Location getSpawnLocation();

    boolean setSpawnLocation(@NotNull Location var1);

    boolean setSpawnLocation(int var1, int var2, int var3, float var4);

    default boolean setSpawnLocation(int x, int y, int z) {
        return this.setSpawnLocation(x, y, z, 0.0F);
    }

    long getTime();

    void setTime(long var1);

    long getFullTime();

    void setFullTime(long var1);

    boolean isDayTime();

    long getGameTime();

    boolean hasStorm();

    void setStorm(boolean var1);

    int getWeatherDuration();

    void setWeatherDuration(int var1);

    boolean isThundering();

    void setThundering(boolean var1);

    int getThunderDuration();

    void setThunderDuration(int var1);

    boolean isClearWeather();

    void setClearWeatherDuration(int var1);

    int getClearWeatherDuration();

    default boolean createExplosion(double x, double y, double z, float power) {
        return this.createExplosion(x, y, z, power, false, true);
    }

    default boolean createExplosion(double x, double y, double z, float power, boolean setFire) {
        return this.createExplosion(x, y, z, power, setFire, true);
    }

    default boolean createExplosion(double x, double y, double z, float power, boolean setFire, boolean breakBlocks) {
        return this.createExplosion(x, y, z, power, setFire, breakBlocks, null);
    }

    boolean createExplosion(double var1, double var3, double var5, float var7, boolean var8, boolean var9, @Nullable Entity var10);

    default boolean createExplosion(@NotNull Location loc, float power) {
        return this.createExplosion(loc, power, false);
    }

    default boolean createExplosion(@NotNull Location loc, float power, boolean setFire) {
        return this.createExplosion(loc, power, setFire, true);
    }

    boolean createExplosion(@Nullable Entity var1, @NotNull Location var2, float var3, boolean var4, boolean var5, boolean var6);

    default boolean createExplosion(@Nullable Entity source, @NotNull Location loc, float power, boolean setFire, boolean breakBlocks) {
        return this.createExplosion(source, loc, power, setFire, breakBlocks, true);
    }

    default boolean createExplosion(@Nullable Entity source, @NotNull Location loc, float power, boolean setFire) {
        return this.createExplosion(source, loc, power, setFire, true);
    }

    default boolean createExplosion(@Nullable Entity source, @NotNull Location loc, float power) {
        return this.createExplosion(source, loc, power, true, true);
    }

    default boolean createExplosion(@NotNull Entity source, float power, boolean setFire, boolean breakBlocks) {
        return this.createExplosion(source, source.getLocation(), power, setFire, breakBlocks);
    }

    default boolean createExplosion(@NotNull Entity source, float power, boolean setFire) {
        return this.createExplosion(source, source.getLocation(), power, setFire, true);
    }

    default boolean createExplosion(@NotNull Entity source, float power) {
        return this.createExplosion(source, source.getLocation(), power, true, true);
    }

    default boolean createExplosion(@NotNull Location loc, float power, boolean setFire, boolean breakBlocks) {
        return this.createExplosion(loc, power, setFire, breakBlocks, null);
    }

    boolean createExplosion(@NotNull Location var1, float var2, boolean var3, boolean var4, @Nullable Entity var5);

    @Deprecated(since = "1.21.9")
    boolean getPVP();

    @Deprecated(since = "1.21.9")
    void setPVP(boolean var1);

    @Nullable
    ChunkGenerator getGenerator();

    @Nullable
    BiomeProvider getBiomeProvider();

    default void save() {
        this.save(false);
    }

    void save(boolean var1);

    @NotNull
    List<BlockPopulator> getPopulators();

    @NotNull
    <T extends LivingEntity> T spawn(
        @NotNull Location var1, @NotNull Class<T> var2, @NotNull CreatureSpawnEvent.SpawnReason var3, boolean var4, @Nullable Consumer<? super T> var5
    ) throws IllegalArgumentException;

    @Deprecated(since = "1.20.2", forRemoval = true)
    @NotNull
    FallingBlock spawnFallingBlock(@NotNull Location var1, @NotNull MaterialData var2) throws IllegalArgumentException;

    /** @deprecated */
    @NotNull
    @Obsolete(since = "1.20.2")
    FallingBlock spawnFallingBlock(@NotNull Location var1, @NotNull BlockData var2) throws IllegalArgumentException;

    @Deprecated(since = "1.7.5", forRemoval = true)
    @NotNull
    FallingBlock spawnFallingBlock(@NotNull Location var1, @NotNull Material var2, byte var3) throws IllegalArgumentException;

    default void playEffect(@NotNull Location location, @NotNull Effect effect, int data) {
        this.playEffect(location, effect, data, 64);
    }

    void playEffect(@NotNull Location var1, @NotNull Effect var2, int var3, int var4);

    default <T> void playEffect(@NotNull Location location, @NotNull Effect effect, @Nullable T data) {
        this.playEffect(location, effect, data, 64);
    }

    <T> void playEffect(@NotNull Location var1, @NotNull Effect var2, @Nullable T var3, int var4);

    @NotNull
    ChunkSnapshot getEmptyChunkSnapshot(int var1, int var2, boolean var3, boolean var4);

    void setSpawnFlags(boolean var1, boolean var2);

    boolean getAllowAnimals();

    boolean getAllowMonsters();

    @Deprecated(since = "1.15")
    @NotNull
    default Biome getBiome(int x, int z) {
        return this.getBiome(x, 0, z);
    }

    @Deprecated(since = "1.15")
    void setBiome(int var1, int var2, @NotNull Biome var3);

    @Deprecated(since = "1.15")
    default double getTemperature(int x, int z) {
        return this.getTemperature(x, 0, z);
    }

    double getTemperature(int var1, int var2, int var3);

    @Deprecated(since = "1.15")
    default double getHumidity(int x, int z) {
        return this.getHumidity(x, 0, z);
    }

    double getHumidity(int var1, int var2, int var3);

    int getLogicalHeight();

    @Deprecated(since = "1.21.11")
    boolean isNatural();

    /** @deprecated */
    @Obsolete(since = "1.21.11")
    boolean isBedWorks();

    boolean hasSkyLight();

    boolean hasCeiling();

    boolean isPiglinSafe();

    boolean isRespawnAnchorWorks();

    boolean hasRaids();

    @Deprecated(since = "1.21.11")
    boolean isUltraWarm();

    int getSeaLevel();

    @Deprecated(since = "1.20.5", forRemoval = true)
    default boolean getKeepSpawnInMemory() {
        return false;
    }

    @Deprecated(since = "1.20.5", forRemoval = true)
    default void setKeepSpawnInMemory(boolean keepLoaded) {
    }

    boolean isAutoSave();

    void setAutoSave(boolean var1);

    void setDifficulty(@NotNull Difficulty var1);

    @NotNull
    Difficulty getDifficulty();

    int getViewDistance();

    int getSimulationDistance();

    @NotNull
    default File getWorldFolder() {
        return this.getWorldPath().toFile();
    }

    @NotNull
    Path getWorldPath();

    @Deprecated(since = "1.16.1")
    @Nullable
    WorldType getWorldType();

    boolean canGenerateStructures();

    boolean hasBonusChest();

    boolean isHardcore();

    void setHardcore(boolean var1);

    @Deprecated(since = "1.18.1")
    default long getTicksPerAnimalSpawns() {
        return this.getTicksPerSpawns(SpawnCategory.ANIMAL);
    }

    @Deprecated(since = "1.18.1")
    default void setTicksPerAnimalSpawns(int ticksPerAnimalSpawns) {
        this.setTicksPerSpawns(SpawnCategory.ANIMAL, ticksPerAnimalSpawns);
    }

    @Deprecated(since = "1.18.1")
    default long getTicksPerMonsterSpawns() {
        return this.getTicksPerSpawns(SpawnCategory.MONSTER);
    }

    @Deprecated(since = "1.18.1")
    default void setTicksPerMonsterSpawns(int ticksPerMonsterSpawns) {
        this.setTicksPerSpawns(SpawnCategory.MONSTER, ticksPerMonsterSpawns);
    }

    @Deprecated(since = "1.18.1")
    default long getTicksPerWaterSpawns() {
        return this.getTicksPerSpawns(SpawnCategory.WATER_ANIMAL);
    }

    @Deprecated(since = "1.18.1")
    default void setTicksPerWaterSpawns(int ticksPerWaterSpawns) {
        this.setTicksPerSpawns(SpawnCategory.WATER_ANIMAL, ticksPerWaterSpawns);
    }

    @Deprecated(since = "1.18.1")
    default long getTicksPerWaterAmbientSpawns() {
        return this.getTicksPerSpawns(SpawnCategory.WATER_AMBIENT);
    }

    @Deprecated(since = "1.18.1")
    default void setTicksPerWaterAmbientSpawns(int ticksPerWaterAmbientSpawns) {
        this.setTicksPerSpawns(SpawnCategory.WATER_AMBIENT, ticksPerWaterAmbientSpawns);
    }

    @Deprecated(since = "1.18.1")
    default long getTicksPerWaterUndergroundCreatureSpawns() {
        return this.getTicksPerSpawns(SpawnCategory.WATER_UNDERGROUND_CREATURE);
    }

    @Deprecated(since = "1.18.1")
    default void setTicksPerWaterUndergroundCreatureSpawns(int ticksPerWaterUndergroundCreatureSpawns) {
        this.setTicksPerSpawns(SpawnCategory.WATER_UNDERGROUND_CREATURE, ticksPerWaterUndergroundCreatureSpawns);
    }

    @Deprecated(since = "1.18.1")
    default long getTicksPerAmbientSpawns() {
        return this.getTicksPerSpawns(SpawnCategory.AMBIENT);
    }

    @Deprecated(since = "1.18.1")
    default void setTicksPerAmbientSpawns(int ticksPerAmbientSpawns) {
        this.setTicksPerSpawns(SpawnCategory.AMBIENT, ticksPerAmbientSpawns);
    }

    long getTicksPerSpawns(@NotNull SpawnCategory var1);

    void setTicksPerSpawns(@NotNull SpawnCategory var1, int var2);

    @Deprecated(since = "1.18.1")
    default int getMonsterSpawnLimit() {
        return this.getSpawnLimit(SpawnCategory.MONSTER);
    }

    @Deprecated(since = "1.18.1")
    default void setMonsterSpawnLimit(int limit) {
        this.setSpawnLimit(SpawnCategory.MONSTER, limit);
    }

    @Deprecated(since = "1.18.1")
    default int getAnimalSpawnLimit() {
        return this.getSpawnLimit(SpawnCategory.ANIMAL);
    }

    @Deprecated(since = "1.18.1")
    default void setAnimalSpawnLimit(int limit) {
        this.setSpawnLimit(SpawnCategory.ANIMAL, limit);
    }

    @Deprecated(since = "1.18.1")
    default int getWaterAnimalSpawnLimit() {
        return this.getSpawnLimit(SpawnCategory.WATER_ANIMAL);
    }

    @Deprecated(since = "1.18.1")
    default void setWaterAnimalSpawnLimit(int limit) {
        this.setSpawnLimit(SpawnCategory.WATER_ANIMAL, limit);
    }

    @Deprecated(since = "1.18.1")
    default int getWaterUndergroundCreatureSpawnLimit() {
        return this.getSpawnLimit(SpawnCategory.WATER_UNDERGROUND_CREATURE);
    }

    @Deprecated(since = "1.18.1")
    default void setWaterUndergroundCreatureSpawnLimit(int limit) {
        this.setSpawnLimit(SpawnCategory.WATER_UNDERGROUND_CREATURE, limit);
    }

    @Deprecated(since = "1.18.1")
    default int getWaterAmbientSpawnLimit() {
        return this.getSpawnLimit(SpawnCategory.WATER_AMBIENT);
    }

    @Deprecated(since = "1.18.1")
    default void setWaterAmbientSpawnLimit(int limit) {
        this.setSpawnLimit(SpawnCategory.WATER_AMBIENT, limit);
    }

    @Deprecated(since = "1.18.1")
    default int getAmbientSpawnLimit() {
        return this.getSpawnLimit(SpawnCategory.AMBIENT);
    }

    @Deprecated(since = "1.18.1")
    default void setAmbientSpawnLimit(int limit) {
        this.setSpawnLimit(SpawnCategory.AMBIENT, limit);
    }

    int getSpawnLimit(@NotNull SpawnCategory var1);

    void setSpawnLimit(@NotNull SpawnCategory var1, int var2);

    default void playNote(@NotNull Location loc, @NotNull Instrument instrument, @NotNull Note note) {
        this.playSound(loc, instrument.getSound(), SoundCategory.RECORDS, 3.0F, note.getPitch());
    }

    default void playSound(@NotNull Location location, @NotNull Sound sound, float volume, float pitch) {
        this.playSound(location, sound, SoundCategory.MASTER, volume, pitch);
    }

    default void playSound(@NotNull Location location, @NotNull String sound, float volume, float pitch) {
        this.playSound(location, sound, SoundCategory.MASTER, volume, pitch);
    }

    void playSound(@NotNull Location var1, @NotNull Sound var2, @NotNull SoundCategory var3, float var4, float var5);

    void playSound(@NotNull Location var1, @NotNull String var2, @NotNull SoundCategory var3, float var4, float var5);

    void playSound(@NotNull Location var1, @NotNull Sound var2, @NotNull SoundCategory var3, float var4, float var5, long var6);

    void playSound(@NotNull Location var1, @NotNull String var2, @NotNull SoundCategory var3, float var4, float var5, long var6);

    default void playSound(@NotNull Entity entity, @NotNull Sound sound, float volume, float pitch) {
        this.playSound(entity, sound, SoundCategory.MASTER, volume, pitch);
    }

    default void playSound(@NotNull Entity entity, @NotNull String sound, float volume, float pitch) {
        this.playSound(entity, sound, SoundCategory.MASTER, volume, pitch);
    }

    void playSound(@NotNull Entity var1, @NotNull Sound var2, @NotNull SoundCategory var3, float var4, float var5);

    void playSound(@NotNull Entity var1, @NotNull String var2, @NotNull SoundCategory var3, float var4, float var5);

    void playSound(@NotNull Entity var1, @NotNull Sound var2, @NotNull SoundCategory var3, float var4, float var5, long var6);

    void playSound(@NotNull Entity var1, @NotNull String var2, @NotNull SoundCategory var3, float var4, float var5, long var6);

    @NotNull
    String[] getGameRules();

    @Deprecated(since = "1.21.11", forRemoval = true)
    @Contract("null -> null; !null -> !null")
    @Nullable
    String getGameRuleValue(@Nullable String var1);

    @Deprecated(since = "1.13", forRemoval = true)
    boolean setGameRuleValue(@NotNull String var1, @NotNull String var2);

    boolean isGameRule(@NotNull String var1);

    @Nullable
    <T> T getGameRuleValue(@NotNull GameRule<T> var1);

    @Nullable
    <T> T getGameRuleDefault(@NotNull GameRule<T> var1);

    <T> boolean setGameRule(@NotNull GameRule<T> var1, @NotNull T var2);

    @NotNull
    WorldBorder getWorldBorder();

    default void spawnParticle(@NotNull Particle particle, @NotNull Location location, int count) {
        this.spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count);
    }

    default void spawnParticle(@NotNull Particle particle, double x, double y, double z, int count) {
        this.spawnParticle(particle, x, y, z, count, null);
    }

    default <T> void spawnParticle(@NotNull Particle particle, @NotNull Location location, int count, @Nullable T data) {
        this.spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, data);
    }

    default <T> void spawnParticle(@NotNull Particle particle, double x, double y, double z, int count, @Nullable T data) {
        this.spawnParticle(particle, x, y, z, count, 0.0, 0.0, 0.0, data);
    }

    default void spawnParticle(@NotNull Particle particle, @NotNull Location location, int count, double offsetX, double offsetY, double offsetZ) {
        this.spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ);
    }

    default void spawnParticle(@NotNull Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ) {
        this.spawnParticle(particle, x, y, z, count, offsetX, offsetY, offsetZ, null);
    }

    default <T> void spawnParticle(
        @NotNull Particle particle, @NotNull Location location, int count, double offsetX, double offsetY, double offsetZ, @Nullable T data
    ) {
        this.spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, data);
    }

    default <T> void spawnParticle(
        @NotNull Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, @Nullable T data
    ) {
        this.spawnParticle(particle, x, y, z, count, offsetX, offsetY, offsetZ, 1.0, data);
    }

    default void spawnParticle(@NotNull Particle particle, @NotNull Location location, int count, double offsetX, double offsetY, double offsetZ, double extra) {
        this.spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, extra);
    }

    default void spawnParticle(
        @NotNull Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, double extra
    ) {
        this.spawnParticle(particle, x, y, z, count, offsetX, offsetY, offsetZ, extra, null);
    }

    default <T> void spawnParticle(
        @NotNull Particle particle, @NotNull Location location, int count, double offsetX, double offsetY, double offsetZ, double extra, @Nullable T data
    ) {
        this.spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, extra, data);
    }

    default <T> void spawnParticle(
        @NotNull Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, double extra, @Nullable T data
    ) {
        this.spawnParticle(particle, null, null, x, y, z, count, offsetX, offsetY, offsetZ, extra, data, true);
    }

    default <T> void spawnParticle(
        @NotNull Particle particle,
        @Nullable List<Player> receivers,
        @NotNull Player source,
        double x,
        double y,
        double z,
        int count,
        double offsetX,
        double offsetY,
        double offsetZ,
        double extra,
        @Nullable T data
    ) {
        this.spawnParticle(particle, receivers, source, x, y, z, count, offsetX, offsetY, offsetZ, extra, data, true);
    }

    <T> void spawnParticle(
        @NotNull Particle var1,
        @Nullable List<Player> var2,
        @Nullable Player var3,
        double var4,
        double var6,
        double var8,
        int var10,
        double var11,
        double var13,
        double var15,
        double var17,
        @Nullable T var19,
        boolean var20
    );

    default <T> void spawnParticle(
        @NotNull Particle particle,
        @NotNull Location location,
        int count,
        double offsetX,
        double offsetY,
        double offsetZ,
        double extra,
        @Nullable T data,
        boolean force
    ) {
        this.spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, extra, data, force);
    }

    default <T> void spawnParticle(
        @NotNull Particle particle,
        double x,
        double y,
        double z,
        int count,
        double offsetX,
        double offsetY,
        double offsetZ,
        double extra,
        @Nullable T data,
        boolean force
    ) {
        this.spawnParticle(particle, null, null, x, y, z, count, offsetX, offsetY, offsetZ, extra, data, force);
    }

    @Deprecated(since = "1.19")
    @Nullable
    Location locateNearestStructure(@NotNull Location var1, @NotNull StructureType var2, int var3, boolean var4);

    @Nullable
    StructureSearchResult locateNearestStructure(@NotNull Location var1, @NotNull StructureType var2, int var3, boolean var4);

    @Nullable
    StructureSearchResult locateNearestStructure(@NotNull Location var1, @NotNull Structure var2, int var3, boolean var4);

    @Deprecated
    @Nullable
    default Location locateNearestBiome(@NotNull Location origin, @NotNull Biome biome, int radius) {
        return Optional.ofNullable(this.locateNearestBiome(origin, radius, 8, 8, biome)).map(BiomeSearchResult::getLocation).orElse(null);
    }

    @Deprecated
    @Nullable
    default Location locateNearestBiome(@NotNull Location origin, @NotNull Biome biome, int radius, int step) {
        return Optional.ofNullable(this.locateNearestBiome(origin, radius, step, step, biome)).map(BiomeSearchResult::getLocation).orElse(null);
    }

    double getCoordinateScale();

    boolean isFixedTime();

    @NotNull
    Collection<Material> getInfiniburn();

    void sendGameEvent(@Nullable Entity var1, @NotNull GameEvent var2, @NotNull Vector var3);

    @Deprecated
    @NotNull
    World.Spigot spigot();

    @Nullable
    default BiomeSearchResult locateNearestBiome(@NotNull Location origin, int radius, @NotNull Biome... biomes) {
        return this.locateNearestBiome(origin, radius, 32, 64, biomes);
    }

    @Nullable
    BiomeSearchResult locateNearestBiome(@NotNull Location var1, int var2, int var3, int var4, @NotNull Biome... var5);

    @Nullable
    Raid locateNearestRaid(@NotNull Location var1, int var2);

    @Nullable
    Raid getRaid(int var1);

    @NotNull
    List<Raid> getRaids();

    @Nullable
    DragonBattle getEnderDragonBattle();

    @NotNull
    @Override
    Set<FeatureFlag> getFeatureFlags();

    void setViewDistance(int var1);

    void setSimulationDistance(int var1);

    @Deprecated
    default int getNoTickViewDistance() {
        return this.getViewDistance();
    }

    @Deprecated
    default void setNoTickViewDistance(int viewDistance) {
        this.setViewDistance(viewDistance);
    }

    int getSendViewDistance();

    void setSendViewDistance(int var1);

    @NotNull
    Collection<GeneratedStructure> getStructures(int var1, int var2);

    @NotNull
    Collection<GeneratedStructure> getStructures(int var1, int var2, @NotNull Structure var3);

    @Deprecated(since = "1.13.1")
    public interface ChunkLoadCallback extends Consumer<Chunk> {
        void onLoad(@NotNull Chunk var1);

        default void accept(@NotNull Chunk chunk) {
            this.onLoad(chunk);
        }
    }

    public static enum Environment {
        NORMAL(0),
        NETHER(-1),
        THE_END(1),
        CUSTOM(-999);

        private final int id;
        private static final Map<Integer, World.Environment> lookup = new HashMap<>();

        private Environment(int id) {
            this.id = id;
        }

        @Internal
        public int getId() {
            return this.id;
        }

        @Internal
        @Nullable
        public static World.Environment getEnvironment(int id) {
            return lookup.get(id);
        }

        static {
            for (World.Environment env : values()) {
                lookup.put(env.getId(), env);
            }
        }
    }

    @Deprecated(forRemoval = true)
    public static class Spigot {
        @Deprecated(since = "1.20.4")
        @NotNull
        public LightningStrike strikeLightning(@NotNull Location loc, boolean isSilent) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated(since = "1.20.4")
        @NotNull
        public LightningStrike strikeLightningEffect(@NotNull Location loc, boolean isSilent) {
            throw new UnsupportedOperationException("Not supported yet.");
        }
    }
}
