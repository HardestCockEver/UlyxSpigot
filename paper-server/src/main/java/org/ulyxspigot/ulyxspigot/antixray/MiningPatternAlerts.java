package org.ulyxspigot.ulyxspigot.antixray;

import ca.spottedleaf.moonrise.common.util.TickThread;
import io.papermc.paper.configuration.WorldConfiguration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.jspecify.annotations.Nullable;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.UlyxConfig.MiningAlertsPolicy;

/**
 * Folia-safe sliding-window mining pattern detector for suspicious underground ore discovery rates.
 * Observability and staff notification only: never auto-punishes, kicks, or bans players.
 */
public final class MiningPatternAlerts {
   public static final String BYPASS_PERMISSION = "ulyxspigot.antixray.bypass";
   public static final String NOTIFY_PERMISSION = "ulyxspigot.antixray.notify";
   public static final int DEFAULT_MAX_BLOCK_HEIGHT = 64;
   public static final int VEIN_DEDUP_RADIUS = 2;
   private static final int MAX_OTHER_TUNNEL_EVENTS = 512;

   private static final ConcurrentHashMap<UUID, PlayerMiningWindow> WINDOWS = new ConcurrentHashMap<>();
   private static final AtomicLong TOTAL_ALERTS = new AtomicLong();

   private MiningPatternAlerts() {
   }

   /**
    * Lazy holder so loading {@link MiningPatternAlerts} before {@code Bootstrap.bootStrap()} never touches {@link Blocks}.
    */
   private static final class BlockSets {
      static final Set<Block> BASE_BLOCKS = Set.of(
         Blocks.STONE,
         Blocks.COBBLESTONE,
         Blocks.GRANITE,
         Blocks.DIORITE,
         Blocks.ANDESITE,
         Blocks.INFESTED_STONE,
         Blocks.INFESTED_COBBLESTONE,
         Blocks.DEEPSLATE,
         Blocks.COBBLED_DEEPSLATE,
         Blocks.TUFF,
         Blocks.CALCITE,
         Blocks.DRIPSTONE_BLOCK,
         Blocks.INFESTED_DEEPSLATE,
         Blocks.NETHERRACK,
         Blocks.BASALT,
         Blocks.SMOOTH_BASALT,
         Blocks.BLACKSTONE,
         Blocks.MAGMA_BLOCK,
         Blocks.SOUL_SAND,
         Blocks.SOUL_SOIL,
         Blocks.END_STONE
      );

      static final Set<Block> DEFAULT_VALUABLE_BLOCKS = Set.of(
         Blocks.DIAMOND_ORE,
         Blocks.DEEPSLATE_DIAMOND_ORE,
         Blocks.ANCIENT_DEBRIS,
         Blocks.EMERALD_ORE,
         Blocks.DEEPSLATE_EMERALD_ORE,
         Blocks.GOLD_ORE,
         Blocks.DEEPSLATE_GOLD_ORE,
         Blocks.NETHER_GOLD_ORE,
         Blocks.RAW_GOLD_BLOCK,
         Blocks.GILDED_BLACKSTONE,
         Blocks.LAPIS_ORE,
         Blocks.DEEPSLATE_LAPIS_ORE
      );
   }

   public record AlertTrigger(
      UUID playerId,
      String playerName,
      String worldName,
      int x,
      int y,
      int z,
      String blockId,
      int windowSeconds,
      int stoneBlocks,
      int rawOreBlocks,
      int veinsFound,
      int buriedVeins,
      int sampledBlocks,
      double weightedScore,
      double weightedRatio,
      double thresholdRatio,
      double buriedWeight,
      int playerAlertCount
   ) {
   }

   public record PlayerMiningSnapshot(
      UUID playerId,
      String playerName,
      int windowSeconds,
      int stoneBlocks,
      int rawOreBlocks,
      int veinsFound,
      int buriedVeins,
      int sampledBlocks,
      double weightedScore,
      double weightedRatio,
      int alertsTriggered,
      long cooldownRemainingSeconds,
      @Nullable String lastWorld,
      int lastX,
      int lastY,
      int lastZ,
      @Nullable String lastBlockId
   ) {
   }

