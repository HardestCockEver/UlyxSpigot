import com.mojang.serialization.Lifecycle;
import io.papermc.paper.ServerBuildInfo;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.minecraft.SharedConstants;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.world.item.enchantment.Enchantment;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.configuration.file.YamlConfiguration;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.purpurmc.purpur.PurpurConfig;
import org.purpurmc.purpur.PurpurVersionFetcher;
import sun.misc.Unsafe;

/**
 * Verifies Purpur integration contracts across both 1.21.11 (JDK 21) and 26.2 (JDK 25):
 * 1. Core Purpur server classes exist in source.jar and load cleanly.
 * 2. Purpur API classes and ServerBuildInfo.BRAND_PURPUR_ID exist in new-api.jar.
 * 3. ServerBuildInfo.buildInfo() reports UlyxSpigot identity and Paper/Purpur compatibility.
 * 4. PurpurConfig.init(tempFile) generates a valid purpur.yml with >100 leaf keys and expected defaults.
 * 5. PurpurVersionFetcher stays offline and points to the UlyxSpigot GitHub repository.
 * 6. PaperCommands does not instantiate Paper's TpsBarCommand (Purpur owns /tpsbar) while keeping ulyx/thread/threadslist.
 */
public final class PurpurIntegrationRegression {
    private static final String PROJECT_URL = "https://github.com/HardestCockEver/UlyxSpigot";
    private static final Key ULYX_BRAND_ID = Key.key("ulyxspigot:ulyxspigot");
    private static final Key PURPUR_BRAND_ID = Key.key("purpurmc:purpur");
    private static final Key PAPER_BRAND_ID = Key.key("papermc:paper");

    private static final List<String> REQUIRED_SERVER_CLASSES = List.of(
        "org.purpurmc.purpur.PurpurConfig",
        "org.purpurmc.purpur.PurpurWorldConfig",
        "org.purpurmc.purpur.command.PurpurCommand",
        "org.purpurmc.purpur.command.TPSBarCommand"
    );

    private static final List<String> REQUIRED_API_CLASSES = List.of(
        "org.purpurmc.purpur.event.PlayerAFKEvent",
        "org.purpurmc.purpur.event.ExecuteCommandEvent",
        "org.purpurmc.purpur.entity.StoredEntity",
        "org.purpurmc.purpur.language.Language"
    );

    private static final String PAPER_COMMANDS_INTERNAL = "io/papermc/paper/command/PaperCommands";
    private static final String PAPER_TPSBAR_INTERNAL = "io/papermc/paper/command/TpsBarCommand";

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Path sourceJar = locateJar("source.jar");
        Path apiJar = locateJar("new-api.jar");

        verifyServerClasses(sourceJar);
        verifyApiClasses(apiJar);
        verifyServerBuildInfo();
        verifyPurpurVersionFetcher();
        verifyPaperCommandsBytecode(sourceJar);
        int leafCount = verifyPurpurConfigInit();

