import ca.spottedleaf.moonrise.common.util.TickThread;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.async.CrossWorldBarrierQueue;
import org.ulyxspigot.ulyxspigot.async.UlyxParallelWorldTicker;
import org.ulyxspigot.ulyxspigot.async.UlyxWorldTickThread;
import sun.misc.Unsafe;

/**
 * Verifies Dynamic Per-Tick World Lease ownership guards, deterministic
 * CrossWorldBarrierQueue ordering and loadGeneration purging, fatal-exception
 * wakeup, shutdown idempotency, and shipped default-off config values.
 */
public final class WorldOwnershipGuardRegression {
    private static final Unsafe UNSAFE;

    static {
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            UNSAFE = (Unsafe) f.get(null);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static void pass(String msg) {
        new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8).println("PASS: " + msg);
    }

    private static ServerLevel allocateMockLevel(long loadGen, Thread owner) throws Exception {
        ServerLevel level = (ServerLevel) UNSAFE.allocateInstance(ServerLevel.class);
        Field gen = ServerLevel.class.getDeclaredField("ulyx$loadGeneration");
        gen.setAccessible(true);
        gen.setLong(level, loadGen);
        Field own = ServerLevel.class.getDeclaredField("ulyx$owningThread");
        own.setAccessible(true);
        own.set(level, owner);
        Field out = ServerLevel.class.getDeclaredField("ulyx$barrierOutbox");
        out.setAccessible(true);
        out.set(level, new CrossWorldBarrierQueue.WorldOutbox());
        return level;
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        // 1. Default config must keep experimental.parallel-world-ticking.enabled = false.
        if (UlyxConfig.isParallelWorldTickingEnabled()) {
            throw new AssertionError("experimental.parallel-world-ticking.enabled must default to false");
        }
        if (UlyxConfig.getParallelWorldTickingMinActiveWorlds() < 2) {
            throw new AssertionError("min-active-worlds must default to >= 2");
        }

        // 2. Dynamic lease ownership: worker A owns worldA only, worker B owns worldB only.
        Thread coordinator = Thread.currentThread();
        ServerLevel worldA = allocateMockLevel(10L, coordinator);
        ServerLevel worldB = allocateMockLevel(20L, coordinator);
        CountDownLatch leased = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);
        AtomicReference<Throwable> leaseErr = new AtomicReference<>();

        UlyxWorldTickThread workerA = new UlyxWorldTickThread(() -> {
            try {
                worldA.ulyx$acquireLease(Thread.currentThread());
                leased.countDown();
                release.await(5, TimeUnit.SECONDS);
                if (!TickThread.isTickThreadFor(worldA, 0, 0)) {
                    throw new AssertionError("workerA should own worldA");
                }
                if (TickThread.isTickThreadFor(worldB, 0, 0)) {
                    throw new AssertionError("workerA must NOT own worldB");
                }
            } catch (Throwable t) {
                leaseErr.compareAndSet(null, t);
            } finally {
                worldA.ulyx$releaseLease(coordinator);
            }
        }, "Test-WorldA");
        UlyxWorldTickThread workerB = new UlyxWorldTickThread(() -> {
            try {
                worldB.ulyx$acquireLease(Thread.currentThread());
                leased.countDown();
                release.await(5, TimeUnit.SECONDS);
                if (!TickThread.isTickThreadFor(worldB, 0, 0)) {
                    throw new AssertionError("workerB should own worldB");
                }
                if (TickThread.isTickThreadFor(worldA, 0, 0)) {
                    throw new AssertionError("workerB must NOT own worldA");
                }
            } catch (Throwable t) {
                leaseErr.compareAndSet(null, t);
            } finally {
                worldB.ulyx$releaseLease(coordinator);
            }
        }, "Test-WorldB");

        workerA.start();
        workerB.start();
        if (!leased.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("Workers failed to acquire leases");
        }
        if (TickThread.isTickThreadFor(worldA, 0, 0) || TickThread.isTickThreadFor(worldB, 0, 0)) {
            throw new AssertionError("Coordinator must not report ownership while leased to workers");
        }
        release.countDown();
        workerA.join(5000);
        workerB.join(5000);
        if (leaseErr.get() != null) {
            throw new AssertionError("Lease isolation failed", leaseErr.get());
        }
        if (!TickThread.isTickThreadFor(worldA, 0, 0) || !TickThread.isTickThreadFor(worldB, 0, 0)) {
            throw new AssertionError("Coordinator must regain ownership after lease release");
        }