   public static void onConfigReload(@Nullable MiningAlertsPolicy policy) {
      if (policy != null && !policy.enabled()) {
         WINDOWS.clear();
      }
   }

   public static void onPlayerQuit(@Nullable UUID playerId) {
      if (playerId != null) {
         WINDOWS.remove(playerId);
      }
   }

   public static boolean reset(@Nullable UUID playerId) {
      return playerId != null && WINDOWS.remove(playerId) != null;
   }

   public static void clearAll() {
      WINDOWS.clear();
      TOTAL_ALERTS.set(0L);
   }

   public static int trackedPlayerCount() {
      return WINDOWS.size();
   }

   public static long totalAlertsTriggered() {
      return TOTAL_ALERTS.get();
   }

   public static List<String> trackedPlayerNames() {
      if (WINDOWS.isEmpty()) {
         return List.of();
      }
      List<String> names = new ArrayList<>(WINDOWS.size());
      for (PlayerMiningWindow window : WINDOWS.values()) {
         String name = window.playerName();
         if (name != null && !name.isBlank()) {
            names.add(name);
         }
      }
      names.sort(String.CASE_INSENSITIVE_ORDER);
      return Collections.unmodifiableList(names);
   }

   public static @Nullable UUID findTrackedUuidByName(@Nullable String name) {
      if (name == null || name.isBlank()) {
         return null;
      }
      for (Map.Entry<UUID, PlayerMiningWindow> entry : WINDOWS.entrySet()) {
         String trackedName = entry.getValue().playerName();
         if (trackedName != null && trackedName.equalsIgnoreCase(name)) {
            return entry.getKey();
         }
      }
      return null;
   }

   public static @Nullable PlayerMiningSnapshot inspect(@Nullable UUID playerId, @Nullable MiningAlertsPolicy policy, long nowNanos) {
      if (playerId == null || policy == null) {
         return null;
      }
      PlayerMiningWindow window = WINDOWS.get(playerId);
      return window == null ? null : window.snapshot(playerId, policy, nowNanos);
   }

   /**
    * Minimal hook invoked from {@code ServerLevel#levelEvent} right before the broken block state is removed.
    */
   public static void onLevelEvent(ServerLevel level, @Nullable Entity entity, int type, BlockPos pos, int data) {
      if (type != LevelEvent.PARTICLES_DESTROY_BLOCK || !(entity instanceof ServerPlayer player)) {
         return;
      }
      MiningAlertsPolicy policy = UlyxConfig.miningAlertsPolicy();
      if (!policy.enabled()) {
         return;
      }
      if (level == null || pos == null || player.isCreative() || player.isSpectator()) {
         return;
      }
      int maxHeight = resolveMaxBlockHeight(level);
      if (pos.getY() > maxHeight) {
         return;
      }
      BlockState brokenState = Block.stateById(data);
      if (brokenState == null || brokenState.isAir()) {
         return;
      }
      BlockState liveState = level.getBlockStateIfLoaded(pos);
      if (liveState == null || liveState.isAir()) {
         return;
      }
      if (player.getBukkitEntity().hasPermission(BYPASS_PERMISSION)) {
         return;
      }
      String worldName = level.getWorld().getName();
      Collection<Block> hiddenBlocks = extractActiveHiddenBlocks(level);
      AlertTrigger alert = recordBreak(
         player.getUUID(),
         player.getScoreboardName(),
         worldName,
         pos,
         brokenState.getBlock(),
         maxHeight,
         hiddenBlocks,
         dir -> level.getBlockStateIfLoaded(pos.relative(dir)),
         null,
         false,
         false,
         policy,
         System.nanoTime()
      );
      if (alert != null) {
         dispatchAlert(level.getServer(), alert);
      }
   }

   public static int resolveMaxBlockHeight(@Nullable ServerLevel level) {
      if (level != null) {
         WorldConfiguration paperConfig = level.paperConfig();
         if (paperConfig != null && paperConfig.anticheat != null && paperConfig.anticheat.antiXray != null) {
            return paperConfig.anticheat.antiXray.maxBlockHeight;
         }
      }
      return DEFAULT_MAX_BLOCK_HEIGHT;
   }

