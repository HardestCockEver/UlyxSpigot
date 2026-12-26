package net.minecraft.server.level;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;
import org.ulyxspigot.ulyxspigot.UlyxConfig.ParticlePolicy;

/** Run on the rebuilt server classpath with its normal runtime libraries. */
public final class WorldTickRegression {
    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var standard = new ParticlePolicy(false, false, 24);
        var reduced = new ParticlePolicy(true, true, 24);
        if (standard.range("smoke", false, false) != 32 || reduced.range("smoke", false, false) != 24
            || reduced.range("smoke", true, false) != 512 || reduced.range("smoke", false, true) != 32
            || reduced.range("crit", false, false) != 32 || reduced.range("damage_indicator", false, false) != 32) {
            throw new AssertionError("incorrect particle radius");
        }
        var random = new java.util.Random(9724L);
        for (int radius : new int[]{4, 24, 32, 512}) {
            for (int i = 0; i < 5000; i++) {
                BlockPos player = new BlockPos(random.nextInt(60000000)-30000000, 64, -321);
                double x = player.getX() + 0.5 + (i % 3 == 0 ? radius : random.nextDouble(-radius, radius));
                double z = player.getZ() + 0.5 + (i % 3 == 0 ? 0 : random.nextDouble(-radius, radius));
                boolean original = player.closerToCenterThan(new net.minecraft.world.phys.Vec3(x, 64.5, z), radius);
                if (ParticlePolicy.inRange(player, x, 64.5, z, radius) != original) throw new AssertionError("distance mismatch");
            }
        }
        new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8)
            .println("PASS: 20000 Paper distance comparisons, forced and ambient range policies");
        int cap = ServerLevel.ulyxNextTickBudget(4, 40_000_000L, 5_000_000L);
        if (cap != 1 || ServerLevel.ulyxNextTickBudget(1, 100_000_000L, 5_000_000L) < 1
            || ServerLevel.ulyxNextTickBudget(4, 1_000_000L, 5_000_000L) <= cap) {
            throw new AssertionError("limiter must reduce load, allow progress and recover");
        }

        var ticks = new LevelTicks<String>(chunk -> true);
        ticks.addContainer(new ChunkPos(0, 0), new LevelChunkTicks<>());
        ticks.schedule(new ScheduledTick<>("normal", new BlockPos(1, 64, 1), 1L, TickPriority.NORMAL, 0L));
        ticks.schedule(new ScheduledTick<>("high", new BlockPos(2, 64, 1), 1L, TickPriority.HIGH, 1L));
        ticks.schedule(new ScheduledTick<>("later", new BlockPos(3, 64, 1), 8L, 2L));
        List<String> executed = new ArrayList<>();
        for (int i = 1; i <= 9; i++) {
            final int time = i;
            if (!ServerLevel.ulyxTickDue(time, 1)) throw new AssertionError("default cadence");
            if (ServerLevel.ulyxTickDue(time, 3)) {
                ticks.tick(time, cap, (pos, type) -> executed.add(time + ":" + type));
            }
            if (ticks.count() + executed.size() != 3) throw new AssertionError("lost work at " + time);
        }
        if (!executed.equals(List.of("3:high", "6:normal", "9:later"))) throw new AssertionError(executed);
        new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8)
            .println("PASS: scheduled tick retention, priorities, due times, limiter recovery");
    }
}
