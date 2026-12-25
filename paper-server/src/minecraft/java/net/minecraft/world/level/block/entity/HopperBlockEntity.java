package net.minecraft.world.level.block.entity;

import io.papermc.paper.event.inventory.PaperInventoryMoveItemEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.entity.CraftHumanEntity;
import org.bukkit.craftbukkit.inventory.CraftInventory;
import org.bukkit.craftbukkit.inventory.CraftInventoryDoubleChest;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Item;
import org.bukkit.event.entity.EntityRemoveEvent.Cause;
import org.bukkit.event.inventory.HopperInventorySearchEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.inventory.HopperInventorySearchEvent.ContainerType;
import org.bukkit.inventory.Inventory;
import org.jspecify.annotations.Nullable;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.limiters.UlyxRedstoneLimiter;

public class HopperBlockEntity extends RandomizableContainerBlockEntity implements Hopper {
    public static final int MOVE_ITEM_SPEED = 8;
    public static final int HOPPER_CONTAINER_SIZE = 5;
    private static final int[][] CACHED_SLOTS = new int[54][];
    private static final int[] DOUBLE_CHEST_SLOTS = createFlatSlots(54);
    private static final int NO_COOLDOWN_TIME = -1;
    private static final Component DEFAULT_NAME = Component.translatable("container.hopper");
    private NonNullList<ItemStack> items = NonNullList.withSize(5, ItemStack.EMPTY);
    public int cooldownTime = -1;
    private long tickedGameTime;
    private Direction facing;
    public List<HumanEntity> transaction = new ArrayList<>();
    private int maxStack = 99;
    private static final int HOPPER_EMPTY = 0;
    private static final int HOPPER_HAS_ITEMS = 1;
    private static final int HOPPER_IS_FULL = 2;
    public static boolean skipHopperEvents;
    private static boolean skipPullModeEventFire;
    private static boolean skipPushModeEventFire;
    private static final BiPredicate<ItemStack, Integer> STACK_SIZE_TEST = (itemStack, i) -> itemStack.getCount() >= itemStack.getMaxStackSize();
    private static final BiPredicate<ItemStack, Integer> IS_EMPTY_TEST = (itemStack, i) -> itemStack.isEmpty();

    public List<ItemStack> getContents() {
        return this.items;
    }

    public void onOpen(CraftHumanEntity player) {
        this.transaction.add(player);
    }

    public void onClose(CraftHumanEntity player) {
        this.transaction.remove(player);
    }

    public List<HumanEntity> getViewers() {
        return this.transaction;
    }

    public int getMaxStackSize() {
        return this.maxStack;
    }

    public void setMaxStackSize(int size) {
        this.maxStack = size;
    }

