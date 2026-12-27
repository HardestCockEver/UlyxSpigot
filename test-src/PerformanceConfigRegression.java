import gg.pufferfish.pufferfish.simd.ImagePalette;
import java.io.File;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

/** Run only in a fresh working directory. Test each shipped key in isolation. */
public final class PerformanceConfigRegression {
    private static final File FILE = new File("ulyxspigot/ulyxspigot.yml");

    private static Map<String, Object> load(YamlConfiguration yaml) throws Exception {
        yaml.save(FILE);
        UlyxConfig.reload();
        Map<String, Object> state = new TreeMap<>();
        for (var field : UlyxConfig.class.getDeclaredFields()) {
            Class<?> type = field.getType();
            if (!Modifier.isStatic(field.getModifiers()) || !(type.isPrimitive() || type.isRecord() || type == List.class)) continue;
            field.setAccessible(true);
            state.put(field.getName(), field.get(null));
        }
        state.put("palette", ImagePalette.isEnabled());
        return state;
    }

    public static void main(String[] args) throws Exception {
        if (!FILE.getParentFile().mkdir()) throw new IllegalStateException("Expected isolated directory");
        try (var in = UlyxConfig.class.getResourceAsStream("/configurations/ulyxspigot.yml")) {
            Files.copy(Objects.requireNonNull(in), FILE.toPath());
        }
        var yaml = YamlConfiguration.loadConfiguration(FILE);
        var perf = Objects.requireNonNull(yaml.getConfigurationSection("performance"));
        for (var key : perf.getKeys(true)) {
            if (key.endsWith(".enabled")) perf.set(key, true);
        }
        var baseline = load(yaml);
        int checked = 0;
        var ignored = new ArrayList<String>();
        for (var key : perf.getKeys(true)) {
            if (perf.isConfigurationSection(key)) continue;
            Object original = perf.get(key);
            Object probe = switch (original) {
                case Boolean flag -> !flag;
                case Integer number -> number + 1;
                case Long number -> number + 1L;
                case List<?> list -> List.of("minecraft:cow");
                default -> throw new AssertionError(key);
            };
            perf.set(key, probe);
            var changed = load(yaml);
            if (changed.equals(baseline)) ignored.add(key);
            perf.set(key, original);
            if (!load(yaml).equals(baseline)) throw new AssertionError("State leaked after " + key);
            checked++;
        }
        if (!ignored.isEmpty()) throw new AssertionError("No config state change: " + ignored);
        System.out.println("PASS: " + checked + " performance keys changed and restored runtime config state individually");
        yaml.set("behavior.ticksBeforeKillerReset", -1);
        yaml.set("behavior.disableMobWaterSensitivity", true);
        yaml.set("behavior.disableBlockEvents", true);
        yaml.set("behavior.disableFluidTicking", true);
        yaml.set("behavior.disableBlockTicking", true);
        yaml.set("behavior.disable-goals.entities", List.of("Cow", "minecraft:zombie"));
        yaml.set("behavior.disable-default-equipment-population.entities", List.of("SKELETON"));
        load(yaml);
        if (UlyxConfig.ticksBeforeKillerReset != 0 || !UlyxConfig.disableMobWaterSensitivity
            || !UlyxConfig.disableBlockEvents || !UlyxConfig.disableFluidTicking || !UlyxConfig.disableBlockTicking)
            throw new AssertionError("Behavior options were ignored");
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        if (!UlyxConfig.skipMobSetup(net.minecraft.world.entity.EntityTypes.COW, false)
            || !UlyxConfig.skipMobSetup(net.minecraft.world.entity.EntityTypes.ZOMBIE, false)
            || UlyxConfig.skipMobSetup(net.minecraft.world.entity.EntityTypes.COW, true)
            || !UlyxConfig.skipMobSetup(net.minecraft.world.entity.EntityTypes.SKELETON, true))
            throw new AssertionError("Mob setup filters");
        new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8)
            .println("PASS: behavior flags, kill credit clamp and entity setup filters");
    }
}
