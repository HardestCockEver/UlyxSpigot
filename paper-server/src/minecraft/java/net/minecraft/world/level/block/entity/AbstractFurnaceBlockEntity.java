package net.minecraft.world.level.block.entity;

import com.google.common.collect.Lists;
import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntMap.Entry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.RecipeCraftingHolder;
import net.minecraft.world.inventory.StackedContentsCompatible;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.RecipeManager.CachedCheck;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.entity.CraftHumanEntity;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.ExperienceOrb.SpawnReason;
import org.bukkit.event.block.BlockExpEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.FurnaceStartSmeltEvent;
import org.bukkit.inventory.CookingRecipe;
import org.jspecify.annotations.Nullable;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public abstract class AbstractFurnaceBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, RecipeCraftingHolder, StackedContentsCompatible {
    protected static final int SLOT_INPUT = 0;
    protected static final int SLOT_FUEL = 1;
    protected static final int SLOT_RESULT = 2;
    public static final int DATA_LIT_TIME = 0;
    private static final int[] SLOTS_FOR_UP = new int[]{0};
    private static final int[] SLOTS_FOR_DOWN = new int[]{2, 1};
    private static final int[] SLOTS_FOR_SIDES = new int[]{1};
    public static final int DATA_LIT_DURATION = 1;
    public static final int DATA_COOKING_PROGRESS = 2;
    public static final int DATA_COOKING_TOTAL_TIME = 3;
    public static final int NUM_DATA_VALUES = 4;
    public static final int BURN_TIME_STANDARD = 200;
    public static final int BURN_COOL_SPEED = 2;
    private static final Codec<Map<ResourceKey<Recipe<?>>, Integer>> RECIPES_USED_CODEC = Codec.unboundedMap(Recipe.KEY_CODEC, Codec.INT);
    private static final short DEFAULT_COOKING_TIMER = 0;
    private static final short DEFAULT_COOKING_TOTAL_TIME = 0;
    private static final short DEFAULT_LIT_TIME_REMAINING = 0;
    private static final short DEFAULT_LIT_TOTAL_TIME = 0;
    protected NonNullList<ItemStack> items = NonNullList.withSize(3, ItemStack.EMPTY);
    public int litTimeRemaining;
    int litTotalTime;
    public int cookingTimer;
    public int cookingTotalTime;
    private int idleProbeDelay;
    private long lastIdleProbe;
    private ItemStack idleInputSnapshot = ItemStack.EMPTY;
    private ItemStack idleFuelSnapshot = ItemStack.EMPTY;
    private ItemStack idleResultSnapshot = ItemStack.EMPTY;
    private int idleMaxStack = -1;
    private boolean idleBlockedOnFuel;
    private @Nullable Object idleRecipeMap;
    private int idleRecipeCount = -1;
    private @Nullable Object idleRecipeProperties;
    private @Nullable FuelValues idleFuelValues;
    protected final ContainerData dataAccess = new ContainerData() {
        public int get(int index) {
            switch (index) {
                case 0:
                    return AbstractFurnaceBlockEntity.this.litTimeRemaining;
                case 1:
                    return AbstractFurnaceBlockEntity.this.litTotalTime;
                case 2:
                    return AbstractFurnaceBlockEntity.this.cookingTimer;
                case 3:
                    return AbstractFurnaceBlockEntity.this.cookingTotalTime;
                default:
                    return 0;
            }
        }

        public void set(int index, int value) {
            AbstractFurnaceBlockEntity.this.wakeFromIdle();
            switch (index) {
                case 0:
                    AbstractFurnaceBlockEntity.this.litTimeRemaining = value;
                    break;
                case 1:
                    AbstractFurnaceBlockEntity.this.litTotalTime = value;
                    break;
                case 2:
                    AbstractFurnaceBlockEntity.this.cookingTimer = value;
                    break;
                case 3:
                    AbstractFurnaceBlockEntity.this.cookingTotalTime = value;
            }
        }

        public int getCount() {
            return 4;
        }
    };
    public final Reference2IntOpenHashMap<ResourceKey<Recipe<?>>> recipesUsed = new Reference2IntOpenHashMap();
    private final CachedCheck<SingleRecipeInput, ? extends AbstractCookingRecipe> quickCheck;
    public final RecipeType<? extends AbstractCookingRecipe> recipeType;
    public double cookSpeedMultiplier = 1.0;
    private int maxStack = 99;
    public List<HumanEntity> transaction = new ArrayList<>();

    protected AbstractFurnaceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState, RecipeType<? extends AbstractCookingRecipe> recipeType) {
        super(type, pos, blockState);
        this.quickCheck = RecipeManager.createCheck(recipeType);
        this.recipeType = recipeType;
    }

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
        this.wakeFromIdle();
    }

    private boolean isLit() {
        return this.litTimeRemaining > 0;
    }

    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.wakeFromIdle();
        this.items = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, this.items);
        this.cookingTimer = input.getShortOr("cooking_time_spent", (short)0);
        this.cookingTotalTime = input.getShortOr("cooking_total_time", (short)0);
        this.litTimeRemaining = input.getShortOr("lit_time_remaining", (short)0);
        this.litTotalTime = input.getShortOr("lit_total_time", (short)0);
        this.recipesUsed.clear();
        this.recipesUsed.putAll(input.read("RecipesUsed", RECIPES_USED_CODEC).orElse(Map.of()));
        this.cookSpeedMultiplier = input.getDoubleOr("Paper.CookSpeedMultiplier", 1.0);
    }

    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putShort("cooking_time_spent", (short)this.cookingTimer);
        output.putShort("cooking_total_time", (short)this.cookingTotalTime);
        output.putShort("lit_time_remaining", (short)this.litTimeRemaining);
        output.putShort("lit_total_time", (short)this.litTotalTime);
        output.putDouble("Paper.CookSpeedMultiplier", this.cookSpeedMultiplier);
        ContainerHelper.saveAllItems(output, this.items);
        output.store("RecipesUsed", RECIPES_USED_CODEC, this.recipesUsed);
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, AbstractFurnaceBlockEntity furnace) {
        boolean isLit = furnace.isLit();
        boolean flag = false;
        if (furnace.isLit()) {
            furnace.litTimeRemaining--;
        }

        ItemStack itemStack = (ItemStack)furnace.items.get(1);
        ItemStack itemStack1 = (ItemStack)furnace.items.get(0);
        boolean flag1 = !itemStack1.isEmpty();
        boolean flag2 = !itemStack.isEmpty();
        int idleCap = UlyxConfig.idleFurnaceMaxTicks();
        long tickClock = 0L;
        boolean clockSampled = false;
        if (idleCap <= 1) {
            if (furnace.idleProbeDelay != 0) {
                furnace.wakeFromIdle();
            }
        } else if (isLit == furnace.isLit() && furnace.cookingTimer == 0) {
            if (furnace.isLit() && !flag1) {
                furnace.cookSpeedMultiplier = Math.max(0.01, UlyxConfig.getBehaviorCookSpeedMultiplier());
                if (furnace.idleProbeDelay != 0) {
                    furnace.wakeFromIdle();
                }
                return;
            }
            if (!furnace.isLit() && (!flag1 || !flag2)) {
                if (furnace.idleProbeDelay != 0) {
                    furnace.wakeFromIdle();
                }
                return;
            }
            tickClock = furnaceClock(level);
            clockSampled = true;
            if (furnace.waitingForIdleProbe(tickClock, idleCap)) {
                if (furnace.matchesIdleState(level, itemStack1, itemStack, (ItemStack)furnace.items.get(2))) {
                    furnace.cookSpeedMultiplier = Math.max(0.01, UlyxConfig.getBehaviorCookSpeedMultiplier());
                    return;
                }
                furnace.wakeFromIdle();
            }
        } else if (furnace.idleProbeDelay != 0) {
            furnace.wakeFromIdle();
        }

        if (furnace.isLit() || flag2 && flag1) {
            SingleRecipeInput singleRecipeInput = new SingleRecipeInput(itemStack1);
            RecipeHolder<? extends AbstractCookingRecipe> recipeHolder;
            if (flag1) {
                recipeHolder = (RecipeHolder<? extends AbstractCookingRecipe>)furnace.quickCheck.getRecipeFor(singleRecipeInput, level).orElse(null);
            } else {
                recipeHolder = null;
            }

            int maxStackSize = furnace.getMaxStackSize();
            furnace.cookSpeedMultiplier = Math.max(0.01, UlyxConfig.getBehaviorCookSpeedMultiplier());
            boolean attemptedFuelBurn = false;
            if (!furnace.isLit() && canBurn(level.registryAccess(), recipeHolder, singleRecipeInput, furnace.items, maxStackSize)) {
                attemptedFuelBurn = true;
                CraftItemStack fuel = CraftItemStack.asCraftMirror(itemStack);
                FurnaceBurnEvent furnaceBurnEvent = new FurnaceBurnEvent(
                    CraftBlock.at(level, pos), fuel, furnace.getBurnDuration(level.fuelValues(), itemStack)
                );
                if (!furnaceBurnEvent.callEvent()) {
                    furnace.wakeFromIdle();
                    return;
                }

                furnace.litTimeRemaining = furnaceBurnEvent.getBurnTime();
                furnace.litTotalTime = furnace.litTimeRemaining;
                if (furnace.isLit() && furnaceBurnEvent.isBurning()) {
                    flag = true;
                    if (flag2 && furnaceBurnEvent.willConsumeFuel()) {
                        Item item = itemStack.getItem();
                        itemStack.shrink(1);
                        if (itemStack.isEmpty()) {
                            furnace.items.set(1, item.getCraftingRemainder());
                        }
                    }
                }
            }

            if (furnace.isLit() && canBurn(level.registryAccess(), recipeHolder, singleRecipeInput, furnace.items, maxStackSize)) {
                if (recipeHolder != null && furnace.cookingTimer == 0) {
                    CraftItemStack source = CraftItemStack.asCraftMirror((ItemStack)furnace.items.get(0));
                    CookingRecipe<?> recipe = (CookingRecipe<?>)recipeHolder.toBukkitRecipe();
                    FurnaceStartSmeltEvent event = new FurnaceStartSmeltEvent(
                        CraftBlock.at(level, pos), source, recipe, getTotalCookTime(level, furnace, furnace.recipeType, furnace.cookSpeedMultiplier)
                    );
                    event.callEvent();
                    furnace.cookingTotalTime = event.getTotalCookTime();
                }

                furnace.cookingTimer++;
                if (furnace.cookingTimer >= furnace.cookingTotalTime) {
                    furnace.cookingTimer = 0;
                    furnace.cookingTotalTime = getTotalCookTime(level, furnace, furnace.recipeType, furnace.cookSpeedMultiplier);
                    if (burn(level.registryAccess(), recipeHolder, singleRecipeInput, furnace.items, maxStackSize, level, furnace.worldPosition)) {
                        furnace.setRecipeUsed(recipeHolder);
                    }

                    flag = true;
                }
            } else {
                furnace.cookingTimer = 0;
            }

            if (idleCap > 1 && !flag && isLit == furnace.isLit() && furnace.cookingTimer == 0
                && (furnace.isLit() ? flag1 : (flag1 && flag2))
                && (!attemptedFuelBurn || FurnaceBurnEvent.getHandlerList().getRegisteredListeners().length == 0)) {
                furnace.recordIdleProbe(
                    clockSampled ? tickClock : furnaceClock(level),
                    idleCap,
                    level,
                    (ItemStack)furnace.items.get(0),
                    (ItemStack)furnace.items.get(1),
                    (ItemStack)furnace.items.get(2),
                    attemptedFuelBurn
                );
            } else if (furnace.idleProbeDelay != 0) {
                furnace.wakeFromIdle();
            }
        } else if (!furnace.isLit() && furnace.cookingTimer > 0) {
            furnace.cookingTimer = Mth.clamp(furnace.cookingTimer - 2, 0, furnace.cookingTotalTime);
        }

        if (isLit != furnace.isLit()) {
            flag = true;
            state = (BlockState)state.setValue(AbstractFurnaceBlock.LIT, furnace.isLit());
            level.setBlock(pos, state, 3);
        }

        if (flag) {
            setChanged(level, pos, state);
        }
    }

    private static long furnaceClock(ServerLevel level) {
        MinecraftServer server = level.getServer();
        return server != null && server.getTickCount() > 0 ? server.getTickCount() : level.getGameTime();
    }

    void recordIdleProbe(long gameTime, int maxTicks) {
        this.lastIdleProbe = gameTime;
        this.idleProbeDelay = Math.min(maxTicks, Math.max(1, this.idleProbeDelay * 2));
    }

    private void recordIdleProbe(
        long gameTime,
        int maxTicks,
        ServerLevel level,
        ItemStack input,
        ItemStack fuel,
        ItemStack result,
        boolean blockedOnFuel
    ) {
        this.recordIdleProbe(gameTime, maxTicks);
        if (!ItemStack.matches(input, this.idleInputSnapshot)) {
            this.idleInputSnapshot = input.isEmpty() ? ItemStack.EMPTY : input.copy();
        }
        if (!ItemStack.matches(fuel, this.idleFuelSnapshot)) {
            this.idleFuelSnapshot = fuel.isEmpty() ? ItemStack.EMPTY : fuel.copy();
        }
        if (!ItemStack.matches(result, this.idleResultSnapshot)) {
            this.idleResultSnapshot = result.isEmpty() ? ItemStack.EMPTY : result.copy();
        }
        this.idleMaxStack = this.maxStack;
        this.idleBlockedOnFuel = blockedOnFuel;
        RecipeManager recipes = level.recipeAccess();
        this.idleRecipeMap = recipes.recipes;
        this.idleRecipeCount = recipes.recipes.byKey.size();
        this.idleRecipeProperties = recipes.getSynchronizedItemProperties();
        this.idleFuelValues = level.fuelValues();
    }

    boolean waitingForIdleProbe(long gameTime, int maxTicks) {
        if (this.idleProbeDelay <= 0 || maxTicks <= 1) {
            return false;
        }
        long elapsed = gameTime - this.lastIdleProbe;
        return elapsed > 0 && elapsed < Math.min(this.idleProbeDelay, maxTicks);
    }

    void wakeFromIdle() {
        this.idleProbeDelay = 0;
        this.idleInputSnapshot = ItemStack.EMPTY;
        this.idleFuelSnapshot = ItemStack.EMPTY;
        this.idleResultSnapshot = ItemStack.EMPTY;
        this.idleMaxStack = -1;
        this.idleBlockedOnFuel = false;
        this.idleRecipeMap = null;
        this.idleRecipeCount = -1;
        this.idleRecipeProperties = null;
        this.idleFuelValues = null;
    }

    private boolean matchesIdleState(ServerLevel level, ItemStack input, ItemStack fuel, ItemStack result) {
        RecipeManager recipes = level.recipeAccess();
        return this.idleMaxStack == this.maxStack
            && this.idleRecipeMap == recipes.recipes
            && this.idleRecipeCount == recipes.recipes.byKey.size()
            && this.idleRecipeProperties == recipes.getSynchronizedItemProperties()
            && this.idleFuelValues == level.fuelValues()
            && (!this.idleBlockedOnFuel || FurnaceBurnEvent.getHandlerList().getRegisteredListeners().length == 0)
            && ItemStack.matches(input, this.idleInputSnapshot)
            && ItemStack.matches(fuel, this.idleFuelSnapshot)
            && ItemStack.matches(result, this.idleResultSnapshot);
    }

    private static boolean canBurn(
        RegistryAccess registryAccess,
        @Nullable RecipeHolder<? extends AbstractCookingRecipe> recipe,
        SingleRecipeInput recipeInput,
        NonNullList<ItemStack> items,
        int maxStackSize
    ) {
        if (!((ItemStack)items.get(0)).isEmpty() && recipe != null) {
            ItemStack itemStack = ((AbstractCookingRecipe)recipe.value()).assemble(recipeInput, registryAccess);
            if (itemStack.isEmpty()) {
                return false;
            } else {
                ItemStack itemStack1 = (ItemStack)items.get(2);
                return itemStack1.isEmpty()
                    || ItemStack.isSameItemSameComponents(itemStack1, itemStack)
                        && (
                            itemStack1.getCount() < maxStackSize && itemStack1.getCount() < itemStack1.getMaxStackSize()
                                || itemStack1.getCount() < itemStack.getMaxStackSize()
                        );
            }
        } else {
            return false;
        }
    }

    private static boolean burn(
        RegistryAccess registryAccess,
        @Nullable RecipeHolder<? extends AbstractCookingRecipe> recipe,
        SingleRecipeInput recipeInput,
        NonNullList<ItemStack> items,
        int maxStackSize,
        Level level,
        BlockPos blockPos
    ) {
        if (recipe != null && canBurn(registryAccess, recipe, recipeInput, items, maxStackSize)) {
            ItemStack itemStack = (ItemStack)items.get(0);
            ItemStack itemStack1 = ((AbstractCookingRecipe)recipe.value()).assemble(recipeInput, registryAccess);
            ItemStack itemStack2 = (ItemStack)items.get(2);
            CraftItemStack apiIngredient = CraftItemStack.asCraftMirror(itemStack);
            org.bukkit.inventory.ItemStack apiResult = CraftItemStack.asBukkitCopy(itemStack1);
            FurnaceSmeltEvent furnaceSmeltEvent = new FurnaceSmeltEvent(
                CraftBlock.at(level, blockPos), apiIngredient, apiResult, (CookingRecipe)recipe.toBukkitRecipe()
            );
            if (!furnaceSmeltEvent.callEvent()) {
                return false;
            } else {
                apiResult = furnaceSmeltEvent.getResult();
                ItemStack result = CraftItemStack.asNMSCopy(apiResult);
                if (!result.isEmpty()) {
                    if (itemStack2.isEmpty()) {
                        items.set(2, result.copy());
                    } else {
                        if (!CraftItemStack.asCraftMirror(itemStack2).isSimilar(apiResult)) {
                            return false;
                        }

                        itemStack2.grow(result.getCount());
                    }
                }

                if (itemStack.is(Blocks.WET_SPONGE.asItem()) && !((ItemStack)items.get(1)).isEmpty() && ((ItemStack)items.get(1)).is(Items.BUCKET)) {
                    items.set(1, new ItemStack(Items.WATER_BUCKET));
                }

                itemStack.shrink(1);
                return true;
            }
        } else {
            return false;
        }
    }

    protected int getBurnDuration(FuelValues fuelValues, ItemStack stack) {
        return fuelValues.burnDuration(stack);
    }

    public static int getTotalCookTime(
        @Nullable ServerLevel level, AbstractFurnaceBlockEntity furnace, RecipeType<? extends AbstractCookingRecipe> recipeType, double cookSpeedMultiplier
    ) {
        SingleRecipeInput singleRecipeInput = new SingleRecipeInput(furnace.getItem(0));
        int cookTime = level != null
            ? furnace.quickCheck
                .getRecipeFor(singleRecipeInput, level)
                .map(recipeHolder -> ((AbstractCookingRecipe)recipeHolder.value()).cookingTime())
                .orElse(200)
            : MinecraftServer.getServer()
                .getRecipeManager()
                .getRecipeFor(recipeType, singleRecipeInput, level)
                .map(recipeHolder -> ((AbstractCookingRecipe)recipeHolder.value()).cookingTime())
                .orElse(200);
        return (int)Math.ceil(cookTime / cookSpeedMultiplier);
    }

    public int[] getSlotsForFace(Direction side) {
        if (side == Direction.DOWN) {
            return SLOTS_FOR_DOWN;
        } else {
            return side == Direction.UP ? SLOTS_FOR_UP : SLOTS_FOR_SIDES;
        }
    }

    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        return this.canPlaceItem(index, stack);
    }

    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return direction != Direction.DOWN || index != 1 || stack.is(Items.WATER_BUCKET) || stack.is(Items.BUCKET);
    }

    public int getContainerSize() {
        return this.items.size();
    }

    protected NonNullList<ItemStack> getItems() {
        return this.items;
    }

    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
        this.wakeFromIdle();
    }

    @Override
    public ItemStack removeItem(int index, int count) {
        ItemStack removed = super.removeItem(index, count);
        if (!removed.isEmpty()) {
            this.wakeFromIdle();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int index) {
        ItemStack removed = super.removeItemNoUpdate(index);
        if (!removed.isEmpty()) {
            this.wakeFromIdle();
        }
        return removed;
    }

    @Override
    public void clearContent() {
        this.wakeFromIdle();
        super.clearContent();
    }

    @Override
    public void setChanged() {
        this.wakeFromIdle();
        super.setChanged();
    }

    public void setItem(int index, ItemStack stack) {
        ItemStack itemStack = (ItemStack)this.items.get(index);
        boolean flag = !stack.isEmpty() && ItemStack.isSameItemSameComponents(itemStack, stack);
        this.items.set(index, stack);
        stack.limitSize(this.getMaxStackSize(stack));
        this.wakeFromIdle();
        if (index == 0 && !flag && super.level instanceof ServerLevel serverLevel) {
            this.cookingTotalTime = getTotalCookTime(serverLevel, this, this.recipeType, this.cookSpeedMultiplier);
            this.cookingTimer = 0;
            this.setChanged();
        }
    }

    public boolean canPlaceItem(int index, ItemStack stack) {
        if (index == 2) {
            return false;
        } else if (index != 1) {
            return true;
        } else {
            ItemStack itemStack = (ItemStack)this.items.get(1);
            return super.level.fuelValues().isFuel(stack) || stack.is(Items.BUCKET) && !itemStack.is(Items.BUCKET);
        }
    }

    public void setRecipeUsed(@Nullable RecipeHolder<?> recipe) {
        if (recipe != null) {
            ResourceKey<Recipe<?>> resourceKey = recipe.id();
            this.recipesUsed.addTo(resourceKey, 1);
        }
    }

    public @Nullable RecipeHolder<?> getRecipeUsed() {
        return null;
    }

    public void awardUsedRecipes(Player player, List<ItemStack> items) {
    }

    public void awardUsedRecipesAndPopExperience(ServerPlayer player, ItemStack itemstack, int amount) {
        List<RecipeHolder<?>> recipesToAwardAndPopExperience = this.getRecipesToAwardAndPopExperience(
            player.level(), player.position(), super.worldPosition, player, itemstack, amount
        );
        player.awardRecipes(recipesToAwardAndPopExperience);

        for (RecipeHolder<?> recipeHolder : recipesToAwardAndPopExperience) {
            player.triggerRecipeCrafted(recipeHolder, this.items);
        }

        this.recipesUsed.clear();
    }

    public List<RecipeHolder<?>> getRecipesToAwardAndPopExperience(ServerLevel level, Vec3 popVec) {
        return this.getRecipesToAwardAndPopExperience(level, popVec, super.worldPosition, null, null, 0);
    }

    public List<RecipeHolder<?>> getRecipesToAwardAndPopExperience(
        ServerLevel level, Vec3 popVec, BlockPos blockPos, ServerPlayer serverPlayer, ItemStack itemStack, int amount
    ) {
        List<RecipeHolder<?>> list = Lists.newArrayList();
        ObjectIterator<Entry<ResourceKey<Recipe<?>>>> var8 = this.recipesUsed.reference2IntEntrySet().iterator();

        while (var8.hasNext()) {
            Entry<ResourceKey<Recipe<?>>> entry = var8.next();
            level.recipeAccess()
                .byKey(entry.getKey())
                .ifPresent(
                    recipeHolder -> {
                        if (recipeHolder.value() instanceof AbstractCookingRecipe cookingRecipe) {
                            list.add(recipeHolder);
                            createExperience(
                                level,
                                popVec,
                                entry.getIntValue(),
                                cookingRecipe.experience(),
                                blockPos,
                                serverPlayer,
                                itemStack,
                                amount
                            );
                        }
                    }
                );
        }

        return list;
    }

    private static void createExperience(
        ServerLevel level, Vec3 popVec, int recipeIndex, float experience, BlockPos blockPos, ServerPlayer serverPlayer, ItemStack itemStack, int amount
    ) {
        int floor = Mth.floor(recipeIndex * experience);
        float fraction = Mth.frac(recipeIndex * experience);
        if (fraction != 0.0F && level.random.nextFloat() < fraction) {
            floor++;
        }

        BlockExpEvent event;
        if (amount != 0) {
            event = new FurnaceExtractEvent(serverPlayer.getBukkitEntity(), CraftBlock.at(level, blockPos), itemStack.asBukkitCopy(), amount, floor);
        } else {
            event = new BlockExpEvent(CraftBlock.at(level, blockPos), floor);
        }

        event.callEvent();
        floor = event.getExpToDrop();
        ExperienceOrb.awardWithDirection(level, popVec, Vec3.ZERO, floor, SpawnReason.FURNACE, serverPlayer, null);
    }

    public void fillStackedContents(StackedItemContents stackedContents) {
        stackedContents.accountStack((ItemStack)this.items.get(0));
        stackedContents.accountStack((ItemStack)this.items.get(2));

        for (ItemStack itemStack : this.items) {
            stackedContents.accountStack(itemStack);
        }
    }

    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (super.level instanceof ServerLevel serverLevel) {
            this.getRecipesToAwardAndPopExperience(serverLevel, Vec3.atCenterOf(pos));
        }
    }
}