        new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8)
            .println("PASS: Purpur integration classes, ServerBuildInfo brand compatibility, offline PurpurVersionFetcher, PaperCommands /tpsbar ownership, and purpur.yml generation (" + leafCount + " leaf keys)");
    }

    private static Path locateJar(String fileName) {
        String workDirProp = System.getProperty("ulyx.workDir");
        if (workDirProp != null && !workDirProp.isBlank()) {
            Path candidate = Path.of(workDirProp, fileName).toAbsolutePath().normalize();
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        String cp = System.getProperty("java.class.path", "");
        for (String entry : cp.split(Pattern.quote(File.pathSeparator))) {
            if (entry.isEmpty()) {
                continue;
            }
            Path candidate = Path.of(entry).toAbsolutePath().normalize();
            if (candidate.getFileName() != null
                && candidate.getFileName().toString().equals(fileName)
                && Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        throw new AssertionError("Could not locate " + fileName + " from -Dulyx.workDir or classpath");
    }

    private static void verifyServerClasses(Path sourceJar) throws Exception {
        ClassLoader loader = PurpurIntegrationRegression.class.getClassLoader();
        try (JarFile jar = new JarFile(sourceJar.toFile())) {
            for (String className : REQUIRED_SERVER_CLASSES) {
                String entryName = className.replace('.', '/') + ".class";
                assertTrue(jar.getJarEntry(entryName) != null, "Missing " + entryName + " in " + sourceJar);
                Class.forName(className, false, loader);
            }
        }
    }

    private static void verifyApiClasses(Path apiJar) throws Exception {
        ClassLoader loader = PurpurIntegrationRegression.class.getClassLoader();
        try (JarFile jar = new JarFile(apiJar.toFile())) {
            for (String className : REQUIRED_API_CLASSES) {
                String entryName = className.replace('.', '/') + ".class";
                assertTrue(jar.getJarEntry(entryName) != null, "Missing " + entryName + " in " + apiJar);
                Class.forName(className, false, loader);
            }
            assertTrue(jar.getJarEntry("io/papermc/paper/ServerBuildInfo.class") != null,
                "Missing io/papermc/paper/ServerBuildInfo.class in " + apiJar);
        }
        Field purpurField = ServerBuildInfo.class.getField("BRAND_PURPUR_ID");
        assertEquals(PURPUR_BRAND_ID, purpurField.get(null), "ServerBuildInfo.BRAND_PURPUR_ID");
        assertEquals(PAPER_BRAND_ID, ServerBuildInfo.BRAND_PAPER_ID, "ServerBuildInfo.BRAND_PAPER_ID");
    }

    private static void verifyServerBuildInfo() {
        ServerBuildInfo info = ServerBuildInfo.buildInfo();
        assertEquals(ULYX_BRAND_ID, info.brandId(), "ServerBuildInfo.brandId()");
        assertEquals("UlyxSpigot", info.brandName(), "ServerBuildInfo.brandName()");
        assertTrue(info.isBrandCompatible(ULYX_BRAND_ID), "Expected compatibility with ulyxspigot:ulyxspigot");
        assertTrue(info.isBrandCompatible(PAPER_BRAND_ID), "Expected compatibility with papermc:paper");
        assertTrue(info.isBrandCompatible(PURPUR_BRAND_ID), "Expected compatibility with purpurmc:purpur");
        assertTrue(!info.isBrandCompatible(Key.key("example:unrelated")),
            "Expected unrelated brand id to be incompatible");
    }

    private static void verifyPurpurVersionFetcher() {
        PurpurVersionFetcher fetcher = new PurpurVersionFetcher();
        assertEquals(-2, fetcher.distance(), "PurpurVersionFetcher.distance()");
        assertEquals(720000L, fetcher.getCacheTime(), "PurpurVersionFetcher.getCacheTime()");
        String message = PlainTextComponentSerializer.plainText().serialize(fetcher.getVersionMessage());
        assertTrue(message.contains(PROJECT_URL),
            "Expected PurpurVersionFetcher message to contain " + PROJECT_URL + ", got: " + message);
        assertTrue(!message.contains("purpurmc.org"),
            "Unexpected upstream purpurmc.org URL in PurpurVersionFetcher message: " + message);
    }

    private static void verifyPaperCommandsBytecode(Path sourceJar) throws IOException {
        Set<String> registeredLiterals = new HashSet<>();
        Set<String> tpsBarRefs = new HashSet<>();
        try (JarFile jar = new JarFile(sourceJar.toFile())) {
            JarEntry entry = jar.getJarEntry(PAPER_COMMANDS_INTERNAL + ".class");
            assertTrue(entry != null, "Missing " + PAPER_COMMANDS_INTERNAL + ".class in " + sourceJar);
            try (InputStream in = jar.getInputStream(entry)) {
                new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                    @Override
                    public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] exceptions) {
                        boolean isRegister = "registerCommands".equals(name);
                        return new MethodVisitor(Opcodes.ASM9) {
                            @Override
                            public void visitTypeInsn(int opcode, String type) {
                                if (PAPER_TPSBAR_INTERNAL.equals(type)) {
                                    tpsBarRefs.add(name + ":type:" + opcode + ":" + type);
                                }
                            }

                            @Override
                            public void visitMethodInsn(int opcode, String owner, String mName, String mDesc, boolean itf) {
                                if (PAPER_TPSBAR_INTERNAL.equals(owner)) {
                                    tpsBarRefs.add(name + ":call:" + mName + mDesc);
                                }
                            }

                            @Override
                            public void visitFieldInsn(int opcode, String owner, String fName, String fDesc) {
                                if (PAPER_TPSBAR_INTERNAL.equals(owner)) {
                                    tpsBarRefs.add(name + ":field:" + fName + ":" + fDesc);
                                }
                            }

                            @Override
                            public void visitLdcInsn(Object value) {
                                if (isRegister && value instanceof String s) {
                                    registeredLiterals.add(s);
                                }
                            }
                        };
                    }
                }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            }
        }
        assertTrue(tpsBarRefs.isEmpty(),
            "PaperCommands must not reference or instantiate Paper's TpsBarCommand (Purpur owns /tpsbar): " + tpsBarRefs);
        for (String required : List.of("ulyx", "thread", "threadslist")) {
            assertTrue(registeredLiterals.contains(required),
                "PaperCommands.registerCommands must register '" + required + "', found literals: " + registeredLiterals);
        }
    }

    private static int verifyPurpurConfigInit() throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        bindDataComponentsIfPresent();

        Field bukkitServerField = Bukkit.class.getDeclaredField("server");
        bukkitServerField.setAccessible(true);
        Object previousBukkitServer = bukkitServerField.get(null);

        Field mcServerField = MinecraftServer.class.getDeclaredField("SERVER");
        mcServerField.setAccessible(true);
        Object previousMcServer = mcServerField.get(null);

        Path tempDir = Files.createTempDirectory("ulyx-purpur-config-");
        try {
            Logger logger = Logger.getLogger("PurpurIntegrationRegression");
            Server serverProxy = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[]{Server.class},
                (proxy, method, methodArgs) -> {
                    if ("getLogger".equals(method.getName())) {
                        return logger;
                    }
                    if ("toString".equals(method.getName())) {
                        return "PurpurIntegrationRegressionServerProxy";
                    }
                    throw new UnsupportedOperationException("Unexpected Server call during PurpurConfig.init: " + method);
                }
            );
            bukkitServerField.set(null, serverProxy);

            // PurpurConfig.blockSettings() queries MinecraftServer.getServer().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).
            DedicatedServer stubServer = (DedicatedServer) lookupUnsafe().allocateInstance(DedicatedServer.class);
            Registry<Enchantment> emptyEnchantments = new MappedRegistry<>(Registries.ENCHANTMENT, Lifecycle.stable()).freeze();
            RegistryAccess.Frozen enchantAccess = new RegistryAccess.ImmutableRegistryAccess(List.of(emptyEnchantments)).freeze();
            LayeredRegistryAccess<RegistryLayer> layered = new LayeredRegistryAccess<>(List.of(RegistryLayer.values()))
                .replaceFrom(RegistryLayer.WORLDGEN, enchantAccess);
            Field registriesField = MinecraftServer.class.getDeclaredField("registries");
            registriesField.setAccessible(true);
            registriesField.set(stubServer, layered);
            mcServerField.set(null, stubServer);

            File purpurFile = tempDir.resolve("purpur.yml").toFile();
            PurpurConfig.init(purpurFile);
            assertTrue(Files.isRegularFile(purpurFile.toPath()), "PurpurConfig.init did not write purpur.yml");

            YamlConfiguration cfg = new YamlConfiguration();
            cfg.load(purpurFile);

            int leafCount = 0;
            for (String key : cfg.getKeys(true)) {
                if (!cfg.isConfigurationSection(key)) {
                    leafCount++;
                }
            }
            assertTrue(leafCount > 100, "Expected >100 leaf keys in generated purpur.yml, got " + leafCount);
            assertTrue(cfg.isInt("config-version") && cfg.getInt("config-version") > 0,
                "Expected positive integer config-version in purpur.yml");
            assertEquals("UlyxSpigot", cfg.getString("settings.server-mod-name"),
                "purpur.yml settings.server-mod-name");
            assertTrue(cfg.isBoolean("settings.tps-catchup") && cfg.getBoolean("settings.tps-catchup"),
                "Expected purpur.yml settings.tps-catchup == true");
            String tpsBarTitle = cfg.getString("settings.command.tpsbar.title");
            assertTrue(tpsBarTitle != null && !tpsBarTitle.isBlank(),
                "Expected non-blank purpur.yml settings.command.tpsbar.title");

            assertEquals("UlyxSpigot", PurpurConfig.serverModName, "PurpurConfig.serverModName");
            assertTrue(PurpurConfig.tpsCatchup, "PurpurConfig.tpsCatchup");
            assertTrue(PurpurConfig.commandTPSBarTitle != null && !PurpurConfig.commandTPSBarTitle.isBlank(),
                "PurpurConfig.commandTPSBarTitle");
            return leafCount;
        } finally {
            mcServerField.set(null, previousMcServer);
            bukkitServerField.set(null, previousBukkitServer);
            try (var walk = Files.walk(tempDir)) {
                for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(p);
                }
            }
        }
    }

    /** MC 26.2 binds built-in DataComponentMaps after Bootstrap; reflect so 1.21.11 compiles without that class. */
    private static void bindDataComponentsIfPresent() throws Exception {
        Field initField;
        try {
            initField = BuiltInRegistries.class.getField("DATA_COMPONENT_INITIALIZERS");
        } catch (NoSuchFieldException ignored) {
            return;
        }
        Object initializers = initField.get(null);
        Class<?> vanillaRegistries = Class.forName("net.minecraft.data.registries.VanillaRegistries");
        Object lookup = vanillaRegistries.getMethod("createLookup").invoke(null);
        Class<?> providerClass = Class.forName("net.minecraft.core.HolderLookup$Provider");
        Method buildMethod = initializers.getClass().getMethod("build", providerClass);
        List<?> pending = (List<?>) buildMethod.invoke(initializers, lookup);
        Class<?> pendingClass = Class.forName("net.minecraft.core.component.DataComponentInitializers$PendingComponents");
        Method applyMethod = pendingClass.getMethod("apply");
        for (Object item : pending) {
            applyMethod.invoke(item);
        }
    }

    private static Unsafe lookupUnsafe() throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return (Unsafe) f.get(null);
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertEquals(Object expected, Object actual, String label) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(label + ": expected " + expected + " but got " + actual);
        }
    }
}
