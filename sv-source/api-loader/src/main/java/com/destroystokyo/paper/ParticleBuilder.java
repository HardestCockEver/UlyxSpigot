package com.destroystokyo.paper;

import com.google.common.base.Preconditions;
import com.google.common.collect.Lists;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.Collection;
import java.util.List;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.NumberConversions;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class ParticleBuilder implements Cloneable {
    private Particle particle;
    private @Nullable List<Player> receivers;
    private @Nullable Player source;
    private @Nullable Location location;
    private int count = 1;
    private double offsetX = 0.0;
    private double offsetY = 0.0;
    private double offsetZ = 0.0;
    private double extra = 1.0;
    private @Nullable Object data;
    private boolean force = true;

    public ParticleBuilder(Particle particle) {
        this.particle = particle;
    }

    public ParticleBuilder spawn() {
        if (this.location == null) {
            throw new IllegalStateException("Please specify location for this particle");
        } else {
            this.location
                .getWorld()
                .spawnParticle(
                    this.particle,
                    this.receivers,
                    this.source,
                    this.location.getX(),
                    this.location.getY(),
                    this.location.getZ(),
                    this.count,
                    this.offsetX,
                    this.offsetY,
                    this.offsetZ,
                    this.extra,
                    this.data,
                    this.force
                );
            return this;
        }
    }

    public Particle particle() {
        return this.particle;
    }

    public ParticleBuilder particle(Particle particle) {
        this.particle = particle;
        return this;
    }

    public @Nullable List<Player> receivers() {
        return this.receivers;
    }

    public boolean hasReceivers() {
        return this.receivers == null && this.location != null && !this.location.getWorld().getPlayers().isEmpty()
            || this.receivers != null && !this.receivers.isEmpty();
    }

    public ParticleBuilder allPlayers() {
        this.receivers = null;
        return this;
    }

    public ParticleBuilder receivers(@Nullable List<Player> receivers) {
        this.receivers = receivers != null ? Lists.newArrayList(receivers) : null;
        return this;
    }

    public ParticleBuilder receivers(@Nullable Collection<Player> receivers) {
        this.receivers = receivers != null ? Lists.newArrayList(receivers) : null;
        return this;
    }

    public ParticleBuilder receivers(Player @Nullable ... receivers) {
        this.receivers = receivers != null ? Lists.newArrayList(receivers) : null;
        return this;
    }

    public ParticleBuilder receivers(int radius) {
        return this.receivers(radius, radius);
    }

    public ParticleBuilder receivers(int radius, boolean byDistance) {
        if (!byDistance) {
            return this.receivers(radius, radius, radius);
        } else if (this.location == null) {
            throw new IllegalStateException("Please set location first");
        } else {
            this.receivers = Lists.newArrayList();

            for (Player nearbyPlayer : this.location.getWorld().getNearbyPlayers(this.location, radius, radius, radius)) {
                Location loc = nearbyPlayer.getLocation();
                double x = NumberConversions.square(this.location.getX() - loc.getX());
                double y = NumberConversions.square(this.location.getY() - loc.getY());
                double z = NumberConversions.square(this.location.getZ() - loc.getZ());
                if (!(Math.sqrt(x + y + z) > radius)) {
                    this.receivers.add(nearbyPlayer);
                }
            }

            return this;
        }
    }

    public ParticleBuilder receivers(int xzRadius, int yRadius) {
        return this.receivers(xzRadius, yRadius, xzRadius);
    }

    public ParticleBuilder receivers(int xzRadius, int yRadius, boolean byDistance) {
        if (!byDistance) {
            return this.receivers(xzRadius, yRadius, xzRadius);
        } else if (this.location == null) {
            throw new IllegalStateException("Please set location first");
        } else {
            this.receivers = Lists.newArrayList();

            for (Player nearbyPlayer : this.location.getWorld().getNearbyPlayers(this.location, xzRadius, yRadius, xzRadius)) {
                Location loc = nearbyPlayer.getLocation();
                if (!(Math.abs(loc.getY() - this.location.getY()) > yRadius)) {
                    double x = NumberConversions.square(this.location.getX() - loc.getX());
                    double z = NumberConversions.square(this.location.getZ() - loc.getZ());
                    if (!(x + z > NumberConversions.square(xzRadius))) {
                        this.receivers.add(nearbyPlayer);
                    }
                }
            }

            return this;
        }
    }

    public ParticleBuilder receivers(int xRadius, int yRadius, int zRadius) {
        if (this.location == null) {
            throw new IllegalStateException("Please set location first");
        } else {
            return this.receivers(this.location.getWorld().getNearbyPlayers(this.location, xRadius, yRadius, zRadius));
        }
    }

    public @Nullable Player source() {
        return this.source;
    }

    public ParticleBuilder source(@Nullable Player source) {
        this.source = source;
        return this;
    }

    public @Nullable Location location() {
        return this.location;
    }

    public ParticleBuilder location(Location location) {
        this.location = location.clone();
        return this;
    }

    public ParticleBuilder location(World world, double x, double y, double z) {
        this.location = new Location(world, x, y, z);
        return this;
    }

    public int count() {
        return this.count;
    }

    public ParticleBuilder count(int count) {
        this.count = count;
        return this;
    }

    public double offsetX() {
        return this.offsetX;
    }

    public double offsetY() {
        return this.offsetY;
    }

    public double offsetZ() {
        return this.offsetZ;
    }

    public ParticleBuilder offset(double offsetX, double offsetY, double offsetZ) {
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.offsetZ = offsetZ;
        return this;
    }

    public double extra() {
        return this.extra;
    }

    public ParticleBuilder extra(double extra) {
        this.extra = extra;
        return this;
    }

    public <T> @Nullable T data() {
        return (T)this.data;
    }

    public <T> ParticleBuilder data(@Nullable T data) {
        this.data = data;
        return this;
    }

    public boolean force() {
        return this.force;
    }

    public ParticleBuilder force(boolean force) {
        this.force = force;
        return this;
    }

    public ParticleBuilder color(@Nullable Color color) {
        return this.particle.getDataType() == Color.class ? this.data(color) : this.color(color, 1.0F);
    }

    public ParticleBuilder color(@Nullable Color color, float value) {
        if (this.particle.getDataType() != Particle.DustOptions.class && this.particle.getDataType() != Particle.Spell.class && color != null) {
            throw new IllegalStateException("The combination of Color and float value cannot be set on this particle type.");
        } else if (color == null) {
            return !(this.data instanceof Particle.DustOptions) && !(this.data instanceof Particle.Spell) ? this : this.data(null);
        } else {
            return this.particle.getDataType() == Particle.DustOptions.class
                ? this.data(new Particle.DustOptions(color, value))
                : this.data(new Particle.Spell(color, value));
        }
    }

    public ParticleBuilder color(int r, int g, int b) {
        return this.color(Color.fromRGB(r, g, b));
    }

    public ParticleBuilder color(int color) {
        int alpha = color >> 24 & 0xFF;
        return alpha == 0 ? this.color(Color.fromRGB(color)) : this.color(Color.fromARGB(color));
    }

    public ParticleBuilder color(int a, int r, int g, int b) {
        return this.color(Color.fromARGB(a, r, g, b));
    }

    public ParticleBuilder colorTransition(Color fromColor, Color toColor) {
        return this.colorTransition(fromColor, toColor, 1.0F);
    }

    public ParticleBuilder colorTransition(int fromRed, int fromGreen, int fromBlue, int toRed, int toGreen, int toBlue) {
        return this.colorTransition(Color.fromRGB(fromRed, fromGreen, fromBlue), Color.fromRGB(toRed, toGreen, toBlue));
    }

    public ParticleBuilder colorTransition(int fromRgb, int toRgb) {
        return this.colorTransition(Color.fromRGB(fromRgb), Color.fromRGB(toRgb));
    }

    public ParticleBuilder colorTransition(Color fromColor, Color toColor, float size) {
        Preconditions.checkArgument(fromColor != null, "Cannot define color transition with null fromColor.");
        Preconditions.checkArgument(toColor != null, "Cannot define color transition with null toColor.");
        Preconditions.checkArgument(this.particle() == Particle.DUST_COLOR_TRANSITION, "Can only define a color transition on particle DUST_COLOR_TRANSITION.");
        return this.data(new Particle.DustTransition(fromColor, toColor, size));
    }

    public ParticleBuilder clone() {
        try {
            ParticleBuilder builder = (ParticleBuilder)super.clone();
            if (this.location != null) {
                builder.location = this.location.clone();
            }

            if (this.receivers != null) {
                builder.receivers = new ObjectArrayList(this.receivers);
            }

            return builder;
        } catch (CloneNotSupportedException var2) {
            throw new AssertionError();
        }
    }
}
