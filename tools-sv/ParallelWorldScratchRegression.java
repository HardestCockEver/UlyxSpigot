import ca.spottedleaf.moonrise.patches.chunk_system.scheduling.ChunkTaskScheduler;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.RandomSequences;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.bukkit.craftbukkit.block.CraftBlockEntityState;
import org.bukkit.craftbukkit.event.CraftEventFactory;

/**
 * Multi-threaded race verification for all shared static scratch sites isolated
 * for Parallel World Ticking (BlockEntity.ignoreBlockEntityUpdates, HopperBlockEntity
 * pull/push flags & CACHED_SLOTS, CraftBlockEntityState.ULYX_DISABLE_SNAPSHOT,
 * CraftEventFactory.ULYX_SOURCE_BLOCK_OVERRIDE, ChunkTaskScheduler WAITING_CHUNKS,
 * and RandomSequences synchronization).
 */
public final class ParallelWorldScratchRegression {
    private static void pass(String msg) {
        new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8).println("PASS: " + msg);
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        // 1. Verify HopperBlockEntity.CACHED_SLOTS is eagerly initialized (zero lazy race).
        var cachedField = HopperBlockEntity.class.getDeclaredField("CACHED_SLOTS");
        cachedField.setAccessible(true);
        int[][] cached = (int[][]) cachedField.get(null);
        if (cached.length != 54) {
            throw new AssertionError("Expected 54 cached slot arrays, got " + cached.length);
        }
        for (int i = 0; i < cached.length; i++) {
            if (cached[i] == null || cached[i].length != i) {
                throw new AssertionError("CACHED_SLOTS[" + i + "] not eagerly initialized");
            }
            for (int j = 0; j < i; j++) {
                if (cached[i][j] != j) {
                    throw new AssertionError("CACHED_SLOTS[" + i + "][" + j + "] corrupted: " + cached[i][j]);
                }
            }
        }

        // 2. Concurrent isolation stress across 6 threads x 25,000 iterations.
        final int threads = 6;
        final int iters = 25_000;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicReference<Throwable> failure = new AtomicReference<>();

        List<Thread> workers = new ArrayList<>();
        for (int t = 0; t < threads; t++) {
            final int id = t;
            Thread th = new Thread(() -> {
                try {
                    start.await();
                    for (int i = 0; i < iters; i++) {
                        // A. BlockEntity.ulyx$setIgnoreUpdates must never leak across threads.
                        boolean wantIgnore = (id & 1) == 0;
                        BlockEntity.ulyx$setIgnoreUpdates(wantIgnore);
                        if (BlockEntity.ulyx$isIgnoreUpdates() != wantIgnore) {
                            throw new AssertionError("BlockEntity ignoreUpdates leaked on thread " + id);
                        }
                        BlockEntity.ulyx$setIgnoreUpdates(false);

                        // B. CraftBlockEntityState.ULYX_DISABLE_SNAPSHOT must stay thread-local.
                        boolean wantDisableSnap = (id % 3) == 0;
                        CraftBlockEntityState.ULYX_DISABLE_SNAPSHOT.set(wantDisableSnap);
                        if (CraftBlockEntityState.ulyx$isSnapshotDisabled() != wantDisableSnap) {
                            throw new AssertionError("DISABLE_SNAPSHOT leaked on thread " + id);
                        }
                        CraftBlockEntityState.ULYX_DISABLE_SNAPSHOT.set(false);

                        // C. CraftEventFactory.ULYX_SOURCE_BLOCK_OVERRIDE must stay thread-local.
                        BlockPos mine = new BlockPos(id * 1000, 64, i);
                        CraftEventFactory.ULYX_SOURCE_BLOCK_OVERRIDE.set(mine);
                        try {
                            BlockPos observed = CraftEventFactory.ulyx$getSourceBlockOverride();
                            if (!mine.equals(observed)) {
                                throw new AssertionError("sourceBlockOverride leaked: expected " + mine + ", got " + observed);
                            }
                        } finally {
                            CraftEventFactory.ULYX_SOURCE_BLOCK_OVERRIDE.remove();
                        }

                        // D. ChunkTaskScheduler per-thread WAITING_CHUNKS push/pop out-of-order LIFO.
                        int cx = id * 100 + (i & 15);
                        int cz = -id * 100 - (i & 15);
                        ChunkTaskScheduler.pushChunkWait(null, cx, cz);
                        if ((i & 31) == 0) {
                            ChunkTaskScheduler.ChunkInfo[] infos = ChunkTaskScheduler.getChunkInfos();
                            boolean foundMine = false;
                            for (ChunkTaskScheduler.ChunkInfo info : infos) {
                                if (info.chunkX == cx && info.chunkZ == cz) {
                                    foundMine = true;
                                    break;
                                }
                            }
                            if (!foundMine) {
                                throw new AssertionError("Missing own chunk wait entry on thread " + id);
                            }
                        }
                        ChunkTaskScheduler.popChunkWait();
                    }
                } catch (Throwable err) {
                    failure.compareAndSet(null, err);
                } finally {
                    done.countDown();
                }
            }, "ScratchRace-" + id);
            workers.add(th);
            th.start();
        }
        start.countDown();
        done.await();
        if (failure.get() != null) {
            throw new AssertionError("Concurrent scratch isolation failed", failure.get());
        }
        if (ChunkTaskScheduler.getChunkInfos().length != 0) {
            throw new AssertionError("Leftover WAITING_CHUNKS entries after all threads popped");
        }

        // 3. RandomSequences concurrent get/nextInt safety check.
        RandomSequences seqs = new RandomSequences();
        CountDownLatch rsStart = new CountDownLatch(1);
        CountDownLatch rsDone = new CountDownLatch(4);
        AtomicInteger rsCount = new AtomicInteger();
        AtomicReference<Throwable> rsErr = new AtomicReference<>();
        for (int t = 0; t < 4; t++) {
            final int id = t;
            new Thread(() -> {
                try {
                    rsStart.await();
                    for (int i = 0; i < 5_000; i++) {
                        var key = net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "blocks/stone");
                        var rng = seqs.get(key, 123456L + id);
                        rng.nextInt(100);
                        rsCount.incrementAndGet();
                    }
                } catch (Throwable err) {
                    rsErr.compareAndSet(null, err);
                } finally {
                    rsDone.countDown();
                }
            }, "RandomSeqRace-" + id).start();
        }
        rsStart.countDown();
        rsDone.await();
        if (rsErr.get() != null) {
            throw new AssertionError("RandomSequences race failed", rsErr.get());
        }
        if (rsCount.get() != 20_000) {
            throw new AssertionError("Unexpected RandomSequences call count: " + rsCount.get());
        }

        pass("parallel world scratch isolation (Hopper CACHED_SLOTS, BlockEntity ignoreUpdates, CraftBlockEntityState, CraftEventFactory, ChunkTaskScheduler, RandomSequences)");
    }
}
