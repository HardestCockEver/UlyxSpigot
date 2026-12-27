package net.minecraft.world.level.block.entity;

import com.google.common.base.Preconditions;
import io.papermc.paper.plugin.manager.PaperPluginManagerImpl;
import io.papermc.paper.registry.PaperRegistryAccess;
import io.papermc.paper.world.PaperWorldLoader;
import java.io.File;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.RandomSequences;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.SavedDataStorage;
import org.bukkit.Bukkit;
import org.bukkit.GameEvent;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.command.SimpleCommandMap;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.craftbukkit.CraftRegistry;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.bukkit.craftbukkit.inventory.CraftItemFactory;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.tag.CraftBlockTag;
import org.bukkit.craftbukkit.tag.CraftEntityTag;
import org.bukkit.craftbukkit.tag.CraftFluidTag;
import org.bukkit.craftbukkit.tag.CraftGameEventTag;
import org.bukkit.craftbukkit.tag.CraftItemTag;
import org.bukkit.craftbukkit.util.CraftMagicNumbers;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;
import org.bukkit.craftbukkit.util.Versioning;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.FurnaceStartSmeltEvent;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.RegisteredListener;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncDataSaving;
import sun.misc.Unsafe;

/**
 * Behavioral regression suite and Warm-JVM interleaved ABBA microbenchmark for
 * {@code performance.idle-furnace-backoff} across Furnace, BlastFurnace, and Smoker.
 */
public final class FurnaceRegression {
    private static Field idleFurnaceMaxTicksField;
    private static Field cookSpeedMultiplierField;
    private static Field disableAsyncCatcherField;
    private static final Field LIT_TOTAL_TIME_FIELD = resolveLitTotalTimeField();