        // 3. CrossWorldBarrierQueue deterministic ordering + loadGeneration stale purge.
        CrossWorldBarrierQueue.WorldOutbox outA = worldA.ulyx$barrierOutbox();
        CrossWorldBarrierQueue.WorldOutbox outB = worldB.ulyx$barrierOutbox();
        List<String> executed = new ArrayList<>();
        outA.enqueue(9L, "stale-A", srv -> executed.add("STALE_A")); // old generation -> must be skipped
        outA.enqueue(10L, "ok-A1", srv -> executed.add("A1"));
        outA.enqueue(10L, "ok-A2", srv -> executed.add("A2"));
        outB.enqueue(20L, "ok-B1", srv -> executed.add("B1"));
        outB.enqueue(19L, "stale-B", srv -> executed.add("STALE_B"));

        int ran = CrossWorldBarrierQueue.drainAll(null, List.of(worldA, worldB));
        if (ran != 3 || !executed.equals(List.of("A1", "A2", "B1"))) {
            throw new AssertionError("Unexpected barrier drain order/count: ran=" + ran + " executed=" + executed);
        }

        // Unloading world must discard queued ops completely.
        worldA.ulyx$markUnloading(true);
        outA.enqueue(10L, "drop-unloading", srv -> executed.add("DROP"));
        if (CrossWorldBarrierQueue.drainAll(null, List.of(worldA)) != 0 || !outA.isEmpty()) {
            throw new AssertionError("Unloading world outbox was not cleared");
        }
        worldA.ulyx$markUnloading(false);

        // 4. Fatal exception wakeup check (simulates sibling managedBlock aborting promptly).
        Field fatalField = MinecraftServer.class.getDeclaredField("fatalException");
        fatalField.setAccessible(true);
        @SuppressWarnings("unchecked")
        AtomicReference<RuntimeException> fatalRef = (AtomicReference<RuntimeException>) fatalField.get(null);
        RuntimeException prevFatal = fatalRef.getAndSet(null);
        try {
            AtomicBoolean woke = new AtomicBoolean();
            Thread waiter = new Thread(() -> {
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
                while (System.nanoTime() < deadline) {
                    try {
                        MinecraftServer.throwIfFatalException();
                    } catch (RuntimeException expected) {
                        woke.set(true);
                        return;
                    }
                    Thread.onSpinWait();
                }
            }, "FatalWakeupWaiter");
            waiter.start();
            Thread.sleep(25);
            MinecraftServer.setFatalException(new RuntimeException("simulated-worker-crash"));
            waiter.join(500);
            if (!woke.get()) {
                throw new AssertionError("Fatal exception did not wake sibling waiter within 500ms");
            }
        } finally {
            fatalRef.set(prevFatal);
        }

        // 5. Idempotent shutdown across repeated invocations.
        for (int i = 0; i < 20; i++) {
            UlyxParallelWorldTicker.shutdown(List.of(worldA, worldB));
        }
        if (UlyxParallelWorldTicker.isInParallelFanOut()) {
            throw new AssertionError("inParallelFanOut stuck true after shutdown");
        }

        // 6. Verify ensureGlobalCoordinatorThread rejects non-coordinator threads.
        AtomicInteger rejected = new AtomicInteger();
        Thread rogue = new Thread(() -> {
            try {
                TickThread.ensureGlobalCoordinatorThread("test-unload");
            } catch (IllegalStateException expected) {
                rejected.incrementAndGet();
            }
        }, "RogueThread");
        rogue.start();
        rogue.join(2000);
        if (rejected.get() != 1) {
            throw new AssertionError("ensureGlobalCoordinatorThread failed to reject non-coordinator thread");
        }

        pass("world lease ownership, CrossWorldBarrierQueue determinism & generation purge, fatal wakeup, shutdown idempotency, and default-off config");
    }
}
