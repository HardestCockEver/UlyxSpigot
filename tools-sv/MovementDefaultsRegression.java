import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.Mth;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.spigotmc.SpigotConfig;

/**
 * Verifies SpigotConfig movement defaults (Double.MAX_VALUE), one-time marker migration,
 * ASM bytecode compatibility against Paper #133, and IEEE-754 movement check math/bytecode.
 */
public final class MovementDefaultsRegression {
    private static final String PATH_WRONGLY = "settings.moved-wrongly-threshold";
    private static final String PATH_QUICKLY = "settings.moved-too-quickly-multiplier";
    private static final String MARKER_WRONGLY = "ulyxspigot-migrations.moved-wrongly-threshold";
    private static final String MARKER_QUICKLY = "ulyxspigot-migrations.moved-too-quickly-multiplier";

    public static void main(String[] args) throws Exception {
        assertTrue(Bukkit.getServer() == null, "Expected Bukkit.getServer() == null in standalone unit test");
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        assertTrue(Bukkit.getServer() == null, "Bootstrap must leave Bukkit.getServer() == null");

        Path sourceJar = locateSourceJar();
        Path latestJar = sourceJar.resolveSibling("latest.jar");
        assertTrue(Files.isRegularFile(sourceJar), "Missing work/source.jar at " + sourceJar);
        assertTrue(Files.isRegularFile(latestJar), "Missing work/latest.jar at " + latestJar);

        verifySpigotConfigBytecode(latestJar, sourceJar);
        verifyMovementListenerBytecode(latestJar, sourceJar);
        verifyConfigMigrationAndMath();

        new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8)
            .println("PASS: SpigotConfig ASM parity, ServerGamePacketListenerImpl (i * speed) bytecode, 4 spigot.yml migration states and IEEE-754 movement math");
    }

    private static Path locateSourceJar() throws Exception {
        Path direct = Path.of("work", "source.jar").toAbsolutePath();
        if (Files.isRegularFile(direct)) {
            return direct;
        }
        String cp = System.getProperty("java.class.path", "");
        for (String entry : cp.split(java.util.regex.Pattern.quote(File.pathSeparator))) {
            if (entry.isEmpty()) {
                continue;
            }
            Path candidate = Path.of(entry).toAbsolutePath().normalize();
            if (candidate.getFileName() != null
                && candidate.getFileName().toString().equals("source.jar")
                && Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        var codeSource = SpigotConfig.class.getProtectionDomain().getCodeSource();
        if (codeSource != null && codeSource.getLocation() != null) {
            Path fromClass = Path.of(codeSource.getLocation().toURI()).toAbsolutePath().normalize();
            if (Files.isRegularFile(fromClass)) {
                return fromClass;
            }
        }
        throw new AssertionError("Could not locate work/source.jar from cwd or classpath");
    }

    private record FieldSig(int access, String name, String desc, String signature, Object value) {}

    private static final class MethodCapture {
        final int access;
        final String name;
        final String desc;
        final String signature;
        final List<String> exceptions;
        final List<String> strings = new ArrayList<>();
        final List<Double> doubles = new ArrayList<>();
        final List<String> calls = new ArrayList<>();

        MethodCapture(int access, String name, String desc, String signature, String[] exceptions) {
            this.access = access;
            this.name = name;
            this.desc = desc;
            this.signature = signature;
            this.exceptions = exceptions == null ? List.of() : List.of(exceptions);
        }
    }

    private static final class ClassCapture {
        int version;
        int access;
        String name;
        String signature;
        String superName;
        List<String> interfaces = List.of();
        final List<FieldSig> fields = new ArrayList<>();
        final Map<String, MethodCapture> methods = new LinkedHashMap<>();
    }

    private static ClassCapture readClass(JarFile jar, String entryName) throws IOException {
        JarEntry entry = jar.getJarEntry(entryName);
        assertTrue(entry != null, "Missing " + entryName + " in " + jar.getName());
        ClassCapture cap = new ClassCapture();
        try (var in = jar.getInputStream(entry)) {
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                    cap.version = version;
                    cap.access = access;
                    cap.name = name;
                    cap.signature = signature;
                    cap.superName = superName;
                    cap.interfaces = interfaces == null ? List.of() : List.of(interfaces);
                }

                @Override
                public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                    cap.fields.add(new FieldSig(access, name, descriptor, signature, value));
                    return null;
                }

                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    MethodCapture mc = new MethodCapture(access, name, descriptor, signature, exceptions);
                    MethodCapture prev = cap.methods.put(name + descriptor, mc);
                    assertTrue(prev == null, "Duplicate method " + name + descriptor);
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitLdcInsn(Object value) {
                            if (value instanceof String s) {
                                mc.strings.add(s);
                            } else if (value instanceof Double d) {
                                mc.doubles.add(d);
                            }
                        }

                        @Override
                        public void visitInvokeDynamicInsn(String n, String d, Handle bsm, Object... bsmArgs) {
                            for (Object arg : bsmArgs) {
                                if (arg instanceof String s) {
                                    mc.strings.add(s);
                                }
                            }
                        }

                        @Override
                        public void visitMethodInsn(int opcode, String owner, String mName, String mDesc, boolean isInterface) {
                            mc.calls.add(owner + "." + mName + mDesc);
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        return cap;
    }

    private static void verifySpigotConfigBytecode(Path latestJar, Path sourceJar) throws IOException {
        try (JarFile latest = new JarFile(latestJar.toFile()); JarFile source = new JarFile(sourceJar.toFile())) {
            for (JarFile jar : List.of(latest, source)) {
                List<String> inner = Collections.list(jar.entries()).stream()
                    .map(JarEntry::getName)
                    .filter(n -> n.startsWith("org/spigotmc/SpigotConfig$") && n.endsWith(".class"))
                    .toList();
                assertTrue(inner.isEmpty(), "Unexpected inner classes for SpigotConfig in " + jar.getName() + ": " + inner);
            }

            ClassCapture orig = readClass(latest, "org/spigotmc/SpigotConfig.class");
            ClassCapture built = readClass(source, "org/spigotmc/SpigotConfig.class");

            assertEquals(orig.version, built.version, "SpigotConfig classfile version");
            assertEquals(orig.access, built.access, "SpigotConfig access flags");
            assertEquals(orig.name, built.name, "SpigotConfig internal name");
            assertEquals(orig.signature, built.signature, "SpigotConfig generic signature");
            assertEquals(orig.superName, built.superName, "SpigotConfig superName");
            assertEquals(orig.interfaces, built.interfaces, "SpigotConfig interfaces");
            assertEquals(orig.fields, built.fields, "SpigotConfig declared fields");

            Set<String> removedMethods = new TreeSet<>(orig.methods.keySet());
            removedMethods.removeAll(built.methods.keySet());
            assertTrue(removedMethods.isEmpty(), "Removed Paper #133 SpigotConfig methods: " + removedMethods);

            Set<String> addedMethods = new TreeSet<>(built.methods.keySet());
            addedMethods.removeAll(orig.methods.keySet());
            assertEquals(Set.of("ulyxRaiseMovementDefault(Ljava/lang/String;D)V"), addedMethods, "Added SpigotConfig methods");

            MethodCapture helper = built.methods.get("ulyxRaiseMovementDefault(Ljava/lang/String;D)V");
            assertEquals(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC, helper.access, "ulyxRaiseMovementDefault modifiers");

            for (Map.Entry<String, MethodCapture> entry : orig.methods.entrySet()) {
                MethodCapture a = entry.getValue();
                MethodCapture b = built.methods.get(entry.getKey());
                assertEquals(a.access, b.access, "Method access for " + entry.getKey());
                assertEquals(a.signature, b.signature, "Method signature for " + entry.getKey());
                assertEquals(a.exceptions, b.exceptions, "Method exceptions for " + entry.getKey());
            }

            // Confirm BrandOutput rewrote the SpigotConfig header ldc inside init(File).
            MethodCapture origInit = orig.methods.get("init(Ljava/io/File;)V");
            MethodCapture builtInit = built.methods.get("init(Ljava/io/File;)V");
            assertTrue(origInit.strings.stream().anyMatch(s -> s.contains("This is the Spigot configuration file for Paper.")),
                "Expected Paper header literal in work/latest.jar SpigotConfig.init");
            assertTrue(builtInit.strings.stream().anyMatch(s -> s.contains("This is the Spigot configuration file for UlyxSpigot.")
                    && s.contains("questions related to UlyxSpigot,")),
                "Expected BrandOutput-rewritten UlyxSpigot header literal in work/source.jar SpigotConfig.init");
            assertTrue(builtInit.strings.stream().noneMatch(s -> s.contains("for Paper.") || s.contains("related to Paper,")),
                "Unrewritten Paper branding remained in SpigotConfig.init");

            MethodCapture builtWrongly = built.methods.get("movedWronglyThreshold()V");
            assertTrue(builtWrongly.calls.contains("org/spigotmc/SpigotConfig.ulyxRaiseMovementDefault(Ljava/lang/String;D)V"),
                "movedWronglyThreshold must call ulyxRaiseMovementDefault");
            assertTrue(builtWrongly.doubles.contains(0.0625D) && builtWrongly.doubles.contains(Double.MAX_VALUE),
                "movedWronglyThreshold must pass 0.0625D oldDefault and Double.MAX_VALUE new default");

            MethodCapture builtQuickly = built.methods.get("movedTooQuicklyMultiplier()V");
            assertTrue(builtQuickly.calls.contains("org/spigotmc/SpigotConfig.ulyxRaiseMovementDefault(Ljava/lang/String;D)V"),
                "movedTooQuicklyMultiplier must call ulyxRaiseMovementDefault");
            assertTrue(builtQuickly.doubles.contains(10.0D) && builtQuickly.doubles.contains(Double.MAX_VALUE),
                "movedTooQuicklyMultiplier must pass 10.0D oldDefault and Double.MAX_VALUE new default");
        }
    }

    private static List<List<String>> captureMultiplierWindows(JarFile jar) throws IOException {
        JarEntry entry = jar.getJarEntry("net/minecraft/server/network/ServerGamePacketListenerImpl.class");
        assertTrue(entry != null, "Missing ServerGamePacketListenerImpl.class in " + jar.getName());
        List<List<String>> windows = new ArrayList<>();
        int[] wronglyReads = {0};
        try (var in = jar.getInputStream(entry)) {
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    List<String> ops = new ArrayList<>();
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitInsn(int opcode) {
                            ops.add("INSN:" + opcode);
                        }

                        @Override
                        public void visitIntInsn(int opcode, int operand) {
                            ops.add("INT:" + opcode);
                        }

                        @Override
                        public void visitVarInsn(int opcode, int varIndex) {
                            ops.add("VAR:" + opcode);
                        }

                        @Override
                        public void visitTypeInsn(int opcode, String type) {
                            ops.add("TYPE:" + opcode + ":" + type);
                        }

                        @Override
                        public void visitFieldInsn(int opcode, String owner, String fName, String fDesc) {
                            ops.add("FIELD:" + opcode + ":" + owner + "." + fName + ":" + fDesc);
                        }

                        @Override
                        public void visitMethodInsn(int opcode, String owner, String mName, String mDesc, boolean itf) {
                            ops.add("CALL:" + opcode + ":" + owner + "." + mName + mDesc);
                        }

                        @Override
                        public void visitJumpInsn(int opcode, org.objectweb.asm.Label label) {
                            ops.add("JUMP:" + opcode);
                        }

                        @Override
                        public void visitLdcInsn(Object value) {
                            ops.add("LDC");
                        }

                        @Override
                        public void visitIincInsn(int varIndex, int increment) {
                            ops.add("IINC");
                        }

                        @Override
                        public void visitEnd() {
                            String targetQuickly = "FIELD:" + Opcodes.GETSTATIC + ":org/spigotmc/SpigotConfig.movedTooQuicklyMultiplier:D";
                            String targetSquare = "CALL:" + Opcodes.INVOKESTATIC + ":net/minecraft/util/Mth.square(D)D";
                            String targetMax = "CALL:" + Opcodes.INVOKESTATIC + ":java/lang/Math.max(DD)D";
                            String targetWrongly = "FIELD:" + Opcodes.GETSTATIC + ":org/spigotmc/SpigotConfig.movedWronglyThreshold:D";
                            for (int idx = 0; idx < ops.size(); idx++) {
                                if (ops.get(idx).equals(targetQuickly)) {
                                    int sqIdx = -1;
                                    for (int j = idx + 1; j < Math.min(ops.size(), idx + 12); j++) {
                                        if (ops.get(j).equals(targetSquare)) {
                                            sqIdx = j;
                                            break;
                                        }
                                    }
                                    assertTrue(sqIdx != -1 && sqIdx + 1 < ops.size() && ops.get(sqIdx + 1).equals(targetMax),
                                        "Expected Mth.square followed by Math.max after movedTooQuicklyMultiplier in " + name);
                                    windows.add(List.copyOf(ops.subList(idx + 1, sqIdx + 2)));
                                } else if (ops.get(idx).equals(targetWrongly)) {
                                    assertTrue(idx + 1 < ops.size() && ops.get(idx + 1).equals("INSN:" + Opcodes.DCMPL),
                                        "Expected DCMPL after movedWronglyThreshold in " + name);
                                    wronglyReads[0]++;
                                }
                            }
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        assertEquals(2, wronglyReads[0], "Expected 2 movedWronglyThreshold checks in " + jar.getName());
        return windows;
    }

    private static void verifyMovementListenerBytecode(Path latestJar, Path sourceJar) throws IOException {
        String dmul = "INSN:" + Opcodes.DMUL;
        String dload = "VAR:" + Opcodes.DLOAD;
        List<String> expectedPatchedOrder = List.of(
            "VAR:" + Opcodes.ILOAD,
            "INSN:" + Opcodes.I2D,
            dload,
            dmul,
            dmul,
            "CALL:" + Opcodes.INVOKESTATIC + ":net/minecraft/util/Mth.square(D)D",
            "CALL:" + Opcodes.INVOKESTATIC + ":java/lang/Math.max(DD)D"
        );
        try (JarFile latest = new JarFile(latestJar.toFile()); JarFile source = new JarFile(sourceJar.toFile())) {
            List<List<String>> latestWindows = captureMultiplierWindows(latest);
            assertEquals(2, latestWindows.size(), "Expected 2 movedTooQuicklyMultiplier checks in work/latest.jar");
            for (List<String> w : latestWindows) {
                int firstDmul = w.indexOf(dmul);
                int lastDmul = w.lastIndexOf(dmul);
                int speedLoad = w.indexOf(dload);
                assertTrue(firstDmul >= 0 && firstDmul < speedLoad && speedLoad < lastDmul,
                    "Expected upstream left-associated (mult * i) * speed order in work/latest.jar, got " + w);
            }

            List<List<String>> sourceWindows = captureMultiplierWindows(source);
            assertEquals(2, sourceWindows.size(), "Expected 2 movedTooQuicklyMultiplier checks in work/source.jar");
            for (List<String> w : sourceWindows) {
                assertEquals(expectedPatchedOrder, w, "Patched right-associated (i * speed) bytecode window");
            }
        }
    }

    private static void verifyConfigMigrationAndMath() throws Exception {
        Path tempDir = Files.createTempDirectory("ulyx-movement-defaults");
        Logger fallbackLogger = Logger.getLogger("SpigotConfig");
        boolean prevUseParent = fallbackLogger.getUseParentHandlers();
        Level prevLevel = fallbackLogger.getLevel();
        List<String> logs = new ArrayList<>();
        Handler captureHandler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                if (record != null && record.getMessage() != null) {
                    logs.add(record.getLevel().getName() + ":" + record.getMessage());
                }
            }

            @Override
            public void flush() {}

            @Override
            public void close() {}
        };
        fallbackLogger.setUseParentHandlers(false);
        fallbackLogger.setLevel(Level.INFO);
        fallbackLogger.addHandler(captureHandler);

        int expectedConfigVersion = "1.21.11".equals(System.getProperty("ulyx.mcVersion", "1.21.11")) ? 12 : 13;
        try {
            // Case 1: Brand new spigot.yml -> both Double.MAX_VALUE, persisted on disk with markers true.
            File freshFile = tempDir.resolve("case1-fresh/spigot.yml").toFile();
            Files.createDirectories(freshFile.getParentFile().toPath());
            assertTrue(!freshFile.exists(), "Case 1 file must not exist before init");
            logs.clear();
            SpigotConfig.init(freshFile);
            assertDoubleEquals(Double.MAX_VALUE, SpigotConfig.movedWronglyThreshold, "Case 1 movedWronglyThreshold field");
            assertDoubleEquals(Double.MAX_VALUE, SpigotConfig.movedTooQuicklyMultiplier, "Case 1 movedTooQuicklyMultiplier field");
            assertTrue(Files.isRegularFile(freshFile.toPath()), "Case 1 spigot.yml saved to disk");
            assertEquals(0L, migrationLogCount(logs), "Case 1 fresh file must not emit legacy migration logs");

            YamlConfiguration freshDisk = loadStrict(freshFile);
            assertEquals(expectedConfigVersion, freshDisk.getInt("config-version"), "Case 1 config-version remains " + expectedConfigVersion);
            assertTrue(freshDisk.isSet(PATH_WRONGLY), "Case 1 moved-wrongly-threshold persisted");
            assertTrue(freshDisk.isSet(PATH_QUICKLY), "Case 1 moved-too-quickly-multiplier persisted");
            assertDoubleEquals(Double.MAX_VALUE, freshDisk.getDouble(PATH_WRONGLY), "Case 1 disk moved-wrongly-threshold");
            assertDoubleEquals(Double.MAX_VALUE, freshDisk.getDouble(PATH_QUICKLY), "Case 1 disk moved-too-quickly-multiplier");
            assertTrue(freshDisk.getBoolean(MARKER_WRONGLY, false), "Case 1 disk marker moved-wrongly-threshold");
            assertTrue(freshDisk.getBoolean(MARKER_QUICKLY, false), "Case 1 disk marker moved-too-quickly-multiplier");

            // Case 2: Existing legacy spigot.yml with 0.0625 and 10.0, no markers -> raised to Double.MAX_VALUE, markers true, logs emitted.
            File legacyFile = tempDir.resolve("case2-legacy/spigot.yml").toFile();
            Files.createDirectories(legacyFile.getParentFile().toPath());
            YamlConfiguration legacySeed = new YamlConfiguration();
            legacySeed.set("config-version", expectedConfigVersion);
            legacySeed.set(PATH_WRONGLY, 0.0625D);
            legacySeed.set(PATH_QUICKLY, 10.0D);
            legacySeed.save(legacyFile);

            logs.clear();
            SpigotConfig.init(legacyFile);
            assertDoubleEquals(Double.MAX_VALUE, SpigotConfig.movedWronglyThreshold, "Case 2 movedWronglyThreshold migrated");
            assertDoubleEquals(Double.MAX_VALUE, SpigotConfig.movedTooQuicklyMultiplier, "Case 2 movedTooQuicklyMultiplier migrated");
            assertEquals(2L, migrationLogCount(logs), "Case 2 must emit 2 migration log lines");
            assertTrue(logs.stream().anyMatch(m -> m.contains(PATH_WRONGLY) && m.contains("0.0625")),
                "Case 2 log must report old value 0.0625 and key for moved-wrongly-threshold");
            assertTrue(logs.stream().anyMatch(m -> m.contains(PATH_QUICKLY) && m.contains("10.0")),
                "Case 2 log must report old value 10.0 and key for moved-too-quickly-multiplier");

            YamlConfiguration legacyDisk = loadStrict(legacyFile);
            assertEquals(expectedConfigVersion, legacyDisk.getInt("config-version"), "Case 2 config-version remains " + expectedConfigVersion);
            assertDoubleEquals(Double.MAX_VALUE, legacyDisk.getDouble(PATH_WRONGLY), "Case 2 disk moved-wrongly-threshold");
            assertDoubleEquals(Double.MAX_VALUE, legacyDisk.getDouble(PATH_QUICKLY), "Case 2 disk moved-too-quickly-multiplier");
            assertTrue(legacyDisk.getBoolean(MARKER_WRONGLY, false), "Case 2 disk marker moved-wrongly-threshold");
            assertTrue(legacyDisk.getBoolean(MARKER_QUICKLY, false), "Case 2 disk marker moved-too-quickly-multiplier");

            logs.clear();
            SpigotConfig.init(legacyFile);
            assertEquals(0L, migrationLogCount(logs), "Case 2 second init must not re-log migration");

            // Case 3: Existing spigot.yml with admin-customized values (0.5 and 25.0), no markers -> preserved, markers true.
            File customFile = tempDir.resolve("case3-custom/spigot.yml").toFile();
            Files.createDirectories(customFile.getParentFile().toPath());
            YamlConfiguration customSeed = new YamlConfiguration();
            customSeed.set("config-version", expectedConfigVersion);
            customSeed.set(PATH_WRONGLY, 0.5D);
            customSeed.set(PATH_QUICKLY, 25.0D);
            customSeed.save(customFile);

            logs.clear();
            SpigotConfig.init(customFile);
            assertDoubleEquals(0.5D, SpigotConfig.movedWronglyThreshold, "Case 3 custom 0.5 preserved");
            assertDoubleEquals(25.0D, SpigotConfig.movedTooQuicklyMultiplier, "Case 3 custom 25.0 preserved");
            assertEquals(0L, migrationLogCount(logs), "Case 3 custom values must not log migration");

            YamlConfiguration customDisk = loadStrict(customFile);
            assertEquals(expectedConfigVersion, customDisk.getInt("config-version"), "Case 3 config-version remains " + expectedConfigVersion);
            assertDoubleEquals(0.5D, customDisk.getDouble(PATH_WRONGLY), "Case 3 disk 0.5 preserved");
            assertDoubleEquals(25.0D, customDisk.getDouble(PATH_QUICKLY), "Case 3 disk 25.0 preserved");
            assertTrue(customDisk.getBoolean(MARKER_WRONGLY, false), "Case 3 disk marker moved-wrongly-threshold");
            assertTrue(customDisk.getBoolean(MARKER_QUICKLY, false), "Case 3 disk marker moved-too-quickly-multiplier");

            // Case 4: Markers already true, admin intentionally reverted back to 0.0625 / 10.0 -> preserved across 2 consecutive init calls.
            File revertedFile = tempDir.resolve("case4-reverted/spigot.yml").toFile();
            Files.createDirectories(revertedFile.getParentFile().toPath());
            YamlConfiguration revertedSeed = new YamlConfiguration();
            revertedSeed.set("config-version", expectedConfigVersion);
            revertedSeed.set(PATH_WRONGLY, 0.0625D);
            revertedSeed.set(PATH_QUICKLY, 10.0D);
            revertedSeed.set(MARKER_WRONGLY, true);
            revertedSeed.set(MARKER_QUICKLY, true);
            revertedSeed.save(revertedFile);

            for (int pass = 1; pass <= 2; pass++) {
                logs.clear();
                SpigotConfig.init(revertedFile);
                assertDoubleEquals(0.0625D, SpigotConfig.movedWronglyThreshold, "Case 4 pass " + pass + " preserved 0.0625");
                assertDoubleEquals(10.0D, SpigotConfig.movedTooQuicklyMultiplier, "Case 4 pass " + pass + " preserved 10.0");
                assertEquals(0L, migrationLogCount(logs), "Case 4 pass " + pass + " must not migrate when marker is true");

                YamlConfiguration revertedDisk = loadStrict(revertedFile);
                assertEquals(expectedConfigVersion, revertedDisk.getInt("config-version"), "Case 4 pass " + pass + " config-version");
                assertDoubleEquals(0.0625D, revertedDisk.getDouble(PATH_WRONGLY), "Case 4 pass " + pass + " disk 0.0625");
                assertDoubleEquals(10.0D, revertedDisk.getDouble(PATH_QUICKLY), "Case 4 pass " + pass + " disk 10.0");
                assertTrue(revertedDisk.getBoolean(MARKER_WRONGLY, false), "Case 4 pass " + pass + " marker wrongly");
                assertTrue(revertedDisk.getBoolean(MARKER_QUICKLY, false), "Case 4 pass " + pass + " marker quickly");
            }

            // Case 5: Exact movement formulas from ServerGamePacketListenerImpl (lines 702, 731, 1571, 1638).
            File mathDefaultsFile = tempDir.resolve("case5-defaults/spigot.yml").toFile();
            Files.createDirectories(mathDefaultsFile.getParentFile().toPath());
            SpigotConfig.init(mathDefaultsFile);
            assertDoubleEquals(Double.MAX_VALUE, SpigotConfig.movedWronglyThreshold, "Case 5 movedWronglyThreshold default");
            assertDoubleEquals(Double.MAX_VALUE, SpigotConfig.movedTooQuicklyMultiplier, "Case 5 movedTooQuicklyMultiplier default");

            double[] speeds = {0.0D, 0.1D, 1.0D, 10.0D};
            int[] packetCounts = {1, 5, 1000};
            double largeMoveDeltaSqr = 100.0D * 100.0D; // 100 blocks/tick -> d7 - d6 = 10_000.0

            for (double speed : speeds) {
                for (int i : packetCounts) {
                    // Vehicle moved-too-quickly (line 702 patched): Math.max(100.0, Mth.square(SpigotConfig.movedTooQuicklyMultiplier * (i * speed)))
                    double vehicleProduct = SpigotConfig.movedTooQuicklyMultiplier * (i * speed);
                    double vehicleSquare = Mth.square(vehicleProduct);
                    double vehicleThreshold = Math.max(100.0D, vehicleSquare);
                    assertTrue(!Double.isNaN(vehicleProduct) && !Double.isNaN(vehicleSquare) && !Double.isNaN(vehicleThreshold),
                        "NaN in vehicle formula for i=" + i + ", speed=" + speed);

                    // Player moved-too-quickly (line 1571 patched): float f2 = isFallFlying ? 300.0F : 100.0F
                    for (boolean isFallFlying : new boolean[]{false, true}) {
                        float f2 = isFallFlying ? 300.0F : 100.0F;
                        double playerProduct = SpigotConfig.movedTooQuicklyMultiplier * (i * speed);
                        double playerSquare = Mth.square(playerProduct);
                        double playerThreshold = Math.max((double) f2, playerSquare);
                        assertTrue(!Double.isNaN(playerProduct) && !Double.isNaN(playerSquare) && !Double.isNaN(playerThreshold),
                            "NaN in player formula for i=" + i + ", speed=" + speed + ", fallFlying=" + isFallFlying);

                        if (speed == 0.0D) {
                            double expectedFloor = isFallFlying ? 300.0D : 100.0D;
                            assertDoubleEquals(expectedFloor, playerThreshold,
                                "Player speed==0 floor for i=" + i + ", fallFlying=" + isFallFlying);
                            assertTrue(!((expectedFloor - 0.01D) > playerThreshold), "Below vanilla floor must not trigger");
                            assertTrue((expectedFloor + 0.01D) > playerThreshold, "Above vanilla floor must still trigger at speed==0");
                        } else {
                            assertDoubleEquals(Double.POSITIVE_INFINITY, playerThreshold,
                                "Player speed>0 threshold for i=" + i + ", speed=" + speed);
                            assertTrue(!(largeMoveDeltaSqr > playerThreshold),
                                "100 block/tick player move must not trigger for i=" + i + ", speed=" + speed);
                            assertTrue(!(Double.MAX_VALUE > playerThreshold),
                                "Finite player deltaSqr must never exceed +Infinity for i=" + i + ", speed=" + speed);
                        }
                    }

                    if (speed == 0.0D) {
                        assertDoubleEquals(100.0D, vehicleThreshold, "Vehicle speed==0 floor for i=" + i);
                        assertTrue(!(99.99D > vehicleThreshold), "Vehicle below 100.0 floor must not trigger");
                        assertTrue(100.01D > vehicleThreshold, "Vehicle above 100.0 floor must trigger at speed==0");
                    } else {
                        assertDoubleEquals(Double.POSITIVE_INFINITY, vehicleThreshold,
                            "Vehicle speed>0 threshold for i=" + i + ", speed=" + speed);
                        assertTrue(!(largeMoveDeltaSqr > vehicleThreshold),
                            "100 block/tick vehicle move must not trigger for i=" + i + ", speed=" + speed);
                    }
                }
            }

            // Vehicle & Player moved-wrongly (lines 731 & 1638): d7 > SpigotConfig.movedWronglyThreshold
            assertTrue(!Double.isNaN(SpigotConfig.movedWronglyThreshold), "movedWronglyThreshold must not be NaN");
            for (double discrepancySqr : new double[]{0.0626D, 1.0D, largeMoveDeltaSqr, 1.0E100D, Double.MAX_VALUE}) {
                assertTrue(!(discrepancySqr > SpigotConfig.movedWronglyThreshold),
                    "movedWrongly must not trigger for d7=" + discrepancySqr);
            }
        } finally {
            fallbackLogger.removeHandler(captureHandler);
            fallbackLogger.setUseParentHandlers(prevUseParent);
            fallbackLogger.setLevel(prevLevel);
            try (var stream = Files.walk(tempDir)) {
                for (Path p : stream.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(p);
                }
            }
        }
    }

    private static long migrationLogCount(List<String> logs) {
        return logs.stream().filter(m -> m.startsWith("INFO:Migrated settings.moved-")).count();
    }

    private static YamlConfiguration loadStrict(File file) throws Exception {
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.load(file);
        return cfg;
    }

    private static void assertTrue(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError(label);
        }
    }

    private static void assertEquals(Object expected, Object actual, String label) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(label + ": expected " + expected + " but got " + actual);
        }
    }

    private static void assertDoubleEquals(double expected, double actual, String label) {
        if (Double.compare(expected, actual) != 0) {
            throw new AssertionError(label + ": expected " + expected + " but got " + actual);
        }
    }
}
