import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import org.bukkit.configuration.file.YamlConfiguration;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.metrics.UlyxMetrics;

/** Run only in a fresh working directory. Test mode must never touch the network. */
public final class MetricsRegression {
    public static void main(String[] args) throws Exception {
        System.setProperty(UlyxMetrics.TEST_PROPERTY, "true");
        assertTrue(UlyxMetrics.isTestMode(), "test mode property");
        assertEquals(36282, UlyxMetrics.SERVICE_ID, "bStats service id");
        assertTrue(UlyxMetrics.bStatsConfigFile().getPath().endsWith("plugins" + File.separator + "bStats" + File.separator + "config.yml"), "global bStats config path");

        assertTrue(!UlyxMetrics.resolveEnabled(true, true, true), "test mode disables metrics");
        assertTrue(UlyxMetrics.resolveEnabled(true, true, false), "both opt-ins enable metrics");
        assertTrue(!UlyxMetrics.resolveEnabled(false, true, false), "UlyxSpigot opt-out wins");
        assertTrue(!UlyxMetrics.resolveEnabled(true, false, false), "global bStats opt-out wins");

        UlyxMetrics.start();
        assertTrue(!UlyxMetrics.isRunning(), "test mode start is a no-op");
        UlyxMetrics.start();
        UlyxMetrics.shutdown();
        UlyxMetrics.shutdown();
        assertTrue(!UlyxMetrics.isRunning(), "shutdown stays idempotent in test mode");

        Path tempDir = Files.createTempDirectory("ulyx-metrics-config");
        try {
            File bStatsFile = tempDir.resolve("plugins/bStats/config.yml").toFile();
            YamlConfiguration created = UlyxMetrics.loadOrCreateConfig(bStatsFile, true);
            assertTrue(Files.isRegularFile(bStatsFile.toPath()), "bStats config created");
            assertTrue(created.getBoolean("enabled", false), "bStats config default enabled");
            String uuid = created.getString("serverUuid");
            assertTrue(uuid != null && !uuid.isBlank(), "bStats server UUID created");

            created.set("enabled", false);
            created.save(bStatsFile);
            YamlConfiguration preserved = UlyxMetrics.loadOrCreateConfig(bStatsFile, true);
            assertTrue(!preserved.getBoolean("enabled", true), "existing enabled:false preserved");
            assertEquals(uuid, preserved.getString("serverUuid"), "existing server UUID preserved");

            preserved.set("enabled", true);
            preserved.save(bStatsFile);
            YamlConfiguration again = UlyxMetrics.loadOrCreateConfig(bStatsFile, false);
            assertTrue(again.getBoolean("enabled", false), "existing enabled:true preserved");
            assertEquals(uuid, again.getString("serverUuid"), "server UUID stable across loads");
        } finally {
            try (var stream = Files.walk(tempDir)) {
                for (Path path : stream.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            }
        }

        Path ulyxFile = Path.of("ulyxspigot/ulyxspigot.yml");
        Files.createDirectories(ulyxFile.getParent());
        if (Files.isRegularFile(ulyxFile)) {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(ulyxFile.toFile());
            yaml.set("metrics", null);
            yaml.save(ulyxFile.toFile());
        }
        UlyxConfig.reload();
        assertTrue(UlyxConfig.isMetricsEnabled(), "metrics.enabled defaults to true from shipped config");

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(ulyxFile.toFile());
        yaml.set("metrics.enabled", false);
        yaml.save(ulyxFile.toFile());
        UlyxConfig.reload();
        assertTrue(!UlyxConfig.isMetricsEnabled(), "metrics.enabled:false opt-out loads");

        yaml.set("metrics.enabled", true);
        yaml.save(ulyxFile.toFile());
        UlyxConfig.reload();
        assertTrue(UlyxConfig.isMetricsEnabled(), "metrics.enabled:true reloads");
        UlyxMetrics.start();
        assertTrue(!UlyxMetrics.isRunning(), "start remains a no-op in test mode after reload");

        System.out.println("PASS: bStats test mode, opt-out precedence, config preservation and metrics toggle");
    }

    private static void assertTrue(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    private static void assertEquals(Object expected, Object actual, String label) {
        if (!java.util.Objects.equals(expected, actual)) throw new AssertionError(label + ": expected " + expected + " but got " + actual);
    }
}
