package net.minecraft.world.inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.SharedConstants;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.HashedStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.craftbukkit.inventory.CraftInventory;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.inventory.InventoryView;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

/** Run on the rebuilt server classpath with its normal runtime libraries. */
public final class InventoryRegression {
    public static void main(String[] args) throws ReflectiveOperationException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(net.minecraft.data.registries.VanillaRegistries.createLookup())
            .forEach(net.minecraft.core.component.DataComponentInitializers.PendingComponents::apply);
        var tracking = UlyxConfig.class.getDeclaredField("dirtyInventoryTracking");
        tracking.setAccessible(true);
        boolean original = tracking.getBoolean(null);
        try {
            for (boolean enabled : new boolean[]{false, true}) {
                tracking.setBoolean(null, enabled);
                checkBroadcastChanges(enabled);
                checkCustomHooks();
            }
        } finally {
            tracking.setBoolean(null, original);
        }
        new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8)
            .println("PASS: inventory sync with tracking off and on, Bukkit writes and mirrors, listeners, suppression and forced sync");
    }

    private static void checkBroadcastChanges(boolean enabled) {
        var menu = new TestMenu();
        var sync = new RecordingSynchronizer();
        var inventory = new CraftInventory(menu.container);
        menu.setSynchronizer(sync);
        expect(sync.events, "full:3", "offhand");
        List<String> listenerEvents = new ArrayList<>();
        menu.addSlotListener(new ContainerListener() {
            @Override
            public void slotChanged(AbstractContainerMenu source, int slot, ItemStack stack) {
                listenerEvents.add("slot:" + slot + ":" + stack.getCount());
                if (slot == 0 && stack.getCount() == 2) {
                    inventory.setItem(1, CraftItemStack.asCraftMirror(new ItemStack(Items.STONE)));
                    source.setRemoteSlotUnsafe(2, HashedStack.create(new ItemStack(Items.STONE), component -> 0));
                }
            }

            @Override
            public void dataChanged(AbstractContainerMenu source, int slot, int value) {
                listenerEvents.add("data:" + slot + ":" + value);
            }
        });
        menu.broadcastChanges();
        expect(listenerEvents);
        expect(sync.events);
        // Observe the shortcut on the normal entry point: only the standard listener method checks this snapshot when off.
        boolean[] readByListenerMethod = new boolean[3];
        var stackWalker = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
        var listenerSnapshots = menu.lastSlots;
        menu.lastSlots = new NonNullList<ItemStack>(listenerSnapshots, ItemStack.EMPTY) {
            @Override
            public ItemStack get(int slot) {
                readByListenerMethod[slot] = stackWalker.walk(frames -> frames.anyMatch(frame ->
                    frame.getDeclaringClass() == AbstractContainerMenu.class && frame.getMethodName().equals("triggerSlotListeners")
                ));
                return super.get(slot);
            }
        };
        menu.broadcastChanges();
        expect(listenerEvents);
        expect(sync.events);
        for (int slot = 0; slot < readByListenerMethod.length; slot++) {
            if (readByListenerMethod[slot] == enabled) {
                throw new AssertionError("Unexpected empty slot listener path for slot " + slot + " (enabled=" + enabled + ")");
            }
        }
        menu.lastSlots = listenerSnapshots;

        inventory.setItem(0, CraftItemStack.asCraftMirror(new ItemStack(Items.STONE, 2)));
        menu.broadcastChanges();
        expect(listenerEvents, "slot:0:2", "slot:1:1");
        expect(sync.events, "slot:0:2", "slot:1:1", "slot:2:0");

        var mirror = inventory.getItem(0);
        mirror.setAmount(3);
        menu.broadcastChanges();
        expect(listenerEvents, "slot:0:3");
        expect(sync.events, "slot:0:3");

        menu.container.getItem(0).set(DataComponents.CUSTOM_NAME, Component.literal("Changed in place"));
        menu.broadcastChanges();
        expect(listenerEvents, "slot:0:3");
        expect(sync.events, "slot:0:3");

        menu.suppressRemoteUpdates();
        inventory.setItem(1, null);
        mirror.setAmount(0);
        menu.broadcastChanges();
        expect(listenerEvents, "slot:0:0", "slot:1:0");
        expect(sync.events);
        menu.resumeRemoteUpdates();
        menu.broadcastChanges();
        expect(listenerEvents);
        expect(sync.events, "slot:0:0", "slot:1:0");

        // The same zero-count object can become nonempty again without any call to Slot.set.
        mirror.setAmount(4);
        menu.broadcastChanges();
        expect(listenerEvents, "slot:0:4");
        expect(sync.events, "slot:0:4");

        inventory.setItem(0, null);
        menu.broadcastChanges();
        expect(listenerEvents, "slot:0:0");
        expect(sync.events, "slot:0:0");
        menu.setRemoteSlotUnsafe(0, HashedStack.EMPTY);
        menu.setCarried(new ItemStack(Items.STONE));
        menu.setData(0, 7);
        menu.broadcastChanges();
        expect(listenerEvents, "data:0:7");
        expect(sync.events, "carried:1", "data:0:7");

        menu.suppressRemoteUpdates();
        inventory.setItem(2, CraftItemStack.asCraftMirror(new ItemStack(Items.STONE)));
        menu.broadcastChanges();
        expect(listenerEvents, "slot:2:1");
        expect(sync.events);
        inventory.setItem(2, null);
        menu.resumeRemoteUpdates();
        menu.broadcastChanges();
        expect(listenerEvents, "slot:2:0");
        expect(sync.events);

        menu.suppressRemoteUpdates();
        menu.forceSlot(menu.container, 0);
        menu.broadcastFullState();
        expect(listenerEvents);
        expect(sync.events, "slot:0:0", "full:3", "offhand");
        menu.resumeRemoteUpdates();
        menu.broadcastChanges();
        expect(listenerEvents);
        expect(sync.events);
    }

    private static void checkCustomHooks() {
        List<Integer> listenerCalls = new ArrayList<>();
        var customListener = new TestMenu() {
            @Override
            public void triggerSlotListeners(int slot, ItemStack stack, Supplier<ItemStack> copy) {
                listenerCalls.add(slot);
                super.triggerSlotListeners(slot, stack, copy);
            }
        };
        customListener.broadcastChanges();
        if (!listenerCalls.equals(List.of(0, 1, 2))) {
            throw new AssertionError("Custom slot listener hook did not see every empty slot: " + listenerCalls);
        }

        List<Supplier<ItemStack>> remoteCopies = new ArrayList<>();
        var customRemote = new TestMenu() {
            @Override
            public void synchronizeSlotToRemote(int slot, ItemStack stack, Supplier<ItemStack> copy) {
                remoteCopies.add(copy);
                super.synchronizeSlotToRemote(slot, stack, copy);
            }
        };
        customRemote.broadcastChanges();
        if (remoteCopies.size() != 3 || remoteCopies.stream().distinct().count() != 3) {
            throw new AssertionError("Custom remote hook did not receive a separate supplier for each empty slot");
        }
    }

    private static void expect(List<String> actual, String... expected) {
        if (!actual.equals(List.of(expected))) {
            throw new AssertionError("Expected " + List.of(expected) + " but got " + actual);
        }
        actual.clear();
    }

    private static class TestMenu extends AbstractContainerMenu {
        private final SimpleContainer container = new SimpleContainer(3);

        TestMenu() {
            super(null, 0);
            for (int slot = 0; slot < this.container.getContainerSize(); slot++) {
                this.addSlot(new Slot(this.container, slot, 0, 0));
            }
            this.addDataSlot(DataSlot.standalone());
        }

        @Override
        public ItemStack quickMoveStack(Player player, int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public InventoryView getBukkitView() {
            throw new UnsupportedOperationException();
        }
    }

    private static final class RecordingSynchronizer implements ContainerSynchronizer {
        private final List<String> events = new ArrayList<>();

        @Override
        public RemoteSlot createSlot() {
            return new RemoteSlot.Synchronized(component -> 0);
        }

        @Override
        public void sendInitialData(AbstractContainerMenu menu, List<ItemStack> items, ItemStack carried, int[] values) {
            this.events.add("full:" + items.size());
        }

        @Override
        public void sendSlotChange(AbstractContainerMenu menu, int slot, ItemStack stack) {
            this.events.add("slot:" + slot + ":" + stack.getCount());
        }

        @Override
        public void sendCarriedChange(AbstractContainerMenu menu, ItemStack stack) {
            this.events.add("carried:" + stack.getCount());
        }

        @Override
        public void sendDataChange(AbstractContainerMenu menu, int slot, int value) {
            this.events.add("data:" + slot + ":" + value);
        }

        @Override
        public void sendOffHandSlotChange() {
            this.events.add("offhand");
        }
    }
}