    private static Field resolveLitTotalTimeField() {
        try {
            Field f = AbstractFurnaceBlockEntity.class.getDeclaredField("litTotalTime");
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    private static int getLitTotalTime(AbstractFurnaceBlockEntity furnace) throws ReflectiveOperationException {
        return LIT_TOTAL_TIME_FIELD.getInt(furnace);
    }

    private static void setLitTotalTime(AbstractFurnaceBlockEntity furnace, int value) throws ReflectiveOperationException {
        LIT_TOTAL_TIME_FIELD.setInt(furnace, value);
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        UlyxConfig.ensureLoaded();
        idleFurnaceMaxTicksField = UlyxConfig.class.getDeclaredField("idleFurnaceMaxTicks");
        idleFurnaceMaxTicksField.setAccessible(true);
        cookSpeedMultiplierField = UlyxConfig.class.getDeclaredField("behaviorCookSpeedMultiplier");
        cookSpeedMultiplierField.setAccessible(true);
        disableAsyncCatcherField = UlyxConfig.class.getDeclaredField("developerDisableAsyncCatcher");
        disableAsyncCatcherField.setAccessible(true);

        int originalMaxTicks = idleFurnaceMaxTicksField.getInt(null);
        double originalCookSpeed = cookSpeedMultiplierField.getDouble(null);
        boolean originalDisableAsyncCatcher = disableAsyncCatcherField.getBoolean(null);
        checkShippedDefaultsAndReload();

        Field bukkitServerField = Bukkit.class.getDeclaredField("server");
        bukkitServerField.setAccessible(true);
        Object previousServer = bukkitServerField.get(null);

        try (Harness env = Harness.create(bukkitServerField)) {
            disableAsyncCatcherField.setBoolean(null, true);
            checkBackoffSchedule();
            checkSmeltingEquivalence(env);
            checkOutputFullAndMirrorWake(env);
            checkDynamicRecipeWake(env);
            checkNonFuelAndBurnListenerWake(env);
            checkCooldownReloadAndNbtPreservation(env);
            runAbbaMicrobenchmark(env);
        } finally {
            idleFurnaceMaxTicksField.setInt(null, originalMaxTicks);
            cookSpeedMultiplierField.setDouble(null, originalCookSpeed);
            disableAsyncCatcherField.setBoolean(null, originalDisableAsyncCatcher);
            UlyxAsyncDataSaving.shutdown();
            bukkitServerField.set(null, previousServer);
        }
        new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8)
            .println("PASS: idle-furnace-backoff deadlines, 0-tick wakes, smelting equivalence, NBT preservation and ABBA benchmark");
    }

    private static void setIdleCap(int maxTicks) throws ReflectiveOperationException {
        idleFurnaceMaxTicksField.setInt(null, maxTicks);
    }

    private static void checkShippedDefaultsAndReload() throws Exception {
        try (var in = Objects.requireNonNull(UlyxConfig.class.getResourceAsStream("/configurations/ulyxspigot.yml"))) {
            YamlConfiguration shipped = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            check(!shipped.getBoolean("performance.idle-furnace-backoff.enabled", true),
                "shipped performance.idle-furnace-backoff.enabled must default to false");
            check(shipped.getInt("performance.idle-furnace-backoff.max-ticks", -1) == 40,
                "shipped performance.idle-furnace-backoff.max-ticks must default to 40");
        }
        File configFile = new File("ulyxspigot", "ulyxspigot.yml");
        boolean existed = configFile.isFile();
        byte[] previousBytes = existed ? Files.readAllBytes(configFile.toPath()) : null;
        try {
            if (!configFile.getParentFile().exists()) {
                configFile.getParentFile().mkdirs();
            }
            YamlConfiguration yaml = existed
                ? YamlConfiguration.loadConfiguration(configFile)
                : new YamlConfiguration();
            yaml.set("performance.idle-furnace-backoff.enabled", false);
            yaml.set("performance.idle-furnace-backoff.max-ticks", 40);
            yaml.save(configFile);
            UlyxConfig.reload();
            check(UlyxConfig.idleFurnaceMaxTicks() == 0, "disabled idle-furnace-backoff must resolve to 0");

            yaml.set("performance.idle-furnace-backoff.enabled", true);
            yaml.set("performance.idle-furnace-backoff.max-ticks", 24);
            yaml.save(configFile);
            UlyxConfig.reload();
            check(UlyxConfig.idleFurnaceMaxTicks() == 24, "enabled idle-furnace-backoff did not load max-ticks=24");

            yaml.set("performance.idle-furnace-backoff.max-ticks", 999);
            yaml.save(configFile);
            UlyxConfig.reload();
            check(UlyxConfig.idleFurnaceMaxTicks() == 200, "idle-furnace-backoff max-ticks upper clamp (200) failed");
        } finally {
            if (existed && previousBytes != null) {
                Files.write(configFile.toPath(), previousBytes);
            } else {
                Files.deleteIfExists(configFile.toPath());
            }
            UlyxConfig.reload();
        }
    }

    private static void checkBackoffSchedule() {
        var furnace = new FurnaceBlockEntity(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState());
        long now = 200L;
        for (int delay : new int[]{1, 2, 4, 8, 16, 32, 40, 40}) {
            furnace.recordIdleProbe(now, 40);
            for (int elapsed = 1; elapsed < delay; elapsed++) {
                check(furnace.waitingForIdleProbe(now + elapsed, 40), "furnace deadline woke too early at delay=" + delay + ", elapsed=" + elapsed);
            }
            check(!furnace.waitingForIdleProbe(now + delay, 40), "furnace deadline overshot at delay=" + delay);
            now += delay;
        }
        long lastProbe = now - 40L;
        check(!furnace.waitingForIdleProbe(lastProbe + 1L, 0), "disabling backoff (0) did not wake immediately");
        check(!furnace.waitingForIdleProbe(lastProbe + 1L, 1), "cap=1 must disable skipping");
        check(furnace.waitingForIdleProbe(lastProbe + 3L, 4), "cap=4 should still sleep at elapsed=3");
        check(!furnace.waitingForIdleProbe(lastProbe + 4L, 4), "lowering cap to 4 did not shorten active sleep");
        check(!furnace.waitingForIdleProbe(lastProbe - 1L, 40), "backward clock jump kept furnace asleep");

        furnace.setItem(0, new ItemStack(Items.RAW_IRON, 4));
        check(!furnace.waitingForIdleProbe(lastProbe + 2L, 40), "setItem(0) did not wake furnace");

        furnace.recordIdleProbe(now, 40);
        furnace.recordIdleProbe(now + 1L, 40);
        check(furnace.waitingForIdleProbe(now + 2L, 40), "backoff did not resume exponential growth");
        check(furnace.removeItem(0, 1).getCount() == 1, "removeItem returned wrong count");
        check(!furnace.waitingForIdleProbe(now + 2L, 40), "removeItem did not wake furnace");

        furnace.recordIdleProbe(now + 10L, 40);
        furnace.recordIdleProbe(now + 11L, 40);
        check(furnace.removeItemNoUpdate(0).getCount() == 3, "removeItemNoUpdate returned wrong count");
        check(!furnace.waitingForIdleProbe(now + 12L, 40), "removeItemNoUpdate did not wake furnace");

        furnace.setItem(1, new ItemStack(Items.COAL, 2));
        furnace.recordIdleProbe(now + 20L, 40);
        furnace.recordIdleProbe(now + 21L, 40);
        furnace.clearContent();
        check(!furnace.waitingForIdleProbe(now + 22L, 40), "clearContent did not wake furnace");

        furnace.recordIdleProbe(now + 30L, 40);
        furnace.recordIdleProbe(now + 31L, 40);
        furnace.setMaxStackSize(64);
        check(!furnace.waitingForIdleProbe(now + 32L, 40), "setMaxStackSize did not wake furnace");
        furnace.setMaxStackSize(99);

        furnace.recordIdleProbe(now + 40L, 40);
        furnace.recordIdleProbe(now + 41L, 40);
        furnace.dataAccess.set(AbstractFurnaceBlockEntity.DATA_LIT_TIME, 10);
        check(!furnace.waitingForIdleProbe(now + 42L, 40), "ContainerData.set did not wake furnace");
        furnace.dataAccess.set(AbstractFurnaceBlockEntity.DATA_LIT_TIME, 0);
    }

    private static void checkSmeltingEquivalence(Harness env) throws ReflectiveOperationException {
        checkSingleTypeEquivalence(env, Kind.FURNACE, Items.RAW_IRON, Items.IRON_INGOT);
        checkSingleTypeEquivalence(env, Kind.BLAST_FURNACE, Items.RAW_GOLD, Items.GOLD_INGOT);
        checkSingleTypeEquivalence(env, Kind.SMOKER, Items.BEEF, Items.COOKED_BEEF);
    }

    private static void checkSingleTypeEquivalence(Harness env, Kind kind, Item rawInput, Item expectedOutput) throws ReflectiveOperationException {
        BlockPos pos = new BlockPos(10, 64, 10);
        TestServerLevel offLevel = env.newLevel();
        TestServerLevel onLevel = env.newLevel();
        AbstractFurnaceBlockEntity off = kind.create(pos);
        AbstractFurnaceBlockEntity on = kind.create(pos);
        offLevel.blocks.put(pos, off.getBlockState());
        onLevel.blocks.put(pos, on.getBlockState());

        AtomicInteger burnEvents = new AtomicInteger();
        AtomicInteger startEvents = new AtomicInteger();
        AtomicInteger smeltEvents = new AtomicInteger();
        Plugin dummyPlugin = env.dummyPlugin();
        Listener listener = new Listener() {};
        RegisteredListener burnListener = new RegisteredListener(listener, (l, e) -> burnEvents.incrementAndGet(), EventPriority.MONITOR, dummyPlugin, true);
        RegisteredListener startListener = new RegisteredListener(listener, (l, e) -> startEvents.incrementAndGet(), EventPriority.MONITOR, dummyPlugin, true);
        RegisteredListener smeltListener = new RegisteredListener(listener, (l, e) -> smeltEvents.incrementAndGet(), EventPriority.MONITOR, dummyPlugin, true);
        FurnaceBurnEvent.getHandlerList().register(burnListener);
        FurnaceStartSmeltEvent.getHandlerList().register(startListener);
        FurnaceSmeltEvent.getHandlerList().register(smeltListener);
        try {
            for (int tick = 1; tick <= 750; tick++) {
                if (tick == 45) {
                    off.setItem(1, new ItemStack(Items.STICK, 2));
                    on.setItem(1, new ItemStack(Items.STICK, 2));
                } else if (tick == 95) {
                    off.setItem(0, new ItemStack(rawInput, 3));
                    on.setItem(0, new ItemStack(rawInput, 3));
                } else if (tick == 260) {
                    off.setItem(1, new ItemStack(Items.COAL, 1));
                    on.setItem(1, new ItemStack(Items.COAL, 1));
                }

                burnEvents.set(0);
                startEvents.set(0);
                smeltEvents.set(0);
                setIdleCap(0);
                offLevel.gameTime = tick;
                AbstractFurnaceBlockEntity.serverTick(offLevel, pos, offLevel.getBlockState(pos), off);
                int offBurns = burnEvents.get(), offStarts = startEvents.get(), offSmelts = smeltEvents.get();

                burnEvents.set(0);
                startEvents.set(0);
                smeltEvents.set(0);
                setIdleCap(40);
                onLevel.gameTime = tick;
                AbstractFurnaceBlockEntity.serverTick(onLevel, pos, onLevel.getBlockState(pos), on);
                int onBurns = burnEvents.get(), onStarts = startEvents.get(), onSmelts = smeltEvents.get();

                check(off.litTimeRemaining == on.litTimeRemaining, kind + " litTime mismatch at tick " + tick);
                check(getLitTotalTime(off) == getLitTotalTime(on), kind + " litTotalTime mismatch at tick " + tick);
                check(off.cookingTimer == on.cookingTimer, kind + " cookingTimer mismatch at tick " + tick);
                check(off.cookingTotalTime == on.cookingTotalTime, kind + " cookingTotalTime mismatch at tick " + tick);
                for (int slot = 0; slot < 3; slot++) {
                    check(ItemStack.matches(off.getItem(slot), on.getItem(slot)), kind + " slot " + slot + " mismatch at tick " + tick);
                }
                check(offLevel.getBlockState(pos).getValue(AbstractFurnaceBlock.LIT)
                    .equals(onLevel.getBlockState(pos).getValue(AbstractFurnaceBlock.LIT)), kind + " LIT blockstate mismatch at tick " + tick);
                check(off.recipesUsed.equals(on.recipesUsed), kind + " recipesUsed mismatch at tick " + tick);
                check(offBurns == onBurns && offStarts == onStarts && offSmelts == onSmelts, kind + " event count mismatch at tick " + tick);
                check(offLevel.setBlockCalls == onLevel.setBlockCalls && offLevel.blockEntityChanges == onLevel.blockEntityChanges,
                    kind + " world mutation count mismatch at tick " + tick);
            }
            check(on.getItem(2).is(expectedOutput) && on.getItem(2).getCount() == 3, kind + " did not finish smelting all 3 items");
        } finally {
            FurnaceBurnEvent.getHandlerList().unregister(burnListener);
            FurnaceStartSmeltEvent.getHandlerList().unregister(startListener);
            FurnaceSmeltEvent.getHandlerList().unregister(smeltListener);
        }
    }

    private static void checkOutputFullAndMirrorWake(Harness env) throws ReflectiveOperationException {
        setIdleCap(40);
        BlockPos pos = new BlockPos(0, 64, 0);
        TestServerLevel level = env.newLevel();
        var furnace = new FurnaceBlockEntity(pos, Blocks.FURNACE.defaultBlockState());
        level.blocks.put(pos, furnace.getBlockState());

        furnace.setItem(0, new ItemStack(Items.RAW_IRON, 64));
        furnace.setItem(1, new ItemStack(Items.COAL, 64));
        furnace.setItem(2, new ItemStack(Items.IRON_INGOT, 64));

        long tick = 1L;
        for (; tick <= 120L; tick++) {
            level.gameTime = tick;
            AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
        }
        check(furnace.litTimeRemaining == 0 && furnace.cookingTimer == 0, "full output furnace must remain unlit");
        check(furnace.waitingForIdleProbe(tick, 40), "stalled full-output furnace should be sleeping in backoff window");

        // Mutate live CraftItemStack mirror in-place WITHOUT calling setItem or setChanged: must wake in 0 ticks!
        var mirror = CraftItemStack.asCraftMirror(furnace.getItem(2));
        mirror.setAmount(63);
        level.gameTime = tick;
        AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
        check(furnace.litTimeRemaining == 1600 && furnace.cookingTimer == 1, "live CraftItemStack mirror edit did not wake in 0 ticks");
        check(furnace.getItem(1).getCount() == 63, "fuel was not consumed on mirror wake");
        check(level.getBlockState(pos).getValue(AbstractFurnaceBlock.LIT), "LIT state was not set on mirror wake");

        // Now stall while LIT (output filled back to 64 while litTimeRemaining > 0): litTimeRemaining must still decrement every tick!
        furnace.cookingTimer = 0;
        furnace.litTimeRemaining = 35;
        furnace.setItem(2, new ItemStack(Items.IRON_INGOT, 64));
        for (int step = 1; step <= 20; step++) {
            tick++;
            level.gameTime = tick;
            AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
            check(furnace.litTimeRemaining == 35 - step, "lit-stalled furnace lost burn countdown precision at step " + step);
            check(furnace.cookingTimer == 0, "lit-stalled furnace cooked into full output");
        }
        check(furnace.waitingForIdleProbe(tick + 1L, 40), "lit-stalled furnace did not enter backoff");

        // Hopper-style removeItem(2, 1) mid-burn while sleeping: must wake in 0 ticks!
        furnace.removeItem(2, 1);
        tick++;
        level.gameTime = tick;
        AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
        check(furnace.litTimeRemaining == 14 && furnace.cookingTimer == 1, "removeItem on full output did not wake lit furnace in 0 ticks");

        // Refill output to 64, clear fuel, and verify exact flame-out transition tick when litTimeRemaining hits 0!
        furnace.cookingTimer = 0;
        furnace.setItem(1, ItemStack.EMPTY);
        furnace.setItem(2, new ItemStack(Items.IRON_INGOT, 64));
        while (furnace.litTimeRemaining > 1) {
            tick++;
            level.gameTime = tick;
            AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
            check(level.getBlockState(pos).getValue(AbstractFurnaceBlock.LIT), "LIT turned off prematurely");
        }
        tick++;
        level.gameTime = tick;
        AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
        check(furnace.litTimeRemaining == 0, "litTimeRemaining did not hit 0");
        check(!level.getBlockState(pos).getValue(AbstractFurnaceBlock.LIT), "LIT did not turn off on exact flame-out tick");
    }

    private static void checkDynamicRecipeWake(Harness env) throws ReflectiveOperationException {
        setIdleCap(40);
        BlockPos pos = new BlockPos(2, 64, 2);
        TestServerLevel level = env.newLevel();
        var blast = new BlastFurnaceBlockEntity(pos, Blocks.BLAST_FURNACE.defaultBlockState());
        level.blocks.put(pos, blast.getBlockState());

        // Cobblestone has no vanilla BLASTING recipe.
        blast.setItem(0, new ItemStack(Items.COBBLESTONE, 16));
        blast.setItem(1, new ItemStack(Items.COAL, 8));

        long tick = 1L;
        for (; tick <= 120L; tick++) {
            level.gameTime = tick;
            AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), blast);
        }
        check(blast.litTimeRemaining == 0 && blast.cookingTimer == 0, "cobblestone should not smelt in vanilla blast furnace");
        check(blast.waitingForIdleProbe(tick, 40), "mismatched-recipe blast furnace should be sleeping");