   private static @Nullable Collection<Block> extractActiveHiddenBlocks(ServerLevel level) {
      WorldConfiguration paperConfig = level.paperConfig();
      if (paperConfig == null || paperConfig.anticheat == null || paperConfig.anticheat.antiXray == null) {
         return null;
      }
      WorldConfiguration.Anticheat.AntiXray antiXray = paperConfig.anticheat.antiXray;
      if (!antiXray.enabled || antiXray.hiddenBlocks == null || antiXray.hiddenBlocks.isEmpty()) {
         return null;
      }
      if (level.dimension() == Level.NETHER && !antiXray.hiddenBlocks.contains(Blocks.ANCIENT_DEBRIS)) {
         Set<Block> combined = new HashSet<>(antiXray.hiddenBlocks);
         combined.add(Blocks.ANCIENT_DEBRIS);
         combined.add(Blocks.NETHER_GOLD_ORE);
         return combined;
      }
      return antiXray.hiddenBlocks;
   }

   public static boolean isBaseBlock(@Nullable Block block) {
      return block != null && BlockSets.BASE_BLOCKS.contains(block);
   }

   public static boolean isValuableBlock(@Nullable Block block, @Nullable Collection<Block> worldHiddenBlocks) {
      if (block == null || block instanceof EntityBlock) {
         return false;
      }
      if (worldHiddenBlocks != null && !worldHiddenBlocks.isEmpty()) {
         return worldHiddenBlocks.contains(block);
      }
      return BlockSets.DEFAULT_VALUABLE_BLOCKS.contains(block);
   }

   public static String oreFamilyKey(Block block) {
      if (block == Blocks.DIAMOND_ORE || block == Blocks.DEEPSLATE_DIAMOND_ORE) {
         return "diamond";
      }
      if (block == Blocks.EMERALD_ORE || block == Blocks.DEEPSLATE_EMERALD_ORE) {
         return "emerald";
      }
      if (block == Blocks.GOLD_ORE
         || block == Blocks.DEEPSLATE_GOLD_ORE
         || block == Blocks.NETHER_GOLD_ORE
         || block == Blocks.RAW_GOLD_BLOCK
         || block == Blocks.GILDED_BLACKSTONE) {
         return "gold";
      }
      if (block == Blocks.LAPIS_ORE || block == Blocks.DEEPSLATE_LAPIS_ORE) {
         return "lapis";
      }
      if (block == Blocks.IRON_ORE || block == Blocks.DEEPSLATE_IRON_ORE || block == Blocks.RAW_IRON_BLOCK) {
         return "iron";
      }
      if (block == Blocks.COPPER_ORE || block == Blocks.DEEPSLATE_COPPER_ORE || block == Blocks.RAW_COPPER_BLOCK) {
         return "copper";
      }
      if (block == Blocks.COAL_ORE || block == Blocks.DEEPSLATE_COAL_ORE) {
         return "coal";
      }
      if (block == Blocks.REDSTONE_ORE || block == Blocks.DEEPSLATE_REDSTONE_ORE) {
         return "redstone";
      }
      if (block == Blocks.ANCIENT_DEBRIS) {
         return "ancient_debris";
      }
      return blockKeyString(block);
   }

   private static String blockKeyString(Block block) {
      Identifier key = BuiltInRegistries.BLOCK.getKey(block);
      return key != null ? key.getPath() : block.toString();
   }

   public static @Nullable AlertTrigger recordBreak(
      @Nullable UUID playerId,
      @Nullable String playerName,
      @Nullable String worldName,
      @Nullable BlockPos pos,
      @Nullable Block block,
      int maxBlockHeight,
      @Nullable Collection<Block> worldHiddenBlocks,
      @Nullable Function<Direction, @Nullable BlockState> neighborLookup,
      @Nullable Direction explicitApproachFace,
      boolean creativeOrSpectator,
      boolean hasBypassPermission,
      @Nullable MiningAlertsPolicy policy,
      long nowNanos
   ) {
      if (policy == null || !policy.enabled() || creativeOrSpectator || hasBypassPermission) {
         return null;
      }
      if (playerId == null || pos == null || block == null) {
         return null;
      }
      if (pos.getY() > maxBlockHeight) {
         return null;
      }
      String safePlayerName = (playerName == null || playerName.isBlank()) ? playerId.toString() : playerName;
      String safeWorldName = (worldName == null || worldName.isBlank()) ? "world" : worldName;

      boolean valuable = isValuableBlock(block, worldHiddenBlocks);
      boolean baseStone = !valuable && isBaseBlock(block);
      if (!valuable && !baseStone && !WINDOWS.containsKey(playerId)) {
         return null;
      }

      PlayerMiningWindow window = WINDOWS.computeIfAbsent(playerId, id -> new PlayerMiningWindow(safePlayerName));
      return window.record(
         playerId,
         safePlayerName,
         safeWorldName,
         pos,
         block,
         valuable,
         baseStone,
         neighborLookup,
         explicitApproachFace,
         policy,
         nowNanos
      );
   }

