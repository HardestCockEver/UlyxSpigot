import ca.spottedleaf.moonrise.common.util.CoordinateUtils;
import ca.spottedleaf.moonrise.patches.starlight.light.SWMRNibbleArray;
import it.unimi.dsi.fastutil.ints.Int2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ByteLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.SortedArraySet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.sensing.Sensing;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import org.ulyxspigot.ulyxspigot.util.BinaryGoalSet;
import org.ulyxspigot.ulyxspigot.util.EvictingRingList;
import sun.misc.Unsafe;

/**
 * Regression suite and ABBA microbenchmark for Wave 4 Leaf core optimizations:
 * 1. BinaryGoalSet priority sorting, FIFO equal-priority order, identity equality, and GC nulling.
 * 2. GoalSelector backed by BinaryGoalSet, flag locking, preemption, non-interruptible goals,
 *    disabled flags, and FIFO equal-priority execution order.
 * 3. EvictingRingList capacity validation, cap == 1 guard, power-of-two growth, FIFO eviction,
 *    get/set/remove/clear/iterator().remove(), and GC slot nulling across wrap-around.
 * 4. SWMRNibbleArray cachedIsAllZero invalidation, cached SaveState reuse, cloned non-zero data,
 *    and bounded WORKING_BYTES_POOL (<= 8 entries).
 * 5. Sensing backed by a single Int2ByteOpenHashMap with seen/unseen caching and empty-skip tick().
 * 6. LocalMobCapCalculator.MobCounts int[] backing and exact MobCategory limits.
 * 7. SortedArraySet.removeIf in-place compaction, sorted order, and trailing nulling.
 * 8. ThreadedTicketLevelPropagator$Propagator direct sectionsArray path, LevelChunk.getBlockStateFinal,
 *    and PalettedContainer.ulyx$getDataAcquire / ulyx$getFromData.
 */
public final class LeafCoreOptimizationsRegression {
    private static final PrintStream OUT = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
    private static final Unsafe UNSAFE;

    private static volatile long blackhole;
    private static volatile Object objectSink;

