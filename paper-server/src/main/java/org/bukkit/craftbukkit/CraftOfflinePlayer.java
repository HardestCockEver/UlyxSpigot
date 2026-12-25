package org.bukkit.craftbukkit;

import com.destroystokyo.paper.profile.CraftPlayerProfile;
import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.persistence.PaperPersistentDataContainerView;
import io.papermc.paper.persistence.PersistentDataContainerView;
import java.io.File;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.Optionull;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.UserWhiteListEntry;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.bukkit.BanEntry;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.BanList.Type;
import org.bukkit.ban.ProfileBanList;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.configuration.serialization.SerializableAs;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataTypeRegistry;
import org.bukkit.craftbukkit.util.CraftLocation;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.checkerframework.checker.nullness.qual.MonotonicNonNull;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

@SerializableAs("Player")
public class CraftOfflinePlayer implements OfflinePlayer, ConfigurationSerializable {
    private final NameAndId nameAndId;
    private final CraftServer server;
    private final PlayerDataStorage storage;
    private static final CraftPersistentDataTypeRegistry DATA_TYPE_REGISTRY = new CraftPersistentDataTypeRegistry();
    private @MonotonicNonNull PersistentDataContainerView persistentDataContainerView;

    protected CraftOfflinePlayer(CraftServer server, NameAndId nameAndId) {
        this.server = server;
        this.nameAndId = nameAndId;
        this.storage = server.console.playerDataStorage;
    }

    public boolean isOnline() {
        return this.getPlayer() != null;
    }

    public boolean isConnected() {
        return false;
    }

    public String getName() {
        Player player = this.getPlayer();
        if (player != null) {
            return player.getName();
        } else if (!this.nameAndId.name().isEmpty()) {
            return this.nameAndId.name();
        } else {
            CompoundTag data = this.getBukkitData();
            return data != null ? (String)data.getString("lastKnownName").orElse(null) : null;
        }
    }

    public UUID getUniqueId() {
        return this.nameAndId.id();
    }

    public PlayerProfile getPlayerProfile() {
        return CraftPlayerProfile.asBukkitCopy(this.nameAndId.toUncompletedGameProfile());
    }

    public Server getServer() {
        return this.server;
    }

    public boolean isOp() {
        return this.server.getHandle().isOp(this.nameAndId);
    }

    public void setOp(boolean value) {
        if (value != this.isOp()) {
            if (value && UlyxConfig.isFixesLockOpSystem()) {
                Bukkit.getLogger().warning("[UlyxSpigot] Blocked setOp(true) for " + this.nameAndId.name() + " because fixes.lockOpSystem is enabled");
            } else {
                if (value) {
                    this.server.getHandle().op(this.nameAndId);
                } else {
                    this.server.getHandle().deop(this.nameAndId);
                }
            }
        }
    }

    public boolean isBanned() {
        return ((ProfileBanList)this.server.getBanList(Type.PROFILE)).isBanned(this.getPlayerProfile());
    }

    public BanEntry<PlayerProfile> ban(String reason, Date expires, String source) {
        return ((ProfileBanList)this.server.getBanList(Type.PROFILE)).addBan(this.getPlayerProfile(), reason, expires, source);
    }

    public BanEntry<PlayerProfile> ban(String reason, Instant expires, String source) {
        return ((ProfileBanList)this.server.getBanList(Type.PROFILE)).addBan(this.getPlayerProfile(), reason, expires, source);
    }

    public BanEntry<PlayerProfile> ban(String reason, Duration duration, String source) {
        return ((ProfileBanList)this.server.getBanList(Type.PROFILE)).addBan(this.getPlayerProfile(), reason, duration, source);
    }

    public void setBanned(boolean value) {
        if (value) {
            ((ProfileBanList)this.server.getBanList(Type.PROFILE)).addBan(this.getPlayerProfile(), null, (Date)null, null);
        } else {
            ((ProfileBanList)this.server.getBanList(Type.PROFILE)).pardon(this.getPlayerProfile());
        }
    }

    public boolean isWhitelisted() {
        return this.server.getHandle().getWhiteList().isWhiteListed(this.nameAndId);
    }

