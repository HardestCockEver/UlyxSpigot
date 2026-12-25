package net.minecraft.server.network;

import ca.spottedleaf.moonrise.patches.collisions.CollisionUtil;
import com.destroystokyo.paper.event.brigadier.AsyncPlayerSendSuggestionsEvent;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import com.destroystokyo.paper.event.player.PlayerRecipeBookClickEvent;
import com.destroystokyo.paper.event.server.AsyncTabCompleteEvent;
import com.destroystokyo.paper.event.server.AsyncTabCompleteEvent.Completion;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.Lists;
import com.google.common.primitives.Floats;
import com.google.common.primitives.Ints;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import gg.pufferfish.pufferfish.PufferfishConfig;
import io.papermc.paper.adventure.ChatProcessor;
import io.papermc.paper.adventure.PaperAdventure;
import io.papermc.paper.annotation.DoNotUse;
import io.papermc.paper.brigadier.TagParseCommandSyntaxException;
import io.papermc.paper.configuration.GlobalConfiguration;
import io.papermc.paper.configuration.type.number.IntOr.Disabled;
import io.papermc.paper.connection.DisconnectionReason;
import io.papermc.paper.connection.PaperPlayerGameConnection;
import io.papermc.paper.connection.PlayerCommonConnection;
import io.papermc.paper.event.connection.configuration.PlayerConnectionReconfigureEvent;
import io.papermc.paper.event.packet.ClientTickEndEvent;
import io.papermc.paper.event.packet.UncheckedSignChangeEvent;
import io.papermc.paper.event.player.CartographyItemEvent;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import io.papermc.paper.event.player.PlayerClientLoadedWorldEvent;
import io.papermc.paper.event.player.PlayerFailMoveEvent;
import io.papermc.paper.event.player.PlayerPickBlockEvent;
import io.papermc.paper.event.player.PlayerPickEntityEvent;
import io.papermc.paper.event.player.PlayerPickItemEvent;
import io.papermc.paper.event.player.PlayerFailMoveEvent.FailReason;
import io.papermc.paper.util.MCUtil;
import io.papermc.paper.util.TraceUtil;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.translation.Translator;
import net.minecraft.ChatFormatting;
import net.minecraft.DefaultUncaughtExceptionHandlerWithName;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.commands.CommandSigningContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSigningContext.SignedArguments;
import net.minecraft.commands.arguments.ArgumentSignatures.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Holder.Reference;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.HashedStack;
import net.minecraft.network.TickablePacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.LastSeenMessages;
import net.minecraft.network.chat.LastSeenMessagesValidator;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.network.chat.MessageSignatureCache;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.chat.RemoteChatSession;
import net.minecraft.network.chat.SignableCommand;
import net.minecraft.network.chat.SignedMessageBody;
import net.minecraft.network.chat.ChatType.Bound;
import net.minecraft.network.chat.LastSeenMessages.Update;
import net.minecraft.network.chat.LastSeenMessagesValidator.ValidationException;
import net.minecraft.network.chat.RemoteChatSession.Data;
import net.minecraft.network.chat.SignableCommand.Argument;
import net.minecraft.network.chat.SignedMessageChain.DecodeException;
import net.minecraft.network.chat.SignedMessageChain.Decoder;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.common.ServerboundClientInformationPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
import net.minecraft.network.protocol.game.ClientboundBlockChangedAckPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundCommandSuggestionsPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundDisguisedChatPacket;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ClientboundPlaceGhostRecipePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerChatPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetCursorItemPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityLinkPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.network.protocol.game.ClientboundStartConfigurationPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ClientboundTagQueryPacket;
import net.minecraft.network.protocol.game.ClientboundTestInstanceBlockStatus;
import net.minecraft.network.protocol.game.ServerGamePacketListener;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundBlockEntityTagQueryPacket;
import net.minecraft.network.protocol.game.ServerboundChangeDifficultyPacket;
import net.minecraft.network.protocol.game.ServerboundChangeGameModePacket;
import net.minecraft.network.protocol.game.ServerboundChatAckPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket;
import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.network.protocol.game.ServerboundChatSessionUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundChunkBatchReceivedPacket;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket;
import net.minecraft.network.protocol.game.ServerboundConfigurationAcknowledgedPacket;
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundContainerSlotStateChangedPacket;
import net.minecraft.network.protocol.game.ServerboundDebugSubscriptionRequestPacket;
import net.minecraft.network.protocol.game.ServerboundEditBookPacket;
import net.minecraft.network.protocol.game.ServerboundEntityTagQueryPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundJigsawGeneratePacket;
import net.minecraft.network.protocol.game.ServerboundLockDifficultyPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ServerboundPaddleBoatPacket;
import net.minecraft.network.protocol.game.ServerboundPickItemFromBlockPacket;
import net.minecraft.network.protocol.game.ServerboundPickItemFromEntityPacket;
import net.minecraft.network.protocol.game.ServerboundPlaceRecipePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerAbilitiesPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.network.protocol.game.ServerboundRecipeBookChangeSettingsPacket;
import net.minecraft.network.protocol.game.ServerboundRecipeBookSeenRecipePacket;
import net.minecraft.network.protocol.game.ServerboundRenameItemPacket;
import net.minecraft.network.protocol.game.ServerboundSeenAdvancementsPacket;
import net.minecraft.network.protocol.game.ServerboundSelectBundleItemPacket;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.network.protocol.game.ServerboundSetBeaconPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSetCommandBlockPacket;
import net.minecraft.network.protocol.game.ServerboundSetCommandMinecartPacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.network.protocol.game.ServerboundSetJigsawBlockPacket;
import net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket;
import net.minecraft.network.protocol.game.ServerboundSetTestBlockPacket;
import net.minecraft.network.protocol.game.ServerboundSignUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundTeleportToEntityPacket;
import net.minecraft.network.protocol.game.ServerboundTestInstanceBlockActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.network.protocol.game.GameProtocols.Context;
import net.minecraft.network.protocol.game.ServerboundInteractPacket.Handler;
import net.minecraft.network.protocol.game.ServerboundSeenAdvancementsPacket.Action;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.commands.GameModeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.FutureChain;
import net.minecraft.util.Mth;
import net.minecraft.util.SignatureValidator;
import net.minecraft.util.StringUtil;
import net.minecraft.util.TickThrottler;
import net.minecraft.util.Util;
import net.minecraft.util.ProblemReporter.ScopedCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult.Success;
import net.minecraft.world.InteractionResult.SwingSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.animal.Bucketable;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.ProfilePublicKey;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.RecipeBookMenu.PostPlaceAction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager.ServerDisplayInfo;
import net.minecraft.world.level.BaseCommandBlock;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CommandBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.JigsawBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.entity.TestBlockEntity;
import net.minecraft.world.level.block.entity.TestInstanceBlockEntity;
import net.minecraft.world.level.block.entity.CommandBlockEntity.Mode;
import net.minecraft.world.level.block.entity.StructureBlockEntity.UpdateType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.sign.Side;
import org.bukkit.craftbukkit.CraftEquipmentSlot;
import org.bukkit.craftbukkit.CraftInput;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.inventory.CraftItemType;
import org.bukkit.craftbukkit.util.CraftLocation;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;
import org.bukkit.craftbukkit.util.CraftVector;
import org.bukkit.craftbukkit.util.LazyPlayerSet;
import org.bukkit.entity.Player;
import org.bukkit.event.Event.Result;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.SmithItemEvent;
import org.bukkit.event.inventory.TradeSelectEvent;
import org.bukkit.event.inventory.InventoryCloseEvent.Reason;
import org.bukkit.event.inventory.InventoryType.SlotType;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.event.player.PlayerKickEvent.Cause;
import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;
import org.bukkit.event.player.PlayerRespawnEvent.RespawnReason;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.CartographyInventory;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.SmithingInventory;
import org.bukkit.util.RayTraceResult;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.spigotmc.AsyncCatcher;
import org.spigotmc.SpigotConfig;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncInventoryUpdates;
import org.ulyxspigot.ulyxspigot.virtual.UlyxVirtualThreadDispatcher;

