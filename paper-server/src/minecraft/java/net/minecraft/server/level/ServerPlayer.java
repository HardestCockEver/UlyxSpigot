package net.minecraft.server.level;

import ca.spottedleaf.moonrise.patches.chunk_system.player.ChunkSystemServerPlayer;
import ca.spottedleaf.moonrise.patches.chunk_system.player.RegionizedPlayerChunkLoader;
import com.destroystokyo.paper.ClientOption;
import com.destroystokyo.paper.PaperSkinParts;
import com.destroystokyo.paper.ClientOption.ChatVisibility;
import com.destroystokyo.paper.ClientOption.ParticleVisibility;
import com.destroystokyo.paper.event.entity.PlayerNaturallySpawnCreaturesEvent;
import com.destroystokyo.paper.event.player.PlayerClientOptionsChangeEvent;
import com.destroystokyo.paper.event.player.PlayerSetSpawnEvent;
import com.destroystokyo.paper.event.player.PlayerStartSpectatingEntityEvent;
import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;
import com.destroystokyo.paper.event.player.PlayerTeleportEndGatewayEvent;
import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import com.google.common.hash.HashCode;
import com.google.common.net.InetAddresses;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.papermc.paper.adventure.PaperAdventure;
import io.papermc.paper.configuration.GlobalConfiguration;
import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.translation.Translator;
import net.minecraft.ChatFormatting;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Position;
import net.minecraft.core.SectionPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.OutgoingChatMessage;
import net.minecraft.network.chat.RemoteChatSession;
import net.minecraft.network.chat.ChatType.Bound;
import net.minecraft.network.chat.HoverEvent.ShowText;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundShowDialogPacket;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundChangeDifficultyPacket;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetDataPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundMerchantOffersPacket;
import net.minecraft.network.protocol.game.ClientboundMountScreenOpenPacket;
import net.minecraft.network.protocol.game.ClientboundOpenBookPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ClientboundOpenSignEditorPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatEndPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatEnterPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerLookAtPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerRotationPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundServerDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.network.protocol.game.ClientboundSetCursorItemPacket;
import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.network.protocol.game.CommonPlayerSpawnInfo;
import net.minecraft.network.protocol.status.ServerStatus;
import net.minecraft.network.protocol.status.ServerStatus.Favicon;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.network.TextFilter;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.players.PlayerList;
import net.minecraft.server.waypoints.ServerWaypointManager;
import net.minecraft.stats.ServerRecipeBook;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.stats.ServerRecipeBook.Packed;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.HashOps;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.util.Util;
import net.minecraft.util.ProblemReporter.ScopedCollector;
import net.minecraft.util.debug.DebugSubscription;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.monster.warden.WardenSpawnTracker;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.inventory.HorseInventoryMenu;
import net.minecraft.world.inventory.NautilusInventoryMenu;
import net.minecraft.world.inventory.RemoteSlot;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.RemoteSlot.Synchronized;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.ServerItemCooldowns;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndGatewayBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.ChestBlock.DoubleInventory;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.portal.TeleportTransition.PostTeleportTransition;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.LevelData.RespawnData;
import net.minecraft.world.level.storage.ValueOutput.ValueOutputList;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ScoreAccess;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Team;
import net.minecraft.world.scores.Team.Visibility;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.WeatherType;
import org.bukkit.command.CommandSender;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.CraftWorldBorder;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.block.CraftEndGateway;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.util.CraftDimensionUtil;
import org.bukkit.craftbukkit.util.CraftLocation;
import org.bukkit.entity.Item;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityExhaustionEvent.ExhaustionReason;
import org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason;
import org.bukkit.event.inventory.InventoryCloseEvent.Reason;
import org.bukkit.event.player.PlayerBedLeaveEvent;
import org.bukkit.event.player.PlayerChangedMainHandEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerLocaleChangeEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSpawnChangeEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent.Cause;
import org.bukkit.event.player.PlayerQuitEvent.QuitReason;
import org.bukkit.event.player.PlayerRespawnEvent.RespawnReason;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MainHand;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class ServerPlayer extends Player implements ChunkSystemServerPlayer {
    private static final Logger LOGGER = LogUtils.getLogger();
    public long lastSave = MinecraftServer.currentTick;
    private static final int NEUTRAL_MOB_DEATH_NOTIFICATION_RADII_XZ = 32;
    private static final int NEUTRAL_MOB_DEATH_NOTIFICATION_RADII_Y = 10;
    private static final int FLY_STAT_RECORDING_SPEED = 25;
    public static final double BLOCK_INTERACTION_DISTANCE_VERIFICATION_BUFFER = 1.0;
    public static final double ENTITY_INTERACTION_DISTANCE_VERIFICATION_BUFFER = 3.0;
    public static final int ENDER_PEARL_TICKET_RADIUS = 2;
    public static final String ENDER_PEARLS_TAG = "ender_pearls";
    public static final String ENDER_PEARL_DIMENSION_TAG = "ender_pearl_dimension";
    public static final String TAG_DIMENSION = "Dimension";
    private static final AttributeModifier CREATIVE_BLOCK_INTERACTION_RANGE_MODIFIER = new AttributeModifier(
        Identifier.withDefaultNamespace("creative_mode_block_range"), 0.5, Operation.ADD_VALUE
    );
    private static final AttributeModifier CREATIVE_ENTITY_INTERACTION_RANGE_MODIFIER = new AttributeModifier(
        Identifier.withDefaultNamespace("creative_mode_entity_range"), 2.0, Operation.ADD_VALUE
    );
    private static final net.minecraft.network.chat.Component SPAWN_SET_MESSAGE = net.minecraft.network.chat.Component.translatable("block.minecraft.set_spawn");
    private static final AttributeModifier WAYPOINT_TRANSMIT_RANGE_CROUCH_MODIFIER = new AttributeModifier(
        Identifier.withDefaultNamespace("waypoint_transmit_range_crouch"), -1.0, Operation.ADD_MULTIPLIED_TOTAL
    );
    private static final boolean DEFAULT_SEEN_CREDITS = false;
    private static final boolean DEFAULT_SPAWN_EXTRA_PARTICLES_ON_FALL = false;
    public ServerGamePacketListenerImpl connection;
    private final MinecraftServer server;
    public final ServerPlayerGameMode gameMode;
    private final PlayerAdvancements advancements;
    private final ServerStatsCounter stats;
    private float lastRecordedHealthAndAbsorption = Float.MIN_VALUE;
    private int lastRecordedFoodLevel = Integer.MIN_VALUE;
    private int lastRecordedAirLevel = Integer.MIN_VALUE;
    private int lastRecordedArmor = Integer.MIN_VALUE;
    private int lastRecordedLevel = Integer.MIN_VALUE;
    private int lastRecordedExperience = Integer.MIN_VALUE;
    private float lastSentHealth = -1.0E8F;
    private int lastSentFood = -99999999;
    private boolean lastFoodSaturationZero = true;
    public int lastSentExp = -99999999;
    private ChatVisiblity chatVisibility = ChatVisiblity.FULL;
    public ParticleStatus particleStatus = ParticleStatus.ALL;
    private boolean canChatColor = true;
    private long lastActionTime = Util.getMillis();
    private @Nullable Entity camera;
    public boolean isChangingDimension;
    public boolean seenCredits = false;
    private final ServerRecipeBook recipeBook;
    private @Nullable Vec3 levitationStartPos;
    private int levitationStartTime;
    private boolean disconnected;
    private int requestedViewDistance = 2;
    public String language = null;
    public Locale adventure$locale = Locale.US;
    private @Nullable Vec3 startingToFallPosition;
    private @Nullable Vec3 enteredNetherPosition;
    private @Nullable Vec3 enteredLavaOnVehiclePosition;
    private SectionPos lastSectionPos = SectionPos.of(0, 0, 0);
    private ChunkTrackingView chunkTrackingView = ChunkTrackingView.EMPTY;
    private ServerPlayer.@Nullable RespawnConfig respawnConfig;
    private final TextFilter textFilter;
    private boolean textFilteringEnabled;
    private boolean allowsListing;
    private boolean spawnExtraParticlesOnFall = false;
    public WardenSpawnTracker wardenSpawnTracker = new WardenSpawnTracker();
    private @Nullable BlockPos raidOmenPosition;
    private Vec3 lastKnownClientMovement = Vec3.ZERO;
    private Input lastClientInput = Input.EMPTY;
    private final Set<ThrownEnderpearl> enderPearls = new HashSet<>();
    private long timeEntitySatOnShoulder;
    private CompoundTag shoulderEntityLeft = new CompoundTag();
    private CompoundTag shoulderEntityRight = new CompoundTag();
    public final ContainerSynchronizer containerSynchronizer = new ContainerSynchronizer() {
        private final LoadingCache<TypedDataComponent<?>, Integer> cache = CacheBuilder.newBuilder()
            .maximumSize(256L)
            .build(
                new CacheLoader<TypedDataComponent<?>, Integer>() {
                    private final DynamicOps<HashCode> registryHashOps = ServerPlayer.this.registryAccess().createSerializationContext(HashOps.CRC32C_INSTANCE);

                    public Integer load(TypedDataComponent<?> component) {
                        return ((HashCode)component.encodeValue(this.registryHashOps)
                                .getOrThrow(string -> new IllegalArgumentException("Failed to hash " + component + ": " + string)))
                            .asInt();
                    }
                }
            );

        public void sendInitialData(
            AbstractContainerMenu container, List<net.minecraft.world.item.ItemStack> items, net.minecraft.world.item.ItemStack carried, int[] remoteDataSlots
        ) {
            ServerPlayer.this.connection.send(new ClientboundContainerSetContentPacket(container.containerId, container.incrementStateId(), items, carried));

            for (int i = 0; i < remoteDataSlots.length; i++) {
                this.broadcastDataValue(container, i, remoteDataSlots[i]);
            }
        }

        public void sendOffHandSlotChange() {
            this.sendSlotChange(ServerPlayer.super.inventoryMenu, 45, ServerPlayer.super.inventoryMenu.getSlot(45).getItem().copy());
        }

        public void sendSlotChange(AbstractContainerMenu container, int slot, net.minecraft.world.item.ItemStack stack) {
            ServerPlayer.this.connection.send(new ClientboundContainerSetSlotPacket(container.containerId, container.incrementStateId(), slot, stack));
        }

        public void sendCarriedChange(AbstractContainerMenu containerMenu, net.minecraft.world.item.ItemStack stack) {
            ServerPlayer.this.connection.send(new ClientboundSetCursorItemPacket(stack));
        }

        public void sendDataChange(AbstractContainerMenu container, int id, int value) {
            this.broadcastDataValue(container, id, value);
        }

        private void broadcastDataValue(AbstractContainerMenu container, int id, int value) {
            ServerPlayer.this.connection.send(new ClientboundContainerSetDataPacket(container.containerId, id, value));
        }

        public RemoteSlot createSlot() {
            return new Synchronized(this.cache::getUnchecked);
        }
    };
    private final ContainerListener containerListener = new ContainerListener() {
        public void slotChanged(AbstractContainerMenu containerToSend, int dataSlotIndex, net.minecraft.world.item.ItemStack stack) {
            Slot slot = containerToSend.getSlot(dataSlotIndex);
            if (!(slot instanceof ResultSlot) && slot.container == ServerPlayer.this.getInventory()) {
                CriteriaTriggers.INVENTORY_CHANGED.trigger(ServerPlayer.this, ServerPlayer.this.getInventory(), stack);
            }
        }

        public void slotChanged(
            AbstractContainerMenu containerToSend, int dataSlotIndex, net.minecraft.world.item.ItemStack oldStack, net.minecraft.world.item.ItemStack stack
        ) {
            Slot slot = containerToSend.getSlot(dataSlotIndex);
            if (!(slot instanceof ResultSlot) && slot.container == ServerPlayer.this.getInventory()) {
                if (PlayerInventorySlotChangeEvent.getHandlerList().getRegisteredListeners().length == 0) {
                    CriteriaTriggers.INVENTORY_CHANGED.trigger(ServerPlayer.this, ServerPlayer.this.getInventory(), stack);
                    return;
                }

                PlayerInventorySlotChangeEvent event = new PlayerInventorySlotChangeEvent(
                    ServerPlayer.this.getBukkitEntity(), dataSlotIndex, CraftItemStack.asBukkitCopy(oldStack), CraftItemStack.asBukkitCopy(stack)
                );
                event.callEvent();
                if (event.shouldTriggerAdvancements()) {
                    CriteriaTriggers.INVENTORY_CHANGED.trigger(ServerPlayer.this, ServerPlayer.this.getInventory(), stack);
                }
            }
        }

        public void dataChanged(AbstractContainerMenu containerMenu, int dataSlotIndex, int value) {
        }
    };
    private @Nullable RemoteChatSession chatSession;
    public final @Nullable Object object;
    private final CommandSource commandSource = new CommandSource() {
        public boolean acceptsSuccess() {
            return (Boolean)ServerPlayer.this.level().getGameRules().get(GameRules.SEND_COMMAND_FEEDBACK);
        }

        public boolean acceptsFailure() {
            return true;
        }

        public boolean shouldInformAdmins() {
            return true;
        }

        public void sendSystemMessage(net.minecraft.network.chat.Component message) {
            ServerPlayer.this.sendSystemMessage(message);
        }

        public CommandSender getBukkitSender(CommandSourceStack wrapper) {
            return ServerPlayer.this.getBukkitEntity();
        }
    };
    private Set<DebugSubscription<?>> requestedDebugSubscriptions = Set.of();
    private int containerCounter;
    public boolean wonGame;
    private int containerUpdateDelay;
    public long loginTime;
    public int patrolSpawnDelay;
    public boolean queueHealthUpdatePacket;
    public @Nullable ClientboundSetHealthPacket queuedHealthUpdatePacket;
    public static final int MOBCATEGORY_TOTAL_ENUMS = MobCategory.values().length;
    public final int[] mobCounts = new int[MOBCATEGORY_TOTAL_ENUMS];
    public final int[] mobBackoffCounts = new int[MOBCATEGORY_TOTAL_ENUMS];
    public @Nullable String lastKnownName;
    public String displayName;
    public Component adventure$displayName;
    public net.minecraft.network.chat.@Nullable Component listName;
    public int listOrder = 0;
    public Location compassTarget;
    public int newExp = 0;
    public int newLevel = 0;
    public int newTotalExp = 0;
    public boolean keepLevel = false;
    public double maxHealthCache;
    public boolean joining = true;
    public boolean sentListPacket = false;
    public boolean suppressTrackerForLogin = false;
    public boolean isRealPlayer;
    public @Nullable PlayerNaturallySpawnCreaturesEvent playerNaturallySpawnedEvent;
    public @Nullable QuitReason quitReason = null;
    private RegionizedPlayerChunkLoader.PlayerChunkLoaderData chunkLoader;
    private final RegionizedPlayerChunkLoader.ViewDistanceHolder viewDistanceHolder = new RegionizedPlayerChunkLoader.ViewDistanceHolder();
    public long timeOffset = 0L;
    public boolean relativeTime = true;
    public @Nullable WeatherType weatherType = null;
    private float pluginRainPosition;
    private float pluginRainPositionPrevious;

    public final boolean moonrise$isRealPlayer() {
        return this.isRealPlayer;
    }

    public final void moonrise$setRealPlayer(boolean real) {
        this.isRealPlayer = real;
    }

    public final RegionizedPlayerChunkLoader.PlayerChunkLoaderData moonrise$getChunkLoader() {
        return this.chunkLoader;
    }

    public final void moonrise$setChunkLoader(RegionizedPlayerChunkLoader.PlayerChunkLoaderData loader) {
        this.chunkLoader = loader;
    }

    public final RegionizedPlayerChunkLoader.ViewDistanceHolder moonrise$getViewDistanceHolder() {
        return this.viewDistanceHolder;
    }

    public ServerPlayer(MinecraftServer server, ServerLevel level, GameProfile gameProfile, ClientInformation clientInformation) {
        super(level, gameProfile);
        this.server = server;
        this.textFilter = server.createTextFilterForPlayer(this);
        this.gameMode = server.createGameModeForPlayer(this);
        this.gameMode.setGameModeForPlayer(this.calculateGameModeForNewPlayer(null), null);
        this.recipeBook = new ServerRecipeBook((recipe, output) -> server.getRecipeManager().listDisplaysForRecipe(recipe, output));
        this.stats = server.getPlayerList().getPlayerStats(this);
        this.advancements = server.getPlayerList().getPlayerAdvancements(this);
        this.updateOptionsNoEvents(clientInformation);
        this.object = null;
        this.displayName = this.getScoreboardName();
        this.adventure$displayName = Component.text(this.getScoreboardName());
        super.bukkitPickUpLoot = true;
        this.maxHealthCache = this.getMaxHealth();
    }

    public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) {
        CompletableFuture<Vec3> completableFuture = PlayerSpawnFinder.findSpawn(level, pos);
        level.chunkSource.mainThreadProcessor.managedBlock(completableFuture::isDone);
        return BlockPos.containing((Position)completableFuture.join());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.wardenSpawnTracker = (WardenSpawnTracker)input.read("warden_spawn_tracker", WardenSpawnTracker.CODEC).orElseGet(WardenSpawnTracker::new);
        this.enteredNetherPosition = (Vec3)input.read("entered_nether_pos", Vec3.CODEC).orElse(null);
        this.seenCredits = input.getBooleanOr("seenCredits", false);
        input.read("recipeBook", Packed.CODEC)
            .ifPresent(packed -> this.recipeBook.loadUntrusted(packed, key -> this.server.getRecipeManager().byKey(key).isPresent()));
        this.getBukkitEntity().readExtraData(input);
        if (this.isSleeping()) {
            this.stopSleeping();
        }

        this.respawnConfig = (ServerPlayer.RespawnConfig)input.read("respawn", ServerPlayer.RespawnConfig.CODEC).orElse(null);
        this.spawnExtraParticlesOnFall = input.getBooleanOr("spawn_extra_particles_on_fall", false);
        this.raidOmenPosition = (BlockPos)input.read("raid_omen_position", BlockPos.CODEC).orElse(null);
        this.loadGameTypes(input);
    }

    private void loadGameTypes(ValueInput input) {
        if (this.server.getForcedGameType() != null && this.server.getForcedGameType() != readPlayerMode(input, "playerGameType")) {
            if (new PlayerGameModeChangeEvent(
                    this.getBukkitEntity(), GameMode.getByValue(this.server.getDefaultGameType().getId()), Cause.DEFAULT_GAMEMODE, null
                )
                .callEvent()) {
                this.gameMode.setGameModeForPlayer(this.server.getForcedGameType(), GameType.DEFAULT_MODE);
            } else {
                this.gameMode.setGameModeForPlayer(readPlayerMode(input, "playerGameType"), readPlayerMode(input, "previousPlayerGameType"));
            }
        } else {
            this.gameMode
                .setGameModeForPlayer(
                    this.calculateGameModeForNewPlayer(readPlayerMode(input, "playerGameType")), readPlayerMode(input, "previousPlayerGameType")
                );
            this.setShoulderEntityLeft((CompoundTag)input.read("ShoulderEntityLeft", CompoundTag.CODEC).orElseGet(CompoundTag::new));
            this.setShoulderEntityRight((CompoundTag)input.read("ShoulderEntityRight", CompoundTag.CODEC).orElseGet(CompoundTag::new));
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.store("warden_spawn_tracker", WardenSpawnTracker.CODEC, this.wardenSpawnTracker);
        this.storeGameTypes(output);
        output.putBoolean("seenCredits", this.seenCredits);
        output.storeNullable("entered_nether_pos", Vec3.CODEC, this.enteredNetherPosition);
        this.saveParentVehicle(output);
        output.store("recipeBook", Packed.CODEC, this.recipeBook.pack());
        output.putString("Dimension", this.level().dimension().identifier().toString());
        output.storeNullable("respawn", ServerPlayer.RespawnConfig.CODEC, this.respawnConfig);
        output.putBoolean("spawn_extra_particles_on_fall", this.spawnExtraParticlesOnFall);
        output.storeNullable("raid_omen_position", BlockPos.CODEC, this.raidOmenPosition);
        this.saveEnderPearls(output);
        if (!this.getShoulderEntityLeft().isEmpty()) {
            output.store("ShoulderEntityLeft", CompoundTag.CODEC, this.getShoulderEntityLeft());
        }

        if (!this.getShoulderEntityRight().isEmpty()) {
            output.store("ShoulderEntityRight", CompoundTag.CODEC, this.getShoulderEntityRight());
        }

        this.getBukkitEntity().setExtraData(output);
    }

    private void saveParentVehicle(ValueOutput output) {
        Entity rootVehicle = this.getRootVehicle();
        Entity vehicle = this.getVehicle();
        boolean persistVehicle = true;
        if (vehicle != null) {
            for (Entity topVehicle = vehicle; topVehicle != null; topVehicle = topVehicle.getVehicle()) {
                if (!topVehicle.persist) {
                    persistVehicle = false;
                    break;
                }
            }
        }

        if (persistVehicle && vehicle != null && rootVehicle != this && rootVehicle.hasExactlyOnePlayerPassenger() && !rootVehicle.isRemoved()) {
            ValueOutput valueOutput = output.child("RootVehicle");
            valueOutput.store("Attach", UUIDUtil.CODEC, vehicle.getUUID());
            rootVehicle.save(valueOutput.child("Entity"));
        }
    }

    public void loadAndSpawnParentVehicle(ValueInput input) {
        Optional<ValueInput> optional = input.child("RootVehicle");
        if (!optional.isEmpty()) {
            ServerLevel serverLevel = this.level();
            Entity entity = EntityType.loadEntityRecursive(
                optional.get().childOrEmpty("Entity"),
                serverLevel,
                EntitySpawnReason.LOAD,
                entity2 -> !serverLevel.addWithUUID(entity2, SpawnReason.MOUNT) ? null : entity2
            );
            if (entity != null) {
                UUID uuid = (UUID)optional.get().read("Attach", UUIDUtil.CODEC).orElse(null);
                if (entity.getUUID().equals(uuid)) {
                    this.startRiding(entity, true, false);
                } else {
                    for (Entity entity1 : entity.getIndirectPassengers()) {
                        if (entity1.getUUID().equals(uuid)) {
                            this.startRiding(entity1, true, false);
                            break;
                        }
                    }
                }

                if (!this.isPassenger()) {
                    LOGGER.warn("Couldn't reattach entity to player");
                    entity.discard(null);

                    for (Entity entity1x : entity.getIndirectPassengers()) {
                        entity1x.discard(null);
                    }
                }
            }
        }
    }

    private void saveEnderPearls(ValueOutput output) {
        if (!this.enderPearls.isEmpty()) {
            ValueOutputList valueOutputList = output.childrenList("ender_pearls");

            for (ThrownEnderpearl thrownEnderpearl : this.enderPearls) {
                if (!thrownEnderpearl.level().paperConfig().misc.legacyEnderPearlBehavior) {
                    if (thrownEnderpearl.isRemoved()) {
                        LOGGER.warn("Trying to save removed ender pearl, skipping");
                    } else {
                        ValueOutput valueOutput = valueOutputList.addChild();
                        thrownEnderpearl.save(valueOutput);
                        valueOutput.store("ender_pearl_dimension", Level.RESOURCE_KEY_CODEC, thrownEnderpearl.level().dimension());
                    }
                }
            }
        }
    }

    public void loadAndSpawnEnderPearls(ValueInput input) {
        input.childrenListOrEmpty("ender_pearls").forEach(this::loadAndSpawnEnderPearl);
    }

    private void loadAndSpawnEnderPearl(ValueInput input) {
        Optional<ResourceKey<Level>> optional = input.read("ender_pearl_dimension", Level.RESOURCE_KEY_CODEC);
        if (!optional.isEmpty()) {
            ServerLevel level = this.level().getServer().getLevel(optional.get());
            if (level != null) {
                Entity entity = EntityType.loadEntityRecursive(input, level, EntitySpawnReason.LOAD, entity1 -> !level.addWithUUID(entity1) ? null : entity1);
                if (entity != null) {
                    placeEnderPearlTicket(level, entity.chunkPosition());
                } else {
                    LOGGER.warn("Failed to spawn player ender pearl in level ({}), skipping", optional.get());
                }
            } else {
                LOGGER.warn("Trying to load ender pearl without level ({}) being loaded, skipping", optional.get());
            }
        }
    }

    public void spawnIn(ServerLevel level) {
        if (level == null) {
            throw new IllegalArgumentException("level can't be null");
        } else {
            this.setLevel(level);
            this.gameMode.setLevel(level);
        }
    }

    public void setExperiencePoints(int experiencePoints) {
        float f = this.getXpNeededForNextLevel();
        float f1 = (f - 1.0F) / f;
        float f2 = Mth.clamp(experiencePoints / f, 0.0F, f1);
        if (f2 != super.experienceProgress) {
            super.experienceProgress = f2;
            this.lastSentExp = -1;
        }
    }

    public void setExperienceLevels(int level) {
        if (level != super.experienceLevel) {
            super.experienceLevel = level;
            this.lastSentExp = -1;
        }
    }

    @Override
    public void giveExperienceLevels(int levels) {
        if (levels != 0) {
            super.giveExperienceLevels(levels);
            this.lastSentExp = -1;
        }
    }

    @Override
    public void onEnchantmentPerformed(net.minecraft.world.item.ItemStack enchantedItem, int cost) {
        super.onEnchantmentPerformed(enchantedItem, cost);
        this.lastSentExp = -1;
    }

    public void initMenu(AbstractContainerMenu menu) {
        menu.addSlotListener(this.containerListener);
        menu.setSynchronizer(this.containerSynchronizer);
    }

    public void initInventoryMenu() {
        this.initMenu(super.inventoryMenu);
    }

    public void onEnterCombat() {
        super.onEnterCombat();
        this.connection.send(ClientboundPlayerCombatEnterPacket.INSTANCE);
    }

    public void onLeaveCombat() {
        super.onLeaveCombat();
        this.connection.send(new ClientboundPlayerCombatEndPacket(this.getCombatTracker()));
    }

    public void onInsideBlock(BlockState state) {
        CriteriaTriggers.ENTER_BLOCK.trigger(this, state);
    }

    @Override
    protected ItemCooldowns createItemCooldowns() {
        return new ServerItemCooldowns(this);
    }

    @Override
    public void tick() {
        if (this.joining) {
            this.joining = false;
        }

        this.connection.tickClientLoadTimeout();
        this.gameMode.tick();
        this.wardenSpawnTracker.tick();
        if (super.invulnerableTime > 0) {
            super.invulnerableTime--;
        }

        if (--this.containerUpdateDelay <= 0) {
            super.containerMenu.broadcastChanges();
            if (super.containerMenu != super.inventoryMenu) {
                super.inventoryMenu.broadcastNonContainerSlotChanges();
            }

            this.containerUpdateDelay = this.level().paperConfig().tickRates.containerUpdate;
        }

        if (super.containerMenu != super.inventoryMenu && (this.isImmobile() || !super.containerMenu.stillValid(this))) {
            this.closeContainer(Reason.CANT_USE);
            super.containerMenu = super.inventoryMenu;
        }

        Entity camera = this.getCamera();
        if (camera != this) {
            if (camera.isAlive()) {
                this.absSnapTo(camera.getX(), camera.getY(), camera.getZ(), camera.getYRot(), camera.getXRot());
                this.level().getChunkSource().move(this);
                if (this.wantsToStopRiding()) {
                    this.setCamera(this);
                }
            } else {
                this.setCamera(this);
            }
        }

        CriteriaTriggers.TICK.trigger(this);
        if (this.levitationStartPos != null) {
            CriteriaTriggers.LEVITATION.trigger(this, this.levitationStartPos, super.tickCount - this.levitationStartTime);
        }

        this.trackStartFallingPosition();
        this.trackEnteredOrExitedLavaOnVehicle();
        this.updatePlayerAttributes();
        this.advancements.flushDirty(this, true);
    }

    private void updatePlayerAttributes() {
        AttributeInstance attribute = this.getAttribute(Attributes.BLOCK_INTERACTION_RANGE);
        if (attribute != null) {
            if (this.isCreative()) {
                attribute.addOrUpdateTransientModifier(CREATIVE_BLOCK_INTERACTION_RANGE_MODIFIER);
            } else {
                attribute.removeModifier(CREATIVE_BLOCK_INTERACTION_RANGE_MODIFIER);
            }
        }

        AttributeInstance attribute1 = this.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        if (attribute1 != null) {
            if (this.isCreative()) {
                attribute1.addOrUpdateTransientModifier(CREATIVE_ENTITY_INTERACTION_RANGE_MODIFIER);
            } else {
                attribute1.removeModifier(CREATIVE_ENTITY_INTERACTION_RANGE_MODIFIER);
            }
        }

        AttributeInstance attribute2 = this.getAttribute(Attributes.WAYPOINT_TRANSMIT_RANGE);
        if (attribute2 != null) {
            if (this.isCrouching()) {
                attribute2.addOrUpdateTransientModifier(WAYPOINT_TRANSMIT_RANGE_CROUCH_MODIFIER);
            } else {
                attribute2.removeModifier(WAYPOINT_TRANSMIT_RANGE_CROUCH_MODIFIER);
            }
        }
    }

    public void doTick() {
        try {
            if (super.valid && !this.isSpectator() || !this.touchingUnloadedChunk()) {
                super.tick();
                if (!super.containerMenu.stillValid(this)) {
                    this.closeContainer(Reason.CANT_USE);
                    super.containerMenu = super.inventoryMenu;
                }

                super.foodData.tick(this);
                this.awardStat(Stats.PLAY_TIME);
                this.awardStat(Stats.TOTAL_WORLD_TIME);
                if (this.isAlive()) {
                    this.awardStat(Stats.TIME_SINCE_DEATH);
                }

                if (this.isDiscrete()) {
                    this.awardStat(Stats.CROUCH_TIME);
                }

                if (!this.isSleeping()) {
                    this.awardStat(Stats.TIME_SINCE_REST);
                }
            }

            for (int i = 0; i < this.getInventory().getContainerSize(); i++) {
                net.minecraft.world.item.ItemStack item = this.getInventory().getItem(i);
                if (!item.isEmpty()) {
                    this.synchronizeSpecialItemUpdates(item);
                }
            }

            if (this.getHealth() != this.lastSentHealth
                || this.lastSentFood != super.foodData.getFoodLevel()
                || super.foodData.getSaturationLevel() == 0.0F != this.lastFoodSaturationZero) {
                this.connection
                    .send(
                        new ClientboundSetHealthPacket(
                            this.getBukkitEntity().getScaledHealth(), super.foodData.getFoodLevel(), super.foodData.getSaturationLevel()
                        )
                    );
                this.lastSentHealth = this.getHealth();
                this.lastSentFood = super.foodData.getFoodLevel();
                this.lastFoodSaturationZero = super.foodData.getSaturationLevel() == 0.0F;
            }

            if (this.getHealth() + this.getAbsorptionAmount() != this.lastRecordedHealthAndAbsorption) {
                this.lastRecordedHealthAndAbsorption = this.getHealth() + this.getAbsorptionAmount();
                this.updateScoreForCriteria(ObjectiveCriteria.HEALTH, Mth.ceil(this.lastRecordedHealthAndAbsorption));
            }

            if (super.foodData.getFoodLevel() != this.lastRecordedFoodLevel) {
                this.lastRecordedFoodLevel = super.foodData.getFoodLevel();
                this.updateScoreForCriteria(ObjectiveCriteria.FOOD, Mth.ceil(this.lastRecordedFoodLevel));
            }

            if (this.getAirSupply() != this.lastRecordedAirLevel) {
                this.lastRecordedAirLevel = this.getAirSupply();
                this.updateScoreForCriteria(ObjectiveCriteria.AIR, Mth.ceil(this.lastRecordedAirLevel));
            }

            if (this.getArmorValue() != this.lastRecordedArmor) {
                this.lastRecordedArmor = this.getArmorValue();
                this.updateScoreForCriteria(ObjectiveCriteria.ARMOR, Mth.ceil(this.lastRecordedArmor));
            }

            if (super.totalExperience != this.lastRecordedExperience) {
                this.lastRecordedExperience = super.totalExperience;
                this.updateScoreForCriteria(ObjectiveCriteria.EXPERIENCE, Mth.ceil(this.lastRecordedExperience));
            }

            if (this.maxHealthCache != this.getMaxHealth()) {
                this.getBukkitEntity().updateScaledHealth();
            }

            if (super.experienceLevel != this.lastRecordedLevel) {
                this.lastRecordedLevel = super.experienceLevel;
                this.updateScoreForCriteria(ObjectiveCriteria.LEVEL, Mth.ceil(this.lastRecordedLevel));
            }

            if (super.totalExperience != this.lastSentExp) {
                this.lastSentExp = super.totalExperience;
                this.connection.send(new ClientboundSetExperiencePacket(super.experienceProgress, super.totalExperience, super.experienceLevel));
            }

            if (super.tickCount % 20 == 0) {
                CriteriaTriggers.LOCATION.trigger(this);
            }

            if (super.oldLevel == -1) {
                super.oldLevel = super.experienceLevel;
            }

            if (super.oldLevel != super.experienceLevel) {
                CraftEventFactory.callPlayerLevelChangeEvent(this.getBukkitEntity(), super.oldLevel, super.experienceLevel);
                super.oldLevel = super.experienceLevel;
            }

            if (this.getBukkitEntity().hasClientWorldBorder()) {
                ((CraftWorldBorder)this.getBukkitEntity().getWorldBorder()).getHandle().tick();
            }
        } catch (Throwable var41) {
            CrashReport crashReport = CrashReport.forThrowable(var41, "Ticking player");
            CrashReportCategory crashReportCategory = crashReport.addCategory("Player being ticked");
            this.fillCrashReportCategory(crashReportCategory);
            throw new ReportedException(crashReport);
        }
    }

    private void synchronizeSpecialItemUpdates(net.minecraft.world.item.ItemStack stack) {
        MapId mapId = (MapId)stack.get(DataComponents.MAP_ID);
        MapItemSavedData savedData = MapItem.getSavedData(mapId, this.level());
        if (savedData != null) {
            Packet<?> updatePacket = savedData.getUpdatePacket(mapId, this);
            if (updatePacket != null) {
                this.connection.send(updatePacket);
            }
        }
    }

    @Override
    protected void tickRegeneration() {
        if (this.level().getDifficulty() == Difficulty.PEACEFUL && (Boolean)this.level().getGameRules().get(GameRules.NATURAL_HEALTH_REGENERATION)) {
            if (super.tickCount % 20 == 0) {
                if (this.getHealth() < this.getMaxHealth()) {
                    this.heal(1.0F, RegainReason.REGEN);
                }

                float saturationLevel = super.foodData.getSaturationLevel();
                if (saturationLevel < 20.0F) {
                    super.foodData.setSaturation(saturationLevel + 1.0F);
                }
            }

            if (super.tickCount % 10 == 0 && super.foodData.needsFood()) {
                super.foodData.setFoodLevel(super.foodData.getFoodLevel() + 1);
            }
        }
    }

    @Override
    public void handleShoulderEntities() {
        if (!UlyxConfig.isSoundsDisableShoulderEntityAmbientSound()) {
            this.playShoulderEntityAmbientSound(this.getShoulderEntityLeft());
        }

        if (!UlyxConfig.isSoundsDisableShoulderEntityAmbientSound()) {
            this.playShoulderEntityAmbientSound(this.getShoulderEntityRight());
        }

        if ((super.fallDistance > 0.5 || this.isInWater() || this.getAbilities().flying || this.isSleeping() || super.isInPowderSnow)
            && !this.level().paperConfig().entities.behavior.parrotsAreUnaffectedByPlayerMovement) {
            this.removeEntitiesOnShoulder();
        }
    }

    private void playShoulderEntityAmbientSound(CompoundTag tag) {
        if (!tag.isEmpty() && !tag.getBooleanOr("Silent", false) && super.random.nextInt(200) == 0) {
            EntityType<?> entityType = (EntityType<?>)tag.read("id", EntityType.CODEC).orElse(null);
            if (entityType == EntityType.PARROT && !Parrot.imitateNearbyMobs(this.level(), this)) {
                this.level()
                    .playSound(
                        null,
                        this.getX(),
                        this.getY(),
                        this.getZ(),
                        Parrot.getAmbient(this.level(), super.random),
                        this.getSoundSource(),
                        1.0F,
                        Parrot.getPitch(super.random)
                    );
            }
        }
    }

    public boolean setEntityOnShoulder(CompoundTag tag) {
        if (this.isPassenger() || !this.onGround() || this.isInWater() || super.isInPowderSnow) {
            return false;
        } else if (this.getShoulderEntityLeft().isEmpty()) {
            this.setShoulderEntityLeft(tag);
            this.timeEntitySatOnShoulder = this.level().getGameTime();
            return true;
        } else if (this.getShoulderEntityRight().isEmpty()) {
            this.setShoulderEntityRight(tag);
            this.timeEntitySatOnShoulder = this.level().getGameTime();
            return true;
        } else {
            return false;
        }
    }

    @Override
    public void removeEntitiesOnShoulder() {
        if (this.timeEntitySatOnShoulder + 20L < this.level().getGameTime()) {
            if (this.respawnEntityOnShoulder(this.getShoulderEntityLeft())) {
                this.setShoulderEntityLeft(new CompoundTag());
            }

            if (this.respawnEntityOnShoulder(this.getShoulderEntityRight())) {
                this.setShoulderEntityRight(new CompoundTag());
            }
        }
    }

    public Entity releaseLeftShoulderEntity() {
        Entity entity = this.respawnEntityOnShoulder0(this.getShoulderEntityLeft());
        if (entity != null) {
            this.setShoulderEntityLeft(new CompoundTag());
        }

        return entity;
    }

    public Entity releaseRightShoulderEntity() {
        Entity entity = this.respawnEntityOnShoulder0(this.getShoulderEntityRight());
        if (entity != null) {
            this.setShoulderEntityRight(new CompoundTag());
        }

        return entity;
    }

    private boolean respawnEntityOnShoulder(CompoundTag tag) {
        return this.respawnEntityOnShoulder0(tag) != null;
    }

    private @Nullable Entity respawnEntityOnShoulder0(CompoundTag tag) {
        ServerLevel scopedCollector = this.level();
        if (scopedCollector instanceof ServerLevel) {
            ServerLevel serverLevel = scopedCollector;
            if (!tag.isEmpty()) {
                ScopedCollector scopedCollectorx = new ScopedCollector(this.problemPath(), LOGGER);

                Entity var5;
                try {
                    var5 = EntityType.create(
                            TagValueInput.create(scopedCollectorx.forChild(() -> ".shoulder"), serverLevel.registryAccess(), tag),
                            serverLevel,
                            EntitySpawnReason.LOAD
                        )
                        .map(entity -> {
                            if (entity instanceof TamableAnimal tamableAnimal) {
                                tamableAnimal.setOwner(this);
                            }

                            entity.setPos(this.getX(), this.getY() + 0.7F, this.getZ());
                            return (Entity)(serverLevel.addWithUUID(entity, SpawnReason.SHOULDER_ENTITY) ? entity : null);
                        })
                        .orElse(null);
                } catch (Throwable var8) {
                    try {
                        scopedCollectorx.close();
                    } catch (Throwable var7) {
                        var8.addSuppressed(var7);
                    }

                    throw var8;
                }

                scopedCollectorx.close();
                return var5;
            }
        }

        return null;
    }

    public void resetFallDistance() {
        if (this.getHealth() > 0.0F && this.startingToFallPosition != null) {
            CriteriaTriggers.FALL_FROM_HEIGHT.trigger(this, this.startingToFallPosition);
        }

        this.startingToFallPosition = null;
        super.resetFallDistance();
    }

    public void trackStartFallingPosition() {
        if (super.fallDistance > 0.0 && this.startingToFallPosition == null) {
            this.startingToFallPosition = this.position();
            if (super.currentImpulseImpactPos != null && super.currentImpulseImpactPos.y <= this.startingToFallPosition.y) {
                CriteriaTriggers.FALL_AFTER_EXPLOSION.trigger(this, super.currentImpulseImpactPos, super.currentExplosionCause);
            }
        }
    }

    public void trackEnteredOrExitedLavaOnVehicle() {
        if (this.getVehicle() != null && this.getVehicle().isInLava()) {
            if (this.enteredLavaOnVehiclePosition == null) {
                this.enteredLavaOnVehiclePosition = this.position();
            } else {
                CriteriaTriggers.RIDE_ENTITY_IN_LAVA_TRIGGER.trigger(this, this.enteredLavaOnVehiclePosition);
            }
        }

        if (this.enteredLavaOnVehiclePosition != null && (this.getVehicle() == null || !this.getVehicle().isInLava())) {
            this.enteredLavaOnVehiclePosition = null;
        }
    }

    private void updateScoreForCriteria(ObjectiveCriteria criteria, int points) {
        this.level().getCraftServer().getScoreboardManager().forAllObjectives(criteria, this, scoreAccess -> scoreAccess.set(points));
    }

    private static boolean shouldKeepDeathEventItem(PlayerDeathEvent event, net.minecraft.world.item.ItemStack item) {
        List<ItemStack> itemsToKeep = event.getItemsToKeep();
        if (!EnchantmentHelper.has(item, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP) && !itemsToKeep.isEmpty() && !item.isEmpty()) {
            ItemStack bukkitStack = item.getBukkitStack();
            Iterator<ItemStack> iterator = itemsToKeep.iterator();

            while (iterator.hasNext()) {
                ItemStack itemStack = iterator.next();
                if (bukkitStack.equals(itemStack)) {
                    iterator.remove();
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    private void sendClientboundPlayerCombatKillPacket(boolean displayMessage, net.minecraft.network.chat.Component deathMessage) {
        if (displayMessage && deathMessage != CommonComponents.EMPTY) {
            this.connection
                .send(
                    new ClientboundPlayerCombatKillPacket(this.getId(), deathMessage),
                    PacketSendListener.exceptionallySend(
                        () -> {
                            int i = 256;
                            String string = deathMessage.getString(256);
                            net.minecraft.network.chat.Component component = net.minecraft.network.chat.Component.translatable(
                                "death.attack.message_too_long",
                                new Object[]{net.minecraft.network.chat.Component.literal(string).withStyle(ChatFormatting.YELLOW)}
                            );
                            net.minecraft.network.chat.Component component1 = net.minecraft.network.chat.Component.translatable(
                                    "death.attack.even_more_magic", new Object[]{this.getDisplayName()}
                                )
                                .withStyle(style -> style.withHoverEvent(new ShowText(component)));
                            return new ClientboundPlayerCombatKillPacket(this.getId(), component1);
                        }
                    )
                );
        } else {
            this.connection.send(new ClientboundPlayerCombatKillPacket(this.getId(), CommonComponents.EMPTY));
        }
    }

    @Override
    public void die(DamageSource damageSource) {
        boolean flag = (Boolean)this.level().getGameRules().get(GameRules.SHOW_DEATH_MESSAGES);
        if (!this.isRemoved()) {
            List<Entity.DefaultDrop> loot = new ArrayList<>(this.getInventory().getContainerSize());
            boolean keepInventory = (Boolean)this.level().getGameRules().get(GameRules.KEEP_INVENTORY) || this.isSpectator();
            if (!keepInventory) {
                for (net.minecraft.world.item.ItemStack item : this.getInventory().getContents()) {
                    if (!item.isEmpty() && !EnchantmentHelper.has(item, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                        loot.add(new Entity.DefaultDrop(item, stack -> this.drop(stack, !UlyxConfig.isBehaviorOldDeathItemDropBehavior(), false, false, null)));
                    }
                }
            }

            if (!this.isSpectator() && this.shouldDropLoot(this.level())) {
                this.dropFromLootTable(this.level(), damageSource, super.lastHurtByPlayerMemoryTime > 0);
                loot.addAll(super.drops);
                super.drops.clear();
            }

            net.minecraft.network.chat.Component defaultMessage = this.getCombatTracker().getDeathMessage();
            String deathmessage = defaultMessage.getString();
            this.keepLevel = keepInventory;
            PlayerDeathEvent event = CraftEventFactory.callPlayerDeathEvent(
                this, damageSource, loot, PaperAdventure.asAdventure(defaultMessage), flag, keepInventory
            );
            if (event.isCancelled()) {
                if (this.getHealth() <= 0.0F) {
                    this.setHealth((float)event.getReviveHealth());
                }
            } else {
                this.gameEvent(GameEvent.ENTITY_DIE);
                if (super.containerMenu != super.inventoryMenu) {
                    this.closeContainer(Reason.DEATH);
                }

                Component apiDeathMessage = (Component)(event.deathMessage() != null ? event.deathMessage() : Component.empty());
                net.minecraft.network.chat.Component deathScreenMessage = PaperAdventure.asVanilla(
                    event.deathScreenMessageOverride() != null ? event.deathScreenMessageOverride() : apiDeathMessage
                );
                if (apiDeathMessage != null && apiDeathMessage != Component.empty() && event.getShowDeathMessages()) {
                    net.minecraft.network.chat.Component deathMessage = PaperAdventure.asVanilla(apiDeathMessage);
                    this.sendClientboundPlayerCombatKillPacket(event.getShowDeathMessages(), deathScreenMessage);
                    Team team = this.getTeam();
                    if (team == null || team.getDeathMessageVisibility() == Visibility.ALWAYS) {
                        this.server.getPlayerList().broadcastSystemMessage(deathMessage, false);
                    } else if (team.getDeathMessageVisibility() == Visibility.HIDE_FOR_OTHER_TEAMS) {
                        this.server.getPlayerList().broadcastSystemToTeam(this, deathMessage);
                    } else if (team.getDeathMessageVisibility() == Visibility.HIDE_FOR_OWN_TEAM) {
                        this.server.getPlayerList().broadcastSystemToAllExceptTeam(this, deathMessage);
                    }
                } else {
                    this.sendClientboundPlayerCombatKillPacket(event.getShowDeathMessages(), deathScreenMessage);
                }

                this.removeEntitiesOnShoulder();
                if ((Boolean)this.level().getGameRules().get(GameRules.FORGIVE_DEAD_PLAYERS)) {
                    this.tellNeutralMobsThatIDied();
                }

                if (event.shouldDropExperience()) {
                    this.dropExperience(this.level(), damageSource.getEntity());
                }

                if (!event.getKeepInventory()) {
                    for (int i = 0; i < this.getInventory().getNonEquipmentItems().size(); i++) {
                        if (!shouldKeepDeathEventItem(event, (net.minecraft.world.item.ItemStack)this.getInventory().getNonEquipmentItems().get(i))) {
                            this.getInventory().getNonEquipmentItems().set(i, net.minecraft.world.item.ItemStack.EMPTY);
                        }
                    }

                    for (EquipmentSlot value : EquipmentSlot.VALUES) {
                        if (this.getInventory().equipment.has(value) && !shouldKeepDeathEventItem(event, this.getInventory().equipment.get(value))) {
                            this.getInventory().equipment.set(value, net.minecraft.world.item.ItemStack.EMPTY);
                        }
                    }

                    if (!event.getItemsToKeep().isEmpty()) {
                        for (ItemStack itemStack : event.getItemsToKeep()) {
                            event.getEntity().getInventory().addItem(new ItemStack[]{itemStack});
                        }
                    }
                }

                this.setCamera(this);
                this.level().getCraftServer().getScoreboardManager().forAllObjectives(ObjectiveCriteria.DEATH_COUNT, this, ScoreAccess::increment);
                LivingEntity killCredit = this.getKillCredit();
                if (killCredit != null) {
                    this.awardStat(Stats.ENTITY_KILLED_BY.get(killCredit.getType()));
                    killCredit.awardKillScore(this, damageSource);
                    this.createWitherRose(killCredit);
                }

                this.level().broadcastEntityEvent(this, (byte)3);
                this.awardStat(Stats.DEATHS);
                this.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_DEATH));
                this.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
                this.clearFire();
                this.setTicksFrozen(0);
                this.setSharedFlagOnFire(false);
                this.getCombatTracker().recheckStatus();
                this.setLastDeathLocation(Optional.of(GlobalPos.of(this.level().dimension(), this.blockPosition())));
                this.connection.markClientUnloadedAfterDeath();
            }
        }
    }

    private void tellNeutralMobsThatIDied() {
        AABB aabb = new AABB(this.blockPosition()).inflate(32.0, 10.0, 32.0);
        this.level()
            .getEntitiesOfClass(Mob.class, aabb, EntitySelector.NO_SPECTATORS)
            .stream()
            .filter(mob -> mob instanceof NeutralMob)
            .forEach(mob -> ((NeutralMob)mob).playerDied(this.level(), this));
    }

    public void awardKillScore(Entity entity, DamageSource damageSource) {
        if (entity != this) {
            super.awardKillScore(entity, damageSource);
            Scoreboard scoreboard = this.level().getScoreboard();
            this.level().getCraftServer().getScoreboardManager().forAllObjectives(ObjectiveCriteria.KILL_COUNT_ALL, this, ScoreAccess::increment);
            if (entity instanceof Player) {
                this.awardStat(Stats.PLAYER_KILLS);
                this.level().getCraftServer().getScoreboardManager().forAllObjectives(ObjectiveCriteria.KILL_COUNT_PLAYERS, this, ScoreAccess::increment);
            } else {
                this.awardStat(Stats.MOB_KILLS);
            }

            this.handleTeamKill(this, entity, ObjectiveCriteria.TEAM_KILL);
            this.handleTeamKill(entity, this, ObjectiveCriteria.KILLED_BY_TEAM);
            CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(this, entity, damageSource);
        }
    }

    private void handleTeamKill(ScoreHolder scoreHolder, ScoreHolder teamMember, ObjectiveCriteria[] criteria) {
        PlayerTeam playersTeam = this.getBukkitEntity().getScoreboard().getHandle().getPlayersTeam(teamMember.getScoreboardName());
        if (playersTeam != null) {
            int id = playersTeam.getColor().getId();
            if (id >= 0 && id < criteria.length) {
                this.level().getCraftServer().getScoreboardManager().forAllObjectives(criteria[id], scoreHolder, ScoreAccess::increment);
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource damageSource, float amount) {
        if (this.isInvulnerableTo(level, damageSource)) {
            return false;
        } else {
            Entity entity = damageSource.getEntity();
            if (!(entity instanceof Player player && !this.canHarmPlayer(player))
                && !(entity instanceof AbstractArrow abstractArrow && abstractArrow.getOwner() instanceof Player player1 && !this.canHarmPlayer(player1))) {
                this.queueHealthUpdatePacket = true;
                boolean damaged = super.hurtServer(level, damageSource, amount);
                this.queueHealthUpdatePacket = false;
                if (this.queuedHealthUpdatePacket != null) {
                    this.connection.send(this.queuedHealthUpdatePacket);
                    this.queuedHealthUpdatePacket = null;
                }

                return damaged;
            } else {
                return false;
            }
        }
    }

    @Override
    public boolean canHarmPlayer(Player other) {
        return this.isPvpAllowed() && super.canHarmPlayer(other);
    }

    private boolean isPvpAllowed() {
        return this.level().isPvpAllowed();
    }

    public @Nullable TeleportTransition findRespawnPositionAndUseSpawnBlock(
        boolean useCharge, PostTeleportTransition postTeleportTransition, RespawnReason respawnReason
    ) {
        ServerPlayer.RespawnResult result = this.findRespawnPositionAndUseSpawnBlock0(useCharge, postTeleportTransition, respawnReason);
        return result == null ? null : result.transition();
    }

    public ServerPlayer.@Nullable RespawnResult findRespawnPositionAndUseSpawnBlock0(
        boolean useCharge, PostTeleportTransition postTeleportTransition, RespawnReason respawnReason
    ) {
        boolean isBedSpawn = false;
        boolean isAnchorSpawn = false;
        Runnable consumeAnchorCharge = null;
        ServerPlayer.RespawnConfig respawnConfig = this.getRespawnConfig();
        ServerLevel level = this.server.getLevel(ServerPlayer.RespawnConfig.getDimensionOrDefault(respawnConfig));
        TeleportTransition teleportTransition;
        if (level != null && respawnConfig != null) {
            Optional<ServerPlayer.RespawnPosAngle> optional = findRespawnAndUseSpawnBlock(level, respawnConfig, useCharge);
            if (optional.isPresent()) {
                ServerPlayer.RespawnPosAngle respawnPosAngle = optional.get();
                isBedSpawn = respawnPosAngle.isBedSpawn();
                isAnchorSpawn = respawnPosAngle.isAnchorSpawn();
                consumeAnchorCharge = respawnPosAngle.consumeAnchorCharge();
                teleportTransition = new TeleportTransition(
                    level, respawnPosAngle.position(), Vec3.ZERO, respawnPosAngle.yaw(), respawnPosAngle.pitch(), postTeleportTransition
                );
            } else {
                teleportTransition = TeleportTransition.missingRespawnBlock(this, postTeleportTransition);
            }
        } else {
            teleportTransition = TeleportTransition.createDefault(this, postTeleportTransition);
        }

        org.bukkit.entity.Player respawnPlayer = this.getBukkitEntity();
        Location location = CraftLocation.toBukkit(
            teleportTransition.position(), teleportTransition.newLevel(), teleportTransition.yRot(), teleportTransition.xRot()
        );
        PlayerRespawnEvent respawnEvent = new PlayerRespawnEvent(
            respawnPlayer, location, isBedSpawn, isAnchorSpawn, teleportTransition.missingRespawnBlock(), respawnReason
        );
        this.level().getCraftServer().getPluginManager().callEvent(respawnEvent);
        if (this.connection.isDisconnected()) {
            return null;
        } else {
            if (location.equals(respawnEvent.getRespawnLocation()) && consumeAnchorCharge != null) {
                consumeAnchorCharge.run();
            }

            location = respawnEvent.getRespawnLocation();
            return new ServerPlayer.RespawnResult(
                new TeleportTransition(
                    ((CraftWorld)location.getWorld()).getHandle(),
                    CraftLocation.toVec3(location),
                    teleportTransition.deltaMovement(),
                    location.getYaw(),
                    location.getPitch(),
                    teleportTransition.missingRespawnBlock(),
                    teleportTransition.asPassenger(),
                    teleportTransition.relatives(),
                    teleportTransition.postTeleportTransition(),
                    teleportTransition.cause()
                ),
                isBedSpawn,
                isAnchorSpawn
            );
        }
    }

    public boolean isReceivingWaypoints() {
        return this.getAttributeValue(Attributes.WAYPOINT_RECEIVE_RANGE) > 0.0;
    }

    protected void onAttributeUpdated(Holder<Attribute> attribute) {
        if (attribute.is(Attributes.WAYPOINT_RECEIVE_RANGE)) {
            ServerWaypointManager waypointManager = this.level().getWaypointManager();
            if (this.getAttributes().getValue(attribute) > 0.0) {
                waypointManager.addPlayer(this);
            } else {
                waypointManager.removePlayer(this);
            }
        }

        super.onAttributeUpdated(attribute);
    }

    public static Optional<ServerPlayer.RespawnPosAngle> findRespawnAndUseSpawnBlock(
        ServerLevel level, ServerPlayer.RespawnConfig respawnConfig, boolean useCharge
    ) {
        RespawnData respawnData = respawnConfig.respawnData;
        BlockPos blockPos = respawnData.pos();
        float yaw = respawnData.yaw();
        float pitch = respawnData.pitch();
        boolean flag = respawnConfig.forced;
        BlockState blockState = level.getBlockState(blockPos);
        Block block = blockState.getBlock();
        if (block instanceof RespawnAnchorBlock
            && (flag || (Integer)blockState.getValue(RespawnAnchorBlock.CHARGE) > 0)
            && RespawnAnchorBlock.canSetSpawn(level, blockPos)) {
            Optional<Vec3> optional = RespawnAnchorBlock.findStandUpPosition(EntityType.PLAYER, level, blockPos);
            Runnable consumeAnchorCharge = null;
            if (!flag && useCharge && optional.isPresent()) {
                consumeAnchorCharge = () -> level.setBlock(
                    blockPos, (BlockState)blockState.setValue(RespawnAnchorBlock.CHARGE, (Integer)blockState.getValue(RespawnAnchorBlock.CHARGE) - 1), 3
                );
            }

            Runnable finalConsumeAnchorCharge = consumeAnchorCharge;
            return optional.map(pos -> ServerPlayer.RespawnPosAngle.of(pos, blockPos, 0.0F, false, true, finalConsumeAnchorCharge));
        } else if (block instanceof BedBlock && ((BedRule)level.environmentAttributes().getValue(EnvironmentAttributes.BED_RULE, blockPos)).canSetSpawn(level)) {
            return BedBlock.findStandUpPosition(EntityType.PLAYER, level, blockPos, (Direction)blockState.getValue(HorizontalDirectionalBlock.FACING), yaw)
                .map(pos -> ServerPlayer.RespawnPosAngle.of(pos, blockPos, 0.0F, true, false, null));
        } else if (!flag) {
            return Optional.empty();
        } else {
            boolean isPossibleToRespawnInThis = block.isPossibleToRespawnInThis(blockState);
            BlockState blockState1 = level.getBlockState(blockPos.above());
            boolean isPossibleToRespawnInThis1 = blockState1.getBlock().isPossibleToRespawnInThis(blockState1);
            return isPossibleToRespawnInThis && isPossibleToRespawnInThis1
                ? Optional.of(
                    new ServerPlayer.RespawnPosAngle(
                        new Vec3(blockPos.getX() + 0.5, blockPos.getY() + 0.1, blockPos.getZ() + 0.5), yaw, pitch, false, false, null
                    )
                )
                : Optional.empty();
        }
    }

    public void showEndCredits() {
        this.unRide();
        this.level().removePlayerImmediately(this, Entity.RemovalReason.CHANGED_DIMENSION);
        if (!this.wonGame) {
            this.wonGame = true;
            this.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.WIN_GAME, 0.0F));
            this.seenCredits = true;
        }
    }

    public @Nullable ServerPlayer teleport(TeleportTransition teleportTransition) {
        if (this.isSleeping()) {
            return null;
        } else if (this.isRemoved()) {
            return null;
        } else {
            if (teleportTransition.missingRespawnBlock()) {
                this.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.NO_RESPAWN_BLOCK_AVAILABLE, 0.0F));
            }

            ServerLevel level = teleportTransition.newLevel();
            ServerLevel serverLevel = this.level();
            ResourceKey<LevelStem> resourceKey = serverLevel.getTypeKey();
            Location enter = this.getBukkitEntity().getLocation();
            PositionMoveRotation absolutePosition = PositionMoveRotation.calculateAbsolute(
                PositionMoveRotation.of(this), PositionMoveRotation.of(teleportTransition), teleportTransition.relatives()
            );
            Location exit = CraftLocation.toBukkit(absolutePosition.position(), level, absolutePosition.yRot(), absolutePosition.xRot());
            PlayerTeleportEvent tpEvent;
            if (super.portalProcess != null
                && super.portalProcess.isSamePortal((EndGatewayBlock)Blocks.END_GATEWAY)
                && this.level().getBlockEntity(super.portalProcess.getEntryPosition()) instanceof TheEndGatewayBlockEntity theEndGatewayBlockEntity) {
                tpEvent = new PlayerTeleportEndGatewayEvent(
                    this.getBukkitEntity(), enter, exit.clone(), new CraftEndGateway(this.level().getWorld(), theEndGatewayBlockEntity)
                );
            } else {
                tpEvent = new PlayerTeleportEvent(this.getBukkitEntity(), enter, exit.clone(), teleportTransition.cause());
            }

            Bukkit.getServer().getPluginManager().callEvent(tpEvent);
            Location newExit = tpEvent.getTo();
            if (tpEvent.isCancelled()) {
                return null;
            } else {
                if (!newExit.equals(exit)) {
                    level = ((CraftWorld)newExit.getWorld()).getHandle();
                    teleportTransition = new TeleportTransition(
                        level,
                        CraftLocation.toVec3(newExit),
                        Vec3.ZERO,
                        newExit.getYaw(),
                        newExit.getPitch(),
                        teleportTransition.missingRespawnBlock(),
                        teleportTransition.asPassenger(),
                        Set.of(),
                        teleportTransition.postTeleportTransition(),
                        teleportTransition.cause()
                    );
                }

                if (!teleportTransition.asPassenger()) {
                    this.removeVehicle();
                }

                if (level.dimension() == serverLevel.dimension()) {
                    this.connection.internalTeleport(PositionMoveRotation.of(teleportTransition), teleportTransition.relatives());
                    this.connection.resetPosition();
                    teleportTransition.postTeleportTransition().onTransition(this);
                    return this;
                } else {
                    this.isChangingDimension = true;
                    LevelData levelData = level.getLevelData();
                    this.connection.send(new ClientboundRespawnPacket(this.createCommonSpawnInfo(level), (byte)3));
                    this.connection.send(new ClientboundChangeDifficultyPacket(levelData.getDifficulty(), levelData.isDifficultyLocked()));
                    PlayerList playerList = this.server.getPlayerList();
                    playerList.sendPlayerPermissionLevel(this);
                    super.portalProcess = null;
                    serverLevel.removePlayerImmediately(this, Entity.RemovalReason.CHANGED_DIMENSION);
                    this.unsetRemoved();
                    ProfilerFiller profilerFiller = Profiler.get();
                    profilerFiller.push("moving");
                    if (resourceKey == LevelStem.OVERWORLD && level.getTypeKey() == LevelStem.NETHER) {
                        this.enteredNetherPosition = this.position();
                    }

                    profilerFiller.pop();
                    profilerFiller.push("placing");
                    this.setServerLevel(level);
                    this.connection.internalTeleport(PositionMoveRotation.of(teleportTransition), teleportTransition.relatives());
                    this.connection.resetPosition();
                    level.addDuringTeleport(this);
                    profilerFiller.pop();
                    this.triggerDimensionChangeTriggers(serverLevel);
                    this.stopUsingItem();
                    this.connection.send(new ClientboundPlayerAbilitiesPacket(this.getAbilities()));
                    playerList.sendLevelInfo(this, level);
                    playerList.sendAllPlayerInfo(this);
                    playerList.sendActivePlayerEffects(this);
                    teleportTransition.postTeleportTransition().onTransition(this);
                    this.lastSentExp = -1;
                    this.lastSentHealth = -1.0F;
                    this.lastSentFood = -1;
                    this.teleportSpectators(teleportTransition, serverLevel);
                    PlayerChangedWorldEvent changeEvent = new PlayerChangedWorldEvent(this.getBukkitEntity(), serverLevel.getWorld());
                    this.level().getCraftServer().getPluginManager().callEvent(changeEvent);
                    if (this.isBlocking()) {
                        this.stopUsingItem();
                    }

                    return this;
                }
            }
        }
    }

    public void forceSetRotation(float yRot, boolean yRelative, float xRot, boolean xRelative) {
        super.forceSetRotation(yRot, yRelative, xRot, xRelative);
        this.connection.send(new ClientboundPlayerRotationPacket(yRot, yRelative, xRot, xRelative));
    }

    public void triggerDimensionChangeTriggers(ServerLevel level) {
        ResourceKey<Level> resourceKey = level.dimension();
        ResourceKey<Level> resourceKey1 = this.level().dimension();
        ResourceKey<Level> maindimensionkey = CraftDimensionUtil.getMainDimensionKey(level);
        ResourceKey<Level> maindimensionkey1 = CraftDimensionUtil.getMainDimensionKey(this.level());
        if (GlobalConfiguration.get().misc.strictAdvancementDimensionCheck) {
            maindimensionkey = resourceKey;
            maindimensionkey1 = resourceKey1;
        }

        CriteriaTriggers.CHANGED_DIMENSION.trigger(this, maindimensionkey, maindimensionkey1);
        if (maindimensionkey != resourceKey || maindimensionkey1 != resourceKey1) {
            CriteriaTriggers.CHANGED_DIMENSION.trigger(this, resourceKey, resourceKey1);
        }

        if (maindimensionkey == Level.NETHER && maindimensionkey1 == Level.OVERWORLD && this.enteredNetherPosition != null) {
            CriteriaTriggers.NETHER_TRAVEL.trigger(this, this.enteredNetherPosition);
        }

        if (maindimensionkey1 != Level.NETHER) {
            this.enteredNetherPosition = null;
        }
    }

    public boolean broadcastToPlayer(ServerPlayer player) {
        return player.isSpectator() ? this.getCamera() == this : !this.isSpectator() && super.broadcastToPlayer(player);
    }

    public void take(Entity entity, int quantity) {
        super.take(entity, quantity);
        super.containerMenu.broadcastChanges();
    }

    private Either<Player.BedSleepingProblem, Unit> getBedResult(BlockPos bedPos, Direction direction) {
        BedRule bedRule = (BedRule)this.level().environmentAttributes().getValue(EnvironmentAttributes.BED_RULE, bedPos);
        if (bedRule.explodes()) {
            return Either.left(Player.BedSleepingProblem.EXPLOSION);
        } else if (!this.isSleeping() && this.isAlive()) {
            boolean canSleep = bedRule.canSleep(this.level());
            boolean canSetSpawn = bedRule.canSetSpawn(this.level());
            if (!canSetSpawn && !canSleep) {
                return Either.left(bedRule.asProblem());
            } else if (!this.bedInRange(bedPos, direction)) {
                return Either.left(Player.BedSleepingProblem.TOO_FAR_AWAY);
            } else if (this.bedBlocked(bedPos, direction)) {
                return Either.left(Player.BedSleepingProblem.OBSTRUCTED);
            } else {
                if (canSetSpawn) {
                    this.setRespawnPosition(
                        new ServerPlayer.RespawnConfig(RespawnData.of(this.level().dimension(), bedPos, this.getYRot(), this.getXRot()), false),
                        true,
                        com.destroystokyo.paper.event.player.PlayerSetSpawnEvent.Cause.BED
                    );
                }

                if (!canSleep) {
                    return Either.left(bedRule.asProblem());
                } else {
                    if (!this.isCreative()) {
                        double d = 8.0;
                        double d1 = 5.0;
                        Vec3 vec3 = Vec3.atBottomCenterOf(bedPos);
                        List<Monster> entitiesOfClass = this.level()
                            .getEntitiesOfClass(
                                Monster.class,
                                new AABB(vec3.x() - 8.0, vec3.y() - 5.0, vec3.z() - 8.0, vec3.x() + 8.0, vec3.y() + 5.0, vec3.z() + 8.0),
                                monster -> monster.isPreventingPlayerRest(this.level(), this)
                            );
                        if (!entitiesOfClass.isEmpty()) {
                            return Either.left(Player.BedSleepingProblem.NOT_SAFE);
                        }
                    }

                    return Either.right(Unit.INSTANCE);
                }
            }
        } else {
            return Either.left(Player.BedSleepingProblem.OTHER_PROBLEM);
        }
    }

    @Override
    public Either<Player.BedSleepingProblem, Unit> startSleepInBed(BlockPos bedPos, boolean force) {
        Direction direction = (Direction)this.level().getBlockState(bedPos).getValue(HorizontalDirectionalBlock.FACING);
        Either<Player.BedSleepingProblem, Unit> bedResult = this.getBedResult(bedPos, direction);
        if (bedResult.left().orElse(null) == Player.BedSleepingProblem.OTHER_PROBLEM) {
            return bedResult;
        } else {
            if (force) {
                bedResult = Either.right(Unit.INSTANCE);
            }

            bedResult = CraftEventFactory.callPlayerBedEnterEvent(this, bedPos, bedResult);
            if (bedResult.left().isPresent()) {
                return bedResult;
            } else {
                Either<Player.BedSleepingProblem, Unit> either = super.startSleepInBed(bedPos, force).ifRight(unit -> {
                    this.awardStat(Stats.SLEEP_IN_BED);
                    CriteriaTriggers.SLEPT_IN_BED.trigger(this);
                });
                if (!this.level().canSleepThroughNights()) {
                    this.displayClientMessage(net.minecraft.network.chat.Component.translatable("sleep.not_possible"), true);
                }

                this.level().updateSleepingPlayerList();
                return either;
            }
        }
    }

    public void startSleeping(BlockPos pos) {
        this.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
        super.startSleeping(pos);
    }

    private boolean bedInRange(BlockPos pos, Direction direction) {
        return this.isReachableBedBlock(pos) || this.isReachableBedBlock(pos.relative(direction.getOpposite()));
    }

    private boolean isReachableBedBlock(BlockPos pos) {
        Vec3 vec3 = Vec3.atBottomCenterOf(pos);
        return Math.abs(this.getX() - vec3.x()) <= 3.0 && Math.abs(this.getY() - vec3.y()) <= 2.0 && Math.abs(this.getZ() - vec3.z()) <= 3.0;
    }

    private boolean bedBlocked(BlockPos pos, Direction direction) {
        BlockPos blockPos = pos.above();
        return !this.freeAt(blockPos) || !this.freeAt(blockPos.relative(direction.getOpposite()));
    }

    @Override
    public void stopSleepInBed(boolean wakeImmediately, boolean updateLevelForSleepingPlayers) {
        if (this.isSleeping()) {
            org.bukkit.block.Block bed = CraftBlock.at(this.level(), this.getSleepingPos().orElse(this.blockPosition()));
            PlayerBedLeaveEvent event = new PlayerBedLeaveEvent(this.getBukkitEntity(), bed, true);
            if (event.callEvent()) {
                if (this.isSleeping()) {
                    this.level().getChunkSource().sendToTrackingPlayersAndSelf(this, new ClientboundAnimatePacket(this, 2));
                }

                super.stopSleepInBed(wakeImmediately, updateLevelForSleepingPlayers);
                if (this.connection != null) {
                    this.connection.teleport(this.getX(), this.getY(), this.getZ(), this.getYRot(), this.getXRot(), TeleportCause.EXIT_BED);
                }
            }
        }
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource damageSource) {
        return super.isInvulnerableTo(level, damageSource)
            || this.isChangingDimension() && !damageSource.is(DamageTypes.ENDER_PEARL)
            || !this.connection.hasClientLoaded()
            || !this.level().paperConfig().collisions.allowPlayerCrammingDamage && damageSource.is(DamageTypes.CRAMMING);
    }

    protected void onChangedBlock(ServerLevel level, BlockPos pos) {
        if (!this.isSpectator()) {
            super.onChangedBlock(level, pos);
        }
    }

    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        if (this.spawnExtraParticlesOnFall && onGround && super.fallDistance > 0.0) {
            Vec3 vec3 = pos.getCenter().add(0.0, 0.5, 0.0);
            int i = (int)Mth.clamp(50.0 * super.fallDistance, 0.0, 200.0);
            this.level().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), vec3.x, vec3.y, vec3.z, i, 0.3F, 0.3F, 0.3F, 0.15F);
            this.spawnExtraParticlesOnFall = false;
        }

        super.checkFallDamage(y, onGround, state, pos);
    }

    public void onExplosionHit(@Nullable Entity entity) {
        super.onExplosionHit(entity);
        super.currentImpulseImpactPos = this.position();
        super.currentExplosionCause = entity;
        this.setIgnoreFallDamageFromCurrentImpulse(entity != null && entity.getType() == EntityType.WIND_CHARGE);
    }

    protected void pushEntities() {
        if (this.level().tickRateManager().runsNormally()) {
            super.pushEntities();
        }
    }

    @Override
    public void openTextEdit(SignBlockEntity signEntity, boolean isFrontText) {
        this.connection.send(new ClientboundBlockUpdatePacket(this.level(), signEntity.getBlockPos()));
        this.connection.send(new ClientboundOpenSignEditorPacket(signEntity.getBlockPos(), isFrontText));
    }

    @Override
    public void openDialog(Holder<Dialog> dialog) {
        this.connection.send(new ClientboundShowDialogPacket(dialog));
    }

    public int nextContainerCounter() {
        this.containerCounter = this.containerCounter % 100 + 1;
        return this.containerCounter;
    }

    @Override
    public OptionalInt openMenu(@Nullable MenuProvider menu) {
        if (menu == null) {
            return OptionalInt.empty();
        } else {
            this.nextContainerCounter();
            AbstractContainerMenu abstractContainerMenu = menu.createMenu(this.containerCounter, this.getInventory(), this);
            net.minecraft.network.chat.Component title = null;
            if (abstractContainerMenu != null) {
                abstractContainerMenu.setTitle(menu.getDisplayName());
                boolean cancelled = false;
                Pair<Component, AbstractContainerMenu> result = CraftEventFactory.callInventoryOpenEventWithTitle(this, abstractContainerMenu, cancelled);
                abstractContainerMenu = (AbstractContainerMenu)result.getSecond();
                title = PaperAdventure.asVanilla((Component)result.getFirst());
                if (abstractContainerMenu == null && !cancelled) {
                    if (menu instanceof Container container) {
                        container.stopOpen(this);
                    } else if (menu instanceof DoubleInventory doubleInventory) {
                        doubleInventory.container.stopOpen(this);
                    } else if (!super.enderChestInventory.isActiveChest(null)) {
                        super.enderChestInventory.stopOpen(this);
                    }

                    return OptionalInt.empty();
                }
            }

            if (abstractContainerMenu == null) {
                if (this.isSpectator()) {
                    this.displayClientMessage(
                        net.minecraft.network.chat.Component.translatable("container.spectatorCantOpen").withStyle(ChatFormatting.RED), true
                    );
                }

                return OptionalInt.empty();
            } else {
                super.containerMenu = abstractContainerMenu;
                if (!this.isImmobile()) {
                    this.connection
                        .send(
                            new ClientboundOpenScreenPacket(
                                abstractContainerMenu.containerId,
                                abstractContainerMenu.getType(),
                                Objects.requireNonNullElseGet(title, abstractContainerMenu::getTitle)
                            )
                        );
                }

                this.initMenu(abstractContainerMenu);
                return OptionalInt.of(this.containerCounter);
            }
        }
    }

    @Override
    public void sendMerchantOffers(int containerId, MerchantOffers offers, int level, int xp, boolean showProgress, boolean canRestock) {
        this.connection.send(new ClientboundMerchantOffersPacket(containerId, offers, level, xp, showProgress, canRestock));
    }

    @Override
    public void openHorseInventory(AbstractHorse horse, Container inventory) {
        this.nextContainerCounter();
        AbstractContainerMenu container = new HorseInventoryMenu(this.containerCounter, this.getInventory(), inventory, horse, horse.getInventoryColumns());
        container.setTitle(horse.getDisplayName());
        container = CraftEventFactory.callInventoryOpenEvent(this, container);
        if (container == null) {
            inventory.stopOpen(this);
        } else {
            if (super.containerMenu != super.inventoryMenu) {
                this.closeContainer(Reason.OPEN_NEW);
            }

            int inventoryColumns = horse.getInventoryColumns();
            this.connection.send(new ClientboundMountScreenOpenPacket(this.containerCounter, inventoryColumns, horse.getId()));
            super.containerMenu = container;
            this.initMenu(super.containerMenu);
        }
    }

    @Override
    public void openNautilusInventory(AbstractNautilus nautilus, Container inventory) {
        this.nextContainerCounter();
        AbstractContainerMenu menu = new NautilusInventoryMenu(this.containerCounter, this.getInventory(), inventory, nautilus, nautilus.getInventoryColumns());
        menu.setTitle(nautilus.getDisplayName());
        menu = CraftEventFactory.callInventoryOpenEvent(this, menu);
        if (menu == null) {
            inventory.stopOpen(this);
        } else {
            if (super.containerMenu != super.inventoryMenu) {
                this.closeContainer();
            }

            int inventoryColumns = nautilus.getInventoryColumns();
            this.connection.send(new ClientboundMountScreenOpenPacket(this.containerCounter, inventoryColumns, nautilus.getId()));
            super.containerMenu = menu;
            this.initMenu(super.containerMenu);
        }
    }

    @Override
    public void openItemGui(net.minecraft.world.item.ItemStack stack, InteractionHand hand) {
        if (stack.has(DataComponents.WRITTEN_BOOK_CONTENT)) {
            if (WrittenBookContent.resolveForItem(stack, this.createCommandSourceStack(), this)) {
                super.containerMenu.broadcastChanges();
            }

            this.connection.send(new ClientboundOpenBookPacket(hand));
        }
    }

    @Override
    public void openCommandBlock(CommandBlockEntity commandBlock) {
        this.connection.send(ClientboundBlockEntityDataPacket.create(commandBlock, BlockEntity::saveCustomOnly));
    }

    @Override
    public void closeContainer() {
        this.closeContainer(Reason.UNKNOWN);
    }

    @Override
    public void closeContainer(Reason reason) {
        CraftEventFactory.handleInventoryCloseEvent(this, reason);
        this.connection.send(new ClientboundContainerClosePacket(super.containerMenu.containerId));
        this.doCloseContainer();
    }

    @Override
    public void closeUnloadedInventory(Reason reason) {
        CraftEventFactory.handleInventoryCloseEvent(this, reason);
        this.connection.send(new ClientboundContainerClosePacket(super.containerMenu.containerId));
        super.containerMenu = super.inventoryMenu;
    }

    @Override
    public void doCloseContainer() {
        super.containerMenu.removed(this);
        super.inventoryMenu.transferState(super.containerMenu);
        super.containerMenu = super.inventoryMenu;
    }

    @Override
    public void rideTick() {
        double x = this.getX();
        double y = this.getY();
        double z = this.getZ();
        super.rideTick();
        this.checkRidingStatistics(this.getX() - x, this.getY() - y, this.getZ() - z);
    }

    public void checkMovementStatistics(double dx, double dy, double dz) {
        if (!this.isPassenger() && !didNotMove(dx, dy, dz)) {
            if (this.isSwimming()) {
                int rounded = Math.round((float)Math.sqrt(dx * dx + dy * dy + dz * dz) * 100.0F);
                if (rounded > 0) {
                    this.awardStat(Stats.SWIM_ONE_CM, rounded);
                    this.causeFoodExhaustion(this.level().spigotConfig.swimMultiplier * rounded * 0.01F, ExhaustionReason.SWIM);
                }
            } else if (this.isEyeInFluid(FluidTags.WATER)) {
                int rounded = Math.round((float)Math.sqrt(dx * dx + dy * dy + dz * dz) * 100.0F);
                if (rounded > 0) {
                    this.awardStat(Stats.WALK_UNDER_WATER_ONE_CM, rounded);
                    this.causeFoodExhaustion(this.level().spigotConfig.swimMultiplier * rounded * 0.01F, ExhaustionReason.WALK_UNDERWATER);
                }
            } else if (this.isInWater()) {
                int rounded = Math.round((float)Math.sqrt(dx * dx + dz * dz) * 100.0F);
                if (rounded > 0) {
                    this.awardStat(Stats.WALK_ON_WATER_ONE_CM, rounded);
                    this.causeFoodExhaustion(this.level().spigotConfig.swimMultiplier * rounded * 0.01F, ExhaustionReason.WALK_ON_WATER);
                }
            } else if (this.onClimbable()) {
                if (dy > 0.0) {
                    this.awardStat(Stats.CLIMB_ONE_CM, (int)Math.round(dy * 100.0));
                }
            } else if (this.onGround()) {
                int rounded = Math.round((float)Math.sqrt(dx * dx + dz * dz) * 100.0F);
                if (rounded > 0) {
                    if (this.isSprinting()) {
                        this.awardStat(Stats.SPRINT_ONE_CM, rounded);
                        this.causeFoodExhaustion(this.level().spigotConfig.sprintMultiplier * rounded * 0.01F, ExhaustionReason.SPRINT);
                    } else if (this.isCrouching()) {
                        this.awardStat(Stats.CROUCH_ONE_CM, rounded);
                        this.causeFoodExhaustion(this.level().spigotConfig.otherMultiplier * rounded * 0.01F, ExhaustionReason.CROUCH);
                    } else {
                        this.awardStat(Stats.WALK_ONE_CM, rounded);
                        this.causeFoodExhaustion(this.level().spigotConfig.otherMultiplier * rounded * 0.01F, ExhaustionReason.WALK);
                    }
                }
            } else if (this.isFallFlying()) {
                int rounded = Math.round((float)Math.sqrt(dx * dx + dy * dy + dz * dz) * 100.0F);
                this.awardStat(Stats.AVIATE_ONE_CM, rounded);
            } else {
                int rounded = Math.round((float)Math.sqrt(dx * dx + dz * dz) * 100.0F);
                if (rounded > 25) {
                    this.awardStat(Stats.FLY_ONE_CM, rounded);
                }
            }
        }
    }

    private void checkRidingStatistics(double dx, double dy, double dz) {
        if (this.isPassenger() && !didNotMove(dx, dy, dz)) {
            int rounded = Math.round((float)Math.sqrt(dx * dx + dy * dy + dz * dz) * 100.0F);
            Entity vehicle = this.getVehicle();
            if (vehicle instanceof AbstractMinecart) {
                this.awardStat(Stats.MINECART_ONE_CM, rounded);
            } else if (vehicle instanceof AbstractBoat) {
                this.awardStat(Stats.BOAT_ONE_CM, rounded);
            } else if (vehicle instanceof Pig) {
                this.awardStat(Stats.PIG_ONE_CM, rounded);
            } else if (vehicle instanceof AbstractHorse) {
                this.awardStat(Stats.HORSE_ONE_CM, rounded);
            } else if (vehicle instanceof Strider) {
                this.awardStat(Stats.STRIDER_ONE_CM, rounded);
            } else if (vehicle instanceof HappyGhast) {
                this.awardStat(Stats.HAPPY_GHAST_ONE_CM, rounded);
            } else if (vehicle instanceof AbstractNautilus) {
                this.awardStat(Stats.NAUTILUS_ONE_CM, rounded);
            }
        }
    }

    private static boolean didNotMove(double dx, double dy, double dz) {
        return dx == 0.0 && dy == 0.0 && dz == 0.0;
    }

    @Override
    public void awardStat(Stat<?> stat, int amount) {
        this.stats.increment(this, stat, amount);
        this.level().getCraftServer().getScoreboardManager().forAllObjectives(stat, this, scoreAccess -> scoreAccess.add(amount));
    }

    @Override
    public void resetStat(Stat<?> stat) {
        this.stats.setValue(this, stat, 0);
        this.level().getCraftServer().getScoreboardManager().forAllObjectives(stat, this, ScoreAccess::reset);
    }

    @Override
    public int awardRecipes(Collection<RecipeHolder<?>> recipes) {
        return this.recipeBook.addRecipes(recipes, this);
    }

    @Override
    public void triggerRecipeCrafted(RecipeHolder<?> recipe, List<net.minecraft.world.item.ItemStack> items) {
        CriteriaTriggers.RECIPE_CRAFTED.trigger(this, recipe.id(), items);
    }

    @Override
    public void awardRecipesByKey(List<ResourceKey<Recipe<?>>> recipes) {
        List<RecipeHolder<?>> list = recipes.stream().flatMap(key -> this.server.getRecipeManager().byKey(key).stream()).collect(Collectors.toList());
        this.awardRecipes(list);
    }

    @Override
    public int resetRecipes(Collection<RecipeHolder<?>> recipes) {
        return this.recipeBook.removeRecipes(recipes, this);
    }

    public void jumpFromGround() {
        super.jumpFromGround();
        this.awardStat(Stats.JUMP);
        if (this.isSprinting()) {
            this.causeFoodExhaustion(this.level().spigotConfig.jumpSprintExhaustion, ExhaustionReason.JUMP_SPRINT);
        } else {
            this.causeFoodExhaustion(this.level().spigotConfig.jumpWalkExhaustion, ExhaustionReason.JUMP);
        }
    }

    @Override
    public void giveExperiencePoints(int xpPoints) {
        if (xpPoints != 0) {
            super.giveExperiencePoints(xpPoints);
            this.lastSentExp = -1;
        }
    }

    public void disconnect() {
        this.disconnected = true;
        this.ejectPassengers();
        if (this.isPassenger() && this.getVehicle() instanceof ServerPlayer) {
            this.stopRiding();
        }

        if (this.isSleeping()) {
            this.stopSleepInBed(true, false);
        }
    }

    public boolean hasDisconnected() {
        return this.disconnected;
    }

    public void resetSentInfo() {
        this.lastSentHealth = -1.0E8F;
        this.lastSentExp = -1;
    }

    @Override
    public void displayClientMessage(net.minecraft.network.chat.Component message, boolean overlay) {
        this.sendSystemMessage(message, overlay);
    }

    public void completeUsingItem() {
        if (!super.useItem.isEmpty() && this.isUsingItem()) {
            this.connection.send(new ClientboundEntityEventPacket(this, (byte)9));
            super.completeUsingItem();
        }
    }

    public void lookAt(Anchor anchor, Vec3 target) {
        super.lookAt(anchor, target);
        this.connection.send(new ClientboundPlayerLookAtPacket(anchor, target.x, target.y, target.z));
    }

    public void lookAt(Anchor fromAnchor, Entity entity, Anchor toAnchor) {
        Vec3 vec3 = toAnchor.apply(entity);
        super.lookAt(fromAnchor, vec3);
        this.connection.send(new ClientboundPlayerLookAtPacket(fromAnchor, entity, toAnchor));
    }

    public void restoreFrom(ServerPlayer that, boolean keepEverything) {
        this.wardenSpawnTracker = that.wardenSpawnTracker;
        this.chatSession = that.chatSession;
        this.gameMode.setGameModeForPlayer(that.gameMode.getGameModeForPlayer(), that.gameMode.getPreviousGameModeForPlayer());
        this.onUpdateAbilities();
        this.getAttributes().assignBaseValues(that.getAttributes());
        if (keepEverything) {
            this.setHealth(that.getHealth());
            super.foodData = that.foodData;

            for (MobEffectInstance var4 : that.getActiveEffects()) {
                ;
            }

            this.transferInventoryXpAndScore(that);
            super.portalProcess = that.portalProcess;
        } else if ((Boolean)this.level().getGameRules().get(GameRules.KEEP_INVENTORY) || that.isSpectator()) {
            this.transferInventoryXpAndScore(that);
        }

        super.enchantmentSeed = that.enchantmentSeed;
        super.enderChestInventory = that.enderChestInventory;
        this.getEntityData().set(Avatar.DATA_PLAYER_MODE_CUSTOMISATION, (Byte)that.getEntityData().get(Avatar.DATA_PLAYER_MODE_CUSTOMISATION));
        this.lastSentExp = -1;
        this.lastSentHealth = -1.0F;
        this.lastSentFood = -1;
        this.seenCredits = that.seenCredits;
        this.enteredNetherPosition = that.enteredNetherPosition;
        this.chunkTrackingView = that.chunkTrackingView;
        this.requestedDebugSubscriptions = that.requestedDebugSubscriptions;
        this.setShoulderEntityLeft(that.getShoulderEntityLeft());
        this.setShoulderEntityRight(that.getShoulderEntityRight());
        this.setLastDeathLocation(that.getLastDeathLocation());
        this.waypointIcon().copyFrom(that.waypointIcon());
    }

    private void transferInventoryXpAndScore(Player player) {
        this.getInventory().replaceWith(player.getInventory());
        super.experienceLevel = player.experienceLevel;
        super.totalExperience = player.totalExperience;
        super.experienceProgress = player.experienceProgress;
        this.setScore(player.getScore());
    }

    protected void onEffectAdded(MobEffectInstance effectInstance, @Nullable Entity entity) {
        super.onEffectAdded(effectInstance, entity);
        this.connection.send(new ClientboundUpdateMobEffectPacket(this.getId(), effectInstance, true));
        if (effectInstance.is(MobEffects.LEVITATION)) {
            this.levitationStartTime = super.tickCount;
            this.levitationStartPos = this.position();
        }

        CriteriaTriggers.EFFECTS_CHANGED.trigger(this, entity);
    }

    protected void onEffectUpdated(MobEffectInstance effectInstance, boolean forced, @Nullable Entity entity) {
        super.onEffectUpdated(effectInstance, forced, entity);
        this.connection.send(new ClientboundUpdateMobEffectPacket(this.getId(), effectInstance, false));
        CriteriaTriggers.EFFECTS_CHANGED.trigger(this, entity);
    }

    protected void onEffectsRemoved(Collection<MobEffectInstance> effects) {
        super.onEffectsRemoved(effects);

        for (MobEffectInstance mobEffectInstance : effects) {
            this.connection.send(new ClientboundRemoveMobEffectPacket(this.getId(), mobEffectInstance.getEffect()));
            if (mobEffectInstance.is(MobEffects.LEVITATION)) {
                this.levitationStartPos = null;
            }
        }

        CriteriaTriggers.EFFECTS_CHANGED.trigger(this, null);
    }

    public void dismountTo(double x, double y, double z) {
        this.teleportTo(x, y, z, TeleportCause.DISMOUNT);
    }

    public void teleportTo(double x, double y, double z) {
        this.teleportTo(x, y, z, TeleportCause.UNKNOWN);
    }

    public void teleportTo(double x, double y, double z, TeleportCause cause) {
        this.connection
            .teleport(new PositionMoveRotation(new Vec3(x, y, z), Vec3.ZERO, 0.0F, 0.0F), Relative.union(new Set[]{Relative.DELTA, Relative.ROTATION}), cause);
    }

    public void teleportRelative(double dx, double dy, double dz) {
        this.connection.teleport(new PositionMoveRotation(new Vec3(dx, dy, dz), Vec3.ZERO, 0.0F, 0.0F), Relative.ALL);
    }

    public boolean teleportTo(
        ServerLevel level, double x, double y, double z, Set<Relative> relativeMovements, float yaw, float pitch, boolean setCamera, TeleportCause cause
    ) {
        if (this.isSleeping()) {
            this.stopSleepInBed(true, true);
        }

        if (setCamera) {
            this.setCamera(this);
        }

        boolean flag = super.teleportTo(level, x, y, z, relativeMovements, yaw, pitch, setCamera, cause);
        if (flag) {
            this.setYHeadRot(relativeMovements.contains(Relative.Y_ROT) ? this.getYHeadRot() + yaw : yaw);
            this.connection.resetFlyingTicks();
        }

        return flag;
    }

    public void snapTo(double x, double y, double z) {
        super.snapTo(x, y, z);
        this.connection.resetPosition();
    }

    @Override
    public void crit(Entity target) {
        this.level().getChunkSource().sendToTrackingPlayersAndSelf(this, new ClientboundAnimatePacket(target, 4));
    }

    @Override
    public void magicCrit(Entity target) {
        this.level().getChunkSource().sendToTrackingPlayersAndSelf(this, new ClientboundAnimatePacket(target, 5));
    }

    @Override
    public void onUpdateAbilities() {
        if (this.connection != null) {
            this.connection.send(new ClientboundPlayerAbilitiesPacket(this.getAbilities()));
            this.updateInvisibilityStatus();
        }
    }

    public ServerLevel level() {
        return (ServerLevel)super.level();
    }

    public boolean setGameMode(GameType gameMode) {
        PlayerGameModeChangeEvent event = this.setGameMode(gameMode, Cause.UNKNOWN, null);
        return event != null && !event.isCancelled();
    }

    public @Nullable PlayerGameModeChangeEvent setGameMode(GameType gameMode, Cause cause, @Nullable Component message) {
        boolean isSpectator = this.isSpectator();
        PlayerGameModeChangeEvent event = this.gameMode.changeGameModeForPlayer(gameMode, cause, message);
        if (event == null) {
            return null;
        } else if (event.isCancelled()) {
            return event;
        } else {
            this.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.CHANGE_GAME_MODE, gameMode.getId()));
            if (gameMode == GameType.SPECTATOR) {
                this.removeEntitiesOnShoulder();
                this.stopRiding();
                this.stopUsingItem();
                EnchantmentHelper.stopLocationBasedEffects(this);
            } else {
                this.setCamera(this);
                if (isSpectator) {
                    EnchantmentHelper.runLocationChangedEffects(this.level(), this);
                }
            }

            this.onUpdateAbilities();
            this.updateEffectVisibility();
            return event;
        }
    }

    @Override
    public GameType gameMode() {
        return this.gameMode.getGameModeForPlayer();
    }

    public CommandSource commandSource() {
        return this.commandSource;
    }

    public CommandSourceStack createCommandSourceStack() {
        return new CommandSourceStack(
            this.commandSource(),
            this.position(),
            this.getRotationVector(),
            this.level(),
            this.permissions(),
            this.getPlainTextName(),
            this.getDisplayName(),
            this.server,
            this
        );
    }

    public void sendSystemMessage(net.minecraft.network.chat.Component message) {
        this.sendSystemMessage(message, false);
    }

    public void sendSystemMessage(net.minecraft.network.chat.Component message, boolean overlay) {
        if (this.acceptsSystemMessages(overlay)) {
            this.connection
                .send(
                    new ClientboundSystemChatPacket(message, overlay),
                    PacketSendListener.exceptionallySend(
                        () -> {
                            if (this.acceptsSystemMessages(false)) {
                                int i = 256;
                                String string = message.getString(256);
                                net.minecraft.network.chat.Component component = net.minecraft.network.chat.Component.literal(string)
                                    .withStyle(ChatFormatting.YELLOW);
                                return new ClientboundSystemChatPacket(
                                    net.minecraft.network.chat.Component.translatable("multiplayer.message_not_delivered", new Object[]{component})
                                        .withStyle(ChatFormatting.RED),
                                    false
                                );
                            } else {
                                return null;
                            }
                        }
                    )
                );
        }
    }

    public void sendChatMessage(OutgoingChatMessage message, boolean filtered, Bound boundChatType) {
        this.sendChatMessage(message, filtered, boundChatType, null);
    }

    public void sendChatMessage(OutgoingChatMessage message, boolean filtered, Bound boundChatType, net.minecraft.network.chat.@Nullable Component unsigned) {
        if (this.acceptsChatMessages()) {
            message.sendToPlayer(this, filtered, boundChatType, unsigned);
        }
    }

    public String getIpAddress() {
        return this.connection.getRemoteAddress() instanceof InetSocketAddress inetSocketAddress
            ? InetAddresses.toAddrString(inetSocketAddress.getAddress())
            : "<unknown>";
    }

    public void updateOptions(ClientInformation clientInformation) {
        new PlayerClientOptionsChangeEvent(this.getBukkitEntity(), (Map)Util.make(new IdentityHashMap(), map -> {
            map.put(ClientOption.LOCALE, clientInformation.language());
            map.put(ClientOption.VIEW_DISTANCE, clientInformation.viewDistance());
            map.put(ClientOption.CHAT_VISIBILITY, ChatVisibility.valueOf(clientInformation.chatVisibility().name()));
            map.put(ClientOption.CHAT_COLORS_ENABLED, clientInformation.chatColors());
            map.put(ClientOption.SKIN_PARTS, new PaperSkinParts(clientInformation.modelCustomisation()));
            map.put(ClientOption.MAIN_HAND, clientInformation.mainHand() == HumanoidArm.LEFT ? MainHand.LEFT : MainHand.RIGHT);
            map.put(ClientOption.TEXT_FILTERING_ENABLED, clientInformation.textFilteringEnabled());
            map.put(ClientOption.ALLOW_SERVER_LISTINGS, clientInformation.allowsListing());
            map.put(ClientOption.PARTICLE_VISIBILITY, ParticleVisibility.valueOf(clientInformation.particleStatus().name()));
        })).callEvent();
        if (this.getMainArm() != clientInformation.mainHand()) {
            PlayerChangedMainHandEvent event = new PlayerChangedMainHandEvent(
                this.getBukkitEntity(), clientInformation.mainHand() == HumanoidArm.LEFT ? MainHand.LEFT : MainHand.RIGHT
            );
            this.server.server.getPluginManager().callEvent(event);
        }

        if (this.language == null || !this.language.equals(clientInformation.language())) {
            PlayerLocaleChangeEvent event = new PlayerLocaleChangeEvent(this.getBukkitEntity(), clientInformation.language());
            this.server.server.getPluginManager().callEvent(event);
        }

        this.updateOptionsNoEvents(clientInformation);
    }

    public void updateOptionsNoEvents(ClientInformation clientInformation) {
        this.language = clientInformation.language();
        this.adventure$locale = Objects.requireNonNullElse(Translator.parseLocale(this.language), Locale.US);
        this.requestedViewDistance = clientInformation.viewDistance();
        this.chatVisibility = clientInformation.chatVisibility();
        this.canChatColor = clientInformation.chatColors();
        this.textFilteringEnabled = clientInformation.textFilteringEnabled();
        this.allowsListing = clientInformation.allowsListing();
        this.particleStatus = clientInformation.particleStatus();
        this.getEntityData().set(Avatar.DATA_PLAYER_MODE_CUSTOMISATION, (byte)clientInformation.modelCustomisation());
        this.getEntityData().set(Avatar.DATA_PLAYER_MAIN_HAND, clientInformation.mainHand());
    }

    public ClientInformation clientInformation() {
        int i = (Byte)this.getEntityData().get(Avatar.DATA_PLAYER_MODE_CUSTOMISATION);
        return new ClientInformation(
            this.language,
            this.requestedViewDistance,
            this.chatVisibility,
            this.canChatColor,
            i,
            this.getMainArm(),
            this.textFilteringEnabled,
            this.allowsListing,
            this.particleStatus
        );
    }

    public boolean canChatInColor() {
        return this.canChatColor;
    }

    public ChatVisiblity getChatVisibility() {
        return this.chatVisibility;
    }

    private boolean acceptsSystemMessages(boolean overlay) {
        return this.chatVisibility != ChatVisiblity.HIDDEN || overlay;
    }

    private boolean acceptsChatMessages() {
        return this.chatVisibility == ChatVisiblity.FULL;
    }

    public int requestedViewDistance() {
        return this.requestedViewDistance;
    }

    public void sendServerStatus(ServerStatus serverStatus) {
        this.connection.send(new ClientboundServerDataPacket(serverStatus.description(), serverStatus.favicon().map(Favicon::iconBytes)));
    }

    @Override
    public PermissionSet permissions() {
        return this.server.getProfilePermissions(this.nameAndId());
    }

    public void resetLastActionTime() {
        this.lastActionTime = Util.getMillis();
    }

    public ServerStatsCounter getStats() {
        return this.stats;
    }

    public ServerRecipeBook getRecipeBook() {
        return this.recipeBook;
    }

    protected void updateInvisibilityStatus() {
        if (this.isSpectator()) {
            this.removeEffectParticles();
            this.setInvisible(true);
        } else {
            super.updateInvisibilityStatus();
        }
    }

    public Entity getCamera() {
        return (Entity)(this.camera == null ? this : this.camera);
    }

    public void setCamera(@Nullable Entity entityToSpectate) {
        Entity camera = this.getCamera();
        this.camera = (Entity)(entityToSpectate == null ? this : entityToSpectate);
        if (camera != this.camera) {
            if (this.camera == this) {
                PlayerStopSpectatingEntityEvent playerStopSpectatingEntityEvent = new PlayerStopSpectatingEntityEvent(
                    this.getBukkitEntity(), camera.getBukkitEntity()
                );
                if (!playerStopSpectatingEntityEvent.callEvent()) {
                    this.camera = camera;
                    return;
                }
            } else {
                PlayerStartSpectatingEntityEvent playerStartSpectatingEntityEvent = new PlayerStartSpectatingEntityEvent(
                    this.getBukkitEntity(), camera.getBukkitEntity(), entityToSpectate.getBukkitEntity()
                );
                if (!playerStartSpectatingEntityEvent.callEvent()) {
                    this.camera = camera;
                    return;
                }
            }

            if (this.camera.level() instanceof ServerLevel serverLevel) {
                this.teleportTo(
                    serverLevel,
                    this.camera.getX(),
                    this.camera.getY(),
                    this.camera.getZ(),
                    Set.of(),
                    this.getYRot(),
                    this.getXRot(),
                    false,
                    TeleportCause.SPECTATE
                );
            }

            if (entityToSpectate != null) {
                this.level().getChunkSource().move(this);
            }

            this.connection.send(new ClientboundSetCameraPacket(this.camera));
            this.connection.resetPosition();
        }
    }

    protected void processPortalCooldown() {
        if (!this.isChangingDimension) {
            super.processPortalCooldown();
        }
    }

    @Override
    public void attack(Entity target) {
        if (this.isSpectator()) {
            this.setCamera(target);
        } else {
            super.attack(target);
        }
    }

    public long getLastActionTime() {
        return this.lastActionTime;
    }

    public net.minecraft.network.chat.@Nullable Component getTabListDisplayName() {
        return this.listName;
    }

    public int getTabListOrder() {
        return this.listOrder;
    }

    public void swing(InteractionHand hand) {
        super.swing(hand);
        this.resetAttackStrengthTicker();
    }

    public boolean isChangingDimension() {
        return this.isChangingDimension;
    }

    public void hasChangedDimension() {
        this.isChangingDimension = false;
    }

    public PlayerAdvancements getAdvancements() {
        return this.advancements;
    }

    public ServerPlayer.@Nullable RespawnConfig getRespawnConfig() {
        return this.respawnConfig;
    }

    public void copyRespawnPosition(ServerPlayer player) {
        this.setRespawnPosition(player.respawnConfig, false);
    }

    public void setRespawnPosition(ServerPlayer.@Nullable RespawnConfig respawnConfig, boolean displayInChat) {
        this.setRespawnPosition(respawnConfig, displayInChat, com.destroystokyo.paper.event.player.PlayerSetSpawnEvent.Cause.UNKNOWN);
    }

    public boolean setRespawnPosition(
        ServerPlayer.@Nullable RespawnConfig respawnConfig, boolean displayInChat, com.destroystokyo.paper.event.player.PlayerSetSpawnEvent.Cause cause
    ) {
        Location spawnLoc = null;
        boolean actuallyDisplayInChat = false;
        if (respawnConfig != null) {
            actuallyDisplayInChat = displayInChat && !respawnConfig.isSamePosition(this.respawnConfig);
            spawnLoc = CraftLocation.toBukkit(respawnConfig.respawnData().pos(), this.server.getLevel(respawnConfig.respawnData().dimension()));
            spawnLoc.setYaw(respawnConfig.respawnData().yaw());
            spawnLoc.setPitch(respawnConfig.respawnData().pitch());
        }

        PlayerSpawnChangeEvent dumbEvent = new PlayerSpawnChangeEvent(
            this.getBukkitEntity(),
            spawnLoc,
            respawnConfig != null && respawnConfig.forced(),
            cause == com.destroystokyo.paper.event.player.PlayerSetSpawnEvent.Cause.PLAYER_RESPAWN
                ? org.bukkit.event.player.PlayerSpawnChangeEvent.Cause.RESET
                : org.bukkit.event.player.PlayerSpawnChangeEvent.Cause.valueOf(cause.name())
        );
        dumbEvent.callEvent();
        PlayerSetSpawnEvent event = new PlayerSetSpawnEvent(
            this.getBukkitEntity(),
            cause,
            dumbEvent.getNewSpawn(),
            dumbEvent.isForced(),
            actuallyDisplayInChat,
            actuallyDisplayInChat ? PaperAdventure.asAdventure(SPAWN_SET_MESSAGE) : null
        );
        event.setCancelled(dumbEvent.isCancelled());
        if (!event.callEvent()) {
            return false;
        } else {
            if (event.getLocation() != null) {
                respawnConfig = new ServerPlayer.RespawnConfig(
                    RespawnData.of(
                        ((CraftWorld)event.getLocation().getWorld()).getHandle().dimension(),
                        CraftLocation.toBlockPosition(event.getLocation()),
                        event.getLocation().getYaw(),
                        event.getLocation().getPitch()
                    ),
                    event.isForced()
                );
                if (event.willNotifyPlayer() && event.getNotification() != null) {
                    this.sendSystemMessage(PaperAdventure.asVanilla(event.getNotification()));
                }
            }

            this.respawnConfig = respawnConfig;
            return true;
        }
    }

    public SectionPos getLastSectionPos() {
        return this.lastSectionPos;
    }

    public void setLastSectionPos(SectionPos sectionPos) {
        this.lastSectionPos = sectionPos;
    }

    public ChunkTrackingView getChunkTrackingView() {
        return this.chunkTrackingView;
    }

    public void setChunkTrackingView(ChunkTrackingView chunkTrackingView) {
        this.chunkTrackingView = chunkTrackingView;
    }

    public ItemEntity drop(
        net.minecraft.world.item.ItemStack droppedItem, boolean dropAround, boolean traceItem, boolean callEvent, @Nullable Consumer<Item> entityOperation
    ) {
        ItemEntity itemEntity = super.drop(droppedItem, dropAround, traceItem, callEvent, entityOperation);
        net.minecraft.world.item.ItemStack itemStack = itemEntity != null ? itemEntity.getItem() : net.minecraft.world.item.ItemStack.EMPTY;
        if (traceItem && !itemStack.isEmpty()) {
            this.awardStat(Stats.ITEM_DROPPED.get(itemStack.getItem()), itemStack.getCount());
            this.awardStat(Stats.DROP);
        }

        if (itemStack.is(Items.FILLED_MAP)) {
            MapItemSavedData mapData = MapItem.getSavedData(itemStack, this.level());
            if (mapData != null) {
                mapData.tickCarriedBy(this, itemStack);
            }
        }

        return itemEntity;
    }

    public TextFilter getTextFilter() {
        return this.textFilter;
    }

    public void setServerLevel(ServerLevel level) {
        this.setLevel(level);
        this.gameMode.setLevel(level);
    }

    private static @Nullable GameType readPlayerMode(ValueInput input, String key) {
        return (GameType)input.read(key, GameType.LEGACY_ID_CODEC).orElse(null);
    }

    private GameType calculateGameModeForNewPlayer(@Nullable GameType gameType) {
        GameType forcedGameType = this.server.getForcedGameType();
        if (forcedGameType != null) {
            return forcedGameType;
        } else {
            return gameType != null ? gameType : this.server.getDefaultGameType();
        }
    }

    private void storeGameTypes(ValueOutput output) {
        output.store("playerGameType", GameType.LEGACY_ID_CODEC, this.gameMode.getGameModeForPlayer());
        GameType previousGameModeForPlayer = this.gameMode.getPreviousGameModeForPlayer();
        output.storeNullable("previousPlayerGameType", GameType.LEGACY_ID_CODEC, previousGameModeForPlayer);
    }

    @Override
    public boolean isTextFilteringEnabled() {
        return this.textFilteringEnabled;
    }

    public boolean shouldFilterMessageTo(ServerPlayer player) {
        return player != this && (this.textFilteringEnabled || player.textFilteringEnabled);
    }

    public boolean mayInteract(ServerLevel level, BlockPos pos) {
        return super.mayInteract(level, pos) && level.mayInteract(this, pos);
    }

    protected void updateUsingItem(net.minecraft.world.item.ItemStack usingItem) {
        CriteriaTriggers.USING_ITEM.trigger(this, usingItem);
        super.updateUsingItem(usingItem);
    }

    public boolean drop(boolean dropStack) {
        Inventory inventory = this.getInventory();
        net.minecraft.world.item.ItemStack itemStack = inventory.removeFromSelected(dropStack);
        super.containerMenu
            .findSlot(inventory, inventory.getSelectedSlot())
            .ifPresent(slot -> super.containerMenu.setRemoteSlot(slot, inventory.getSelectedItem()));
        if (super.useItem.isEmpty()) {
            this.stopUsingItem();
        }

        return this.drop(itemStack, false, true) != null;
    }

    public void handleExtraItemsCreatedOnUse(net.minecraft.world.item.ItemStack stack) {
        if (!this.getInventory().add(stack)) {
            this.drop(stack, false);
        }
    }

    public boolean allowsListing() {
        return this.allowsListing;
    }

    @Override
    public Optional<WardenSpawnTracker> getWardenSpawnTracker() {
        return Optional.of(this.wardenSpawnTracker);
    }

    public void setSpawnExtraParticlesOnFall(boolean spawnExtraParticlesOnFall) {
        this.spawnExtraParticlesOnFall = spawnExtraParticlesOnFall;
    }

    public void onItemPickup(ItemEntity itemEntity) {
        super.onItemPickup(itemEntity);
        Entity owner = itemEntity.getOwner();
        if (owner != null) {
            CriteriaTriggers.THROWN_ITEM_PICKED_UP_BY_PLAYER.trigger(this, itemEntity.getItem(), owner);
        }
    }

    public void setChatSession(RemoteChatSession chatSession) {
        this.chatSession = chatSession;
    }

    public @Nullable RemoteChatSession getChatSession() {
        return this.chatSession != null && this.chatSession.hasExpired() ? null : this.chatSession;
    }

    public void indicateDamage(double xDistance, double zDistance) {
        super.hurtDir = (float)(Mth.atan2(zDistance, xDistance) * 180.0 / (float) Math.PI - this.getYRot());
        this.connection.send(new ClientboundHurtAnimationPacket(this));
    }

    public boolean startRiding(Entity entity, boolean force, boolean triggerEvents) {
        if (super.startRiding(entity, force, triggerEvents)) {
            entity.positionRider(this);
            this.connection.teleport(new PositionMoveRotation(this.position(), Vec3.ZERO, 0.0F, 0.0F), Relative.ROTATION);
            if (entity instanceof LivingEntity livingEntity) {
                this.server.getPlayerList().sendActiveEffects(livingEntity, this.connection);
            }

            this.connection.send(new ClientboundSetPassengersPacket(entity));
            return true;
        } else {
            return false;
        }
    }

    @Override
    public void removeVehicle(boolean suppressCancellation) {
        Entity vehicle = this.getVehicle();
        super.removeVehicle(suppressCancellation);
        if (vehicle instanceof LivingEntity livingEntity) {
            for (MobEffectInstance mobEffectInstance : livingEntity.getActiveEffects()) {
                this.connection.send(new ClientboundRemoveMobEffectPacket(vehicle.getId(), mobEffectInstance.getEffect()));
            }
        }

        if (vehicle != null) {
            this.connection.send(new ClientboundSetPassengersPacket(vehicle));
        }
    }

    public CommonPlayerSpawnInfo createCommonSpawnInfo(ServerLevel level) {
        return new CommonPlayerSpawnInfo(
            level.dimensionTypeRegistration(),
            level.dimension(),
            BiomeManager.obfuscateSeed(level.getSeed()),
            this.gameMode.getGameModeForPlayer(),
            this.gameMode.getPreviousGameModeForPlayer(),
            level.isDebug(),
            level.isFlat(),
            this.getLastDeathLocation(),
            this.getPortalCooldown(),
            level.getSeaLevel()
        );
    }

    public void setRaidOmenPosition(BlockPos raidOmenPosition) {
        this.raidOmenPosition = raidOmenPosition;
    }

    public void clearRaidOmenPosition() {
        this.raidOmenPosition = null;
    }

    public @Nullable BlockPos getRaidOmenPosition() {
        return this.raidOmenPosition;
    }

    public Vec3 getKnownMovement() {
        Entity vehicle = this.getVehicle();
        return vehicle != null && vehicle.getControllingPassenger() != this ? vehicle.getKnownMovement() : this.lastKnownClientMovement;
    }

    public Vec3 getKnownSpeed() {
        Entity vehicle = this.getVehicle();
        return vehicle != null && vehicle.getControllingPassenger() != this ? vehicle.getKnownSpeed() : this.lastKnownClientMovement;
    }

    public void setKnownMovement(Vec3 knownMovement) {
        this.lastKnownClientMovement = knownMovement;
    }

    @Override
    protected float getEnchantedDamage(Entity entity, float damage, DamageSource damageSource) {
        return EnchantmentHelper.modifyDamage(this.level(), this.getWeaponItem(), entity, damageSource, damage);
    }

    public void onEquippedItemBroken(net.minecraft.world.item.Item item, EquipmentSlot slot) {
        super.onEquippedItemBroken(item, slot);
        this.awardStat(Stats.ITEM_BROKEN.get(item));
    }

    public Input getLastClientInput() {
        return this.lastClientInput;
    }

    public void setLastClientInput(Input lastClientInput) {
        this.lastClientInput = lastClientInput;
    }

    public Vec3 getLastClientMoveIntent() {
        float f = this.lastClientInput.left() == this.lastClientInput.right() ? 0.0F : (this.lastClientInput.left() ? 1.0F : -1.0F);
        float f1 = this.lastClientInput.forward() == this.lastClientInput.backward() ? 0.0F : (this.lastClientInput.forward() ? 1.0F : -1.0F);
        return getInputVector(new Vec3(f, 0.0, f1), 1.0F, this.getYRot());
    }

    public void registerEnderPearl(ThrownEnderpearl enderPearl) {
        this.enderPearls.add(enderPearl);
    }

    public void deregisterEnderPearl(ThrownEnderpearl enderPearl) {
        this.enderPearls.remove(enderPearl);
    }

    public Set<ThrownEnderpearl> getEnderPearls() {
        return this.enderPearls;
    }

    public CompoundTag getShoulderEntityLeft() {
        return this.shoulderEntityLeft;
    }

    public void setShoulderEntityLeft(CompoundTag tag) {
        this.shoulderEntityLeft = tag;
        this.setShoulderParrotLeft(extractParrotVariant(tag));
    }

    public CompoundTag getShoulderEntityRight() {
        return this.shoulderEntityRight;
    }

    public void setShoulderEntityRight(CompoundTag tag) {
        this.shoulderEntityRight = tag;
        this.setShoulderParrotRight(extractParrotVariant(tag));
    }

    public long registerAndUpdateEnderPearlTicket(ThrownEnderpearl enderPearl) {
        if (enderPearl.level() instanceof ServerLevel serverLevel) {
            ChunkPos chunkPos = enderPearl.chunkPosition();
            this.registerEnderPearl(enderPearl);
            serverLevel.resetEmptyTime();
            return placeEnderPearlTicket(serverLevel, chunkPos) - 1L;
        } else {
            return 0L;
        }
    }

    public static long placeEnderPearlTicket(ServerLevel level, ChunkPos pos) {
        if (!level.paperConfig().misc.legacyEnderPearlBehavior) {
            level.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, pos, 2);
        }

        return TicketType.ENDER_PEARL.timeout();
    }

    public void requestDebugSubscriptions(Set<DebugSubscription<?>> subscriptions) {
        this.requestedDebugSubscriptions = Set.copyOf(subscriptions);
    }

    public Set<DebugSubscription<?>> debugSubscriptions() {
        return !this.server.debugSubscribers().hasRequiredPermissions(this) ? Set.of() : this.requestedDebugSubscriptions;
    }

    public long getPlayerTime() {
        return this.relativeTime
            ? this.level().getDayTime() + this.timeOffset
            : this.level().getDayTime() - this.level().getDayTime() % 24000L + this.timeOffset;
    }

    public void setPlayerWeather(WeatherType type, boolean plugin) {
        if (plugin || this.weatherType == null) {
            if (plugin) {
                this.weatherType = type;
            }

            if (type == WeatherType.DOWNFALL) {
                this.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.STOP_RAINING, 0.0F));
            } else {
                this.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.START_RAINING, 0.0F));
            }
        }
    }

    public void updateWeather(float oldRain, float newRain, float oldThunder, float newThunder) {
        if (this.weatherType == null) {
            if (oldRain != newRain) {
                this.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, newRain));
            }
        } else if (this.pluginRainPositionPrevious != this.pluginRainPosition) {
            this.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, this.pluginRainPosition));
        }

        if (oldThunder != newThunder) {
            if (this.weatherType != WeatherType.DOWNFALL && this.weatherType != null) {
                this.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, 0.0F));
            } else {
                this.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, newThunder));
            }
        }
    }

    public void tickWeather() {
        if (this.weatherType != null) {
            this.pluginRainPositionPrevious = this.pluginRainPosition;
            if (this.weatherType == WeatherType.DOWNFALL) {
                this.pluginRainPosition += 0.01F;
            } else {
                this.pluginRainPosition -= 0.01F;
            }

            this.pluginRainPosition = Mth.clamp(this.pluginRainPosition, 0.0F, 1.0F);
        }
    }

    public void resetPlayerWeather() {
        this.weatherType = null;
        this.setPlayerWeather(this.level().getLevelData().isRaining() ? WeatherType.DOWNFALL : WeatherType.CLEAR, false);
    }

    public String toString() {
        return super.toString() + "(" + this.getScoreboardName() + " at " + this.getX() + "," + this.getY() + "," + this.getZ() + ")";
    }

    @Override
    public boolean isImmobile() {
        return super.isImmobile() || this.connection != null && this.connection.isDisconnected();
    }

    public void reset() {
        float exp = 0.0F;
        if (this.keepLevel) {
            exp = super.experienceProgress;
            this.newTotalExp = super.totalExperience;
            this.newLevel = super.experienceLevel;
        }

        this.setHealth(this.getMaxHealth());
        this.stopUsingItem();
        this.setAirSupply(this.getMaxAirSupply());
        this.setRemainingFireTicks(0);
        super.fallDistance = 0.0;
        super.foodData = new FoodData();
        super.experienceLevel = this.newLevel;
        super.totalExperience = this.newTotalExp;
        super.experienceProgress = 0.0F;
        super.deathTime = 0;
        this.setStingerCount(0);
        super.removeStingerTime = 0;
        this.setArrowCount(0, true);
        super.removeArrowTime = 0;
        this.removeAllEffects(org.bukkit.event.entity.EntityPotionEffectEvent.Cause.DEATH);
        super.effectsDirty = true;
        super.containerMenu = super.inventoryMenu;
        super.lastHurtByPlayer = null;
        super.lastHurtByMob = null;
        super.combatTracker = new CombatTracker(this);
        this.lastSentExp = -1;
        if (this.keepLevel) {
            super.experienceProgress = exp;
        } else {
            this.giveExperiencePoints(this.newExp);
        }

        this.keepLevel = false;
        this.setDeltaMovement(0.0, 0.0, 0.0);
        super.skipDropExperience = false;
    }

    public CraftPlayer getBukkitEntity() {
        return (CraftPlayer)super.getBukkitEntity();
    }

    public record RespawnConfig(RespawnData respawnData, boolean forced) {
        public static final Codec<ServerPlayer.RespawnConfig> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                    RespawnData.MAP_CODEC.forGetter(ServerPlayer.RespawnConfig::respawnData),
                    Codec.BOOL.optionalFieldOf("forced", false).forGetter(ServerPlayer.RespawnConfig::forced)
                )
                .apply(instance, ServerPlayer.RespawnConfig::new)
        );

        static ResourceKey<Level> getDimensionOrDefault(ServerPlayer.@Nullable RespawnConfig respawnConfig) {
            return respawnConfig != null ? respawnConfig.respawnData().dimension() : Level.OVERWORLD;
        }

        public boolean isSamePosition(ServerPlayer.@Nullable RespawnConfig respawnConfig) {
            return respawnConfig != null && this.respawnData.globalPos().equals(respawnConfig.respawnData.globalPos());
        }
    }

    public record RespawnPosAngle(Vec3 position, float yaw, float pitch, boolean isBedSpawn, boolean isAnchorSpawn, @Nullable Runnable consumeAnchorCharge) {
        public static ServerPlayer.RespawnPosAngle of(
            Vec3 position, BlockPos towardsPos, float pitch, boolean isBedSpawn, boolean isAnchorSpawn, @Nullable Runnable consumeAnchorCharge
        ) {
            return new ServerPlayer.RespawnPosAngle(position, calculateLookAtYaw(position, towardsPos), pitch, isBedSpawn, isAnchorSpawn, consumeAnchorCharge);
        }

        private static float calculateLookAtYaw(Vec3 position, BlockPos towardsPos) {
            Vec3 vec3 = Vec3.atBottomCenterOf(towardsPos).subtract(position).normalize();
            return (float)Mth.wrapDegrees(Mth.atan2(vec3.z, vec3.x) * 180.0 / (float) Math.PI - 90.0);
        }
    }

    public record RespawnResult(TeleportTransition transition, boolean isBedSpawn, boolean isAnchorSpawn) {
    }

    public record SavedPosition(Optional<ResourceKey<Level>> dimension, Optional<Vec3> position, Optional<Vec2> rotation) {
        public static final MapCodec<ServerPlayer.SavedPosition> MAP_CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    Level.RESOURCE_KEY_CODEC.optionalFieldOf("Dimension").forGetter(ServerPlayer.SavedPosition::dimension),
                    Vec3.CODEC.optionalFieldOf("Pos").forGetter(ServerPlayer.SavedPosition::position),
                    Vec2.CODEC.optionalFieldOf("Rotation").forGetter(ServerPlayer.SavedPosition::rotation)
                )
                .apply(instance, ServerPlayer.SavedPosition::new)
        );
        public static final ServerPlayer.SavedPosition EMPTY = new ServerPlayer.SavedPosition(Optional.empty(), Optional.empty(), Optional.empty());
    }
}
