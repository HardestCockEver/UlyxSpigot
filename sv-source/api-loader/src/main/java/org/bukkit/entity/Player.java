package org.bukkit.entity;

import com.destroystokyo.paper.ClientOption;
import com.destroystokyo.paper.Title;
import com.destroystokyo.paper.network.NetworkClient;
import com.destroystokyo.paper.profile.PlayerProfile;
import com.google.common.base.Preconditions;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.entity.LookAnchor;
import io.papermc.paper.entity.PlayerGiveResult;
import io.papermc.paper.math.Position;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.UnaryOperator;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBarViewer;
import net.kyori.adventure.identity.Identified;
import net.kyori.adventure.identity.Identity;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackInfoLike;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.event.HoverEvent.ShowEntity;
import net.kyori.adventure.text.object.PlayerHeadObjectContents.Builder;
import net.kyori.adventure.util.TriState;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.BaseComponent;
import org.bukkit.BanEntry;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.DyeColor;
import org.bukkit.Effect;
import org.bukkit.EntityEffect;
import org.bukkit.GameMode;
import org.bukkit.Input;
import org.bukkit.Instrument;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Note;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.ServerLinks;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.WeatherType;
import org.bukkit.WorldBorder;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Sign;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.sign.Side;
import org.bukkit.conversations.Conversable;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.map.MapView;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.PluginMessageRecipient;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Scoreboard;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.UnmodifiableView;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface Player extends HumanEntity, Conversable, OfflinePlayer, PluginMessageRecipient, Identified, BossBarViewer, NetworkClient {
    default Identity identity() {
        return Identity.identity(this.getUniqueId());
    }

    @UnmodifiableView Iterable<? extends BossBar> activeBossBars();

    Component displayName();

    void displayName(@Nullable Component var1);

    @Override
    String getName();

    @Deprecated
    String getDisplayName();

    @Deprecated
    void setDisplayName(@Nullable String var1);

    void playerListName(@Nullable Component var1);

    Component playerListName();

    @Nullable Component playerListHeader();

    @Nullable Component playerListFooter();

    @Deprecated
    String getPlayerListName();

    @Deprecated
    void setPlayerListName(@Nullable String var1);

    int getPlayerListOrder();

    void setPlayerListOrder(int var1);

    @Deprecated
    @Nullable String getPlayerListHeader();

    @Deprecated
    @Nullable String getPlayerListFooter();

    @Deprecated
    void setPlayerListHeader(@Nullable String var1);

    @Deprecated
    void setPlayerListFooter(@Nullable String var1);

    @Deprecated
    void setPlayerListHeaderFooter(@Nullable String var1, @Nullable String var2);

    void setCompassTarget(Location var1);

    Location getCompassTarget();

    @Override
    @Nullable InetSocketAddress getAddress();

    @Nullable InetSocketAddress getHAProxyAddress();

    boolean isTransferred();

    CompletableFuture<byte @Nullable []> retrieveCookie(NamespacedKey var1);

    void storeCookie(NamespacedKey var1, byte[] var2);

    void transfer(String var1, int var2);

    @Override
    void sendRawMessage(String var1);

    @Deprecated
    void kickPlayer(@Nullable String var1);

    default void kick() {
        class Holder {
            public static final Component DEFAULT_KICK_MESSAGE = Component.translatable("multiplayer.disconnect.kicked");
        }

        this.kick(Holder.DEFAULT_KICK_MESSAGE);
    }

    default void kick(@Nullable Component message) {
        this.kick(message, PlayerKickEvent.Cause.PLUGIN);
    }

    void kick(@Nullable Component var1, PlayerKickEvent.Cause var2);

    <E extends BanEntry<? super PlayerProfile>> @Nullable E ban(@Nullable String var1, @Nullable Date var2, @Nullable String var3, boolean var4);

    <E extends BanEntry<? super PlayerProfile>> @Nullable E ban(@Nullable String var1, @Nullable Instant var2, @Nullable String var3, boolean var4);

    <E extends BanEntry<? super PlayerProfile>> @Nullable E ban(@Nullable String var1, @Nullable Duration var2, @Nullable String var3, boolean var4);

    @Nullable BanEntry<InetAddress> banIp(@Nullable String var1, @Nullable Date var2, @Nullable String var3, boolean var4);

    @Nullable BanEntry<InetAddress> banIp(@Nullable String var1, @Nullable Instant var2, @Nullable String var3, boolean var4);

    @Nullable BanEntry<InetAddress> banIp(@Nullable String var1, @Nullable Duration var2, @Nullable String var3, boolean var4);

    void chat(String var1);

    boolean performCommand(String var1);

    @Deprecated(since = "1.16.1")
    @Override
    boolean isOnGround();

    @Override
    boolean isSneaking();

    @Override
    void setSneaking(boolean var1);

    boolean isSprinting();

    void setSprinting(boolean var1);

    void saveData();

    void loadData();

    void setSleepingIgnored(boolean var1);

    boolean isSleepingIgnored();

    @Override
    default @Nullable Location getRespawnLocation() {
        return this.getRespawnLocation(true);
    }

    @Deprecated(since = "1.20.4")
    default void setBedSpawnLocation(@Nullable Location location) {
        this.setBedSpawnLocation(location, false);
    }

    default void setRespawnLocation(@Nullable Location location) {
        this.setRespawnLocation(location, false);
    }

    @Deprecated(since = "1.20.4")
    default void setBedSpawnLocation(@Nullable Location location, boolean force) {
        this.setRespawnLocation(location, force);
    }

    void setRespawnLocation(@Nullable Location var1, boolean var2);

    @Experimental
    Collection<EnderPearl> getEnderPearls();

    Input getCurrentInput();

    @Deprecated(since = "1.6.2")
    default void playNote(Location loc, byte instrument, byte note) {
        this.playNote(loc, Instrument.getByType(instrument), new Note(note));
    }

    void playNote(Location var1, Instrument var2, Note var3);

    default void playSound(Location location, Sound sound, float volume, float pitch) {
        this.playSound(location, sound, SoundCategory.MASTER, volume, pitch);
    }

    default void playSound(Location location, String sound, float volume, float pitch) {
        this.playSound(location, sound, SoundCategory.MASTER, volume, pitch);
    }

    void playSound(Location var1, Sound var2, SoundCategory var3, float var4, float var5);

    void playSound(Location var1, String var2, SoundCategory var3, float var4, float var5);

    void playSound(Location var1, Sound var2, SoundCategory var3, float var4, float var5, long var6);

    void playSound(Location var1, String var2, SoundCategory var3, float var4, float var5, long var6);

    default void playSound(Entity entity, Sound sound, float volume, float pitch) {
        this.playSound(entity, sound, SoundCategory.MASTER, volume, pitch);
    }

    default void playSound(Entity entity, String sound, float volume, float pitch) {
        this.playSound(entity, sound, SoundCategory.MASTER, volume, pitch);
    }

    void playSound(Entity var1, Sound var2, SoundCategory var3, float var4, float var5);

    void playSound(Entity var1, String var2, SoundCategory var3, float var4, float var5);

    void playSound(Entity var1, Sound var2, SoundCategory var3, float var4, float var5, long var6);

    void playSound(Entity var1, String var2, SoundCategory var3, float var4, float var5, long var6);

    default void stopSound(Sound sound) {
        this.stopSound(sound, null);
    }

    default void stopSound(String sound) {
        this.stopSound(sound, null);
    }

    default void stopSound(Sound sound, @Nullable SoundCategory category) {
        this.stopSound(sound.getKey().getKey(), category);
    }

    void stopSound(String var1, @Nullable SoundCategory var2);

    void stopSound(SoundCategory var1);

    void stopAllSounds();

    @Deprecated(since = "1.6.2")
    void playEffect(Location var1, Effect var2, int var3);

    <T> void playEffect(Location var1, Effect var2, @Nullable T var3);

    boolean breakBlock(Block var1);

    @Deprecated(since = "1.6.2")
    void sendBlockChange(Location var1, Material var2, byte var3);

    void sendBlockChange(Location var1, BlockData var2);

    void sendBlockChanges(Collection<BlockState> var1);

    @Deprecated(since = "1.20")
    default void sendBlockChanges(Collection<BlockState> blocks, boolean suppressLightUpdates) {
        this.sendBlockChanges(blocks);
    }

    default void sendBlockDamage(Location loc, float progress) {
        this.sendBlockDamage(loc, progress, this.getEntityId());
    }

    void sendMultiBlockChange(Map<? extends Position, BlockData> var1);

    @Deprecated
    default void sendMultiBlockChange(Map<? extends Position, BlockData> blockChanges, boolean suppressLightUpdates) {
        this.sendMultiBlockChange(blockChanges);
    }

    void sendBlockDamage(Location var1, float var2, Entity var3);

    void sendBlockDamage(Location var1, float var2, int var3);

    void sendEquipmentChange(LivingEntity var1, EquipmentSlot var2, @Nullable ItemStack var3);

    void sendEquipmentChange(LivingEntity var1, Map<EquipmentSlot, @Nullable ItemStack> var2);

    @Deprecated
    default void sendSignChange(Location loc, @Nullable List<? extends Component> lines) throws IllegalArgumentException {
        this.sendSignChange(loc, lines, DyeColor.BLACK);
    }

    @Deprecated
    default void sendSignChange(Location loc, @Nullable List<? extends Component> lines, DyeColor dyeColor) throws IllegalArgumentException {
        this.sendSignChange(loc, lines, dyeColor, false);
    }

    @Deprecated
    default void sendSignChange(Location loc, @Nullable List<? extends Component> lines, boolean hasGlowingText) throws IllegalArgumentException {
        this.sendSignChange(loc, lines, DyeColor.BLACK, hasGlowingText);
    }

    @Deprecated
    void sendSignChange(Location var1, @Nullable List<? extends Component> var2, DyeColor var3, boolean var4) throws IllegalArgumentException;

    @Deprecated
    void sendSignChange(Location var1, @Nullable String @Nullable [] var2) throws IllegalArgumentException;

    @Deprecated
    void sendSignChange(Location var1, @Nullable String @Nullable [] var2, DyeColor var3) throws IllegalArgumentException;

    @Deprecated
    void sendSignChange(Location var1, @Nullable String @Nullable [] var2, DyeColor var3, boolean var4) throws IllegalArgumentException;

    void sendBlockUpdate(Location var1, TileState var2) throws IllegalArgumentException;

    void sendPotionEffectChange(LivingEntity var1, PotionEffect var2);

    void sendPotionEffectChangeRemove(LivingEntity var1, PotionEffectType var2);

    void sendMap(MapView var1);

    void showWinScreen();

    boolean hasSeenWinScreen();

    void setHasSeenWinScreen(boolean var1);

    @Deprecated(since = "1.20.4")
    default @Nullable BanEntry banPlayerFull(@Nullable String reason) {
        return this.banPlayerFull(reason, null, null);
    }

    @Deprecated(since = "1.20.4")
    default @Nullable BanEntry banPlayerFull(@Nullable String reason, @Nullable String source) {
        return this.banPlayerFull(reason, null, source);
    }

    @Deprecated(since = "1.20.4")
    default @Nullable BanEntry banPlayerFull(@Nullable String reason, @Nullable Date expires) {
        return this.banPlayerFull(reason, expires, null);
    }

    @Deprecated(since = "1.20.4")
    default @Nullable BanEntry banPlayerFull(@Nullable String reason, @Nullable Date expires, @Nullable String source) {
        this.banPlayer(reason, expires, source);
        return this.banPlayerIP(reason, expires, source, true);
    }

    @Deprecated(since = "1.20.4")
    default @Nullable BanEntry banPlayerIP(@Nullable String reason, boolean kickPlayer) {
        return this.banPlayerIP(reason, null, null, kickPlayer);
    }

    @Deprecated(since = "1.20.4")
    default @Nullable BanEntry banPlayerIP(@Nullable String reason, @Nullable String source, boolean kickPlayer) {
        return this.banPlayerIP(reason, null, source, kickPlayer);
    }

    @Deprecated(since = "1.20.4")
    default @Nullable BanEntry banPlayerIP(@Nullable String reason, @Nullable Date expires, boolean kickPlayer) {
        return this.banPlayerIP(reason, expires, null, kickPlayer);
    }

    @Deprecated(since = "1.20.4")
    default @Nullable BanEntry banPlayerIP(@Nullable String reason) {
        return this.banPlayerIP(reason, null, null);
    }

    @Deprecated(since = "1.20.4")
    default @Nullable BanEntry banPlayerIP(@Nullable String reason, @Nullable String source) {
        return this.banPlayerIP(reason, null, source);
    }

    @Deprecated(since = "1.20.4")
    default @Nullable BanEntry banPlayerIP(@Nullable String reason, @Nullable Date expires) {
        return this.banPlayerIP(reason, expires, null);
    }

    @Deprecated(since = "1.20.4")
    default @Nullable BanEntry banPlayerIP(@Nullable String reason, @Nullable Date expires, @Nullable String source) {
        return this.banPlayerIP(reason, expires, source, true);
    }

    @Deprecated(since = "1.20.4")
    default @Nullable BanEntry banPlayerIP(@Nullable String reason, @Nullable Date expires, @Nullable String source, boolean kickPlayer) {
        BanEntry banEntry = Bukkit.getServer().getBanList(BanList.Type.IP).addBan(this.getAddress().getAddress().getHostAddress(), reason, expires, source);
        if (kickPlayer && this.isOnline()) {
            this.getPlayer().kickPlayer(reason);
        }

        return banEntry;
    }

    @Deprecated
    void sendActionBar(String var1);

    @Deprecated
    void sendActionBar(char var1, String var2);

    @Deprecated
    void sendActionBar(BaseComponent... var1);

    @Deprecated
    @Override
    default void sendMessage(BaseComponent component) {
        this.spigot().sendMessage(component);
    }

    @Deprecated
    @Override
    default void sendMessage(BaseComponent... components) {
        this.spigot().sendMessage(components);
    }

    @Deprecated
    default void sendMessage(ChatMessageType position, BaseComponent... components) {
        this.spigot().sendMessage(position, components);
    }

    @Deprecated
    void setPlayerListHeaderFooter(BaseComponent @Nullable [] var1, BaseComponent @Nullable [] var2);

    @Deprecated
    void setPlayerListHeaderFooter(@Nullable BaseComponent var1, @Nullable BaseComponent var2);

    @Deprecated
    void setTitleTimes(int var1, int var2, int var3);

    @Deprecated
    void setSubtitle(BaseComponent[] var1);

    @Deprecated
    void setSubtitle(BaseComponent var1);

    @Deprecated
    void showTitle(@Nullable BaseComponent[] var1);

    @Deprecated
    void showTitle(@Nullable BaseComponent var1);

    @Deprecated
    void showTitle(@Nullable BaseComponent[] var1, @Nullable BaseComponent[] var2, int var3, int var4, int var5);

    @Deprecated
    void showTitle(@Nullable BaseComponent var1, @Nullable BaseComponent var2, int var3, int var4, int var5);

    @Deprecated
    void sendTitle(Title var1);

    @Deprecated
    void updateTitle(Title var1);

    @Deprecated
    void hideTitle();

    void sendHurtAnimation(float var1);

    void sendLinks(ServerLinks var1);

    void addCustomChatCompletions(Collection<String> var1);

    void removeCustomChatCompletions(Collection<String> var1);

    void setCustomChatCompletions(Collection<String> var1);

    void updateInventory();

    @Nullable GameMode getPreviousGameMode();

    void setPlayerTime(long var1, boolean var3);

    long getPlayerTime();

    long getPlayerTimeOffset();

    boolean isPlayerTimeRelative();

    void resetPlayerTime();

    void setPlayerWeather(WeatherType var1);

    @Nullable WeatherType getPlayerWeather();

    void resetPlayerWeather();

    default void giveExp(int amount) {
        this.giveExp(amount, false);
    }

    int getExpCooldown();

    void setExpCooldown(int var1);

    void giveExp(int var1, boolean var2);

    int applyMending(int var1);

    void giveExpLevels(int var1);

    float getExp();

    void setExp(float var1);

    int getLevel();

    void setLevel(int var1);

    int getTotalExperience();

    void setTotalExperience(int var1);

    @Range(from = 0L, to = 2147483647L) int calculateTotalExperiencePoints();

    void setExperienceLevelAndProgress(@Range(from = 0L, to = 2147483647L) int var1);

    int getExperiencePointsNeededForNextLevel();

    void sendExperienceChange(float var1);

    void sendExperienceChange(float var1, int var2);

    boolean getAllowFlight();

    void setAllowFlight(boolean var1);

    void setFlyingFallDamage(TriState var1);

    TriState hasFlyingFallDamage();

    @Deprecated(since = "1.12.2")
    void hidePlayer(Player var1);

    default void hidePlayer(Plugin plugin, Player player) {
        this.hideEntity(plugin, player);
    }

    @Deprecated(since = "1.12.2")
    void showPlayer(Player var1);

    default void showPlayer(Plugin plugin, Player player) {
        this.showEntity(plugin, player);
    }

    boolean canSee(Player var1);

    void hideEntity(Plugin var1, Entity var2);

    void showEntity(Plugin var1, Entity var2);

    boolean canSee(Entity var1);

    boolean isListed(Player var1);

    boolean unlistPlayer(Player var1);

    boolean listPlayer(Player var1);

    boolean isFlying();

    void setFlying(boolean var1);

    void setFlySpeed(float var1) throws IllegalArgumentException;

    void setWalkSpeed(float var1) throws IllegalArgumentException;

    float getFlySpeed();

    float getWalkSpeed();

    @Deprecated(since = "1.7.2")
    default void setTexturePack(String url) {
        this.setResourcePack(url);
    }

    @Deprecated
    default void setResourcePack(String url) {
        this.setResourcePack(url, (byte[])null);
    }

    @Deprecated
    default void setResourcePack(String url, byte @Nullable [] hash) {
        this.setResourcePack(url, hash, false);
    }

    @Deprecated
    default void setResourcePack(String url, byte @Nullable [] hash, @Nullable String prompt) {
        this.setResourcePack(url, hash, prompt, false);
    }

    default void setResourcePack(String url, byte @Nullable [] hash, @Nullable Component prompt) {
        this.setResourcePack(url, hash, prompt, false);
    }

    @Deprecated
    default void setResourcePack(String url, byte @Nullable [] hash, boolean force) {
        this.setResourcePack(url, hash, (String)null, force);
    }

    @Deprecated
    void setResourcePack(String var1, byte @Nullable [] var2, @Nullable String var3, boolean var4);

    default void setResourcePack(String url, byte @Nullable [] hash, @Nullable Component prompt, boolean force) {
        this.setResourcePack(UUID.nameUUIDFromBytes(url.getBytes(StandardCharsets.UTF_8)), url, hash, prompt, force);
    }

    @Deprecated
    void setResourcePack(UUID var1, String var2, byte @Nullable [] var3, @Nullable String var4, boolean var5);

    void setResourcePack(UUID var1, String var2, byte @Nullable [] var3, @Nullable Component var4, boolean var5);

    default void setResourcePack(String url, String hash) {
        this.setResourcePack(url, hash, false);
    }

    default void setResourcePack(String url, String hash, boolean required) {
        this.setResourcePack(url, hash, required, null);
    }

    default void setResourcePack(String url, String hash, boolean required, @Nullable Component resourcePackPrompt) {
        this.setResourcePack(UUID.nameUUIDFromBytes(url.getBytes(StandardCharsets.UTF_8)), url, hash, resourcePackPrompt, required);
    }

    default void setResourcePack(UUID uuid, String url, String hash, @Nullable Component resourcePackPrompt, boolean required) {
        this.sendResourcePacks(
            ResourcePackRequest.resourcePackRequest()
                .required(required)
                .replace(true)
                .prompt(resourcePackPrompt)
                .packs(ResourcePackInfo.resourcePackInfo(uuid, URI.create(url), hash), new ResourcePackInfoLike[0])
        );
    }

    PlayerResourcePackStatusEvent.@Nullable Status getResourcePackStatus();

    @Deprecated(forRemoval = true, since = "1.13.2")
    @Contract("-> null")
    default @Nullable String getResourcePackHash() {
        return null;
    }

    default boolean hasResourcePack() {
        return this.getResourcePackStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED;
    }

    void addResourcePack(UUID var1, String var2, byte @Nullable [] var3, @Nullable String var4, boolean var5);

    void removeResourcePack(UUID var1);

    void removeResourcePacks();

    Scoreboard getScoreboard();

    void setScoreboard(Scoreboard var1) throws IllegalArgumentException, IllegalStateException;

    @Nullable WorldBorder getWorldBorder();

    void setWorldBorder(@Nullable WorldBorder var1);

    void sendHealthUpdate(double var1, int var3, float var4);

    void sendHealthUpdate();

    boolean isHealthScaled();

    void setHealthScaled(boolean var1);

    void setHealthScale(double var1) throws IllegalArgumentException;

    double getHealthScale();

    @Nullable Entity getSpectatorTarget();

    void setSpectatorTarget(@Nullable Entity var1);

    @Deprecated(since = "1.8.7")
    void sendTitle(@Nullable String var1, @Nullable String var2);

    @Deprecated
    void sendTitle(@Nullable String var1, @Nullable String var2, int var3, int var4, int var5);

    void resetTitle();

    default void spawnParticle(Particle particle, Location location, int count) {
        this.spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count);
    }

    default void spawnParticle(Particle particle, double x, double y, double z, int count) {
        this.spawnParticle(particle, x, y, z, count, null);
    }

    default <T> void spawnParticle(Particle particle, Location location, int count, @Nullable T data) {
        this.spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, data);
    }

    default <T> void spawnParticle(Particle particle, double x, double y, double z, int count, @Nullable T data) {
        this.spawnParticle(particle, x, y, z, count, 0.0, 0.0, 0.0, data);
    }

    default void spawnParticle(Particle particle, Location location, int count, double offsetX, double offsetY, double offsetZ) {
        this.spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ);
    }

    default void spawnParticle(Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ) {
        this.spawnParticle(particle, x, y, z, count, offsetX, offsetY, offsetZ, null);
    }

    default <T> void spawnParticle(Particle particle, Location location, int count, double offsetX, double offsetY, double offsetZ, @Nullable T data) {
        this.spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, data);
    }

    default <T> void spawnParticle(Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, @Nullable T data) {
        this.spawnParticle(particle, x, y, z, count, offsetX, offsetY, offsetZ, 1.0, data);
    }

    default void spawnParticle(Particle particle, Location location, int count, double offsetX, double offsetY, double offsetZ, double extra) {
        this.spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, extra);
    }

    default void spawnParticle(Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, double extra) {
        this.spawnParticle(particle, x, y, z, count, offsetX, offsetY, offsetZ, extra, null);
    }

    default <T> void spawnParticle(
        Particle particle, Location location, int count, double offsetX, double offsetY, double offsetZ, double extra, @Nullable T data
    ) {
        this.spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, extra, data);
    }

    default <T> void spawnParticle(
        Particle particle, double x, double y, double z, int count, double offsetX, double offsetY, double offsetZ, double extra, @Nullable T data
    ) {
        this.spawnParticle(particle, x, y, z, count, offsetX, offsetY, offsetZ, extra, data, false);
    }

    default <T> void spawnParticle(
        Particle particle, Location location, int count, double offsetX, double offsetY, double offsetZ, double extra, @Nullable T data, boolean force
    ) {
        this.spawnParticle(particle, location.getX(), location.getY(), location.getZ(), count, offsetX, offsetY, offsetZ, extra, data, force);
    }

    <T> void spawnParticle(
        Particle var1, double var2, double var4, double var6, int var8, double var9, double var11, double var13, double var15, @Nullable T var17, boolean var18
    );

    AdvancementProgress getAdvancementProgress(Advancement var1);

    int getClientViewDistance();

    Locale locale();

    int getPing();

    @Deprecated
    String getLocale();

    boolean getAffectsSpawning();

    void setAffectsSpawning(boolean var1);

    int getViewDistance();

    void setViewDistance(int var1);

    int getSimulationDistance();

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

    void updateCommands();

    void openBook(ItemStack var1);

    @Deprecated
    @Override
    default void openSign(Sign sign) {
        this.openSign(sign, Side.FRONT);
    }

    @Override
    void openSign(Sign var1, Side var2);

    @Experimental
    void openVirtualSign(Position var1, Side var2);

    void showDemoScreen();

    boolean isAllowingServerListings();

    @Override
    default HoverEvent<ShowEntity> asHoverEvent(UnaryOperator<ShowEntity> op) {
        return HoverEvent.showEntity(op.apply(ShowEntity.of(this.getType().getKey(), this.getUniqueId(), this.displayName())));
    }

    @Override
    default void applySkinToPlayerHeadContents(Builder builder) {
        OfflinePlayer.super.applySkinToPlayerHeadContents(builder);
        builder.hat(this.getClientOption(ClientOption.SKIN_PARTS).hasHatsEnabled());
    }

    @Override
    PlayerProfile getPlayerProfile();

    void setPlayerProfile(PlayerProfile var1);

    float getCooldownPeriod();

    float getCooledAttackStrength(float var1);

    void resetCooldown();

    <T> T getClientOption(ClientOption<T> var1);

    /** @deprecated */
    default @Nullable Firework boostElytra(ItemStack firework) {
        Preconditions.checkState(this.isGliding(), "Player must be gliding");
        return this.fireworkBoost(firework);
    }

    void sendOpLevel(byte var1);

    @Deprecated(since = "1.20.1")
    void addAdditionalChatCompletions(Collection<String> var1);

    @Deprecated(since = "1.20.1")
    void removeAdditionalChatCompletions(Collection<String> var1);

    @Nullable String getClientBrandName();

    @Override
    void setRotation(float var1, float var2);

    void lookAt(Entity var1, LookAnchor var2, LookAnchor var3);

    default void showElderGuardian() {
        this.showElderGuardian(false);
    }

    void showElderGuardian(boolean var1);

    int getWardenWarningCooldown();

    void setWardenWarningCooldown(int var1);

    int getWardenTimeSinceLastWarning();

    void setWardenTimeSinceLastWarning(int var1);

    int getWardenWarningLevel();

    void setWardenWarningLevel(int var1);

    void increaseWardenWarningLevel();

    Duration getIdleDuration();

    void resetIdleDuration();

    @Experimental
    @Unmodifiable Set<Long> getSentChunkKeys();

    @Experimental
    @Unmodifiable Set<Chunk> getSentChunks();

    default boolean isChunkSent(Chunk chunk) {
        return this.isChunkSent(chunk.getChunkKey());
    }

    boolean isChunkSent(long var1);

    Player.Spigot spigot();

    void sendEntityEffect(EntityEffect var1, Entity var2);

    default PlayerGiveResult give(ItemStack... items) {
        return this.give(List.of(items));
    }

    default PlayerGiveResult give(Collection<ItemStack> items) {
        return this.give(items, true);
    }

    PlayerGiveResult give(Collection<ItemStack> var1, boolean var2);

    int getDeathScreenScore();

    void setDeathScreenScore(int var1);

    @Experimental
    PlayerGameConnection getConnection();

    public static class Spigot extends Entity.Spigot {
        public InetSocketAddress getRawAddress() {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        public void respawn() {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        public Set<Player> getHiddenPlayers() {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        @Override
        public void sendMessage(BaseComponent component) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        @Override
        public void sendMessage(BaseComponent... components) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        public void sendMessage(ChatMessageType position, BaseComponent component) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        public void sendMessage(ChatMessageType position, BaseComponent... components) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        public void sendMessage(ChatMessageType position, @Nullable UUID sender, BaseComponent component) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        public void sendMessage(ChatMessageType position, @Nullable UUID sender, BaseComponent... components) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        public int getPing() {
            throw new UnsupportedOperationException("Not supported yet.");
        }
    }
}
