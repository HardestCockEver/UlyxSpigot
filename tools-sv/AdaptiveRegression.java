package org.ulyxspigot.ulyxspigot;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData.DataValue;
import net.minecraft.server.Bootstrap;
import org.ulyxspigot.ulyxspigot.network.MetadataWindow;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncMobSpawning;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncTracker;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.core.BlockPos;

public final class AdaptiveRegression {
    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        checkMobSnapshots();
        checkTrackerSnapshots();
        var a = new MetadataWindow();
        var b = new MetadataWindow();
        var flags = new DataValue<>(0, EntityDataSerializers.BYTE, (byte) 1);
        var update = new ClientboundSetEntityDataPacket(3, List.of(flags));
        check(!a.duplicate(update, 1, true));
        check(a.duplicate(new ClientboundSetEntityDataPacket(3, List.of(flags)), 1, true));
        check(!b.duplicate(update, 1, true));
        check(!a.duplicate(update, 2, true));
        check(!a.duplicate(new ClientboundSetEntityDataPacket(4, List.of(flags)), 2, true));
        check(!a.duplicate(update, 2, true));
        check(!a.duplicate(update, 2, false));
        check(!a.duplicate(update, 2, true));
        var changed = new ClientboundSetEntityDataPacket(3, List.of(new DataValue<>(0, EntityDataSerializers.BYTE, (byte) 2)));
        check(!a.duplicate(changed, 2, true));
        check(!a.duplicate(update, 2, true));
        var unsupported = new ClientboundSetEntityDataPacket(3, List.of(new DataValue<>(7, EntityDataSerializers.INT, 5)));
        check(!a.duplicate(unsupported, 2, true) && !a.duplicate(unsupported, 2, true));
        check(!a.duplicate(update, 2, true));
        check(!a.duplicate(new net.minecraft.network.protocol.common.ClientboundKeepAlivePacket(2L), 2, true));
        check(!a.duplicate(update, 2, true));
        var booleanFlag = new DataValue<>(3, EntityDataSerializers.BOOLEAN, true);
        check(!a.duplicate(new ClientboundSetEntityDataPacket(3, List.of(flags, booleanFlag)), 2, true));
        check(!a.duplicate(update, 2, true));
        var boolUpdate = new ClientboundSetEntityDataPacket(3, List.of(booleanFlag));
        check(!a.duplicate(boolUpdate, 2, true));
        check(a.duplicate(new ClientboundSetEntityDataPacket(3, List.of(booleanFlag)), 2, true));
        check(!a.duplicate(new ClientboundSetEntityDataPacket(3, List.of(new DataValue<>(3, EntityDataSerializers.BYTE, (byte) 1))), 2, true));
        check(!a.duplicate(boolUpdate, 2, true));
        int far = 0, moving = 0, busy = 0, overloaded = 0;
        for (int i = 0; i < 120; i++) {
            check(AdaptiveWork.trackingSlot(i, 900, 0));
            check(AdaptiveWork.trackingSlot(i, 4096, 0.1));
            if (AdaptiveWork.trackingSlot(i, 4096, 0)) far++;
            if (AdaptiveWork.trackingSlot(i, 4096, 0.005)) moving++;
            check(!AdaptiveWork.deferPhase(2 * i, 44_999_999L));
            if (!AdaptiveWork.deferPhase(2 * i, 46_000_000L)) busy++;
            if (!AdaptiveWork.deferPhase(2 * i, 55_000_000L)) overloaded++;
        }
        check(far == 40 && moving == 60 && busy == 60 && overloaded == 30);
        int queue = 1000;
        for (int ticks = 0; queue > 0; ticks++) {
            int allowed = AdaptiveWork.chunkLimit(queue);
            check(allowed > 0 && allowed <= 8 && ticks < 200);
            queue -= Math.min(allowed, queue);
        }
        new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8)
            .println("PASS: viewer and tick isolation, metadata changes, movement cadence, AI load and queue progress");
    }

    private static void checkTrackerSnapshots() {
        var policy = new UlyxAsyncTracker.Admission();
        check(!policy.allow(100, 100));
        UlyxAsyncTracker.reconfigure(true);
        try {
            check(!policy.allow(100, 1) && policy.allow(75, 75));
            policy.record(10, 100);
            for (int i = 0; i < 20; i++) check(!policy.allow(100, 100));
            check(policy.allow(100, 100));
            policy.record(99, 100);
            check(policy.allow(100, 100));
            var captures = new java.util.concurrent.atomic.AtomicInteger();
            java.util.function.Function<String, UlyxAsyncTracker.PlayerSnapshot> capture =
                key -> new UlyxAsyncTracker.PlayerSnapshot(captures.incrementAndGet(), 0, 0, 3);
            var pass = new UlyxAsyncTracker.Viewers<>(2, capture);
            String a = new String("viewer"), b = new String("viewer");
            var first = List.of(pass.get(a), pass.get(b));
            var second = List.of(pass.get(b), pass.get(a));
            check(first.get(0) == second.get(1) && first.get(0) != second.get(0) && captures.get() == 2);
            check(new UlyxAsyncTracker.Viewers<>(2, capture).get(a) != first.get(0));
            var viewers = new java.util.ArrayList<UlyxAsyncTracker.PlayerSnapshot>();
            viewers.add(new UlyxAsyncTracker.PlayerSnapshot(32, 3, 0, 2));
            viewers.add(new UlyxAsyncTracker.PlayerSnapshot(32, 4, 0, 2));
            var snapshot = new UlyxAsyncTracker.RangeSnapshot(0, 0, 0, 0, 48, 3, viewers);
            viewers.clear();
            var batch = UlyxAsyncTracker.submit(1, List.of(snapshot));
            check(batch != null);
            long start = System.nanoTime();
            while (batch.get(0) == null && System.nanoTime() - start < 2_000_000_000L) {
                java.util.concurrent.locks.LockSupport.parkNanos(100_000L);
            }
            var result = batch.consume(0);
            check(batch.readyPairs() == 2 && batch.totalPairs() == 2);
            check(result != null);
            check(result.getIfCurrent(2, 0, 0, 0, 32, 3, 0, 48, 2, 3) == null);
            check(result.getIfCurrent(0, 100, 0, 0, 32, 3, 0, 48, 2, 3) == null);
            check(result.getIfCurrent(0, 0, 0, 0, 32, 4, 0, 48, 2, 3) == null);
            check(Boolean.TRUE.equals(result.getIfCurrent(0, 0, 0, 0, 32, 3, 0, 48, 2, 3)));
            check(Boolean.FALSE.equals(result.getIfCurrent(1, 0, 0, 0, 32, 4, 0, 48, 2, 3)));
            check(result.getIfCurrent(0, 0, 0, 0, 33, 3, 0, 48, 2, 3) == null);
            check(result.getIfCurrent(0, 0, 0, 0, 32, 3, 0, 48, 1, 3) == null);
            check(result.getIfCurrent(0, 0, 0, 0, 32, 3, 0, 48, 2, 2) == null);
        } finally {
            UlyxAsyncTracker.shutdown();
        }
        new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8)
            .println("PASS: async tracker snapshot, vertical limit, movement and view changes");
    }

    private static void checkMobSnapshots() {
        var mobs = new java.util.ArrayList<UlyxAsyncMobSpawning.MobSnapshot>();
        for (int i = 0; i < 1024; i++) {
            mobs.add(new UlyxAsyncMobSpawning.MobSnapshot(i % 4 == 0 ? MobCategory.CREATURE : MobCategory.MONSTER,
                i + 1, 0, 0, i == 0 ? 3.0 : 0.0));
        }
        var owner = Thread.currentThread();
        try {
            for (boolean enabled : new boolean[]{false, true}) {
                UlyxAsyncMobSpawning.reconfigure(enabled);
                for (int round = 0; round < 50; round++) {
                    int[] updates = {0};
                    var snapshot = new java.util.ArrayList<>(mobs);
                    var result = UlyxAsyncMobSpawning.calculate(snapshot, () -> {
                        check(Thread.currentThread() == owner);
                        updates[0]++;
                        snapshot.clear();
                    });
                    check(updates[0] == 1 && result.categoryCounts().getInt(MobCategory.CREATURE) == 256);
                    check(result.categoryCounts().getInt(MobCategory.MONSTER) == 768);
                    check(result.potential().getPotentialEnergyChange(BlockPos.ZERO, 2.0) == 6.0);
                }
            }
        } finally {
            UlyxAsyncMobSpawning.shutdown();
        }
        new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8)
            .println("PASS: same-tick mob caps, immutable snapshots, spawn charges and owner-thread updates");
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
}