   private static void dispatchAlert(@Nullable MinecraftServer server, AlertTrigger alert) {
      String consoleLine = formatConsoleAlert(alert);
      Server bukkitServer = Bukkit.getServer();
      Logger logger = bukkitServer != null ? bukkitServer.getLogger() : Logger.getLogger("UlyxSpigot");
      logger.warning(consoleLine);

      if (server == null || server.getPlayerList() == null) {
         return;
      }
      Component alertComponent = buildAlertComponent(alert);
      for (ServerPlayer staff : server.getPlayerList().players) {
         if (staff == null) {
            continue;
         }
         // Folia-safe: check permission and send on owning region thread via EntityScheduler when cross-region.
         if (TickThread.isTickThreadFor(staff)) {
            if (staff.getBukkitEntity().hasPermission(NOTIFY_PERMISSION)) {
               staff.getBukkitEntity().sendMessage(alertComponent);
            }
         } else {
            staff.getBukkitEntity().taskScheduler.schedule(
               entityHandle -> {
                  if (entityHandle instanceof ServerPlayer current && current.getBukkitEntity().hasPermission(NOTIFY_PERMISSION)) {
                     current.getBukkitEntity().sendMessage(alertComponent);
                  }
               },
               null,
               1L
            );
         }
      }
   }

   public static String formatConsoleAlert(AlertTrigger alert) {
      return String.format(
         Locale.ROOT,
         "[UlyxSpigot] [AntiXray] %s flagged suspicious mining in %s (%d, %d, %d) [%s]: veins=%d/%d (buried=%d, base=%d, rawOre=%d), ratio=%.1f%% (threshold=%.1f%%)",
         alert.playerName(),
         alert.worldName(),
         alert.x(),
         alert.y(),
         alert.z(),
         alert.blockId(),
         alert.veinsFound(),
         alert.sampledBlocks(),
         alert.buriedVeins(),
         alert.stoneBlocks(),
         alert.rawOreBlocks(),
         alert.weightedRatio() * 100.0,
         alert.thresholdRatio() * 100.0
      );
   }