        ResourceKey<Recipe<?>> customKey = ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath("ulyxtest", "blast_cobblestone"));
        RecipeHolder<BlastingRecipe> holder = new RecipeHolder<>(
            customKey,
            new BlastingRecipe(
                new Recipe.CommonInfo(true),
                new AbstractCookingRecipe.CookingBookInfo(CookingBookCategory.BLOCKS, ""),
                Ingredient.of(Stream.of((ItemLike) Items.COBBLESTONE)),
                new ItemStackTemplate(Items.STONE, 1),
                0.1F,
                100
            )
        );
        env.recipeManager.recipes.byKey.put(customKey, holder);
        env.recipeManager.recipes.byType.put(RecipeType.BLASTING, holder);
        try {
            // Must wake on this exact tick (0-tick latency) even though backoff window has 39 ticks remaining!
            // Note: BlastFurnace halves vanilla fuel burn duration (Coal = 1600 / 2 = 800 ticks).
            level.gameTime = tick;
            AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), blast);
            check(blast.litTimeRemaining == 800 && blast.cookingTimer == 1,
                "dynamic recipe registration did not wake sleeping blast furnace in 0 ticks (lit=" + blast.litTimeRemaining + ", cook=" + blast.cookingTimer + ")");
        } finally {
            env.recipeManager.recipes.byKey.remove(customKey);
            env.recipeManager.recipes.byType.remove(RecipeType.BLASTING, holder);
            env.recipeManager.finalizeRecipeLoading(FeatureFlags.VANILLA_SET);
        }
    }

    private static void checkNonFuelAndBurnListenerWake(Harness env) throws ReflectiveOperationException {
        setIdleCap(40);
        BlockPos pos = new BlockPos(4, 64, 4);
        TestServerLevel level = env.newLevel();
        var furnace = new FurnaceBlockEntity(pos, Blocks.FURNACE.defaultBlockState());
        level.blocks.put(pos, furnace.getBlockState());

        // Classic post-lava-bucket state: ore in slot 0, empty bucket in slot 1.
        furnace.setItem(0, new ItemStack(Items.RAW_IRON, 16));
        furnace.setItem(1, new ItemStack(Items.BUCKET, 1));

        long tick = 1L;
        for (; tick <= 120L; tick++) {
            level.gameTime = tick;
            AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
        }
        check(furnace.litTimeRemaining == 0 && furnace.cookingTimer == 0, "empty bucket must not burn without custom listener");
        check(furnace.waitingForIdleProbe(tick, 40), "empty-bucket stalled furnace should be sleeping when no FurnaceBurnEvent listener exists");

        AtomicInteger calls = new AtomicInteger();
        AtomicInteger cancelMode = new AtomicInteger(1); // 1 = cancel, 2 = custom 200-tick burn
        RegisteredListener customBurn = new RegisteredListener(
            new Listener() {},
            (l, event) -> {
                if (event instanceof FurnaceBurnEvent burn) {
                    calls.incrementAndGet();
                    if (cancelMode.get() == 1) {
                        burn.setCancelled(true);
                    } else {
                        burn.setBurnTime(200);
                        burn.setBurning(true);
                        burn.setConsumeFuel(false);
                    }
                }
            },
            EventPriority.NORMAL,
            env.dummyPlugin(),
            false
        );
        FurnaceBurnEvent.getHandlerList().register(customBurn);
        try {
            // Registering a FurnaceBurnEvent listener must wake the blocked-on-fuel furnace in 0 ticks!
            level.gameTime = tick;
            AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
            check(calls.get() == 1, "registering FurnaceBurnEvent listener did not wake sleeping furnace in 0 ticks");
            check(!furnace.waitingForIdleProbe(tick + 1L, 40), "cancelled FurnaceBurnEvent must not put furnace to sleep");

            cancelMode.set(2);
            tick++;
            level.gameTime = tick;
            AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
            check(calls.get() == 2 && furnace.litTimeRemaining == 200 && furnace.cookingTimer == 1,
                "custom FurnaceBurnEvent fuel override did not ignite on next tick");
            check(furnace.getItem(1).is(Items.BUCKET) && furnace.getItem(1).getCount() == 1, "setConsumeFuel(false) still consumed bucket");
        } finally {
            FurnaceBurnEvent.getHandlerList().unregister(customBurn);
        }
    }

    private static void checkCooldownReloadAndNbtPreservation(Harness env) throws ReflectiveOperationException {
        setIdleCap(40);
        BlockPos pos = new BlockPos(6, 64, 6);
        TestServerLevel level = env.newLevel();
        var furnace = new FurnaceBlockEntity(pos, Blocks.FURNACE.defaultBlockState());
        level.blocks.put(pos, furnace.getBlockState());

        // Mid-smelt cooldown (-2 per tick) must never be skipped while cookingTimer > 0.
        furnace.setItem(0, new ItemStack(Items.RAW_IRON, 4));
        furnace.cookingTotalTime = 200;
        furnace.cookingTimer = 9;
        int[] expectedTimers = {7, 5, 3, 1, 0};
        for (int i = 0; i < expectedTimers.length; i++) {
            level.gameTime = i + 1L;
            AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
            check(furnace.cookingTimer == expectedTimers[i], "cooldown timer mismatch at step " + i + ": got " + furnace.cookingTimer);
        }

        // Config reload of cookSpeedMultiplier must still update sleeping stalled furnaces.
        furnace.setItem(1, new ItemStack(Items.COAL, 4));
        furnace.setItem(2, new ItemStack(Items.IRON_INGOT, 64));
        for (long t = 10L; t <= 50L; t++) {
            level.gameTime = t;
            AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
        }
        check(furnace.waitingForIdleProbe(51L, 40), "furnace should be sleeping before multiplier reload check");
        cookSpeedMultiplierField.setDouble(null, 2.5);
        level.gameTime = 51L;
        AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
        check(furnace.cookSpeedMultiplier == 2.5, "cookSpeedMultiplier was not refreshed during sleeping tick");
        cookSpeedMultiplierField.setDouble(null, 1.0);

        // Full NBT round-trip preservation & zero custom NBT tag leakage.
        ItemStack namedInput = new ItemStack(Items.RAW_IRON, 19);
        namedInput.set(DataComponents.CUSTOM_NAME, Component.literal("S26 Verified Ore"));
        furnace.setItem(0, namedInput);
        furnace.setItem(1, new ItemStack(Items.COAL, 7));
        furnace.setItem(2, new ItemStack(Items.IRON_INGOT, 12));
        furnace.litTimeRemaining = 321;
        setLitTotalTime(furnace, 1600);
        furnace.cookingTimer = 77;
        furnace.cookingTotalTime = 200;
        furnace.cookSpeedMultiplier = 1.5;
        ResourceKey<Recipe<?>> ironRecipeKey = ResourceKey.create(Registries.RECIPE, Identifier.withDefaultNamespace("iron_ingot_from_smelting_raw_iron"));
        furnace.recipesUsed.put(ironRecipeKey, 12);

        CompoundTag saved = furnace.saveWithFullMetadata(env.registryAccess);
        for (String key : saved.keySet()) {
            check(!key.toLowerCase(Locale.ROOT).contains("idle"), "unexpected custom NBT key leaked into world save: " + key);
        }
        BlockEntity loadedRaw = BlockEntity.loadStatic(pos, furnace.getBlockState(), saved, env.registryAccess);
        check(loadedRaw instanceof FurnaceBlockEntity, "BlockEntity.loadStatic failed to restore FurnaceBlockEntity");
        FurnaceBlockEntity loaded = (FurnaceBlockEntity) loadedRaw;
        check(loaded.litTimeRemaining == 321 && getLitTotalTime(loaded) == 1600, "lit times lost across NBT round-trip");
        check(loaded.cookingTimer == 77 && loaded.cookingTotalTime == 200, "cooking timers lost across NBT round-trip");
        check(loaded.cookSpeedMultiplier == 1.5, "cookSpeedMultiplier lost across NBT round-trip");
        check(loaded.recipesUsed.getInt(ironRecipeKey) == 12, "recipesUsed lost across NBT round-trip");
        for (int slot = 0; slot < 3; slot++) {
            check(ItemStack.matches(furnace.getItem(slot), loaded.getItem(slot)), "slot " + slot + " lost across NBT round-trip");
        }
    }

    private static void runAbbaMicrobenchmark(Harness env) throws ReflectiveOperationException {
        final int furnaceCount = 256;
        final int ticksPerPhase = 1000;
        final int rounds = 4;
        BlockPos[] positions = new BlockPos[furnaceCount];
        BlockState[] states = new BlockState[furnaceCount];
        for (int i = 0; i < furnaceCount; i++) {
            positions[i] = new BlockPos(i & 15, 64, i >> 4);
            states[i] = (i >= 96 && i < 160 ? Blocks.BLAST_FURNACE : Blocks.FURNACE).defaultBlockState();
        }

        // Warmup JVM (2 interleaved A/B rounds)
        for (int w = 0; w < 2; w++) {
            runPhase(env, positions, states, ticksPerPhase, 0);
            runPhase(env, positions, states, ticksPerPhase, 40);
        }

        System.out.println("=== S26 ABBA MICROBENCHMARK (256 mixed stalled/idle furnaces x " + ticksPerPhase + " ticks/phase) ===");
        long totalOffNanos = 0L, totalOnNanos = 0L;
        long totalOffBytes = 0L, totalOnBytes = 0L;
        for (int r = 1; r <= rounds; r++) {
            PhaseResult a1 = runPhase(env, positions, states, ticksPerPhase, 0);
            PhaseResult b1 = runPhase(env, positions, states, ticksPerPhase, 40);
            PhaseResult b2 = runPhase(env, positions, states, ticksPerPhase, 40);
            PhaseResult a2 = runPhase(env, positions, states, ticksPerPhase, 0);
            check(a1.checksum == b1.checksum && b1.checksum == b2.checksum && b2.checksum == a2.checksum,
                "ABBA state checksum diverged in round " + r);
            totalOffNanos += a1.nanos + a2.nanos;
            totalOnNanos += b1.nanos + b2.nanos;
            if (a1.allocatedBytes >= 0 && b1.allocatedBytes >= 0) {
                totalOffBytes += a1.allocatedBytes + a2.allocatedBytes;
                totalOnBytes += b1.allocatedBytes + b2.allocatedBytes;
            }
            System.out.printf(
                Locale.ROOT,
                "Round %d | A1(OFF)=%.3f ms (%d B) | B1(ON)=%.3f ms (%d B) | B2(ON)=%.3f ms (%d B) | A2(OFF)=%.3f ms (%d B)%n",
                r,
                a1.nanos / 1_000_000.0, a1.allocatedBytes,
                b1.nanos / 1_000_000.0, b1.allocatedBytes,
                b2.nanos / 1_000_000.0, b2.allocatedBytes,
                a2.nanos / 1_000_000.0, a2.allocatedBytes
            );
        }
        double avgOffMs = (totalOffNanos / (2.0 * rounds)) / 1_000_000.0;
        double avgOnMs = (totalOnNanos / (2.0 * rounds)) / 1_000_000.0;
        double speedup = (double) totalOffNanos / Math.max(1L, totalOnNanos);
        double cpuReductionPct = (1.0 - ((double) totalOnNanos / Math.max(1L, totalOffNanos))) * 100.0;
        double allocReductionPct = totalOffBytes > 0 ? (1.0 - ((double) totalOnBytes / totalOffBytes)) * 100.0 : 0.0;
        System.out.printf(
            Locale.ROOT,
            "SUMMARY | OFF avg=%.3f ms (%.2f ns/furnace-tick, avg alloc=%d B) | ON avg=%.3f ms (%.2f ns/furnace-tick, avg alloc=%d B) | Speedup=%.2fx (-%.2f%% CPU, -%.2f%% heap alloc)%n",
            avgOffMs,
            (totalOffNanos / (2.0 * rounds)) / (furnaceCount * (double) ticksPerPhase),
            totalOffBytes / (2 * rounds),
            avgOnMs,
            (totalOnNanos / (2.0 * rounds)) / (furnaceCount * (double) ticksPerPhase),
            totalOnBytes / (2 * rounds),
            speedup,
            cpuReductionPct,
            allocReductionPct
        );
        check(totalOnNanos < totalOffNanos, "Expected idle-furnace-backoff ON to be faster than OFF");
    }

    private record PhaseResult(long nanos, long allocatedBytes, long checksum) {}

    private static PhaseResult runPhase(Harness env, BlockPos[] positions, BlockState[] states, int ticks, int idleCap) throws ReflectiveOperationException {
        setIdleCap(idleCap);
        TestServerLevel level = env.newLevel();
        AbstractFurnaceBlockEntity[] furnaces = new AbstractFurnaceBlockEntity[positions.length];
        BlockState[] liveStates = new BlockState[positions.length];
        for (int i = 0; i < positions.length; i++) {
            BlockPos pos = positions[i];
            if (i < 96) {
                // 96 output-full furnaces
                var f = new FurnaceBlockEntity(pos, states[i]);
                f.setItem(0, new ItemStack(Items.RAW_IRON, 64));
                f.setItem(1, new ItemStack(Items.COAL, 64));
                f.setItem(2, new ItemStack(Items.IRON_INGOT, 64));
                furnaces[i] = f;
                liveStates[i] = states[i];
            } else if (i < 160) {
                // 64 mismatched-recipe blast furnaces (cobblestone + coal)
                var bf = new BlastFurnaceBlockEntity(pos, states[i]);
                bf.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
                bf.setItem(1, new ItemStack(Items.COAL, 64));
                furnaces[i] = bf;
                liveStates[i] = states[i];
            } else if (i < 208) {
                // 48 post-lava-bucket furnaces (ore + empty bucket)
                var f = new FurnaceBlockEntity(pos, states[i]);
                f.setItem(0, new ItemStack(Items.RAW_IRON, 64));
                f.setItem(1, new ItemStack(Items.BUCKET, 1));
                furnaces[i] = f;
                liveStates[i] = states[i];
            } else {
                // 48 lit-stalled furnaces (burning lava bucket duration with full output)
                BlockState litState = states[i].setValue(AbstractFurnaceBlock.LIT, true);
                var f = new FurnaceBlockEntity(pos, litState);
                f.litTimeRemaining = 10_000;
                setLitTotalTime(f, 20_000);
                f.setItem(0, new ItemStack(Items.RAW_IRON, 64));
                f.setItem(1, new ItemStack(Items.BUCKET, 1));
                f.setItem(2, new ItemStack(Items.IRON_INGOT, 64));
                furnaces[i] = f;
                liveStates[i] = litState;
            }
            level.blocks.put(pos, liveStates[i]);
        }

        long allocBefore = currentThreadAllocatedBytes();
        long startNanos = System.nanoTime();
        for (int t = 1; t <= ticks; t++) {
            level.gameTime = t;
            for (int i = 0; i < furnaces.length; i++) {
                AbstractFurnaceBlockEntity.serverTick(level, positions[i], liveStates[i], furnaces[i]);
            }
        }
        long elapsedNanos = System.nanoTime() - startNanos;
        long allocAfter = currentThreadAllocatedBytes();
        long allocated = (allocBefore >= 0 && allocAfter >= allocBefore) ? (allocAfter - allocBefore) : -1L;

        long checksum = 0L;
        for (AbstractFurnaceBlockEntity f : furnaces) {
            checksum = checksum * 31L + f.litTimeRemaining;
            checksum = checksum * 31L + f.cookingTimer;
            checksum = checksum * 31L + f.getItem(0).getCount();
            checksum = checksum * 31L + f.getItem(1).getCount();
            checksum = checksum * 31L + f.getItem(2).getCount();
        }
        return new PhaseResult(elapsedNanos, allocated, checksum);
    }

    private static final Method THREAD_ALLOCATED_BYTES_METHOD = resolveAllocatedBytesMethod();

    private static Method resolveAllocatedBytesMethod() {
        try {
            Class<?> extInterface = Class.forName("com.sun.management.ThreadMXBean");
            var bean = ManagementFactory.getThreadMXBean();
            return extInterface.isInstance(bean)
                ? extInterface.getMethod("getThreadAllocatedBytes", long.class)
                : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static long currentThreadAllocatedBytes() {
        if (THREAD_ALLOCATED_BYTES_METHOD == null) {
            return -1L;
        }
        try {
            return (long) THREAD_ALLOCATED_BYTES_METHOD.invoke(ManagementFactory.getThreadMXBean(), Thread.currentThread().threadId());
        } catch (Throwable ignored) {
            return -1L;
        }
    }

    private enum Kind {
        FURNACE {
            @Override
            AbstractFurnaceBlockEntity create(BlockPos pos) {
                return new FurnaceBlockEntity(pos, Blocks.FURNACE.defaultBlockState());
            }
        },
        BLAST_FURNACE {
            @Override
            AbstractFurnaceBlockEntity create(BlockPos pos) {
                return new BlastFurnaceBlockEntity(pos, Blocks.BLAST_FURNACE.defaultBlockState());
            }
        },
        SMOKER {
            @Override
            AbstractFurnaceBlockEntity create(BlockPos pos) {
                return new SmokerBlockEntity(pos, Blocks.SMOKER.defaultBlockState());
            }
        };

        abstract AbstractFurnaceBlockEntity create(BlockPos pos);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static final class Harness implements AutoCloseable {
        final MultiPackResourceManager resourceManager;
        final RegistryAccess.Frozen registryAccess;
        final RecipeManager recipeManager;
        final FuelValues fuelValues;
        final Unsafe unsafe;

        private Harness(
            MultiPackResourceManager resourceManager,
            RegistryAccess.Frozen registryAccess,
            RecipeManager recipeManager,
            FuelValues fuelValues,
            Unsafe unsafe
        ) {
            this.resourceManager = resourceManager;
            this.registryAccess = registryAccess;
            this.recipeManager = recipeManager;
            this.fuelValues = fuelValues;
            this.unsafe = unsafe;
        }

        static Harness create(Field bukkitServerField) throws Exception {
            FeatureFlagSet enabledFeatures = FeatureFlags.VANILLA_SET;
            PackRepository packRepository = ServerPacksSource.createVanillaTrustedRepository();
            MinecraftServer.configurePackRepository(
                packRepository,
                new WorldDataConfiguration(
                    new DataPackConfig(
                        FeatureFlags.REGISTRY.toNames(enabledFeatures).stream().map(Identifier::getPath).toList(),
                        List.of()
                    ),
                    enabledFeatures
                ),
                true,
                false
            );
            MultiPackResourceManager resourceManager = new MultiPackResourceManager(PackType.SERVER_DATA, packRepository.openAllSelected());
            LayeredRegistryAccess<RegistryLayer> layers = RegistryLayer.createRegistryAccess();
            List<Registry.PendingTags<?>> pendingTags = TagLoader.loadTagsForExistingRegistries(resourceManager, layers.getLayer(RegistryLayer.STATIC));
            List<HolderLookup.RegistryLookup<?>> lookupsWithPendingTags = TagLoader.buildUpdatedLookups(
                layers.getAccessForLoading(RegistryLayer.WORLDGEN), pendingTags
            );
            Executor direct = Runnable::run;
            RegistryAccess.Frozen worldGenRegistries = RegistryDataLoader.load(
                resourceManager, lookupsWithPendingTags, RegistryDataLoader.WORLDGEN_REGISTRIES, direct
            ).join();
            layers = layers.replaceFrom(RegistryLayer.WORLDGEN, worldGenRegistries);
            List<HolderLookup.RegistryLookup<?>> staticAndWorldgenLookups = Stream.concat(
                lookupsWithPendingTags.stream(), worldGenRegistries.listRegistries()
            ).toList();
            RegistryAccess.Frozen dimensionRegistries = RegistryDataLoader.load(
                resourceManager, staticAndWorldgenLookups, RegistryDataLoader.DIMENSION_REGISTRIES, direct
            ).join();
            layers = layers.replaceFrom(RegistryLayer.DIMENSIONS, dimensionRegistries);

            ReloadableServerResources datapack = ReloadableServerResources.loadResources(
                resourceManager,
                layers,
                pendingTags,
                enabledFeatures,
                Commands.CommandSelection.DEDICATED,
                LevelBasedPermissionSet.ALL_PERMISSIONS,
                direct,
                direct
            ).join();
            datapack.updateComponentsAndStaticRegistryTags();
            RegistryAccess.Frozen registryAccess = layers.compositeAccess().freeze();

            PluginManager[] pmHolder = new PluginManager[1];
            Thread mainThread = Thread.currentThread();
            Logger logger = Logger.getLogger("FurnaceRegression");
            Server dummyServer = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[]{Server.class},
                (proxy, method, methodArgs) -> switch (method.getName()) {
                    case "getItemFactory" -> CraftItemFactory.instance();
                    case "getName" -> "UlyxSpigotTest";
                    case "getVersion" -> "0.1.0";
                    case "getBukkitVersion" -> Versioning.getBukkitVersion();
                    case "getLogger" -> logger;
                    case "getUnsafe" -> CraftMagicNumbers.INSTANCE;
                    case "isPrimaryThread" -> Thread.currentThread() == mainThread;
                    case "getPluginManager" -> pmHolder[0];
                    case "getRegistry" -> PaperRegistryAccess.instance().getRegistry((Class) methodArgs[0]);
                    case "createBlockData" -> CraftBlockData.fromString(((Material) methodArgs[0]).asBlockType(), null);
                    case "getTag" -> resolveTag((String) methodArgs[0], (NamespacedKey) methodArgs[1], (Class<?>) methodArgs[2]);
                    case "toString" -> "DummyServer";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == methodArgs[0];
                    default -> defaultReturnValue(method.getReturnType());
                }
            );
            pmHolder[0] = new PaperPluginManagerImpl(dummyServer, new SimpleCommandMap(dummyServer, new HashMap<>()), null);
            bukkitServerField.set(null, dummyServer);
            if (CraftRegistry.getMinecraftRegistry() == null) {
                CraftRegistry.setMinecraftRegistry(registryAccess);
            }

            RecipeManager recipeManager = datapack.getRecipeManager();
            recipeManager.finalizeRecipeLoading(enabledFeatures);
            FuelValues fuelValues = FuelValues.vanillaBurnTimes(registryAccess, enabledFeatures);

            Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
            unsafeField.setAccessible(true);
            Unsafe unsafe = (Unsafe) unsafeField.get(null);

            return new Harness(resourceManager, registryAccess, recipeManager, fuelValues, unsafe);
        }

        private static Object resolveTag(String registry, NamespacedKey bukkitKey, Class<?> clazz) {
            Identifier key = CraftNamespacedKey.toMinecraft(bukkitKey);
            switch (registry) {
                case Tag.REGISTRY_BLOCKS -> {
                    Preconditions.checkArgument(clazz == Material.class);
                    TagKey<Block> blockTagKey = TagKey.create(Registries.BLOCK, key);
                    if (BuiltInRegistries.BLOCK.get(blockTagKey).isPresent()) {
                        return new CraftBlockTag(BuiltInRegistries.BLOCK, blockTagKey);
                    }
                }
                case Tag.REGISTRY_ITEMS -> {
                    Preconditions.checkArgument(clazz == Material.class);
                    TagKey<Item> itemTagKey = TagKey.create(Registries.ITEM, key);
                    if (BuiltInRegistries.ITEM.get(itemTagKey).isPresent()) {
                        return new CraftItemTag(BuiltInRegistries.ITEM, itemTagKey);
                    }
                }
                case Tag.REGISTRY_FLUIDS -> {
                    Preconditions.checkArgument(clazz == org.bukkit.Fluid.class);
                    TagKey<Fluid> fluidTagKey = TagKey.create(Registries.FLUID, key);
                    if (BuiltInRegistries.FLUID.get(fluidTagKey).isPresent()) {
                        return new CraftFluidTag(BuiltInRegistries.FLUID, fluidTagKey);
                    }
                }
                case Tag.REGISTRY_ENTITY_TYPES -> {
                    Preconditions.checkArgument(clazz == EntityType.class);
                    TagKey<net.minecraft.world.entity.EntityType<?>> entityTagKey = TagKey.create(Registries.ENTITY_TYPE, key);
                    if (BuiltInRegistries.ENTITY_TYPE.get(entityTagKey).isPresent()) {
                        return new CraftEntityTag(BuiltInRegistries.ENTITY_TYPE, entityTagKey);
                    }
                }
                case Tag.REGISTRY_GAME_EVENTS -> {
                    Preconditions.checkArgument(clazz == GameEvent.class);
                    TagKey<net.minecraft.world.level.gameevent.GameEvent> gameEventKey = TagKey.create(Registries.GAME_EVENT, key);
                    if (BuiltInRegistries.GAME_EVENT.get(gameEventKey).isPresent()) {
                        return new CraftGameEventTag(BuiltInRegistries.GAME_EVENT, gameEventKey);
                    }
                }
                default -> {
                    return null;
                }
            }
            return null;
        }

        private static Object defaultReturnValue(Class<?> returnType) {
            if (!returnType.isPrimitive()) return null;
            if (returnType == boolean.class) return false;
            if (returnType == int.class) return 0;
            if (returnType == long.class) return 0L;
            if (returnType == double.class) return 0.0D;
            if (returnType == float.class) return 0.0F;
            if (returnType == short.class) return (short) 0;
            if (returnType == byte.class) return (byte) 0;
            if (returnType == char.class) return '\0';
            return null;
        }

        TestServerLevel newLevel() {
            try {
                TestServerLevel level = (TestServerLevel) this.unsafe.allocateInstance(TestServerLevel.class);
                org.purpurmc.purpur.PurpurWorldConfig pwc = (org.purpurmc.purpur.PurpurWorldConfig) this.unsafe.allocateInstance(org.purpurmc.purpur.PurpurWorldConfig.class);
                pwc.furnaceUseLavaFromUnderneath = false;
                pwc.pistonBlockPushLimit = 12;
                Field pf = Level.class.getDeclaredField("purpurConfig");
                pf.setAccessible(true);
                pf.set(level, pwc);
                level.init(this.registryAccess, this.recipeManager, this.fuelValues);
                return level;
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }

        Plugin dummyPlugin() {
            return (Plugin) Proxy.newProxyInstance(
                Plugin.class.getClassLoader(),
                new Class<?>[]{Plugin.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getName" -> "FurnaceRegressionPlugin";
                    case "isEnabled" -> true;
                    case "toString" -> "FurnaceRegressionPlugin";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> defaultReturnValue(method.getReturnType());
                }
            );
        }

        @Override
        public void close() {
            this.resourceManager.close();
        }
    }

    private static final class TestServerLevel extends ServerLevel {
        long gameTime;
        RegistryAccess registries;
        RecipeManager recipeManager;
        FuelValues fuels;
        Map<BlockPos, BlockState> blocks;
        int setBlockCalls;
        int blockEntityChanges;
        int signalUpdates;

        private TestServerLevel() {
            super(
                (MinecraftServer) null,
                (Executor) null,
                (LevelStorageSource.LevelStorageAccess) null,
                (WorldGenSettings) null,
                (ResourceKey<Level>) null,
                (LevelStem) null,
                false,
                0L,
                (List<CustomSpawner>) null,
                false,
                (ResourceKey<LevelStem>) null,
                (World.Environment) null,
                (ChunkGenerator) null,
                (BiomeProvider) null,
                (SavedDataStorage) null,
                (PaperWorldLoader.LoadedWorldData) null
            );
        }

        void init(RegistryAccess registries, RecipeManager recipeManager, FuelValues fuels) {
            this.registries = Objects.requireNonNull(registries);
            this.recipeManager = Objects.requireNonNull(recipeManager);
            this.fuels = Objects.requireNonNull(fuels);
            this.blocks = new HashMap<>();
        }

        @Override
        public MinecraftServer getServer() {
            return null;
        }

        @Override
        public long getGameTime() {
            return this.gameTime;
        }

        @Override
        public RecipeManager recipeAccess() {
            return this.recipeManager;
        }

        @Override
        public RegistryAccess registryAccess() {
            return this.registries;
        }

        @Override
        public FuelValues fuelValues() {
            return this.fuels;
        }

        @Override
        public boolean isClientSide() {
            return false;
        }

        @Override
        public boolean setBlock(BlockPos pos, BlockState state, int flags) {
            this.blocks.put(pos.immutable(), state);
            this.setBlockCalls++;
            return true;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return this.blocks.getOrDefault(pos, Blocks.FURNACE.defaultBlockState());
        }

        @Override
        public void blockEntityChanged(BlockPos pos) {
            this.blockEntityChanges++;
        }

        @Override
        public void updateNeighbourForOutputSignal(BlockPos pos, Block block) {
            this.signalUpdates++;
        }
    }
}
