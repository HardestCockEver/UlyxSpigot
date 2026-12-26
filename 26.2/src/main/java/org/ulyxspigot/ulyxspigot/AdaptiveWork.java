package org.ulyxspigot.ulyxspigot;

import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.TamableAnimal;

public final class AdaptiveWork {
    private AdaptiveWork() {}

    private static boolean idle(Entity entity) {
        return entity instanceof Animal animal && !(animal instanceof TamableAnimal)
            && animal.isAlive() && !animal.isBaby() && !animal.isInLove() && !animal.isLeashed()
            && !animal.isPassenger() && !animal.isVehicle() && animal.getTarget() == null
            && animal.hurtTime == 0 && !animal.isOnFire() && animal.onGround();
    }

    public static boolean trackingDue(Entity entity, Set<ServerPlayerConnection> viewers, int tick, int interval) {
        // Relative moves share a single position baseline: never drop a delta for one viewer.
        if (!UlyxConfig.adaptiveTracking || tick % 60 == 0 || viewers.isEmpty() || viewers.size() > 8
            || interval > 5 || interval < 1 || !idle(entity)) return true;
        double speed = entity.getDeltaMovement().horizontalDistanceSqr();
        if (speed >= 0.01) return true;
        double nearest = Double.MAX_VALUE;
        for (ServerPlayerConnection viewer : viewers) {
            nearest = Math.min(nearest, entity.distanceToSqr(viewer.getPlayer()));
            if (nearest < 32 * 32) return true;
        }
        return trackingSlot(tick / interval, nearest, speed);
    }

    static boolean trackingSlot(int slot, double distanceSquared, double speedSquared) {
        if (distanceSquared < 32 * 32 || speedSquared >= 0.01) return true;
        int divisor = distanceSquared >= 48 * 48 && speedSquared < 0.0004 ? 3 : 2;
        return slot % divisor == 0;
    }

    public static boolean deferGoalSearch(Entity entity, int phase) {
        if (!UlyxConfig.adaptiveMobAI || entity.tickCount < 20 || !(entity.level() instanceof ServerLevel level)
            || !deferPhase(phase, level.getServer().getAverageTickTimeNanos()) || !idle(entity)
            || entity.getDeltaMovement().horizontalDistanceSqr() >= 0.01 || !UlyxDab.dabEnabled(entity.getType())) return false;
        return !level.hasNearbyAlivePlayer(entity.getX(), entity.getY(), entity.getZ(), 24.0);
    }

    static boolean deferPhase(int phase, long averageNanos) {
        if (averageNanos < 45_000_000L) return false;
        // Nested periods preserve a full search every eight ticks even when load fluctuates.
        return phase % (averageNanos < 50_000_000L ? 4 : 8) != 0;
    }

    public static int chunkLimit(int queued) {
        return queued >= 64 ? 8 : queued >= 16 ? 4 : 2;
    }
}