   public static Component buildAlertComponent(AlertTrigger alert) {
      String ratioPct = String.format(Locale.ROOT, "%.1f%%", alert.weightedRatio() * 100.0);
      String thresholdPct = String.format(Locale.ROOT, "%.1f%%", alert.thresholdRatio() * 100.0);
      String buriedWeightText = String.format(Locale.ROOT, "%.1fx", alert.buriedWeight());
      String tpCommand = "/tp " + alert.x() + " " + alert.y() + " " + alert.z();

      Component hover = Component.text()
         .append(Component.text("Anti-Xray Mining Pattern Alert", NamedTextColor.RED, TextDecoration.BOLD))
         .append(Component.newline())
         .append(Component.text("Player: ", NamedTextColor.GRAY))
         .append(Component.text(alert.playerName(), NamedTextColor.YELLOW))
         .append(Component.newline())
         .append(Component.text("World: ", NamedTextColor.GRAY))
         .append(Component.text(alert.worldName(), NamedTextColor.WHITE))
         .append(Component.newline())
         .append(Component.text("Coordinates: ", NamedTextColor.GRAY))
         .append(Component.text(alert.x() + ", " + alert.y() + ", " + alert.z(), NamedTextColor.AQUA))
         .append(Component.text(" (" + alert.blockId() + ")", NamedTextColor.DARK_AQUA))
         .append(Component.newline())
         .append(Component.text("Window (" + alert.windowSeconds() + "s): ", NamedTextColor.GRAY))
         .append(Component.text(alert.veinsFound() + " veins / " + alert.sampledBlocks() + " blocks", NamedTextColor.WHITE))
         .append(Component.text(" (base=" + alert.stoneBlocks() + ", ore=" + alert.rawOreBlocks() + ")", NamedTextColor.DARK_GRAY))
         .append(Component.newline())
         .append(Component.text("Buried veins: ", NamedTextColor.GRAY))
         .append(Component.text(alert.buriedVeins() + " (" + buriedWeightText + " weight)", NamedTextColor.GOLD))
         .append(Component.newline())
         .append(Component.text("Weighted ratio: ", NamedTextColor.GRAY))
         .append(Component.text(ratioPct, NamedTextColor.RED))
         .append(Component.text(" (threshold " + thresholdPct + ")", NamedTextColor.DARK_GRAY))
         .append(Component.newline())
         .append(Component.text("Click to suggest " + tpCommand, NamedTextColor.AQUA))
         .build();

      return Component.text()
         .append(Component.text("[UlyxSpigot] ", NamedTextColor.GOLD))
         .append(Component.text("[AntiXray] ", NamedTextColor.RED, TextDecoration.BOLD))
         .append(Component.text(alert.playerName(), NamedTextColor.YELLOW))
         .append(Component.text(" mined ", NamedTextColor.GRAY))
         .append(Component.text(alert.veinsFound() + " veins", NamedTextColor.GOLD))
         .append(Component.text(" (" + alert.buriedVeins() + " buried)", NamedTextColor.RED))
         .append(Component.text(" / " + alert.sampledBlocks() + " blocks ", NamedTextColor.GRAY))
         .append(Component.text("[" + ratioPct + "]", NamedTextColor.RED))
         .append(Component.text(" [TP]", NamedTextColor.AQUA, TextDecoration.BOLD))
         .hoverEvent(HoverEvent.showText(hover))
         .clickEvent(ClickEvent.suggestCommand(tpCommand))
         .build();
   }

   private enum EventKind {
      BASE_STONE,
      VALUABLE_ORE,
      OTHER_TUNNEL
   }

   private record WorldBlockKey(String world, long packedPos) {
   }

   private record MiningEvent(
      long timestampNanos,
      String worldName,
      int x,
      int y,
      int z,
      long packedPos,
      EventKind kind,
      @Nullable String oreFamily,
      @Nullable String blockId,
      boolean newVein,
      boolean buried
   ) {
   }

   static final class PlayerMiningWindow {
      private String playerName;
      private final ArrayDeque<MiningEvent> events = new ArrayDeque<>();
      private final Map<WorldBlockKey, Integer> activeMinedCounts = new HashMap<>();
      private int stoneBlocks;
      private int rawOreBlocks;
      private int veinsFound;
      private int buriedVeins;
      private int otherTunnelBlocks;
      private long veinSequence;
      private long lastAlertedVeinSequence;
      private boolean hasAlerted;
      private long lastAlertNanos;
      private int alertsTriggered;
      private @Nullable String lastWorld;
      private int lastX;
      private int lastY;
      private int lastZ;
      private @Nullable String lastBlockId;

      PlayerMiningWindow(String playerName) {
         this.playerName = playerName;
      }

      synchronized String playerName() {
         return this.playerName;
      }

