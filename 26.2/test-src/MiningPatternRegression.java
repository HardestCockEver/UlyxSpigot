import io.papermc.paper.command.UlyxCommand;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.UlyxConfig.MiningAlertsPolicy;
import org.ulyxspigot.ulyxspigot.antixray.MiningPatternAlerts;
import org.ulyxspigot.ulyxspigot.antixray.MiningPatternAlerts.AlertTrigger;
import org.ulyxspigot.ulyxspigot.antixray.MiningPatternAlerts.PlayerMiningSnapshot;

/**
 * Deterministic regression tests for MiningPatternAlerts and /ulyx antixray UX.
 */
public final class MiningPatternRegression {
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        checkConfigDefaultsAndReload();
        checkFiltersAndHiddenBlocks();
        checkNormalMiningNoAlert();
        checkBuriedXrayAlertComponentAndCooldown();
        checkVeinDeduplicationAndWindowExpiry();
        checkQuitResetAndCommandUx();

        MiningPatternAlerts.clearAll();
        String passMsg = "PASS: mining pattern alerts scoring, buried veins, vein dedup, cooldown, window expiry, quit/reset and /ulyx antixray UX\n";
        new java.io.FileOutputStream(java.io.FileDescriptor.out).write(passMsg.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static void checkConfigDefaultsAndReload() throws Exception {
        MiningPatternAlerts.clearAll();
        Path ulyxFile = Path.of("ulyxspigot/ulyxspigot.yml");
        Files.createDirectories(ulyxFile.getParent());
        if (Files.isRegularFile(ulyxFile)) {
            YamlConfiguration existing = YamlConfiguration.loadConfiguration(ulyxFile.toFile());
            existing.set("anti-xray", null);
            existing.save(ulyxFile.toFile());
        }
        UlyxConfig.reload();

        MiningAlertsPolicy defaults = UlyxConfig.miningAlertsPolicy();
        assertTrue(!defaults.enabled(), "anti-xray.mining-alerts.enabled must default to false");
        assertEquals(300, defaults.windowSeconds(), "default window-seconds");
        assertEquals(40, defaults.minStoneBlocks(), "default min-stone-blocks");
        assertTrue(Math.abs(defaults.oreRatioThreshold() - 0.18) < 1.0e-9, "default ore-ratio-threshold");
        assertTrue(Math.abs(defaults.buriedVeinWeight() - 2.0) < 1.0e-9, "default buried-vein-weight");
        assertEquals(30, defaults.alertCooldownSeconds(), "default alert-cooldown-seconds");

        UUID id = UUID.randomUUID();
        AlertTrigger disabledResult = MiningPatternAlerts.recordBreak(
            id, "DisabledTest", "world", new BlockPos(0, -50, 0), Blocks.DEEPSLATE_DIAMOND_ORE,
            64, null, dir -> Blocks.DEEPSLATE.defaultBlockState(), null, false, false, defaults, 1_000L
        );
        assertTrue(disabledResult == null && MiningPatternAlerts.trackedPlayerCount() == 0, "disabled policy must not record state");

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(ulyxFile.toFile());
        yaml.set("anti-xray.mining-alerts.enabled", true);
        yaml.set("anti-xray.mining-alerts.window-seconds", 180);
        yaml.set("anti-xray.mining-alerts.min-stone-blocks", 25);
        yaml.set("anti-xray.mining-alerts.ore-ratio-threshold", 0.22);
        yaml.set("anti-xray.mining-alerts.buried-vein-weight", 2.5);
        yaml.set("anti-xray.mining-alerts.alert-cooldown-seconds", 45);
        yaml.save(ulyxFile.toFile());
        UlyxConfig.reload();

        assertTrue(UlyxConfig.isAntiXrayMiningAlertsEnabled(), "enabled reload");
        assertEquals(180, UlyxConfig.getAntiXrayMiningAlertsWindowSeconds(), "window reload");
        assertEquals(25, UlyxConfig.getAntiXrayMiningAlertsMinStoneBlocks(), "min-stone reload");
        assertTrue(Math.abs(UlyxConfig.getAntiXrayMiningAlertsOreRatioThreshold() - 0.22) < 1.0e-9, "ratio reload");
        assertTrue(Math.abs(UlyxConfig.getAntiXrayMiningAlertsBuriedVeinWeight() - 2.5) < 1.0e-9, "weight reload");
        assertEquals(45, UlyxConfig.getAntiXrayMiningAlertsCooldownSeconds(), "cooldown reload");

        MiningPatternAlerts.recordBreak(
            id, "ReloadTest", "world", new BlockPos(0, -50, 0), Blocks.DEEPSLATE,
            64, null, dir -> Blocks.DEEPSLATE.defaultBlockState(), null, false, false, UlyxConfig.miningAlertsPolicy(), 2_000L
        );
        assertEquals(1, MiningPatternAlerts.trackedPlayerCount(), "enabled policy tracks player");

        yaml.set("anti-xray", null);
        yaml.save(ulyxFile.toFile());
        UlyxConfig.reload();
        assertTrue(!UlyxConfig.isAntiXrayMiningAlertsEnabled(), "restored disabled default");
        assertEquals(0, MiningPatternAlerts.trackedPlayerCount(), "disabling on reload clears tracked windows");
    }

    private static void checkFiltersAndHiddenBlocks() {
        MiningPatternAlerts.clearAll();
        MiningAlertsPolicy policy = new MiningAlertsPolicy(true, 300, 40, 0.18, 2.0, 30);
        UUID id = UUID.randomUUID();

        // Creative / Spectator ignored
        MiningPatternAlerts.recordBreak(
            id, "CreativeAdmin", "world", new BlockPos(0, -20, 0), Blocks.DIAMOND_ORE,
            64, null, dir -> Blocks.STONE.defaultBlockState(), null, true, false, policy, 1_000L
        );
        // Bypass permission ignored
        MiningPatternAlerts.recordBreak(
            id, "BypassStaff", "world", new BlockPos(0, -20, 0), Blocks.DIAMOND_ORE,
            64, null, dir -> Blocks.STONE.defaultBlockState(), null, false, true, policy, 2_000L
        );
        // Above maxBlockHeight ignored
        MiningPatternAlerts.recordBreak(
            id, "SurfaceMiner", "world", new BlockPos(0, 65, 0), Blocks.STONE,
            64, null, dir -> Blocks.STONE.defaultBlockState(), null, false, false, policy, 3_000L
        );
        MiningPatternAlerts.recordBreak(
            id, "CustomHeightMiner", "world", new BlockPos(0, 33, 0), Blocks.STONE,
            32, null, dir -> Blocks.STONE.defaultBlockState(), null, false, false, policy, 4_000L
        );
        assertEquals(0, MiningPatternAlerts.trackedPlayerCount(), "creative, bypass and above-height breaks must be ignored");

        // Block classification checks
        assertTrue(MiningPatternAlerts.isBaseBlock(Blocks.STONE), "stone is base block");
        assertTrue(MiningPatternAlerts.isBaseBlock(Blocks.DEEPSLATE), "deepslate is base block");
        assertTrue(MiningPatternAlerts.isBaseBlock(Blocks.TUFF), "tuff is base block");
        assertTrue(MiningPatternAlerts.isBaseBlock(Blocks.NETHERRACK), "netherrack is base block");
        assertTrue(MiningPatternAlerts.isBaseBlock(Blocks.BASALT), "basalt is base block");
        assertTrue(MiningPatternAlerts.isBaseBlock(Blocks.BLACKSTONE), "blackstone is base block");

        assertTrue(MiningPatternAlerts.isValuableBlock(Blocks.DIAMOND_ORE, null), "diamond ore default valuable");
        assertTrue(MiningPatternAlerts.isValuableBlock(Blocks.DEEPSLATE_DIAMOND_ORE, null), "deepslate diamond default valuable");
        assertTrue(MiningPatternAlerts.isValuableBlock(Blocks.ANCIENT_DEBRIS, null), "ancient debris default valuable");
        assertTrue(MiningPatternAlerts.isValuableBlock(Blocks.EMERALD_ORE, null), "emerald default valuable");
        assertTrue(!MiningPatternAlerts.isValuableBlock(Blocks.COAL_ORE, null), "coal ore excluded from default valuable set");
        assertTrue(!MiningPatternAlerts.isValuableBlock(Blocks.CHEST, Set.of(Blocks.CHEST, Blocks.DIAMOND_ORE)), "EntityBlock chest never valuable");
        assertTrue(MiningPatternAlerts.isValuableBlock(Blocks.IRON_ORE, Set.of(Blocks.IRON_ORE)), "custom world hiddenBlocks respected");
    }

    private static void checkNormalMiningNoAlert() {
        MiningPatternAlerts.clearAll();
        MiningAlertsPolicy policy = new MiningAlertsPolicy(true, 300, 40, 0.18, 2.0, 30);
        SimulatedWorld world = new SimulatedWorld(Blocks.DEEPSLATE.defaultBlockState());
        UUID legitId = UUID.randomUUID();

        // Place 1 buried 8-block diamond vein along the tunnel at z=25..26
        for (int dx = 0; dx < 2; dx++) {
            for (int dy = 0; dy < 2; dy++) {
                for (int dz = 0; dz < 2; dz++) {
                    world.set(new BlockPos(dx, -54 + dy, 25 + dz), Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState());
                }
            }
        }

        // Place 1 natural open cave with an exposed 4-block gold vein on the cave wall
        world.set(new BlockPos(10, -40, 10), Blocks.CAVE_AIR.defaultBlockState());
        for (int i = 0; i < 4; i++) {
            world.set(new BlockPos(10 + (i & 1), -40 + (i >> 1), 11), Blocks.DEEPSLATE_GOLD_ORE.defaultBlockState());
            world.set(new BlockPos(10 + (i & 1), -40 + (i >> 1), 10), Blocks.CAVE_AIR.defaultBlockState());
        }

        long clock = TimeUnit.SECONDS.toNanos(10);
        int alerts = 0;
        // Legit 1x2 strip-mine: 30 steps * 2 high = 60 blocks (56 deepslate + 4 of the diamond vein), plus remaining 4 diamonds
        for (int z = 0; z < 30; z++) {
            if (world.mine(legitId, "LegitMiner", new BlockPos(0, -53, z), policy, clock += TimeUnit.MILLISECONDS.toNanos(500)) != null) alerts++;
            if (world.mine(legitId, "LegitMiner", new BlockPos(0, -54, z), policy, clock += TimeUnit.MILLISECONDS.toNanos(500)) != null) alerts++;
        }
        // Mine the eastern half of that same 8-block diamond vein
        for (int dy = 0; dy < 2; dy++) {
            for (int dz = 0; dz < 2; dz++) {
                if (world.mine(legitId, "LegitMiner", new BlockPos(1, -54 + dy, 25 + dz), policy, clock += TimeUnit.MILLISECONDS.toNanos(500)) != null) {
                    alerts++;
                }
            }
        }
        // Mine the 4 exposed cave-wall gold ores
        for (int i = 0; i < 4; i++) {
            if (world.mine(legitId, "LegitMiner", new BlockPos(10 + (i & 1), -40 + (i >> 1), 11), policy, clock += TimeUnit.MILLISECONDS.toNanos(500)) != null) {
                alerts++;
            }
        }

        assertEquals(0, alerts, "normal strip-mining + cave mining must not trigger alerts");
        PlayerMiningSnapshot snap = MiningPatternAlerts.inspect(legitId, policy, clock);
        assertTrue(snap != null, "legit miner snapshot exists");
        assertEquals(56, snap.stoneBlocks(), "legit stone count");
        assertEquals(12, snap.rawOreBlocks(), "legit raw ore count (8 diamond + 4 gold)");
        assertEquals(2, snap.veinsFound(), "8-block diamond vein + 4-block gold vein deduplicated to 2 veins");
        assertEquals(1, snap.buriedVeins(), "only the tunnel diamond vein is buried; cave-air gold vein is exposed");
        assertTrue(Math.abs(snap.weightedScore() - 3.0) < 1.0e-9, "1 buried (2.0) + 1 exposed (1.0) = 3.0");
        assertTrue(snap.weightedRatio() < 0.18, "legit ratio stays well below threshold");
    }

    private static void checkBuriedXrayAlertComponentAndCooldown() {
        MiningPatternAlerts.clearAll();
        MiningAlertsPolicy policy = new MiningAlertsPolicy(true, 300, 40, 0.18, 2.0, 30);
        SimulatedWorld world = new SimulatedWorld(Blocks.DEEPSLATE.defaultBlockState());
        UUID suspectId = UUID.randomUUID();

        // Place 5 distinct buried diamond veins spaced 8 blocks apart along z = 7, 15, 23, 31, 39 (each 3 blocks wide)
        int[] veinZ = {7, 15, 23, 31, 39};
        for (int vz : veinZ) {
            world.set(new BlockPos(0, -54, vz), Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState());
            world.set(new BlockPos(1, -54, vz), Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState());
            world.set(new BlockPos(0, -53, vz), Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState());
        }

        long clock = 0L; // Specifically starts at 0L to verify nanoTime==0 sentinel safety!
        List<AlertTrigger> fired = new ArrayList<>();

        // Tunnel straight from z = 0..39 (35 stone blocks + 5 buried veins = 40 sampled blocks, plus extra blocks in each vein)
        for (int z = 0; z <= 39; z++) {
            AlertTrigger a1 = world.mine(suspectId, "XraySuspect", new BlockPos(0, -54, z), policy, clock);
            if (a1 != null) fired.add(a1);
            clock += TimeUnit.MILLISECONDS.toNanos(400);
            if (world.get(new BlockPos(1, -54, z)).is(Blocks.DEEPSLATE_DIAMOND_ORE)) {
                AlertTrigger a2 = world.mine(suspectId, "XraySuspect", new BlockPos(1, -54, z), policy, clock);
                if (a2 != null) fired.add(a2);
                clock += TimeUnit.MILLISECONDS.toNanos(200);
                AlertTrigger a3 = world.mine(suspectId, "XraySuspect", new BlockPos(0, -53, z), policy, clock);
                if (a3 != null) fired.add(a3);
                clock += TimeUnit.MILLISECONDS.toNanos(200);
            }
        }

        assertEquals(1, fired.size(), "suspicious buried vein tunneling must trigger exactly 1 alert");
        AlertTrigger alert = fired.get(0);
        assertEquals("XraySuspect", alert.playerName(), "alert player name");
        assertEquals("world_deepslate", alert.worldName(), "alert world name");
        assertEquals(0, alert.x(), "alert x");
        assertEquals(-54, alert.y(), "alert y");
        assertEquals(39, alert.z(), "alert z");
        assertEquals(5, alert.veinsFound(), "5 distinct veins");
        assertEquals(5, alert.buriedVeins(), "all 5 veins detected as buried");
        assertEquals(40, alert.sampledBlocks(), "35 stone + 5 veins = 40 sampled blocks");
        assertTrue(Math.abs(alert.weightedScore() - 10.0) < 1.0e-9, "5 buried veins * 2.0 = 10.0 score");
        assertTrue(alert.weightedRatio() >= 0.24, "weighted ratio 25.0% >= 18.0%");

        // Verify Adventure Component UX: text, hover details, and click-to-suggest /tp <x> <y> <z>
        Component component = MiningPatternAlerts.buildAlertComponent(alert);
        String chatPlain = PLAIN.serialize(component);
        assertTrue(chatPlain.contains("XraySuspect") && chatPlain.contains("5 veins") && chatPlain.contains("5 buried"), "chat text summary: " + chatPlain);

        ClickEvent click = component.clickEvent();
        assertTrue(click != null, "alert component must have clickEvent");
        assertEquals(ClickEvent.Action.SUGGEST_COMMAND, click.action(), "click action must be SUGGEST_COMMAND");
        assertTrue(click.payload() instanceof ClickEvent.Payload.Text, "click payload must be Text");
        assertEquals("/tp 0 -54 39", ((ClickEvent.Payload.Text) click.payload()).value(), "click must suggest /tp <x> <y> <z>");

        HoverEvent<?> hover = component.hoverEvent();
        assertTrue(hover != null && hover.action() == HoverEvent.Action.SHOW_TEXT, "alert component must have SHOW_TEXT hover");
        String hoverPlain = PLAIN.serialize((Component) hover.value());
        assertTrue(hoverPlain.contains("world_deepslate"), "hover contains world name");
        assertTrue(hoverPlain.contains("0, -54, 39"), "hover contains coordinates");
        assertTrue(hoverPlain.contains("5 veins / 40 blocks"), "hover contains veins/blocks");
        assertTrue(hoverPlain.contains("5 (2.0x weight)"), "hover contains buried vein count");
        assertTrue(hoverPlain.contains("25.0%"), "hover contains percentage ratio");

        // Cooldown anti-spam: 5 seconds later (< 30s cooldown), finding a 6th buried vein must NOT alert
        long alertTime = clock;
        world.set(new BlockPos(0, -54, 45), Blocks.ANCIENT_DEBRIS.defaultBlockState());
        for (int z = 40; z <= 45; z++) {
            AlertTrigger suppressed = world.mine(suspectId, "XraySuspect", new BlockPos(0, -54, z), policy, alertTime + TimeUnit.SECONDS.toNanos(5));
            assertTrue(suppressed == null, "alert must be suppressed during 30s cooldown");
        }

        // After 31 seconds (>= 30s cooldown), finding a 7th buried vein triggers the 2nd alert
        world.set(new BlockPos(0, -54, 52), Blocks.DEEPSLATE_EMERALD_ORE.defaultBlockState());
        AlertTrigger secondAlert = null;
        long postCooldown = alertTime + TimeUnit.SECONDS.toNanos(31);
        for (int z = 46; z <= 52; z++) {
            AlertTrigger candidate = world.mine(suspectId, "XraySuspect", new BlockPos(0, -54, z), policy, postCooldown);
            if (candidate != null) secondAlert = candidate;
        }
        assertTrue(secondAlert != null && secondAlert.playerAlertCount() == 2, "new vein after cooldown must trigger 2nd alert");

        // Plain stone mining after another 35 seconds with NO new ore veins must NEVER re-alert
        long muchLater = postCooldown + TimeUnit.SECONDS.toNanos(35);
        for (int z = 53; z <= 75; z++) {
            AlertTrigger stoneOnly = world.mine(suspectId, "XraySuspect", new BlockPos(0, -54, z), policy, muchLater);
            assertTrue(stoneOnly == null, "mining plain stone without new veins must never spam alerts");
        }
    }

    private static void checkVeinDeduplicationAndWindowExpiry() {
        MiningPatternAlerts.clearAll();
        MiningAlertsPolicy policy = new MiningAlertsPolicy(true, 120, 40, 0.18, 2.0, 30);
        UUID minerId = UUID.randomUUID();
        long t0 = TimeUnit.SECONDS.toNanos(100);

        // Chained 8-block diamond vein straddling Y=0 stone/deepslate transition (x = 0..3, y = 0..1)
        Block[] mixedDiamonds = {
            Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE,
            Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE,
            Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE,
            Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE
        };
        for (int i = 0; i < 8; i++) {
            int x = i / 2;
            int y = i % 2;
            MiningPatternAlerts.recordBreak(
                minerId, "VeinTester", "world", new BlockPos(x, y, 0), mixedDiamonds[i],
                64, null, dir -> dir == Direction.WEST ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState(),
                Direction.WEST, false, false, policy, t0 + i * 1_000L
            );
        }

        PlayerMiningSnapshot afterChain = MiningPatternAlerts.inspect(minerId, policy, t0 + 10_000L);
        assertTrue(afterChain != null, "snapshot present");
        assertEquals(8, afterChain.rawOreBlocks(), "8 diamond ore blocks recorded");
        assertEquals(1, afterChain.veinsFound(), "8 contiguous diamond/deepslate_diamond blocks deduplicated to 1 vein");
        assertEquals(1, afterChain.buriedVeins(), "explicit approach face with 5 solid faces counts as buried");

        // Different ore family right next to it (GOLD_ORE at (0, 0, 1)) counts as a separate vein
        MiningPatternAlerts.recordBreak(
            minerId, "VeinTester", "world", new BlockPos(0, 0, 1), Blocks.GOLD_ORE,
            64, null, dir -> Blocks.AIR.defaultBlockState(), Direction.WEST, false, false, policy, t0 + 20_000L
        );
        PlayerMiningSnapshot afterGold = MiningPatternAlerts.inspect(minerId, policy, t0 + 25_000L);
        assertEquals(2, afterGold.veinsFound(), "different ore type is a new vein");
        assertEquals(1, afterGold.buriedVeins(), "gold surrounded by air on all faces is NOT buried");

        // Another diamond 3 blocks away from nearest diamond (x=3 -> x=6, dx=3 > 2) counts as a new vein
        MiningPatternAlerts.recordBreak(
            minerId, "VeinTester", "world", new BlockPos(6, 0, 0), Blocks.DIAMOND_ORE,
            64, null, dir -> Blocks.STONE.defaultBlockState(), null, false, false, policy, t0 + TimeUnit.SECONDS.toNanos(50)
        );
        assertEquals(3, MiningPatternAlerts.inspect(minerId, policy, t0 + TimeUnit.SECONDS.toNanos(50)).veinsFound(), "diamond outside radius 2 is new vein");

        // Advance past 120s window for the first two veins (t0 + 121s), while the t0+50s vein is still within 120s!
        PlayerMiningSnapshot partialExpiry = MiningPatternAlerts.inspect(minerId, policy, t0 + TimeUnit.SECONDS.toNanos(121));
        assertEquals(1, partialExpiry.rawOreBlocks(), "first 9 ore blocks expired out of sliding window");
        assertEquals(1, partialExpiry.veinsFound(), "only the t0+50s vein remains in sliding window");

        // Advance past t0 + 175s -> entire window expires cleanly to 0
        PlayerMiningSnapshot fullExpiry = MiningPatternAlerts.inspect(minerId, policy, t0 + TimeUnit.SECONDS.toNanos(175));
        assertEquals(0, fullExpiry.stoneBlocks(), "expired stone count is 0");
        assertEquals(0, fullExpiry.rawOreBlocks(), "expired raw ore count is 0");
        assertEquals(0, fullExpiry.veinsFound(), "expired vein count is 0");
        assertEquals(0, fullExpiry.buriedVeins(), "expired buried vein count is 0");
    }

    private static void checkQuitResetAndCommandUx() {
        MiningPatternAlerts.clearAll();
        MiningAlertsPolicy policy = new MiningAlertsPolicy(true, 300, 40, 0.18, 2.0, 30);
        UUID alphaId = UUID.randomUUID();
        UUID bravoId = UUID.randomUUID();
        long now = System.nanoTime();

        MiningPatternAlerts.recordBreak(
            alphaId, "AlphaMiner", "world", new BlockPos(1, -20, 1), Blocks.DEEPSLATE_DIAMOND_ORE,
            64, null, dir -> Blocks.DEEPSLATE.defaultBlockState(), null, false, false, policy, now
        );
        MiningPatternAlerts.recordBreak(
            bravoId, "BravoSuspect", "world", new BlockPos(5, -30, 5), Blocks.ANCIENT_DEBRIS,
            64, null, dir -> Blocks.NETHERRACK.defaultBlockState(), null, false, false, policy, now
        );
        assertEquals(2, MiningPatternAlerts.trackedPlayerCount(), "two tracked players");

        // Quit removes UUID state completely
        MiningPatternAlerts.onPlayerQuit(alphaId);
        assertTrue(MiningPatternAlerts.inspect(alphaId, policy, now) == null, "onPlayerQuit removes UUID state");
        assertEquals(List.of("BravoSuspect"), MiningPatternAlerts.trackedPlayerNames(), "only BravoSuspect remains tracked");

        // /ulyx antixray command and tab-complete checks
        UlyxCommand cmd = new UlyxCommand("ulyx");
        List<String> unauthMessages = new ArrayList<>();
        CommandSender unauth = mockSender("Guest", Set.of(), unauthMessages);
        assertEquals(List.of(), cmd.tabComplete(unauth, "ulyx", new String[]{""}, null), "unauthorized tab-complete must be empty");

        List<String> staffMessages = new ArrayList<>();
        CommandSender notifyOnlyStaff = mockSender("Mod", Set.of(MiningPatternAlerts.NOTIFY_PERMISSION), staffMessages);
        assertEquals(List.of("antixray"), cmd.tabComplete(notifyOnlyStaff, "ulyx", new String[]{""}, null), "notify staff sees antixray subcommand");

        List<String> adminMessages = new ArrayList<>();
        CommandSender admin = mockSender("Admin", Set.of("bukkit.command.ulyx"), adminMessages);
        assertEquals(List.of("reload", "mspt", "antixray"), cmd.tabComplete(admin, "ulyx", new String[]{""}, null), "root tab-complete");
        assertEquals(List.of("antixray"), cmd.tabComplete(admin, "ulyx", new String[]{"an"}, null), "prefix root tab-complete");
        assertEquals(List.of("status", "inspect", "reset"), cmd.tabComplete(admin, "ulyx", new String[]{"antixray", ""}, null), "antixray subcommands");
        assertEquals(List.of("inspect"), cmd.tabComplete(admin, "ulyx", new String[]{"antixray", "IN"}, null), "case-insensitive inspect tab-complete");
        assertEquals(List.of("reset"), cmd.tabComplete(admin, "ulyx", new String[]{"antixray", "re"}, null), "reset tab-complete");
        assertEquals(List.of("BravoSuspect"), cmd.tabComplete(admin, "ulyx", new String[]{"antixray", "inspect", "br"}, null), "player tab-complete inspect");
        assertEquals(List.of("BravoSuspect"), cmd.tabComplete(admin, "ulyx", new String[]{"antixray", "reset", ""}, null), "player tab-complete reset");
        assertEquals(List.of(), cmd.tabComplete(admin, "ulyx", new String[]{"antixray", "status", ""}, null), "no 3rd arg for status");

        // Execute status, inspect active, inspect offline/unknown, and reset
        assertTrue(cmd.execute(admin, "ulyx", new String[]{"antixray", "status"}), "execute status");
        assertTrue(adminMessages.stream().anyMatch(m -> m.contains("Anti-Xray Mining Alerts")), "status output present");

        adminMessages.clear();
        assertTrue(cmd.execute(admin, "ulyx", new String[]{"antixray", "inspect", "BravoSuspect"}), "execute inspect tracked");
        assertTrue(adminMessages.stream().anyMatch(m -> m.contains("BravoSuspect")), "inspect output shows player");

        adminMessages.clear();
        assertTrue(cmd.execute(admin, "ulyx", new String[]{"antixray", "inspect", "OfflineGhost99"}), "execute inspect offline");
        assertTrue(adminMessages.stream().anyMatch(m -> m.contains("OfflineGhost99")), "offline inspect handled gracefully");

        adminMessages.clear();
        assertTrue(cmd.execute(admin, "ulyx", new String[]{"antixray", "reset", "BravoSuspect"}), "execute reset");
        assertTrue(MiningPatternAlerts.inspect(bravoId, policy, now) == null, "reset command removes UUID state");
        assertEquals(0, MiningPatternAlerts.trackedPlayerCount(), "all tracked UUID states cleared");
    }

    private static CommandSender mockSender(String name, Set<String> permissions, List<String> capturedMessages) {
        return (CommandSender) Proxy.newProxyInstance(
            CommandSender.class.getClassLoader(),
            new Class<?>[]{CommandSender.class},
            (proxy, method, methodArgs) -> {
                String m = method.getName();
                return switch (m) {
                    case "getName" -> name;
                    case "hasPermission", "isPermissionSet" -> {
                        if (methodArgs != null && methodArgs.length == 1) {
                            if (methodArgs[0] instanceof String node) yield permissions.contains(node);
                            if (methodArgs[0] instanceof org.bukkit.permissions.Permission perm) yield permissions.contains(perm.getName());
                        }
                        yield false;
                    }
                    case "isOp" -> false;
                    case "sendMessage" -> {
                        if (methodArgs != null && methodArgs.length >= 1) {
                            Object first = methodArgs[0];
                            if (first instanceof Component comp) {
                                capturedMessages.add(PLAIN.serialize(comp));
                            } else if (first instanceof String str) {
                                capturedMessages.add(str);
                            } else if (first instanceof String[] arr) {
                                for (String s : arr) capturedMessages.add(s);
                            }
                        }
                        yield null;
                    }
                    case "name" -> Component.text(name);
                    case "equals" -> proxy == (methodArgs != null && methodArgs.length > 0 ? methodArgs[0] : null);
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "MockSender(" + name + ")";
                    default -> defaultReturnValue(method.getReturnType());
                };
            }
        );
    }

    private static Object defaultReturnValue(Class<?> returnType) {
        if (!returnType.isPrimitive() || returnType == void.class) return null;
        if (returnType == boolean.class) return false;
        if (returnType == byte.class) return (byte) 0;
        if (returnType == short.class) return (short) 0;
        if (returnType == int.class) return 0;
        if (returnType == long.class) return 0L;
        if (returnType == float.class) return 0.0F;
        if (returnType == double.class) return 0.0;
        if (returnType == char.class) return '\0';
        return null;
    }

    private static final class SimulatedWorld {
        private final BlockState defaultFill;
        private final Map<BlockPos, BlockState> overrides = new HashMap<>();

        SimulatedWorld(BlockState defaultFill) {
            this.defaultFill = defaultFill;
        }

        void set(BlockPos pos, BlockState state) {
            this.overrides.put(pos.immutable(), state);
        }

        BlockState get(BlockPos pos) {
            return this.overrides.getOrDefault(pos, this.defaultFill);
        }

        AlertTrigger mine(UUID playerId, String playerName, BlockPos pos, MiningAlertsPolicy policy, long nowNanos) {
            BlockState current = this.get(pos);
            AlertTrigger trigger = MiningPatternAlerts.recordBreak(
                playerId,
                playerName,
                "world_deepslate",
                pos,
                current.getBlock(),
                64,
                null,
                dir -> this.get(pos.relative(dir)),
                null,
                false,
                false,
                policy,
                nowNanos
            );
            this.set(pos, Blocks.AIR.defaultBlockState());
            return trigger;
        }
    }

    private static void assertTrue(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError("Assertion failed: " + label);
        }
    }

    private static void assertEquals(Object expected, Object actual, String label) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(label + ": expected <" + expected + "> but got <" + actual + ">");
        }
    }
}