    public HopperBlockEntity(BlockPos pos, BlockState blockState) {
        super(BlockEntityType.HOPPER, pos, blockState);
        this.facing = (Direction)blockState.getValue(HopperBlock.FACING);
    }

    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);
        if (!this.tryLoadLootTable(input)) {
            ContainerHelper.loadAllItems(input, this.items);
        }

        this.cooldownTime = input.getIntOr("TransferCooldown", -1);
    }

    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!this.trySaveLootTable(output)) {
            ContainerHelper.saveAllItems(output, this.items);
        }

        output.putInt("TransferCooldown", this.cooldownTime);
    }

    public int getContainerSize() {
        return this.items.size();
    }

    public ItemStack removeItem(int index, int count) {
        this.unpackLootTable(null);
        return ContainerHelper.removeItem(this.getItems(), index, count);
    }

    public void setItem(int index, ItemStack stack) {
        this.unpackLootTable(null);
        this.getItems().set(index, stack);
        stack.limitSize(this.getMaxStackSize(stack));
    }

    public void setBlockState(BlockState blockState) {
        super.setBlockState(blockState);
        this.facing = (Direction)blockState.getValue(HopperBlock.FACING);
    }

    protected Component getDefaultName() {
        return DEFAULT_NAME;
    }

    public static void pushItemsTick(Level level, BlockPos pos, BlockState state, HopperBlockEntity blockEntity) {
        blockEntity.cooldownTime--;
        blockEntity.tickedGameTime = level.getGameTime();
        if (UlyxRedstoneLimiter.tryAcquireHopper(level)) {
            if (!blockEntity.isOnCooldown()) {
                blockEntity.setCooldown(0);
                tryMoveItems(level, pos, state, blockEntity, null);
            }
        }
    }

    private static int getFullState(HopperBlockEntity hopper) {
        hopper.unpackLootTable(null);
        List<ItemStack> hopperItems = hopper.items;
        boolean empty = true;
        boolean full = true;
        int i = 0;

        for (int len = hopperItems.size(); i < len; i++) {
            ItemStack stack = hopperItems.get(i);
            if (stack.isEmpty()) {
                full = false;
            } else {
                if (!full) {
                    return 1;
                }

                empty = false;
                if (stack.getCount() != stack.getMaxStackSize()) {
                    return 1;
                }
            }
        }

        return empty ? 0 : (full ? 2 : 1);
    }

    private enum PushResult { SKIPPED, MOVED, FULL_TARGET }

    private static void tryMoveItems(Level level, BlockPos pos, BlockState state, HopperBlockEntity blockEntity, @Nullable ItemEntity pickup) {
        PushResult push = PushResult.SKIPPED;
        if (!level.isClientSide() && !blockEntity.isOnCooldown() && (Boolean)state.getValue(HopperBlock.ENABLED)) {
            int fullState = getFullState(blockEntity);
            if (fullState != HOPPER_EMPTY) {
                push = ejectItems(level, pos, blockEntity);
            }

            boolean moved = push == PushResult.MOVED;
            if (fullState != HOPPER_IS_FULL || moved) {
                moved |= pickup == null ? suckInItems(level, blockEntity) : addItem(blockEntity, pickup);
            }
            if (moved) {
                blockEntity.setCooldown(level.spigotConfig.hopperTransfer);
                setChanged(level, pos, state);
                return;
            }
        }

        // A full output must not prevent this tick's pull or replace a successful transfer's cooldown.
        int check = pickup == null ? blockEntity.level.spigotConfig.hopperCheck : 0;
        int throttle = push == PushResult.FULL_TARGET && UlyxConfig.isHopperOptimizationEnabled()
            ? UlyxConfig.getThrottleFullTargetContainer() : 0;
        if (throttle > 0) {
            blockEntity.setCooldown(Math.max(blockEntity.cooldownTime, Math.max(check, throttle)));
        } else if (check > 1) {
            blockEntity.setCooldown(check);
        }
    }

    private boolean inventoryFull() {
        for (ItemStack itemStack : this.items) {
            if (itemStack.isEmpty() || itemStack.getCount() != itemStack.getMaxStackSize()) {
                return false;
            }
        }

        return true;
    }

    private static boolean hopperPush(Level level, Container destination, Direction direction, HopperBlockEntity hopper) {
        skipPushModeEventFire = skipHopperEvents;
        boolean foundItem = false;

        for (int i = 0; i < hopper.getContainerSize(); i++) {
            ItemStack item = hopper.getItem(i);
            if (!item.isEmpty()) {
                foundItem = true;
                ItemStack movedItem = item;
                int originalItemCount = item.getCount();
                int movedItemCount = Math.min(level.spigotConfig.hopperAmount, originalItemCount);
                item.setCount(movedItemCount);
                if (!skipPushModeEventFire) {
                    movedItem = callPushMoveEvent(destination, item, hopper);
                    if (movedItem == null) {
                        item.setCount(originalItemCount);
                        return false;
                    }
                }

                ItemStack remainingItem = addItem(hopper, destination, movedItem, direction);
                int remainingItemCount = remainingItem.getCount();
                if (remainingItemCount != movedItemCount) {
                    ItemStack origItemStack = item.copy(true);
                    origItemStack.setCount(originalItemCount);
                    if (!origItemStack.isEmpty()) {
                        origItemStack.setCount(originalItemCount - movedItemCount + remainingItemCount);
                    }

                    hopper.setItem(i, origItemStack);
                    destination.setChanged();
                    return true;
                }

                item.setCount(originalItemCount);
            }
        }

        if (foundItem && level.paperConfig().hopper.cooldownWhenFull) {
            hopper.setCooldown(level.spigotConfig.hopperTransfer);
        }

        return false;
    }

    private static boolean hopperPull(Level level, Hopper hopper, Container container, ItemStack origItemStack, int i) {
        ItemStack movedItem = origItemStack;
        int originalItemCount = origItemStack.getCount();
        int movedItemCount = Math.min(level.spigotConfig.hopperAmount, originalItemCount);
        container.setChanged();
        origItemStack.setCount(movedItemCount);
        if (!skipPullModeEventFire) {
            movedItem = callPullMoveEvent(hopper, container, origItemStack);
            if (movedItem == null) {
                origItemStack.setCount(originalItemCount);
                return true;
            }
        }

        ItemStack remainingItem = addItem(container, hopper, movedItem, null);
        int remainingItemCount = remainingItem.getCount();
        if (remainingItemCount != movedItemCount) {
            origItemStack = origItemStack.copy(true);
            origItemStack.setCount(originalItemCount);
            if (!origItemStack.isEmpty()) {
                origItemStack.setCount(originalItemCount - movedItemCount + remainingItemCount);
            }

            BlockEntity.ignoreBlockEntityUpdates = true;
            container.setItem(i, origItemStack);
            BlockEntity.ignoreBlockEntityUpdates = false;
            container.setChanged();
            return true;
        } else {
            origItemStack.setCount(originalItemCount);
            if (level.paperConfig().hopper.cooldownWhenFull) {
                applyCooldown(hopper);
            }

            return false;
        }
    }

    private static @Nullable ItemStack callPushMoveEvent(Container destination, ItemStack itemStack, HopperBlockEntity hopper) {
        Inventory destinationInventory = getInventory(destination);
        PaperInventoryMoveItemEvent event = new PaperInventoryMoveItemEvent(
            hopper.getOwner(false).getInventory(), CraftItemStack.asCraftMirror(itemStack), destinationInventory, true
        );
        boolean result = event.callEvent();
        if (!event.calledGetItem && !event.calledSetItem) {
            skipPushModeEventFire = true;
        }

        if (!result) {
            applyCooldown(hopper);
            return null;
        } else {
            return event.calledSetItem ? CraftItemStack.asNMSCopy(event.getItem()) : itemStack;
        }
    }

    private static @Nullable ItemStack callPullMoveEvent(Hopper hopper, Container container, ItemStack itemstack) {
        Inventory sourceInventory = getInventory(container);
        Inventory destination = getInventory(hopper);
        PaperInventoryMoveItemEvent event = new PaperInventoryMoveItemEvent(sourceInventory, CraftItemStack.asCraftMirror(itemstack), destination, false);
        boolean result = event.callEvent();
        if (!event.calledGetItem && !event.calledSetItem) {
            skipPullModeEventFire = true;
        }

        if (!result) {
            applyCooldown(hopper);
            return null;
        } else {
            return event.calledSetItem ? CraftItemStack.asNMSCopy(event.getItem()) : itemstack;
        }
    }

    private static Inventory getInventory(Container container) {
        Inventory sourceInventory;
        if (container instanceof CompoundContainer compoundContainer) {
            sourceInventory = new CraftInventoryDoubleChest(compoundContainer);
        } else if (container instanceof BlockEntity blockEntity) {
            sourceInventory = blockEntity.getOwner(false).getInventory();
        } else if (container.getOwner() != null) {
            sourceInventory = container.getOwner().getInventory();
        } else {
            sourceInventory = new CraftInventory(container);
        }

        return sourceInventory;
    }

    private static void applyCooldown(Hopper hopper) {
        if (hopper instanceof HopperBlockEntity blockEntity && blockEntity.getLevel() != null) {
            blockEntity.setCooldown(blockEntity.getLevel().spigotConfig.hopperTransfer);
        }
    }

    private static boolean allMatch(Container container, Direction direction, BiPredicate<ItemStack, Integer> test) {
        if (container instanceof WorldlyContainer) {
            for (int slot : ((WorldlyContainer)container).getSlotsForFace(direction)) {
                if (!test.test(container.getItem(slot), slot)) {
                    return false;
                }
            }
        } else {
            int size = container.getContainerSize();

            for (int slotx = 0; slotx < size; slotx++) {
                if (!test.test(container.getItem(slotx), slotx)) {
                    return false;
                }
            }
        }

        return true;
    }

    private static boolean anyMatch(Container container, Direction direction, BiPredicate<ItemStack, Integer> test) {
        if (container instanceof WorldlyContainer) {
            for (int slot : ((WorldlyContainer)container).getSlotsForFace(direction)) {
                if (test.test(container.getItem(slot), slot)) {
                    return true;
                }
            }
        } else {
            int size = container.getContainerSize();

            for (int slotx = 0; slotx < size; slotx++) {
                if (test.test(container.getItem(slotx), slotx)) {
                    return true;
                }
            }
        }

        return true;
    }

    private static PushResult ejectItems(Level level, BlockPos pos, HopperBlockEntity blockEntity) {
        Container attachedContainer = getAttachedContainer(level, pos, blockEntity);
        if (attachedContainer == null) {
            return PushResult.SKIPPED;
        }
        Direction opposite = blockEntity.facing.getOpposite();
        int[] slots = getSlots(attachedContainer, opposite);
        if (slots.length == 0) {
            return PushResult.SKIPPED; // This face exposes no slots; it isn't a full inventory.
        }
        if (isFullContainer(attachedContainer, slots)) {
            return PushResult.FULL_TARGET;
        }
        return hopperPush(level, attachedContainer, opposite, blockEntity) ? PushResult.MOVED : PushResult.SKIPPED;
    }

    private static int[] getSlots(Container container, Direction direction) {
        if (container instanceof WorldlyContainer worldlyContainer) {
            return worldlyContainer.getSlotsForFace(direction);
        } else {
            int containerSize = container.getContainerSize();
            if (containerSize < CACHED_SLOTS.length) {
                int[] ints = CACHED_SLOTS[containerSize];
                if (ints != null) {
                    return ints;
                } else {
                    int[] ints1 = createFlatSlots(containerSize);
                    CACHED_SLOTS[containerSize] = ints1;
                    return ints1;
                }
            } else if (containerSize == DOUBLE_CHEST_SLOTS.length && UlyxConfig.isHopperOptimizationEnabled()) {
                return DOUBLE_CHEST_SLOTS;
            } else {
                return createFlatSlots(containerSize);
            }
        }
    }

    private static int[] createFlatSlots(int size) {
        int[] ints = new int[size];
        int i = 0;

        while (i < ints.length) {
            ints[i] = i++;
        }

        return ints;
    }

    private static boolean isFullContainer(Container container, int[] slots) {
        for (int i : slots) {
            ItemStack item = container.getItem(i);
            if (item.getCount() < item.getMaxStackSize()) {
                return false;
            }
        }

        return true;
    }

    public static boolean suckInItems(Level level, Hopper hopper) {
        BlockPos blockPos = BlockPos.containing(hopper.getLevelX(), hopper.getLevelY() + 1.0, hopper.getLevelZ());
        BlockState blockState = level.getBlockState(blockPos);
        Container sourceContainer = getSourceContainer(level, hopper, blockPos, blockState);
        if (sourceContainer != null) {
            Direction direction = Direction.DOWN;
            skipPullModeEventFire = skipHopperEvents;

            for (int i : getSlots(sourceContainer, direction)) {
                if (tryTakeInItemFromSlot(hopper, sourceContainer, i, direction, level)) {
                    return true;
                }
            }

            return false;
        } else {
            boolean flag = hopper.isGridAligned() && blockState.isCollisionShapeFullBlock(level, blockPos) && !blockState.is(BlockTags.DOES_NOT_BLOCK_HOPPERS);
            if (!flag) {
                for (ItemEntity itemEntity : getItemsAtAndAbove(level, hopper)) {
                    if (addItem(hopper, itemEntity)) {
                        return true;
                    }
                }
            }

            return false;
        }
    }

    private static boolean tryTakeInItemFromSlot(Hopper hopper, Container container, int slot, Direction direction, Level level) {
        ItemStack item = container.getItem(slot);
        return !item.isEmpty() && canTakeItemFromContainer(hopper, container, item, slot, direction) ? hopperPull(level, hopper, container, item, slot) : false;
    }

    public static boolean addItem(Container container, ItemEntity item) {
        boolean flag = false;
        if (InventoryPickupItemEvent.getHandlerList().getRegisteredListeners().length > 0) {
            InventoryPickupItemEvent event = new InventoryPickupItemEvent(getInventory(container), (Item)item.getBukkitEntity());
            if (!event.callEvent()) {
                return false;
            }
        }

        ItemStack itemStack = item.getItem().copy();
        ItemStack itemStack1 = addItem(null, container, itemStack, null);
        if (itemStack1.isEmpty()) {
            flag = true;
            item.setItem(ItemStack.EMPTY);
            item.discard(Cause.PICKUP);
        } else {
            item.setItem(itemStack1);
        }

        return flag;
    }

    public static ItemStack addItem(@Nullable Container source, Container destination, ItemStack stack, @Nullable Direction direction) {
        boolean optimize = UlyxConfig.isHopperOptimizationEnabled();
        if (destination instanceof WorldlyContainer worldlyContainer && direction != null) {
            int[] slotsForFace = worldlyContainer.getSlotsForFace(direction);

            for (int i = 0; i < slotsForFace.length && !stack.isEmpty(); i++) {
                stack = tryMoveInItem(source, destination, stack, slotsForFace[i], direction, optimize);
            }
        } else {
            int containerSize = destination.getContainerSize();

            for (int i = 0; i < containerSize && !stack.isEmpty(); i++) {
                stack = tryMoveInItem(source, destination, stack, i, direction, optimize);
            }
        }

        return stack;
    }

    private static boolean canPlaceItemInContainer(Container container, ItemStack stack, int slot, @Nullable Direction direction) {
        return container.canPlaceItem(slot, stack)
            && !(container instanceof WorldlyContainer worldlyContainer && !worldlyContainer.canPlaceItemThroughFace(slot, stack, direction));
    }

    private static boolean canTakeItemFromContainer(Container source, Container destination, ItemStack stack, int slot, Direction direction) {
        return destination.canTakeItem(source, slot, stack)
            && !(destination instanceof WorldlyContainer worldlyContainer && !worldlyContainer.canTakeItemThroughFace(slot, stack, direction));
    }

    private static ItemStack tryMoveInItem(@Nullable Container source, Container destination, ItemStack stack, int slot, @Nullable Direction direction, boolean optimize) {
        ItemStack item = destination.getItem(slot);
        if (canPlaceItemInContainer(destination, stack, slot, direction)) {
            boolean flag = false;
            // Only inserting into a previously empty hopper needs the receiving hopper cooldown.
            boolean isEmpty = (!optimize || (destination instanceof HopperBlockEntity && item.isEmpty())) && destination.isEmpty();
            if (item.isEmpty()) {
                ItemStack leftover = ItemStack.EMPTY;
                if (!stack.isEmpty() && stack.getCount() > destination.getMaxStackSize()) {
                    leftover = stack;
                    stack = stack.split(destination.getMaxStackSize());
                }

                BlockEntity.ignoreBlockEntityUpdates = true;
                destination.setItem(slot, stack);
                BlockEntity.ignoreBlockEntityUpdates = false;
                stack = leftover;
                flag = true;
            } else if (canMergeItems(item, stack)) {
                int i = Math.min(stack.getMaxStackSize(), destination.getMaxStackSize()) - item.getCount();
                int min = Math.min(stack.getCount(), i);
                stack.shrink(min);
                item.grow(min);
                flag = min > 0;
            }

            if (flag) {
                if (isEmpty && destination instanceof HopperBlockEntity hopperBlockEntity && !hopperBlockEntity.isOnCustomCooldown()) {
                    int min = 0;
                    if (source instanceof HopperBlockEntity hopperBlockEntity1 && hopperBlockEntity.tickedGameTime >= hopperBlockEntity1.tickedGameTime) {
                        min = 1;
                    }

                    hopperBlockEntity.setCooldown(hopperBlockEntity.level.spigotConfig.hopperTransfer - min);
                }

                destination.setChanged();
            }
        }

        return stack;
    }

    private static @Nullable Container runHopperInventorySearchEvent(
        Container container, CraftBlock hopper, CraftBlock searchLocation, ContainerType containerType
    ) {
        HopperInventorySearchEvent event = new HopperInventorySearchEvent(
            container != null ? new CraftInventory(container) : null, containerType, hopper, searchLocation
        );
        event.callEvent();
        return event.getInventory() != null ? ((CraftInventory)event.getInventory()).getInventory() : null;
    }

    private static @Nullable Container getAttachedContainer(Level level, BlockPos pos, HopperBlockEntity blockEntity) {
        BlockPos searchPosition = pos.relative(blockEntity.facing);
        Container inventory = getContainerAt(level, searchPosition);
        if (HopperInventorySearchEvent.getHandlerList().getRegisteredListeners().length == 0) {
            return inventory;
        } else {
            CraftBlock hopper = CraftBlock.at(level, pos);
            CraftBlock searchBlock = CraftBlock.at(level, searchPosition);
            return runHopperInventorySearchEvent(inventory, hopper, searchBlock, ContainerType.DESTINATION);
        }
    }

    private static @Nullable Container getSourceContainer(Level level, Hopper hopper, BlockPos pos, BlockState state) {
        Container inventory = getContainerAt(level, pos, state, hopper.getLevelX(), hopper.getLevelY() + 1.0, hopper.getLevelZ());
        if (HopperInventorySearchEvent.getHandlerList().getRegisteredListeners().length == 0) {
            return inventory;
        } else {
            BlockPos hopperPos = BlockPos.containing(hopper.getLevelX(), hopper.getLevelY(), hopper.getLevelZ());
            CraftBlock hopperBlock = CraftBlock.at(level, hopperPos);
            CraftBlock containerBlock = CraftBlock.at(level, hopperPos.above());
            return runHopperInventorySearchEvent(inventory, hopperBlock, containerBlock, ContainerType.SOURCE);
        }
    }

    public static List<ItemEntity> getItemsAtAndAbove(Level level, Hopper hopper) {
        AABB aabb = hopper.getSuckAabb().move(hopper.getLevelX() - 0.5, hopper.getLevelY() - 0.5, hopper.getLevelZ() - 0.5);
        return level.getEntitiesOfClass(ItemEntity.class, aabb, EntitySelector.ENTITY_STILL_ALIVE);
    }

    public static @Nullable Container getContainerAt(Level level, BlockPos pos) {
        return getContainerAt(level, pos, level.getBlockState(pos), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, true);
    }

    private static @Nullable Container getContainerAt(Level level, BlockPos pos, BlockState state, double x, double y, double z) {
        return getContainerAt(level, pos, state, x, y, z, false);
    }

    private static @Nullable Container getContainerAt(Level level, BlockPos pos, BlockState state, double x, double y, double z, boolean optimizeEntities) {
        Container blockContainer = getBlockContainer(level, pos, state);
        if (blockContainer == null && (!optimizeEntities || !level.paperConfig().hopper.ignoreOccludingBlocks || !state.getBukkitMaterial().isOccluding())) {
            blockContainer = getEntityContainer(level, x, y, z);
        }

        return blockContainer;
    }

    private static @Nullable Container getBlockContainer(Level level, BlockPos pos, BlockState state) {
        if (!level.spigotConfig.hopperCanLoadChunks && !level.hasChunkAt(pos)) {
            return null;
        } else {
            Block block = state.getBlock();
            if (block instanceof WorldlyContainerHolder) {
                return ((WorldlyContainerHolder)block).getContainer(state, level, pos);
            } else if (state.hasBlockEntity() && level.getBlockEntity(pos) instanceof Container container) {
                if (container instanceof ChestBlockEntity && block instanceof ChestBlock) {
                    container = ChestBlock.getContainer((ChestBlock)block, state, level, pos, true);
                }

                return container;
            } else {
                return null;
            }
        }
    }

    private static @Nullable Container getEntityContainer(Level level, double x, double y, double z) {
        // Entity lookup accepts interfaces as class filters, even though its generic signature requires an Entity subtype.
        @SuppressWarnings({"rawtypes", "unchecked"})
        List<Entity> entities = level.getEntitiesOfClass(
            (Class)Container.class, new AABB(x - 0.5, y - 0.5, z - 0.5, x + 0.5, y + 0.5, z + 0.5), EntitySelector.CONTAINER_ENTITY_SELECTOR
        );
        return !entities.isEmpty() ? (Container)entities.get(level.random.nextInt(entities.size())) : null;
    }

    private static boolean canMergeItems(ItemStack stack1, ItemStack stack2) {
        return stack1.getCount() < stack1.getMaxStackSize() && ItemStack.isSameItemSameComponents(stack1, stack2);
    }

    public double getLevelX() {
        return super.worldPosition.getX() + 0.5;
    }

    public double getLevelY() {
        return super.worldPosition.getY() + 0.5;
    }

    public double getLevelZ() {
        return super.worldPosition.getZ() + 0.5;
    }

    public boolean isGridAligned() {
        return true;
    }

    public void setCooldown(int cooldownTime) {
        this.cooldownTime = cooldownTime;
    }

    private boolean isOnCooldown() {
        return this.cooldownTime > 0;
    }

    private boolean isOnCustomCooldown() {
        return this.cooldownTime > 8;
    }

    protected NonNullList<ItemStack> getItems() {
        return this.items;
    }

    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    public static void entityInside(Level level, BlockPos pos, BlockState state, Entity entity, HopperBlockEntity blockEntity) {
        if (entity instanceof ItemEntity itemEntity
            && !itemEntity.getItem().isEmpty()
            && entity.getBoundingBox().move(-pos.getX(), -pos.getY(), -pos.getZ()).intersects(blockEntity.getSuckAabb())) {
            tryMoveItems(level, pos, state, blockEntity, itemEntity);
        }
    }

    protected AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory player) {
        return new HopperMenu(id, player, this);
    }
}