      synchronized @Nullable AlertTrigger record(
         UUID playerId,
         String currentPlayerName,
         String worldName,
         BlockPos pos,
         Block block,
         boolean valuable,
         boolean baseStone,
         @Nullable Function<Direction, @Nullable BlockState> neighborLookup,
         @Nullable Direction explicitApproachFace,
         MiningAlertsPolicy policy,
         long nowNanos
      ) {
         this.playerName = currentPlayerName;
         long windowNanos = TimeUnit.SECONDS.toNanos(policy.windowSeconds());
         this.pruneExpired(nowNanos, windowNanos);

         long packedPos = pos.asLong();
         if (valuable) {
            String oreFamily = oreFamilyKey(block);
            String blockId = blockKeyString(block);
            boolean sameVein = this.hasNearbyOreInWindow(worldName, pos.getX(), pos.getY(), pos.getZ(), oreFamily);
            boolean newVein = !sameVein;
            boolean buried = false;
            if (newVein) {
               buried = this.isBuriedAt(worldName, pos, neighborLookup, explicitApproachFace);
               this.veinSequence++;
               this.lastWorld = worldName;
               this.lastX = pos.getX();
               this.lastY = pos.getY();
               this.lastZ = pos.getZ();
               this.lastBlockId = blockId;
            }
            this.pushEvent(new MiningEvent(
               nowNanos,
               worldName,
               pos.getX(),
               pos.getY(),
               pos.getZ(),
               packedPos,
               EventKind.VALUABLE_ORE,
               oreFamily,
               blockId,
               newVein,
               buried
            ));
         } else if (baseStone) {
            this.pushEvent(new MiningEvent(
               nowNanos,
               worldName,
               pos.getX(),
               pos.getY(),
               pos.getZ(),
               packedPos,
               EventKind.BASE_STONE,
               null,
               null,
               false,
               false
            ));
         } else {
            if (this.otherTunnelBlocks < MAX_OTHER_TUNNEL_EVENTS) {
               this.pushEvent(new MiningEvent(
                  nowNanos,
                  worldName,
                  pos.getX(),
                  pos.getY(),
                  pos.getZ(),
                  packedPos,
                  EventKind.OTHER_TUNNEL,
                  null,
                  null,
                  false,
                  false
               ));
            }
            return null;
         }

         int sampledBlocks = this.stoneBlocks + this.veinsFound;
         if (sampledBlocks < policy.minStoneBlocks() || this.veinsFound <= 0 || this.veinSequence <= this.lastAlertedVeinSequence) {
            return null;
         }

         double weightedScore = (this.veinsFound - this.buriedVeins) + (this.buriedVeins * policy.buriedVeinWeight());
         double weightedRatio = weightedScore / (double) sampledBlocks;
         if (weightedRatio < policy.oreRatioThreshold()) {
            return null;
         }

         long cooldownNanos = TimeUnit.SECONDS.toNanos(policy.alertCooldownSeconds());
         if (this.hasAlerted && nowNanos - this.lastAlertNanos < cooldownNanos) {
            return null;
         }

         this.hasAlerted = true;
         this.lastAlertNanos = nowNanos;
         this.lastAlertedVeinSequence = this.veinSequence;
         this.alertsTriggered++;
         TOTAL_ALERTS.incrementAndGet();

         return new AlertTrigger(
            playerId,
            this.playerName,
            this.lastWorld != null ? this.lastWorld : worldName,
            this.lastWorld != null ? this.lastX : pos.getX(),
            this.lastWorld != null ? this.lastY : pos.getY(),
            this.lastWorld != null ? this.lastZ : pos.getZ(),
            this.lastBlockId != null ? this.lastBlockId : blockKeyString(block),
            policy.windowSeconds(),
            this.stoneBlocks,
            this.rawOreBlocks,
            this.veinsFound,
            this.buriedVeins,
            sampledBlocks,
            weightedScore,
            weightedRatio,
            policy.oreRatioThreshold(),
            policy.buriedVeinWeight(),
            this.alertsTriggered
         );
      }

      synchronized PlayerMiningSnapshot snapshot(UUID playerId, MiningAlertsPolicy policy, long nowNanos) {
         long windowNanos = TimeUnit.SECONDS.toNanos(policy.windowSeconds());
         this.pruneExpired(nowNanos, windowNanos);

         int sampledBlocks = this.stoneBlocks + this.veinsFound;
         double weightedScore = (this.veinsFound - this.buriedVeins) + (this.buriedVeins * policy.buriedVeinWeight());
         double weightedRatio = sampledBlocks > 0 ? weightedScore / (double) sampledBlocks : 0.0;

         long cooldownRemaining = 0L;
         if (this.hasAlerted && policy.alertCooldownSeconds() > 0) {
            long cooldownNanos = TimeUnit.SECONDS.toNanos(policy.alertCooldownSeconds());
            long elapsed = nowNanos - this.lastAlertNanos;
            if (elapsed < cooldownNanos) {
               cooldownRemaining = Math.max(1L, TimeUnit.NANOSECONDS.toSeconds(cooldownNanos - elapsed + 999_999_999L));
            }
         }

         return new PlayerMiningSnapshot(
            playerId,
            this.playerName,
            policy.windowSeconds(),
            this.stoneBlocks,
            this.rawOreBlocks,
            this.veinsFound,
            this.buriedVeins,
            sampledBlocks,
            weightedScore,
            weightedRatio,
            this.alertsTriggered,
            cooldownRemaining,
            this.lastWorld,
            this.lastX,
            this.lastY,
            this.lastZ,
            this.lastBlockId
         );
      }