    public void setWhitelisted(boolean value) {
        if (value) {
            this.server.getHandle().getWhiteList().add(new UserWhiteListEntry(this.nameAndId));
        } else {
            this.server.getHandle().getWhiteList().remove(this.nameAndId);
        }
    }

    public Map<String, Object> serialize() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("UUID", this.nameAndId.id().toString());
        return result;
    }

    public static OfflinePlayer deserialize(Map<String, Object> args) {
        return args.get("name") != null
            ? Bukkit.getServer().getOfflinePlayer((String)args.get("name"))
            : Bukkit.getServer().getOfflinePlayer(UUID.fromString((String)args.get("UUID")));
    }

    @Override
    public String toString() {
        return this.getClass().getSimpleName() + "[UUID=" + this.nameAndId.id() + "]";
    }

    public Player getPlayer() {
        return this.server.getPlayer(this.getUniqueId());
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof OfflinePlayer other ? this.getUniqueId().equals(other.getUniqueId()) : false;
    }

    @Override
    public int hashCode() {
        int hash = 5;
        return 97 * hash + this.getUniqueId().hashCode();
    }

    private CompoundTag getData() {
        return (CompoundTag)this.storage.load(this.nameAndId).orElse(null);
    }

    private CompoundTag getBukkitData() {
        CompoundTag result = this.getData();
        if (result != null) {
            result = (CompoundTag)result.getCompound("bukkit").orElse(null);
        }

        return result;
    }

    private File getDataFile() {
        return new File(this.storage.getPlayerDir(), this.getUniqueId() + ".dat");
    }

    public long getFirstPlayed() {
        Player player = this.getPlayer();
        if (player != null) {
            return player.getFirstPlayed();
        } else {
            CompoundTag data = this.getBukkitData();
            return data != null ? data.getLong("firstPlayed").orElseGet(() -> {
                File file = this.getDataFile();
                return file.lastModified();
            }) : 0L;
        }
    }

    public long getLastPlayed() {
        Player player = this.getPlayer();
        if (player != null) {
            return player.getLastPlayed();
        } else {
            CompoundTag data = this.getBukkitData();
            return data != null ? data.getLong("lastPlayed").orElseGet(() -> {
                File file = this.getDataFile();
                return file.lastModified();
            }) : 0L;
        }
    }

    public boolean hasPlayedBefore() {
        return this.getData() != null;
    }

    public long getLastLogin() {
        Player player = this.getPlayer();
        if (player != null) {
            return player.getLastLogin();
        } else {
            CompoundTag data = this.getPaperData();
            return data != null ? data.getLong("LastLogin").orElseGet(() -> {
                File file = this.getDataFile();
                return file.lastModified();
            }) : 0L;
        }
    }

    public long getLastSeen() {
        Player player = this.getPlayer();
        if (player != null) {
            return player.getLastSeen();
        } else {
            CompoundTag data = this.getPaperData();
            return data != null ? data.getLong("LastSeen").orElseGet(() -> {
                File file = this.getDataFile();
                return file.lastModified();
            }) : 0L;
        }
    }

    private CompoundTag getPaperData() {
        CompoundTag result = this.getData();
        if (result != null) {
            result = (CompoundTag)result.getCompound("Paper").orElse(null);
        }

        return result;
    }

    public PersistentDataContainerView getPersistentDataContainer() {
        if (this.persistentDataContainerView == null) {
            this.persistentDataContainerView = new PaperPersistentDataContainerView(DATA_TYPE_REGISTRY) {
                private CompoundTag getPersistentTag() {
                    return (CompoundTag)Optionull.map(CraftOfflinePlayer.this.getData(), data -> (CompoundTag)data.getCompound("BukkitValues").orElse(null));
                }

                public CompoundTag toTagCompound() {
                    return Objects.requireNonNullElseGet(this.getPersistentTag(), CompoundTag::new);
                }

                public Tag getTag(String key) {
                    return (Tag)Optionull.map(this.getPersistentTag(), tag -> tag.get(key));
                }

                public int getSize() {
                    return this.getPersistentTag().size();
                }
            };
        }

        return this.persistentDataContainerView;
    }

    public Location getLastDeathLocation() {
        CompoundTag data = this.getData();
        return data == null ? null : data.read("LastDeathLocation", GlobalPos.CODEC).<Location>map(CraftLocation::fromGlobalPos).orElse(null);
    }

    public Location getLocation() {
        CompoundTag data = this.getData();
        if (data == null) {
            return null;
        } else {
            Vec3 pos = (Vec3)data.read("Pos", Vec3.CODEC).orElse(null);
            Vec2 rot = (Vec2)data.read("Rotation", Vec2.CODEC).orElse(null);
            if (pos != null && rot != null) {
                Long msb = (Long)data.getLong("WorldUUIDMost").orElse(null);
                Long lsb = (Long)data.getLong("WorldUUIDLeast").orElse(null);
                World world = msb != null && lsb != null ? this.server.getWorld(new UUID(msb, lsb)) : null;
                return new Location(world, pos.x(), pos.y(), pos.z(), rot.x, rot.y);
            } else {
                return null;
            }
        }
    }

    public Location getRespawnLocation(boolean loadLocationAndValidate) {
        CompoundTag data = this.getData();
        if (data == null) {
            return null;
        } else {
            ServerPlayer.RespawnConfig respawnConfig = (ServerPlayer.RespawnConfig)data.read("respawn", ServerPlayer.RespawnConfig.CODEC).orElse(null);
            if (respawnConfig == null) {
                return null;
            } else {
                ServerLevel level = this.server.console.getLevel(respawnConfig.respawnData().dimension());
                if (level == null) {
                    return null;
                } else {
                    return !loadLocationAndValidate
                        ? CraftLocation.toBukkit(
                            respawnConfig.respawnData().pos(), level, respawnConfig.respawnData().yaw(), respawnConfig.respawnData().pitch()
                        )
                        : ServerPlayer.findRespawnAndUseSpawnBlock(level, respawnConfig, false)
                            .map(resolvedPos -> CraftLocation.toBukkit(resolvedPos.position(), level, resolvedPos.yaw(), resolvedPos.pitch()))
                            .orElse(null);
                }
            }
        }
    }

    private ServerStatsCounter getStatisticManager() {
        return this.server.getHandle().getPlayerStats(this.nameAndId.toUncompletedGameProfile());
    }

    public void incrementStatistic(Statistic statistic) {
        if (this.isOnline()) {
            this.getPlayer().incrementStatistic(statistic);
        } else {
            ServerStatsCounter manager = this.getStatisticManager();
            CraftStatistic.incrementStatistic(manager, statistic, null);
            manager.save();
        }
    }

    public void decrementStatistic(Statistic statistic) {
        if (this.isOnline()) {
            this.getPlayer().decrementStatistic(statistic);
        } else {
            ServerStatsCounter manager = this.getStatisticManager();
            CraftStatistic.decrementStatistic(manager, statistic, null);
            manager.save();
        }
    }

    public int getStatistic(Statistic statistic) {
        return this.isOnline() ? this.getPlayer().getStatistic(statistic) : CraftStatistic.getStatistic(this.getStatisticManager(), statistic);
    }

    public void incrementStatistic(Statistic statistic, int amount) {
        if (this.isOnline()) {
            this.getPlayer().incrementStatistic(statistic, amount);
        } else {
            ServerStatsCounter manager = this.getStatisticManager();
            CraftStatistic.incrementStatistic(manager, statistic, amount, null);
            manager.save();
        }
    }

    public void decrementStatistic(Statistic statistic, int amount) {
        if (this.isOnline()) {
            this.getPlayer().decrementStatistic(statistic, amount);
        } else {
            ServerStatsCounter manager = this.getStatisticManager();
            CraftStatistic.decrementStatistic(manager, statistic, amount, null);
            manager.save();
        }
    }

    public void setStatistic(Statistic statistic, int newValue) {
        if (this.isOnline()) {
            this.getPlayer().setStatistic(statistic, newValue);
        } else {
            ServerStatsCounter manager = this.getStatisticManager();
            CraftStatistic.setStatistic(manager, statistic, newValue, null);
            manager.save();
        }
    }

    public void incrementStatistic(Statistic statistic, Material material) {
        if (this.isOnline()) {
            this.getPlayer().incrementStatistic(statistic, material);
        } else {
            ServerStatsCounter manager = this.getStatisticManager();
            CraftStatistic.incrementStatistic(manager, statistic, material, null);
            manager.save();
        }
    }

    public void decrementStatistic(Statistic statistic, Material material) {
        if (this.isOnline()) {
            this.getPlayer().decrementStatistic(statistic, material);
        } else {
            ServerStatsCounter manager = this.getStatisticManager();
            CraftStatistic.decrementStatistic(manager, statistic, material, null);
            manager.save();
        }
    }

    public int getStatistic(Statistic statistic, Material material) {
        return this.isOnline()
            ? this.getPlayer().getStatistic(statistic, material)
            : CraftStatistic.getStatistic(this.getStatisticManager(), statistic, material);
    }

    public void incrementStatistic(Statistic statistic, Material material, int amount) {
        if (this.isOnline()) {
            this.getPlayer().incrementStatistic(statistic, material, amount);
        } else {
            ServerStatsCounter manager = this.getStatisticManager();
            CraftStatistic.incrementStatistic(manager, statistic, material, amount, null);
            manager.save();
        }
    }

    public void decrementStatistic(Statistic statistic, Material material, int amount) {
        if (this.isOnline()) {
            this.getPlayer().decrementStatistic(statistic, material, amount);
        } else {
            ServerStatsCounter manager = this.getStatisticManager();
            CraftStatistic.decrementStatistic(manager, statistic, material, amount, null);
            manager.save();
        }
    }

    public void setStatistic(Statistic statistic, Material material, int newValue) {
        if (this.isOnline()) {
            this.getPlayer().setStatistic(statistic, material, newValue);
        } else {
            ServerStatsCounter manager = this.getStatisticManager();
            CraftStatistic.setStatistic(manager, statistic, material, newValue, null);
            manager.save();
        }
    }

    public void incrementStatistic(Statistic statistic, EntityType entityType) {
        if (this.isOnline()) {
            this.getPlayer().incrementStatistic(statistic, entityType);
        } else {
            ServerStatsCounter manager = this.getStatisticManager();
            CraftStatistic.incrementStatistic(manager, statistic, entityType, null);
            manager.save();
        }
    }

    public void decrementStatistic(Statistic statistic, EntityType entityType) {
        if (this.isOnline()) {
            this.getPlayer().decrementStatistic(statistic, entityType);
        } else {
            ServerStatsCounter manager = this.getStatisticManager();
            CraftStatistic.decrementStatistic(manager, statistic, entityType, null);
            manager.save();
        }
    }

    public int getStatistic(Statistic statistic, EntityType entityType) {
        return this.isOnline()
            ? this.getPlayer().getStatistic(statistic, entityType)
            : CraftStatistic.getStatistic(this.getStatisticManager(), statistic, entityType);
    }

    public void incrementStatistic(Statistic statistic, EntityType entityType, int amount) {
        if (this.isOnline()) {
            this.getPlayer().incrementStatistic(statistic, entityType, amount);
        } else {
            ServerStatsCounter manager = this.getStatisticManager();
            CraftStatistic.incrementStatistic(manager, statistic, entityType, amount, null);
            manager.save();
        }
    }

    public void decrementStatistic(Statistic statistic, EntityType entityType, int amount) {
        if (this.isOnline()) {
            this.getPlayer().decrementStatistic(statistic, entityType, amount);
        } else {
            ServerStatsCounter manager = this.getStatisticManager();
            CraftStatistic.decrementStatistic(manager, statistic, entityType, amount, null);
            manager.save();
        }
    }

    public void setStatistic(Statistic statistic, EntityType entityType, int newValue) {
        if (this.isOnline()) {
            this.getPlayer().setStatistic(statistic, entityType, newValue);
        } else {
            ServerStatsCounter manager = this.getStatisticManager();
            CraftStatistic.setStatistic(manager, statistic, entityType, newValue, null);
            manager.save();
        }
    }
}