public class ServerGamePacketListenerImpl
    extends ServerCommonPacketListenerImpl
    implements Context,
    ServerGamePacketListener,
    ServerPlayerConnection,
    TickablePacketListener {
    static final Logger LOGGER = LogUtils.getLogger();
    private static final int NO_BLOCK_UPDATES_TO_ACK = -1;
    private static final int TRACKED_MESSAGE_DISCONNECT_THRESHOLD = 4096;
    private static final int MAXIMUM_FLYING_TICKS = 80;
    private static final int ATTACK_INDICATOR_TOLERANCE_TICKS = 5;
    public static final int CLIENT_LOADED_TIMEOUT_TIME = 60;
    private static final Component CHAT_VALIDATION_FAILED = Component.translatable("multiplayer.disconnect.chat_validation_failed");
    private static final Component INVALID_COMMAND_SIGNATURE = Component.translatable("chat.disabled.invalid_command_signature").withStyle(ChatFormatting.RED);
    private static final int MAX_COMMAND_SUGGESTIONS = 1000;
    public ServerPlayer player;
    public final PlayerChunkSender chunkSender;
    private int tickCount;
    private int ackBlockChangesUpTo = -1;
    private final TickThrottler chatSpamThrottler = new TickThrottler(20, 200);
    private final TickThrottler tabSpamThrottler = new TickThrottler(
        GlobalConfiguration.get().spamLimiter.tabSpamIncrement, GlobalConfiguration.get().spamLimiter.tabSpamLimit
    );
    private final TickThrottler dropSpamThrottler = new TickThrottler(20, 1480);
    private final TickThrottler recipeSpamPackets = new TickThrottler(
        GlobalConfiguration.get().spamLimiter.recipeSpamIncrement, GlobalConfiguration.get().spamLimiter.recipeSpamLimit
    );
    private double firstGoodX;
    private double firstGoodY;
    private double firstGoodZ;
    private double lastGoodX;
    private double lastGoodY;
    private double lastGoodZ;
    private @Nullable Entity lastVehicle;
    private double vehicleFirstGoodX;
    private double vehicleFirstGoodY;
    private double vehicleFirstGoodZ;
    private double vehicleLastGoodX;
    private double vehicleLastGoodY;
    private double vehicleLastGoodZ;
    private @Nullable Vec3 awaitingPositionFromClient;
    private int awaitingTeleport;
    private int awaitingTeleportTime;
    private boolean clientIsFloating;
    private int aboveGroundTickCount;
    private boolean clientVehicleIsFloating;
    private int aboveGroundVehicleTickCount;
    private int receivedMovePacketCount;
    private int knownMovePacketCount;
    private boolean receivedMovementThisTick;
    private int lastTick = MinecraftServer.currentTick;
    private int allowedPlayerTicks = 1;
    private int lastDropTick = MinecraftServer.currentTick;
    private int lastBookTick = MinecraftServer.currentTick;
    private int dropCount = 0;
    private boolean hasMoved = false;
    private double lastPosX = Double.MAX_VALUE;
    private double lastPosY = Double.MAX_VALUE;
    private double lastPosZ = Double.MAX_VALUE;
    private float lastPitch = Float.MAX_VALUE;
    private float lastYaw = Float.MAX_VALUE;
    private boolean justTeleported = false;
    private int ulyxLastSentSwingTick = Integer.MIN_VALUE;
    private @Nullable RemoteChatSession chatSession;
    private boolean hasLoggedExpiry = false;
    private Decoder signedMessageDecoder;
    private final LastSeenMessagesValidator lastSeenMessages = new LastSeenMessagesValidator(20);
    private int nextChatIndex;
    private final MessageSignatureCache messageSignatureCache = MessageSignatureCache.createDefault();
    private final FutureChain chatMessageChain;
    private boolean waitingForSwitchToConfig;
    private boolean waitingForRespawn;
    private int clientLoadedTimeoutTimer;
    private static final int MAX_SIGN_LINE_LENGTH = Integer.getInteger("Paper.maxSignLength", 80);
    private final ClientTickEndEvent tickEndEvent;
    public final PaperPlayerGameConnection playerGameConnection;
    private static final ExecutorService TAB_COMPLETE_EXECUTOR = Executors.newFixedThreadPool(
        4,
        new ThreadFactoryBuilder()
            .setDaemon(true)
            .setNameFormat("Async Tab Complete Thread - #%d")
            .setUncaughtExceptionHandler(new DefaultUncaughtExceptionHandlerWithName(MinecraftServer.LOGGER))
            .build()
    );
    private int limitedPackets;
    private long lastLimitedPacket = -1L;

    public ServerGamePacketListenerImpl(MinecraftServer server, Connection connection, ServerPlayer player, CommonListenerCookie cookie) {
        super(server, connection, cookie);
        this.restartClientLoadTimerAfterRespawn();
        this.chunkSender = new PlayerChunkSender(connection.isMemoryConnection());
        this.player = player;
        player.connection = this;
        player.getTextFilter().join();
        this.signedMessageDecoder = Decoder.unsigned(player.getUUID(), server::enforceSecureProfile);
        this.chatMessageChain = new FutureChain(server.chatExecutor);
        this.tickEndEvent = new ClientTickEndEvent(player.getBukkitEntity());
        this.playerGameConnection = new PaperPlayerGameConnection(this);
    }

    @Override
    public PlayerCommonConnection getApiConnection() {
        return this.playerGameConnection;
    }

    @Override
    public Audience getAudience() {
        return this.getCraftPlayer();
    }

    public void tick() {
        if (!this.isDisconnected()) {
            if (this.ackBlockChangesUpTo > -1) {
                this.send(new ClientboundBlockChangedAckPacket(this.ackBlockChangesUpTo));
                this.ackBlockChangesUpTo = -1;
            }

            if (super.server.isPaused() || !this.tickPlayer()) {
                this.keepConnectionAlive();
                this.chatSpamThrottler.tick();
                this.dropSpamThrottler.tick();
                this.tabSpamThrottler.tick();
                this.recipeSpamPackets.tick();
                if (this.player.getLastActionTime() > 0L
                    && super.server.playerIdleTimeout() > 0
                    && Util.getMillis() - this.player.getLastActionTime() > TimeUnit.MINUTES.toMillis(super.server.playerIdleTimeout())
                    && !this.player.wonGame) {
                    this.disconnect(Component.translatable("multiplayer.disconnect.idling"), Cause.IDLING);
                }
            }
        }
    }

    private boolean tickPlayer() {
        this.resetPosition();
        this.player.xo = this.player.getX();
        this.player.yo = this.player.getY();
        this.player.zo = this.player.getZ();
        this.player.doTick();
        this.player.absSnapTo(this.firstGoodX, this.firstGoodY, this.firstGoodZ, this.player.getYRot(), this.player.getXRot());
        this.tickCount++;
        this.knownMovePacketCount = this.receivedMovePacketCount;
        if (this.clientIsFloating && !this.player.isSleeping() && !this.player.isPassenger() && !this.player.isDeadOrDying()) {
            if (++this.aboveGroundTickCount > this.getMaximumFlyingTicks(this.player)) {
                this.disconnect(GlobalConfiguration.get().messages.kick.flyingPlayer, Cause.FLYING_PLAYER);
                return true;
            }
        } else {
            this.clientIsFloating = false;
            this.aboveGroundTickCount = 0;
        }

        this.lastVehicle = this.player.getRootVehicle();
        if (this.lastVehicle != this.player && this.lastVehicle.getControllingPassenger() == this.player) {
            this.vehicleFirstGoodX = this.lastVehicle.getX();
            this.vehicleFirstGoodY = this.lastVehicle.getY();
            this.vehicleFirstGoodZ = this.lastVehicle.getZ();
            this.vehicleLastGoodX = this.lastVehicle.getX();
            this.vehicleLastGoodY = this.lastVehicle.getY();
            this.vehicleLastGoodZ = this.lastVehicle.getZ();
            if (this.clientVehicleIsFloating && this.lastVehicle.getControllingPassenger() == this.player) {
                if (++this.aboveGroundVehicleTickCount > this.getMaximumFlyingTicks(this.lastVehicle)) {
                    this.disconnect(GlobalConfiguration.get().messages.kick.flyingVehicle, Cause.FLYING_VEHICLE);
                    return true;
                }
            } else {
                this.clientVehicleIsFloating = false;
                this.aboveGroundVehicleTickCount = 0;
            }
        } else {
            this.lastVehicle = null;
            this.clientVehicleIsFloating = false;
            this.aboveGroundVehicleTickCount = 0;
        }

        if (!this.hasLoggedExpiry && this.chatSession != null && this.chatSession.profilePublicKey().data().hasExpired()) {
            LOGGER.info("Player profile key for {} has expired!", this.player.getPlainTextName());
            this.hasLoggedExpiry = true;
        }

        return false;
    }

    private int getMaximumFlyingTicks(Entity entity) {
        double gravity = entity.getGravity();
        if (gravity < 1.0E-5F) {
            return Integer.MAX_VALUE;
        } else {
            double d = 0.08 / gravity;
            return Mth.ceil(80.0 * Math.max(d, 1.0));
        }
    }

    public void resetFlyingTicks() {
        this.aboveGroundTickCount = 0;
        this.aboveGroundVehicleTickCount = 0;
    }

    public void resetPosition() {
        this.firstGoodX = this.player.getX();
        this.firstGoodY = this.player.getY();
        this.firstGoodZ = this.player.getZ();
        this.lastGoodX = this.player.getX();
        this.lastGoodY = this.player.getY();
        this.lastGoodZ = this.player.getZ();
    }

    public boolean isAcceptingMessages() {
        return super.connection.isConnected() && !this.waitingForSwitchToConfig;
    }

    public boolean shouldHandleMessage(Packet<?> packet) {
        return super.shouldHandleMessage(packet)
            || this.waitingForSwitchToConfig && super.connection.isConnected() && packet instanceof ServerboundConfigurationAcknowledgedPacket;
    }

    @Override
    protected GameProfile playerProfile() {
        return this.player.getGameProfile();
    }

    private <T, R> CompletableFuture<R> filterTextPacket(T message, BiFunction<TextFilter, T, CompletableFuture<R>> processor) {
        return processor.apply(this.player.getTextFilter(), message).thenApply(result -> {
            if (!this.isAcceptingMessages()) {
                LOGGER.debug("Ignoring packet due to disconnection");
                throw new CancellationException("disconnected");
            } else {
                return (R)result;
            }
        });
    }

    private CompletableFuture<FilteredText> filterTextPacket(String text) {
        return this.filterTextPacket(text, TextFilter::processStreamMessage);
    }

    private CompletableFuture<List<FilteredText>> filterTextPacket(List<String> texts) {
        return this.filterTextPacket(texts, TextFilter::processMessageBundle);
    }

    public void handlePlayerInput(ServerboundPlayerInputPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (!packet.input().equals(this.player.getLastClientInput())) {
            PlayerInputEvent event = new PlayerInputEvent(this.player.getBukkitEntity(), new CraftInput(packet.input()));
            super.cserver.getPluginManager().callEvent(event);
        }

        Input lastInput = this.player.getLastClientInput();
        if (lastInput.shift() != packet.input().shift()) {
            PlayerToggleSneakEvent event = new PlayerToggleSneakEvent(this.getCraftPlayer(), packet.input().shift());
            super.cserver.getPluginManager().callEvent(event);
            if (!event.isCancelled() && this.hasClientLoaded()) {
                this.player.setShiftKeyDown(packet.input().shift());
            }
        }

        this.player.setLastClientInput(packet.input());
        if (this.hasClientLoaded()) {
            this.player.resetLastActionTime();
        }

        if (packet.input().shift() && this.player.level().paperConfig().entities.behavior.parrotsAreUnaffectedByPlayerMovement) {
            this.player.removeEntitiesOnShoulder();
        }
    }

    private static boolean containsInvalidValues(double x, double y, double z, float yRot, float xRot) {
        return Double.isNaN(x) || Double.isNaN(y) || Double.isNaN(z) || !Floats.isFinite(xRot) || !Floats.isFinite(yRot);
    }

    private static double clampHorizontal(double value) {
        return Mth.clamp(value, -3.0E7, 3.0E7);
    }

    private static double clampVertical(double value) {
        return Mth.clamp(value, -2.0E7, 2.0E7);
    }

    public void handleMoveVehicle(ServerboundMoveVehiclePacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (containsInvalidValues(packet.position().x(), packet.position().y(), packet.position().z(), packet.yRot(), packet.xRot())) {
            this.disconnect(Component.translatable("multiplayer.disconnect.invalid_vehicle_movement"), Cause.INVALID_VEHICLE_MOVEMENT);
        } else if (!this.updateAwaitingTeleport() && this.hasClientLoaded()) {
            Entity rootVehicle = this.player.getRootVehicle();
            if (this.awaitingPositionFromClient != null || this.player.isImmobile() || rootVehicle.isRemoved()) {
                return;
            }

            if (rootVehicle != this.player && rootVehicle.getControllingPassenger() == this.player && rootVehicle == this.lastVehicle) {
                ServerLevel serverLevel = this.player.level();
                double prevX = this.player.getX();
                double prevY = this.player.getY();
                double prevZ = this.player.getZ();
                float prevYaw = this.player.getYRot();
                float prevPitch = this.player.getXRot();
                double x = rootVehicle.getX();
                double y = rootVehicle.getY();
                double z = rootVehicle.getZ();
                double d = clampHorizontal(packet.position().x());
                double d1 = clampVertical(packet.position().y());
                double d2 = clampHorizontal(packet.position().z());
                float f = Mth.wrapDegrees(packet.yRot());
                float f1 = Mth.wrapDegrees(packet.xRot());
                double d3 = d - this.vehicleFirstGoodX;
                double d4 = d1 - this.vehicleFirstGoodY;
                double d5 = d2 - this.vehicleFirstGoodZ;
                double d6 = rootVehicle.getDeltaMovement().lengthSqr();
                double d7 = d3 * d3 + d4 * d4 + d5 * d5;
                double currDeltaX = d - x;
                double currDeltaY = d1 - y;
                double currDeltaZ = d2 - z;
                d7 = Math.max(d7, currDeltaX * currDeltaX + currDeltaY * currDeltaY + currDeltaZ * currDeltaZ - 1.0);
                double otherFieldX = d - this.vehicleLastGoodX;
                double otherFieldY = d1 - this.vehicleLastGoodY;
                double otherFieldZ = d2 - this.vehicleLastGoodZ;
                d7 = Math.max(d7, otherFieldX * otherFieldX + otherFieldY * otherFieldY + otherFieldZ * otherFieldZ - 1.0);
                this.allowedPlayerTicks = (int)(this.allowedPlayerTicks + (System.currentTimeMillis() / 50L - this.lastTick));
                this.allowedPlayerTicks = Math.max(this.allowedPlayerTicks, 1);
                this.lastTick = (int)(System.currentTimeMillis() / 50L);
                this.receivedMovePacketCount++;
                int i = this.receivedMovePacketCount - this.knownMovePacketCount;
                if (i > Math.max(this.allowedPlayerTicks, 5)) {
                    LOGGER.debug(this.player.getScoreboardName() + " is sending move packets too frequently (" + i + " packets since last tick)");
                    i = 1;
                }

                if (d7 > 0.0) {
                    this.allowedPlayerTicks--;
                } else {
                    this.allowedPlayerTicks = 20;
                }

                double speed;
                if (this.player.getAbilities().flying) {
                    speed = this.player.getAbilities().flyingSpeed * 20.0F;
                } else {
                    speed = this.player.getAbilities().walkingSpeed * 10.0F;
                }

                speed *= 2.0;
                if (this.player.level().paperConfig().chunks.preventMovingIntoUnloadedChunks
                    && (
                        !serverLevel.areChunksLoadedForMove(this.player.getBoundingBox().expandTowards(new Vec3(d, d1, d2).subtract(this.player.position())))
                            || !serverLevel.areChunksLoadedForMove(
                                rootVehicle.getBoundingBox().expandTowards(new Vec3(d, d1, d2).subtract(rootVehicle.position()))
                            )
                    )) {
                    super.connection.send(ClientboundMoveVehiclePacket.fromEntity(rootVehicle));
                    return;
                }

                if (d7 - d6 > Math.max(100.0, Mth.square(SpigotConfig.movedTooQuicklyMultiplier * i * speed)) && !this.isSingleplayerOwner()) {
                    LOGGER.warn(
                        "{} (vehicle of {}) moved too quickly! {},{},{}",
                        new Object[]{rootVehicle.getPlainTextName(), this.player.getPlainTextName(), d3, d4, d5}
                    );
                    this.send(ClientboundMoveVehiclePacket.fromEntity(rootVehicle));
                    return;
                }

                AABB boundingBox = rootVehicle.getBoundingBox();
                d3 = d - this.vehicleLastGoodX;
                d4 = d1 - this.vehicleLastGoodY;
                d5 = d2 - this.vehicleLastGoodZ;
                boolean flag = rootVehicle.verticalCollisionBelow;
                if (rootVehicle instanceof LivingEntity livingEntity && livingEntity.onClimbable()) {
                    livingEntity.resetFallDistance();
                }

                rootVehicle.move(MoverType.PLAYER, new Vec3(d3, d4, d5));
                boolean didCollide = d != rootVehicle.getX() || d1 != rootVehicle.getY() || d2 != rootVehicle.getZ();
                d3 = d - rootVehicle.getX();
                d4 = d1 - rootVehicle.getY();
                if (d4 > -0.5 || d4 < 0.5) {
                    d4 = 0.0;
                }

                d5 = d2 - rootVehicle.getZ();
                d7 = d3 * d3 + d4 * d4 + d5 * d5;
                boolean flag1 = false;
                if (d7 > SpigotConfig.movedWronglyThreshold) {
                    flag1 = true;
                    LOGGER.warn(
                        "{} (vehicle of {}) moved wrongly! {}", new Object[]{rootVehicle.getPlainTextName(), this.player.getPlainTextName(), Math.sqrt(d7)}
                    );
                }

                boolean teleportBack = flag1;
                if (!flag1) {
                    AABB newBox = rootVehicle.getBoundingBox();
                    if (didCollide || !boundingBox.equals(newBox)) {
                        teleportBack = this.hasNewCollision(serverLevel, rootVehicle, boundingBox, newBox);
                    }
                }

                if (teleportBack) {
                    rootVehicle.absSnapTo(x, y, z, f, f1);
                    this.send(ClientboundMoveVehiclePacket.fromEntity(rootVehicle));
                    rootVehicle.removeLatestMovementRecording();
                    return;
                }

                rootVehicle.absSnapTo(d, d1, d2, f, f1);
                this.player.absSnapTo(d, d1, d2, this.player.getYRot(), this.player.getXRot());
                Player player = this.getCraftPlayer();
                if (!this.hasMoved) {
                    this.lastPosX = prevX;
                    this.lastPosY = prevY;
                    this.lastPosZ = prevZ;
                    this.lastYaw = prevYaw;
                    this.lastPitch = prevPitch;
                    this.hasMoved = true;
                }

                Location from = new Location(player.getWorld(), this.lastPosX, this.lastPosY, this.lastPosZ, this.lastYaw, this.lastPitch);
                Location to = CraftLocation.toBukkit(packet.position(), player.getWorld(), packet.yRot(), packet.xRot());
                double delta = Mth.square(this.lastPosX - to.getX()) + Mth.square(this.lastPosY - to.getY()) + Mth.square(this.lastPosZ - to.getZ());
                float deltaAngle = Math.abs(this.lastYaw - to.getYaw()) + Math.abs(this.lastPitch - to.getPitch());
                if ((delta > 0.00390625 || deltaAngle > 10.0F) && !this.player.isImmobile()) {
                    this.lastPosX = to.getX();
                    this.lastPosY = to.getY();
                    this.lastPosZ = to.getZ();
                    this.lastYaw = to.getYaw();
                    this.lastPitch = to.getPitch();
                    Location oldTo = to.clone();
                    PlayerMoveEvent event = new PlayerMoveEvent(player, from, to);
                    super.cserver.getPluginManager().callEvent(event);
                    if (event.isCancelled()) {
                        this.internalTeleport(from);
                        return;
                    }

                    if (!oldTo.equals(event.getTo()) && !event.isCancelled()) {
                        this.player.getBukkitEntity().teleport(event.getTo(), TeleportCause.PLUGIN);
                        return;
                    }

                    if (!from.equals(this.getCraftPlayer().getLocation()) && this.justTeleported) {
                        this.justTeleported = false;
                        return;
                    }
                }

                if (!UlyxConfig.isExperimentalReducePlayerChunkSourceUpdates()
                    || this.player.getLastSectionPos().asLong() != SectionPos.asLong(this.player.blockPosition())) {
                    this.player.level().getChunkSource().move(this.player);
                }

                Vec3 vec3 = new Vec3(rootVehicle.getX() - x, rootVehicle.getY() - y, rootVehicle.getZ() - z);
                this.handlePlayerKnownMovement(vec3);
                rootVehicle.setOnGroundWithMovement(packet.onGround(), vec3);
                rootVehicle.doCheckFallDamage(vec3.x, vec3.y, vec3.z, packet.onGround());
                this.player.checkMovementStatistics(vec3.x, vec3.y, vec3.z);
                this.clientVehicleIsFloating = d4 >= -0.03125
                    && !flag
                    && !super.server.allowFlight()
                    && !rootVehicle.isFlyingVehicle()
                    && !rootVehicle.isNoGravity()
                    && this.noBlocksAround(rootVehicle);
                this.vehicleLastGoodX = rootVehicle.getX();
                this.vehicleLastGoodY = rootVehicle.getY();
                this.vehicleLastGoodZ = rootVehicle.getZ();
            }
        }
    }

    private boolean noBlocksAround(Entity entity) {
        AABB box = entity.getBoundingBox().inflate(0.0625).expandTowards(0.0, -0.55, 0.0);
        int minX = Mth.floor(box.minX);
        int minY = Mth.floor(box.minY);
        int minZ = Mth.floor(box.minZ);
        int maxX = Mth.floor(box.maxX);
        int maxY = Mth.floor(box.maxY);
        int maxZ = Mth.floor(box.maxZ);
        Level level = entity.level();
        MutableBlockPos pos = new MutableBlockPos();

        for (int y = minY; y <= maxY; y++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = minX; x <= maxX; x++) {
                    pos.set(x, y, z);
                    BlockState blockState = level.getBlockStateIfLoaded(pos);
                    if (blockState != null && !blockState.isAir()) {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    public void handleAcceptTeleportPacket(ServerboundAcceptTeleportationPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (packet.getId() == this.awaitingTeleport) {
            if (this.awaitingPositionFromClient == null) {
                this.disconnect(Component.translatable("multiplayer.disconnect.invalid_player_movement"), Cause.INVALID_PLAYER_MOVEMENT);
                return;
            }

            this.player
                .absSnapTo(
                    this.awaitingPositionFromClient.x,
                    this.awaitingPositionFromClient.y,
                    this.awaitingPositionFromClient.z,
                    this.player.getYRot(),
                    this.player.getXRot()
                );
            this.lastGoodX = this.awaitingPositionFromClient.x;
            this.lastGoodY = this.awaitingPositionFromClient.y;
            this.lastGoodZ = this.awaitingPositionFromClient.z;
            this.player.hasChangedDimension();
            this.awaitingPositionFromClient = null;
            if (!UlyxConfig.isExperimentalReducePlayerChunkSourceUpdates()
                || this.player.getLastSectionPos().asLong() != SectionPos.asLong(this.player.blockPosition())) {
                this.player.level().getChunkSource().move(this.player);
            }
        }
    }

    public void handleAcceptPlayerLoad(ServerboundPlayerLoadedPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        this.markClientLoaded(false);
    }

    public void handleRecipeBookSeenRecipePacket(ServerboundRecipeBookSeenRecipePacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        ServerDisplayInfo recipeFromDisplay = super.server.getRecipeManager().getRecipeFromDisplay(packet.recipe());
        if (recipeFromDisplay != null) {
            this.player.getRecipeBook().removeHighlight(recipeFromDisplay.parent().id());
        }
    }

    public void handleBundleItemSelectedPacket(ServerboundSelectBundleItemPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        this.player.containerMenu.setSelectedBundleItemIndex(packet.slotId(), packet.selectedItemIndex());
    }

    public void handleRecipeBookChangeSettingsPacket(ServerboundRecipeBookChangeSettingsPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        CraftEventFactory.callRecipeBookSettingsEvent(this.player, packet.getBookType(), packet.isOpen(), packet.isFiltering());
        this.player.getRecipeBook().setBookSetting(packet.getBookType(), packet.isOpen(), packet.isFiltering());
    }

    public void handleSeenAdvancements(ServerboundSeenAdvancementsPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (packet.getAction() == Action.OPENED_TAB) {
            Identifier identifier = Objects.requireNonNull(packet.getTab());
            AdvancementHolder advancementHolder = super.server.getAdvancements().get(identifier);
            if (advancementHolder != null) {
                this.player.getAdvancements().setSelectedTab(advancementHolder);
            }
        }
    }

    public void handleCustomCommandSuggestions(ServerboundCommandSuggestionPacket packet) {
        if (!this.tabSpamThrottler.isIncrementAndUnderThreshold()
            && !super.server.getPlayerList().isOp(this.player.nameAndId())
            && !super.server.isSingleplayerOwner(this.player.nameAndId())) {
            this.disconnectAsync(Component.translatable("disconnect.spam"), Cause.SPAM);
        } else if (SpigotConfig.tabComplete >= 0) {
            int index;
            if (packet.getCommand().length() <= 64 || (index = packet.getCommand().indexOf(32)) != -1 && index < 64) {
                (UlyxConfig.isPerformanceVirtualThreadsEnabled() && UlyxConfig.isPerformanceVirtualThreadsTabCompleting()
                        ? UlyxVirtualThreadDispatcher.tabCompletingExecutor()
                        : TAB_COMPLETE_EXECUTOR)
                    .execute(() -> this.handleCustomCommandSuggestions0(packet));
            } else {
                this.disconnectAsync(Component.translatable("disconnect.spam"), Cause.SPAM);
            }
        }
    }

    private void handleCustomCommandSuggestions0(ServerboundCommandSuggestionPacket packet) {
        StringReader stringReader = new StringReader(packet.getCommand());
        if (stringReader.canRead() && stringReader.peek() == '/') {
            stringReader.skip();
        }

        AsyncTabCompleteEvent event = new AsyncTabCompleteEvent(this.getCraftPlayer(), packet.getCommand(), true, null);
        event.callEvent();
        List<Completion> completions = (List<Completion>)(event.isCancelled() ? ImmutableList.of() : event.completions());
        if (!event.isHandled()) {
            if (event.isCancelled()) {
                return;
            }

            super.server.scheduleOnMain(() -> this.sendServerSuggestions(packet, stringReader));
        } else if (!completions.isEmpty()) {
            SuggestionsBuilder builder0 = new SuggestionsBuilder(packet.getCommand(), stringReader.getTotalLength());
            SuggestionsBuilder builder = builder0.createOffset(builder0.getInput().lastIndexOf(32) + 1);

            for (Completion completion : completions) {
                Integer intSuggestion = Ints.tryParse(completion.suggestion());
                if (intSuggestion != null) {
                    builder.suggest(intSuggestion, PaperAdventure.asVanilla(completion.tooltip()));
                } else {
                    builder.suggest(completion.suggestion(), PaperAdventure.asVanilla(completion.tooltip()));
                }
            }

            Suggestions suggestions = (Suggestions)builder.buildFuture().join();
            AsyncPlayerSendSuggestionsEvent suggestEvent = new AsyncPlayerSendSuggestionsEvent(this.getCraftPlayer(), suggestions, packet.getCommand());
            suggestEvent.setCancelled(suggestions.isEmpty());
            if (suggestEvent.callEvent()) {
                super.connection.send(new ClientboundCommandSuggestionsPacket(packet.getId(), limitTo(suggestEvent.getSuggestions(), 1000)));
            }
        }
    }

    private static Suggestions limitTo(Suggestions suggestions, int size) {
        return suggestions.getList().size() <= size ? suggestions : new Suggestions(suggestions.getRange(), suggestions.getList().subList(0, size));
    }

    private void sendServerSuggestions(ServerboundCommandSuggestionPacket packet, StringReader stringReader) {
        ParseResults<CommandSourceStack> parseResults = super.server.getCommands().getDispatcher().parse(stringReader, this.player.createCommandSourceStack());
        if (!parseResults.getExceptions().isEmpty()
            && parseResults.getExceptions().values().stream().anyMatch(e -> e instanceof TagParseCommandSyntaxException)) {
            this.disconnect(Component.translatable("disconnect.spam"), Cause.SPAM);
        } else {
            super.server.getCommands().getDispatcher().getCompletionSuggestions(parseResults).thenAccept(suggestions -> {
                if (!SpigotConfig.sendNamespaced && suggestions.getRange().getStart() <= 1) {
                    suggestions.getList().removeIf(suggestion -> suggestion.getText().contains(":"));
                }

                AsyncPlayerSendSuggestionsEvent suggestEvent = new AsyncPlayerSendSuggestionsEvent(this.getCraftPlayer(), suggestions, packet.getCommand());
                suggestEvent.setCancelled(suggestions.isEmpty());
                if (suggestEvent.callEvent()) {
                    this.send(new ClientboundCommandSuggestionsPacket(packet.getId(), limitTo(suggestEvent.getSuggestions(), 1000)));
                }
            });
        }
    }

    public void handleSetCommandBlock(ServerboundSetCommandBlockPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.player.canUseGameMasterBlocks() || this.player.isCreative() && this.player.getBukkitEntity().hasPermission("minecraft.commandblock")) {
            BaseCommandBlock baseCommandBlock = null;
            CommandBlockEntity commandBlockEntity = null;
            BlockPos pos = packet.getPos();
            BlockEntity blockEntity = this.player.level().getBlockEntity(pos);
            if (blockEntity instanceof CommandBlockEntity commandBlockEntity1) {
                commandBlockEntity = commandBlockEntity1;
                baseCommandBlock = commandBlockEntity1.getCommandBlock();
            }

            String command = packet.getCommand();
            boolean isTrackOutput = packet.isTrackOutput();
            if (baseCommandBlock != null) {
                Mode mode = commandBlockEntity.getMode();
                BlockState blockState = this.player.level().getBlockState(pos);
                Direction direction = (Direction)blockState.getValue(CommandBlock.FACING);

                BlockState blockState1 = switch (packet.getMode()) {
                    case SEQUENCE -> Blocks.CHAIN_COMMAND_BLOCK.defaultBlockState();
                    case AUTO -> Blocks.REPEATING_COMMAND_BLOCK.defaultBlockState();
                    default -> Blocks.COMMAND_BLOCK.defaultBlockState();
                };
                BlockState blockState2 = (BlockState)((BlockState)blockState1.setValue(CommandBlock.FACING, direction))
                    .setValue(CommandBlock.CONDITIONAL, packet.isConditional());
                if (blockState2 != blockState) {
                    this.player.level().setBlock(pos, blockState2, 2);
                    blockEntity.setBlockState(blockState2);
                    this.player.level().getChunkAt(pos).setBlockEntity(blockEntity);
                }

                baseCommandBlock.setCommand(command);
                baseCommandBlock.setTrackOutput(isTrackOutput);
                if (!isTrackOutput) {
                    baseCommandBlock.setLastOutput(null);
                }

                commandBlockEntity.setAutomatic(packet.isAutomatic());
                if (mode != packet.getMode()) {
                    commandBlockEntity.onModeSwitch();
                }

                if (this.player.level().isCommandBlockEnabled()) {
                    baseCommandBlock.onUpdated(this.player.level());
                }

                if (!StringUtil.isNullOrEmpty(command)) {
                    this.player
                        .sendSystemMessage(
                            Component.translatable(
                                this.player.level().isCommandBlockEnabled() ? "advMode.setCommand.success" : "advMode.setCommand.disabled",
                                new Object[]{command}
                            )
                        );
                }
            }
        } else {
            this.player.sendSystemMessage(Component.translatable("advMode.notAllowed"));
        }
    }

    public void handleSetCommandMinecart(ServerboundSetCommandMinecartPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.player.canUseGameMasterBlocks() || this.player.isCreative() && this.player.getBukkitEntity().hasPermission("minecraft.commandblock")) {
            BaseCommandBlock commandBlock = packet.getCommandBlock(this.player.level());
            if (commandBlock != null) {
                String command = packet.getCommand();
                commandBlock.setCommand(command);
                commandBlock.setTrackOutput(packet.isTrackOutput());
                if (!packet.isTrackOutput()) {
                    commandBlock.setLastOutput(null);
                }

                boolean isCommandBlockEnabled = this.player.level().isCommandBlockEnabled();
                if (isCommandBlockEnabled) {
                    commandBlock.onUpdated(this.player.level());
                }

                if (!StringUtil.isNullOrEmpty(command)) {
                    this.player
                        .sendSystemMessage(
                            Component.translatable(isCommandBlockEnabled ? "advMode.setCommand.success" : "advMode.setCommand.disabled", new Object[]{command})
                        );
                }
            }
        } else {
            this.player.sendSystemMessage(Component.translatable("advMode.notAllowed"));
        }
    }

    public void handlePickItemFromBlock(ServerboundPickItemFromBlockPacket packet) {
        ServerLevel serverLevel = this.player.level();
        PacketUtils.ensureRunningOnSameThread(packet, this, serverLevel);
        BlockPos blockPos = packet.pos();
        if (this.player.isWithinBlockInteractionRange(blockPos, 1.0) && serverLevel.isLoaded(blockPos)) {
            BlockState blockState = serverLevel.getBlockState(blockPos);
            boolean flag = this.player.hasInfiniteMaterials() && packet.includeData();
            ItemStack cloneItemStack = blockState.getCloneItemStack(serverLevel, blockPos, flag);
            if (!cloneItemStack.isEmpty()) {
                if (flag && this.player.getBukkitEntity().hasPermission("minecraft.nbt.copy")) {
                    addBlockDataToItem(blockState, serverLevel, blockPos, cloneItemStack);
                }

                this.tryPickItem(cloneItemStack, blockPos, null, packet.includeData());
            }
        }
    }

    private static void addBlockDataToItem(BlockState state, ServerLevel level, BlockPos pos, ItemStack stack) {
        BlockEntity blockEntity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
        if (blockEntity != null) {
            ScopedCollector scopedCollector = new ScopedCollector(blockEntity.problemPath(), LOGGER);

            try {
                TagValueOutput tagValueOutput = TagValueOutput.createWithContext(scopedCollector, level.registryAccess());
                blockEntity.saveCustomOnly(tagValueOutput);
                blockEntity.removeComponentsFromTag(tagValueOutput);
                BlockItem.setBlockEntityData(stack, blockEntity.getType(), tagValueOutput);
                stack.applyComponents(blockEntity.collectComponents());
            } catch (Throwable var9) {
                try {
                    scopedCollector.close();
                } catch (Throwable var8) {
                    var9.addSuppressed(var8);
                }

                throw var9;
            }

            scopedCollector.close();
        }
    }

    public void handlePickItemFromEntity(ServerboundPickItemFromEntityPacket packet) {
        ServerLevel serverLevel = this.player.level();
        PacketUtils.ensureRunningOnSameThread(packet, this, serverLevel);
        Entity entityOrPart = serverLevel.getEntityOrPart(packet.id());
        if (entityOrPart != null && this.player.isWithinEntityInteractionRange(entityOrPart, 3.0)) {
            ItemStack pickResult = entityOrPart.getPickResult();
            if (pickResult != null && !pickResult.isEmpty()) {
                this.tryPickItem(pickResult, null, entityOrPart, packet.includeData());
            }
        }
    }

    private void tryPickItem(ItemStack stack, @Nullable BlockPos blockPos, @Nullable Entity entity, boolean includeData) {
        if (stack.isItemEnabled(this.player.level().enabledFeatures())) {
            Inventory inventory = this.player.getInventory();
            int i = inventory.findSlotMatchingItem(stack);
            int targetSlot = Inventory.isHotbarSlot(i) ? i : inventory.getSuitableHotbarSlot();
            Player bukkitPlayer = this.player.getBukkitEntity();
            PlayerPickItemEvent event = (PlayerPickItemEvent)(entity != null
                ? new PlayerPickEntityEvent(bukkitPlayer, entity.getBukkitEntity(), includeData, targetSlot, i)
                : new PlayerPickBlockEvent(bukkitPlayer, CraftBlock.at(this.player.level(), blockPos), includeData, targetSlot, i));
            if (!event.callEvent()) {
                return;
            }

            i = event.getSourceSlot();
            if (i != -1) {
                if (Inventory.isHotbarSlot(i) && Inventory.isHotbarSlot(event.getTargetSlot())) {
                    inventory.setSelectedSlot(event.getTargetSlot());
                } else {
                    inventory.pickSlot(i, event.getTargetSlot());
                }
            } else if (this.player.hasInfiniteMaterials()) {
                inventory.addAndPickItem(stack, event.getTargetSlot());
            }

            this.send(new ClientboundSetHeldSlotPacket(inventory.getSelectedSlot()));
            this.player.inventoryMenu.broadcastChanges();
            if (GlobalConfiguration.get().unsupportedSettings.updateEquipmentOnPlayerActions) {
                this.player.detectEquipmentUpdates();
            }
        }
    }

    public void handleRenameItem(ServerboundRenameItemPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.player.containerMenu instanceof AnvilMenu anvilMenu) {
            if (!anvilMenu.stillValid(this.player)) {
                LOGGER.debug("Player {} interacted with invalid menu {}", this.player, anvilMenu);
                return;
            }

            anvilMenu.setItemName(packet.getName());
        }
    }

    public void handleSetBeaconPacket(ServerboundSetBeaconPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.player.containerMenu instanceof BeaconMenu beaconMenu) {
            if (!this.player.containerMenu.stillValid(this.player)) {
                LOGGER.debug("Player {} interacted with invalid menu {}", this.player, this.player.containerMenu);
                return;
            }

            beaconMenu.updateEffects(packet.primary(), packet.secondary());
        }
    }

    public void handleSetStructureBlock(ServerboundSetStructureBlockPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.player.canUseGameMasterBlocks()) {
            BlockPos pos = packet.getPos();
            BlockState blockState = this.player.level().getBlockState(pos);
            if (this.player.level().getBlockEntity(pos) instanceof StructureBlockEntity structureBlockEntity) {
                structureBlockEntity.setMode(packet.getMode());
                structureBlockEntity.setStructureName(packet.getName());
                structureBlockEntity.setStructurePos(packet.getOffset());
                structureBlockEntity.setStructureSize(packet.getSize());
                structureBlockEntity.setMirror(packet.getMirror());
                structureBlockEntity.setRotation(packet.getRotation());
                structureBlockEntity.setMetaData(packet.getData());
                structureBlockEntity.setIgnoreEntities(packet.isIgnoreEntities());
                structureBlockEntity.setStrict(packet.isStrict());
                structureBlockEntity.setShowAir(packet.isShowAir());
                structureBlockEntity.setShowBoundingBox(packet.isShowBoundingBox());
                structureBlockEntity.setIntegrity(packet.getIntegrity());
                structureBlockEntity.setSeed(packet.getSeed());
                if (structureBlockEntity.hasStructureName()) {
                    String structureName = structureBlockEntity.getStructureName();
                    if (packet.getUpdateType() == UpdateType.SAVE_AREA) {
                        if (structureBlockEntity.saveStructure()) {
                            this.player.displayClientMessage(Component.translatable("structure_block.save_success", new Object[]{structureName}), false);
                        } else {
                            this.player.displayClientMessage(Component.translatable("structure_block.save_failure", new Object[]{structureName}), false);
                        }
                    } else if (packet.getUpdateType() == UpdateType.LOAD_AREA) {
                        if (!structureBlockEntity.isStructureLoadable()) {
                            this.player.displayClientMessage(Component.translatable("structure_block.load_not_found", new Object[]{structureName}), false);
                        } else if (structureBlockEntity.placeStructureIfSameSize(this.player.level())) {
                            this.player.displayClientMessage(Component.translatable("structure_block.load_success", new Object[]{structureName}), false);
                        } else {
                            this.player.displayClientMessage(Component.translatable("structure_block.load_prepare", new Object[]{structureName}), false);
                        }
                    } else if (packet.getUpdateType() == UpdateType.SCAN_AREA) {
                        if (structureBlockEntity.detectSize()) {
                            this.player.displayClientMessage(Component.translatable("structure_block.size_success", new Object[]{structureName}), false);
                        } else {
                            this.player.displayClientMessage(Component.translatable("structure_block.size_failure"), false);
                        }
                    }
                } else {
                    this.player.displayClientMessage(Component.translatable("structure_block.invalid_structure_name", new Object[]{packet.getName()}), false);
                }

                structureBlockEntity.setChanged();
                this.player.level().sendBlockUpdated(pos, blockState, blockState, 3);
            }
        }
    }

    public void handleSetTestBlock(ServerboundSetTestBlockPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.player.canUseGameMasterBlocks()) {
            BlockPos blockPos = packet.position();
            BlockState blockState = this.player.level().getBlockState(blockPos);
            if (this.player.level().getBlockEntity(blockPos) instanceof TestBlockEntity testBlockEntity) {
                testBlockEntity.setMode(packet.mode());
                testBlockEntity.setMessage(packet.message());
                testBlockEntity.setChanged();
                this.player.level().sendBlockUpdated(blockPos, blockState, testBlockEntity.getBlockState(), 3);
            }
        }
    }

    public void handleTestInstanceBlockAction(ServerboundTestInstanceBlockActionPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        BlockPos blockPos = packet.pos();
        if (this.player.canUseGameMasterBlocks() && this.player.level().getBlockEntity(blockPos) instanceof TestInstanceBlockEntity testInstanceBlockEntity) {
            if (packet.action() != net.minecraft.network.protocol.game.ServerboundTestInstanceBlockActionPacket.Action.QUERY
                && packet.action() != net.minecraft.network.protocol.game.ServerboundTestInstanceBlockActionPacket.Action.INIT) {
                testInstanceBlockEntity.set(packet.data());
                if (packet.action() == net.minecraft.network.protocol.game.ServerboundTestInstanceBlockActionPacket.Action.RESET) {
                    testInstanceBlockEntity.resetTest(this.player::sendSystemMessage);
                } else if (packet.action() == net.minecraft.network.protocol.game.ServerboundTestInstanceBlockActionPacket.Action.SAVE) {
                    testInstanceBlockEntity.saveTest(this.player::sendSystemMessage);
                } else if (packet.action() == net.minecraft.network.protocol.game.ServerboundTestInstanceBlockActionPacket.Action.EXPORT) {
                    testInstanceBlockEntity.exportTest(this.player::sendSystemMessage);
                } else if (packet.action() == net.minecraft.network.protocol.game.ServerboundTestInstanceBlockActionPacket.Action.RUN) {
                    testInstanceBlockEntity.runTest(this.player::sendSystemMessage);
                }

                BlockState blockState = this.player.level().getBlockState(blockPos);
                this.player.level().sendBlockUpdated(blockPos, Blocks.AIR.defaultBlockState(), blockState, 3);
            } else {
                Registry<GameTestInstance> registry = this.player.registryAccess().lookupOrThrow(Registries.TEST_INSTANCE);
                Optional<Reference<GameTestInstance>> optional = packet.data().test().flatMap(registry::get);
                Component component;
                if (optional.isPresent()) {
                    component = ((GameTestInstance)optional.get().value()).describe();
                } else {
                    component = Component.translatable("test_instance.description.no_test").withStyle(ChatFormatting.RED);
                }

                Optional<Vec3i> optional1;
                if (packet.action() == net.minecraft.network.protocol.game.ServerboundTestInstanceBlockActionPacket.Action.QUERY) {
                    optional1 = packet.data().test().flatMap(resourceKey -> TestInstanceBlockEntity.getStructureSize(this.player.level(), resourceKey));
                } else {
                    optional1 = Optional.empty();
                }

                super.connection.send(new ClientboundTestInstanceBlockStatus(component, optional1));
            }
        }
    }

    public void handleSetJigsawBlock(ServerboundSetJigsawBlockPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.player.canUseGameMasterBlocks()) {
            BlockPos pos = packet.getPos();
            BlockState blockState = this.player.level().getBlockState(pos);
            if (this.player.level().getBlockEntity(pos) instanceof JigsawBlockEntity jigsawBlockEntity) {
                jigsawBlockEntity.setName(packet.getName());
                jigsawBlockEntity.setTarget(packet.getTarget());
                jigsawBlockEntity.setPool(ResourceKey.create(Registries.TEMPLATE_POOL, packet.getPool()));
                jigsawBlockEntity.setFinalState(packet.getFinalState());
                jigsawBlockEntity.setJoint(packet.getJoint());
                jigsawBlockEntity.setPlacementPriority(packet.getPlacementPriority());
                jigsawBlockEntity.setSelectionPriority(packet.getSelectionPriority());
                jigsawBlockEntity.setChanged();
                this.player.level().sendBlockUpdated(pos, blockState, blockState, 3);
            }
        }
    }

    public void handleJigsawGenerate(ServerboundJigsawGeneratePacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.player.canUseGameMasterBlocks()) {
            BlockPos pos = packet.getPos();
            if (this.player.level().getBlockEntity(pos) instanceof JigsawBlockEntity jigsawBlockEntity) {
                jigsawBlockEntity.generate(this.player.level(), packet.levels(), packet.keepJigsaws());
            }
        }
    }

    public void handleSelectTrade(ServerboundSelectTradePacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        int item = packet.getItem();
        if (this.player.containerMenu instanceof MerchantMenu merchantMenu) {
            TradeSelectEvent tradeSelectEvent = CraftEventFactory.callTradeSelectEvent(item, merchantMenu);
            if (tradeSelectEvent.isCancelled()) {
                this.player.containerMenu.sendAllDataToRemote();
                return;
            }

            if (!merchantMenu.stillValid(this.player)) {
                LOGGER.debug("Player {} interacted with invalid menu {}", this.player, merchantMenu);
                return;
            }

            merchantMenu.setSelectionHint(item);
            merchantMenu.tryMoveItems(item);
        }
    }

    public void handleEditBook(ServerboundEditBookPacket packet) {
        if (PufferfishConfig.isEnableBooks() || this.player.getBukkitEntity().hasPermission("pufferfish.usebooks")) {
            Disabled pageMax = GlobalConfiguration.get().itemValidation.bookSize.pageMax;
            if (!super.cserver.isPrimaryThread() && pageMax.enabled()) {
                List<String> pageList = packet.pages();
                long byteTotal = 0L;
                int maxBookPageSize = pageMax.intValue();
                double multiplier = Math.clamp(GlobalConfiguration.get().itemValidation.bookSize.totalMultiplier, 0.3, 1.0);
                long byteAllowed = maxBookPageSize;

                for (String page : pageList) {
                    int byteLength = page.getBytes(StandardCharsets.UTF_8).length;
                    byteTotal += byteLength;
                    int length = page.length();
                    int multiByteCharacters = 0;
                    if (byteLength != length) {
                        for (char c : page.toCharArray()) {
                            if (c > 127) {
                                multiByteCharacters++;
                            }
                        }
                    }

                    byteAllowed = (long)(byteAllowed + maxBookPageSize * Math.clamp(length / 255.0, 0.1, 1.0) * multiplier);
                    if (multiByteCharacters > 1) {
                        byteAllowed -= multiByteCharacters;
                    }
                }

                if (byteTotal > byteAllowed) {
                    LOGGER.warn(
                        "{} tried to send a book too large. Book size: {} - Allowed: {} - Pages: {}",
                        new Object[]{this.player.getScoreboardName(), byteTotal, byteAllowed, pageList.size()}
                    );
                    this.disconnectAsync(Component.literal("Book too large!"), Cause.ILLEGAL_ACTION);
                    return;
                }
            }

            if (this.lastBookTick + 20 > MinecraftServer.currentTick) {
                this.disconnectAsync(Component.literal("Book edited too quickly!"), Cause.ILLEGAL_ACTION);
            } else {
                this.lastBookTick = MinecraftServer.currentTick;
                int slot = packet.slot();
                if (Inventory.isHotbarSlot(slot) || slot == 40) {
                    List<String> list = Lists.newArrayList();
                    Optional<String> optional = packet.title();
                    optional.ifPresent(list::add);
                    list.addAll(packet.pages());
                    Consumer<List<FilteredText>> consumer = optional.isPresent()
                        ? texts -> this.signBook(texts.get(0), texts.subList(1, texts.size()), slot)
                        : list1 -> this.updateBookContents(list1, slot);
                    this.filterTextPacket(list).thenAcceptAsync(consumer, super.server);
                }
            }
        }
    }

    private void updateBookContents(List<FilteredText> pages, int index) {
        ItemStack handItem = this.player.getInventory().getItem(index);
        ItemStack item = handItem.copy();
        if (item.has(DataComponents.WRITABLE_BOOK_CONTENT)) {
            List<Filterable<String>> list = pages.stream().map(this::filterableFromOutgoing).toList();
            item.set(DataComponents.WRITABLE_BOOK_CONTENT, new WritableBookContent(list));
            this.player.getInventory().setItem(index, CraftEventFactory.handleEditBookEvent(this.player, index, handItem, item));
        }
    }

    private void signBook(FilteredText title, List<FilteredText> pages, int index) {
        ItemStack item = this.player.getInventory().getItem(index);
        if (item.has(DataComponents.WRITABLE_BOOK_CONTENT)) {
            ItemStack itemStack = item.transmuteCopy(Items.WRITTEN_BOOK);
            itemStack.remove(DataComponents.WRITABLE_BOOK_CONTENT);
            List<Filterable<Component>> list = pages.stream().map(filteredText -> this.filterableFromOutgoing(filteredText).<Component>map(Component::literal)).toList();
            itemStack.set(
                DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(this.filterableFromOutgoing(title), this.player.getPlainTextName(), 0, list, true)
            );
            CraftEventFactory.handleEditBookEvent(this.player, index, item, itemStack);
            this.player.getInventory().setItem(index, item);
        }
    }

    private Filterable<String> filterableFromOutgoing(FilteredText filteredText) {
        return this.player.isTextFilteringEnabled() ? Filterable.passThrough(filteredText.filteredOrEmpty()) : Filterable.from(filteredText);
    }

    public void handleEntityTagQuery(ServerboundEntityTagQueryPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            Entity entity = this.player.level().getEntity(packet.getEntityId());
            if (entity != null) {
                ScopedCollector scopedCollector = new ScopedCollector(entity.problemPath(), LOGGER);

                try {
                    TagValueOutput tagValueOutput = TagValueOutput.createWithContext(scopedCollector, entity.registryAccess());
                    entity.saveWithoutId(tagValueOutput);
                    CompoundTag compoundTag = tagValueOutput.buildResult();
                    this.send(new ClientboundTagQueryPacket(packet.getTransactionId(), compoundTag));
                } catch (Throwable var7) {
                    try {
                        scopedCollector.close();
                    } catch (Throwable var6) {
                        var7.addSuppressed(var6);
                    }

                    throw var7;
                }

                scopedCollector.close();
            }
        }
    }

    public void handleContainerSlotStateChanged(ServerboundContainerSlotStateChangedPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (!this.player.isSpectator()
            && packet.containerId() == this.player.containerMenu.containerId
            && this.player.containerMenu instanceof CrafterMenu crafterMenu
            && crafterMenu.getContainer() instanceof CrafterBlockEntity crafterBlockEntity) {
            crafterBlockEntity.setSlotState(packet.slotId(), packet.newState());
        }
    }

    public void handleBlockEntityTagQuery(ServerboundBlockEntityTagQueryPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            BlockEntity blockEntity = this.player.level().getBlockEntity(packet.getPos());
            CompoundTag compoundTag = blockEntity != null ? blockEntity.saveWithoutMetadata(this.player.registryAccess()) : null;
            this.send(new ClientboundTagQueryPacket(packet.getTransactionId(), compoundTag));
        }
    }

    public void handleMovePlayer(ServerboundMovePlayerPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (containsInvalidValues(packet.getX(0.0), packet.getY(0.0), packet.getZ(0.0), packet.getYRot(0.0F), packet.getXRot(0.0F))) {
            this.disconnect(Component.translatable("multiplayer.disconnect.invalid_player_movement"), Cause.INVALID_PLAYER_MOVEMENT);
        } else {
            ServerLevel serverLevel = this.player.level();
            if (!this.player.wonGame && !this.player.isImmobile()) {
                if (this.tickCount == 0) {
                    this.resetPosition();
                }

                if (this.hasClientLoaded()) {
                    float f = Mth.wrapDegrees(packet.getYRot(this.player.getYRot()));
                    float f1 = Mth.wrapDegrees(packet.getXRot(this.player.getXRot()));
                    if (this.updateAwaitingTeleport()) {
                        this.player.absSnapRotationTo(f, f1);
                    } else {
                        double d = clampHorizontal(packet.getX(this.player.getX()));
                        double d1 = clampVertical(packet.getY(this.player.getY()));
                        double d2 = clampHorizontal(packet.getZ(this.player.getZ()));
                        if (this.player.isPassenger()) {
                            this.player.absSnapTo(this.player.getX(), this.player.getY(), this.player.getZ(), f, f1);
                            if (!UlyxConfig.isExperimentalReducePlayerChunkSourceUpdates()
                                || this.player.getLastSectionPos().asLong() != SectionPos.asLong(this.player.blockPosition())) {
                                this.player.level().getChunkSource().move(this.player);
                            }

                            this.allowedPlayerTicks = 20;
                        } else {
                            double prevX = this.player.getX();
                            double prevY = this.player.getY();
                            double prevZ = this.player.getZ();
                            float prevYaw = this.player.getYRot();
                            float prevPitch = this.player.getXRot();
                            double x = this.player.getX();
                            double y = this.player.getY();
                            double z = this.player.getZ();
                            double d3 = d - this.firstGoodX;
                            double d4 = d1 - this.firstGoodY;
                            double d5 = d2 - this.firstGoodZ;
                            double d6 = this.player.getDeltaMovement().lengthSqr();
                            double d7 = d3 * d3 + d4 * d4 + d5 * d5;
                            double currDeltaX = d - prevX;
                            double currDeltaY = d1 - prevY;
                            double currDeltaZ = d2 - prevZ;
                            d7 = Math.max(d7, currDeltaX * currDeltaX + currDeltaY * currDeltaY + currDeltaZ * currDeltaZ - 1.0);
                            double otherFieldX = d - this.lastGoodX;
                            double otherFieldY = d1 - this.lastGoodY;
                            double otherFieldZ = d2 - this.lastGoodZ;
                            d7 = Math.max(d7, otherFieldX * otherFieldX + otherFieldY * otherFieldY + otherFieldZ * otherFieldZ - 1.0);
                            if (this.player.isSleeping()) {
                                if (d7 > 1.0) {
                                    this.teleport(this.player.getX(), this.player.getY(), this.player.getZ(), f, f1);
                                }
                            } else {
                                boolean isFallFlying = this.player.isFallFlying();
                                if (serverLevel.tickRateManager().runsNormally()) {
                                    this.receivedMovePacketCount++;
                                    int i = this.receivedMovePacketCount - this.knownMovePacketCount;
                                    this.allowedPlayerTicks = (int)(this.allowedPlayerTicks + (System.currentTimeMillis() / 50L - this.lastTick));
                                    this.allowedPlayerTicks = Math.max(this.allowedPlayerTicks, 1);
                                    this.lastTick = (int)(System.currentTimeMillis() / 50L);
                                    if (i > Math.max(this.allowedPlayerTicks, 5)) {
                                        LOGGER.debug(
                                            "{} is sending move packets too frequently ({} packets since last tick)", this.player.getPlainTextName(), i
                                        );
                                        i = 1;
                                    }

                                    if (!packet.hasRot && !(d7 > 0.0)) {
                                        this.allowedPlayerTicks = 20;
                                    } else {
                                        this.allowedPlayerTicks--;
                                    }

                                    double speed;
                                    if (this.player.getAbilities().flying) {
                                        speed = this.player.getAbilities().flyingSpeed * 20.0F;
                                    } else {
                                        speed = this.player.getAbilities().walkingSpeed * 10.0F;
                                    }

                                    if (this.player.level().paperConfig().chunks.preventMovingIntoUnloadedChunks
                                        && (this.player.getX() != d || this.player.getZ() != d2)
                                        && !serverLevel.areChunksLoadedForMove(
                                            this.player.getBoundingBox().expandTowards(new Vec3(d, d1, d2).subtract(this.player.position()))
                                        )) {
                                        PlayerFailMoveEvent event = this.fireFailMove(FailReason.MOVED_INTO_UNLOADED_CHUNK, d, d1, d2, f, f1, false);
                                        if (!event.isAllowed()) {
                                            this.internalTeleport(PositionMoveRotation.of(this.player), Collections.emptySet());
                                            return;
                                        }
                                    }

                                    if (this.shouldCheckPlayerMovement(isFallFlying)) {
                                        float f2 = isFallFlying ? 300.0F : 100.0F;
                                        if (d7 - d6 > Math.max((double)f2, Mth.square(SpigotConfig.movedTooQuicklyMultiplier * i * speed))) {
                                            PlayerFailMoveEvent event = this.fireFailMove(FailReason.MOVED_TOO_QUICKLY, d, d1, d2, f, f1, true);
                                            if (!event.isAllowed()) {
                                                if (event.getLogWarning()) {
                                                    LOGGER.warn("{} moved too quickly! {},{},{}", new Object[]{this.player.getPlainTextName(), d3, d4, d5});
                                                }

                                                this.teleport(
                                                    this.player.getX(), this.player.getY(), this.player.getZ(), this.player.getYRot(), this.player.getXRot()
                                                );
                                                return;
                                            }
                                        }
                                    }
                                }

                                AABB boundingBox = this.player.getBoundingBox();
                                d3 = d - this.lastGoodX;
                                d4 = d1 - this.lastGoodY;
                                d5 = d2 - this.lastGoodZ;
                                boolean flag = d4 > 0.0;
                                if (this.player.onGround() && !packet.isOnGround() && flag) {
                                    Player player = this.getCraftPlayer();
                                    Location from = new Location(player.getWorld(), this.lastPosX, this.lastPosY, this.lastPosZ, this.lastYaw, this.lastPitch);
                                    Location to = player.getLocation().clone();
                                    if (packet.hasPos) {
                                        to.setX(packet.x);
                                        to.setY(packet.y);
                                        to.setZ(packet.z);
                                    }

                                    if (packet.hasRot) {
                                        to.setYaw(packet.yRot);
                                        to.setPitch(packet.xRot);
                                    }

                                    PlayerJumpEvent event = new PlayerJumpEvent(player, from, to);
                                    if (!event.callEvent()) {
                                        from = event.getFrom();
                                        this.internalTeleport(
                                            new PositionMoveRotation(CraftLocation.toVec3(from), Vec3.ZERO, from.getYaw(), from.getPitch()),
                                            Collections.emptySet()
                                        );
                                        return;
                                    }

                                    this.player.jumpFromGround();
                                }

                                boolean flag1 = this.player.verticalCollisionBelow;
                                this.player.move(MoverType.PLAYER, new Vec3(d3, d4, d5));
                                this.player.onGround = packet.isOnGround();
                                boolean didCollide = d != this.player.getX() || d1 != this.player.getY() || d2 != this.player.getZ();
                                if (this.awaitingPositionFromClient != null) {
                                    return;
                                }

                                d3 = d - this.player.getX();
                                d4 = d1 - this.player.getY();
                                if (d4 > -0.5 || d4 < 0.5) {
                                    d4 = 0.0;
                                }

                                d5 = d2 - this.player.getZ();
                                d7 = d3 * d3 + d4 * d4 + d5 * d5;
                                boolean movedWrongly = false;
                                if (!this.player.isChangingDimension()
                                    && d7 > SpigotConfig.movedWronglyThreshold
                                    && !this.player.isSleeping()
                                    && !this.player.isCreative()
                                    && !this.player.isSpectator()
                                    && !this.player.isInPostImpulseGraceTime()) {
                                    PlayerFailMoveEvent event = this.fireFailMove(FailReason.MOVED_WRONGLY, d, d1, d2, f, f1, true);
                                    if (!event.isAllowed()) {
                                        movedWrongly = true;
                                        if (event.getLogWarning()) {
                                            LOGGER.warn("{} moved wrongly!", this.player.getPlainTextName());
                                        }
                                    }
                                }

                                boolean allowMovement = this.player.noPhysics || this.player.isSleeping() || !movedWrongly;
                                this.player.absSnapTo(d, d1, d2, f, f1);
                                if (!this.player.noPhysics && !this.player.isSleeping() && allowMovement) {
                                    AABB newBox = this.player.getBoundingBox();
                                    if (didCollide || !boundingBox.equals(newBox)) {
                                        allowMovement = !this.hasNewCollision(serverLevel, this.player, boundingBox, newBox);
                                    }
                                }

                                if (!allowMovement) {
                                    PlayerFailMoveEvent event = this.fireFailMove(FailReason.CLIPPED_INTO_BLOCK, d, d1, d2, f, f1, false);
                                    if (event.isAllowed()) {
                                        allowMovement = true;
                                    }
                                }

                                if (allowMovement) {
                                    this.player.absSnapTo(prevX, prevY, prevZ, prevYaw, prevPitch);
                                    Player playerx = this.getCraftPlayer();
                                    if (!this.hasMoved) {
                                        this.lastPosX = prevX;
                                        this.lastPosY = prevY;
                                        this.lastPosZ = prevZ;
                                        this.lastYaw = prevYaw;
                                        this.lastPitch = prevPitch;
                                        this.hasMoved = true;
                                    }

                                    Location fromx = new Location(playerx.getWorld(), this.lastPosX, this.lastPosY, this.lastPosZ, this.lastYaw, this.lastPitch);
                                    Location tox = playerx.getLocation().clone();
                                    if (packet.hasPos) {
                                        tox.setX(packet.x);
                                        tox.setY(packet.y);
                                        tox.setZ(packet.z);
                                    }

                                    if (packet.hasRot) {
                                        tox.setYaw(packet.yRot);
                                        tox.setPitch(packet.xRot);
                                    }

                                    double delta = Mth.square(this.lastPosX - tox.getX())
                                        + Mth.square(this.lastPosY - tox.getY())
                                        + Mth.square(this.lastPosZ - tox.getZ());
                                    float deltaAngle = Math.abs(this.lastYaw - tox.getYaw()) + Math.abs(this.lastPitch - tox.getPitch());
                                    if ((delta > 0.00390625 || deltaAngle > 10.0F) && !this.player.isImmobile()) {
                                        this.lastPosX = tox.getX();
                                        this.lastPosY = tox.getY();
                                        this.lastPosZ = tox.getZ();
                                        this.lastYaw = tox.getYaw();
                                        this.lastPitch = tox.getPitch();
                                        Location oldTo = tox.clone();
                                        PlayerMoveEvent event = new PlayerMoveEvent(playerx, fromx, tox);
                                        super.cserver.getPluginManager().callEvent(event);
                                        if (event.isCancelled()) {
                                            this.internalTeleport(fromx);
                                            return;
                                        }

                                        if (!oldTo.equals(event.getTo()) && !event.isCancelled()) {
                                            this.player.getBukkitEntity().teleport(event.getTo(), TeleportCause.PLUGIN);
                                            return;
                                        }

                                        if (!fromx.equals(this.getCraftPlayer().getLocation()) && this.justTeleported) {
                                            this.justTeleported = false;
                                            return;
                                        }
                                    }

                                    this.player.absSnapTo(d, d1, d2, f, f1);
                                    boolean isAutoSpinAttack = this.player.isAutoSpinAttack();
                                    this.clientIsFloating = d4 >= -0.03125
                                        && !flag1
                                        && !this.player.isSpectator()
                                        && !super.server.allowFlight()
                                        && !this.player.getAbilities().mayfly
                                        && !this.player.hasEffect(MobEffects.LEVITATION)
                                        && !isFallFlying
                                        && !isAutoSpinAttack
                                        && this.noBlocksAround(this.player);
                                    this.player.level().getChunkSource().move(this.player);
                                    Vec3 vec3 = new Vec3(this.player.getX() - x, this.player.getY() - y, this.player.getZ() - z);
                                    this.player.setOnGroundWithMovement(packet.isOnGround(), packet.horizontalCollision(), vec3);
                                    this.player.doCheckFallDamage(vec3.x, vec3.y, vec3.z, packet.isOnGround());
                                    this.handlePlayerKnownMovement(vec3);
                                    if (flag) {
                                        this.player.resetFallDistance();
                                    }

                                    if (packet.isOnGround()
                                        || this.player.hasLandedInLiquid()
                                        || this.player.onClimbable()
                                        || this.player.isSpectator()
                                        || isFallFlying
                                        || isAutoSpinAttack) {
                                        this.player.tryResetCurrentImpulseContext();
                                    }

                                    this.player.checkMovementStatistics(this.player.getX() - x, this.player.getY() - y, this.player.getZ() - z);
                                    this.lastGoodX = this.player.getX();
                                    this.lastGoodY = this.player.getY();
                                    this.lastGoodZ = this.player.getZ();
                                } else {
                                    this.internalTeleport(x, y, z, f, f1);
                                    this.player.doCheckFallDamage(this.player.getX() - x, this.player.getY() - y, this.player.getZ() - z, packet.isOnGround());
                                    this.player.removeLatestMovementRecording();
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean shouldCheckPlayerMovement(boolean isElytraMovement) {
        if (this.isSingleplayerOwner()) {
            return false;
        } else if (this.player.isChangingDimension()) {
            return false;
        } else {
            GameRules gameRules = this.player.level().getGameRules();
            return (Boolean)gameRules.get(GameRules.PLAYER_MOVEMENT_CHECK) && (!isElytraMovement || (Boolean)gameRules.get(GameRules.ELYTRA_MOVEMENT_CHECK));
        }
    }

    private boolean updateAwaitingTeleport() {
        if (this.awaitingPositionFromClient != null) {
            this.allowedPlayerTicks = 20;
            return true;
        } else {
            this.awaitingTeleportTime = this.tickCount;
            return false;
        }
    }

    private boolean hasNewCollision(ServerLevel level, Entity entity, AABB oldBox, AABB newBox) {
        List<AABB> collisionsBB = new ArrayList<>();
        List<VoxelShape> collisionsVoxel = new ArrayList<>();
        CollisionUtil.getCollisions(level, entity, newBox, collisionsVoxel, collisionsBB, 6, null, null);
        int i = 0;

        for (int len = collisionsBB.size(); i < len; i++) {
            AABB box = collisionsBB.get(i);
            if (!CollisionUtil.voxelShapeIntersect(box, oldBox)) {
                return true;
            }
        }

        i = 0;

        for (int lenx = collisionsVoxel.size(); i < lenx; i++) {
            VoxelShape voxel = collisionsVoxel.get(i);
            if (!CollisionUtil.voxelShapeIntersectNoEmpty(voxel, oldBox)) {
                return true;
            }
        }

        return false;
    }

    private boolean isEntityCollidingWithAnythingNew(LevelReader level, Entity entity, AABB box, double x, double y, double z) {
        AABB aabb = entity.getBoundingBox().move(x - entity.getX(), y - entity.getY(), z - entity.getZ());
        Iterable<VoxelShape> preMoveCollisions = level.getPreMoveCollisions(entity, aabb.deflate(1.0E-5F), box.getBottomCenter());
        VoxelShape voxelShape = Shapes.create(box.deflate(1.0E-5F));

        for (VoxelShape voxelShape1 : preMoveCollisions) {
            if (!Shapes.joinIsNotEmpty(voxelShape1, voxelShape, BooleanOp.AND)) {
                return true;
            }
        }

        return false;
    }

    public void teleport(double x, double y, double z, float yRot, float xRot) {
        this.teleport(x, y, z, yRot, xRot, TeleportCause.UNKNOWN);
    }

    public boolean teleport(double x, double y, double z, float yRot, float xRot, TeleportCause cause) {
        return this.teleport(new PositionMoveRotation(new Vec3(x, y, z), Vec3.ZERO, yRot, xRot), Collections.emptySet(), cause);
    }

    public void teleport(PositionMoveRotation posMoveRotation, Set<Relative> relatives) {
        this.teleport(posMoveRotation, relatives, TeleportCause.UNKNOWN);
    }

    public boolean teleport(PositionMoveRotation posMoveRotation, Set<Relative> relatives, TeleportCause cause) {
        Player player = this.getCraftPlayer();
        Location from = player.getLocation();
        PositionMoveRotation absolutePosition = PositionMoveRotation.calculateAbsolute(PositionMoveRotation.of(this.player), posMoveRotation, relatives);
        Location to = CraftLocation.toBukkit(absolutePosition.position(), this.player.level(), absolutePosition.yRot(), absolutePosition.xRot());
        if (from.equals(to)) {
            this.internalTeleport(posMoveRotation, relatives);
            return true;
        } else {
            Set<io.papermc.paper.entity.TeleportFlag.Relative> relativeFlags = EnumSet.noneOf(io.papermc.paper.entity.TeleportFlag.Relative.class);

            for (Relative relativeArgument : relatives) {
                io.papermc.paper.entity.TeleportFlag.Relative flag = CraftEntity.deltaRelativeToAPI(relativeArgument);
                if (flag != null) {
                    relativeFlags.add(flag);
                }
            }

            PlayerTeleportEvent event = new PlayerTeleportEvent(player, from.clone(), to.clone(), cause, Set.copyOf(relativeFlags));
            super.cserver.getPluginManager().callEvent(event);
            if (event.isCancelled() || !to.equals(event.getTo())) {
                relatives = Set.of();
                to = event.isCancelled() ? event.getFrom() : event.getTo();
                posMoveRotation = new PositionMoveRotation(CraftLocation.toVec3(to), Vec3.ZERO, to.getYaw(), to.getPitch());
            }

            this.internalTeleport(posMoveRotation, relatives);
            return !event.isCancelled();
        }
    }

    public void internalTeleport(Location dest) {
        this.internalTeleport(dest.getX(), dest.getY(), dest.getZ(), dest.getYaw(), dest.getPitch());
    }

    public void internalTeleport(double x, double y, double z, float yRot, float xRot) {
        this.internalTeleport(new PositionMoveRotation(new Vec3(x, y, z), Vec3.ZERO, yRot, xRot), Collections.emptySet());
    }

    public void internalTeleport(PositionMoveRotation posMoveRotation, Set<Relative> relatives) {
        AsyncCatcher.catchOp("teleport");
        if (this.player.isRemoved()) {
            LOGGER.info("Attempt to teleport removed player {} restricted", this.player.getScoreboardName());
            if (super.server.isDebugging()) {
                TraceUtil.dumpTraceForThread("Attempt to teleport removed player");
            }
        } else {
            if (Float.isNaN(posMoveRotation.yRot())) {
                posMoveRotation = new PositionMoveRotation(posMoveRotation.position(), posMoveRotation.deltaMovement(), 0.0F, posMoveRotation.xRot());
            }

            if (Float.isNaN(posMoveRotation.xRot())) {
                posMoveRotation = new PositionMoveRotation(posMoveRotation.position(), posMoveRotation.deltaMovement(), posMoveRotation.yRot(), 0.0F);
            }

            this.justTeleported = true;
            this.awaitingTeleportTime = this.tickCount;
            if (++this.awaitingTeleport == Integer.MAX_VALUE) {
                this.awaitingTeleport = 0;
            }

            this.player.teleportSetPosition(posMoveRotation, relatives);
            this.awaitingPositionFromClient = this.player.position();
            this.lastPosX = this.awaitingPositionFromClient.x;
            this.lastPosY = this.awaitingPositionFromClient.y;
            this.lastPosZ = this.awaitingPositionFromClient.z;
            this.lastYaw = this.player.getYRot();
            this.lastPitch = this.player.getXRot();
            this.send(ClientboundPlayerPositionPacket.of(this.awaitingTeleport, posMoveRotation, relatives));
        }
    }

    public void handlePlayerAction(ServerboundPlayerActionPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (!this.player.isImmobile()) {
            if (this.hasClientLoaded()) {
                BlockPos pos = packet.getPos();
                this.player.resetLastActionTime();
                net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action action = packet.getAction();
                switch (action) {
                    case STAB:
                        if (this.player.isSpectator()) {
                            return;
                        } else {
                            ItemStack itemInHand = this.player.getItemInHand(InteractionHand.MAIN_HAND);
                            if (this.player.cannotAttackWithItem(itemInHand, 5)) {
                                return;
                            }

                            PiercingWeapon piercingWeapon = (PiercingWeapon)itemInHand.get(DataComponents.PIERCING_WEAPON);
                            if (piercingWeapon != null) {
                                piercingWeapon.attack(this.player, EquipmentSlot.MAINHAND);
                            }

                            return;
                        }
                    case SWAP_ITEM_WITH_OFFHAND:
                        if (!this.player.isSpectator()) {
                            ItemStack itemInHand1 = this.player.getItemInHand(InteractionHand.OFF_HAND);
                            CraftItemStack mainHand = CraftItemStack.asCraftMirror(itemInHand1);
                            CraftItemStack offHand = CraftItemStack.asCraftMirror(this.player.getItemInHand(InteractionHand.MAIN_HAND));
                            PlayerSwapHandItemsEvent swapItemsEvent = new PlayerSwapHandItemsEvent(this.getCraftPlayer(), mainHand.clone(), offHand.clone());
                            super.cserver.getPluginManager().callEvent(swapItemsEvent);
                            if (swapItemsEvent.isCancelled()) {
                                return;
                            }

                            if (swapItemsEvent.getOffHandItem().equals(offHand)) {
                                this.player.setItemInHand(InteractionHand.OFF_HAND, this.player.getItemInHand(InteractionHand.MAIN_HAND));
                            } else {
                                this.player.setItemInHand(InteractionHand.OFF_HAND, CraftItemStack.asNMSCopy(swapItemsEvent.getOffHandItem()));
                            }

                            if (swapItemsEvent.getMainHandItem().equals(mainHand)) {
                                this.player.setItemInHand(InteractionHand.MAIN_HAND, itemInHand1);
                            } else {
                                this.player.setItemInHand(InteractionHand.MAIN_HAND, CraftItemStack.asNMSCopy(swapItemsEvent.getMainHandItem()));
                            }

                            this.player.stopUsingItem();
                            if (GlobalConfiguration.get().unsupportedSettings.updateEquipmentOnPlayerActions) {
                                this.player.detectEquipmentUpdates();
                            }
                        }

                        return;
                    case DROP_ITEM:
                        if (!this.player.isSpectator()) {
                            if (this.lastDropTick != MinecraftServer.currentTick) {
                                this.dropCount = 0;
                                this.lastDropTick = MinecraftServer.currentTick;
                            } else {
                                this.dropCount++;
                                if (this.dropCount >= 20) {
                                    LOGGER.warn(this.player.getScoreboardName() + " dropped their items too quickly!");
                                    this.disconnect(Component.literal("You dropped your items too quickly (Hacking?)"), Cause.ILLEGAL_ACTION);
                                    return;
                                }
                            }

                            this.player.drop(false);
                            if (GlobalConfiguration.get().unsupportedSettings.updateEquipmentOnPlayerActions) {
                                this.player.detectEquipmentUpdates();
                            }
                        }

                        return;
                    case DROP_ALL_ITEMS:
                        if (!this.player.isSpectator()) {
                            this.player.drop(true);
                            if (GlobalConfiguration.get().unsupportedSettings.updateEquipmentOnPlayerActions) {
                                this.player.detectEquipmentUpdates();
                            }
                        }

                        return;
                    case RELEASE_USE_ITEM:
                        this.player.releaseUsingItem();
                        if (GlobalConfiguration.get().unsupportedSettings.updateEquipmentOnPlayerActions) {
                            this.player.detectEquipmentUpdates();
                        }

                        return;
                    case START_DESTROY_BLOCK:
                    case ABORT_DESTROY_BLOCK:
                    case STOP_DESTROY_BLOCK:
                        if (this.player.level().getChunkIfLoadedImmediately(pos.getX() >> 4, pos.getZ() >> 4) != null
                            && this.player.isWithinBlockInteractionRange(pos, 1.0)) {
                            this.player.gameMode.capturedBlockEntity = false;
                            this.player.gameMode.captureSentBlockEntities = true;
                            this.player
                                .gameMode
                                .handleBlockBreakAction(pos, action, packet.getDirection(), this.player.level().getMaxY(), packet.getSequence());
                            this.ackBlockChangesUpTo(packet.getSequence());
                            this.player.gameMode.captureSentBlockEntities = false;
                            if (this.player.gameMode.capturedBlockEntity) {
                                this.send(new ClientboundBlockChangedAckPacket(this.ackBlockChangesUpTo));
                                this.player.connection.ackBlockChangesUpTo = -1;
                                this.player.gameMode.capturedBlockEntity = false;
                                BlockEntity blockEntity = this.player.level().getBlockEntity(pos);
                                if (blockEntity != null) {
                                    this.player.connection.send(blockEntity.getUpdatePacket());
                                }
                            }

                            if (GlobalConfiguration.get().unsupportedSettings.updateEquipmentOnPlayerActions) {
                                this.player.detectEquipmentUpdates();
                            }

                            return;
                        }

                        this.player.connection.ackBlockChangesUpTo(packet.getSequence());
                        return;
                    default:
                        throw new IllegalArgumentException("Invalid player action");
                }
            }
        }
    }

    private static boolean wasBlockPlacementAttempt(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        } else {
            Item item = stack.getItem();
            return (item instanceof BlockItem || item instanceof BucketItem bucketItem && bucketItem.getContent() != Fluids.EMPTY)
                && !player.getCooldowns().isOnCooldown(stack);
        }
    }

    private boolean checkLimit(long timestamp) {
        if (!GlobalConfiguration.get().spamLimiter.incomingPacketThreshold.enabled()) {
            return true;
        } else {
            int threshold = GlobalConfiguration.get().spamLimiter.incomingPacketThreshold.intValue();
            if (this.lastLimitedPacket != -1L && timestamp - this.lastLimitedPacket < threshold && this.limitedPackets++ >= 8) {
                return false;
            } else if (this.lastLimitedPacket != -1L && timestamp - this.lastLimitedPacket < threshold) {
                return true;
            } else {
                this.lastLimitedPacket = timestamp;
                this.limitedPackets = 0;
                return true;
            }
        }
    }

    public void handleUseItemOn(ServerboundUseItemOnPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (!this.player.isImmobile()) {
            if (this.checkLimit(packet.timestamp)) {
                if (this.hasClientLoaded()) {
                    this.ackBlockChangesUpTo(packet.getSequence());
                    ServerLevel serverLevel = this.player.level();
                    InteractionHand hand = packet.getHand();
                    ItemStack itemInHand = this.player.getItemInHand(hand);
                    if (itemInHand.isItemEnabled(serverLevel.enabledFeatures())) {
                        BlockHitResult hitResult = packet.getHitResult();
                        Vec3 location = hitResult.getLocation();
                        if (!Double.isFinite(location.x()) || !Double.isFinite(location.y()) || !Double.isFinite(location.z())) {
                            return;
                        }

                        BlockPos blockPos = hitResult.getBlockPos();
                        if (this.player.isWithinBlockInteractionRange(blockPos, 1.0)) {
                            Vec3 vec3 = location.subtract(Vec3.atCenterOf(blockPos));
                            double d = 1.0000001;
                            if (Math.abs(vec3.x()) < 1.0000001 && Math.abs(vec3.y()) < 1.0000001 && Math.abs(vec3.z()) < 1.0000001) {
                                Direction direction = hitResult.getDirection();
                                this.player.resetLastActionTime();
                                int maxY = this.player.level().getMaxY();
                                if (blockPos.getY() > maxY) {
                                    Component component1 = Component.translatable("build.tooHigh", new Object[]{maxY}).withStyle(ChatFormatting.RED);
                                    this.player.sendSystemMessage(component1, true);
                                } else if (this.awaitingPositionFromClient == null
                                    && (
                                        serverLevel.mayInteract(this.player, blockPos)
                                            || serverLevel.paperConfig().spawn.allowUsingSignsInsideSpawnProtection
                                                && serverLevel.getBlockState(blockPos).getBlock() instanceof SignBlock
                                    )) {
                                    this.player.stopUsingItem();
                                    InteractionResult interactionResult = this.player.gameMode.useItemOn(this.player, serverLevel, itemInHand, hand, hitResult);
                                    if (interactionResult.consumesAction()) {
                                        CriteriaTriggers.ANY_BLOCK_USE.trigger(this.player, hitResult.getBlockPos(), itemInHand.copy());
                                    }

                                    if (direction == Direction.UP
                                        && !interactionResult.consumesAction()
                                        && blockPos.getY() >= maxY
                                        && wasBlockPlacementAttempt(this.player, itemInHand)) {
                                        Component component = Component.translatable("build.tooHigh", new Object[]{maxY}).withStyle(ChatFormatting.RED);
                                        this.player.sendSystemMessage(component, true);
                                    } else if (interactionResult instanceof Success success
                                        && success.swingSource() == SwingSource.SERVER
                                        && !this.player.gameMode.interactResult) {
                                        this.player.swing(hand, true);
                                    }
                                } else if (super.server.isUnderSpawnProtection(serverLevel, blockPos, this.player)) {
                                    if (MCUtil.clientPredictsInteraction(this.player, serverLevel.getBlockState(blockPos), itemInHand)) {
                                        this.player.containerMenu.sendAllDataToRemote();
                                    } else {
                                        this.player.containerMenu.forceHeldSlot(hand);
                                    }
                                }

                                this.send(new ClientboundBlockUpdatePacket(serverLevel, blockPos));
                                this.send(new ClientboundBlockUpdatePacket(serverLevel, blockPos.relative(direction)));
                                if (GlobalConfiguration.get().unsupportedSettings.updateEquipmentOnPlayerActions) {
                                    this.player.detectEquipmentUpdates();
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    public void handleUseItem(ServerboundUseItemPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (!this.player.isImmobile()) {
            if (this.checkLimit(packet.timestamp)) {
                if (this.hasClientLoaded()) {
                    this.ackBlockChangesUpTo(packet.getSequence());
                    ServerLevel serverLevel = this.player.level();
                    InteractionHand hand = packet.getHand();
                    ItemStack itemInHand = this.player.getItemInHand(hand);
                    this.player.resetLastActionTime();
                    if (!itemInHand.isEmpty() && itemInHand.isItemEnabled(serverLevel.enabledFeatures())) {
                        float f = Mth.wrapDegrees(packet.getYRot());
                        float f1 = Mth.wrapDegrees(packet.getXRot());
                        if (f1 != this.player.getXRot() || f != this.player.getYRot()) {
                            this.player.absSnapRotationTo(f, f1);
                        }

                        double x = this.player.getX();
                        double eyeY = this.player.getEyeY();
                        double z = this.player.getZ();
                        Vec3 from = new Vec3(x, eyeY, z);
                        float f3 = Mth.cos(-f * (float) (Math.PI / 180.0) - (float) Math.PI);
                        float f4 = Mth.sin(-f * (float) (Math.PI / 180.0) - (float) Math.PI);
                        float f5 = -Mth.cos(-f1 * (float) (Math.PI / 180.0));
                        float f6 = Mth.sin(-f1 * (float) (Math.PI / 180.0));
                        float f7 = f4 * f5;
                        float f8 = f3 * f5;
                        double d3 = this.player.blockInteractionRange();
                        Vec3 to = from.add(f7 * d3, f6 * d3, f8 * d3);
                        BlockHitResult hitResult = this.player.level().clip(new ClipContext(from, to, Block.OUTLINE, Fluid.NONE, this.player));
                        boolean cancelled;
                        if (hitResult != null && hitResult.getType() == Type.BLOCK) {
                            if (this.player.gameMode.firedInteract
                                && this.player.gameMode.interactPosition.equals(hitResult.getBlockPos())
                                && this.player.gameMode.interactHand == hand
                                && ItemStack.isSameItemSameComponents(this.player.gameMode.interactItemStack, itemInHand)) {
                                cancelled = this.player.gameMode.interactResult;
                            } else {
                                PlayerInteractEvent event = CraftEventFactory.callPlayerInteractEvent(
                                    this.player,
                                    org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK,
                                    hitResult.getBlockPos(),
                                    hitResult.getDirection(),
                                    itemInHand,
                                    true,
                                    hand,
                                    hitResult.getLocation()
                                );
                                cancelled = event.useItemInHand() == Result.DENY;
                            }

                            this.player.gameMode.firedInteract = false;
                        } else {
                            PlayerInteractEvent event = CraftEventFactory.callPlayerInteractEvent(
                                this.player, org.bukkit.event.block.Action.RIGHT_CLICK_AIR, itemInHand, hand
                            );
                            cancelled = event.useItemInHand() == Result.DENY;
                        }

                        if (cancelled) {
                            this.player.resyncUsingItem(this.player);
                            if (MCUtil.clientPredictsInteraction(this.player, Blocks.AIR.defaultBlockState(), itemInHand)) {
                                this.player.containerMenu.sendAllDataToRemote();
                            } else {
                                this.player.containerMenu.forceHeldSlotAndArmor(hand);
                            }

                            return;
                        }

                        itemInHand = this.player.getItemInHand(hand);
                        if (itemInHand.isEmpty()) {
                            return;
                        }

                        if (this.player.gameMode.useItem(this.player, serverLevel, itemInHand, hand) instanceof Success success
                            && success.swingSource() == SwingSource.SERVER) {
                            this.player.swing(hand, true);
                        }
                    }
                }
            }
        }
    }

    public void handleTeleportToEntityPacket(ServerboundTeleportToEntityPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.player.isSpectator()) {
            for (ServerLevel serverLevel : super.server.getAllLevels()) {
                Entity entity = packet.getEntity(serverLevel);
                if (entity != null) {
                    this.player
                        .teleportTo(
                            serverLevel,
                            entity.getX(),
                            entity.getY(),
                            entity.getZ(),
                            Set.of(),
                            entity.getYRot(),
                            entity.getXRot(),
                            true,
                            TeleportCause.SPECTATE
                        );
                    return;
                }
            }
        }
    }

    public void handlePaddleBoat(ServerboundPaddleBoatPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.player.getControlledVehicle() instanceof AbstractBoat abstractBoat) {
            abstractBoat.setPaddleState(packet.getLeft(), packet.getRight());
        }
    }

    @Override
    public void onDisconnect(DisconnectionDetails details) {
        if (!super.processedDisconnect) {
            super.processedDisconnect = true;
            LOGGER.info("{} lost connection: {}", this.player.getPlainTextName(), details.reason().getString());
            net.kyori.adventure.text.Component quitMessage = details.quitMessage()
                .<net.kyori.adventure.text.Component>map(PaperAdventure::asAdventure)
                .orElse(null);
            this.removePlayerFromWorld(quitMessage);
            super.onDisconnect(details);
        }
    }

    private void removePlayerFromWorld() {
        this.removePlayerFromWorld(null);
    }

    private void removePlayerFromWorld(net.kyori.adventure.text.@Nullable Component quitMessage) {
        this.chatMessageChain.close();
        this.player.disconnect();
        quitMessage = quitMessage == null ? super.server.getPlayerList().remove(this.player) : super.server.getPlayerList().remove(this.player, quitMessage);
        if (quitMessage != null && !quitMessage.equals(net.kyori.adventure.text.Component.empty())) {
            super.server.getPlayerList().broadcastSystemMessage(PaperAdventure.asVanilla(quitMessage), false);
        }

        this.player.getTextFilter().leave();
    }

    public void ackBlockChangesUpTo(int sequence) {
        if (sequence < 0) {
            this.disconnect(Component.literal("Expected packet sequence nr >= 0"), Cause.ILLEGAL_ACTION);
            throw new IllegalArgumentException("Expected packet sequence nr >= 0");
        } else {
            this.ackBlockChangesUpTo = Math.max(sequence, this.ackBlockChangesUpTo);
        }
    }

    public void handleSetCarriedItem(ServerboundSetCarriedItemPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (!this.player.isImmobile()) {
            if (packet.getSlot() >= 0 && packet.getSlot() < Inventory.getSelectionSize()) {
                if (packet.getSlot() == this.player.getInventory().getSelectedSlot()) {
                    return;
                }

                PlayerItemHeldEvent event = new PlayerItemHeldEvent(this.getCraftPlayer(), this.player.getInventory().getSelectedSlot(), packet.getSlot());
                super.cserver.getPluginManager().callEvent(event);
                if (event.isCancelled()) {
                    this.send(new ClientboundSetHeldSlotPacket(this.player.getInventory().getSelectedSlot()));
                    this.player.resetLastActionTime();
                    return;
                }

                if (this.player.getInventory().getSelectedSlot() != packet.getSlot() && this.player.getUsedItemHand() == InteractionHand.MAIN_HAND) {
                    this.player.stopUsingItem();
                }

                this.player.getInventory().setSelectedSlot(packet.getSlot());
                this.player.resetLastActionTime();
                if (GlobalConfiguration.get().unsupportedSettings.updateEquipmentOnPlayerActions) {
                    this.player.detectEquipmentUpdates();
                }
            } else {
                if (!UlyxConfig.isFixesDisableInvalidItemWarn()) {
                    LOGGER.warn("{} tried to set an invalid carried item", this.player.getPlainTextName());
                }

                this.disconnect(Component.literal("Invalid hotbar selection (Hacking?)"), Cause.ILLEGAL_ACTION);
            }
        }
    }

    public void handleChat(ServerboundChatPacket packet) {
        if (!super.server.isStopped()) {
            Optional<LastSeenMessages> optional = this.unpackAndApplyLastSeen(packet.lastSeenMessages());
            if (!optional.isEmpty()) {
                this.tryHandleChat(
                    packet.message(),
                    false,
                    () -> {
                        PlayerChatMessage signedMessage;
                        try {
                            signedMessage = this.getSignedMessage(packet, optional.get());
                        } catch (DecodeException var7) {
                            this.handleMessageDecodeFailure(var7);
                            return;
                        }

                        Executor ulyxChatTextFilteringExecutor;
                        if (UlyxConfig.isPerformanceVirtualThreadsEnabled() && UlyxConfig.isPerformanceVirtualThreadsChatTextFiltering()) {
                            ulyxChatTextFilteringExecutor = UlyxVirtualThreadDispatcher.chatTextFilteringExecutor();
                        } else {
                            ulyxChatTextFilteringExecutor = super.server.chatExecutor;
                        }

                        CompletableFuture<FilteredText> completableFuture = this.filterTextPacket(signedMessage.signedContent())
                            .thenApplyAsync(Function.identity(), ulyxChatTextFilteringExecutor);
                        CompletableFuture<Component> componentFuture = super.server
                            .getChatDecorator()
                            .decorate(this.player, null, signedMessage.decoratedContent());
                        this.chatMessageChain
                            .append(
                                CompletableFuture.allOf(completableFuture, componentFuture),
                                $ -> {
                                    PlayerChatMessage playerChatMessage = signedMessage.withUnsignedContent(componentFuture.join())
                                        .filter(completableFuture.join().mask());
                                    this.broadcastChatMessage(playerChatMessage);
                                }
                            );
                    },
                    false
                );
            }
        }
    }

    public void handleChatCommand(ServerboundChatCommandPacket packet) {
        this.tryHandleChat(packet.command(), true, () -> {
            if (!this.player.hasDisconnected()) {
                this.performUnsignedChatCommand(packet.command());
                this.detectRateSpam("/" + packet.command());
            }
        }, true);
    }

    private void performUnsignedChatCommand(String command) {
        String prefixedCommand = "/" + command;
        if (SpigotConfig.logCommands) {
            if (UlyxConfig.isPerformanceVirtualThreadsEnabled() && UlyxConfig.isPerformanceVirtualThreadsCommandLogging()) {
                UlyxVirtualThreadDispatcher.executeCommandLogging(
                    () -> LOGGER.info("{} issued server command: {}", this.player.getScoreboardName(), prefixedCommand)
                );
            } else {
                LOGGER.info("{} issued server command: {}", this.player.getScoreboardName(), prefixedCommand);
            }
        }

        PlayerCommandPreprocessEvent event = new PlayerCommandPreprocessEvent(this.getCraftPlayer(), prefixedCommand, new LazyPlayerSet(super.server));
        super.cserver.getPluginManager().callEvent(event);
        if (!event.isCancelled()) {
            command = event.getMessage().substring(1);
            ParseResults<CommandSourceStack> parseResults = this.parseCommand(command);
            if (super.server.enforceSecureProfile() && SignableCommand.hasSignableArguments(parseResults)) {
                LOGGER.error(
                    "Received unsigned command packet from {}, but the command requires signable arguments: {}", this.player.getGameProfile().name(), command
                );
                this.player.sendSystemMessage(INVALID_COMMAND_SIGNATURE);
            } else {
                super.server.getCommands().performCommand(parseResults, command);
            }
        }
    }

    public void handleSignedChatCommand(ServerboundChatCommandSignedPacket packet) {
        Optional<LastSeenMessages> optional = this.unpackAndApplyLastSeen(packet.lastSeenMessages());
        if (!optional.isEmpty()) {
            this.tryHandleChat(packet.command(), true, () -> {
                if (!this.player.hasDisconnected()) {
                    this.performSignedChatCommand(packet, optional.get());
                    this.detectRateSpam("/" + packet.command());
                }
            }, true);
        }
    }

    private void performSignedChatCommand(ServerboundChatCommandSignedPacket packet, LastSeenMessages lastSeenMessages) {
        String command = "/" + packet.command();
        if (SpigotConfig.logCommands) {
            if (UlyxConfig.isPerformanceVirtualThreadsEnabled() && UlyxConfig.isPerformanceVirtualThreadsCommandLogging()) {
                final String loggedCommand = command;
                UlyxVirtualThreadDispatcher.executeCommandLogging(() -> LOGGER.info("{} issued server command: {}", this.player.getScoreboardName(), loggedCommand));
            } else {
                LOGGER.info("{} issued server command: {}", this.player.getScoreboardName(), command);
            }
        }

        PlayerCommandPreprocessEvent event = new PlayerCommandPreprocessEvent(this.getCraftPlayer(), command, new LazyPlayerSet(super.server));
        super.cserver.getPluginManager().callEvent(event);
        command = event.getMessage().substring(1);
        ParseResults<CommandSourceStack> parseResults = this.parseCommand(packet.command());

        Map<String, PlayerChatMessage> map;
        try {
            map = this.collectSignedArguments(packet, SignableCommand.of(parseResults), lastSeenMessages);
        } catch (DecodeException var8) {
            this.handleMessageDecodeFailure(var8);
            return;
        }

        if (!event.isCancelled()) {
            if (!command.equals(packet.command())) {
                parseResults = this.parseCommand(command);
                map = Collections.emptyMap();
            }

            CommandSigningContext commandSigningContext = new SignedArguments(map);
            parseResults = Commands.mapSource(
                parseResults, commandSourceStack -> commandSourceStack.withSigningContext(commandSigningContext, this.chatMessageChain)
            );
            super.server.getCommands().performCommand(parseResults, command);
        }
    }

    private void handleMessageDecodeFailure(DecodeException exception) {
        LOGGER.warn("Failed to update secure chat state for {}: '{}'", this.player.getGameProfile().name(), exception.getComponent().getString());
        this.player.sendSystemMessage(exception.getComponent().copy().withStyle(ChatFormatting.RED));
    }

    private <S> Map<String, PlayerChatMessage> collectSignedArguments(
        ServerboundChatCommandSignedPacket packet, SignableCommand<S> command, LastSeenMessages lastSeenMessages
    ) throws DecodeException {
        List<Entry> list = packet.argumentSignatures().entries();
        List<Argument<S>> list1 = command.arguments();
        if (list.isEmpty()) {
            return this.collectUnsignedArguments(list1);
        } else {
            Map<String, PlayerChatMessage> map = new Object2ObjectOpenHashMap();

            for (Entry entry : list) {
                Argument<S> argument = command.getArgument(entry.name());
                if (argument == null) {
                    this.signedMessageDecoder.setChainBroken();
                    throw createSignedArgumentMismatchException(packet.command(), list, list1);
                }

                SignedMessageBody signedMessageBody = new SignedMessageBody(argument.value(), packet.timeStamp(), packet.salt(), lastSeenMessages);
                map.put(argument.name(), this.signedMessageDecoder.unpack(entry.signature(), signedMessageBody));
            }

            for (Argument<S> argument1 : list1) {
                if (!map.containsKey(argument1.name())) {
                    throw createSignedArgumentMismatchException(packet.command(), list, list1);
                }
            }

            return map;
        }
    }

    private <S> Map<String, PlayerChatMessage> collectUnsignedArguments(List<Argument<S>> arguments) throws DecodeException {
        Map<String, PlayerChatMessage> map = new HashMap<>();

        for (Argument<S> argument : arguments) {
            SignedMessageBody signedMessageBody = SignedMessageBody.unsigned(argument.value());
            map.put(argument.name(), this.signedMessageDecoder.unpack(null, signedMessageBody));
        }

        return map;
    }

    private static <S> DecodeException createSignedArgumentMismatchException(String command, List<Entry> signedArguments, List<Argument<S>> unsignedArguments) {
        String string = signedArguments.stream().<CharSequence>map(Entry::name).collect(Collectors.joining(", "));
        String string1 = unsignedArguments.stream().<CharSequence>map(Argument::name).collect(Collectors.joining(", "));
        LOGGER.error(
            "Signed command mismatch between server and client ('{}'): got [{}] from client, but expected [{}]", new Object[]{command, string, string1}
        );
        return new DecodeException(INVALID_COMMAND_SIGNATURE);
    }

    private ParseResults<CommandSourceStack> parseCommand(String command) {
        CommandDispatcher<CommandSourceStack> dispatcher = super.server.getCommands().getDispatcher();
        return dispatcher.parse(command, this.player.createCommandSourceStack());
    }

    private void tryHandleChat(String message, boolean bypassHiddenChat, Runnable handler, boolean sync) {
        if (isChatMessageIllegal(message)) {
            this.disconnectAsync(Component.translatable("multiplayer.disconnect.illegal_characters"), Cause.ILLEGAL_CHARACTERS);
        } else if (!this.player.isRemoved() && (bypassHiddenChat || this.player.getChatVisibility() != ChatVisiblity.HIDDEN)) {
            this.player.resetLastActionTime();
            if (sync) {
                if (UlyxConfig.isPerformanceVirtualThreadsEnabled() && UlyxConfig.isPerformanceVirtualThreadsCommandSending()) {
                    UlyxVirtualThreadDispatcher.executeCommandSending(() -> super.server.execute(handler));
                } else {
                    super.server.execute(handler);
                }
            } else {
                handler.run();
            }
        } else {
            this.send(new ClientboundSystemChatPacket(Component.translatable("chat.disabled.options").withStyle(ChatFormatting.RED), false));
        }
    }

    private Optional<LastSeenMessages> unpackAndApplyLastSeen(Update update) {
        synchronized (this.lastSeenMessages) {
            Optional var10000;
            try {
                LastSeenMessages lastSeenMessages = this.lastSeenMessages.applyUpdate(update);
                var10000 = Optional.of(lastSeenMessages);
            } catch (ValidationException var6) {
                LOGGER.error("Failed to validate message acknowledgements from {}: {}", this.player.getPlainTextName(), var6.getMessage());
                this.disconnectAsync(CHAT_VALIDATION_FAILED, Cause.CHAT_VALIDATION_FAILED);
                return Optional.empty();
            }

            return var10000;
        }
    }

    public static boolean isChatMessageIllegal(String message) {
        for (int i = 0; i < message.length(); i++) {
            if (!StringUtil.isAllowedChatCharacter(message.charAt(i))) {
                return true;
            }
        }

        return false;
    }

    public void chat(String msg, PlayerChatMessage original, boolean async) {
        if (!msg.isEmpty() && this.player.getChatVisibility() != ChatVisiblity.HIDDEN) {
            if (this.player.getChatVisibility() != ChatVisiblity.SYSTEM) {
                if (!async && !Bukkit.isPrimaryThread()) {
                    AsyncCatcher.catchOp("Asynchronous player chat is not allowed here");
                }

                new ChatProcessor(super.server, this.player, original, async).process();
            }
        }
    }

    @Deprecated
    public void handleCommand(String command) {
        if (command.startsWith("/")) {
            command = command.substring(1);
        }

        this.performUnsignedChatCommand(command);
    }

    private PlayerChatMessage getSignedMessage(ServerboundChatPacket packet, LastSeenMessages lastSeenMessages) throws DecodeException {
        SignedMessageBody signedMessageBody = new SignedMessageBody(packet.message(), packet.timeStamp(), packet.salt(), lastSeenMessages);
        return this.signedMessageDecoder.unpack(packet.signature(), signedMessageBody);
    }

    private void broadcastChatMessage(PlayerChatMessage message) {
        String rawMessage = message.signedContent();
        if (rawMessage.isEmpty()) {
            LOGGER.warn("{} tried to send an empty message", this.player.getScoreboardName());
        } else if (this.getCraftPlayer().isConversing()) {
            super.server.processQueue.add(() -> this.getCraftPlayer().acceptConversationInput(rawMessage));
        } else if (this.player.getChatVisibility() == ChatVisiblity.SYSTEM) {
            this.send(new ClientboundSystemChatPacket(Component.translatable("chat.cannotSend").withStyle(ChatFormatting.RED), false));
        } else {
            this.chat(rawMessage, message, true);
        }

        this.detectRateSpam(rawMessage);
    }

    private void detectRateSpam(String message) {
        if (SpigotConfig.enableSpamExclusions) {
            for (String exclude : SpigotConfig.spamExclusions) {
                if (exclude != null && message.startsWith(exclude)) {
                    return;
                }
            }
        }

        if (!this.chatSpamThrottler.isIncrementAndUnderThreshold()
            && !super.server.getPlayerList().isOp(this.player.nameAndId())
            && !super.server.isSingleplayerOwner(this.player.nameAndId())) {
            this.disconnectAsync(Component.translatable("disconnect.spam"), Cause.SPAM);
        }
    }

    public void handleChatAck(ServerboundChatAckPacket packet) {
        synchronized (this.lastSeenMessages) {
            try {
                this.lastSeenMessages.applyOffset(packet.offset());
            } catch (ValidationException var5) {
                LOGGER.error("Failed to validate message acknowledgement offset from {}: {}", this.player.getPlainTextName(), var5.getMessage());
                this.disconnectAsync(CHAT_VALIDATION_FAILED, Cause.CHAT_VALIDATION_FAILED);
            }
        }
    }

    public void handleAnimate(ServerboundSwingPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (!this.player.isImmobile()) {
            this.player.resetLastActionTime();
            float f1 = this.player.getXRot();
            float f2 = this.player.getYRot();
            double d0 = this.player.getX();
            double d1 = this.player.getY() + this.player.getEyeHeight();
            double d2 = this.player.getZ();
            Location origin = new Location(this.player.level().getWorld(), d0, d1, d2, f2, f1);
            double d3 = Math.max(this.player.blockInteractionRange(), this.player.entityInteractionRange());
            RayTraceResult result = this.player
                .level()
                .getWorld()
                .rayTrace(
                    origin,
                    origin.getDirection(),
                    d3,
                    FluidCollisionMode.NEVER,
                    false,
                    0.0,
                    entity -> {
                        Entity handle = ((CraftEntity)entity).getHandle();
                        return entity != this.player.getBukkitEntity()
                            && this.player.getBukkitEntity().canSee(entity)
                            && !handle.isSpectator()
                            && handle.isPickable()
                            && !handle.isPassengerOfSameVehicle(this.player);
                    }
                );
            if (result == null) {
                CraftEventFactory.callPlayerInteractEvent(
                    this.player, org.bukkit.event.block.Action.LEFT_CLICK_AIR, this.player.getInventory().getSelectedItem(), InteractionHand.MAIN_HAND
                );
            } else {
                GameType gameType = this.player.gameMode.getGameModeForPlayer();
                if (gameType == GameType.ADVENTURE && result.getHitBlock() != null) {
                    CraftEventFactory.callPlayerInteractEvent(
                        this.player,
                        org.bukkit.event.block.Action.LEFT_CLICK_BLOCK,
                        ((CraftBlock)result.getHitBlock()).getPosition(),
                        CraftBlock.blockFaceToNotch(result.getHitBlockFace()),
                        this.player.getInventory().getSelectedItem(),
                        InteractionHand.MAIN_HAND
                    );
                } else if (gameType != GameType.CREATIVE
                    && result.getHitEntity() != null
                    && origin.toVector().distanceSquared(result.getHitPosition()) > this.player.entityInteractionRange() * this.player.entityInteractionRange()
                    )
                 {
                    CraftEventFactory.callPlayerInteractEvent(
                        this.player, org.bukkit.event.block.Action.LEFT_CLICK_AIR, this.player.getInventory().getSelectedItem(), InteractionHand.MAIN_HAND
                    );
                }
            }

            PlayerArmSwingEvent event = new PlayerArmSwingEvent(this.getCraftPlayer(), CraftEquipmentSlot.getHand(packet.getHand()));
            super.cserver.getPluginManager().callEvent(event);
            if (!event.isCancelled()) {
                if (!UlyxConfig.isPerformancePacketReducerEnabled()
                    || !UlyxConfig.isPerformancePacketReducerReduceHandSwingUpdates()
                    || this.ulyxLastSentSwingTick != MinecraftServer.currentTick) {
                    this.ulyxLastSentSwingTick = MinecraftServer.currentTick;
                    this.player.swing(packet.getHand());
                }
            }
        }
    }

    public void handlePlayerCommand(ServerboundPlayerCommandPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.hasClientLoaded()) {
            if (!this.player.isRemoved()) {
                switch (packet.getAction()) {
                    case START_SPRINTING:
                    case STOP_SPRINTING:
                        PlayerToggleSprintEvent event = new PlayerToggleSprintEvent(
                            this.getCraftPlayer(),
                            packet.getAction() == net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.START_SPRINTING
                        );
                        super.cserver.getPluginManager().callEvent(event);
                        if (event.isCancelled()) {
                            return;
                        }
                    default:
                        this.player.resetLastActionTime();
                        switch (packet.getAction()) {
                            case START_SPRINTING:
                                this.player.setSprinting(true);
                                return;
                            case STOP_SPRINTING:
                                this.player.setSprinting(false);
                                return;
                            case STOP_SLEEPING:
                                if (this.player.isSleeping()) {
                                    this.player.stopSleepInBed(false, true);
                                    this.awaitingPositionFromClient = this.player.position();
                                }

                                return;
                            case START_RIDING_JUMP:
                                if (this.player.getControlledVehicle() instanceof PlayerRideableJumping playerRideableJumping) {
                                    int data = packet.getData();
                                    if (playerRideableJumping.canJump() && data > 0) {
                                        playerRideableJumping.handleStartJump(data);
                                        return;
                                    }
                                }

                                return;
                            case STOP_RIDING_JUMP:
                                if (this.player.getControlledVehicle() instanceof PlayerRideableJumping playerRideableJumping) {
                                    playerRideableJumping.handleStopJump();
                                }

                                return;
                            case OPEN_INVENTORY:
                                if (this.player.getVehicle() instanceof HasCustomInventoryScreen hasCustomInventoryScreen) {
                                    hasCustomInventoryScreen.openCustomInventoryScreen(this.player);
                                }

                                return;
                            case START_FALL_FLYING:
                                if (!this.player.tryToStartFallFlying()) {
                                    this.player.stopFallFlying();
                                }

                                return;
                            default:
                                throw new IllegalArgumentException("Invalid client command!");
                        }
                }
            }
        }
    }

    public void sendPlayerChatMessage(PlayerChatMessage chatMessage, Bound boundChatType) {
        if (!this.getCraftPlayer().canSeePlayer(chatMessage.link().sender())) {
            this.sendDisguisedChatMessage(chatMessage.decoratedContent(), boundChatType);
        } else {
            synchronized (this.messageSignatureCache) {
                this.send(
                    new ClientboundPlayerChatPacket(
                        this.nextChatIndex++,
                        chatMessage.link().sender(),
                        chatMessage.link().index(),
                        chatMessage.signature(),
                        chatMessage.signedBody().pack(this.messageSignatureCache),
                        chatMessage.unsignedContent(),
                        chatMessage.filterMask(),
                        boundChatType
                    )
                );
                MessageSignature messageSignature = chatMessage.signature();
                if (messageSignature != null) {
                    this.messageSignatureCache.push(chatMessage.signedBody(), chatMessage.signature());
                    int i;
                    synchronized (this.lastSeenMessages) {
                        this.lastSeenMessages.addPending(messageSignature);
                        i = this.lastSeenMessages.trackedMessagesCount();
                    }

                    if (i > 4096 && !UlyxConfig.isFixesDisableUnacknowledgedChatKick()) {
                        this.disconnectAsync(Component.translatable("multiplayer.disconnect.too_many_pending_chats"), Cause.TOO_MANY_PENDING_CHATS);
                    }
                }
            }
        }
    }

    public void sendDisguisedChatMessage(Component message, Bound boundChatType) {
        this.send(new ClientboundDisguisedChatPacket(message, boundChatType));
    }

    public SocketAddress getRemoteAddress() {
        return super.connection.getRemoteAddress();
    }

    public SocketAddress getRawAddress() {
        return (SocketAddress)(super.connection.channel.remoteAddress() == null
            ? new InetSocketAddress(InetAddress.getLoopbackAddress(), 0)
            : super.connection.channel.remoteAddress());
    }

    public void switchToConfig() {
        this.waitingForSwitchToConfig = true;
        this.removePlayerFromWorld();
        this.send(ClientboundStartConfigurationPacket.INSTANCE);
        super.connection.setupOutboundProtocol(ConfigurationProtocols.CLIENTBOUND);
    }

    public void handlePingRequest(ServerboundPingRequestPacket packet) {
        super.connection.send(new ClientboundPongResponsePacket(packet.getTime()));
    }

    public void handleInteract(final ServerboundInteractPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (!this.player.isImmobile()) {
            if (this.hasClientLoaded()) {
                final ServerLevel serverLevel = this.player.level();
                final Entity target = packet.getTarget(serverLevel);
                if (target == this.player && !this.player.isSpectator()) {
                    this.disconnect(Component.literal("Cannot interact with self!"), Cause.SELF_INTERACTION);
                    return;
                }

                this.player.resetLastActionTime();
                this.player.setShiftKeyDown(packet.isUsingSecondaryAction());
                if (target != null) {
                    if (!serverLevel.getWorldBorder().isWithinBounds(target.blockPosition())) {
                        return;
                    }

                    AABB boundingBox = target.getBoundingBox();
                    double ulyxInteractionRange = GlobalConfiguration.get().misc.clientInteractionLeniencyDistance.or(3.0);
                    if (UlyxConfig.isCombatAlternativeHitRegistration()) {
                        ulyxInteractionRange = Math.max(ulyxInteractionRange, 4.0);
                        boundingBox = boundingBox.inflate(0.1);
                    }

                    if (packet.isWithinRange(this.player, boundingBox, ulyxInteractionRange)) {
                        packet.dispatch(
                            new Handler() {
                                private void performInteraction(
                                    InteractionHand hand, ServerGamePacketListenerImpl.EntityInteraction entityInteraction, PlayerInteractEntityEvent event
                                ) {
                                    ItemStack itemInHand = ServerGamePacketListenerImpl.this.player.getItemInHand(hand);
                                    if (itemInHand.isItemEnabled(serverLevel.enabledFeatures())) {
                                        ItemStack itemStack = itemInHand.copy();
                                        Item itemType = itemInHand.getItem();
                                        boolean triggerLeashUpdate = itemStack.is(Items.LEAD) && target instanceof Leashable;
                                        ServerGamePacketListenerImpl.super.cserver.getPluginManager().callEvent(event);
                                        boolean resendData = event.isCancelled() || !ServerGamePacketListenerImpl.this.player.getItemInHand(hand).is(itemType);
                                        if (itemType == Items.WATER_BUCKET && target instanceof Bucketable && target instanceof LivingEntity && resendData) {
                                            target.resendPossiblyDesyncedEntityData(ServerGamePacketListenerImpl.this.player);
                                        }

                                        if (resendData) {
                                            if (MCUtil.clientPredictsInteraction(ServerGamePacketListenerImpl.this.player, target, itemInHand)) {
                                                ServerGamePacketListenerImpl.this.player.containerMenu.sendAllDataToRemote();
                                            } else {
                                                ServerGamePacketListenerImpl.this.player.containerMenu.forceHeldSlot(hand);
                                            }
                                        }

                                        if (triggerLeashUpdate && resendData) {
                                            ServerGamePacketListenerImpl.this.send(
                                                new ClientboundSetEntityLinkPacket(target, ((Leashable)target).getLeashHolder())
                                            );
                                        }

                                        if (resendData) {
                                            target.refreshEntityData(ServerGamePacketListenerImpl.this.player);
                                            if (!(target instanceof Allay) && !(target instanceof AbstractHorse)) {
                                                ServerGamePacketListenerImpl.this.player.containerMenu.forceHeldSlot(hand);
                                            } else {
                                                ServerGamePacketListenerImpl.this.send(
                                                    new ClientboundSetEquipmentPacket(
                                                        target.getId(),
                                                        Arrays.stream(EquipmentSlot.values())
                                                            .map(slot -> Pair.of(slot, ((LivingEntity)target).getItemBySlot(slot).copy()))
                                                            .collect(Collectors.toList()),
                                                        true
                                                    )
                                                );
                                                ServerGamePacketListenerImpl.this.player.containerMenu.sendAllDataToRemote();
                                            }
                                        }

                                        if (event.isCancelled()) {
                                            return;
                                        }

                                        if (entityInteraction.run(ServerGamePacketListenerImpl.this.player, target, hand) instanceof Success success) {
                                            ItemStack itemStack1 = success.wasItemInteraction() ? itemStack : ItemStack.EMPTY;
                                            CriteriaTriggers.PLAYER_INTERACTED_WITH_ENTITY
                                                .trigger(ServerGamePacketListenerImpl.this.player, itemStack1, target);
                                            if (success.swingSource() == SwingSource.SERVER) {
                                                ServerGamePacketListenerImpl.this.player.swing(hand, true);
                                            }
                                        }
                                    }
                                }

                                public void onInteraction(InteractionHand hand) {
                                    this.performInteraction(
                                        hand,
                                        net.minecraft.world.entity.player.Player::interactOn,
                                        new PlayerInteractEntityEvent(
                                            ServerGamePacketListenerImpl.this.getCraftPlayer(), target.getBukkitEntity(), CraftEquipmentSlot.getHand(hand)
                                        )
                                    );
                                }

                                public void onInteraction(InteractionHand hand, Vec3 interactionLocation) {
                                    this.performInteraction(
                                        hand,
                                        (player, entity, interactionHand) -> entity.interactAt(player, interactionLocation, interactionHand),
                                        new PlayerInteractAtEntityEvent(
                                            ServerGamePacketListenerImpl.this.getCraftPlayer(),
                                            target.getBukkitEntity(),
                                            CraftVector.toBukkit(interactionLocation),
                                            CraftEquipmentSlot.getHand(hand)
                                        )
                                    );
                                }

                                public void onAttack() {
                                    if (!(target instanceof ItemEntity)
                                        && !(target instanceof ExperienceOrb)
                                        && (target != ServerGamePacketListenerImpl.this.player || ServerGamePacketListenerImpl.this.player.isSpectator())
                                        && !(target instanceof AbstractArrow abstractArrow && !abstractArrow.isAttackable())) {
                                        ItemStack itemInHand = ServerGamePacketListenerImpl.this.player.getItemInHand(InteractionHand.MAIN_HAND);
                                        if (itemInHand.isItemEnabled(serverLevel.enabledFeatures())
                                            && !ServerGamePacketListenerImpl.this.player.cannotAttackWithItem(itemInHand, 5)) {
                                            PiercingWeapon piercingWeapon = (PiercingWeapon)itemInHand.get(DataComponents.PIERCING_WEAPON);
                                            if (piercingWeapon != null) {
                                                piercingWeapon.attack(ServerGamePacketListenerImpl.this.player, EquipmentSlot.MAINHAND);
                                            } else {
                                                ServerGamePacketListenerImpl.this.player.attack(target);
                                            }
                                        }
                                    } else {
                                        ServerGamePacketListenerImpl.this.disconnect(
                                            Component.translatable("multiplayer.disconnect.invalid_entity_attacked"), Cause.INVALID_ENTITY_ATTACKED
                                        );
                                        ServerGamePacketListenerImpl.LOGGER
                                            .warn("Player {} tried to attack an invalid entity", ServerGamePacketListenerImpl.this.player.getPlainTextName());
                                    }
                                }
                            }
                        );
                    }
                } else {
                    packet.dispatch(
                        new Handler() {
                            public void onInteraction(InteractionHand hand) {
                                CraftEventFactory.callPlayerUseUnknownEntityEvent(ServerGamePacketListenerImpl.this.player, packet, hand, null);
                            }

                            public void onInteraction(InteractionHand hand, Vec3 pos) {
                                CraftEventFactory.callPlayerUseUnknownEntityEvent(ServerGamePacketListenerImpl.this.player, packet, hand, pos);
                            }

                            public void onAttack() {
                                CraftEventFactory.callPlayerUseUnknownEntityEvent(
                                    ServerGamePacketListenerImpl.this.player, packet, InteractionHand.MAIN_HAND, null
                                );
                            }
                        }
                    );
                }

                if (GlobalConfiguration.get().unsupportedSettings.updateEquipmentOnPlayerActions) {
                    this.player.detectEquipmentUpdates();
                }
            }
        }
    }

    public void handleClientCommand(ServerboundClientCommandPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        this.player.resetLastActionTime();
        net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action action = packet.getAction();
        switch (action) {
            case PERFORM_RESPAWN:
                if (this.player.wonGame) {
                    this.player.wonGame = false;
                    this.player = super.server.getPlayerList().respawn(this.player, true, Entity.RemovalReason.CHANGED_DIMENSION, RespawnReason.END_PORTAL);
                    this.resetPosition();
                    this.restartClientLoadTimerAfterRespawn();
                    CriteriaTriggers.CHANGED_DIMENSION.trigger(this.player, Level.END, Level.OVERWORLD);
                } else {
                    if (this.player.getHealth() > 0.0F) {
                        return;
                    }

                    this.player = super.server.getPlayerList().respawn(this.player, false, Entity.RemovalReason.KILLED, RespawnReason.DEATH);
                    this.resetPosition();
                    this.restartClientLoadTimerAfterRespawn();
                    if (super.server.isHardcore()) {
                        this.player.setGameMode(GameType.SPECTATOR, org.bukkit.event.player.PlayerGameModeChangeEvent.Cause.HARDCORE_DEATH, null);
                        this.player.level().getGameRules().set(GameRules.SPECTATORS_GENERATE_CHUNKS, false, this.player.level());
                    }
                }
                break;
            case REQUEST_STATS:
                this.player.getStats().sendStats(this.player);
        }
    }

    public void handleContainerClose(ServerboundContainerClosePacket packet) {
        this.handleContainerClose(packet, Reason.PLAYER);
    }

    public void handleContainerClose(ServerboundContainerClosePacket packet, Reason reason) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (!this.player.isImmobile()) {
            CraftEventFactory.handleInventoryCloseEvent(this.player, reason);
            this.player.doCloseContainer();
        }
    }

    public void handleContainerClick(ServerboundContainerClickPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (!this.player.isImmobile()) {
            this.player.resetLastActionTime();
            if (this.player.containerMenu.containerId == packet.containerId() && this.player.containerMenu.stillValid(this.player)) {
                boolean cancelled = this.player.isSpectator();
                if (!this.player.containerMenu.stillValid(this.player)) {
                    LOGGER.debug("Player {} interacted with invalid menu {}", this.player, this.player.containerMenu);
                } else {
                    int slotNum = packet.slotNum();
                    if (!this.player.containerMenu.isValidSlotIndex(slotNum)) {
                        LOGGER.debug(
                            "Player {} clicked invalid slot index: {}, available slots: {}",
                            new Object[]{this.player.getPlainTextName(), slotNum, this.player.containerMenu.slots.size()}
                        );
                    } else {
                        boolean flag = packet.stateId() != this.player.containerMenu.getStateId();
                        this.player.containerMenu.suppressRemoteUpdates();
                        if (slotNum < -1 && slotNum != -999) {
                            return;
                        }

                        InventoryView inventory = this.player.containerMenu.getBukkitView();
                        SlotType type = inventory.getSlotType(slotNum);
                        ClickType click = ClickType.UNKNOWN;
                        InventoryAction action = InventoryAction.UNKNOWN;
                        switch (packet.clickType()) {
                            case PICKUP:
                                if (packet.buttonNum() == 0) {
                                    click = ClickType.LEFT;
                                } else if (packet.buttonNum() == 1) {
                                    click = ClickType.RIGHT;
                                }

                                if (packet.buttonNum() == 0 || packet.buttonNum() == 1) {
                                    action = InventoryAction.NOTHING;
                                    if (slotNum == -999) {
                                        if (!this.player.containerMenu.getCarried().isEmpty()) {
                                            action = packet.buttonNum() == 0 ? InventoryAction.DROP_ALL_CURSOR : InventoryAction.DROP_ONE_CURSOR;
                                        }
                                    } else if (slotNum < 0) {
                                        action = InventoryAction.NOTHING;
                                    } else {
                                        Slot slot = this.player.containerMenu.getSlot(slotNum);
                                        if (slot != null) {
                                            ItemStack clickedItem = slot.getItem();
                                            ItemStack cursor = this.player.containerMenu.getCarried();
                                            if (clickedItem.isEmpty()) {
                                                if (!cursor.isEmpty()) {
                                                    if (cursor.getItem() instanceof BundleItem
                                                        && cursor.has(DataComponents.BUNDLE_CONTENTS)
                                                        && packet.buttonNum() != 0) {
                                                        action = ((BundleContents)cursor.get(DataComponents.BUNDLE_CONTENTS)).isEmpty()
                                                            ? InventoryAction.NOTHING
                                                            : InventoryAction.PLACE_FROM_BUNDLE;
                                                    } else {
                                                        action = packet.buttonNum() == 0 ? InventoryAction.PLACE_ALL : InventoryAction.PLACE_ONE;
                                                    }
                                                }
                                            } else if (slot.mayPickup(this.player)) {
                                                if (cursor.isEmpty()) {
                                                    if (slot.getItem().getItem() instanceof BundleItem
                                                        && slot.getItem().has(DataComponents.BUNDLE_CONTENTS)
                                                        && packet.buttonNum() != 0) {
                                                        action = ((BundleContents)slot.getItem().get(DataComponents.BUNDLE_CONTENTS)).isEmpty()
                                                            ? InventoryAction.NOTHING
                                                            : InventoryAction.PICKUP_FROM_BUNDLE;
                                                    } else {
                                                        action = packet.buttonNum() == 0 ? InventoryAction.PICKUP_ALL : InventoryAction.PICKUP_HALF;
                                                    }
                                                } else if (slot.mayPlace(cursor)) {
                                                    if (ItemStack.isSameItemSameComponents(clickedItem, cursor)) {
                                                        int toPlace = packet.buttonNum() == 0 ? cursor.getCount() : 1;
                                                        toPlace = Math.min(toPlace, clickedItem.getMaxStackSize() - clickedItem.getCount());
                                                        toPlace = Math.min(toPlace, slot.container.getMaxStackSize() - clickedItem.getCount());
                                                        if (toPlace == 1) {
                                                            action = InventoryAction.PLACE_ONE;
                                                        } else if (toPlace == cursor.getCount()) {
                                                            action = InventoryAction.PLACE_ALL;
                                                        } else if (toPlace < 0) {
                                                            action = toPlace != -1 ? InventoryAction.PICKUP_SOME : InventoryAction.PICKUP_ONE;
                                                        } else if (toPlace != 0) {
                                                            action = InventoryAction.PLACE_SOME;
                                                        }
                                                    } else if (cursor.getCount() <= slot.getMaxStackSize()) {
                                                        if (cursor.getItem() instanceof BundleItem
                                                            && cursor.has(DataComponents.BUNDLE_CONTENTS)
                                                            && packet.buttonNum() == 0) {
                                                            int toPickup = ((BundleContents)cursor.get(DataComponents.BUNDLE_CONTENTS))
                                                                .getMaxAmountToAdd(slot.getItem());
                                                            if (toPickup >= slot.getItem().getCount()) {
                                                                action = InventoryAction.PICKUP_ALL_INTO_BUNDLE;
                                                            } else if (toPickup == 0) {
                                                                action = InventoryAction.NOTHING;
                                                            } else {
                                                                action = InventoryAction.PICKUP_SOME_INTO_BUNDLE;
                                                            }
                                                        } else if (slot.getItem().getItem() instanceof BundleItem
                                                            && slot.getItem().has(DataComponents.BUNDLE_CONTENTS)
                                                            && packet.buttonNum() == 0) {
                                                            int toPickup = ((BundleContents)slot.getItem().get(DataComponents.BUNDLE_CONTENTS))
                                                                .getMaxAmountToAdd(cursor);
                                                            if (toPickup >= cursor.getCount()) {
                                                                action = InventoryAction.PLACE_ALL_INTO_BUNDLE;
                                                            } else if (toPickup == 0) {
                                                                action = InventoryAction.NOTHING;
                                                            } else {
                                                                action = InventoryAction.PLACE_SOME_INTO_BUNDLE;
                                                            }
                                                        } else {
                                                            action = InventoryAction.SWAP_WITH_CURSOR;
                                                        }
                                                    }
                                                } else if (ItemStack.isSameItemSameComponents(cursor, clickedItem)
                                                    && clickedItem.getCount() >= 0
                                                    && clickedItem.getCount() + cursor.getCount() <= cursor.getMaxStackSize()) {
                                                    action = InventoryAction.PICKUP_ALL;
                                                }
                                            }
                                        }
                                    }
                                }
                                break;
                            case QUICK_MOVE:
                                if (packet.buttonNum() == 0) {
                                    click = ClickType.SHIFT_LEFT;
                                } else if (packet.buttonNum() == 1) {
                                    click = ClickType.SHIFT_RIGHT;
                                }

                                if (packet.buttonNum() == 0 || packet.buttonNum() == 1) {
                                    if (slotNum < 0) {
                                        action = InventoryAction.NOTHING;
                                    } else {
                                        Slot slot = this.player.containerMenu.getSlot(slotNum);
                                        if (slot != null && slot.mayPickup(this.player) && slot.hasItem()) {
                                            action = InventoryAction.MOVE_TO_OTHER_INVENTORY;
                                        } else {
                                            action = InventoryAction.NOTHING;
                                        }
                                    }
                                }
                                break;
                            case SWAP:
                                if (packet.buttonNum() >= 0 && packet.buttonNum() < 9 || packet.buttonNum() == 40) {
                                    if (slotNum < 0) {
                                        action = InventoryAction.NOTHING;
                                    } else {
                                        click = packet.buttonNum() == 40 ? ClickType.SWAP_OFFHAND : ClickType.NUMBER_KEY;
                                        Slot clickedSlot = this.player.containerMenu.getSlot(slotNum);
                                        if (clickedSlot.mayPickup(this.player)) {
                                            ItemStack hotbar = this.player.getInventory().getItem(packet.buttonNum());
                                            if ((hotbar.isEmpty() || !clickedSlot.mayPlace(hotbar)) && (!hotbar.isEmpty() || !clickedSlot.hasItem())) {
                                                action = InventoryAction.NOTHING;
                                            } else {
                                                action = InventoryAction.HOTBAR_SWAP;
                                            }
                                        } else {
                                            action = InventoryAction.NOTHING;
                                        }
                                    }
                                }
                                break;
                            case CLONE:
                                if (packet.buttonNum() == 2) {
                                    click = ClickType.MIDDLE;
                                    if (slotNum < 0) {
                                        action = InventoryAction.NOTHING;
                                    } else {
                                        Slot slot = this.player.containerMenu.getSlot(slotNum);
                                        if (slot != null
                                            && slot.hasItem()
                                            && this.player.getAbilities().instabuild
                                            && this.player.containerMenu.getCarried().isEmpty()) {
                                            action = InventoryAction.CLONE_STACK;
                                        } else {
                                            action = InventoryAction.NOTHING;
                                        }
                                    }
                                } else {
                                    click = ClickType.UNKNOWN;
                                    action = InventoryAction.UNKNOWN;
                                }
                                break;
                            case THROW:
                                if (slotNum >= 0) {
                                    if (packet.buttonNum() == 0) {
                                        click = ClickType.DROP;
                                        Slot slot = this.player.containerMenu.getSlot(slotNum);
                                        if (slot != null
                                            && slot.hasItem()
                                            && slot.mayPickup(this.player)
                                            && !slot.getItem().isEmpty()
                                            && slot.getItem().getItem() != Items.AIR) {
                                            action = InventoryAction.DROP_ONE_SLOT;
                                        } else {
                                            action = InventoryAction.NOTHING;
                                        }
                                    } else if (packet.buttonNum() == 1) {
                                        click = ClickType.CONTROL_DROP;
                                        Slot slot = this.player.containerMenu.getSlot(slotNum);
                                        if (slot != null
                                            && slot.hasItem()
                                            && slot.mayPickup(this.player)
                                            && !slot.getItem().isEmpty()
                                            && slot.getItem().getItem() != Items.AIR) {
                                            action = InventoryAction.DROP_ALL_SLOT;
                                        } else {
                                            action = InventoryAction.NOTHING;
                                        }
                                    }
                                } else {
                                    click = ClickType.LEFT;
                                    if (packet.buttonNum() == 1) {
                                        click = ClickType.RIGHT;
                                    }

                                    action = InventoryAction.NOTHING;
                                }
                                break;
                            case QUICK_CRAFT:
                                AbstractContainerMenu containerMenu = this.player.containerMenu;
                                int currentStatus = this.player.containerMenu.quickcraftStatus;
                                int newStatus = AbstractContainerMenu.getQuickcraftHeader(packet.buttonNum());
                                if (currentStatus == 1
                                    && (newStatus == 2 || currentStatus == newStatus)
                                    && !containerMenu.getCarried().isEmpty()
                                    && newStatus != 0
                                    && newStatus != 1
                                    && newStatus == 2
                                    && !this.player.containerMenu.quickcraftSlots.isEmpty()
                                    && this.player.containerMenu.quickcraftSlots.size() == 1) {
                                    int index = containerMenu.quickcraftSlots.iterator().next().index;
                                    containerMenu.resetQuickCraft();
                                    this.handleContainerClick(
                                        new ServerboundContainerClickPacket(
                                            packet.containerId(),
                                            packet.stateId(),
                                            (short)index,
                                            (byte)containerMenu.quickcraftType,
                                            net.minecraft.world.inventory.ClickType.PICKUP,
                                            packet.changedSlots(),
                                            packet.carriedItem()
                                        )
                                    );
                                    return;
                                }

                                this.player.containerMenu.clicked(slotNum, packet.buttonNum(), packet.clickType(), this.player);
                                break;
                            case PICKUP_ALL:
                                click = ClickType.DOUBLE_CLICK;
                                action = InventoryAction.NOTHING;
                                if (slotNum >= 0 && !this.player.containerMenu.getCarried().isEmpty()) {
                                    ItemStack cursor = this.player.containerMenu.getCarried();
                                    action = InventoryAction.NOTHING;
                                    if (inventory.getTopInventory().contains(CraftItemType.minecraftToBukkit(cursor.getItem()))
                                        || inventory.getBottomInventory().contains(CraftItemType.minecraftToBukkit(cursor.getItem()))) {
                                        action = InventoryAction.COLLECT_TO_CURSOR;
                                    }
                                }
                        }

                        if (packet.clickType() != net.minecraft.world.inventory.ClickType.QUICK_CRAFT) {
                            if (this.player.containerMenu.quickcraftStatus != 0) {
                                action = InventoryAction.NOTHING;
                            }

                            InventoryClickEvent event;
                            if (click == ClickType.NUMBER_KEY) {
                                event = new InventoryClickEvent(inventory, type, slotNum, click, action, packet.buttonNum());
                            } else {
                                event = new InventoryClickEvent(inventory, type, slotNum, click, action);
                            }

                            org.bukkit.inventory.Inventory top = inventory.getTopInventory();
                            if (slotNum == 0 && top instanceof CraftingInventory craftingInv) {
                                Recipe recipe = craftingInv.getRecipe();
                                if (recipe != null) {
                                    if (click == ClickType.NUMBER_KEY) {
                                        event = new CraftItemEvent(recipe, inventory, type, slotNum, click, action, packet.buttonNum());
                                    } else {
                                        event = new CraftItemEvent(recipe, inventory, type, slotNum, click, action);
                                    }
                                }
                            }

                            if (slotNum == 3 && top instanceof SmithingInventory smithingInv) {
                                org.bukkit.inventory.ItemStack result = smithingInv.getResult();
                                if (result != null) {
                                    if (click == ClickType.NUMBER_KEY) {
                                        event = new SmithItemEvent(inventory, type, slotNum, click, action, packet.buttonNum());
                                    } else {
                                        event = new SmithItemEvent(inventory, type, slotNum, click, action);
                                    }
                                }
                            }

                            if (slotNum == 2 && top instanceof CartographyInventory cartographyInventory) {
                                org.bukkit.inventory.ItemStack result = cartographyInventory.getResult();
                                if (result != null && !result.isEmpty()) {
                                    if (click == ClickType.NUMBER_KEY) {
                                        event = new CartographyItemEvent(inventory, type, slotNum, click, action, packet.buttonNum());
                                    } else {
                                        event = new CartographyItemEvent(inventory, type, slotNum, click, action);
                                    }
                                }
                            }

                            event.setCancelled(cancelled);
                            AbstractContainerMenu oldContainer = this.player.containerMenu;
                            super.cserver.getPluginManager().callEvent(event);
                            if (this.player.containerMenu != oldContainer) {
                                this.player.containerMenu.resumeRemoteUpdates();
                                this.player.containerMenu.broadcastFullState();
                                return;
                            }

                            if (event.getResult() != Result.DENY) {
                                this.player.containerMenu.clicked(slotNum, packet.buttonNum(), packet.clickType(), this.player);
                            }

                            if (event instanceof CraftItemEvent || event instanceof SmithItemEvent) {
                                this.player.containerMenu.sendAllDataToRemote();
                            }
                        }

                        ObjectIterator var21 = Int2ObjectMaps.fastIterable(packet.changedSlots()).iterator();

                        while (var21.hasNext()) {
                            it.unimi.dsi.fastutil.ints.Int2ObjectMap.Entry<HashedStack> entry = (it.unimi.dsi.fastutil.ints.Int2ObjectMap.Entry<HashedStack>)var21.next();
                            this.player.containerMenu.setRemoteSlotUnsafe(entry.getIntKey(), (HashedStack)entry.getValue());
                        }

                        this.player.containerMenu.setRemoteCarried(packet.carriedItem());
                        this.player.containerMenu.resumeRemoteUpdates();
                        if (flag) {
                            this.player.containerMenu.broadcastFullState();
                        } else {
                            this.player.containerMenu.broadcastChanges();
                        }

                        if (packet.buttonNum() == 40 && this.player.containerMenu != this.player.inventoryMenu) {
                            this.player.containerSynchronizer.sendOffHandSlotChange();
                        }

                        if (GlobalConfiguration.get().unsupportedSettings.updateEquipmentOnPlayerActions) {
                            this.player.detectEquipmentUpdates();
                        }
                    }
                }
            }
        }
    }

    public void handlePlaceRecipe(ServerboundPlaceRecipePacket packet) {
        if (!Bukkit.isPrimaryThread() && !this.recipeSpamPackets.isIncrementAndUnderThreshold()) {
            this.disconnectAsync(Component.translatable("disconnect.spam"), Cause.SPAM);
        } else {
            PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
            this.player.resetLastActionTime();
            if (!this.player.isSpectator() && this.player.containerMenu.containerId == packet.containerId()) {
                if (!this.player.containerMenu.stillValid(this.player)) {
                    LOGGER.debug("Player {} interacted with invalid menu {}", this.player, this.player.containerMenu);
                } else {
                    ServerDisplayInfo recipeFromDisplay = super.server.getRecipeManager().getRecipeFromDisplay(packet.recipe());
                    if (recipeFromDisplay != null) {
                        RecipeHolder<?> recipeHolder = recipeFromDisplay.parent();
                        if (this.player.getRecipeBook().contains(recipeHolder.id()) && this.player.containerMenu instanceof RecipeBookMenu recipeBookMenu) {
                            if (recipeHolder.value().placementInfo().isImpossibleToPlace()) {
                                LOGGER.debug("Player {} tried to place impossible recipe {}", this.player, recipeHolder.id().identifier());
                                return;
                            }

                            NamespacedKey recipeName = CraftNamespacedKey.fromMinecraft(recipeHolder.id().identifier());
                            boolean makeAll = packet.useMaxItems();
                            PlayerRecipeBookClickEvent paperEvent = new PlayerRecipeBookClickEvent(this.player.getBukkitEntity(), recipeName, makeAll);
                            if (!paperEvent.callEvent()) {
                                return;
                            }

                            recipeName = paperEvent.getRecipe();
                            makeAll = paperEvent.isMakeAll();
                            if (org.bukkit.event.player.PlayerRecipeBookClickEvent.getHandlerList().getRegisteredListeners().length > 0) {
                                Recipe recipe = super.cserver.getRecipe(recipeName);
                                if (recipe == null) {
                                    return;
                                }

                                org.bukkit.event.player.PlayerRecipeBookClickEvent event = CraftEventFactory.callRecipeBookClickEvent(
                                    this.player, recipe, makeAll
                                );
                                recipeName = ((Keyed)event.getRecipe()).getKey();
                                makeAll = event.isShiftClick();
                            }

                            if (!(this.player.containerMenu instanceof RecipeBookMenu)) {
                                return;
                            }

                            recipeHolder = (RecipeHolder<?>)super.server
                                .getRecipeManager()
                                .byKey(ResourceKey.create(Registries.RECIPE, CraftNamespacedKey.toMinecraft(recipeName)))
                                .orElse(null);
                            if (recipeHolder == null) {
                                return;
                            }

                            PostPlaceAction postPlaceAction = recipeBookMenu.handlePlacement(
                                makeAll, this.player.isCreative(), recipeHolder, this.player.level(), this.player.getInventory()
                            );
                            if (postPlaceAction == PostPlaceAction.PLACE_GHOST_RECIPE) {
                                this.send(new ClientboundPlaceGhostRecipePacket(this.player.containerMenu.containerId, recipeFromDisplay.display().display()));
                            }
                        }
                    }
                }
            }
        }
    }

    public void handleContainerButtonClick(ServerboundContainerButtonClickPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (!this.player.isImmobile()) {
            this.player.resetLastActionTime();
            if (this.player.containerMenu.containerId == packet.containerId() && !this.player.isSpectator()) {
                if (!this.player.containerMenu.stillValid(this.player)) {
                    LOGGER.debug("Player {} interacted with invalid menu {}", this.player, this.player.containerMenu);
                } else {
                    boolean flag = this.player.containerMenu.clickMenuButton(this.player, packet.buttonId());
                    if (flag) {
                        this.player.containerMenu.broadcastChanges();
                    }

                    if (GlobalConfiguration.get().unsupportedSettings.updateEquipmentOnPlayerActions) {
                        this.player.detectEquipmentUpdates();
                    }
                }
            }
        }
    }

    public void handleSetCreativeModeSlot(ServerboundSetCreativeModeSlotPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.player.hasInfiniteMaterials()) {
            boolean flag = packet.slotNum() < 0;
            ItemStack itemStack = packet.itemStack();
            if (!itemStack.isItemEnabled(this.player.level().enabledFeatures())) {
                return;
            }

            boolean flag1 = packet.slotNum() >= 1 && packet.slotNum() <= 45;
            boolean flag2 = itemStack.isEmpty() || itemStack.getCount() <= itemStack.getMaxStackSize();
            if (flag || flag1 && !ItemStack.matches(this.player.inventoryMenu.getSlot(packet.slotNum()).getItem(), packet.itemStack())) {
                InventoryView inventory = this.player.inventoryMenu.getBukkitView();
                org.bukkit.inventory.ItemStack item = CraftItemStack.asBukkitCopy(packet.itemStack());
                SlotType type = SlotType.QUICKBAR;
                if (flag) {
                    type = SlotType.OUTSIDE;
                } else if (packet.slotNum() < 36) {
                    if (packet.slotNum() >= 5 && packet.slotNum() < 9) {
                        type = SlotType.ARMOR;
                    } else {
                        type = SlotType.CONTAINER;
                    }
                }

                InventoryCreativeEvent event = new InventoryCreativeEvent(inventory, type, flag ? -999 : packet.slotNum(), item);
                super.cserver.getPluginManager().callEvent(event);
                itemStack = CraftItemStack.asNMSCopy(event.getCursor());
                switch (event.getResult()) {
                    case ALLOW:
                        flag2 = true;
                    case DEFAULT:
                    default:
                        break;
                    case DENY:
                        if (packet.slotNum() >= 0) {
                            UlyxAsyncInventoryUpdates.send(
                                this.player.connection,
                                new ClientboundContainerSetSlotPacket(
                                    this.player.inventoryMenu.containerId,
                                    this.player.inventoryMenu.incrementStateId(),
                                    packet.slotNum(),
                                    this.player.inventoryMenu.getSlot(packet.slotNum()).getItem()
                                )
                            );
                            UlyxAsyncInventoryUpdates.send(this.player.connection, new ClientboundSetCursorItemPacket(ItemStack.EMPTY.copy()));
                        }

                        return;
                }
            }

            if (flag1 && flag2) {
                this.player.inventoryMenu.getSlot(packet.slotNum()).setByPlayer(itemStack);
                this.player.inventoryMenu.setRemoteSlot(packet.slotNum(), itemStack);
                this.player.inventoryMenu.broadcastChanges();
                if (GlobalConfiguration.get().unsupportedSettings.updateEquipmentOnPlayerActions) {
                    this.player.detectEquipmentUpdates();
                }
            } else if (flag && flag2) {
                if (this.dropSpamThrottler.isUnderThreshold()) {
                    this.dropSpamThrottler.increment();
                    this.player.drop(itemStack, true);
                } else {
                    LOGGER.warn("Player {} was dropping items too fast in creative mode, ignoring.", this.player.getPlainTextName());
                }
            }
        }
    }

    public void handleSignUpdate(ServerboundSignUpdatePacket packet) {
        String[] lines = packet.getLines();

        for (int i = 0; i < lines.length; i++) {
            if (MAX_SIGN_LINE_LENGTH > 0 && lines[i].length() > MAX_SIGN_LINE_LENGTH) {
                int offset = lines[i].codePoints().limit(MAX_SIGN_LINE_LENGTH).map(Character::charCount).sum();
                if (offset < lines[i].length()) {
                    lines[i] = lines[i].substring(0, offset);
                }
            }
        }

        List<String> list = Stream.of(lines).<String>map(ChatFormatting::stripFormatting).collect(Collectors.toList());
        Executor ulyxChatTextFilteringExecutor;
        if (UlyxConfig.isPerformanceVirtualThreadsEnabled() && UlyxConfig.isPerformanceVirtualThreadsChatTextFiltering()) {
            ulyxChatTextFilteringExecutor = UlyxVirtualThreadDispatcher.chatTextFilteringExecutor();
        } else {
            ulyxChatTextFilteringExecutor = super.server;
        }

        this.filterTextPacket(list).thenAcceptAsync(texts -> this.updateSignText(packet, (List<FilteredText>)texts), ulyxChatTextFilteringExecutor);
    }

    private void updateSignText(ServerboundSignUpdatePacket packet, List<FilteredText> filteredText) {
        if (!this.player.isImmobile()) {
            this.player.resetLastActionTime();
            ServerLevel serverLevel = this.player.level();
            BlockPos pos = packet.getPos();
            if (serverLevel.hasChunkAt(pos)) {
                if (!new UncheckedSignChangeEvent(
                        this.player.getBukkitEntity(),
                        MCUtil.toPosition(pos),
                        packet.isFrontText() ? Side.FRONT : Side.BACK,
                        filteredText.stream().<net.kyori.adventure.text.Component>map(line -> net.kyori.adventure.text.Component.text(line.raw())).toList()
                    )
                    .callEvent()) {
                    return;
                }

                if (!(serverLevel.getBlockEntity(pos) instanceof SignBlockEntity signBlockEntity)) {
                    return;
                }

                signBlockEntity.updateSignText(this.player, packet.isFrontText(), filteredText);
            }
        }
    }

    public void handlePlayerAbilities(ServerboundPlayerAbilitiesPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.player.getAbilities().mayfly && this.player.getAbilities().flying != packet.isFlying()) {
            PlayerToggleFlightEvent event = new PlayerToggleFlightEvent(this.player.getBukkitEntity(), packet.isFlying());
            super.cserver.getPluginManager().callEvent(event);
            if (!event.isCancelled()) {
                this.player.getAbilities().flying = packet.isFlying();
            } else {
                this.player.onUpdateAbilities();
            }
        }
    }

    public void handleClientInformation(ServerboundClientInformationPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (packet.information().viewDistance() < 0) {
            LOGGER.warn("Disconnecting {} for invalid view distance: {}", this.player.getScoreboardName(), packet.information().viewDistance());
            this.disconnect(Component.literal("Invalid client settings"), Cause.ILLEGAL_ACTION);
        } else {
            boolean isModelPartShown = this.player.isModelPartShown(PlayerModelPart.HAT);
            this.player.updateOptions(packet.information());
            super.connection.channel.attr(PaperAdventure.LOCALE_ATTRIBUTE).set(Translator.parseLocale(packet.information().language()));
            if (this.player.isModelPartShown(PlayerModelPart.HAT) != isModelPartShown) {
                super.server
                    .getPlayerList()
                    .broadcastAll(
                        new ClientboundPlayerInfoUpdatePacket(
                            net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action.UPDATE_HAT, this.player
                        )
                    );
            }
        }
    }

    public void handleChangeDifficulty(ServerboundChangeDifficultyPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (!this.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) && !this.isSingleplayerOwner()) {
            LOGGER.warn(
                "Player {} tried to change difficulty to {} without required permissions",
                this.player.getGameProfile().name(),
                packet.difficulty().getDisplayName()
            );
        }
    }

    public void handleChangeGameMode(ServerboundChangeGameModePacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (!GameModeCommand.PERMISSION_CHECK.check(this.player.permissions())) {
            LOGGER.warn(
                "Player {} tried to change game mode to {} without required permissions",
                this.player.getGameProfile().name(),
                packet.mode().getShortDisplayName().getString()
            );
        } else {
            GameModeCommand.setGameMode(
                this.player.createCommandSourceStack(), this.player, packet.mode(), org.bukkit.event.player.PlayerGameModeChangeEvent.Cause.GAMEMODE_SWITCHER
            );
        }
    }

    public void handleLockDifficulty(ServerboundLockDifficultyPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        if (this.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) || this.isSingleplayerOwner()) {
            super.server.setDifficultyLocked(packet.isLocked());
        }
    }

    public void handleChatSessionUpdate(ServerboundChatSessionUpdatePacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        Data data = packet.chatSession();
        net.minecraft.world.entity.player.ProfilePublicKey.Data data1 = this.chatSession != null ? this.chatSession.profilePublicKey().data() : null;
        net.minecraft.world.entity.player.ProfilePublicKey.Data data2 = data.profilePublicKey();
        if (!Objects.equals(data1, data2)) {
            if (data1 != null && data2.expiresAt().isBefore(data1.expiresAt())) {
                this.disconnect(ProfilePublicKey.EXPIRED_PROFILE_PUBLIC_KEY, Cause.EXPIRED_PROFILE_PUBLIC_KEY);
            } else {
                try {
                    SignatureValidator signatureValidator = super.server.services().profileKeySignatureValidator();
                    if (signatureValidator == null) {
                        LOGGER.warn("Ignoring chat session from {} due to missing Services public key", this.player.getGameProfile().name());
                        return;
                    }

                    this.resetPlayerChatState(data.validate(this.player.getGameProfile(), signatureValidator));
                } catch (net.minecraft.world.entity.player.ProfilePublicKey.ValidationException var61) {
                    this.disconnect(var61.getComponent(), var61.kickCause);
                }
            }
        }
    }

    public void handleConfigurationAcknowledged(ServerboundConfigurationAcknowledgedPacket packet) {
        if (!this.waitingForSwitchToConfig) {
            throw new IllegalStateException("Client acknowledged config, but none was requested");
        } else {
            ServerConfigurationPacketListenerImpl listener = new ServerConfigurationPacketListenerImpl(
                super.server, super.connection, this.createCookie(this.player.clientInformation())
            );
            super.connection.setupInboundProtocol(ConfigurationProtocols.SERVERBOUND, listener);
            new PlayerConnectionReconfigureEvent(listener.paperConnection).callEvent();
        }
    }

    public void handleChunkBatchReceived(ServerboundChunkBatchReceivedPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        this.chunkSender.onChunkBatchReceivedByClient(packet.desiredChunksPerTick());
    }

    public void handleDebugSubscriptionRequest(ServerboundDebugSubscriptionRequestPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        this.player.requestDebugSubscriptions(packet.subscriptions());
    }

    private void resetPlayerChatState(RemoteChatSession chatSession) {
        this.chatSession = chatSession;
        this.hasLoggedExpiry = false;
        this.signedMessageDecoder = chatSession.createMessageDecoder(this.player.getUUID());
        this.chatMessageChain
            .append(
                () -> super.server
                    .executeBlocking(
                        () -> {
                            this.player.setChatSession(chatSession);
                            super.server
                                .getPlayerList()
                                .broadcastAll(
                                    new ClientboundPlayerInfoUpdatePacket(
                                        EnumSet.of(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action.INITIALIZE_CHAT),
                                        List.of(this.player)
                                    ),
                                    this.player
                                );
                        }
                    )
            );
    }

    @Override
    public void handleCustomPayload(ServerboundCustomPayloadPacket packet) {
        super.handleCustomPayload(packet);
    }

    public void handleClientTickEnd(ServerboundClientTickEndPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.player.level());
        this.tickEndEvent.callEvent();
        if (!this.receivedMovementThisTick) {
            this.player.setKnownMovement(Vec3.ZERO);
        }

        this.receivedMovementThisTick = false;
    }

    private void handlePlayerKnownMovement(Vec3 movement) {
        if (movement.lengthSqr() > 1.0E-5F) {
            this.player.resetLastActionTime();
        }

        this.player.setKnownMovement(movement);
        this.receivedMovementThisTick = true;
    }

    public boolean hasInfiniteMaterials() {
        return this.player.hasInfiniteMaterials();
    }

    public ServerPlayer getPlayer() {
        return this.player;
    }

    public boolean hasClientLoaded() {
        return !this.waitingForRespawn && this.clientLoadedTimeoutTimer <= 0;
    }

    public void tickClientLoadTimeout() {
        if (this.clientLoadedTimeoutTimer > 1) {
            this.clientLoadedTimeoutTimer--;
        } else if (this.clientLoadedTimeoutTimer == 1) {
            this.markClientLoaded(true);
        }
    }

    @Deprecated
    @DoNotUse
    private void markClientLoaded() {
        this.markClientLoaded(false);
    }

    private void markClientLoaded(boolean timeout) {
        if (!this.hasClientLoaded()) {
            PlayerClientLoadedWorldEvent event = new PlayerClientLoadedWorldEvent(this.player.getBukkitEntity(), timeout);
            event.callEvent();
        }

        this.clientLoadedTimeoutTimer = 0;
    }

    public void markClientUnloadedAfterDeath() {
        this.waitingForRespawn = true;
    }

    public void restartClientLoadTimerAfterRespawn() {
        this.waitingForRespawn = false;
        this.clientLoadedTimeoutTimer = 60;
    }

    private PlayerFailMoveEvent fireFailMove(FailReason failReason, double toX, double toY, double toZ, float toYaw, float toPitch, boolean logWarning) {
        Player player = this.getCraftPlayer();
        Location from = new Location(player.getWorld(), this.lastPosX, this.lastPosY, this.lastPosZ, this.lastYaw, this.lastPitch);
        Location to = new Location(player.getWorld(), toX, toY, toZ, toYaw, toPitch);
        PlayerFailMoveEvent event = new PlayerFailMoveEvent(player, failReason, false, logWarning, from, to);
        event.callEvent();
        return event;
    }

    public CraftPlayer getCraftPlayer() {
        return this.player == null ? null : this.player.getBukkitEntity();
    }

    @Override
    public void disconnectAsync(DisconnectionDetails disconnectionInfo) {
        if (super.cserver.isPrimaryThread()) {
            this.disconnect(disconnectionInfo);
        } else {
            super.connection.setReadOnly();
            super.server.scheduleOnMain(() -> {
                this.disconnect(disconnectionInfo);
                if (this.player.quitReason == null) {
                    super.connection.enableAutoRead();
                }
            });
        }
    }

    public final boolean isDisconnected() {
        return !this.player.joining && !super.connection.isConnected() || super.processedDisconnect;
    }

    @Override
    public void handleResourcePackResponse(ServerboundResourcePackPacket packet) {
        super.handleResourcePackResponse(packet);
        Status packStatus = Status.values()[packet.action().ordinal()];
        super.connection.resourcePackStatus = packStatus;
        super.cserver.getPluginManager().callEvent(new PlayerResourcePackStatusEvent(this.getCraftPlayer(), packet.id(), packStatus));
    }

    public void disconnect(net.kyori.adventure.text.Component reason) {
        this.disconnect(reason, Cause.UNKNOWN);
    }

    public void disconnect(net.kyori.adventure.text.Component reason, Cause cause) {
        this.disconnect(PaperAdventure.asVanilla(reason), DisconnectionReason.game(cause));
    }

    public void disconnect(Component reason, Cause cause) {
        this.disconnect(reason, DisconnectionReason.game(cause));
    }

    public void disconnectAsync(net.kyori.adventure.text.Component reason, Cause cause) {
        this.disconnectAsync(PaperAdventure.asVanilla(reason), cause);
    }

    public void disconnectAsync(Component reason, Cause cause) {
        this.disconnectAsync(reason, DisconnectionReason.game(cause));
    }

    public PaperPlayerGameConnection paperConnection() {
        return this.playerGameConnection;
    }

    @FunctionalInterface
    interface EntityInteraction {
        InteractionResult run(ServerPlayer var1, Entity var2, InteractionHand var3);
    }
}
