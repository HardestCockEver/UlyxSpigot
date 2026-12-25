package org.bukkit;

import com.google.common.base.Preconditions;
import io.papermc.paper.math.FinePosition;
import java.lang.ref.Reference;
import java.lang.ref.WeakReference;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import org.bukkit.block.Block;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.NumberConversions;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class Location implements Cloneable, ConfigurationSerializable, FinePosition {
    private Reference<World> world;
    private double x;
    private double y;
    private double z;
    private float pitch;
    private float yaw;

    public Location(@UndefinedNullability World world, double x, double y, double z) {
        this(world, x, y, z, 0.0F, 0.0F);
    }

    public Location(@UndefinedNullability World world, double x, double y, double z, float yaw, float pitch) {
        if (world != null) {
            this.world = new WeakReference<>(world);
        }

        this.x = x;
        this.y = y;
        this.z = z;
        this.pitch = pitch;
        this.yaw = yaw;
    }

    public void setWorld(@Nullable World world) {
        this.world = world == null ? null : new WeakReference<>(world);
    }

    public boolean isWorldLoaded() {
        if (this.world == null) {
            return false;
        } else {
            World world = this.world.get();
            return world != null && world.equals(Bukkit.getWorld(world.getUID()));
        }
    }

    @UndefinedNullability
    public World getWorld() {
        if (this.world == null) {
            return null;
        } else {
            World world = this.world.get();
            Preconditions.checkArgument(world != null, "World unloaded");
            return world;
        }
    }

    @NotNull
    public Chunk getChunk() {
        return this.getWorld().getChunkAt(this);
    }

    @NotNull
    public Block getBlock() {
        return this.getWorld().getBlockAt(this);
    }

    public void setX(double x) {
        this.x = x;
    }

    public double getX() {
        return this.x;
    }

    public int getBlockX() {
        return locToBlock(this.x);
    }

    public void setY(double y) {
        this.y = y;
    }

    public double getY() {
        return this.y;
    }

    public int getBlockY() {
        return locToBlock(this.y);
    }

    public void setZ(double z) {
        this.z = z;
    }

    public double getZ() {
        return this.z;
    }

    public int getBlockZ() {
        return locToBlock(this.z);
    }

    public void setYaw(float yaw) {
        this.yaw = yaw;
    }

    public float getYaw() {
        return this.yaw;
    }

    public void setPitch(float pitch) {
        this.pitch = pitch;
    }

    public float getPitch() {
        return this.pitch;
    }

    @NotNull
    public Vector getDirection() {
        Vector vector = new Vector();
        double rotX = this.getYaw();
        double rotY = this.getPitch();
        vector.setY(-Math.sin(Math.toRadians(rotY)));
        double xz = Math.cos(Math.toRadians(rotY));
        vector.setX(-xz * Math.sin(Math.toRadians(rotX)));
        vector.setZ(xz * Math.cos(Math.toRadians(rotX)));
        return vector;
    }

    @NotNull
    public Location setDirection(@NotNull Vector vector) {
        double _2PI = Math.PI * 2;
        double x = vector.getX();
        double z = vector.getZ();
        if (x == 0.0 && z == 0.0) {
            this.pitch = vector.getY() > 0.0 ? -90.0F : 90.0F;
            return this;
        } else {
            double theta = Math.atan2(-x, z);
            this.yaw = (float)Math.toDegrees((theta + (Math.PI * 2)) % (Math.PI * 2));
            double x2 = NumberConversions.square(x);
            double z2 = NumberConversions.square(z);
            double xz = Math.sqrt(x2 + z2);
            this.pitch = (float)Math.toDegrees(Math.atan(-vector.getY() / xz));
            return this;
        }
    }

    @NotNull
    public Location add(@NotNull Location vec) {
        if (vec != null && vec.getWorld() == this.getWorld()) {
            this.x = this.x + vec.x;
            this.y = this.y + vec.y;
            this.z = this.z + vec.z;
            return this;
        } else {
            throw new IllegalArgumentException("Cannot add Locations of differing worlds");
        }
    }

    @NotNull
    public Location add(@NotNull Vector vec) {
        this.x = this.x + vec.getX();
        this.y = this.y + vec.getY();
        this.z = this.z + vec.getZ();
        return this;
    }

    @NotNull
    public Location add(double x, double y, double z) {
        this.x += x;
        this.y += y;
        this.z += z;
        return this;
    }

    @NotNull
    @Contract(value = "_,_ -> this", mutates = "this")
    public Location addRotation(float yaw, float pitch) {
        this.yaw += yaw;
        this.pitch += pitch;
        return this;
    }

    @NotNull
    @Contract(value = "_ -> this", mutates = "this")
    public Location addRotation(@NotNull Rotation rotation) {
        return this.addRotation(rotation.yaw(), rotation.pitch());
    }

    @NotNull
    @Contract(value = " -> new", pure = true)
    public Rotation getRotation() {
        return io.papermc.paper.math.Rotation.rotation(this.yaw, this.pitch);
    }

    @NotNull
    public Location subtract(@NotNull Location vec) {
        if (vec != null && vec.getWorld() == this.getWorld()) {
            this.x = this.x - vec.x;
            this.y = this.y - vec.y;
            this.z = this.z - vec.z;
            return this;
        } else {
            throw new IllegalArgumentException("Cannot add Locations of differing worlds");
        }
    }

    @NotNull
    public Location subtract(@NotNull Vector vec) {
        this.x = this.x - vec.getX();
        this.y = this.y - vec.getY();
        this.z = this.z - vec.getZ();
        return this;
    }

    @NotNull
    public Location subtract(double x, double y, double z) {
        this.x -= x;
        this.y -= y;
        this.z -= z;
        return this;
    }

    @NotNull
    @Contract(value = "_,_ -> this", mutates = "this")
    public Location subtractRotation(float yaw, float pitch) {
        this.yaw -= yaw;
        this.pitch -= pitch;
        return this;
    }

    @NotNull
    @Contract(value = "_ -> this", mutates = "this")
    public Location subtractRotation(@NotNull Rotation rotation) {
        return this.subtractRotation(rotation.yaw(), rotation.pitch());
    }

    public double length() {
        return Math.sqrt(NumberConversions.square(this.x) + NumberConversions.square(this.y) + NumberConversions.square(this.z));
    }

    public double lengthSquared() {
        return NumberConversions.square(this.x) + NumberConversions.square(this.y) + NumberConversions.square(this.z);
    }

    public double distance(@NotNull Location o) {
        return Math.sqrt(this.distanceSquared(o));
    }

    public double distanceSquared(@NotNull Location o) {
        if (o == null) {
            throw new IllegalArgumentException("Cannot measure distance to a null location");
        } else if (o.getWorld() != null && this.getWorld() != null) {
            if (o.getWorld() != this.getWorld()) {
                throw new IllegalArgumentException("Cannot measure distance between " + this.getWorld().getName() + " and " + o.getWorld().getName());
            } else {
                return NumberConversions.square(this.x - o.x) + NumberConversions.square(this.y - o.y) + NumberConversions.square(this.z - o.z);
            }
        } else {
            throw new IllegalArgumentException("Cannot measure distance to a null world");
        }
    }

    @NotNull
    public Location multiply(double m) {
        this.x *= m;
        this.y *= m;
        this.z *= m;
        return this;
    }

    @NotNull
    public Location zero() {
        this.x = 0.0;
        this.y = 0.0;
        this.z = 0.0;
        return this;
    }

    public boolean isChunkLoaded() {
        return this.getWorld().isChunkLoaded(locToBlock(this.x) >> 4, locToBlock(this.z) >> 4);
    }

    public boolean isGenerated() {
        World world = this.getWorld();
        Preconditions.checkNotNull(world, "Location has no world!");
        return world.isChunkGenerated(locToBlock(this.x) >> 4, locToBlock(this.z) >> 4);
    }

    @NotNull
    public Location set(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
        return this;
    }

    @NotNull
    @Contract(value = "_,_ -> this", mutates = "this")
    public Location setRotation(float yaw, float pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
        return this;
    }

    @NotNull
    @Contract(value = "_ -> this", mutates = "this")
    public Location setRotation(@NotNull Rotation rotation) {
        return this.setRotation(rotation.yaw(), rotation.pitch());
    }

    @NotNull
    public Location add(@NotNull Location base, double x, double y, double z) {
        return this.set(base.x + x, base.y + y, base.z + z);
    }

    @NotNull
    public Location subtract(@NotNull Location base, double x, double y, double z) {
        return this.set(base.x - x, base.y - y, base.z - z);
    }

    @NotNull
    public Location toBlockLocation() {
        Location blockLoc = this.clone();
        blockLoc.setX(this.getBlockX());
        blockLoc.setY(this.getBlockY());
        blockLoc.setZ(this.getBlockZ());
        return blockLoc;
    }

    @Deprecated(since = "1.18.1")
    public long toBlockKey() {
        return Block.getBlockKey(this.getBlockX(), this.getBlockY(), this.getBlockZ());
    }

    @NotNull
    public Location toCenterLocation() {
        Location centerLoc = this.clone();
        centerLoc.setX(this.getBlockX() + 0.5);
        centerLoc.setY(this.getBlockY() + 0.5);
        centerLoc.setZ(this.getBlockZ() + 0.5);
        return centerLoc;
    }

    @NotNull
    public Location toHighestLocation() {
        return this.toHighestLocation(HeightMap.WORLD_SURFACE);
    }

    @NotNull
    public Location toHighestLocation(@NotNull HeightMap heightMap) {
        Location ret = this.clone();
        ret.setY(this.getWorld().getHighestBlockYAt(this, heightMap));
        return ret;
    }

    public boolean createExplosion(float power) {
        return this.getWorld().createExplosion(this, power);
    }

    public boolean createExplosion(float power, boolean setFire) {
        return this.getWorld().createExplosion(this, power, setFire);
    }

    public boolean createExplosion(float power, boolean setFire, boolean breakBlocks) {
        return this.getWorld().createExplosion(this, power, setFire, breakBlocks);
    }

    public boolean createExplosion(@Nullable Entity source, float power) {
        return this.getWorld().createExplosion(source, this, power, true, true);
    }

    public boolean createExplosion(@Nullable Entity source, float power, boolean setFire) {
        return this.getWorld().createExplosion(source, this, power, setFire, true);
    }

    public boolean createExplosion(@Nullable Entity source, float power, boolean setFire, boolean breakBlocks) {
        return this.getWorld().createExplosion(source, this, power, setFire, breakBlocks);
    }

    @NotNull
    public Collection<Entity> getNearbyEntities(double x, double y, double z) {
        World world = this.getWorld();
        if (world == null) {
            throw new IllegalArgumentException("Location has no world");
        } else {
            return world.getNearbyEntities(this, x, y, z);
        }
    }

    @NotNull
    public Collection<LivingEntity> getNearbyLivingEntities(double radius) {
        return this.getNearbyEntitiesByType(LivingEntity.class, radius, radius, radius);
    }

    @NotNull
    public Collection<LivingEntity> getNearbyLivingEntities(double xzRadius, double yRadius) {
        return this.getNearbyEntitiesByType(LivingEntity.class, xzRadius, yRadius, xzRadius);
    }

    @NotNull
    public Collection<LivingEntity> getNearbyLivingEntities(double xRadius, double yRadius, double zRadius) {
        return this.getNearbyEntitiesByType(LivingEntity.class, xRadius, yRadius, zRadius);
    }

    @NotNull
    public Collection<LivingEntity> getNearbyLivingEntities(double radius, @Nullable Predicate<? super LivingEntity> predicate) {
        return this.getNearbyEntitiesByType(LivingEntity.class, radius, radius, radius, predicate);
    }

    @NotNull
    public Collection<LivingEntity> getNearbyLivingEntities(double xzRadius, double yRadius, @Nullable Predicate<? super LivingEntity> predicate) {
        return this.getNearbyEntitiesByType(LivingEntity.class, xzRadius, yRadius, xzRadius, predicate);
    }

    @NotNull
    public Collection<LivingEntity> getNearbyLivingEntities(double xRadius, double yRadius, double zRadius, @Nullable Predicate<? super LivingEntity> predicate) {
        return this.getNearbyEntitiesByType(LivingEntity.class, xRadius, yRadius, zRadius, predicate);
    }

    @NotNull
    public Collection<Player> getNearbyPlayers(double radius) {
        return this.getNearbyEntitiesByType(Player.class, radius, radius, radius);
    }

    @NotNull
    public Collection<Player> getNearbyPlayers(double xzRadius, double yRadius) {
        return this.getNearbyEntitiesByType(Player.class, xzRadius, yRadius, xzRadius);
    }

    @NotNull
    public Collection<Player> getNearbyPlayers(double xRadius, double yRadius, double zRadius) {
        return this.getNearbyEntitiesByType(Player.class, xRadius, yRadius, zRadius);
    }

    @NotNull
    public Collection<Player> getNearbyPlayers(double radius, @Nullable Predicate<? super Player> predicate) {
        return this.getNearbyEntitiesByType(Player.class, radius, radius, radius, predicate);
    }

    @NotNull
    public Collection<Player> getNearbyPlayers(double xzRadius, double yRadius, @Nullable Predicate<? super Player> predicate) {
        return this.getNearbyEntitiesByType(Player.class, xzRadius, yRadius, xzRadius, predicate);
    }

    @NotNull
    public Collection<Player> getNearbyPlayers(double xRadius, double yRadius, double zRadius, @Nullable Predicate<? super Player> predicate) {
        return this.getNearbyEntitiesByType(Player.class, xRadius, yRadius, zRadius, predicate);
    }

    @NotNull
    public <T extends Entity> Collection<T> getNearbyEntitiesByType(@Nullable Class<? extends T> clazz, double radius) {
        return this.getNearbyEntitiesByType(clazz, radius, radius, radius, null);
    }

    @NotNull
    public <T extends Entity> Collection<T> getNearbyEntitiesByType(@Nullable Class<? extends T> clazz, double xzRadius, double yRadius) {
        return this.getNearbyEntitiesByType(clazz, xzRadius, yRadius, xzRadius, null);
    }

    @NotNull
    public <T extends Entity> Collection<T> getNearbyEntitiesByType(@Nullable Class<? extends T> clazz, double xRadius, double yRadius, double zRadius) {
        return this.getNearbyEntitiesByType(clazz, xRadius, yRadius, zRadius, null);
    }

    @NotNull
    public <T extends Entity> Collection<T> getNearbyEntitiesByType(@Nullable Class<? extends T> clazz, double radius, @Nullable Predicate<? super T> predicate) {
        return this.getNearbyEntitiesByType(clazz, radius, radius, radius, predicate);
    }

    @NotNull
    public <T extends Entity> Collection<T> getNearbyEntitiesByType(
        @Nullable Class<? extends T> clazz, double xzRadius, double yRadius, @Nullable Predicate<? super T> predicate
    ) {
        return this.getNearbyEntitiesByType(clazz, xzRadius, yRadius, xzRadius, predicate);
    }

    @NotNull
    public <T extends Entity> Collection<T> getNearbyEntitiesByType(
        @Nullable Class<? extends T> clazz, double xRadius, double yRadius, double zRadius, @Nullable Predicate<? super T> predicate
    ) {
        World world = this.getWorld();
        if (world == null) {
            throw new IllegalArgumentException("Location has no world");
        } else {
            return world.getNearbyEntitiesByType(clazz, this, xRadius, yRadius, zRadius, predicate);
        }
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        } else if (this.getClass() != obj.getClass()) {
            return false;
        } else {
            Location other = (Location)obj;
            World world = this.world == null ? null : this.world.get();
            World otherWorld = other.world == null ? null : other.world.get();
            if (world == otherWorld || world != null && world.equals(otherWorld)) {
                if (Double.doubleToLongBits(this.x) != Double.doubleToLongBits(other.x)) {
                    return false;
                } else if (Double.doubleToLongBits(this.y) != Double.doubleToLongBits(other.y)) {
                    return false;
                } else if (Double.doubleToLongBits(this.z) != Double.doubleToLongBits(other.z)) {
                    return false;
                } else {
                    return Float.floatToIntBits(this.pitch) != Float.floatToIntBits(other.pitch)
                        ? false
                        : Float.floatToIntBits(this.yaw) == Float.floatToIntBits(other.yaw);
                }
            } else {
                return false;
            }
        }
    }

    @Override
    public int hashCode() {
        int hash = 3;
        World world = this.world == null ? null : this.world.get();
        hash = 19 * hash + (world != null ? world.hashCode() : 0);
        hash = 19 * hash + (int)(Double.doubleToLongBits(this.x) ^ Double.doubleToLongBits(this.x) >>> 32);
        hash = 19 * hash + (int)(Double.doubleToLongBits(this.y) ^ Double.doubleToLongBits(this.y) >>> 32);
        hash = 19 * hash + (int)(Double.doubleToLongBits(this.z) ^ Double.doubleToLongBits(this.z) >>> 32);
        hash = 19 * hash + Float.floatToIntBits(this.pitch);
        return 19 * hash + Float.floatToIntBits(this.yaw);
    }

    @Override
    public String toString() {
        World world = this.world == null ? null : this.world.get();
        return "Location{world=" + world + ",x=" + this.x + ",y=" + this.y + ",z=" + this.z + ",pitch=" + this.pitch + ",yaw=" + this.yaw + "}";
    }

    @NotNull
    @Override
    public Vector toVector() {
        return new Vector(this.x, this.y, this.z);
    }

    @NotNull
    public Location clone() {
        try {
            return (Location)super.clone();
        } catch (CloneNotSupportedException var2) {
            throw new Error(var2);
        }
    }

    public void checkFinite() throws IllegalArgumentException {
        NumberConversions.checkFinite(this.x, "x not finite");
        NumberConversions.checkFinite(this.y, "y not finite");
        NumberConversions.checkFinite(this.z, "z not finite");
        NumberConversions.checkFinite(this.pitch, "pitch not finite");
        NumberConversions.checkFinite(this.yaw, "yaw not finite");
    }

    public static int locToBlock(double loc) {
        return NumberConversions.floor(loc);
    }

    @NotNull
    @Override
    public Map<String, Object> serialize() {
        Map<String, Object> data = new HashMap<>();
        if (this.world != null) {
            data.put("world", this.getWorld().getName());
        }

        data.put("x", this.x);
        data.put("y", this.y);
        data.put("z", this.z);
        data.put("yaw", this.yaw);
        data.put("pitch", this.pitch);
        return data;
    }

    @NotNull
    public static Location deserialize(@NotNull Map<String, Object> args) {
        World world = null;
        if (args.containsKey("world")) {
            world = Bukkit.getWorld((String)args.get("world"));
            if (world == null) {
                throw new IllegalArgumentException("unknown world");
            }
        }

        return new Location(
            world,
            NumberConversions.toDouble(args.get("x")),
            NumberConversions.toDouble(args.get("y")),
            NumberConversions.toDouble(args.get("z")),
            NumberConversions.toFloat(args.get("yaw")),
            NumberConversions.toFloat(args.get("pitch"))
        );
    }

    public static float normalizeYaw(float yaw) {
        yaw %= 360.0F;
        if (yaw >= 180.0F) {
            yaw -= 360.0F;
        } else if (yaw < -180.0F) {
            yaw += 360.0F;
        }

        return yaw;
    }

    public static float normalizePitch(float pitch) {
        if (pitch > 90.0F) {
            pitch = 90.0F;
        } else if (pitch < -90.0F) {
            pitch = -90.0F;
        }

        return pitch;
    }

    @Override
    public double x() {
        return this.getX();
    }

    @Override
    public double y() {
        return this.getY();
    }

    @Override
    public double z() {
        return this.getZ();
    }

    @Override
    public boolean isFinite() {
        return FinePosition.super.isFinite() && Float.isFinite(this.getYaw()) && Float.isFinite(this.getPitch());
    }

    @NotNull
    @Override
    public Location toLocation(@NotNull World world) {
        return new Location(world, this.x(), this.y(), this.z(), this.getYaw(), this.getPitch());
    }
}