    static {
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            UNSAFE = (Unsafe) f.get(null);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void checkEq(Object expected, Object actual, String message) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError(message + ": expected=" + expected + ", actual=" + actual);
        }
    }

    private static void checkSame(Object expected, Object actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + ": expected same instance, expected=" + expected + ", actual=" + actual);
        }
    }

    private static void checkThrows(Class<? extends Throwable> expectedType, Runnable action, String message) {
        try {
            action.run();
        } catch (Throwable t) {
            if (expectedType.isInstance(t)) {
                return;
            }
            throw new AssertionError(message + ": expected " + expectedType.getSimpleName() + ", got " + t, t);
        }
        throw new AssertionError(message + ": expected " + expectedType.getSimpleName() + " to be thrown");
    }

    private static final class RecordingGoal extends Goal {
        final String name;
        final List<String> log;
        boolean usable;
        boolean continuable = true;
        boolean interruptable = true;
        boolean requiresEveryTick = true;
        int startCount;
        int stopCount;
        int tickCount;

        RecordingGoal(String name, List<String> log, boolean usable, Goal.Flag... flags) {
            this.name = name;
            this.log = log;
            this.usable = usable;
            if (flags.length > 0) {
                EnumSet<Goal.Flag> set = EnumSet.noneOf(Goal.Flag.class);
                set.addAll(Arrays.asList(flags));
                this.setFlags(set);
            }
        }

        @Override
        public boolean canUse() {
            return this.usable;
        }

        @Override
        public boolean canContinueToUse() {
            return this.continuable;
        }

        @Override
        public boolean isInterruptable() {
            return this.interruptable;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return this.requiresEveryTick;
        }

        @Override
        public void start() {
            this.startCount++;
            if (this.log != null) {
                this.log.add("start:" + this.name);
            }
        }

        @Override
        public void stop() {
            this.stopCount++;
            if (this.log != null) {
                this.log.add("stop:" + this.name);
            }
        }

        @Override
        public void tick() {
            this.tickCount++;
            if (this.log != null) {
                this.log.add("tick:" + this.name);
            }
        }

        @Override
        public String toString() {
            return this.name;
        }
    }

    private static final class StubZombie extends Zombie {
        Map<Integer, Boolean> visibility;
        int losCalls;

        StubZombie() {
            super(null);
        }

        @Override
        public boolean hasLineOfSight(Entity target) {
            this.losCalls++;
            return this.visibility.getOrDefault(target.getId(), false);
        }
    }

    private static WrappedGoal wrapped(int priority, String name) {
        return new WrappedGoal(priority, new RecordingGoal(name, null, true));
    }

    private static <T> List<T> toList(Iterable<T> iterable) {
        List<T> out = new ArrayList<>();
        for (T item : iterable) {
            out.add(item);
        }
        return out;
    }

    private static void assertTrailingNulls(Object[] array, int fromIndex, String message) {
        for (int i = fromIndex; i < array.length; i++) {
            if (array[i] != null) {
                throw new AssertionError(message + ": non-null reference leaked at slot " + i + " -> " + array[i]);
            }
        }
    }

    private static void assertAllNull(Object[] array, String message) {
        assertTrailingNulls(array, 0, message);
    }

    private static void testBinaryGoalSet() {
        // 1. Priority ordering (-5, 0, 1, 5) inserted out of order.
        BinaryGoalSet set = new BinaryGoalSet();
        WrappedGoal p1 = wrapped(1, "p1");
        WrappedGoal pm5 = wrapped(-5, "pm5");
        WrappedGoal p5 = wrapped(5, "p5");
        WrappedGoal p0 = wrapped(0, "p0");

        check(set.add(p1), "add p1");
        check(set.add(pm5), "add pm5");
        check(set.add(p5), "add p5");
        check(set.add(p0), "add p0");
        checkEq(4, set.size(), "size after 4 adds");
        checkEq(List.of(pm5, p0, p1, p5), toList(set), "priority ascending order");

        // 2. Duplicate identity rejection (and distinct wrapper identity acceptance).
        check(!set.add(p0), "duplicate identity add must return false");
        checkEq(4, set.size(), "size unchanged after duplicate identity add");
        WrappedGoal p0DupWrapper = new WrappedGoal(0, p0.getGoal());
        check(p0.equals(p0DupWrapper), "WrappedGoal equals delegates to inner Goal");
        check(!set.contains(p0DupWrapper), "contains must use identity, not equals");
        check(set.add(p0DupWrapper), "distinct WrappedGoal identity must be accepted");
        checkEq(List.of(pm5, p0, p0DupWrapper, p1, p5), toList(set), "distinct identity appended at end of p=0 bucket");
        check(set.remove(p0DupWrapper), "remove distinct wrapper");
        checkEq(4, set.size(), "size after removing distinct wrapper");

        // 3. CRITICAL: FIFO insertion-order preservation for equal-priority goals.
        BinaryGoalSet fifo = new BinaryGoalSet();
        WrappedGoal gA = wrapped(2, "gA");
        WrappedGoal gB = wrapped(2, "gB");
        WrappedGoal gC = wrapped(2, "gC");
        check(fifo.add(gA), "add gA");
        check(fifo.add(gB), "add gB");
        check(fifo.add(gC), "add gC");
        checkEq(List.of(gA, gB, gC), toList(fifo), "equal-priority FIFO insertion order");

        // Interleaved priorities preserve per-bucket FIFO order.
        WrappedGoal a1 = wrapped(1, "a1");
        WrappedGoal a2 = wrapped(1, "a2");
        WrappedGoal a3 = wrapped(1, "a3");
        WrappedGoal b1 = wrapped(2, "b1");
        WrappedGoal b2 = wrapped(2, "b2");
        WrappedGoal b3 = wrapped(2, "b3");
        WrappedGoal b4 = wrapped(2, "b4");
        BinaryGoalSet interleaved = new BinaryGoalSet();
        interleaved.add(a1);
        interleaved.add(b1);
        interleaved.add(a2);
        interleaved.add(b2);
        interleaved.add(b3);
        interleaved.add(a3);
        checkEq(List.of(a1, a2, a3, b1, b2, b3), toList(interleaved), "interleaved FIFO order");
        check(interleaved.remove(b2), "remove middle b2");
        check(interleaved.add(b4), "add b4 after middle removal");
        checkEq(List.of(a1, a2, a3, b1, b3, b4), toList(interleaved), "FIFO preserved after remove + add");

        // 4. contains / remove / non-WrappedGoal / trailing nulling.
        check(interleaved.contains(a2), "contains a2");
        check(!interleaved.contains(b2), "does not contain removed b2");
        check(!interleaved.contains("not-a-goal"), "contains non-WrappedGoal returns false");
        check(!interleaved.remove("not-a-goal"), "remove non-WrappedGoal returns false");
        check(!interleaved.remove(b2), "remove absent goal returns false");
        check(interleaved.remove(a1), "remove head a1");
        check(interleaved.remove(b4), "remove tail b4");
        checkEq(List.of(a2, a3, b1, b3), toList(interleaved), "after head and tail remove");
        assertTrailingNulls(interleaved.elements(), interleaved.size(), "BinaryGoalSet trailing slots after remove");

        // 5. removeIf.
        check(!interleaved.removeIf(g -> g.getPriority() == 99), "removeIf no match returns false");
        check(interleaved.removeIf(g -> g.getPriority() == 2), "removeIf priority 2");
        checkEq(List.of(a2, a3), toList(interleaved), "remaining after removeIf");
        assertTrailingNulls(interleaved.elements(), interleaved.size(), "BinaryGoalSet trailing slots after removeIf");

        // 6. iterator().remove() and iterator edge exceptions.
        BinaryGoalSet iterSet = new BinaryGoalSet();
        WrappedGoal[] grown = new WrappedGoal[20];
        for (int i = 0; i < grown.length; i++) {
            grown[i] = wrapped(i % 4, "g" + i);
            check(iterSet.add(grown[i]), "add grown[" + i + "]");
        }
        check(iterSet.elements().length >= 20, "backing array grew to hold 20 entries");
        Iterator<WrappedGoal> it = iterSet.iterator();
        checkThrows(IllegalStateException.class, it::remove, "iterator.remove before next");
        while (it.hasNext()) {
            WrappedGoal g = it.next();
            if (g.getPriority() == 1 || g.getPriority() == 3) {
                it.remove();
                checkThrows(IllegalStateException.class, it::remove, "double iterator.remove");
            }
        }
        checkThrows(NoSuchElementException.class, it::next, "iterator.next after end");
        checkEq(10, iterSet.size(), "size after iterator.remove");
        for (WrappedGoal g : iterSet) {
            check(g.getPriority() == 0 || g.getPriority() == 2, "only priorities 0 and 2 remain");
        }
        assertTrailingNulls(iterSet.elements(), iterSet.size(), "BinaryGoalSet trailing slots after iterator.remove");

        // Verify exact FIFO within remaining priority 0 and 2 buckets.
        List<WrappedGoal> expectedRem = new ArrayList<>();
        for (WrappedGoal g : grown) {
            if (g.getPriority() == 0) {
                expectedRem.add(g);
            }
        }
        for (WrappedGoal g : grown) {
            if (g.getPriority() == 2) {
                expectedRem.add(g);
            }
        }
        checkEq(expectedRem, toList(iterSet), "FIFO order preserved after iterator.remove");

        // 7. clear() nulls backing array.
        iterSet.clear();
        check(iterSet.isEmpty(), "empty after clear");
        checkEq(0, iterSet.size(), "size 0 after clear");
        assertAllNull(iterSet.elements(), "BinaryGoalSet backing array nulled after clear");

        OUT.println("OK: BinaryGoalSet");
    }

    private static void testGoalSelector() throws Exception {
        GoalSelector selector = new GoalSelector();

        // Verify backed by BinaryGoalSet and lockedPriorities array exists.
        Field ulyxField = GoalSelector.class.getDeclaredField("ulyx$availableGoals");
        ulyxField.setAccessible(true);
        Field availableField = GoalSelector.class.getDeclaredField("availableGoals");
        availableField.setAccessible(true);
        Field lockedPrioField = GoalSelector.class.getDeclaredField("lockedPriorities");
        lockedPrioField.setAccessible(true);

        Object ulyxSet = ulyxField.get(selector);
        Object availSet = availableField.get(selector);
        check(ulyxSet instanceof BinaryGoalSet, "ulyx$availableGoals must be BinaryGoalSet");
        checkSame(ulyxSet, availSet, "availableGoals must alias ulyx$availableGoals");
        int[] lockedPrios = (int[]) lockedPrioField.get(selector);
        checkEq(Goal.Flag.values().length, lockedPrios.length, "lockedPriorities length matches Goal.Flag.values()");

        // 1. Flag locking (MOVE, LOOK, TARGET) + disjoint concurrency.
        List<String> log = new ArrayList<>();
        RecordingGoal moveLook = new RecordingGoal("moveLook", log, true, Goal.Flag.MOVE, Goal.Flag.LOOK);
        RecordingGoal lowMove = new RecordingGoal("lowMove", log, true, Goal.Flag.MOVE);
        RecordingGoal lowTarget = new RecordingGoal("lowTarget", log, true, Goal.Flag.TARGET);
        selector.addGoal(1, moveLook);
        selector.addGoal(3, lowMove);
        selector.addGoal(5, lowTarget);
        selector.tick();

        checkEq(1, moveLook.startCount, "moveLook started");
        checkEq(0, lowMove.startCount, "lowMove blocked by MOVE lock");
        checkEq(1, lowTarget.startCount, "lowTarget allowed on disjoint TARGET flag");
        check(selector.hasTasks(), "hasTasks true when running");

        // 2. Higher-priority (smaller int) goal preempts lower-priority interruptible goal.
        RecordingGoal highMove = new RecordingGoal("highMove", log, false, Goal.Flag.MOVE);
        selector.addGoal(0, highMove);
        selector.tick();
        checkEq(0, highMove.startCount, "unusable highMove stays stopped");
        highMove.usable = true;
        selector.tick();
        checkEq(1, moveLook.stopCount, "moveLook preempted by higher-priority highMove");
        checkEq(1, highMove.startCount, "highMove started after preemption");
        checkEq(0, lowTarget.stopCount, "lowTarget unaffected by MOVE preemption");
        checkEq(0, lowMove.startCount, "lowMove still blocked by highMove");

        log.clear();
        selector.tickRunningGoals(true);
        check(log.contains("tick:highMove"), "highMove ticks");
        check(log.contains("tick:lowTarget"), "lowTarget ticks");
        check(!log.contains("tick:moveLook"), "stopped moveLook must not tick");

        // 3. Non-interruptible goal blocks preemption by higher-priority goal sharing a flag.
        GoalSelector nonIntSel = new GoalSelector();
        List<String> niLog = new ArrayList<>();
        RecordingGoal niLook = new RecordingGoal("niLook", niLog, true, Goal.Flag.LOOK);
        niLook.interruptable = false;
        RecordingGoal intMove = new RecordingGoal("intMove", niLog, true, Goal.Flag.MOVE);
        RecordingGoal highLook = new RecordingGoal("highLook", niLog, false, Goal.Flag.LOOK);
        RecordingGoal highMoveLook = new RecordingGoal("highMoveLook", niLog, false, Goal.Flag.MOVE, Goal.Flag.LOOK);
        nonIntSel.addGoal(5, niLook);
        nonIntSel.addGoal(5, intMove);
        nonIntSel.addGoal(0, highLook);
        nonIntSel.addGoal(0, highMoveLook);
        nonIntSel.tick();
        checkEq(1, niLook.startCount, "niLook started");
        checkEq(1, intMove.startCount, "intMove started");

        highLook.usable = true;
        highMoveLook.usable = true;
        nonIntSel.tick();
        checkEq(0, niLook.stopCount, "non-interruptible niLook must block preemption");
        checkEq(0, highLook.startCount, "highLook blocked by non-interruptible niLook");
        checkEq(0, highMoveLook.startCount, "highMoveLook blocked by non-interruptible niLook");
        checkEq(0, intMove.stopCount, "intMove must not be partially stopped by blocked highMoveLook");

        // 4. Disabled flag stops running goal with that flag and blocks new ones.
        nonIntSel.disableControlFlag(Goal.Flag.LOOK);
        nonIntSel.tick();
        checkEq(1, niLook.stopCount, "disabled LOOK stops running niLook");
        checkEq(0, highLook.startCount, "disabled LOOK blocks starting highLook");
        checkEq(0, intMove.stopCount, "disabled LOOK does not stop MOVE-only goal");

        niLook.usable = false;
        highMoveLook.usable = false;
        nonIntSel.enableControlFlag(Goal.Flag.LOOK);
        nonIntSel.tick();
        checkEq(1, highLook.startCount, "re-enabled LOOK allows highLook to start");

        // 5. Equal-priority goals execute in FIFO insertion order.
        // Paper's Goal constructor assigns Goal.Flag.UNKNOWN_BEHAVIOR when no explicit flags are passed,
        // so test both concurrent FIFO start/tick (disjoint flags) and shared-flag FIFO preemption.
        GoalSelector fifoSel = new GoalSelector();
        List<String> fifoLog = new ArrayList<>();
        RecordingGoal eqA = new RecordingGoal("eqA", fifoLog, true, Goal.Flag.MOVE);
        RecordingGoal eqB = new RecordingGoal("eqB", fifoLog, true, Goal.Flag.LOOK);
        RecordingGoal eqC = new RecordingGoal("eqC", fifoLog, true, Goal.Flag.JUMP);
        fifoSel.addGoal(2, eqA);
        fifoSel.addGoal(2, eqB);
        fifoSel.addGoal(2, eqC);
        fifoSel.tick();
        checkEq(
            List.of("start:eqA", "start:eqB", "start:eqC", "tick:eqA", "tick:eqB", "tick:eqC"),
            fifoLog,
            "equal-priority disjoint-flag goals start and tick in FIFO insertion order"
        );

        GoalSelector fifoUnknownSel = new GoalSelector();
        List<String> unknownLog = new ArrayList<>();
        RecordingGoal uA = new RecordingGoal("uA", unknownLog, true);
        RecordingGoal uB = new RecordingGoal("uB", unknownLog, true);
        RecordingGoal uC = new RecordingGoal("uC", unknownLog, true);
        fifoUnknownSel.addGoal(2, uA);
        fifoUnknownSel.addGoal(2, uB);
        fifoUnknownSel.addGoal(2, uC);
        fifoUnknownSel.tick();
        checkEq(
            List.of("start:uA", "tick:uA"),
            unknownLog,
            "equal-priority default-flag (UNKNOWN_BEHAVIOR) goals let first inserted win"
        );

        // Equal-priority conflicting flag: first inserted wins.
        GoalSelector eqConflict = new GoalSelector();
        List<String> cLog = new ArrayList<>();
        RecordingGoal cA = new RecordingGoal("cA", cLog, true, Goal.Flag.MOVE);
        RecordingGoal cB = new RecordingGoal("cB", cLog, true, Goal.Flag.MOVE);
        RecordingGoal cC = new RecordingGoal("cC", cLog, true, Goal.Flag.MOVE);
        eqConflict.addGoal(2, cA);
        eqConflict.addGoal(2, cB);
        eqConflict.addGoal(2, cC);
        eqConflict.tick();
        checkEq(1, cA.startCount, "cA (first inserted) wins equal-priority MOVE lock");
        checkEq(0, cB.startCount, "cB blocked by cA");
        checkEq(0, cC.startCount, "cC blocked by cA");

        cA.usable = false;
        cA.continuable = false;
        eqConflict.tick();
        checkEq(1, cA.stopCount, "cA stops");
        checkEq(1, cB.startCount, "cB (second inserted) wins after cA stops");
        checkEq(0, cC.startCount, "cC blocked by cB");

        // removeGoal stops running goal and clears hasTasks.
        eqConflict.removeGoal(cB);
        checkEq(1, cB.stopCount, "removeGoal stops running cB");
        check(!eqConflict.hasTasks(), "hasTasks false after removing last running goal");
        eqConflict.removeAllGoals(g -> true);
        check(eqConflict.getAvailableGoals().isEmpty(), "removeAllGoals empties availableGoals");

        OUT.println("OK: GoalSelector");
    }

    private static Object[] ringElements(EvictingRingList<?> ring) throws Exception {
        Field f = EvictingRingList.class.getDeclaredField("elements");
        f.setAccessible(true);
        return (Object[]) f.get(ring);
    }

    private static int ringInt(EvictingRingList<?> ring, String fieldName) throws Exception {
        Field f = EvictingRingList.class.getDeclaredField(fieldName);
        f.setAccessible(true);
        return f.getInt(ring);
    }

    private static void testEvictingRingList() throws Exception {
        // 1. Invalid capacity validation.
        checkThrows(IllegalArgumentException.class, () -> new EvictingRingList<>(0), "cap == 0");
        checkThrows(IllegalArgumentException.class, () -> new EvictingRingList<>(-1), "cap == -1");
        checkThrows(IllegalArgumentException.class, () -> new EvictingRingList<>(Integer.MIN_VALUE), "cap == MIN_VALUE");

        // 2. cap == 1 works without (-1 >>> 32) shift-wrap bug.
        EvictingRingList<String> one = new EvictingRingList<>(1);
        checkEq(1, ringInt(one, "maxCapacity"), "cap == 1 maxCapacity");
        checkEq(1, ringElements(one).length, "cap == 1 initial array length");
        one.add("x");
        checkEq(1, one.size(), "cap == 1 size after 1 add");
        checkEq("x", one.get(0), "cap == 1 get(0) == x");
        one.add("y");
        one.add("z");
        checkEq(1, one.size(), "cap == 1 size stays 1");
        checkEq("z", one.get(0), "cap == 1 keeps newest item");
        checkEq("z", one.remove(0), "cap == 1 remove(0)");
        check(one.isEmpty(), "cap == 1 empty after remove");
        assertAllNull(ringElements(one), "cap == 1 backing slot nulled after remove");

        // 3. Dynamic growth from initial 16 up to rounded power-of-two maxCapacity (100 -> 128).
        EvictingRingList<Integer> ring = new EvictingRingList<>(100);
        checkEq(128, ringInt(ring, "maxCapacity"), "requested 100 rounds to 128");
        checkEq(16, ringElements(ring).length, "initial capacity is 16");
        for (int i = 0; i < 16; i++) {
            ring.add(i);
        }
        checkEq(16, ringElements(ring).length, "no grow at 16 elements");
        ring.add(16);
        checkEq(32, ringElements(ring).length, "grows to 32 on 17th element");
        for (int i = 17; i < 250; i++) {
            ring.add(i);
        }
        checkEq(128, ringElements(ring).length, "capped at 128");
        checkEq(128, ring.size(), "size capped at 128 after 250 adds");
        for (int i = 0; i < 128; i++) {
            checkEq(122 + i, ring.get(i), "FIFO eviction mismatch at logical index " + i);
        }
        // Ensure zero evicted items remain anywhere in backing array.
        Object[] backing = ringElements(ring);
        for (int i = 0; i < backing.length; i++) {
            Integer val = (Integer) backing[i];
            check(val != null && val >= 122 && val < 250, "evicted or leaked value in backing slot " + i + ": " + val);
        }

        // 4. get / set / bounds checks.
        checkEq(122, ring.set(0, 900), "set returns old value");
        checkEq(900, ring.get(0), "get reflects set");
        checkEq(900, ring.set(0, 122), "restore 122");
        checkThrows(IndexOutOfBoundsException.class, () -> ring.get(-1), "get(-1)");
        checkThrows(IndexOutOfBoundsException.class, () -> ring.get(128), "get(size)");
        checkThrows(IndexOutOfBoundsException.class, () -> ring.set(128, 0), "set(size)");
        checkThrows(IndexOutOfBoundsException.class, () -> ring.remove(128), "remove(size)");

        // 5. clear() when full (head == tail).
        checkEq(ringInt(ring, "head"), ringInt(ring, "tail"), "full ring has head == tail");
        ring.clear();
        check(ring.isEmpty(), "empty after clear on full ring");
        assertAllNull(ringElements(ring), "all slots nulled after clear on full ring");

        // 6. remove(int) head / middle / tail on wrapped buffer.
        EvictingRingList<Integer> wrapped = new EvictingRingList<>(8);
        for (int i = 0; i < 11; i++) {
            wrapped.add(i); // contains [3..10], head == 3, tail == 3 (full, wrapped)
        }
        checkEq(3, ringInt(wrapped, "head"), "wrapped head == 3");
        checkEq(3, wrapped.remove(0), "remove head");
        checkEq(6, wrapped.remove(2), "remove middle");
        checkEq(10, wrapped.remove(wrapped.size() - 1), "remove tail");
        checkEq(List.of(4, 5, 7, 8, 9), toList(wrapped), "order after head/middle/tail remove");
        checkEq(5, wrapped.size(), "size 5 after 3 removes");
        // Verify freed slots (exactly 3) are null and no removed values linger.
        int nullCount = 0;
        for (Object o : ringElements(wrapped)) {
            if (o == null) {
                nullCount++;
            } else {
                int v = (Integer) o;
                check(v == 4 || v == 5 || v == 7 || v == 8 || v == 9, "stale value leaked in wrapped ring: " + v);
            }
        }
        checkEq(3, nullCount, "exactly 3 nulled slots after 3 removes");

        // Verify toArray / toArray(T[]) / indexOf / lastIndexOf / contains / forEach on wrapped buffer.
        checkEq(List.of(4, 5, 7, 8, 9), Arrays.asList(wrapped.toArray()), "toArray on wrapped ring");
        Integer[] dest = new Integer[7];
        Arrays.fill(dest, -1);
        Integer[] filled = wrapped.toArray(dest);
        checkSame(dest, filled, "toArray reuses larger destination");
        checkEq(null, filled[5], "toArray null-terminates");
        checkEq(2, wrapped.indexOf(7), "indexOf on wrapped ring");
        checkEq(2, wrapped.lastIndexOf(7), "lastIndexOf on wrapped ring");
        check(wrapped.contains(9) && !wrapped.contains(6), "contains on wrapped ring");
        List<Integer> visited = new ArrayList<>();
        wrapped.forEach(visited::add);
        checkEq(List.of(4, 5, 7, 8, 9), visited, "forEach on wrapped ring");

        // 7. iterator().remove() on wrapped ring + edge exceptions.
        Iterator<Integer> it = wrapped.iterator();
        checkThrows(IllegalStateException.class, it::remove, "ring iterator.remove before next");
        while (it.hasNext()) {
            int v = it.next();
            if (v == 4 || v == 8) {
                it.remove();
                checkThrows(IllegalStateException.class, it::remove, "double ring iterator.remove");
            }
        }
        checkThrows(NoSuchElementException.class, it::next, "ring iterator.next after end");
        checkEq(List.of(5, 7, 9), toList(wrapped), "wrapped ring after iterator.remove");

        // Concurrent modification check.
        Iterator<Integer> cmIt = wrapped.iterator();
        wrapped.add(99);
        checkThrows(java.util.ConcurrentModificationException.class, cmIt::next, "iterator detects comodification");

        // clear() when wrapped with head > tail (add nothing more? head=3, size=4, tail=7 -> wrap past end).
        wrapped.add(100);
        wrapped.add(101); // tail wraps to 1 while head is 3
        check(ringInt(wrapped, "head") > ringInt(wrapped, "tail"), "head > tail wrapped state");
        wrapped.clear();
        check(wrapped.isEmpty(), "empty after clear on wrapped head > tail");
        assertAllNull(ringElements(wrapped), "all slots nulled after clear on wrapped head > tail");

        // clear() when un-wrapped (head < tail).
        wrapped.add(1);
        wrapped.add(2);
        check(ringInt(wrapped, "head") < ringInt(wrapped, "tail"), "head < tail state");
        wrapped.clear();
        assertAllNull(ringElements(wrapped), "all slots nulled after clear on head < tail");

        OUT.println("OK: EvictingRingList");
    }

    @SuppressWarnings("unchecked")
    private static void testSWMRNibbleArray() throws Exception {
        Field cachedZeroField = SWMRNibbleArray.class.getDeclaredField("cachedIsAllZero");
        cachedZeroField.setAccessible(true);
        Field cachedValidField = SWMRNibbleArray.class.getDeclaredField("cachedIsAllZeroValid");
        cachedValidField.setAccessible(true);
        Field poolField = SWMRNibbleArray.class.getDeclaredField("WORKING_BYTES_POOL");
        poolField.setAccessible(true);
        Method freeBytesMethod = SWMRNibbleArray.class.getDeclaredMethod("freeBytes", byte[].class);
        freeBytesMethod.setAccessible(true);
        Method allocateBytesMethod = SWMRNibbleArray.class.getDeclaredMethod("allocateBytes");
        allocateBytesMethod.setAccessible(true);

        // 0. NULL (state 0) -> null SaveState; UNINIT (state 1) -> cached SaveState(null, 1).
        SWMRNibbleArray nullArr = new SWMRNibbleArray(null, true);
        checkEq(null, nullArr.getSaveState(), "state 0 returns null SaveState");

        SWMRNibbleArray uninitArr = new SWMRNibbleArray(null, 1);
        SWMRNibbleArray.SaveState uninitState1 = uninitArr.getSaveState();
        SWMRNibbleArray.SaveState uninitState2 = uninitArr.getSaveState();
        check(uninitState1 != null && uninitState1.data == null && uninitState1.state == 1, "state 1 SaveState(null, 1)");
        checkSame(uninitState1, uninitState2, "state 1 returns cached SaveState");

        // 1. Initial all-zero INIT (state 2) -> cached SaveState(null, 1) + cachedIsAllZero hit.
        SWMRNibbleArray arr = new SWMRNibbleArray(new byte[SWMRNibbleArray.ARRAY_SIZE], 2);
        check(!cachedValidField.getBoolean(arr), "initially cachedIsAllZeroValid is false");
        SWMRNibbleArray.SaveState s1 = arr.getSaveState();
        check(s1 != null && s1.data == null && s1.state == 1, "all-zero INIT returns SaveState(null, 1)");
        check(cachedValidField.getBoolean(arr), "cachedIsAllZeroValid set true after getSaveState");
        check(cachedZeroField.getBoolean(arr), "cachedIsAllZero is true for all-zero data");
        SWMRNibbleArray.SaveState s2 = arr.getSaveState();
        checkSame(s1, s2, "repeated getSaveState hits cache");
        checkSame(uninitState1, s1, "all-zero INIT reuses same cached SaveState(null, 1)");

        // 2. Mutate nibble to non-zero -> invalidates cachedIsAllZeroValid, returns cloned byte[2048].
        arr.set(5, 11);
        check(!cachedValidField.getBoolean(arr), "set(5, 11) invalidates cachedIsAllZeroValid");
        check(arr.updateVisible(), "updateVisible returns true after dirty set");
        SWMRNibbleArray.SaveState nonZero = arr.getSaveState();
        check(nonZero != null && nonZero.state == 2 && nonZero.data != null, "non-zero returns SaveState(data, 2)");
        checkEq(SWMRNibbleArray.ARRAY_SIZE, nonZero.data.length, "SaveState data length 2048");
        checkEq(11, (nonZero.data[5 >>> 1] >>> ((5 & 1) << 2)) & 0xF, "nibble 5 equals 11");
        check(cachedValidField.getBoolean(arr), "cachedIsAllZeroValid recomputed true");
        check(!cachedZeroField.getBoolean(arr), "cachedIsAllZero is false for non-zero data");

        // Mutating returned SaveState.data must not corrupt internal visible buffer.
        nonZero.data[5 >>> 1] = 0;
        SWMRNibbleArray.SaveState nonZero2 = arr.getSaveState();
        checkEq(11, (nonZero2.data[5 >>> 1] >>> ((5 & 1) << 2)) & 0xF, "getSaveState clones visible array");

        // 3. Mutate back to 0 -> recomputes all-zero and caches again.
        arr.set(5, 0);
        check(!cachedValidField.getBoolean(arr), "set(5, 0) invalidates cachedIsAllZeroValid");
        check(arr.updateVisible(), "updateVisible returns true after reset to 0");
        SWMRNibbleArray.SaveState backToZero = arr.getSaveState();
        check(backToZero != null && backToZero.data == null && backToZero.state == 1, "zeroed array returns SaveState(null, 1)");
        checkSame(s1, backToZero, "zeroed array reuses cached SaveState");
        check(cachedValidField.getBoolean(arr) && cachedZeroField.getBoolean(arr), "cachedIsAllZero true again");

        // 4. WORKING_BYTES_POOL bounded <= 8 after freeing 32 buffers on a clean thread.
        ThreadLocal<ArrayDeque<byte[]>> pool = (ThreadLocal<ArrayDeque<byte[]>>) poolField.get(null);
        AtomicReference<Throwable> err = new AtomicReference<>();
        Thread poolThread = new Thread(() -> {
            try {
                ArrayDeque<byte[]> queue = pool.get();
                checkEq(0, queue.size(), "fresh thread pool starts empty");
                for (int i = 0; i < 32; i++) {
                    freeBytesMethod.invoke(null, (Object) new byte[SWMRNibbleArray.ARRAY_SIZE]);
                }
                check(queue.size() <= 8, "WORKING_BYTES_POOL exceeded bound 8: " + queue.size());
                checkEq(8, queue.size(), "WORKING_BYTES_POOL retains 8 pooled buffers");
                for (int i = 0; i < 10; i++) {
                    byte[] buf = (byte[]) allocateBytesMethod.invoke(null);
                    check(buf != null && buf.length == SWMRNibbleArray.ARRAY_SIZE, "allocated buffer valid");
                }
                checkEq(0, queue.size(), "pool drained after 10 allocations");
            } catch (Throwable t) {
                err.set(t);
            }
        }, "SWMRPoolCheck");
        poolThread.start();
        poolThread.join(5_000L);
        check(!poolThread.isAlive(), "SWMRPoolCheck thread finished");
        if (err.get() != null) {
            throw new AssertionError("SWMRPoolCheck failed", err.get());
        }

        OUT.println("OK: SWMRNibbleArray");
    }

    private static void testSensing() throws Exception {
        // 1. Structural check: single Int2ByteOpenHashMap field, no unseen IntSet field.
        int mapFields = 0;
        Field seenField = null;
        for (Field f : Sensing.class.getDeclaredFields()) {
            check(!f.getName().equals("unseen"), "Sensing must not retain legacy 'unseen' field");
            if (f.getType() == Int2ByteOpenHashMap.class) {
                mapFields++;
                seenField = f;
            }
        }
        checkEq(1, mapFields, "Sensing must have exactly one Int2ByteOpenHashMap field");
        seenField.setAccessible(true);

        // 2. Runtime caching & tick() clearing behavior.
        StubZombie mob = (StubZombie) UNSAFE.allocateInstance(StubZombie.class);
        mob.visibility = new HashMap<>();
        mob.visibility.put(101, true);
        mob.visibility.put(202, false);

        StubZombie targetA = (StubZombie) UNSAFE.allocateInstance(StubZombie.class);
        targetA.setId(101);
        StubZombie targetB = (StubZombie) UNSAFE.allocateInstance(StubZombie.class);
        targetB.setId(202);

        Sensing sensing = new Sensing(mob);
        Int2ByteOpenHashMap map = (Int2ByteOpenHashMap) seenField.get(sensing);
        check(map.isEmpty(), "Sensing map initially empty");
        sensing.tick(); // empty-skip path
        check(map.isEmpty(), "Sensing tick on empty stays empty");

        check(sensing.hasLineOfSight(targetA), "targetA initially seen");
        checkEq(1, mob.losCalls, "targetA probed once");
        check(sensing.hasLineOfSight(targetA), "targetA cached seen");
        checkEq(1, mob.losCalls, "targetA cache hit");

        check(!sensing.hasLineOfSight(targetB), "targetB initially unseen");
        checkEq(2, mob.losCalls, "targetB probed once");
        check(!sensing.hasLineOfSight(targetB), "targetB cached unseen");
        checkEq(2, mob.losCalls, "targetB cache hit");

        // Mutating underlying visibility must not affect cached results before tick().
        mob.visibility.put(101, false);
        mob.visibility.put(202, true);
        check(sensing.hasLineOfSight(targetA), "targetA stays cached before tick");
        check(!sensing.hasLineOfSight(targetB), "targetB stays cached before tick");
        checkEq(2, mob.losCalls, "no extra probes before tick");

        // tick() clears non-empty map so fresh visibility is observed.
        sensing.tick();
        check(map.isEmpty(), "Sensing tick clears non-empty map");
        check(!sensing.hasLineOfSight(targetA), "targetA now unseen after tick");
        check(sensing.hasLineOfSight(targetB), "targetB now seen after tick");
        checkEq(4, mob.losCalls, "both re-probed after tick");

        OUT.println("OK: Sensing");
    }

    private static void testLocalMobCapCounts() throws Exception {
        Class<?> mobCountsClass = Class.forName("net.minecraft.world.level.LocalMobCapCalculator$MobCounts");
        Field countsField = mobCountsClass.getDeclaredField("counts");
        countsField.setAccessible(true);
        checkEq(int[].class, countsField.getType(), "MobCounts.counts must be int[]");

        Constructor<?> ctor = mobCountsClass.getDeclaredConstructor();
        ctor.setAccessible(true);
        Method addMethod = mobCountsClass.getDeclaredMethod("add", MobCategory.class);
        addMethod.setAccessible(true);
        Method canSpawnMethod = mobCountsClass.getDeclaredMethod("canSpawn", MobCategory.class);
        canSpawnMethod.setAccessible(true);

        MobCategory[] all = MobCategory.values();
        for (MobCategory cat : all) {
            Object counts = ctor.newInstance();
            int[] backing = (int[]) countsField.get(counts);
            checkEq(all.length, backing.length, "counts array length matches MobCategory.values()");

            int limit = cat.getMaxInstancesPerChunk();
            checkEq(0 < limit, (boolean) canSpawnMethod.invoke(counts, cat), "initial canSpawn for " + cat);
            if (limit > 0) {
                for (int i = 0; i < limit; i++) {
                    check((boolean) canSpawnMethod.invoke(counts, cat), "canSpawn true at " + i + "/" + limit + " for " + cat);
                    addMethod.invoke(counts, cat);
                }
                check(!(boolean) canSpawnMethod.invoke(counts, cat), "canSpawn false at limit " + limit + " for " + cat);
                checkEq(limit, backing[cat.ordinal()], "count equals limit for " + cat);
            } else {
                addMethod.invoke(counts, cat);
                check(!(boolean) canSpawnMethod.invoke(counts, cat), "canSpawn remains false for non-positive limit " + cat);
                checkEq(1, backing[cat.ordinal()], "count incremented for " + cat);
            }

            // Ensure no other category ordinal was disturbed.
            for (MobCategory other : all) {
                if (other != cat) {
                    checkEq(0, backing[other.ordinal()], "other category untouched: " + other);
                }
            }
        }

        OUT.println("OK: LocalMobCapCalculator.MobCounts");
    }

    private static void testSortedArraySetRemoveIf() throws Exception {
        Field contentsField = SortedArraySet.class.getDeclaredField("contents");
        contentsField.setAccessible(true);

        SortedArraySet<Integer> set = SortedArraySet.create(Comparator.<Integer>naturalOrder());
        int[] insertOrder = {15, 2, 19, 0, 7, 12, 4, 17, 1, 9, 14, 6, 18, 3, 11, 5, 16, 8, 13, 10};
        for (int v : insertOrder) {
            set.add(v);
        }
        checkEq(20, set.size(), "SortedArraySet size == 20");
        check(set.removeIf(n -> n % 2 == 0), "removeIf evens returns true");
        checkEq(10, set.size(), "size 10 after removing evens");
        checkEq(List.of(1, 3, 5, 7, 9, 11, 13, 15, 17, 19), toList(set), "sorted odd order preserved");

        Object[] contents = (Object[]) contentsField.get(set);
        assertTrailingNulls(contents, set.size(), "SortedArraySet trailing slots nulled after removeIf");

        check(!set.removeIf(n -> n > 100), "removeIf no match returns false");
        checkEq(10, set.size(), "size unchanged after no-op removeIf");
        check(set.removeIf(n -> n == 1 || n == 19), "removeIf head and tail");
        checkEq(List.of(3, 5, 7, 9, 11, 13, 15, 17), toList(set), "sorted order after head/tail removeIf");
        assertTrailingNulls((Object[]) contentsField.get(set), set.size(), "SortedArraySet trailing slots after head/tail removeIf");

        check(set.removeIf(n -> true), "removeIf all");
        checkEq(0, set.size(), "size 0 after removeIf all");
        assertAllNull((Object[]) contentsField.get(set), "SortedArraySet all slots nulled after removeIf all");

        // Exercise custom comparator path (also covers 26.2 customBinarySearch).
        SortedArraySet<Integer> rev = SortedArraySet.create(Comparator.<Integer>reverseOrder());
        for (int v : insertOrder) {
            rev.add(v);
        }
        check(rev.contains(13) && !rev.contains(42), "custom comparator contains");
        check(rev.removeIf(n -> n < 10), "custom comparator removeIf");
        checkEq(List.of(19, 18, 17, 16, 15, 14, 13, 12, 11, 10), toList(rev), "reverse order preserved");
        assertTrailingNulls((Object[]) contentsField.get(rev), rev.size(), "custom SortedArraySet trailing nulls");

        OUT.println("OK: SortedArraySet.removeIf");
    }

    private static void testPropagatorAndChunkAccess() throws Exception {
        // 1. ThreadedTicketLevelPropagator$Propagator direct sectionsArray path.
        Class<?> propClass = Class.forName(
            "ca.spottedleaf.moonrise.patches.chunk_system.scheduling.ThreadedTicketLevelPropagator$Propagator"
        );
        Class<?> sectionClass = Class.forName(
            "ca.spottedleaf.moonrise.patches.chunk_system.scheduling.ThreadedTicketLevelPropagator$Section"
        );
        Constructor<?> propCtor = propClass.getDeclaredConstructor();
        propCtor.setAccessible(true);
        Constructor<?> secCtor = sectionClass.getDeclaredConstructor(int.class, int.class);
        secCtor.setAccessible(true);

        Method setupEncodeOffset = propClass.getDeclaredMethod("setupEncodeOffset", int.class, int.class);
        setupEncodeOffset.setAccessible(true);
        Method appendIncrease = propClass.getDeclaredMethod("appendToIncreaseQueue", long.class);
        appendIncrease.setAccessible(true);
        Method performIncrease = propClass.getDeclaredMethod("performIncrease");
        performIncrease.setAccessible(true);

        Field sectionsField = propClass.getDeclaredField("sections");
        sectionsField.setAccessible(true);
        Field encodeOffsetXField = propClass.getDeclaredField("encodeOffsetX");
        encodeOffsetXField.setAccessible(true);
        Field encodeOffsetZField = propClass.getDeclaredField("encodeOffsetZ");
        encodeOffsetZField.setAccessible(true);
        Field sectionIndexOffsetField = propClass.getDeclaredField("sectionIndexOffset");
        sectionIndexOffsetField.setAccessible(true);
        Field updatedPositionsField = propClass.getDeclaredField("updatedPositions");
        updatedPositionsField.setAccessible(true);
        Field levelsField = sectionClass.getDeclaredField("levels");
        levelsField.setAccessible(true);

        Object prop = propCtor.newInstance();
        setupEncodeOffset.invoke(prop, 0, 0);
        int encX = encodeOffsetXField.getInt(prop);
        int encZ = encodeOffsetZField.getInt(prop);
        int secOffset = sectionIndexOffsetField.getInt(prop);
        Object[] sections = (Object[]) sectionsField.get(prop);
        Object section = secCtor.newInstance(0, 0);
        sections[secOffset] = section; // sectionX=0, sectionZ=0; neighbor slots remain null.

        final long flagWriteLevel = 1L << 62;
        final long flagRecheckLevel = Long.MIN_VALUE;
        int posX = 10;
        int posZ = 12;
        long writeEntry = ((long) (posX + encX) & 511L)
            | (((long) (posZ + encZ) & 511L) << 9)
            | ((5L & 63L) << 18)
            | flagWriteLevel;
        // Also enqueue a write targeting a null neighbor section (sectionX=1, posX=70) — must skip without NPE.
        long nullSectionEntry = ((long) (70 + encX) & 511L)
            | (((long) (posZ + encZ) & 511L) << 9)
            | ((5L & 63L) << 18)
            | flagWriteLevel;
        // And a recheck with mismatched level (4 != 5) — must skip cleanly.
        long staleRecheckEntry = ((long) (posX + encX) & 511L)
            | (((long) (posZ + encZ) & 511L) << 9)
            | ((4L & 63L) << 18)
            | flagRecheckLevel;

        appendIncrease.invoke(prop, writeEntry);
        appendIncrease.invoke(prop, nullSectionEntry);
        appendIncrease.invoke(prop, staleRecheckEntry);
        performIncrease.invoke(prop);

        short[] levels = (short[]) levelsField.get(section);
        int localIdx = (posX & 63) | ((posZ & 63) << 6);
        checkEq(5, levels[localIdx] & 0xFF, "Propagator direct sectionsArray write");
        Long2ByteLinkedOpenHashMap updated = (Long2ByteLinkedOpenHashMap) updatedPositionsField.get(prop);
        checkEq((byte) 5, updated.get(CoordinateUtils.getChunkKey(posX, posZ)), "updatedPositions recorded level 5");
        check(!updated.containsKey(CoordinateUtils.getChunkKey(70, posZ)), "null section skipped cleanly");

        // 2. PalettedContainer.ulyx$getDataAcquire + ulyx$getFromData and LevelChunk.getBlockStateFinal.
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState stone = Blocks.STONE.defaultBlockState();
        Strategy<BlockState> strategy = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
        PalettedContainer<BlockState> container = new PalettedContainer<>(air, strategy);
        container.set(3, 5, 7, stone);

        PalettedContainer.Data<BlockState> data = container.ulyx$getDataAcquire();
        check(data != null, "ulyx$getDataAcquire returns non-null Data");
        int stoneIdx = (5 << 8) | (7 << 4) | 3;
        int airIdx = (5 << 8) | (8 << 4) | 3;
        checkSame(stone, container.ulyx$getFromData(data, stoneIdx), "ulyx$getFromData reads stone");
        checkSame(air, container.ulyx$getFromData(data, airIdx), "ulyx$getFromData reads air");
        checkSame(stone, container.get(stoneIdx), "PalettedContainer.get matches ulyx$getFromData");

        LevelChunkSection nonEmptySection = new LevelChunkSection(container, null);
        LevelChunkSection emptySection = new LevelChunkSection(new PalettedContainer<>(air, strategy), null);

        LevelChunk chunk = (LevelChunk) UNSAFE.allocateInstance(LevelChunk.class);
        Field minSectionField = LevelChunk.class.getDeclaredField("minSection");
        minSectionField.setAccessible(true);
        minSectionField.setInt(chunk, -4);
        Field chunkSectionsField = ChunkAccess.class.getDeclaredField("sections");
        chunkSectionsField.setAccessible(true);
        LevelChunkSection[] chunkSections = new LevelChunkSection[2];
        chunkSections[0] = emptySection;    // section index 0 -> y in [-64, -49]
        chunkSections[1] = nonEmptySection; // section index 1 -> y in [-48, -33]
        chunkSectionsField.set(chunk, chunkSections);

        checkSame(air, chunk.getBlockStateFinal(3, -65, 7), "below minSection returns AIR");
        checkSame(air, chunk.getBlockStateFinal(3, -32, 7), "above max section returns AIR");
        checkSame(air, chunk.getBlockStateFinal(3, -59, 7), "empty section returns AIR");
        checkSame(stone, chunk.getBlockStateFinal(3, -43, 7), "non-empty section returns STONE at local (3,5,7)");
        checkSame(air, chunk.getBlockStateFinal(3, -43, 8), "non-empty section returns AIR at local (3,5,8)");

        OUT.println("OK: ThreadedTicketLevelPropagator + PalettedContainer + LevelChunk.getBlockStateFinal");
    }

    private static long median(long[] samples) {
        long[] copy = samples.clone();
        Arrays.sort(copy);
        return copy[copy.length / 2];
    }

    private static void runAbbaBench(String name, String labelA, Runnable opA, String labelB, Runnable opB, int opsPerSample) {
        // Warmup
        for (int i = 0; i < 6; i++) {
            opA.run();
            opB.run();
        }
        final int rounds = 6; // ABBA = 2 samples per round -> 12 samples each
        long[] a = new long[rounds * 2];
        long[] b = new long[rounds * 2];
        int ai = 0;
        int bi = 0;
        for (int r = 0; r < rounds; r++) {
            long t0 = System.nanoTime();
            opA.run();
            a[ai++] = System.nanoTime() - t0;

            t0 = System.nanoTime();
            opB.run();
            b[bi++] = System.nanoTime() - t0;

            t0 = System.nanoTime();
            opB.run();
            b[bi++] = System.nanoTime() - t0;

            t0 = System.nanoTime();
            opA.run();
            a[ai++] = System.nanoTime() - t0;
        }
        double nsA = median(a) / (double) opsPerSample;
        double nsB = median(b) / (double) opsPerSample;
        OUT.printf(
            Locale.ROOT,
            "BENCH [%s]: %s=%.2f ns/op, %s=%.2f ns/op (ratio %.2fx)%n",
            name,
            labelA,
            nsA,
            labelB,
            nsB,
            nsA / Math.max(0.001, nsB)
        );
    }

    private static boolean scanAllZero(byte[] data) {
        for (byte b : data) {
            if (b != 0) {
                return false;
            }
        }
        return true;
    }

    private static void runBenchmarks() {
        final int ops = 10_000;

        // 1. BinaryGoalSet vs ObjectLinkedOpenHashSet iteration scan (12 goals).
        BinaryGoalSet binSet = new BinaryGoalSet();
        Set<WrappedGoal> linkedSet = new ObjectLinkedOpenHashSet<>();
        for (int i = 0; i < 12; i++) {
            WrappedGoal g = wrapped((i * 7) % 5, "b" + i);
            binSet.add(g);
            linkedSet.add(g);
        }
        runAbbaBench(
            "GoalSet-iter12",
            "ObjectLinkedOpenHashSet",
            () -> {
                long acc = 0;
                for (int i = 0; i < ops; i++) {
                    for (WrappedGoal g : linkedSet) {
                        acc += g.getPriority();
                    }
                }
                blackhole = acc;
            },
            "BinaryGoalSet[]",
            () -> {
                long acc = 0;
                WrappedGoal[] elems = binSet.elements();
                int sz = binSet.size();
                for (int i = 0; i < ops; i++) {
                    for (int j = 0; j < sz; j++) {
                        acc += elems[j].getPriority();
                    }
                }
                blackhole = acc;
            },
            ops
        );

        // 2. EvictingRingList(128) vs ArrayList(128) bounded eviction.
        EvictingRingList<Integer> ring = new EvictingRingList<>(128);
        List<Integer> arrayList = new ArrayList<>(128);
        Integer payload = 42;
        runAbbaBench(
            "Evict128-add",
            "ArrayList",
            () -> {
                arrayList.clear();
                for (int i = 0; i < ops; i++) {
                    if (arrayList.size() == 128) {
                        arrayList.remove(0);
                    }
                    arrayList.add(payload);
                }
                blackhole = arrayList.size();
            },
            "EvictingRingList",
            () -> {
                ring.clear();
                for (int i = 0; i < ops; i++) {
                    ring.add(payload);
                }
                blackhole = ring.size();
            },
            ops
        );

        // 3. SWMRNibbleArray.getSaveState() cached all-zero vs uncached byte[2048] scan.
        byte[] zeroData = new byte[SWMRNibbleArray.ARRAY_SIZE];
        SWMRNibbleArray nibble = new SWMRNibbleArray(zeroData, 2);
        nibble.getSaveState(); // prime cache
        runAbbaBench(
            "SWMR-getSaveState-zero",
            "uncached-scan+alloc",
            () -> {
                Object last = null;
                for (int i = 0; i < ops; i++) {
                    boolean zero = scanAllZero(zeroData);
                    last = new SWMRNibbleArray.SaveState(zero ? null : zeroData.clone(), zero ? 1 : 2);
                }
                objectSink = last;
            },
            "cached-getSaveState",
            () -> {
                Object last = null;
                for (int i = 0; i < ops; i++) {
                    last = nibble.getSaveState();
                }
                objectSink = last;
            },
            ops
        );
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        testBinaryGoalSet();
        testGoalSelector();
        testEvictingRingList();
        testSWMRNibbleArray();
        testSensing();
        testLocalMobCapCounts();
        testSortedArraySetRemoveIf();
        testPropagatorAndChunkAccess();
        runBenchmarks();

        OUT.println("PASS: LeafCoreOptimizationsRegression");
    }
}
