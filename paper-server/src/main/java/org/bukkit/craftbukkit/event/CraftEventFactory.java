package org.bukkit.craftbukkit.event;

import com.destroystokyo.paper.event.entity.EntityZapEvent;
import com.destroystokyo.paper.event.entity.ExperienceOrbMergeEvent;
import com.destroystokyo.paper.event.entity.ProjectileCollideEvent;
import com.destroystokyo.paper.event.entity.WitchReadyPotionEvent;
import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import com.destroystokyo.paper.event.player.PlayerUseUnknownEntityEvent;
import com.google.common.base.Function;
import com.google.common.base.Functions;
import com.google.common.base.Preconditions;
import com.google.common.collect.Lists;
import com.google.common.util.concurrent.Runnables;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import io.papermc.paper.adventure.PaperAdventure;
import io.papermc.paper.block.bed.BedEnterAction;
import io.papermc.paper.block.bed.BedEnterActionImpl;
import io.papermc.paper.block.bed.BedEnterProblem;
import io.papermc.paper.block.bed.BedRuleResult;
import io.papermc.paper.connection.HorriblePlayerLoginEventHack;
import io.papermc.paper.connection.PlayerConnection;
import io.papermc.paper.event.block.BlockFailedDispenseEvent;
import io.papermc.paper.event.block.BlockLockCheckEvent;
import io.papermc.paper.event.block.BlockPreDispenseEvent;
import io.papermc.paper.event.connection.PlayerConnectionValidateLoginEvent;
import io.papermc.paper.event.entity.EntityFertilizeEggEvent;
import io.papermc.paper.event.entity.EntityKnockbackEvent;
import io.papermc.paper.event.entity.ItemTransportingEntityValidateTargetEvent;
import io.papermc.paper.event.entity.WaterBottleSplashEvent;
import io.papermc.paper.event.player.PlayerBedFailEnterEvent;
import io.papermc.paper.event.player.PlayerBedFailEnterEvent.FailReason;
import io.papermc.paper.event.world.PaperWorldGameRuleChangeEvent;
import io.papermc.paper.util.TransformingRandomAccessList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.Sound.Source;
import net.kyori.adventure.text.ComponentLike;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityLinkPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stat;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Unit;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.LockCode;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.attribute.BedRule.Rule;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.illager.SpellcasterIllager;
import net.minecraft.world.entity.monster.illager.SpellcasterIllager.IllagerSpell;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownLingeringPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.Explosion.BlockInteraction;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.Block.UpdateFlags;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import org.bukkit.Bukkit;
import org.bukkit.Instrument;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Note;
import org.bukkit.PortalType;
import org.bukkit.SoundCategory;
import org.bukkit.Statistic;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.block.Sign;
import org.bukkit.block.TrialSpawner;
import org.bukkit.block.sign.Side;
import org.bukkit.command.CommandSender;
import org.bukkit.craftbukkit.CraftChunk;
import org.bukkit.craftbukkit.CraftEquipmentSlot;
import org.bukkit.craftbukkit.CraftExplosionResult;
import org.bukkit.craftbukkit.CraftGameRule;
import org.bukkit.craftbukkit.CraftLootTable;
import org.bukkit.craftbukkit.CraftRaid;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftSound;
import org.bukkit.craftbukkit.CraftStatistic;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.block.CraftBlockState;
import org.bukkit.craftbukkit.block.CraftBlockStates;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.bukkit.craftbukkit.damage.CraftDamageSource;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftItem;
import org.bukkit.craftbukkit.entity.CraftLivingEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.entity.CraftSpellcaster;
import org.bukkit.craftbukkit.inventory.CraftInventoryCrafting;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.inventory.CraftItemType;
import org.bukkit.craftbukkit.potion.CraftPotionUtil;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;
import org.bukkit.craftbukkit.util.CraftVector;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.AnimalTamer;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Bat;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Explosive;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Fish;
import org.bukkit.entity.Item;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Pig;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Spellcaster;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.ThrownExpBottle;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.entity.Vehicle;
import org.bukkit.entity.Villager.Profession;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.Event.Result;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BellResonateEvent;
import org.bukkit.event.block.BellRingEvent;
import org.bukkit.event.block.BlockDamageAbortEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockDispenseLootEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockMultiPlaceEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockRedstoneEvent;
import org.bukkit.event.block.BlockShearEntityEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.block.EntityBlockFormEvent;
import org.bukkit.event.block.FluidLevelChangeEvent;
import org.bukkit.event.block.MoistureChangeEvent;
import org.bukkit.event.block.NotePlayEvent;
import org.bukkit.event.block.TNTPrimeEvent;
import org.bukkit.event.block.VaultDisplayItemEvent;
import org.bukkit.event.block.BlockIgniteEvent.IgniteCause;
import org.bukkit.event.block.TNTPrimeEvent.PrimeCause;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.ArrowBodyCountChangeEvent;
import org.bukkit.event.entity.BatToggleSleepEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreeperPowerEvent;
import org.bukkit.event.entity.EntityBreakDoorEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityEnterLoveModeEvent;
import org.bukkit.event.entity.EntityExhaustionEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.EntityKnockbackByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.EntitySpellCastEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.EntityToggleSwimEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.ExpBottleEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.entity.FireworkExplodeEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.HorseJumpEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.LingeringPotionSplashEvent;
import org.bukkit.event.entity.PigZapEvent;
import org.bukkit.event.entity.PiglinBarterEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.entity.SpawnerSpawnEvent;
import org.bukkit.event.entity.StriderTemperatureChangeEvent;
import org.bukkit.event.entity.TrialSpawnerSpawnEvent;
import org.bukkit.event.entity.VillagerCareerChangeEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.CreeperPowerEvent.PowerCause;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.event.entity.EntityExhaustionEvent.ExhaustionReason;
import org.bukkit.event.entity.EntityKnockbackEvent.KnockbackCause;
import org.bukkit.event.entity.EntityTargetEvent.TargetReason;
import org.bukkit.event.entity.EntityTransformEvent.TransformReason;
import org.bukkit.event.entity.VillagerCareerChangeEvent.ChangeReason;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.inventory.TradeSelectEvent;
import org.bukkit.event.inventory.InventoryCloseEvent.Reason;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketEntityEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerBucketFishEvent;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerExpCooldownChangeEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemBreakEvent;
import org.bukkit.event.player.PlayerItemMendEvent;
import org.bukkit.event.player.PlayerLevelChangeEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerRecipeBookClickEvent;
import org.bukkit.event.player.PlayerRecipeBookSettingsChangeEvent;
import org.bukkit.event.player.PlayerRecipeDiscoverEvent;
import org.bukkit.event.player.PlayerRiptideEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.event.player.PlayerSignOpenEvent;
import org.bukkit.event.player.PlayerStatisticIncrementEvent;
import org.bukkit.event.player.PlayerUnleashEntityEvent;
import org.bukkit.event.player.PlayerBedEnterEvent.BedEnterResult;
import org.bukkit.event.player.PlayerSignOpenEvent.Cause;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.event.raid.RaidFinishEvent;
import org.bukkit.event.raid.RaidSpawnWaveEvent;
import org.bukkit.event.raid.RaidStopEvent;
import org.bukkit.event.raid.RaidTriggerEvent;
import org.bukkit.event.vehicle.VehicleCreateEvent;
import org.bukkit.event.weather.LightningStrikeEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.GrindstoneInventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.SmithingInventory;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.view.AnvilView;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class CraftEventFactory {
    public static BlockPos sourceBlockOverride = null;
    private static final java.util.function.Function<org.bukkit.inventory.ItemStack, net.minecraft.world.entity.Entity.DefaultDrop> FROM_FUNCTION = stack -> stack
            == null
        ? null
        : new net.minecraft.world.entity.Entity.DefaultDrop(CraftItemType.bukkitToMinecraft(stack.getType()), stack, null);
    private static final Function<? super Double, Double> ZERO = Functions.constant(-0.0);
    private static BlockLockCheckEvent LAST_BLOCK_LOCK_CHECK_EVENT = null;

    private static boolean canBuild(Level world, org.bukkit.entity.Player player, int x, int z) {
        return world.mayInteract(((CraftPlayer)player).getHandle(), new BlockPos(x, 0, z));
    }

    public static boolean callPlayerSignOpenEvent(Player player, SignBlockEntity signBlockEntity, boolean front, Cause cause) {
        Block block = CraftBlock.at(signBlockEntity.getLevel(), signBlockEntity.getBlockPos());
        Sign sign = (Sign)CraftBlockStates.getBlockState(block);
        Side side = front ? Side.FRONT : Side.BACK;
        return callPlayerSignOpenEvent((org.bukkit.entity.Player)player.getBukkitEntity(), sign, side, cause);
    }

    public static boolean callPlayerSignOpenEvent(org.bukkit.entity.Player player, Sign sign, Side side, Cause cause) {
        PlayerSignOpenEvent event = new PlayerSignOpenEvent(player, sign, side, cause);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static Pair<FailReason, BedEnterAction> asFailReason(Player player, BedRule bedRule, Player.BedSleepingProblem sleepingProblem) {
        FailReason failReason = null;
        BedEnterProblem enterProblem = null;
        Component errorMessage = sleepingProblem.message();
        if (sleepingProblem == Player.BedSleepingProblem.OTHER_PROBLEM) {
            failReason = FailReason.OTHER_PROBLEM;
            enterProblem = BedEnterProblem.OTHER;
        } else if (sleepingProblem == Player.BedSleepingProblem.NOT_SAFE) {
            failReason = FailReason.NOT_SAFE;
            enterProblem = BedEnterProblem.NOT_SAFE;
        } else if (sleepingProblem == Player.BedSleepingProblem.OBSTRUCTED) {
            failReason = FailReason.OBSTRUCTED;
            enterProblem = BedEnterProblem.OBSTRUCTED;
        } else if (sleepingProblem == Player.BedSleepingProblem.TOO_FAR_AWAY) {
            failReason = FailReason.TOO_FAR_AWAY;
            enterProblem = BedEnterProblem.TOO_FAR_AWAY;
        } else if (sleepingProblem == Player.BedSleepingProblem.EXPLOSION) {
            failReason = FailReason.EXPLOSION;
            enterProblem = BedEnterProblem.EXPLOSION;
            errorMessage = (Component)bedRule.errorMessage().orElse(null);
        } else if (bedRule.canSleep() == Rule.NEVER) {
            failReason = FailReason.NOT_POSSIBLE_HERE;
        } else if (bedRule.canSleep() == Rule.WHEN_DARK) {
            failReason = FailReason.NOT_POSSIBLE_NOW;
        }

        if (failReason == null) {
            failReason = FailReason.OTHER_PROBLEM;
            enterProblem = BedEnterProblem.OTHER;
        }

        return Pair.of(
            failReason,
            new BedEnterActionImpl(
                asBedRuleResult(bedRule.canSleep(), bedRule.canSleep().test(player.level())),
                asBedRuleResult(bedRule.canSetSpawn(), bedRule.canSetSpawn().test(player.level())),
                enterProblem,
                errorMessage == null ? null : PaperAdventure.asAdventure(errorMessage)
            )
        );
    }

    public static BedRuleResult asBedRuleResult(Rule rule, boolean value) {
        if (rule == Rule.ALWAYS) {
            return BedRuleResult.ALLOWED;
        } else if (rule == Rule.WHEN_DARK) {
            return value ? BedRuleResult.ALLOWED : BedRuleResult.TOO_MUCH_LIGHT;
        } else if (rule == Rule.NEVER) {
            return BedRuleResult.NEVER;
        } else {
            throw new IllegalArgumentException(rule.toString());
        }
    }

    public static PlayerBedFailEnterEvent callPlayerBedFailEnterEvent(Player player, BlockPos bed, Player.BedSleepingProblem bedSleepingProblem) {
        BedRule bedRule = (BedRule)player.level().environmentAttributes().getDimensionValue(EnvironmentAttributes.BED_RULE);
        Pair<FailReason, BedEnterAction> actionPair = asFailReason(player, bedRule, bedSleepingProblem);
        PlayerBedFailEnterEvent event = new PlayerBedFailEnterEvent(
            (org.bukkit.entity.Player)player.getBukkitEntity(),
            (FailReason)actionPair.getFirst(),
            CraftBlock.at(player.level(), bed),
            bedSleepingProblem == Player.BedSleepingProblem.EXPLOSION,
            ((BedEnterAction)actionPair.getSecond()).errorMessage(),
            (BedEnterAction)actionPair.getSecond()
        );
        event.callEvent();
        return event;
    }

    public static Either<Player.BedSleepingProblem, Unit> callPlayerBedEnterEvent(
        Player player, BlockPos bed, Either<Player.BedSleepingProblem, Unit> nmsBedResult
    ) {
        BedRule bedRule = (BedRule)player.level().environmentAttributes().getDimensionValue(EnvironmentAttributes.BED_RULE);
        Pair<BedEnterResult, BedEnterActionImpl> bedEnterResult = (Pair<BedEnterResult, BedEnterActionImpl>)nmsBedResult.mapBoth(
                sleepingProblem -> {
                    BedEnterResult enterResult = null;
                    BedEnterProblem enterProblem = null;
                    Component errorMessage = sleepingProblem.message();
                    if (sleepingProblem == Player.BedSleepingProblem.OTHER_PROBLEM) {
                        enterResult = BedEnterResult.OTHER_PROBLEM;
                        enterProblem = BedEnterProblem.OTHER;
                    } else if (sleepingProblem == Player.BedSleepingProblem.NOT_SAFE) {
                        enterResult = BedEnterResult.NOT_SAFE;
                        enterProblem = BedEnterProblem.NOT_SAFE;
                    } else if (sleepingProblem == Player.BedSleepingProblem.OBSTRUCTED) {
                        enterResult = BedEnterResult.OBSTRUCTED;
                        enterProblem = BedEnterProblem.OBSTRUCTED;
                    } else if (sleepingProblem == Player.BedSleepingProblem.TOO_FAR_AWAY) {
                        enterResult = BedEnterResult.TOO_FAR_AWAY;
                        enterProblem = BedEnterProblem.TOO_FAR_AWAY;
                    } else if (sleepingProblem == Player.BedSleepingProblem.EXPLOSION) {
                        enterResult = BedEnterResult.EXPLOSION;
                        enterProblem = BedEnterProblem.EXPLOSION;
                        errorMessage = (Component)bedRule.errorMessage().orElse(null);
                    } else if (bedRule.canSleep() == Rule.NEVER) {
                        enterResult = BedEnterResult.NOT_POSSIBLE_HERE;
                    } else if (bedRule.canSleep() == Rule.WHEN_DARK) {
                        enterResult = BedEnterResult.NOT_POSSIBLE_NOW;
                    }

                    if (enterResult == null) {
                        enterResult = BedEnterResult.OTHER_PROBLEM;
                        enterProblem = BedEnterProblem.OTHER;
                    }

                    return Pair.of(
                        enterResult,
                        new BedEnterActionImpl(
                            asBedRuleResult(bedRule.canSleep(), bedRule.canSleep().test(player.level())),
                            asBedRuleResult(bedRule.canSetSpawn(), bedRule.canSetSpawn().test(player.level())),
                            enterProblem,
                            errorMessage == null ? null : PaperAdventure.asAdventure(errorMessage)
                        )
                    );
                },
                t -> Pair.of(
                    BedEnterResult.OK,
                    new BedEnterActionImpl(
                        asBedRuleResult(bedRule.canSleep(), bedRule.canSleep().test(player.level())),
                        asBedRuleResult(bedRule.canSetSpawn(), bedRule.canSetSpawn().test(player.level())),
                        null,
                        null
                    )
                )
            )
            .map(java.util.function.Function.identity(), java.util.function.Function.identity());
        PlayerBedEnterEvent event = new PlayerBedEnterEvent(
            (org.bukkit.entity.Player)player.getBukkitEntity(),
            CraftBlock.at(player.level(), bed),
            (BedEnterResult)bedEnterResult.getFirst(),
            (BedEnterAction)bedEnterResult.getSecond()
        );
        Bukkit.getServer().getPluginManager().callEvent(event);
        Result result = event.useBed();
        if (result == Result.ALLOW) {
            return Either.right(Unit.INSTANCE);
        } else {
            return result == Result.DENY ? Either.left(Player.BedSleepingProblem.OTHER_PROBLEM) : nmsBedResult;
        }
    }

    public static EntityEnterLoveModeEvent callEntityEnterLoveModeEvent(Player entityHuman, Animal entityAnimal, int loveTicks) {
        EntityEnterLoveModeEvent entityEnterLoveModeEvent = new EntityEnterLoveModeEvent(
            (Animals)entityAnimal.getBukkitEntity(), entityHuman != null ? entityHuman.getBukkitEntity() : null, loveTicks
        );
        Bukkit.getPluginManager().callEvent(entityEnterLoveModeEvent);
        return entityEnterLoveModeEvent;
    }

    public static PlayerHarvestBlockEvent callPlayerHarvestBlockEvent(
        Level world, BlockPos pos, Player player, InteractionHand hand, List<ItemStack> itemsToHarvest
    ) {
        List<org.bukkit.inventory.ItemStack> bukkitItemsToHarvest = new ArrayList<>(
            itemsToHarvest.stream().map(CraftItemStack::asBukkitCopy).collect(Collectors.toList())
        );
        PlayerHarvestBlockEvent playerHarvestBlockEvent = new PlayerHarvestBlockEvent(
            (org.bukkit.entity.Player)player.getBukkitEntity(), CraftBlock.at(world, pos), CraftEquipmentSlot.getHand(hand), bukkitItemsToHarvest
        );
        Bukkit.getPluginManager().callEvent(playerHarvestBlockEvent);
        return playerHarvestBlockEvent;
    }

    public static PlayerBucketEntityEvent callPlayerFishBucketEvent(
        net.minecraft.world.entity.LivingEntity fish, Player entityHuman, ItemStack originalBucket, ItemStack entityBucket, InteractionHand hand
    ) {
        org.bukkit.entity.Player player = (org.bukkit.entity.Player)entityHuman.getBukkitEntity();
        EquipmentSlot handSlot = CraftEquipmentSlot.getHand(hand);
        PlayerBucketEntityEvent event;
        if (fish instanceof AbstractFish) {
            event = new PlayerBucketFishEvent(
                player, (Fish)fish.getBukkitEntity(), CraftItemStack.asBukkitCopy(originalBucket), CraftItemStack.asBukkitCopy(entityBucket), handSlot
            );
        } else {
            event = new PlayerBucketEntityEvent(
                player, fish.getBukkitEntity(), CraftItemStack.asBukkitCopy(originalBucket), CraftItemStack.asBukkitCopy(entityBucket), handSlot
            );
        }

        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static TradeSelectEvent callTradeSelectEvent(int newIndex, MerchantMenu merchant) {
        TradeSelectEvent tradeSelectEvent = new TradeSelectEvent(merchant.getBukkitView(), newIndex);
        Bukkit.getPluginManager().callEvent(tradeSelectEvent);
        return tradeSelectEvent;
    }

    public static boolean handleBellRingEvent(Level world, BlockPos position, Direction direction, net.minecraft.world.entity.Entity entity) {
        Block block = CraftBlock.at(world, position);
        BlockFace bukkitDirection = CraftBlock.notchToBlockFace(direction);
        BellRingEvent event = new io.papermc.paper.event.block.BellRingEvent(block, bukkitDirection, entity != null ? entity.getBukkitEntity() : null);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static Stream<net.minecraft.world.entity.LivingEntity> handleBellResonateEvent(Level world, BlockPos position, List<LivingEntity> bukkitEntities) {
        Block block = CraftBlock.at(world, position);
        BellResonateEvent event = new BellResonateEvent(block, bukkitEntities);
        Bukkit.getPluginManager().callEvent(event);
        return event.getResonatedEntities().stream().map(bukkitEntity -> ((CraftLivingEntity)bukkitEntity).getHandle());
    }

    public static BlockMultiPlaceEvent callBlockMultiPlaceEvent(
        ServerLevel level, Player player, InteractionHand hand, List<BlockState> blockStates, BlockPos clickedPos
    ) {
        org.bukkit.entity.Player cplayer = (org.bukkit.entity.Player)player.getBukkitEntity();
        Block clickedBlock = CraftBlock.at(level, clickedPos);
        boolean canBuild = true;

        for (BlockState blockState : blockStates) {
            if (!canBuild(level, cplayer, blockState.getX(), blockState.getZ())) {
                canBuild = false;
                break;
            }
        }

        EquipmentSlot handSlot = CraftEquipmentSlot.getHand(hand);
        BlockMultiPlaceEvent event = new BlockMultiPlaceEvent(blockStates, clickedBlock, cplayer.getInventory().getItem(handSlot), cplayer, canBuild, handSlot);
        event.callEvent();
        return event;
    }

    public static BlockPlaceEvent callBlockPlaceEvent(ServerLevel level, Player player, InteractionHand hand, BlockState replacedSnapshot, BlockPos clickedPos) {
        org.bukkit.entity.Player cplayer = (org.bukkit.entity.Player)player.getBukkitEntity();
        Block clickedBlock = CraftBlock.at(level, clickedPos);
        Block placedBlock = replacedSnapshot.getBlock();
        boolean canBuild = canBuild(level, cplayer, placedBlock.getX(), placedBlock.getZ());
        EquipmentSlot handSlot = CraftEquipmentSlot.getHand(hand);
        BlockPlaceEvent event = new BlockPlaceEvent(
            placedBlock, replacedSnapshot, clickedBlock, cplayer.getInventory().getItem(handSlot), cplayer, canBuild, handSlot
        );
        event.callEvent();
        return event;
    }

    public static void handleBlockDropItemEvent(Block block, BlockState state, ServerPlayer player, List<ItemEntity> items) {
        List<Item> list = new ArrayList<>();

        for (ItemEntity item : items) {
            list.add((Item)item.getBukkitEntity());
        }

        BlockDropItemEvent event = new BlockDropItemEvent(block, state, player.getBukkitEntity(), list);
        Bukkit.getPluginManager().callEvent(event);
        if (!event.isCancelled()) {
            for (Item bukkit : list) {
                if (!bukkit.isValid()) {
                    net.minecraft.world.entity.Entity item = ((CraftItem)bukkit).getHandle();
                    item.level().addFreshEntity(item);
                }
            }
        } else {
            for (Item bukkitx : list) {
                if (bukkitx.isValid()) {
                    bukkitx.remove();
                }
            }
        }
    }

    public static EntityPlaceEvent callEntityPlaceEvent(UseOnContext context, net.minecraft.world.entity.Entity entity) {
        return callEntityPlaceEvent(context.getLevel(), context.getClickedPos(), context.getClickedFace(), context.getPlayer(), entity, context.getHand());
    }

    public static EntityPlaceEvent callEntityPlaceEvent(
        Level world, BlockPos clickedPos, Direction clickedFace, Player player, net.minecraft.world.entity.Entity entity, InteractionHand hand
    ) {
        org.bukkit.entity.Player cplayer = player == null ? null : (org.bukkit.entity.Player)player.getBukkitEntity();
        Block clickedBlock = CraftBlock.at(world, clickedPos);
        BlockFace blockFace = CraftBlock.notchToBlockFace(clickedFace);
        EntityPlaceEvent event = new EntityPlaceEvent(entity.getBukkitEntity(), cplayer, clickedBlock, blockFace, CraftEquipmentSlot.getHand(hand));
        entity.level().getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static PlayerBucketEmptyEvent callPlayerBucketEmptyEvent(
        Level world, Player player, BlockPos changed, BlockPos clicked, Direction clickedFace, ItemStack itemInHand, InteractionHand hand
    ) {
        return (PlayerBucketEmptyEvent)getPlayerBucketEvent(false, world, player, changed, clicked, clickedFace, itemInHand, Items.BUCKET, hand);
    }

    public static PlayerBucketFillEvent callPlayerBucketFillEvent(
        Level world,
        Player player,
        BlockPos changed,
        BlockPos clicked,
        Direction clickedFace,
        ItemStack itemInHand,
        net.minecraft.world.item.Item bucket,
        InteractionHand hand
    ) {
        return (PlayerBucketFillEvent)getPlayerBucketEvent(true, world, player, clicked, changed, clickedFace, itemInHand, bucket, hand);
    }

    private static PlayerEvent getPlayerBucketEvent(
        boolean isFilling,
        Level world,
        Player player,
        BlockPos changed,
        BlockPos clicked,
        Direction clickedFace,
        ItemStack bucket,
        net.minecraft.world.item.Item item,
        InteractionHand hand
    ) {
        org.bukkit.entity.Player cplayer = (org.bukkit.entity.Player)player.getBukkitEntity();
        CraftItemStack itemInHand = CraftItemStack.asNewCraftStack(item);
        Material bucketItem = CraftItemType.minecraftToBukkit(bucket.getItem());
        Block block = CraftBlock.at(world, changed);
        Block clickedBlock = CraftBlock.at(world, clicked);
        BlockFace blockFace = CraftBlock.notchToBlockFace(clickedFace);
        EquipmentSlot handSlot = CraftEquipmentSlot.getHand(hand);
        PlayerEvent event;
        if (isFilling) {
            event = new PlayerBucketFillEvent(cplayer, block, clickedBlock, blockFace, bucketItem, itemInHand, handSlot);
            ((PlayerBucketFillEvent)event).setCancelled(!canBuild(world, cplayer, changed.getX(), changed.getZ()));
        } else {
            event = new PlayerBucketEmptyEvent(cplayer, block, clickedBlock, blockFace, bucketItem, itemInHand, handSlot);
            ((PlayerBucketEmptyEvent)event).setCancelled(!canBuild(world, cplayer, changed.getX(), changed.getZ()));
        }

        event.callEvent();
        return event;
    }

    public static PlayerInteractEvent callPlayerInteractEvent(Player player, Action action, ItemStack item, InteractionHand hand) {
        if (action != Action.LEFT_CLICK_AIR && action != Action.RIGHT_CLICK_AIR) {
            throw new AssertionError(String.format("%s performing %s with %s", player, action, item));
        } else {
            return callPlayerInteractEvent(player, action, null, Direction.SOUTH, item, hand);
        }
    }

    public static PlayerInteractEvent callPlayerInteractEvent(
        Player player, Action action, BlockPos pos, Direction direction, ItemStack item, InteractionHand hand
    ) {
        return callPlayerInteractEvent(player, action, pos, direction, item, false, hand, null);
    }

    public static PlayerInteractEvent callPlayerInteractEvent(
        Player player, Action action, BlockPos pos, Direction direction, ItemStack item, boolean cancelledBlock, InteractionHand hand, Vec3 targetPos
    ) {
        return callPlayerInteractEvent(player, action, pos, direction, item, cancelledBlock, false, hand, targetPos);
    }

    public static PlayerInteractEvent callPlayerInteractEvent(
        Player player,
        Action action,
        BlockPos pos,
        Direction direction,
        ItemStack item,
        boolean cancelledBlock,
        boolean cancelledItem,
        InteractionHand hand,
        Vec3 targetPos
    ) {
        org.bukkit.entity.Player cplayer = player == null ? null : (org.bukkit.entity.Player)player.getBukkitEntity();
        CraftItemStack itemInHand = CraftItemStack.asCraftMirror(item);
        Vector clickedPos = null;
        if (pos != null && targetPos != null) {
            clickedPos = CraftVector.toBukkit(targetPos.subtract(Vec3.atLowerCornerOf(pos)));
        }

        CraftServer craftServer = (CraftServer)cplayer.getServer();
        Block clickedBlock = null;
        if (pos != null) {
            clickedBlock = CraftBlock.at(player.level(), pos);
        } else {
            switch (action) {
                case LEFT_CLICK_BLOCK:
                    action = Action.LEFT_CLICK_AIR;
                    break;
                case RIGHT_CLICK_BLOCK:
                    action = Action.RIGHT_CLICK_AIR;
            }
        }

        BlockFace blockFace = CraftBlock.notchToBlockFace(direction);
        if (itemInHand.isEmpty()) {
            itemInHand = null;
        }

        PlayerInteractEvent event = new PlayerInteractEvent(
            cplayer,
            action,
            itemInHand,
            clickedBlock,
            blockFace,
            hand == null ? null : (hand == InteractionHand.OFF_HAND ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND),
            clickedPos
        );
        if (cancelledBlock) {
            event.setUseInteractedBlock(Result.DENY);
        }

        if (cancelledItem) {
            event.setUseItemInHand(Result.DENY);
        }

        craftServer.getPluginManager().callEvent(event);
        return event;
    }

    public static EntityTransformEvent callEntityTransformEvent(
        net.minecraft.world.entity.LivingEntity original, net.minecraft.world.entity.LivingEntity converted, TransformReason transformReason
    ) {
        return callEntityTransformEvent(original, Collections.singletonList(converted), transformReason);
    }

    public static EntityTransformEvent callEntityTransformEvent(
        net.minecraft.world.entity.LivingEntity original, List<net.minecraft.world.entity.LivingEntity> convertedList, TransformReason convertType
    ) {
        List<Entity> list = new ArrayList<>();

        for (net.minecraft.world.entity.LivingEntity entityLiving : convertedList) {
            list.add(entityLiving.getBukkitEntity());
        }

        EntityTransformEvent event = new EntityTransformEvent(original.getBukkitEntity(), list, convertType);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static EntityShootBowEvent callEntityShootBowEvent(
        net.minecraft.world.entity.LivingEntity entity,
        ItemStack bow,
        ItemStack consumableItem,
        net.minecraft.world.entity.Entity entityArrow,
        InteractionHand hand,
        float force,
        boolean consumeItem
    ) {
        LivingEntity shooter = (LivingEntity)entity.getBukkitEntity();
        CraftItemStack itemInHand = CraftItemStack.asCraftMirror(bow);
        CraftItemStack itemConsumable = CraftItemStack.asCraftMirror(consumableItem);
        Entity arrow = entityArrow.getBukkitEntity();
        if (itemInHand.isEmpty()) {
            itemInHand = null;
        }

        EntityShootBowEvent event = new EntityShootBowEvent(shooter, itemInHand, itemConsumable, arrow, CraftEquipmentSlot.getHand(hand), force, consumeItem);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static VillagerCareerChangeEvent callVillagerCareerChangeEvent(Villager villager, Profession future, ChangeReason reason) {
        VillagerCareerChangeEvent event = new VillagerCareerChangeEvent((org.bukkit.entity.Villager)villager.getBukkitEntity(), future, reason);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static BlockDamageEvent callBlockDamageEvent(ServerPlayer player, BlockPos pos, Direction direction, ItemStack item, boolean instaBreak) {
        CraftItemStack itemInHand = CraftItemStack.asCraftMirror(item);
        Block clickedBlock = CraftBlock.at(player.level(), pos);
        BlockDamageEvent event = new BlockDamageEvent(player.getBukkitEntity(), clickedBlock, CraftBlock.notchToBlockFace(direction), itemInHand, instaBreak);
        event.callEvent();
        return event;
    }

    public static BlockDamageAbortEvent callBlockDamageAbortEvent(ServerPlayer player, BlockPos pos, ItemStack item) {
        CraftItemStack itemInHand = CraftItemStack.asCraftMirror(item);
        Block clickedBlock = CraftBlock.at(player.level(), pos);
        BlockDamageAbortEvent event = new BlockDamageAbortEvent(player.getBukkitEntity(), clickedBlock, itemInHand);
        event.callEvent();
        return event;
    }

    public static boolean doEntityAddEventCalling(Level world, net.minecraft.world.entity.Entity entity, SpawnReason spawnReason) {
        if (entity == null) {
            return false;
        } else {
            Cancellable event = null;
            if (entity instanceof net.minecraft.world.entity.LivingEntity && !(entity instanceof ServerPlayer)) {
                event = callCreatureSpawnEvent((net.minecraft.world.entity.LivingEntity)entity, spawnReason);
            } else if (entity instanceof ItemEntity) {
                event = callItemSpawnEvent((ItemEntity)entity);
            } else if (entity.getBukkitEntity() instanceof Projectile) {
                event = callProjectileLaunchEvent(entity);
            } else if (entity.getBukkitEntity() instanceof Vehicle) {
                event = callVehicleCreateEvent(entity);
            } else if (entity.getBukkitEntity() instanceof LightningStrike) {
                org.bukkit.event.weather.LightningStrikeEvent.Cause cause = switch (spawnReason) {
                    case COMMAND -> org.bukkit.event.weather.LightningStrikeEvent.Cause.COMMAND;
                    case CUSTOM -> org.bukkit.event.weather.LightningStrikeEvent.Cause.CUSTOM;
                    case SPAWNER -> org.bukkit.event.weather.LightningStrikeEvent.Cause.SPAWNER;
                    default -> org.bukkit.event.weather.LightningStrikeEvent.Cause.UNKNOWN;
                };
                if (cause == org.bukkit.event.weather.LightningStrikeEvent.Cause.UNKNOWN && spawnReason == SpawnReason.DEFAULT) {
                    return true;
                }

                event = callLightningStrikeEvent((LightningStrike)entity.getBukkitEntity(), cause);
            } else if (!(entity instanceof ServerPlayer)) {
                event = callEntitySpawnEvent(entity);
            }

            if (event == null || !event.isCancelled() && !entity.isRemoved()) {
                if (entity instanceof ExperienceOrb xp) {
                    double radius = world.spigotConfig.expMerge;
                    event = callEntitySpawnEvent(entity);
                    if (radius > 0.0 && !event.isCancelled() && !entity.isRemoved()) {
                        long maxValue = world.paperConfig().entities.behavior.experienceMergeMaxValue;
                        boolean mergeUnconditionally = maxValue <= 0L;
                        if (mergeUnconditionally || xp.getValue() < maxValue) {
                            for (net.minecraft.world.entity.Entity e : world.getEntities(entity, entity.getBoundingBox().inflate(radius, radius, radius))) {
                                if (e instanceof ExperienceOrb loopItem
                                    && !loopItem.isRemoved()
                                    && xp.count == loopItem.count
                                    && (mergeUnconditionally || loopItem.getValue() < maxValue)
                                    && new ExperienceOrbMergeEvent(
                                            (org.bukkit.entity.ExperienceOrb)entity.getBukkitEntity(),
                                            (org.bukkit.entity.ExperienceOrb)loopItem.getBukkitEntity()
                                        )
                                        .callEvent()) {
                                    long newTotal = (long)xp.getValue() + loopItem.getValue();
                                    if ((int)newTotal >= 0) {
                                        if (!mergeUnconditionally && newTotal > maxValue) {
                                            loopItem.setValue((int)(newTotal - maxValue));
                                            xp.setValue((int)maxValue);
                                        } else {
                                            xp.setValue(xp.getValue() + loopItem.getValue());
                                            loopItem.discard(null);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                return true;
            } else {
                net.minecraft.world.entity.Entity vehicle = entity.getVehicle();
                if (vehicle != null) {
                    vehicle.discard(null);
                }

                for (net.minecraft.world.entity.Entity passenger : entity.getIndirectPassengers()) {
                    passenger.discard(null);
                }

                entity.discard(null);
                return false;
            }
        }
    }

    public static EntitySpawnEvent callEntitySpawnEvent(net.minecraft.world.entity.Entity entity) {
        Entity bukkitEntity = entity.getBukkitEntity();
        EntitySpawnEvent event = new EntitySpawnEvent(bukkitEntity);
        bukkitEntity.getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static CreatureSpawnEvent callCreatureSpawnEvent(net.minecraft.world.entity.LivingEntity entityliving, SpawnReason spawnReason) {
        LivingEntity entity = (LivingEntity)entityliving.getBukkitEntity();
        CraftServer craftServer = (CraftServer)entity.getServer();
        CreatureSpawnEvent event = new CreatureSpawnEvent(entity, spawnReason);
        craftServer.getPluginManager().callEvent(event);
        return event;
    }

    public static EntityTameEvent callEntityTameEvent(Mob entity, Player tamer) {
        Entity bukkitEntity = entity.getBukkitEntity();
        AnimalTamer bukkitTamer = tamer != null ? tamer.getBukkitEntity() : null;
        CraftServer craftServer = (CraftServer)bukkitEntity.getServer();
        EntityTameEvent event = new EntityTameEvent((LivingEntity)bukkitEntity, bukkitTamer);
        craftServer.getPluginManager().callEvent(event);
        return event;
    }

    public static ItemSpawnEvent callItemSpawnEvent(ItemEntity entityitem) {
        Item entity = (Item)entityitem.getBukkitEntity();
        CraftServer craftServer = (CraftServer)entity.getServer();
        ItemSpawnEvent event = new ItemSpawnEvent(entity);
        craftServer.getPluginManager().callEvent(event);
        return event;
    }

    public static ItemDespawnEvent callItemDespawnEvent(ItemEntity entityitem) {
        Item entity = (Item)entityitem.getBukkitEntity();
        ItemDespawnEvent event = new ItemDespawnEvent(entity, entity.getLocation());
        entity.getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static boolean callItemMergeEvent(ItemEntity merging, ItemEntity mergingWith) {
        Item entityMerging = (Item)merging.getBukkitEntity();
        Item entityMergingWith = (Item)mergingWith.getBukkitEntity();
        ItemMergeEvent event = new ItemMergeEvent(entityMerging, entityMergingWith);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static PotionSplashEvent callPotionSplashEvent(ThrownSplashPotion potion, @Nullable HitResult position, Map<LivingEntity, Double> affectedEntities) {
        ThrownPotion thrownPotion = (ThrownPotion)potion.getBukkitEntity();
        Block hitBlock = null;
        BlockFace hitFace = null;
        if (position != null && position.getType() == Type.BLOCK) {
            BlockHitResult positionBlock = (BlockHitResult)position;
            hitBlock = CraftBlock.at(potion.level(), positionBlock.getBlockPos());
            hitFace = CraftBlock.notchToBlockFace(positionBlock.getDirection());
        }

        Entity hitEntity = null;
        if (position != null && position.getType() == Type.ENTITY) {
            hitEntity = ((EntityHitResult)position).getEntity().getBukkitEntity();
        }

        PotionSplashEvent event = new PotionSplashEvent(thrownPotion, hitEntity, hitBlock, hitFace, affectedEntities);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static LingeringPotionSplashEvent callLingeringPotionSplashEvent(ThrownLingeringPotion potion, @Nullable HitResult position, AreaEffectCloud cloud) {
        ThrownPotion thrownPotion = (ThrownPotion)potion.getBukkitEntity();
        org.bukkit.entity.AreaEffectCloud effectCloud = (org.bukkit.entity.AreaEffectCloud)cloud.getBukkitEntity();
        Block hitBlock = null;
        BlockFace hitFace = null;
        if (position != null && position.getType() == Type.BLOCK) {
            BlockHitResult positionBlock = (BlockHitResult)position;
            hitBlock = CraftBlock.at(potion.level(), positionBlock.getBlockPos());
            hitFace = CraftBlock.notchToBlockFace(positionBlock.getDirection());
        }

        Entity hitEntity = null;
        if (position != null && position.getType() == Type.ENTITY) {
            hitEntity = ((EntityHitResult)position).getEntity().getBukkitEntity();
        }

        LingeringPotionSplashEvent event = new LingeringPotionSplashEvent(thrownPotion, hitEntity, hitBlock, hitFace, effectCloud);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static WaterBottleSplashEvent callWaterBottleSplashEvent(
        AbstractThrownPotion potion,
        @Nullable HitResult hitResult,
        Map<LivingEntity, Double> affectedEntities,
        Set<LivingEntity> rehydrate,
        Set<LivingEntity> extinguish
    ) {
        ThrownPotion thrownPotion = (ThrownPotion)potion.getBukkitEntity();
        Block hitBlock = null;
        BlockFace hitFace = null;
        Entity hitEntity = null;
        if (hitResult != null) {
            if (hitResult.getType() == Type.BLOCK) {
                BlockHitResult blockHitResult = (BlockHitResult)hitResult;
                hitBlock = CraftBlock.at(potion.level(), blockHitResult.getBlockPos());
                hitFace = CraftBlock.notchToBlockFace(blockHitResult.getDirection());
            } else if (hitResult.getType() == Type.ENTITY) {
                hitEntity = ((EntityHitResult)hitResult).getEntity().getBukkitEntity();
            }
        }

        WaterBottleSplashEvent event = new WaterBottleSplashEvent(thrownPotion, hitEntity, hitBlock, hitFace, affectedEntities, rehydrate, extinguish);
        event.callEvent();
        return event;
    }

    public static BlockFadeEvent callBlockFadeEvent(LevelAccessor world, BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        CraftBlockState snapshot = CraftBlockStates.getBlockState(world, pos);
        snapshot.setData(state);
        BlockFadeEvent event = new BlockFadeEvent(snapshot.getBlock(), snapshot);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static boolean handleMoistureChangeEvent(Level world, BlockPos pos, net.minecraft.world.level.block.state.BlockState state, @UpdateFlags int flags) {
        CraftBlockState snapshot = CraftBlockStates.getBlockState(world, pos);
        snapshot.setData(state);
        MoistureChangeEvent event = new MoistureChangeEvent(snapshot.getBlock(), snapshot);
        if (event.callEvent()) {
            snapshot.place(flags);
            return true;
        } else {
            return false;
        }
    }

    public static boolean handleBlockSpreadEvent(
        LevelAccessor world, BlockPos source, BlockPos target, net.minecraft.world.level.block.state.BlockState state, @UpdateFlags int flags
    ) {
        return handleBlockSpreadEvent(world, source, target, state, flags, false);
    }

    public static boolean handleBlockSpreadEvent(
        LevelAccessor world,
        BlockPos source,
        BlockPos target,
        net.minecraft.world.level.block.state.BlockState state,
        @UpdateFlags int flags,
        boolean checkSetResult
    ) {
        if (!(world instanceof Level)) {
            boolean result = world.setBlock(target, state, flags);
            return !checkSetResult || result;
        } else {
            CraftBlockState snapshot = CraftBlockStates.getBlockState(world, target);
            snapshot.setData(state);
            BlockSpreadEvent event = new BlockSpreadEvent(
                snapshot.getBlock(), CraftBlock.at(world, sourceBlockOverride != null ? sourceBlockOverride : source), snapshot
            );
            if (!event.callEvent()) {
                return false;
            } else {
                boolean result = snapshot.place(flags);
                return !checkSetResult || result;
            }
        }
    }

    public static EntityDeathEvent callEntityDeathEvent(net.minecraft.world.entity.LivingEntity victim, DamageSource damageSource) {
        return callEntityDeathEvent(victim, damageSource, new ArrayList<>(0));
    }

    public static EntityDeathEvent callEntityDeathEvent(
        net.minecraft.world.entity.LivingEntity victim, DamageSource damageSource, List<net.minecraft.world.entity.Entity.DefaultDrop> drops
    ) {
        return callEntityDeathEvent(victim, damageSource, drops, Runnables.doNothing());
    }

    private static void applyUlyxRaidBehaviorConfig(
        net.minecraft.world.entity.LivingEntity victim, DamageSource damageSource, List<net.minecraft.world.entity.Entity.DefaultDrop> drops
    ) {
        if (victim instanceof Raider raider) {
            boolean oldRaidBehavior = UlyxConfig.isAlternativeFarmsRaidsOldBehavior();
            boolean allowOminousBottleDrops = !oldRaidBehavior && UlyxConfig.isAlternativeFarmsRaidsDropOminousBottles();
            if (!allowOminousBottleDrops) {
                drops.removeIf(defaultDrop -> {
                    if (defaultDrop == null) {
                        return false;
                    } else {
                        org.bukkit.inventory.ItemStack stack = defaultDrop.stack();
                        return stack != null && stack.getType() == Material.OMINOUS_BOTTLE;
                    }
                });
            }

            if (oldRaidBehavior && raider.isPatrolLeader() && !raider.hasActiveRaid()) {
                if (damageSource.getEntity() instanceof ServerPlayer killer) {
                    MobEffectInstance var9 = killer.getEffect(MobEffects.BAD_OMEN);
                    int amplifier = Math.min(4, var9 == null ? 0 : var9.getAmplifier() + 1);
                    killer.addEffect(
                        new MobEffectInstance(MobEffects.BAD_OMEN, 120000, amplifier, false, false, true),
                        raider,
                        org.bukkit.event.entity.EntityPotionEffectEvent.Cause.UNKNOWN
                    );
                }
            }
        }
    }

    public static EntityDeathEvent callEntityDeathEvent(
        net.minecraft.world.entity.LivingEntity victim,
        DamageSource damageSource,
        List<net.minecraft.world.entity.Entity.DefaultDrop> drops,
        Runnable lootCheck
    ) {
        applyUlyxRaidBehaviorConfig(victim, damageSource, drops);
        CraftLivingEntity entity = (CraftLivingEntity)victim.getBukkitEntity();
        CraftDamageSource bukkitDamageSource = new CraftDamageSource(damageSource);
        CraftWorld world = (CraftWorld)entity.getWorld();
        EntityDeathEvent event = new EntityDeathEvent(
            entity,
            bukkitDamageSource,
            new TransformingRandomAccessList<>(drops, net.minecraft.world.entity.Entity.DefaultDrop::stack, FROM_FUNCTION),
            victim.getExpReward(world.getHandle(), damageSource.getEntity())
        );
        populateFields(victim, event);
        Bukkit.getServer().getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return event;
        } else {
            playDeathSound(victim, event, damageSource);
            victim.expToDrop = event.getDroppedExp();
            lootCheck.run();

            for (net.minecraft.world.entity.Entity.DefaultDrop drop : drops) {
                if (drop != null) {
                    org.bukkit.inventory.ItemStack stack = drop.stack();
                    if (stack != null && stack.getType() != Material.AIR && stack.getAmount() != 0) {
                        drop.runConsumer(s -> world.dropItem(entity.getLocation(), s));
                    }
                }
            }

            return event;
        }
    }

    public static PlayerDeathEvent callPlayerDeathEvent(
        ServerPlayer victim,
        DamageSource damageSource,
        List<net.minecraft.world.entity.Entity.DefaultDrop> drops,
        net.kyori.adventure.text.Component deathMessage,
        boolean showDeathMessages,
        boolean keepInventory
    ) {
        CraftPlayer entity = victim.getBukkitEntity();
        CraftDamageSource bukkitDamageSource = new CraftDamageSource(damageSource);
        PlayerDeathEvent event = new PlayerDeathEvent(
            entity,
            bukkitDamageSource,
            new TransformingRandomAccessList<>(drops, net.minecraft.world.entity.Entity.DefaultDrop::stack, FROM_FUNCTION),
            victim.getExpReward(victim.level(), damageSource.getEntity()),
            0,
            deathMessage,
            showDeathMessages
        );
        event.setKeepInventory(keepInventory);
        event.setKeepLevel(victim.keepLevel);
        populateFields(victim, event);
        Bukkit.getServer().getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return event;
        } else {
            playDeathSound(victim, event, damageSource);
            victim.keepLevel = event.getKeepLevel();
            victim.newLevel = event.getNewLevel();
            victim.newTotalExp = event.getNewTotalExp();
            victim.expToDrop = event.getDroppedExp();
            victim.newExp = event.getNewExp();

            for (net.minecraft.world.entity.Entity.DefaultDrop drop : drops) {
                if (drop != null) {
                    org.bukkit.inventory.ItemStack stack = drop.stack();
                    if (stack != null && stack.getType() != Material.AIR) {
                        drop.runConsumer(s -> victim.drop(CraftItemStack.unwrap(s), true, false));
                    }
                }
            }

            return event;
        }
    }

    private static void populateFields(net.minecraft.world.entity.LivingEntity victim, EntityDeathEvent event) {
        event.setReviveHealth(event.getEntity().getAttribute(Attribute.MAX_HEALTH).getValue());
        event.setShouldPlayDeathSound(!victim.silentDeath && !victim.isSilent());
        SoundEvent soundEffect = victim.getDeathSound();
        event.setDeathSound(soundEffect != null ? CraftSound.minecraftToBukkit(soundEffect) : null);
        event.setDeathSoundCategory(SoundCategory.valueOf(victim.getSoundSource().name()));
        event.setDeathSoundVolume(victim.getSoundVolume());
        event.setDeathSoundPitch(victim.getVoicePitch());
    }

    private static void playDeathSound(net.minecraft.world.entity.LivingEntity victim, EntityDeathEvent event, DamageSource damageSource) {
        if (event.shouldPlayDeathSound() && event.getDeathSound() != null && event.getDeathSoundCategory() != null) {
            Player source = victim instanceof Player ? (Player)victim : null;
            double x = event.getEntity().getLocation().getX();
            double y = event.getEntity().getLocation().getY();
            double z = event.getEntity().getLocation().getZ();
            SoundEvent soundEffect = CraftSound.bukkitToMinecraft(event.getDeathSound());
            SoundSource soundCategory = SoundSource.valueOf(event.getDeathSoundCategory().name());
            victim.level().playSound(source, x, y, z, soundEffect, soundCategory, event.getDeathSoundVolume(), event.getDeathSoundPitch());
            victim.playSecondaryHurtSound(damageSource);
        }
    }

    private static EntityDamageEvent handleEntityDamageEvent(
        net.minecraft.world.entity.Entity entity,
        DamageSource source,
        Map<DamageModifier, Double> modifiers,
        Map<DamageModifier, Function<? super Double, Double>> modifierFunctions
    ) {
        return handleEntityDamageEvent(entity, source, modifiers, modifierFunctions, false);
    }

    private static EntityDamageEvent handleEntityDamageEvent(
        net.minecraft.world.entity.Entity entity,
        DamageSource source,
        Map<DamageModifier, Double> modifiers,
        Map<DamageModifier, Function<? super Double, Double>> modifierFunctions,
        boolean cancelled
    ) {
        CraftDamageSource bukkitDamageSource = new CraftDamageSource(source);
        net.minecraft.world.entity.Entity damager = source.eventEntityDamager() != null ? source.eventEntityDamager() : source.getDirectEntity();
        if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            if (damager == null) {
                return callEntityDamageEvent(
                    source.eventBlockDamager(),
                    source.causingBlockSnapshot(),
                    entity,
                    DamageCause.BLOCK_EXPLOSION,
                    bukkitDamageSource,
                    modifiers,
                    modifierFunctions,
                    cancelled
                );
            } else {
                DamageCause damageCause = damager.getBukkitEntity() instanceof TNTPrimed ? DamageCause.BLOCK_EXPLOSION : DamageCause.ENTITY_EXPLOSION;
                return callEntityDamageEvent(damager, entity, damageCause, bukkitDamageSource, modifiers, modifierFunctions, cancelled, source.isCritical());
            }
        } else if (damager != null || source.getDirectEntity() != null) {
            DamageCause cause = DamageCause.ENTITY_ATTACK;
            if (source.knownCause() != null) {
                cause = source.knownCause();
            } else if (damager instanceof net.minecraft.world.entity.projectile.Projectile) {
                if (damager.getBukkitEntity() instanceof ThrownPotion) {
                    cause = DamageCause.MAGIC;
                } else if (damager.getBukkitEntity() instanceof Projectile) {
                    cause = DamageCause.PROJECTILE;
                }
            } else if (source.is(DamageTypes.THORNS)) {
                cause = DamageCause.THORNS;
            } else if (source.is(DamageTypes.SONIC_BOOM)) {
                cause = DamageCause.SONIC_BOOM;
            } else if (source.is(DamageTypes.FALLING_STALACTITE) || source.is(DamageTypes.FALLING_BLOCK) || source.is(DamageTypes.FALLING_ANVIL)) {
                cause = DamageCause.FALLING_BLOCK;
            } else if (source.is(DamageTypes.LIGHTNING_BOLT)) {
                cause = DamageCause.LIGHTNING;
            } else if (source.is(DamageTypes.FALL)) {
                cause = DamageCause.FALL;
            } else if (source.is(DamageTypes.DRAGON_BREATH)) {
                cause = DamageCause.DRAGON_BREATH;
            } else if (source.is(DamageTypes.MAGIC)) {
                cause = DamageCause.MAGIC;
            }

            return callEntityDamageEvent(damager, entity, cause, bukkitDamageSource, modifiers, modifierFunctions, cancelled, source.isCritical());
        } else if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
            return callEntityDamageEvent(
                source.eventBlockDamager(),
                source.causingBlockSnapshot(),
                entity,
                DamageCause.VOID,
                bukkitDamageSource,
                modifiers,
                modifierFunctions,
                cancelled
            );
        } else if (source.is(DamageTypes.LAVA)) {
            return callEntityDamageEvent(
                source.eventBlockDamager(),
                source.causingBlockSnapshot(),
                entity,
                DamageCause.LAVA,
                bukkitDamageSource,
                modifiers,
                modifierFunctions,
                cancelled
            );
        } else if (source.eventBlockDamager() == null) {
            DamageCause cause;
            if (source.knownCause() != null) {
                cause = source.knownCause();
            } else if (source.is(DamageTypes.IN_FIRE)) {
                cause = DamageCause.FIRE;
            } else if (source.is(DamageTypes.STARVE)) {
                cause = DamageCause.STARVATION;
            } else if (source.is(DamageTypes.WITHER)) {
                cause = DamageCause.WITHER;
            } else if (source.is(DamageTypes.IN_WALL)) {
                cause = DamageCause.SUFFOCATION;
            } else if (source.is(DamageTypes.DROWN)) {
                cause = DamageCause.DROWNING;
            } else if (source.is(DamageTypes.ON_FIRE)) {
                cause = DamageCause.FIRE_TICK;
            } else if (source.is(DamageTypes.MAGIC)) {
                cause = DamageCause.MAGIC;
            } else if (source.is(DamageTypes.FALL)) {
                cause = DamageCause.FALL;
            } else if (source.is(DamageTypes.FLY_INTO_WALL)) {
                cause = DamageCause.FLY_INTO_WALL;
            } else if (source.is(DamageTypes.CRAMMING)) {
                cause = DamageCause.CRAMMING;
            } else if (source.is(DamageTypes.DRY_OUT)) {
                cause = DamageCause.DRYOUT;
            } else if (source.is(DamageTypes.FREEZE)) {
                cause = DamageCause.FREEZE;
            } else if (source.is(DamageTypes.GENERIC_KILL)) {
                cause = DamageCause.KILL;
            } else if (source.is(DamageTypes.OUTSIDE_BORDER)) {
                cause = DamageCause.WORLD_BORDER;
            } else {
                cause = DamageCause.CUSTOM;
            }

            return callEntityDamageEvent(null, entity, cause, bukkitDamageSource, modifiers, modifierFunctions, cancelled, source.isCritical());
        } else {
            DamageCause cause;
            if (source.knownCause() != null) {
                cause = source.knownCause();
            } else if (source.is(DamageTypes.CACTUS)
                || source.is(DamageTypes.SWEET_BERRY_BUSH)
                || source.is(DamageTypes.STALAGMITE)
                || source.is(DamageTypes.FALLING_STALACTITE)
                || source.is(DamageTypes.FALLING_ANVIL)) {
                cause = DamageCause.CONTACT;
            } else if (source.is(DamageTypes.HOT_FLOOR)) {
                cause = DamageCause.HOT_FLOOR;
            } else if (source.is(DamageTypes.MAGIC)) {
                cause = DamageCause.MAGIC;
            } else if (source.is(DamageTypes.IN_FIRE)) {
                cause = DamageCause.FIRE;
            } else if (source.is(DamageTypes.CAMPFIRE)) {
                cause = DamageCause.CAMPFIRE;
            } else {
                cause = DamageCause.CUSTOM;
            }

            return callEntityDamageEvent(
                source.eventBlockDamager(), source.causingBlockSnapshot(), entity, cause, bukkitDamageSource, modifiers, modifierFunctions, cancelled
            );
        }
    }

    private static EntityDamageEvent callEntityDamageEvent(
        net.minecraft.world.entity.Entity damager,
        net.minecraft.world.entity.Entity damagee,
        DamageCause cause,
        org.bukkit.damage.DamageSource bukkitDamageSource,
        Map<DamageModifier, Double> modifiers,
        Map<DamageModifier, Function<? super Double, Double>> modifierFunctions,
        boolean cancelled,
        boolean critical
    ) {
        EntityDamageEvent event;
        if (damager != null) {
            event = new EntityDamageByEntityEvent(
                damager.getBukkitEntity(), damagee.getBukkitEntity(), cause, bukkitDamageSource, modifiers, modifierFunctions, critical
            );
        } else {
            event = new EntityDamageEvent(damagee.getBukkitEntity(), cause, bukkitDamageSource, modifiers, modifierFunctions);
        }

        return callEntityDamageEvent(event, damagee, cancelled);
    }

    private static EntityDamageEvent callEntityDamageEvent(
        Block damager,
        BlockState damagerState,
        net.minecraft.world.entity.Entity damagee,
        DamageCause cause,
        org.bukkit.damage.DamageSource bukkitDamageSource,
        Map<DamageModifier, Double> modifiers,
        Map<DamageModifier, Function<? super Double, Double>> modifierFunctions,
        boolean cancelled
    ) {
        EntityDamageByBlockEvent event = new EntityDamageByBlockEvent(
            damager, damagerState, damagee.getBukkitEntity(), cause, bukkitDamageSource, modifiers, modifierFunctions
        );
        return callEntityDamageEvent(event, damagee, cancelled);
    }

    private static EntityDamageEvent callEntityDamageEvent(EntityDamageEvent event, net.minecraft.world.entity.Entity damagee, boolean cancelled) {
        event.setCancelled(cancelled);
        event.callEvent();
        if (!event.isCancelled()) {
            event.getEntity().setLastDamageCause(event);
        } else {
            damagee.lastDamageCancelled = true;
        }

        return event;
    }

    public static EntityDamageEvent handleLivingEntityDamageEvent(
        net.minecraft.world.entity.Entity damagee,
        DamageSource source,
        double rawDamage,
        double freezingModifier,
        double hardHatModifier,
        double blockingModifier,
        double armorModifier,
        double resistanceModifier,
        double magicModifier,
        double absorptionModifier,
        Function<Double, Double> freezing,
        Function<Double, Double> hardHat,
        Function<Double, Double> blocking,
        Function<Double, Double> armor,
        Function<Double, Double> resistance,
        Function<Double, Double> magic,
        Function<Double, Double> absorption
    ) {
        return handleLivingEntityDamageEvent(
            damagee,
            source,
            rawDamage,
            freezingModifier,
            hardHatModifier,
            blockingModifier,
            armorModifier,
            resistanceModifier,
            magicModifier,
            absorptionModifier,
            freezing,
            hardHat,
            blocking,
            armor,
            resistance,
            magic,
            absorption,
            null
        );
    }

    public static EntityDamageEvent handleLivingEntityDamageEvent(
        net.minecraft.world.entity.Entity damagee,
        DamageSource source,
        double rawDamage,
        double freezingModifier,
        double hardHatModifier,
        double blockingModifier,
        double armorModifier,
        double resistanceModifier,
        double magicModifier,
        double absorptionModifier,
        Function<Double, Double> freezing,
        Function<Double, Double> hardHat,
        Function<Double, Double> blocking,
        Function<Double, Double> armor,
        Function<Double, Double> resistance,
        Function<Double, Double> magic,
        Function<Double, Double> absorption,
        BiConsumer<Map<DamageModifier, Double>, Map<DamageModifier, Function<? super Double, Double>>> callback
    ) {
        Map<DamageModifier, Double> modifiers = new EnumMap<>(DamageModifier.class);
        Map<DamageModifier, Function<? super Double, Double>> modifierFunctions = new EnumMap<>(DamageModifier.class);
        modifiers.put(DamageModifier.BASE, rawDamage);
        modifierFunctions.put(DamageModifier.BASE, ZERO);
        if (source.is(DamageTypeTags.IS_FREEZING)) {
            modifiers.put(DamageModifier.FREEZING, freezingModifier);
            modifierFunctions.put(DamageModifier.FREEZING, freezing);
        }

        if (source.is(DamageTypeTags.DAMAGES_HELMET)) {
            modifiers.put(DamageModifier.HARD_HAT, hardHatModifier);
            modifierFunctions.put(DamageModifier.HARD_HAT, hardHat);
        }

        if (damagee instanceof Player) {
            modifiers.put(DamageModifier.BLOCKING, blockingModifier);
            modifierFunctions.put(DamageModifier.BLOCKING, blocking);
        }

        modifiers.put(DamageModifier.ARMOR, armorModifier);
        modifierFunctions.put(DamageModifier.ARMOR, armor);
        modifiers.put(DamageModifier.RESISTANCE, resistanceModifier);
        modifierFunctions.put(DamageModifier.RESISTANCE, resistance);
        modifiers.put(DamageModifier.MAGIC, magicModifier);
        modifierFunctions.put(DamageModifier.MAGIC, magic);
        modifiers.put(DamageModifier.ABSORPTION, absorptionModifier);
        modifierFunctions.put(DamageModifier.ABSORPTION, absorption);
        if (callback != null) {
            callback.accept(modifiers, modifierFunctions);
        }

        return handleEntityDamageEvent(damagee, source, modifiers, modifierFunctions);
    }

    public static boolean handleNonLivingEntityDamageEvent(net.minecraft.world.entity.Entity entity, DamageSource source, double damage) {
        return handleNonLivingEntityDamageEvent(entity, source, damage, true);
    }

    public static boolean handleNonLivingEntityDamageEvent(
        net.minecraft.world.entity.Entity entity, DamageSource source, double damage, boolean cancelOnZeroDamage
    ) {
        return handleNonLivingEntityDamageEvent(entity, source, damage, cancelOnZeroDamage, false);
    }

    public static EntityDamageEvent callNonLivingEntityDamageEvent(
        net.minecraft.world.entity.Entity entity, DamageSource source, double damage, boolean cancelled
    ) {
        EnumMap<DamageModifier, Double> modifiers = new EnumMap<>(DamageModifier.class);
        EnumMap<DamageModifier, Function<? super Double, Double>> functions = new EnumMap<>(DamageModifier.class);
        modifiers.put(DamageModifier.BASE, damage);
        functions.put(DamageModifier.BASE, ZERO);
        return handleEntityDamageEvent(entity, source, modifiers, functions, cancelled);
    }

    public static boolean handleNonLivingEntityDamageEvent(
        net.minecraft.world.entity.Entity entity, DamageSource source, double damage, boolean cancelOnZeroDamage, boolean cancelled
    ) {
        EntityDamageEvent event = callNonLivingEntityDamageEvent(entity, source, damage, cancelled);
        return event == null ? false : event.isCancelled() || cancelOnZeroDamage && event.getDamage() == 0.0;
    }

    public static PlayerLevelChangeEvent callPlayerLevelChangeEvent(org.bukkit.entity.Player player, int oldLevel, int newLevel) {
        PlayerLevelChangeEvent event = new PlayerLevelChangeEvent(player, oldLevel, newLevel);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static PlayerExpCooldownChangeEvent callPlayerXpCooldownEvent(
        Player entity, int newCooldown, org.bukkit.event.player.PlayerExpCooldownChangeEvent.ChangeReason changeReason
    ) {
        org.bukkit.entity.Player player = (org.bukkit.entity.Player)entity.getBukkitEntity();
        PlayerExpCooldownChangeEvent event = new PlayerExpCooldownChangeEvent(player, newCooldown, changeReason);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static PlayerItemMendEvent callPlayerItemMendEvent(
        Player entity, ExperienceOrb orb, ItemStack nmsMendedItem, net.minecraft.world.entity.EquipmentSlot slot, int repairAmount, int consumedExperience
    ) {
        org.bukkit.entity.Player player = (org.bukkit.entity.Player)entity.getBukkitEntity();
        org.bukkit.inventory.ItemStack bukkitStack = CraftItemStack.asCraftMirror(nmsMendedItem);
        PlayerItemMendEvent event = new PlayerItemMendEvent(
            player, bukkitStack, CraftEquipmentSlot.getSlot(slot), (org.bukkit.entity.ExperienceOrb)orb.getBukkitEntity(), repairAmount, consumedExperience
        );
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static PlayerExpChangeEvent callPlayerExpChangeEvent(Player entity, ExperienceOrb entityOrb, int expAmount) {
        org.bukkit.entity.Player player = (org.bukkit.entity.Player)entity.getBukkitEntity();
        org.bukkit.entity.ExperienceOrb source = (org.bukkit.entity.ExperienceOrb)entityOrb.getBukkitEntity();
        PlayerExpChangeEvent event = new PlayerExpChangeEvent(player, source, expAmount);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static boolean handleBlockGrowEvent(Level world, BlockPos pos, net.minecraft.world.level.block.state.BlockState state, @UpdateFlags int flags) {
        CraftBlockState snapshot = CraftBlockStates.getBlockState(world, pos);
        snapshot.setData(state);
        BlockGrowEvent event = new BlockGrowEvent(snapshot.getBlock(), snapshot);
        if (event.callEvent()) {
            snapshot.place(flags);
            return true;
        } else {
            return false;
        }
    }

    public static FluidLevelChangeEvent callFluidLevelChangeEvent(Level world, BlockPos block, net.minecraft.world.level.block.state.BlockState newData) {
        FluidLevelChangeEvent event = new FluidLevelChangeEvent(CraftBlock.at(world, block), CraftBlockData.fromData(newData));
        world.getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static FoodLevelChangeEvent callFoodLevelChangeEvent(Player entity, int level) {
        return callFoodLevelChangeEvent(entity, level, null);
    }

    public static FoodLevelChangeEvent callFoodLevelChangeEvent(Player entity, int level, ItemStack item) {
        FoodLevelChangeEvent event = new FoodLevelChangeEvent(entity.getBukkitEntity(), level, item == null ? null : CraftItemStack.asBukkitCopy(item));
        entity.getBukkitEntity().getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static PigZapEvent callPigZapEvent(
        net.minecraft.world.entity.Entity pig, net.minecraft.world.entity.Entity lightning, net.minecraft.world.entity.Entity pigzombie
    ) {
        PigZapEvent event = new PigZapEvent((Pig)pig.getBukkitEntity(), (LightningStrike)lightning.getBukkitEntity(), (PigZombie)pigzombie.getBukkitEntity());
        pig.getBukkitEntity().getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static boolean callHorseJumpEvent(net.minecraft.world.entity.Entity horse, float power) {
        HorseJumpEvent event = new HorseJumpEvent((AbstractHorse)horse.getBukkitEntity(), power);
        horse.getBukkitEntity().getServer().getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static EntityZapEvent callEntityZapEvent(
        net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.Entity lightning, net.minecraft.world.entity.Entity changedEntity
    ) {
        EntityZapEvent event = new EntityZapEvent(entity.getBukkitEntity(), (LightningStrike)lightning.getBukkitEntity(), changedEntity.getBukkitEntity());
        entity.getBukkitEntity().getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static boolean callEntityChangeBlockEvent(
        net.minecraft.world.entity.Entity entity, BlockPos pos, net.minecraft.world.level.block.state.BlockState newState
    ) {
        return callEntityChangeBlockEvent(entity, pos, newState, false);
    }

    public static boolean callEntityChangeBlockEvent(
        net.minecraft.world.entity.Entity entity, BlockPos pos, net.minecraft.world.level.block.state.BlockState newState, boolean cancelled
    ) {
        Block block = CraftBlock.at(entity.level(), pos);
        EntityChangeBlockEvent event = new EntityChangeBlockEvent(entity.getBukkitEntity(), block, CraftBlockData.fromData(newState));
        event.setCancelled(cancelled);
        event.getEntity().getServer().getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static CreeperPowerEvent callCreeperPowerEvent(
        net.minecraft.world.entity.Entity creeper, net.minecraft.world.entity.Entity lightning, PowerCause cause
    ) {
        CreeperPowerEvent event = new CreeperPowerEvent((Creeper)creeper.getBukkitEntity(), (LightningStrike)lightning.getBukkitEntity(), cause);
        creeper.getBukkitEntity().getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static EntityTargetEvent callEntityTargetEvent(
        net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.Entity target, TargetReason reason
    ) {
        EntityTargetEvent event = new EntityTargetEvent(entity.getBukkitEntity(), target == null ? null : target.getBukkitEntity(), reason);
        entity.getBukkitEntity().getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static EntityTargetLivingEntityEvent callEntityTargetLivingEvent(
        net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.LivingEntity target, TargetReason reason
    ) {
        EntityTargetLivingEntityEvent event = new EntityTargetLivingEntityEvent(
            entity.getBukkitEntity(), target == null ? null : (LivingEntity)target.getBukkitEntity(), reason
        );
        entity.getBukkitEntity().getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static EntityBreakDoorEvent callEntityBreakDoorEvent(
        net.minecraft.world.entity.Entity entity, BlockPos pos, net.minecraft.world.level.block.state.BlockState newState
    ) {
        Entity entity1 = entity.getBukkitEntity();
        Block block = CraftBlock.at(entity.level(), pos);
        EntityBreakDoorEvent event = new EntityBreakDoorEvent((LivingEntity)entity1, block, newState.createCraftBlockData());
        entity1.getServer().getPluginManager().callEvent(event);
        return event;
    }

    @Nullable
    public static AbstractContainerMenu callInventoryOpenEvent(ServerPlayer player, AbstractContainerMenu container) {
        return (AbstractContainerMenu)callInventoryOpenEventWithTitle(player, container).getSecond();
    }

    public static Pair<net.kyori.adventure.text.@Nullable Component, @Nullable AbstractContainerMenu> callInventoryOpenEventWithTitle(
        ServerPlayer player, AbstractContainerMenu container
    ) {
        return callInventoryOpenEventWithTitle(player, container, false);
    }

    public static Pair<net.kyori.adventure.text.@Nullable Component, @Nullable AbstractContainerMenu> callInventoryOpenEventWithTitle(
        ServerPlayer player, AbstractContainerMenu container, boolean cancelled
    ) {
        container.startOpen();
        if (player.containerMenu != player.inventoryMenu) {
            player.connection.handleContainerClose(new ServerboundContainerClosePacket(player.containerMenu.containerId), Reason.OPEN_NEW);
        }

        CraftServer server = player.level().getCraftServer();
        CraftPlayer craftPlayer = player.getBukkitEntity();
        player.containerMenu.transferTo(container, craftPlayer);
        InventoryOpenEvent event = new InventoryOpenEvent(container.getBukkitView());
        event.setCancelled(cancelled);
        server.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            container.transferTo(player.containerMenu, craftPlayer);
            return Pair.of(null, null);
        } else {
            return Pair.of(event.titleOverride(), container);
        }
    }

    public static ItemStack callPreCraftEvent(
        CraftingContainer matrix, Container resultInventory, ItemStack result, InventoryView lastCraftView, boolean isRepair
    ) {
        CraftInventoryCrafting inventory = new CraftInventoryCrafting(matrix, resultInventory);
        inventory.setResult(CraftItemStack.asCraftMirror(result));
        PrepareItemCraftEvent event = new PrepareItemCraftEvent(inventory, lastCraftView, isRepair);
        Bukkit.getPluginManager().callEvent(event);
        return CraftItemStack.asNMSCopy(event.getInventory().getResult());
    }

    public static CrafterCraftEvent callCrafterCraftEvent(BlockPos pos, Level world, ItemStack result, RecipeHolder<CraftingRecipe> holder) {
        CraftBlock block = CraftBlock.at(world, pos);
        CraftItemStack itemStack = CraftItemStack.asCraftMirror(result);
        org.bukkit.inventory.CraftingRecipe craftingRecipe = (org.bukkit.inventory.CraftingRecipe)holder.toBukkitRecipe();
        CrafterCraftEvent crafterCraftEvent = new CrafterCraftEvent(block, craftingRecipe, itemStack);
        Bukkit.getPluginManager().callEvent(crafterCraftEvent);
        return crafterCraftEvent;
    }

    @Deprecated
    public static ProjectileCollideEvent callProjectileCollideEvent(net.minecraft.world.entity.Entity entity, EntityHitResult position) {
        Projectile projectile = (Projectile)entity.getBukkitEntity();
        Entity collided = position.getEntity().getBukkitEntity();
        ProjectileCollideEvent event = new ProjectileCollideEvent(projectile, collided);
        if (projectile.getShooter() instanceof org.bukkit.entity.Player
            && collided instanceof org.bukkit.entity.Player
            && !((org.bukkit.entity.Player)projectile.getShooter()).canSee((org.bukkit.entity.Player)collided)) {
            event.setCancelled(true);
            return event;
        } else {
            Bukkit.getPluginManager().callEvent(event);
            return event;
        }
    }

    public static ProjectileLaunchEvent callProjectileLaunchEvent(net.minecraft.world.entity.Entity entity) {
        Projectile bukkitEntity = (Projectile)entity.getBukkitEntity();
        ProjectileLaunchEvent event = new ProjectileLaunchEvent(bukkitEntity);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static ProjectileHitEvent callProjectileHitEvent(net.minecraft.world.entity.Entity entity, HitResult hitResult) {
        if (hitResult.getType() == Type.MISS) {
            return null;
        } else {
            Block hitBlock = null;
            BlockFace hitFace = null;
            if (hitResult.getType() == Type.BLOCK) {
                BlockHitResult positionBlock = (BlockHitResult)hitResult;
                hitBlock = CraftBlock.at(entity.level(), positionBlock.getBlockPos());
                hitFace = CraftBlock.notchToBlockFace(positionBlock.getDirection());
            }

            Entity hitEntity = null;
            if (hitResult.getType() == Type.ENTITY) {
                hitEntity = ((EntityHitResult)hitResult).getEntity().getBukkitEntity();
            }

            boolean cancelled = false;
            if (hitEntity != null && hitResult instanceof EntityHitResult entityHitResult) {
                cancelled = callProjectileCollideEvent(entity, entityHitResult).isCancelled();
            }

            ProjectileHitEvent event = new ProjectileHitEvent((Projectile)entity.getBukkitEntity(), hitEntity, hitBlock, hitFace);
            event.setCancelled(cancelled);
            entity.level().getCraftServer().getPluginManager().callEvent(event);
            return event;
        }
    }

    public static ExpBottleEvent callExpBottleEvent(net.minecraft.world.entity.Entity entity, HitResult hitResult, int exp) {
        ThrownExpBottle bottle = (ThrownExpBottle)entity.getBukkitEntity();
        Block hitBlock = null;
        BlockFace hitFace = null;
        if (hitResult.getType() == Type.BLOCK) {
            BlockHitResult positionBlock = (BlockHitResult)hitResult;
            hitBlock = CraftBlock.at(entity.level(), positionBlock.getBlockPos());
            hitFace = CraftBlock.notchToBlockFace(positionBlock.getDirection());
        }

        Entity hitEntity = null;
        if (hitResult.getType() == Type.ENTITY) {
            hitEntity = ((EntityHitResult)hitResult).getEntity().getBukkitEntity();
        }

        ExpBottleEvent event = new ExpBottleEvent(bottle, hitEntity, hitBlock, hitFace, exp);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static boolean callBinaryRedstoneChange(LevelAccessor level, BlockPos pos, boolean willBePowered) {
        int oldCurrent = willBePowered ? 0 : 15;
        int newCurrent = willBePowered ? 15 : 0;
        return callRedstoneChange(level, pos, oldCurrent, newCurrent).getNewCurrent() == newCurrent;
    }

    public static BlockRedstoneEvent callRedstoneChange(LevelAccessor level, BlockPos pos, int oldCurrent, int newCurrent) {
        BlockRedstoneEvent event = new BlockRedstoneEvent(CraftBlock.at(level, pos), oldCurrent, newCurrent);
        event.callEvent();
        return event;
    }

    public static NotePlayEvent callNotePlayEvent(Level world, BlockPos pos, NoteBlockInstrument instrument, int note) {
        NotePlayEvent event = new NotePlayEvent(CraftBlock.at(world, pos), Instrument.getByType((byte)instrument.ordinal()), new Note(note));
        world.getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static void callPlayerItemBreakEvent(ServerPlayer human, ItemStack brokenItem) {
        CraftItemStack item = CraftItemStack.asCraftMirror(brokenItem);
        PlayerItemBreakEvent event = new PlayerItemBreakEvent(human.getBukkitEntity(), item);
        Bukkit.getPluginManager().callEvent(event);
    }

    public static BlockIgniteEvent callBlockIgniteEvent(Level world, BlockPos pos, BlockPos sourcePos) {
        Block igniter = CraftBlock.at(world, sourcePos);

        BlockIgniteEvent event = new BlockIgniteEvent(CraftBlock.at(world, pos), switch (igniter.getType()) {
            case LAVA -> IgniteCause.LAVA;
            case DISPENSER -> IgniteCause.FLINT_AND_STEEL;
            default -> IgniteCause.SPREAD;
        }, igniter);
        world.getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static BlockIgniteEvent callBlockIgniteEvent(Level world, BlockPos pos, net.minecraft.world.entity.Entity igniter) {
        Entity bukkitIgniter = igniter.getBukkitEntity();

        IgniteCause cause = switch (bukkitIgniter.getType()) {
            case END_CRYSTAL -> IgniteCause.ENDER_CRYSTAL;
            case LIGHTNING_BOLT -> IgniteCause.LIGHTNING;
            case SMALL_FIREBALL, FIREBALL -> IgniteCause.FIREBALL;
            case ARROW -> IgniteCause.ARROW;
            default -> IgniteCause.FLINT_AND_STEEL;
        };
        if (igniter instanceof net.minecraft.world.entity.projectile.Projectile) {
            net.minecraft.world.entity.Entity shooter = ((net.minecraft.world.entity.projectile.Projectile)igniter).getOwner();
            if (shooter != null) {
                bukkitIgniter = shooter.getBukkitEntity();
            }
        }

        BlockIgniteEvent event = new BlockIgniteEvent(CraftBlock.at(world, pos), cause, bukkitIgniter);
        world.getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static BlockIgniteEvent callBlockIgniteEvent(Level world, BlockPos pos, Explosion explosion) {
        Entity igniter = explosion.getDirectSourceEntity() == null ? null : explosion.getDirectSourceEntity().getBukkitEntity();
        BlockIgniteEvent event = new BlockIgniteEvent(CraftBlock.at(world, pos), IgniteCause.EXPLOSION, igniter);
        world.getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static BlockIgniteEvent callBlockIgniteEvent(Level world, BlockPos pos, IgniteCause cause, net.minecraft.world.entity.Entity igniter) {
        BlockIgniteEvent event = new BlockIgniteEvent(CraftBlock.at(world, pos), cause, igniter.getBukkitEntity());
        world.getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static void handleInventoryCloseEvent(Player human, Reason reason) {
        InventoryCloseEvent event = new InventoryCloseEvent(human.containerMenu.getBukkitView(), reason);
        human.level().getCraftServer().getPluginManager().callEvent(event);
        human.containerMenu.transferTo(human.inventoryMenu, human.getBukkitEntity());
    }

    public static ItemStack handleEditBookEvent(ServerPlayer player, int itemInHandIndex, ItemStack itemInHand, ItemStack newBookItem) {
        PlayerEditBookEvent editBookEvent = new PlayerEditBookEvent(
            player.getBukkitEntity(),
            itemInHandIndex >= 0 && itemInHandIndex <= 8 ? itemInHandIndex : -1,
            (BookMeta)CraftItemStack.getItemMeta(itemInHand),
            (BookMeta)CraftItemStack.getItemMeta(newBookItem),
            newBookItem.is(Items.WRITTEN_BOOK)
        );
        player.level().getCraftServer().getPluginManager().callEvent(editBookEvent);
        if (itemInHand != null && itemInHand.is(Items.WRITABLE_BOOK)) {
            if (!editBookEvent.isCancelled()) {
                if (editBookEvent.isSigning()) {
                    itemInHand.setItem(Items.WRITTEN_BOOK);
                }

                BookMeta meta = editBookEvent.getNewBookMeta();
                CraftItemStack.setItemMeta(itemInHand, meta);
            } else {
                player.containerMenu.forceSlot(player.getInventory(), itemInHandIndex);
            }
        }

        return itemInHand;
    }

    public static void callRecipeBookSettingsEvent(ServerPlayer player, RecipeBookType type, boolean open, boolean filter) {
        org.bukkit.event.player.PlayerRecipeBookSettingsChangeEvent.RecipeBookType bukkitType = org.bukkit.event.player.PlayerRecipeBookSettingsChangeEvent.RecipeBookType.values()[type.ordinal()];
        Bukkit.getPluginManager().callEvent(new PlayerRecipeBookSettingsChangeEvent(player.getBukkitEntity(), bukkitType, open, filter));
    }

    public static boolean handlePlayerUnleashEntityEvent(
        Leashable leashable, @Nullable Player player, @Nullable InteractionHand hand, boolean dropLeash, boolean resendState
    ) {
        return leashable instanceof net.minecraft.world.entity.Entity entity
            ? handlePlayerUnleashEntityEvent(entity, player, hand, dropLeash, resendState)
            : true;
    }

    public static boolean handlePlayerUnleashEntityEvent(
        net.minecraft.world.entity.Entity entity, @Nullable Player player, @Nullable InteractionHand hand, boolean dropLeash, boolean resendState
    ) {
        if (player != null && hand != null) {
            PlayerUnleashEntityEvent event = new PlayerUnleashEntityEvent(
                entity.getBukkitEntity(), (org.bukkit.entity.Player)player.getBukkitEntity(), CraftEquipmentSlot.getHand(hand), dropLeash
            );
            entity.level().getCraftServer().getPluginManager().callEvent(event);
            if (event.isCancelled()) {
                if (resendState && entity instanceof Leashable leashable) {
                    ((ServerPlayer)player).connection.send(new ClientboundSetEntityLinkPacket(entity, leashable.getLeashHolder()));
                }

                return false;
            } else {
                if (entity instanceof Leashable leashable) {
                    if (event.isDropLeash()) {
                        leashable.dropLeash();
                    } else {
                        leashable.removeLeash();
                    }
                }

                return true;
            }
        } else {
            if (entity instanceof Leashable leashablex) {
                if (dropLeash) {
                    leashablex.dropLeash();
                } else {
                    leashablex.removeLeash();
                }
            }

            return true;
        }
    }

    public static boolean handlePlayerLeashEntityEvent(Leashable leashed, net.minecraft.world.entity.Entity leashHolder, Player player, InteractionHand hand) {
        return leashed instanceof net.minecraft.world.entity.Entity leashedEntity
            ? !callPlayerLeashEntityEvent(leashedEntity, leashHolder, player, hand).isCancelled()
            : true;
    }

    @Nullable
    public static PlayerLeashEntityEvent callPlayerLeashEntityEvent(
        Leashable leashed, net.minecraft.world.entity.Entity leashHolder, Player player, InteractionHand hand
    ) {
        return leashed instanceof net.minecraft.world.entity.Entity leashedEntity ? callPlayerLeashEntityEvent(leashedEntity, leashHolder, player, hand) : null;
    }

    public static PlayerLeashEntityEvent callPlayerLeashEntityEvent(
        net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.Entity leashHolder, Player player, InteractionHand hand
    ) {
        PlayerLeashEntityEvent event = new PlayerLeashEntityEvent(
            entity.getBukkitEntity(), leashHolder.getBukkitEntity(), (org.bukkit.entity.Player)player.getBukkitEntity(), CraftEquipmentSlot.getHand(hand)
        );
        entity.level().getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static boolean callPlayerRiptideEvent(Player player, ItemStack tridentItemStack, float velocityX, float velocityY, float velocityZ) {
        PlayerRiptideEvent event = new PlayerRiptideEvent(
            (org.bukkit.entity.Player)player.getBukkitEntity(), CraftItemStack.asCraftMirror(tridentItemStack), new Vector(velocityX, velocityY, velocityZ)
        );
        return event.callEvent();
    }

    public static BlockShearEntityEvent callBlockShearEntityEvent(
        net.minecraft.world.entity.Entity animal, Block dispenser, CraftItemStack is, List<ItemStack> drops
    ) {
        BlockShearEntityEvent bse = new BlockShearEntityEvent(dispenser, animal.getBukkitEntity(), is, Lists.transform(drops, CraftItemStack::asCraftMirror));
        Bukkit.getPluginManager().callEvent(bse);
        return bse;
    }

    public static PlayerShearEntityEvent handlePlayerShearEntityEvent(
        Player player, net.minecraft.world.entity.Entity sheared, ItemStack shears, InteractionHand hand, List<ItemStack> drops
    ) {
        if (!(player instanceof ServerPlayer)) {
            return null;
        } else {
            PlayerShearEntityEvent event = new PlayerShearEntityEvent(
                (org.bukkit.entity.Player)player.getBukkitEntity(),
                sheared.getBukkitEntity(),
                CraftItemStack.asCraftMirror(shears),
                hand == InteractionHand.OFF_HAND ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND,
                Lists.transform(drops, CraftItemStack::asCraftMirror)
            );
            Bukkit.getPluginManager().callEvent(event);
            return event;
        }
    }

    public static Cancellable handleStatisticsIncrease(Player entityHuman, Stat<?> statistic, int current, int newValue) {
        org.bukkit.entity.Player player = ((ServerPlayer)entityHuman).getBukkitEntity();
        Statistic stat = CraftStatistic.getBukkitStatistic(statistic);
        if (stat == null) {
            System.err.println("Unhandled statistic: " + statistic);
            return null;
        } else {
            switch (stat) {
                case FALL_ONE_CM:
                case BOAT_ONE_CM:
                case CLIMB_ONE_CM:
                case WALK_ON_WATER_ONE_CM:
                case WALK_UNDER_WATER_ONE_CM:
                case FLY_ONE_CM:
                case HORSE_ONE_CM:
                case MINECART_ONE_CM:
                case PIG_ONE_CM:
                case PLAY_ONE_MINUTE:
                case SWIM_ONE_CM:
                case WALK_ONE_CM:
                case SPRINT_ONE_CM:
                case CROUCH_ONE_CM:
                case TIME_SINCE_DEATH:
                case SNEAK_TIME:
                case TOTAL_WORLD_TIME:
                case TIME_SINCE_REST:
                case AVIATE_ONE_CM:
                case STRIDER_ONE_CM:
                case HAPPY_GHAST_ONE_CM:
                case NAUTILUS_ONE_CM:
                    return null;
                default:
                    Event event;
                    if (stat.getType() == org.bukkit.Statistic.Type.UNTYPED) {
                        event = new PlayerStatisticIncrementEvent(player, stat, current, newValue);
                    } else if (stat.getType() == org.bukkit.Statistic.Type.ENTITY) {
                        @SuppressWarnings("unchecked")
                        Stat<net.minecraft.world.entity.EntityType<?>> entityStatistic = (Stat<net.minecraft.world.entity.EntityType<?>>)statistic;
                        EntityType entityType = CraftStatistic.getEntityTypeFromStatistic(entityStatistic);
                        event = new PlayerStatisticIncrementEvent(player, stat, current, newValue, entityType);
                    } else {
                        Material material = CraftStatistic.getMaterialFromStatistic(statistic);
                        event = new PlayerStatisticIncrementEvent(player, stat, current, newValue, material);
                    }

                    event.callEvent();
                    return (Cancellable)event;
            }
        }
    }

    public static boolean callFireworkExplodeEvent(FireworkRocketEntity firework) {
        FireworkExplodeEvent event = new FireworkExplodeEvent((Firework)firework.getBukkitEntity());
        if (!event.callEvent()) {
            firework.discard(null);
            return false;
        } else {
            return true;
        }
    }

    public static PrepareAnvilEvent callPrepareAnvilEvent(AnvilView view, ItemStack item) {
        view.getTopInventory().setItem(2, CraftItemStack.asCraftMirror(item));
        return null;
    }

    public static PrepareGrindstoneEvent callPrepareGrindstoneEvent(InventoryView view, ItemStack item) {
        view.getTopInventory().setItem(2, CraftItemStack.asCraftMirror(item));
        return null;
    }

    public static PrepareSmithingEvent callPrepareSmithingEvent(InventoryView view, ItemStack item) {
        view.getTopInventory().setItem(3, CraftItemStack.asCraftMirror(item));
        return null;
    }

    public static void callPrepareResultEvent(AbstractContainerMenu container, int resultSlot) {
        InventoryView view = container.getBukkitView();
        org.bukkit.inventory.ItemStack origItem = view.getTopInventory().getItem(resultSlot);
        CraftItemStack result = origItem != null ? CraftItemStack.asCraftCopy(origItem) : null;
        PrepareResultEvent event;
        if (view.getTopInventory() instanceof AnvilInventory && view instanceof AnvilView anvilView) {
            event = new PrepareAnvilEvent(anvilView, result);
        } else if (view.getTopInventory() instanceof GrindstoneInventory) {
            event = new PrepareGrindstoneEvent(view, result);
        } else if (view.getTopInventory() instanceof SmithingInventory) {
            event = new PrepareSmithingEvent(view, result);
        } else {
            event = new PrepareResultEvent(view, result);
        }

        event.callEvent();
        event.getInventory().setItem(resultSlot, event.getResult());
        container.broadcastChanges();
    }

    public static SpawnerSpawnEvent callSpawnerSpawnEvent(net.minecraft.world.entity.Entity spawnee, BlockPos pos) {
        CraftEntity entity = spawnee.getBukkitEntity();
        BlockState state = CraftBlock.at(spawnee.level(), pos).getState();
        if (!(state instanceof CreatureSpawner)) {
            state = null;
        }

        SpawnerSpawnEvent event = new SpawnerSpawnEvent(entity, (CreatureSpawner)state);
        entity.getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static TrialSpawnerSpawnEvent callTrialSpawnerSpawnEvent(net.minecraft.world.entity.Entity spawnee, BlockPos pos) {
        CraftEntity entity = spawnee.getBukkitEntity();
        BlockState state = CraftBlock.at(spawnee.level(), pos).getState();
        if (!(state instanceof TrialSpawner)) {
            state = null;
        }

        TrialSpawnerSpawnEvent event = new TrialSpawnerSpawnEvent(entity, (TrialSpawner)state);
        entity.getServer().getPluginManager().callEvent(event);
        return event;
    }

    public static BlockDispenseLootEvent callBlockDispenseLootEvent(
        ServerLevel level, BlockPos pos, Player player, List<ItemStack> rewardLoot, LootTable lootTable
    ) {
        List<org.bukkit.inventory.ItemStack> craftItemStacks = rewardLoot.stream().map(CraftItemStack::asBukkitCopy).collect(Collectors.toList());
        BlockDispenseLootEvent event = new BlockDispenseLootEvent(
            player == null ? null : (org.bukkit.entity.Player)player.getBukkitEntity(), CraftBlock.at(level, pos), craftItemStacks, lootTable.craftLootTable
        );
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static VaultDisplayItemEvent callVaultDisplayItemEvent(ServerLevel level, BlockPos pos, ItemStack displayitemStack) {
        VaultDisplayItemEvent event = new VaultDisplayItemEvent(CraftBlock.at(level, pos), CraftItemStack.asBukkitCopy(displayitemStack));
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static EntityToggleGlideEvent callToggleGlideEvent(net.minecraft.world.entity.LivingEntity entity, boolean gliding) {
        EntityToggleGlideEvent event = new EntityToggleGlideEvent((LivingEntity)entity.getBukkitEntity(), gliding);
        entity.level().getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static EntityToggleSwimEvent callToggleSwimEvent(net.minecraft.world.entity.LivingEntity entity, boolean swimming) {
        EntityToggleSwimEvent event = new EntityToggleSwimEvent((LivingEntity)entity.getBukkitEntity(), swimming);
        entity.level().getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static AreaEffectCloudApplyEvent callAreaEffectCloudApplyEvent(AreaEffectCloud cloud, List<LivingEntity> entities) {
        AreaEffectCloudApplyEvent event = new AreaEffectCloudApplyEvent((org.bukkit.entity.AreaEffectCloud)cloud.getBukkitEntity(), entities);
        cloud.level().getCraftServer().getPluginManager().callEvent(event);
        return event;
    }

    public static VehicleCreateEvent callVehicleCreateEvent(net.minecraft.world.entity.Entity entity) {
        Vehicle bukkitEntity = (Vehicle)entity.getBukkitEntity();
        VehicleCreateEvent event = new VehicleCreateEvent(bukkitEntity);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static EntityBreedEvent callEntityBreedEvent(
        net.minecraft.world.entity.LivingEntity child,
        net.minecraft.world.entity.LivingEntity mother,
        net.minecraft.world.entity.LivingEntity father,
        net.minecraft.world.entity.LivingEntity breeder,
        ItemStack bredWith,
        int experience
    ) {
        LivingEntity breederEntity = breeder == null ? null : (LivingEntity)breeder.getBukkitEntity();
        CraftItemStack bredWithStack = bredWith == null ? null : CraftItemStack.asCraftMirror(bredWith).clone();
        EntityBreedEvent event = new EntityBreedEvent(
            (LivingEntity)child.getBukkitEntity(),
            (LivingEntity)mother.getBukkitEntity(),
            (LivingEntity)father.getBukkitEntity(),
            breederEntity,
            bredWithStack,
            experience
        );
        event.callEvent();
        return event;
    }

    public static BlockPhysicsEvent callBlockPhysicsEvent(LevelAccessor world, BlockPos pos) {
        Block block = CraftBlock.at(world, pos);
        BlockPhysicsEvent event = new BlockPhysicsEvent(block, block.getBlockData());
        if (world instanceof Level) {
            event.callEvent();
        }

        return event;
    }

    public static EntityPotionEffectEvent callEntityPotionEffectChangeEvent(
        net.minecraft.world.entity.LivingEntity entity,
        @Nullable MobEffectInstance oldEffect,
        @Nullable MobEffectInstance newEffect,
        org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause
    ) {
        return callEntityPotionEffectChangeEvent(entity, oldEffect, newEffect, cause, true);
    }

    public static EntityPotionEffectEvent callEntityPotionEffectChangeEvent(
        net.minecraft.world.entity.LivingEntity entity,
        @Nullable MobEffectInstance oldEffect,
        @Nullable MobEffectInstance newEffect,
        org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause,
        org.bukkit.event.entity.EntityPotionEffectEvent.Action action
    ) {
        return callEntityPotionEffectChangeEvent(entity, oldEffect, newEffect, cause, action, true);
    }

    public static EntityPotionEffectEvent callEntityPotionEffectChangeEvent(
        net.minecraft.world.entity.LivingEntity entity,
        @Nullable MobEffectInstance oldEffect,
        @Nullable MobEffectInstance newEffect,
        org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause,
        boolean willOverride
    ) {
        org.bukkit.event.entity.EntityPotionEffectEvent.Action action = org.bukkit.event.entity.EntityPotionEffectEvent.Action.CHANGED;
        if (oldEffect == null) {
            action = org.bukkit.event.entity.EntityPotionEffectEvent.Action.ADDED;
        } else if (newEffect == null) {
            action = org.bukkit.event.entity.EntityPotionEffectEvent.Action.REMOVED;
        }

        return callEntityPotionEffectChangeEvent(entity, oldEffect, newEffect, cause, action, willOverride);
    }

    public static EntityPotionEffectEvent callEntityPotionEffectChangeEvent(
        net.minecraft.world.entity.LivingEntity entity,
        @Nullable MobEffectInstance oldEffect,
        @Nullable MobEffectInstance newEffect,
        org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause,
        org.bukkit.event.entity.EntityPotionEffectEvent.Action action,
        boolean willOverride
    ) {
        PotionEffect bukkitOldEffect = oldEffect == null ? null : CraftPotionUtil.toBukkit(oldEffect);
        PotionEffect bukkitNewEffect = newEffect == null ? null : CraftPotionUtil.toBukkit(newEffect);
        Preconditions.checkState(bukkitOldEffect != null || bukkitNewEffect != null, "Old and new potion effect are both null");
        EntityPotionEffectEvent event = new EntityPotionEffectEvent(
            (LivingEntity)entity.getBukkitEntity(), bukkitOldEffect, bukkitNewEffect, cause, action, willOverride
        );
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static boolean handleBlockFormEvent(Level world, BlockPos pos, net.minecraft.world.level.block.state.BlockState state, @UpdateFlags int flags) {
        return handleBlockFormEvent(world, pos, state, flags, null);
    }

    public static boolean handleBlockFormEvent(
        Level world, BlockPos pos, net.minecraft.world.level.block.state.BlockState state, @UpdateFlags int flags, net.minecraft.world.entity.@Nullable Entity entity
    ) {
        return handleBlockFormEvent(world, pos, state, flags, entity, false);
    }

    public static boolean handleBlockFormEvent(
        Level world,
        BlockPos pos,
        net.minecraft.world.level.block.state.BlockState state,
        @UpdateFlags int flags,
        net.minecraft.world.entity.@Nullable Entity entity,
        boolean checkSetResult
    ) {
        CraftBlockState snapshot = CraftBlockStates.getBlockState(world, pos);
        snapshot.setData(state);
        BlockFormEvent event = (BlockFormEvent)(entity == null
            ? new BlockFormEvent(snapshot.getBlock(), snapshot)
            : new EntityBlockFormEvent(entity.getBukkitEntity(), snapshot.getBlock(), snapshot));
        if (!event.callEvent()) {
            return false;
        } else {
            boolean result = snapshot.place(flags);
            return !checkSetResult || result;
        }
    }

    public static boolean handleBatToggleSleepEvent(net.minecraft.world.entity.Entity bat, boolean awake) {
        BatToggleSleepEvent event = new BatToggleSleepEvent((Bat)bat.getBukkitEntity(), awake);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static PlayerRecipeDiscoverEvent callPlayerRecipeListUpdateEvent(Player player, RecipeHolder<?> recipeHolder) {
        PlayerRecipeDiscoverEvent event = new PlayerRecipeDiscoverEvent(
            (org.bukkit.entity.Player)player.getBukkitEntity(),
            CraftNamespacedKey.fromMinecraft(recipeHolder.id().identifier()),
            recipeHolder.value().showNotification()
        );
        event.callEvent();
        return event;
    }

    public static EntityPickupItemEvent callEntityPickupItemEvent(net.minecraft.world.entity.Entity entity, ItemEntity item, int remaining) {
        return callEntityPickupItemEvent(entity, item, remaining, false);
    }

    public static EntityPickupItemEvent callEntityPickupItemEvent(net.minecraft.world.entity.Entity entity, ItemEntity item, int remaining, boolean cancelled) {
        EntityPickupItemEvent event = new EntityPickupItemEvent((LivingEntity)entity.getBukkitEntity(), (Item)item.getBukkitEntity(), remaining);
        event.setCancelled(cancelled);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static LightningStrikeEvent callLightningStrikeEvent(LightningStrike entity, org.bukkit.event.weather.LightningStrikeEvent.Cause cause) {
        LightningStrikeEvent event = new LightningStrikeEvent(entity.getWorld(), entity, cause);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static boolean callRaidTriggerEvent(Level level, Raid raid, ServerPlayer player) {
        RaidTriggerEvent event = new RaidTriggerEvent(new CraftRaid(raid, level), level.getWorld(), player.getBukkitEntity());
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static void callRaidFinishEvent(Level level, Raid raid, List<org.bukkit.entity.Player> players) {
        RaidFinishEvent event = new RaidFinishEvent(new CraftRaid(raid, level), level.getWorld(), players);
        Bukkit.getPluginManager().callEvent(event);
    }

    public static void callRaidStopEvent(Level level, Raid raid, org.bukkit.event.raid.RaidStopEvent.Reason reason) {
        RaidStopEvent event = new RaidStopEvent(new CraftRaid(raid, level), level.getWorld(), reason);
        Bukkit.getPluginManager().callEvent(event);
    }

    public static void callRaidSpawnWaveEvent(Level level, Raid raid, Raider leader, Set<Raider> raiders) {
        org.bukkit.entity.Raider bukkitLeader = (org.bukkit.entity.Raider)leader.getBukkitEntity();
        List<org.bukkit.entity.Raider> bukkitRaiders = new ArrayList<>(raiders.size());

        for (Raider raider : raiders) {
            bukkitRaiders.add((org.bukkit.entity.Raider)raider.getBukkitEntity());
        }

        RaidSpawnWaveEvent event = new RaidSpawnWaveEvent(new CraftRaid(raid, level), level.getWorld(), bukkitLeader, bukkitRaiders);
        event.callEvent();
    }

    public static LootGenerateEvent callLootGenerateEvent(Container inventory, LootTable lootTable, LootContext lootInfo, List<ItemStack> loot, boolean plugin) {
        CraftWorld world = lootInfo.getLevel().getWorld();
        net.minecraft.world.entity.Entity entity = (net.minecraft.world.entity.Entity)lootInfo.getOptionalParameter(LootContextParams.THIS_ENTITY);
        List<org.bukkit.inventory.ItemStack> bukkitLoot = loot.stream().map(CraftItemStack::asCraftMirror).collect(Collectors.toCollection(ArrayList::new));
        LootGenerateEvent event = new LootGenerateEvent(
            world,
            entity != null ? entity.getBukkitEntity() : null,
            inventory.getOwner(),
            lootTable.craftLootTable,
            CraftLootTable.convertContext(lootInfo),
            bukkitLoot,
            plugin
        );
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static boolean callStriderTemperatureChangeEvent(Strider strider, boolean shivering) {
        StriderTemperatureChangeEvent event = new StriderTemperatureChangeEvent((org.bukkit.entity.Strider)strider.getBukkitEntity(), shivering);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static boolean handleEntitySpellCastEvent(SpellcasterIllager caster, IllagerSpell spell) {
        EntitySpellCastEvent event = new EntitySpellCastEvent((Spellcaster)caster.getBukkitEntity(), CraftSpellcaster.toBukkitSpell(spell));
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static ArrowBodyCountChangeEvent callArrowBodyCountChangeEvent(
        net.minecraft.world.entity.LivingEntity entity, int oldAmount, int newAmount, boolean isReset
    ) {
        LivingEntity bukkitEntity = (LivingEntity)entity.getBukkitEntity();
        ArrowBodyCountChangeEvent event = new ArrowBodyCountChangeEvent(bukkitEntity, oldAmount, newAmount, isReset);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static EntityExhaustionEvent callPlayerExhaustionEvent(Player humanEntity, ExhaustionReason exhaustionReason, float exhaustion) {
        EntityExhaustionEvent event = new EntityExhaustionEvent(humanEntity.getBukkitEntity(), exhaustionReason, exhaustion);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static PiglinBarterEvent callPiglinBarterEvent(Piglin piglin, List<ItemStack> outcome, ItemStack input) {
        PiglinBarterEvent event = new PiglinBarterEvent(
            (org.bukkit.entity.Piglin)piglin.getBukkitEntity(),
            CraftItemStack.asBukkitCopy(input),
            outcome.stream().map(CraftItemStack::asBukkitCopy).collect(Collectors.toList())
        );
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static void callEntitiesLoadEvent(Level world, ChunkPos coords, List<net.minecraft.world.entity.Entity> entities) {
        List<Entity> bukkitEntities = Collections.unmodifiableList(
            entities.stream().map(net.minecraft.world.entity.Entity::getBukkitEntity).collect(Collectors.toList())
        );
        EntitiesLoadEvent event = new EntitiesLoadEvent(new CraftChunk((ServerLevel)world, coords.x, coords.z), bukkitEntities);
        Bukkit.getPluginManager().callEvent(event);
    }

    public static void callEntitiesUnloadEvent(Level world, ChunkPos coords, List<net.minecraft.world.entity.Entity> entities) {
        List<Entity> bukkitEntities = Collections.unmodifiableList(
            entities.stream().map(net.minecraft.world.entity.Entity::getBukkitEntity).collect(Collectors.toList())
        );
        EntitiesUnloadEvent event = new EntitiesUnloadEvent(new CraftChunk((ServerLevel)world, coords.x, coords.z), bukkitEntities);
        Bukkit.getPluginManager().callEvent(event);
    }

    public static boolean callTNTPrimeEvent(
        Level world, BlockPos pos, PrimeCause cause, net.minecraft.world.entity.Entity causingEntity, BlockPos causePosition
    ) {
        Entity bukkitEntity = causingEntity == null ? null : causingEntity.getBukkitEntity();
        Block bukkitBlock = causePosition == null ? null : CraftBlock.at(world, causePosition);
        TNTPrimeEvent event = new TNTPrimeEvent(CraftBlock.at(world, pos), cause, bukkitEntity, bukkitBlock);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static PlayerRecipeBookClickEvent callRecipeBookClickEvent(ServerPlayer player, Recipe recipe, boolean shiftClick) {
        PlayerRecipeBookClickEvent event = new PlayerRecipeBookClickEvent(player.getBukkitEntity(), recipe, shiftClick);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static EntityTeleportEvent callEntityTeleportEvent(net.minecraft.world.entity.Entity nmsEntity, double x, double y, double z) {
        CraftEntity entity = nmsEntity.getBukkitEntity();
        Location to = new Location(entity.getWorld(), x, y, z, nmsEntity.getYRot(), nmsEntity.getXRot());
        return callEntityTeleportEvent(nmsEntity, to);
    }

    public static EntityTeleportEvent callEntityTeleportEvent(net.minecraft.world.entity.Entity nmsEntity, Location to) {
        CraftEntity entity = nmsEntity.getBukkitEntity();
        EntityTeleportEvent event = new EntityTeleportEvent(entity, entity.getLocation(), to);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    @Nullable
    public static PortalEventResult handlePortalEvents(
        net.minecraft.world.entity.Entity entity, Location to, PortalType type, int searchRadius, int createRadius
    ) {
        PortalEventResult result;
        if (entity instanceof ServerPlayer player) {
            TeleportCause cause = switch (type) {
                case ENDER -> TeleportCause.END_PORTAL;
                case NETHER -> TeleportCause.NETHER_PORTAL;
                case END_GATEWAY -> TeleportCause.END_GATEWAY;
                case CUSTOM -> TeleportCause.PLUGIN;
                default -> throw new MatchException(null, null);
            };
            result = callPlayerPortalEvent(player, to, cause, searchRadius, createRadius);
        } else {
            result = callEntityPortalEvent(entity, to, type, searchRadius, createRadius);
        }

        return result;
    }

    @Nullable
    public static PortalEventResult callPlayerPortalEvent(ServerPlayer player, Location to, TeleportCause cause, int searchRadius, int createRadius) {
        org.bukkit.entity.Player bukkitPlayer = player.getBukkitEntity();
        Location from = bukkitPlayer.getLocation();
        PlayerPortalEvent event = new PlayerPortalEvent(bukkitPlayer, from, to, cause, searchRadius, true, createRadius);
        event.callEvent();
        return !event.isCancelled() && event.getTo() != null && event.getTo().getWorld() != null && player.isAlive()
            ? new PortalEventResult(event.getTo(), event.getSearchRadius(), event.getCreationRadius(), event.getCanCreatePortal())
            : null;
    }

    @Nullable
    public static PortalEventResult callEntityPortalEvent(
        net.minecraft.world.entity.Entity entity, Location to, PortalType type, int searchRadius, int createRadius
    ) {
        Entity bukkitEntity = entity.getBukkitEntity();
        Location from = bukkitEntity.getLocation();
        EntityPortalEvent event = new EntityPortalEvent(bukkitEntity, from, to, searchRadius, true, createRadius, type);
        event.callEvent();
        return !event.isCancelled() && event.getTo() != null && event.getTo().getWorld() != null && entity.isAlive()
            ? new PortalEventResult(event.getTo(), event.getSearchRadius(), event.getCreationRadius(), event.getCanCreatePortal())
            : null;
    }

    public static boolean callEntityInteractEvent(net.minecraft.world.entity.Entity nmsEntity, Block block) {
        EntityInteractEvent event = new EntityInteractEvent(nmsEntity.getBukkitEntity(), block);
        Bukkit.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    public static EntityExplodeEvent callEntityExplodeEvent(net.minecraft.world.entity.Entity entity, List<Block> blocks, float yield, BlockInteraction effect) {
        EntityExplodeEvent event = new EntityExplodeEvent(
            entity.getBukkitEntity(), entity.getBukkitEntity().getLocation(), blocks, yield, CraftExplosionResult.toExplosionResult(effect)
        );
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static BlockExplodeEvent callBlockExplodeEvent(Block block, BlockState state, List<Block> blocks, float yield, BlockInteraction effect) {
        BlockExplodeEvent event = new BlockExplodeEvent(block, state, blocks, yield, CraftExplosionResult.toExplosionResult(effect));
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static ExplosionPrimeEvent callExplosionPrimeEvent(Explosive explosive) {
        ExplosionPrimeEvent event = new ExplosionPrimeEvent(explosive);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static ExplosionPrimeEvent callExplosionPrimeEvent(net.minecraft.world.entity.Entity nmsEntity, float size, boolean fire) {
        ExplosionPrimeEvent event = new ExplosionPrimeEvent(nmsEntity.getBukkitEntity(), size, fire);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    public static EntityKnockbackEvent callEntityKnockbackEvent(
        CraftLivingEntity entity,
        net.minecraft.world.entity.Entity pusher,
        net.minecraft.world.entity.Entity attacker,
        io.papermc.paper.event.entity.EntityKnockbackEvent.Cause cause,
        double force,
        Vec3 knockback
    ) {
        Vector apiKnockback = CraftVector.toBukkit(knockback);
        Vector currentVelocity = entity.getVelocity();
        Vector legacyFinalKnockback = currentVelocity.clone().add(apiKnockback);
        KnockbackCause legacyCause = KnockbackCause.valueOf(cause.name());
        org.bukkit.event.entity.EntityKnockbackEvent legacyEvent;
        if (pusher != null) {
            legacyEvent = new EntityKnockbackByEntityEvent(entity, pusher.getBukkitEntity(), legacyCause, force, apiKnockback, legacyFinalKnockback);
        } else {
            legacyEvent = new org.bukkit.event.entity.EntityKnockbackEvent(entity, legacyCause, force, apiKnockback, legacyFinalKnockback);
        }

        legacyEvent.callEvent();
        apiKnockback = legacyEvent.getFinalKnockback().subtract(currentVelocity);
        EntityKnockbackEvent event;
        if (attacker != null) {
            event = new com.destroystokyo.paper.event.entity.EntityKnockbackByEntityEvent(entity, attacker.getBukkitEntity(), cause, (float)force, apiKnockback);
        } else {
            event = new EntityKnockbackEvent(entity, cause, apiKnockback);
        }

        event.setCancelled(legacyEvent.isCancelled());
        event.callEvent();
        return event;
    }

    public static void callEntityRemoveEvent(net.minecraft.world.entity.Entity entity, org.bukkit.event.entity.EntityRemoveEvent.Cause cause) {
        if (!(entity instanceof ServerPlayer)) {
            if (cause != null) {
                if (!entity.generation) {
                    Bukkit.getPluginManager().callEvent(new EntityRemoveEvent(entity.getBukkitEntity(), cause));
                }
            }
        }
    }

    public static void callPlayerUseUnknownEntityEvent(Player player, ServerboundInteractPacket packet, InteractionHand hand, @Nullable Vec3 vector) {
        new PlayerUseUnknownEntityEvent(
                (org.bukkit.entity.Player)player.getBukkitEntity(),
                packet.getEntityId(),
                packet.isAttack(),
                CraftEquipmentSlot.getHand(hand),
                vector != null ? CraftVector.toBukkit(vector) : null
            )
            .callEvent();
    }

    public static ItemStack handleWitchReadyPotionEvent(Witch witch, @Nullable ItemStack potion) {
        WitchReadyPotionEvent event = new WitchReadyPotionEvent((org.bukkit.entity.Witch)witch.getBukkitEntity(), CraftItemStack.asCraftMirror(potion));
        return event.callEvent() && event.getPotion() != null ? CraftItemStack.asNMSCopy(event.getPotion()) : ItemStack.EMPTY;
    }

    public static boolean handleBlockFailedDispenseEvent(ServerLevel serverLevel, BlockPos pos) {
        Block block = CraftBlock.at(serverLevel, pos);
        BlockFailedDispenseEvent event = new BlockFailedDispenseEvent(block);
        return event.callEvent();
    }

    public static boolean handleBlockPreDispenseEvent(ServerLevel serverLevel, BlockPos pos, ItemStack itemStack, int slot) {
        Block block = CraftBlock.at(serverLevel, pos);
        BlockPreDispenseEvent event = new BlockPreDispenseEvent(block, CraftItemStack.asCraftMirror(itemStack), slot);
        return event.callEvent();
    }

    @Nullable
    public static ItemStack handleBlockDispenseEvent(BlockSource pointer, BlockPos to, ItemStack itemStack, DispenseItemBehavior instance) {
        Block bukkitBlock = CraftBlock.at(pointer.level(), pointer.pos());
        CraftItemStack craftItem = CraftItemStack.asCraftMirror(itemStack.isDamageableItem() ? itemStack : itemStack.copyWithCount(1));
        BlockDispenseEvent event = new BlockDispenseEvent(bukkitBlock, craftItem.clone(), CraftVector.toBukkit(to));
        if (!event.callEvent()) {
            return itemStack;
        } else {
            if (!event.getItem().equals(craftItem)) {
                ItemStack eventStack = CraftItemStack.asNMSCopy(event.getItem());
                DispenseItemBehavior itemBehavior = DispenserBlock.getDispenseBehavior(pointer, eventStack);
                if (itemBehavior != DispenseItemBehavior.NOOP && itemBehavior != instance) {
                    itemBehavior.dispense(pointer, eventStack);
                    return itemStack;
                }
            }

            return null;
        }
    }

    public static EntityFertilizeEggEvent callEntityFertilizeEggEvent(Animal breeding, Animal partner) {
        ServerPlayer serverPlayer = breeding.getLoveCause();
        if (serverPlayer == null) {
            serverPlayer = partner.getLoveCause();
        }

        int experience = breeding.getRandom().nextInt(7) + 1;
        EntityFertilizeEggEvent event = new EntityFertilizeEggEvent(
            (LivingEntity)breeding.getBukkitEntity(),
            (LivingEntity)partner.getBukkitEntity(),
            serverPlayer == null ? null : serverPlayer.getBukkitEntity(),
            breeding.breedItem == null ? null : CraftItemStack.asCraftMirror(breeding.breedItem).clone(),
            experience
        );
        if (!event.callEvent()) {
            breeding.resetLove();
            partner.resetLove();
        }

        return event;
    }

    public static Component handleLoginResult(
        PlayerList.LoginResult result, PlayerConnection paperConnection, Connection connection, GameProfile profile, MinecraftServer server, boolean loginPhase
    ) {
        PlayerConnectionValidateLoginEvent event = new PlayerConnectionValidateLoginEvent(
            paperConnection, result.isAllowed() ? null : PaperAdventure.asAdventure(result.message())
        );
        event.callEvent();
        Component disconnectReason = PaperAdventure.asVanilla(event.getKickMessage());
        if (loginPhase) {
            disconnectReason = HorriblePlayerLoginEventHack.execute(
                connection,
                server,
                profile,
                disconnectReason == null
                    ? PlayerList.LoginResult.ALLOW
                    : new PlayerList.LoginResult(
                        disconnectReason, disconnectReason == null ? org.bukkit.event.player.PlayerLoginEvent.Result.KICK_OTHER : result.result()
                    )
            );
        } else if (connection.legacySavedLoginEventResultOverride != null) {
            disconnectReason = (Component)connection.legacySavedLoginEventResultOverride.orElse(null);
        }

        return disconnectReason;
    }

    public static boolean callTransporterValidateTarget(PathfinderMob mob, Level level, BlockPos transportItemTarget) {
        if (ItemTransportingEntityValidateTargetEvent.getHandlerList().getRegisteredListeners().length == 0) {
            return true;
        } else {
            ItemTransportingEntityValidateTargetEvent event = new ItemTransportingEntityValidateTargetEvent(
                mob.getBukkitEntity(), CraftBlock.at(level, transportItemTarget)
            );
            event.callEvent();
            return event.isAllowed();
        }
    }

    public static <T> CraftEventFactory.GameRuleSetResult<T> handleGameRuleSet(
        GameRule<@NotNull T> rule, T value, ServerLevel level, @Nullable CommandSender sender
    ) {
        String valueStr = rule.serialize(value);
        PaperWorldGameRuleChangeEvent event = new PaperWorldGameRuleChangeEvent(level.getWorld(), sender, CraftGameRule.minecraftToBukkit(rule), valueStr);
        if (event.callEvent()) {
            if (!event.getValue().equals(valueStr)) {
                value = (T)rule.deserialize(event.getValue()).getOrThrow();
            }

            level.getGameRules().set(rule, value, level);
            return new CraftEventFactory.GameRuleSetResult<>(value, false);
        } else {
            return new CraftEventFactory.GameRuleSetResult<>((T)level.getGameRules().get(rule), true);
        }
    }

    public static boolean callBlockLockCheckEvent(BlockEntity blockEntity, LockCode code, Component displayName, Player p) {
        if (p instanceof ServerPlayer player
            && blockEntity != null
            && blockEntity.getLevel() != null
            && blockEntity.getLevel().getBlockEntity(blockEntity.getBlockPos()) == blockEntity) {
            Block block = CraftBlock.at(blockEntity.getLevel(), blockEntity.getBlockPos());
            net.kyori.adventure.text.Component lockedMessage = net.kyori.adventure.text.Component.translatable(
                "container.isLocked", new ComponentLike[]{PaperAdventure.asAdventure(displayName)}
            );
            Sound lockedSound = Sound.sound(org.bukkit.Sound.BLOCK_CHEST_LOCKED, Source.BLOCK, 1.0F, 1.0F);
            BlockLockCheckEvent event = new BlockLockCheckEvent(block, player.getBukkitEntity(), lockedMessage, lockedSound);
            event.callEvent();
            if (event.getResult() == Result.ALLOW) {
                return true;
            }

            if (event.getResult() == Result.DENY
                || !code.canUnlock(player, event.isUsingCustomKeyItemStack() ? CraftItemStack.asNMSCopy(event.getKeyItem()) : player.getMainHandItem())) {
                LAST_BLOCK_LOCK_CHECK_EVENT = event;
                return false;
            }
        }

        return true;
    }

    public static boolean sendChestLockedNotifications(Vec3 pos) {
        if (LAST_BLOCK_LOCK_CHECK_EVENT != null) {
            BlockLockCheckEvent event = LAST_BLOCK_LOCK_CHECK_EVENT;
            LAST_BLOCK_LOCK_CHECK_EVENT = null;
            if (event.getLockedMessage() != null) {
                event.getPlayer().sendActionBar(event.getLockedMessage());
            }

            if (event.getLockedSound() != null) {
                event.getPlayer().getWorld().playSound(event.getLockedSound(), pos.x(), pos.y(), pos.z());
            }

            return true;
        } else {
            return false;
        }
    }

    public record GameRuleSetResult<T>(T value, boolean cancelled) {
    }
}
