package net.minecraft.world;

import com.destroystokyo.paper.loottable.PaperLootableInventory;
import com.destroystokyo.paper.loottable.PaperLootableInventoryData;
import java.util.Objects;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.Nullable;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public interface RandomizableContainer extends Container {
    String LOOT_TABLE_TAG = "LootTable";
    String LOOT_TABLE_SEED_TAG = "LootTableSeed";

    @Nullable ResourceKey<LootTable> getLootTable();

    void setLootTable(@Nullable ResourceKey<LootTable> var1);

    default void setLootTable(@Nullable ResourceKey<LootTable> lootTable, long seed) {
        this.setLootTable(lootTable);
        this.setLootTableSeed(seed);
    }

    long getLootTableSeed();

    void setLootTableSeed(long var1);

    BlockPos getBlockPos();

    @Nullable Level getLevel();

    static void setBlockEntityLootTable(BlockGetter level, RandomSource random, BlockPos pos, ResourceKey<LootTable> lootTable) {
        if (level.getBlockEntity(pos) instanceof RandomizableContainer randomizableContainer) {
            randomizableContainer.setLootTable(lootTable, random.nextLong());
        }
    }

    default boolean tryLoadLootTable(ValueInput input) {
        ResourceKey<LootTable> resourceKey = (ResourceKey<LootTable>)input.read("LootTable", LootTable.KEY_CODEC).orElse(null);
        this.setLootTable(resourceKey);
        if (this.lootableData() != null && resourceKey != null) {
            this.lootableData().loadNbt(input);
        }

        this.setLootTableSeed(input.getLongOr("LootTableSeed", 0L));
        return resourceKey != null && this.lootableData() == null;
    }

    default boolean trySaveLootTable(ValueOutput output) {
        ResourceKey<LootTable> lootTable = this.getLootTable();
        if (lootTable == null) {
            return false;
        } else {
            output.store("LootTable", LootTable.KEY_CODEC, lootTable);
            if (this.lootableData() != null) {
                this.lootableData().saveNbt(output);
            }

            long lootTableSeed = this.getLootTableSeed();
            if (lootTableSeed != 0L) {
                output.putLong("LootTableSeed", lootTableSeed);
            }

            return this.lootableData() == null;
        }
    }

    default void unpackLootTable(@Nullable Player player) {
        this.unpackLootTable(player, false);
    }

    default void unpackLootTable(@Nullable Player player, boolean forceClearLootTable) {
        Level level = this.getLevel();
        BlockPos blockPos = this.getBlockPos();
        ResourceKey<LootTable> lootTable = this.getLootTable();
        if (!UlyxConfig.isPerformanceOnlyPlayersUnpackLootTable() || player instanceof ServerPlayer) {
            if (lootTable != null && level != null && level.getServer() != null) {
                if (this.lootableData() == null || this.lootableData().shouldReplenish(this, PaperLootableInventoryData.CONTAINER, player)) {
                    LootTable lootTable1 = level.getServer().reloadableRegistries().getLootTable(lootTable);
                    if (player instanceof ServerPlayer) {
                        CriteriaTriggers.GENERATE_LOOT.trigger((ServerPlayer)player, lootTable);
                    }

                    if (forceClearLootTable
                        || this.lootableData() == null
                        || this.lootableData().shouldClearLootTable(this, PaperLootableInventoryData.CONTAINER, player)) {
                        this.setLootTable(null);
                    }

                    Builder builder = new Builder((ServerLevel)level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(blockPos));
                    if (player != null) {
                        builder.withLuck(player.getLuck()).withParameter(LootContextParams.THIS_ENTITY, player);
                    }

                    lootTable1.fill(this, builder.create(LootContextParamSets.CHEST), this.getLootTableSeed());
                } else if (forceClearLootTable) {
                    this.setLootTable(null);
                }
            }
        }
    }

    @Contract(pure = true)
    default @Nullable PaperLootableInventoryData lootableData() {
        return null;
    }

    default PaperLootableInventory getLootableInventory() {
        Block block = CraftBlock.at(Objects.requireNonNull(this.getLevel(), "Cannot manage loot tables on block entities not in world"), this.getBlockPos());
        return (PaperLootableInventory)block.getState(false);
    }
}