      private void pushEvent(MiningEvent event) {
         this.events.addLast(event);
         WorldBlockKey posKey = new WorldBlockKey(event.worldName(), event.packedPos());
         this.activeMinedCounts.merge(posKey, 1, Integer::sum);

         switch (event.kind()) {
            case BASE_STONE -> this.stoneBlocks++;
            case VALUABLE_ORE -> {
               this.rawOreBlocks++;
               if (event.newVein()) {
                  this.veinsFound++;
                  if (event.buried()) {
                     this.buriedVeins++;
                  }
               }
            }
            case OTHER_TUNNEL -> this.otherTunnelBlocks++;
         }
      }

      private void pruneExpired(long nowNanos, long windowNanos) {
         while (!this.events.isEmpty()) {
            MiningEvent head = this.events.peekFirst();
            if (nowNanos - head.timestampNanos() <= windowNanos) {
               break;
            }
            this.events.removeFirst();
            WorldBlockKey posKey = new WorldBlockKey(head.worldName(), head.packedPos());
            Integer prev = this.activeMinedCounts.get(posKey);
            if (prev != null) {
               if (prev <= 1) {
                  this.activeMinedCounts.remove(posKey);
               } else {
                  this.activeMinedCounts.put(posKey, prev - 1);
               }
            }

            switch (head.kind()) {
               case BASE_STONE -> this.stoneBlocks = Math.max(0, this.stoneBlocks - 1);
               case VALUABLE_ORE -> {
                  this.rawOreBlocks = Math.max(0, this.rawOreBlocks - 1);
                  if (head.newVein()) {
                     this.veinsFound = Math.max(0, this.veinsFound - 1);
                     if (head.buried()) {
                        this.buriedVeins = Math.max(0, this.buriedVeins - 1);
                     }
                  }
               }
               case OTHER_TUNNEL -> this.otherTunnelBlocks = Math.max(0, this.otherTunnelBlocks - 1);
            }
         }
      }

      private boolean hasNearbyOreInWindow(String worldName, int x, int y, int z, String oreFamily) {
         for (MiningEvent event : this.events) {
            if (event.kind() != EventKind.VALUABLE_ORE) {
               continue;
            }
            if (!worldName.equals(event.worldName()) || !oreFamily.equals(event.oreFamily())) {
               continue;
            }
            int dx = Math.abs(x - event.x());
            int dy = Math.abs(y - event.y());
            int dz = Math.abs(z - event.z());
            if (dx <= VEIN_DEDUP_RADIUS && dy <= VEIN_DEDUP_RADIUS && dz <= VEIN_DEDUP_RADIUS) {
               return true;
            }
         }
         return false;
      }

      private boolean isBuriedAt(
         String worldName,
         BlockPos pos,
         @Nullable Function<Direction, @Nullable BlockState> neighborLookup,
         @Nullable Direction explicitApproachFace
      ) {
         if (neighborLookup == null) {
            return false;
         }
         for (Direction dir : Direction.values()) {
            BlockState neighbor = neighborLookup.apply(dir);
            if (neighbor == null || !neighbor.isAir()) {
               continue;
            }
            if (neighbor.is(Blocks.CAVE_AIR) || neighbor.is(Blocks.VOID_AIR)) {
               return false;
            }
            long neighborPacked = pos.relative(dir).asLong();
            boolean dugByThisPlayer = this.activeMinedCounts.containsKey(new WorldBlockKey(worldName, neighborPacked));
            if (!dugByThisPlayer && dir != explicitApproachFace) {
               return false;
            }
         }
         return true;
      }
   }
}
