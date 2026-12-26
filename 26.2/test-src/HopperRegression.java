package net.minecraft.world.level.block.entity;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/** Run on the rebuilt server classpath with its normal runtime libraries. */
public final class HopperRegression {
    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(net.minecraft.data.registries.VanillaRegistries.createLookup())
            .forEach(net.minecraft.core.component.DataComponentInitializers.PendingComponents::apply);
        var hopper = new HopperBlockEntity(BlockPos.ZERO, Blocks.HOPPER.defaultBlockState());
        long now = 100;
        for (int delay : new int[]{1, 2, 4, 8, 16, 32, 40, 40}) {
            hopper.recordIdleProbe(now, 40);
            for (int elapsed = 1; elapsed < delay; elapsed++) {
                check(hopper.waitingForIdleProbe(now + elapsed, 40, 1), "idle deadline too early: " + delay);
            }
            check(!hopper.waitingForIdleProbe(now + delay, 40, 1), "idle deadline too late: " + delay);
            now += delay;
        }
        long lastProbe = now - 40;
        check(!hopper.waitingForIdleProbe(lastProbe + 1, 0, 1), "disabling backoff did not wake");
        check(!hopper.waitingForIdleProbe(lastProbe + 3, 3, 1), "lowering the cap did not shorten the delay");
        check(!hopper.waitingForIdleProbe(lastProbe - 1, 40, 1), "backward clock jump kept hopper asleep");
        check(hopper.waitingForIdleProbe(lastProbe + 36, 40, 3), "Paper check fits inside the deadline");
        check(!hopper.waitingForIdleProbe(lastProbe + 39, 40, 3), "Paper check would overshoot the deadline");

        hopper.setCooldown(17);
        hopper.setItem(0, new ItemStack(Items.DIAMOND, 2));
        check(!hopper.waitingForIdleProbe(lastProbe + 2, 40, 1), "writing a hopper slot did not wake");
        check(hopper.cooldownTime == 17, "waking replaced Paper's cooldown");
        hopper.recordIdleProbe(now, 40);
        check(!hopper.waitingForIdleProbe(now + 1, 40, 1), "wake did not reset the exponential delay");
        hopper.recordIdleProbe(now + 1, 40);
        check(hopper.waitingForIdleProbe(now + 2, 40, 1), "idle delay did not grow again");
        hopper.setBlockState(Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.ENABLED, false));
        check(!hopper.waitingForIdleProbe(now + 2, 40, 1), "redstone state change did not wake");
        check(hopper.cooldownTime == 17, "state change replaced Paper's cooldown");
        check(hopper.removeItem(0, 1).getCount() + hopper.getItem(0).getCount() == 2, "hopper mutation lost items");

        var first = new ChestBlockEntity(BlockPos.ZERO, Blocks.CHEST.defaultBlockState());
        var second = new ChestBlockEntity(BlockPos.ZERO.east(), Blocks.CHEST.defaultBlockState());
        var combined = new CompoundContainer(first, second);
        check(HopperBlockEntity.isEmptyIdleSource(combined), "empty double chest did not qualify");
        var stack = new ItemStack(Items.DIAMOND, 2);
        second.setItem(26, stack);
        check(!HopperBlockEntity.isEmptyIdleSource(combined), "second chest half did not wake");
        stack.setCount(0);
        check(HopperBlockEntity.isEmptyIdleSource(combined), "live slot count was not observed");
        second.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
        check(!HopperBlockEntity.isEmptyIdleSource(combined), "pending loot could be skipped");
        check(second.getLootTable() == BuiltInLootTables.SIMPLE_DUNGEON, "idle check generated loot");
        check(!HopperBlockEntity.isEmptyIdleSource(new SimpleContainer(1)), "unknown inventory could be skipped");
        new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8)
            .println("PASS: hopper backoff deadlines, wake and cooldown isolation, and live double-chest and loot checks");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
