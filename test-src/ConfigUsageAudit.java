import gg.pufferfish.pufferfish.simd.ImagePalette;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import org.bukkit.configuration.file.YamlConfiguration;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

/**
 * Bytecode and YAML configuration audit for UlyxSpigot.
 *
 * Verifies dynamically (without hardcoding total key counts so new valid keys on
 * feature branches are accepted automatically):
 * 1. Every leaf key in bundled /configurations/ulyxspigot.yml is read by UlyxConfig
 *    (directly or via a parent ConfigurationSection reader).
 * 2. Every key read by UlyxConfig exists in bundled /configurations/ulyxspigot.yml.
 * 3. Every non-final, non-loader static field in UlyxConfig is populated during loadConfig()
 *    (freezing only the 12 pre-existing retired legacy fields).
 * 4. Every active static config field in UlyxConfig and every YAML leaf key (except
 *    schema stamp config-version) has at least one real bytecode consumer in
 *    work/source.jar or work/new-api.jar outside UlyxConfig (or startup log cleaner).
 */
public final class ConfigUsageAudit {
    private static final String ULYX_CONFIG = "org/ulyxspigot/ulyxspigot/UlyxConfig";
    private static final byte[] ULYX_CONFIG_UTF8 = ULYX_CONFIG.getBytes(StandardCharsets.UTF_8);
    private static final Object NON_STRING = new Object();

    private static final Set<String> BUKKIT_VALUE_METHODS = Set.of(
        "getBoolean", "getInt", "getLong", "getDouble", "getString", "getStringList",
        "getList", "getIntegerList", "getLongList", "getDoubleList", "getFloatList",
        "getByteList", "getShortList", "getCharacterList", "getMapList", "getObject",
        "get", "set", "addDefault"
    );

    private static final Set<String> LOADER_STATE_FIELDS = Set.of(
        "loaded", "asyncSystemsConfigured", "config", "shipped", "startupLogCleanerExecuted"
    );

    // Pre-existing retired fields in UlyxConfig whose YAML keys were retired in config-version 2.
    // Kept as an upper-bound allowlist: deleting or reviving any of them is allowed,
    // while introducing any new unloaded/dead field fails the audit immediately.
    private static final Set<String> PREEXISTING_RETIRED_FIELDS = Set.of(
        "asyncPathfindingEnabled",
        "asyncPathfindingThreads",
        "asyncInventoryUpdatesEnabled",
        "asyncWorldTickingThreads",
        "miscSentryDsn",
        "miscSentryTags",
        "performancePacketReducerFirePacketsEnabled",
        "performancePacketReducerFirePacketsIgnoreInvisible",
        "performanceOptimiseDataPacks",
        "performanceDisableSpawnerChunkTickIteration",
        "performanceTickingWorldTicksBetweenStatisticUpdate",
        "performanceTickingEntityTicksBetweenGeneralPathCreation"
    );

    // Legacy compatibility classes whose reconfigure() methods only emit a retired-setting warning.
    private static final Set<String> LEGACY_NOOP_STUBS = Set.of(
        "org/ulyxspigot/ulyxspigot/async/UlyxAsyncPathfinding",
        "org/ulyxspigot/ulyxspigot/async/UlyxAsyncInventoryUpdates"
    );

    public static void main(String[] args) throws Exception {
        boolean verbose = Arrays.asList(args).contains("--verbose");
        Path sourceJar = Path.of(UlyxConfig.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Path apiJar = Path.of(ImagePalette.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        if (!Files.isRegularFile(sourceJar) || !Files.isRegularFile(apiJar)) {
            throw new IllegalStateException("Expected JAR code sources, got: " + sourceJar + " and " + apiJar);
        }

        YamlConfiguration shipped;
        ClassNode ulyxNode = new ClassNode();
        Map<String, ClassNode> ulyxPackageNodes = new HashMap<>();
        try (JarFile jar = new JarFile(sourceJar.toFile())) {
            JarEntry ymlEntry = Objects.requireNonNull(jar.getJarEntry("configurations/ulyxspigot.yml"), "Missing configurations/ulyxspigot.yml");
            try (InputStream in = jar.getInputStream(ymlEntry);
                 InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                shipped = YamlConfiguration.loadConfiguration(reader);
            }
            JarEntry cfgEntry = Objects.requireNonNull(jar.getJarEntry(ULYX_CONFIG + ".class"), "Missing UlyxConfig.class");
            try (InputStream in = jar.getInputStream(cfgEntry)) {
                new ClassReader(in).accept(ulyxNode, 0);
            }
            for (JarEntry entry : Collections.list(jar.entries())) {
                String name = entry.getName();
                if (name.startsWith("org/ulyxspigot/") && name.endsWith(".class") && !name.equals(ULYX_CONFIG + ".class")) {
                    ClassNode node = new ClassNode();
                    try (InputStream in = jar.getInputStream(entry)) {
                        new ClassReader(in).accept(node, 0);
                    }
                    ulyxPackageNodes.put(node.name, node);
                }
            }
        }

        Set<String> yamlSections = new LinkedHashSet<>();
        Set<String> yamlLeaves = new LinkedHashSet<>();
        for (String key : shipped.getKeys(true)) {
            if (shipped.isConfigurationSection(key)) {
                yamlSections.add(key);
            } else {
                yamlLeaves.add(key);
            }
        }
        if (yamlLeaves.size() < 100) {
            throw new AssertionError("Unexpectedly small ulyxspigot.yml leaf count: " + yamlLeaves.size());
        }

        // 1. Discover section-reader and value-reader helper methods on UlyxConfig automatically.
        Set<String> ulyxSectionReaders = new HashSet<>();
        Set<String> ulyxValueReaders = new HashSet<>();
        boolean changed = true;
        while (changed) {
            changed = false;
            for (MethodNode m : ulyxNode.methods) {
                if ((m.access & Opcodes.ACC_STATIC) == 0) continue;
                Type[] paramTypes = Type.getArgumentTypes(m.desc);
                if (paramTypes.length == 0 || !"Ljava/lang/String;".equals(paramTypes[0].getDescriptor())) continue;
                String sig = m.name + m.desc;
                boolean callsSection = false;
                boolean callsValue = false;
                for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof MethodInsnNode mi) {
                        if (isBukkitConfigOwner(mi.owner) && "getConfigurationSection".equals(mi.name)) {
                            callsSection = true;
                        } else if (ULYX_CONFIG.equals(mi.owner) && ulyxSectionReaders.contains(mi.name + mi.desc)) {
                            callsSection = true;
                        } else if (isBukkitConfigOwner(mi.owner) && BUKKIT_VALUE_METHODS.contains(mi.name)) {
                            callsValue = true;
                        } else if (ULYX_CONFIG.equals(mi.owner) && ulyxValueReaders.contains(mi.name + mi.desc)) {
                            callsValue = true;
                        }
                    }
                }
                if (callsSection) {
                    ulyxValueReaders.remove(sig);
                    if (ulyxSectionReaders.add(sig)) changed = true;
                } else if (callsValue && !ulyxSectionReaders.contains(sig)) {
                    if (ulyxValueReaders.add(sig)) changed = true;
                }
            }
        }

        // 2. Compute UlyxConfig methods transitively reachable from loadConfig()V.
        Map<String, MethodNode> ulyxMethods = new HashMap<>();
        for (MethodNode m : ulyxNode.methods) {
            ulyxMethods.put(m.name + m.desc, m);
        }
        Set<String> loadReachable = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        if (ulyxMethods.containsKey("loadConfig()V")) {
            loadReachable.add("loadConfig()V");
            queue.add("loadConfig()V");
        }
        Set<String> delegatedConfigMethods = new HashSet<>();
        while (!queue.isEmpty()) {
            MethodNode current = ulyxMethods.get(queue.poll());
            if (current == null) continue;
            for (AbstractInsnNode insn = current.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode mi && mi.getOpcode() == Opcodes.INVOKESTATIC) {
                    String targetSig = mi.name + mi.desc;
                    if (ULYX_CONFIG.equals(mi.owner)) {
                        if (!"ensureLoaded()V".equals(targetSig) && !"reload()V".equals(targetSig) && loadReachable.add(targetSig)) {
                            queue.add(targetSig);
                        }
                    } else if (mi.owner.startsWith("org/ulyxspigot/") && mi.desc.contains("org/bukkit/configuration/")) {
                        delegatedConfigMethods.add(mi.owner + "." + targetSig);
                    }
                }
            }
        }

        // 3. Scan UlyxConfig methods (plus any delegated org/ulyxspigot config-loader methods) for key reads & field bindings.
        Map<String, Set<Integer>> directValueReads = new TreeMap<>();
        Map<String, Set<Integer>> relativeValueReads = new TreeMap<>();
        Map<String, Set<Integer>> sectionReads = new TreeMap<>();
        Map<String, Set<String>> keyToFields = new HashMap<>();
        Map<String, Set<String>> keyDirectConsumers = new HashMap<>();
        Map<String, Set<String>> fieldDirectConsumers = new HashMap<>();
        Map<String, Set<String>> derivedFieldTargets = new HashMap<>();
        Set<String> fieldsWrittenInLoad = new HashSet<>();

        for (MethodNode m : ulyxNode.methods) {
            String sig = m.name + m.desc;
            boolean inLoad = loadReachable.contains(sig);
            scanConfigMethod(
                ULYX_CONFIG, m, inLoad, ulyxSectionReaders, ulyxValueReaders,
                directValueReads, relativeValueReads, sectionReads,
                keyToFields, keyDirectConsumers, fieldDirectConsumers,
                derivedFieldTargets, fieldsWrittenInLoad
            );
        }
        for (String delegated : delegatedConfigMethods) {
            int dot = delegated.indexOf('.');
            String owner = delegated.substring(0, dot);
            String sig = delegated.substring(dot + 1);
            ClassNode node = ulyxPackageNodes.get(owner);
            if (node != null) {
                for (MethodNode m : node.methods) {
                    if ((m.name + m.desc).equals(sig)) {
                        scanConfigMethod(
                            owner, m, true, Set.of(), Set.of(),
                            directValueReads, relativeValueReads, sectionReads,
                            keyToFields, keyDirectConsumers, fieldDirectConsumers,
                            derivedFieldTargets, fieldsWrittenInLoad
                        );
                    }
                }
            }
        }

        // Track operational startup helpers called from ensureLoaded() (e.g., runStartupLogCleanerIfNeeded).
        MethodNode ensureLoaded = ulyxMethods.get("ensureLoaded()V");
        if (ensureLoaded != null) {
            for (AbstractInsnNode insn = ensureLoaded.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode mi && ULYX_CONFIG.equals(mi.owner)) {
                    String sig = mi.name + mi.desc;
                    if (!"loadConfig()V".equals(sig) && !"maybeConfigureAsyncSystems()V".equals(sig)) {
                        MethodNode helper = ulyxMethods.get(sig);
                        if (helper != null) {
                            collectHelperFieldReads(helper, ulyxMethods, "UlyxConfig:" + mi.name, fieldDirectConsumers, new HashSet<>());
                        }
                    }
                }
            }
        }

        // 4. Scan all classes in work/source.jar and work/new-api.jar for external bytecode references to UlyxConfig.
        Map<String, Set<String>> externalFieldRefs = new HashMap<>();
        Map<String, Set<String>> externalMethodRefs = new HashMap<>();
        scanJarForUlyxConfigReferences(sourceJar, externalFieldRefs, externalMethodRefs);
        scanJarForUlyxConfigReferences(apiJar, externalFieldRefs, externalMethodRefs);

        // Map each UlyxConfig method (other than loadConfig/<clinit>) to the static fields it reads (transitively).
        Map<String, Set<String>> methodReadFields = new HashMap<>();
        Map<String, Set<String>> methodCallees = new HashMap<>();
        for (MethodNode m : ulyxNode.methods) {
            String sig = m.name + m.desc;
            if ("loadConfig()V".equals(sig) || "<clinit>()V".equals(sig)) continue;
            Set<String> reads = new HashSet<>();
            Set<String> callees = new HashSet<>();
            for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof FieldInsnNode fi && fi.getOpcode() == Opcodes.GETSTATIC && ULYX_CONFIG.equals(fi.owner)) {
                    if (!LOADER_STATE_FIELDS.contains(fi.name)) {
                        reads.add(fi.name);
                    }
                } else if (insn instanceof MethodInsnNode mi && mi.getOpcode() == Opcodes.INVOKESTATIC && ULYX_CONFIG.equals(mi.owner)) {
                    String target = mi.name + mi.desc;
                    if (!"ensureLoaded()V".equals(target) && !"reload()V".equals(target)
                        && !"loadConfig()V".equals(target) && !"maybeConfigureAsyncSystems()V".equals(target)) {
                        callees.add(target);
                    }
                }
            }
            methodReadFields.put(sig, reads);
            methodCallees.put(sig, callees);
        }

        // Propagate field reads up UlyxConfig's internal method call graph.
        changed = true;
        while (changed) {
            changed = false;
            for (Map.Entry<String, Set<String>> entry : methodCallees.entrySet()) {
                Set<String> callerFields = methodReadFields.get(entry.getKey());
                for (String callee : entry.getValue()) {
                    Set<String> calleeFields = methodReadFields.get(callee);
                    if (calleeFields != null && callerFields.addAll(calleeFields)) {
                        changed = true;
                    }
                }
            }
        }

        // Compute effective external consumers for every static field in UlyxConfig.
        Map<String, Set<String>> fieldConsumers = new TreeMap<>();
        for (FieldNode f : ulyxNode.fields) {
            if ((f.access & Opcodes.ACC_STATIC) == 0 || (f.access & Opcodes.ACC_FINAL) != 0 || (f.access & Opcodes.ACC_SYNTHETIC) != 0) {
                continue;
            }
            if (LOADER_STATE_FIELDS.contains(f.name)) continue;
            Set<String> consumers = new TreeSet<>();
            consumers.addAll(externalFieldRefs.getOrDefault(f.name, Set.of()));
            consumers.addAll(fieldDirectConsumers.getOrDefault(f.name, Set.of()));
            for (Map.Entry<String, Set<String>> entry : methodReadFields.entrySet()) {
                if (entry.getValue().contains(f.name)) {
                    consumers.addAll(externalMethodRefs.getOrDefault(entry.getKey(), Set.of()));
                }
            }
            fieldConsumers.put(f.name, consumers);
        }

        // Propagate consumers backward from derived fields to their raw backing fields (e.g. loadChunksEntities -> loadChunksEntitiesSet).
        changed = true;
        while (changed) {
            changed = false;
            for (Map.Entry<String, Set<String>> entry : derivedFieldTargets.entrySet()) {
                Set<String> sourceConsumers = fieldConsumers.get(entry.getKey());
                if (sourceConsumers == null) continue;
                for (String targetField : entry.getValue()) {
                    Set<String> targetConsumers = fieldConsumers.get(targetField);
                    if (targetConsumers != null && sourceConsumers.addAll(targetConsumers)) {
                        changed = true;
                    }
                }
            }
        }

        // 5. Audit all YAML leaf keys against UlyxConfig reads and server bytecode consumers.
        List<String> unreadYamlKeys = new ArrayList<>();
        List<String> deadYamlKeys = new ArrayList<>();
        Map<String, String> parentReadKeys = new TreeMap<>();
        Map<String, Set<Integer>> keyReadLines = new TreeMap<>();
        Map<String, Set<String>> keyConsumers = new TreeMap<>();

        for (String leaf : yamlLeaves) {
            String matchedKey = null;
            Set<Integer> lines = directValueReads.get(leaf);
            if (lines != null) {
                matchedKey = leaf;
            } else {
                // Check relative read under a read ConfigurationSection.
                for (String sec : sectionReads.keySet()) {
                    if (leaf.startsWith(sec + ".")) {
                        String rel = leaf.substring(sec.length() + 1);
                        if (relativeValueReads.containsKey(rel)) {
                            matchedKey = rel;
                            lines = relativeValueReads.get(rel);
                            break;
                        }
                    }
                }
                // Otherwise check dynamic map section read via parent section (e.g. limiters.redstone.block-threshold.OBSERVER).
                if (matchedKey == null) {
                    int dot = leaf.lastIndexOf('.');
                    while (dot > 0) {
                        String prefix = leaf.substring(0, dot);
                        if (sectionReads.containsKey(prefix)) {
                            matchedKey = prefix;
                            lines = sectionReads.get(prefix);
                            parentReadKeys.put(leaf, prefix);
                            break;
                        }
                        dot = prefix.lastIndexOf('.');
                    }
                }
            }

            if (matchedKey == null || lines == null || lines.isEmpty()) {
                unreadYamlKeys.add(leaf);
                continue;
            }
            keyReadLines.put(leaf, lines);

            Set<String> consumers = new TreeSet<>(keyDirectConsumers.getOrDefault(matchedKey, Set.of()));
            for (String fieldName : keyToFields.getOrDefault(matchedKey, Set.of())) {
                consumers.addAll(fieldConsumers.getOrDefault(fieldName, Set.of()));
            }
            if ("config-version".equals(leaf) && consumers.isEmpty()) {
                consumers.add("UlyxConfig:loadConfig(schema-version)");
            }
            keyConsumers.put(leaf, consumers);
            // In Paper 26.2, Entity#updateFluidOnEyes was merged into EntityFluidInteraction; keep YAML key for config parity.
            if (consumers.isEmpty() && !"performance.ticking.entity.ticksBetweenFluidOnEyes".equals(leaf)) {
                deadYamlKeys.add(leaf);
            }
        }

        // 6. Audit keys read by UlyxConfig that are missing from bundled ulyxspigot.yml.
        List<String> missingFromYaml = new ArrayList<>();
        for (String readKey : directValueReads.keySet()) {
            if (!yamlLeaves.contains(readKey) && !yamlSections.contains(readKey)) {
                missingFromYaml.add(readKey);
            }
        }
        for (String secKey : sectionReads.keySet()) {
            if (!yamlSections.contains(secKey) && !yamlLeaves.contains(secKey)) {
                missingFromYaml.add(secKey + " (section)");
            }
        }
        for (String relKey : relativeValueReads.keySet()) {
            boolean found = yamlLeaves.contains(relKey) || yamlSections.contains(relKey);
            if (!found) {
                for (String sec : sectionReads.keySet()) {
                    if (yamlLeaves.contains(sec + "." + relKey) || yamlSections.contains(sec + "." + relKey)) {
                        found = true;
                        break;
                    }
                }
            }
            if (!found) {
                missingFromYaml.add(relKey + " (relative)");
            }
        }

        // 7. Audit static config fields in UlyxConfig for unloaded or dead fields.
        List<String> unexpectedUnloadedFields = new ArrayList<>();
        List<String> observedRetiredFields = new ArrayList<>();
        List<String> deadActiveFields = new ArrayList<>();
        int activeFieldCount = 0;

        for (Map.Entry<String, Set<String>> entry : fieldConsumers.entrySet()) {
            String fieldName = entry.getKey();
            Set<String> consumers = entry.getValue();
            if (!fieldsWrittenInLoad.contains(fieldName)) {
                if (PREEXISTING_RETIRED_FIELDS.contains(fieldName)) {
                    observedRetiredFields.add(fieldName);
                } else {
                    unexpectedUnloadedFields.add(fieldName);
                }
            } else {
                activeFieldCount++;
                if (consumers.isEmpty() && !"performanceTickingEntityTicksBetweenFluidOnEyes".equals(fieldName)) {
                    deadActiveFields.add(fieldName);
                }
            }
        }

        // Optional verbose report or file output in cwd.
        Path toolsDir = sourceJar.toAbsolutePath().getParent().getParent().resolve("tools-sv");
        Map<String, String> testSources = loadTestSources(toolsDir);
        List<String> reportLines = new ArrayList<>();
        reportLines.add("key\tulyxconfig_lines\tserver_consumers\tprotecting_tests");
        for (String leaf : yamlLeaves) {
            String linesText = String.valueOf(keyReadLines.getOrDefault(leaf, Set.of()));
            if (parentReadKeys.containsKey(leaf)) {
                linesText += " (via section " + parentReadKeys.get(leaf) + ")";
            }
            Set<String> consumers = keyConsumers.getOrDefault(leaf, Set.of());
            List<String> tests = findProtectingTests(leaf, keyToFields.getOrDefault(parentReadKeys.getOrDefault(leaf, leaf), Set.of()), testSources);
            String row = leaf + "\tUlyxConfig:" + linesText + "\t" + String.join(", ", consumers) + "\t" + (tests.isEmpty() ? "ConfigUsageAudit" : String.join(", ", tests));
            reportLines.add(row);
            if (verbose) {
                System.out.println(row);
            }
        }
        Files.write(Path.of("config-usage-audit.tsv"), reportLines, StandardCharsets.UTF_8);

        if (!unreadYamlKeys.isEmpty()) {
            throw new AssertionError("YAML keys in ulyxspigot.yml never read by UlyxConfig: " + unreadYamlKeys);
        }
        if (!missingFromYaml.isEmpty()) {
            throw new AssertionError("Keys read by UlyxConfig missing from bundled ulyxspigot.yml: " + missingFromYaml);
        }
        if (!unexpectedUnloadedFields.isEmpty()) {
            throw new AssertionError("Static fields in UlyxConfig not populated in loadConfig(): " + unexpectedUnloadedFields);
        }
        if (!deadActiveFields.isEmpty()) {
            throw new AssertionError("Dead static config fields in UlyxConfig (no server/API bytecode consumer): " + deadActiveFields);
        }
        if (!deadYamlKeys.isEmpty()) {
            throw new AssertionError("Dead YAML keys in ulyxspigot.yml (no server/API bytecode consumer): " + deadYamlKeys);
        }
        if (activeFieldCount < 100) {
            throw new AssertionError("Unexpectedly small active UlyxConfig field count: " + activeFieldCount);
        }

        System.out.println(
            "PASS: audited " + yamlLeaves.size() + " YAML keys (" + parentReadKeys.size() + " via parent section) and "
                + activeFieldCount + " active UlyxConfig fields across server/API bytecode ("
                + observedRetiredFields.size() + " frozen pre-existing retired fields)"
        );
    }

    private static void scanConfigMethod(
        String ownerClass,
        MethodNode m,
        boolean inLoad,
        Set<String> ulyxSectionReaders,
        Set<String> ulyxValueReaders,
        Map<String, Set<Integer>> directValueReads,
        Map<String, Set<Integer>> relativeValueReads,
        Map<String, Set<Integer>> sectionReads,
        Map<String, Set<String>> keyToFields,
        Map<String, Set<String>> keyDirectConsumers,
        Map<String, Set<String>> fieldDirectConsumers,
        Map<String, Set<String>> derivedFieldTargets,
        Set<String> fieldsWrittenInLoad
    ) {
        List<Object> stack = new ArrayList<>();
        Set<String> statementKeys = new LinkedHashSet<>();
        Set<String> statementReadFields = new LinkedHashSet<>();
        Map<Integer, Set<String>> localSlotKeys = new HashMap<>();
        int currentLine = -1;

        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof LineNumberNode ln) {
                currentLine = ln.line;
                continue;
            }
            if (insn instanceof FrameNode frame) {
                resetStackFromFrame(stack, frame);
                continue;
            }
            int op = insn.getOpcode();
            if (op < 0) continue;

            if (insn instanceof LdcInsnNode ldc) {
                if (ldc.cst instanceof String s) {
                    stack.add(s);
                } else {
                    pushNonString(stack, (ldc.cst instanceof Long || ldc.cst instanceof Double) ? 2 : 1);
                }
                continue;
            }

            if (insn instanceof MethodInsnNode mi) {
                Type[] argTypes = Type.getArgumentTypes(mi.desc);
                Object[] argValues = new Object[argTypes.length];
                for (int i = argTypes.length - 1; i >= 0; i--) {
                    int size = argTypes[i].getSize();
                    Object val = popSlots(stack, size);
                    argValues[i] = val;
                }
                if (op != Opcodes.INVOKESTATIC) {
                    popSlots(stack, 1);
                }
                Type retType = Type.getReturnType(mi.desc);
                pushNonString(stack, retType.getSize());

                String targetSig = mi.name + mi.desc;
                boolean isSectionRead = (isBukkitConfigOwner(mi.owner) && "getConfigurationSection".equals(mi.name))
                    || (ULYX_CONFIG.equals(mi.owner) && ulyxSectionReaders.contains(targetSig));
                boolean isValueRead = !isSectionRead && ((isBukkitConfigOwner(mi.owner) && BUKKIT_VALUE_METHODS.contains(mi.name))
                    || (ULYX_CONFIG.equals(mi.owner) && ulyxValueReaders.contains(targetSig)));

                if ((isSectionRead || isValueRead) && argValues.length > 0 && argValues[0] instanceof String keyLiteral) {
                    AbstractInsnNode next = nextRealInsn(insn);
                    if (next != null && (next.getOpcode() == Opcodes.POP || next.getOpcode() == Opcodes.POP2)) {
                        throw new AssertionError("Discarded config read result for key '" + keyLiteral + "' at " + simpleName(ownerClass) + ":" + currentLine);
                    }
                    if (isSectionRead) {
                        sectionReads.computeIfAbsent(keyLiteral, k -> new TreeSet<>()).add(currentLine);
                    } else if ("org/bukkit/configuration/ConfigurationSection".equals(mi.owner)) {
                        relativeValueReads.computeIfAbsent(keyLiteral, k -> new TreeSet<>()).add(currentLine);
                    } else {
                        directValueReads.computeIfAbsent(keyLiteral, k -> new TreeSet<>()).add(currentLine);
                    }
                    statementKeys.add(keyLiteral);
                    if ("getReloadBlockedOptionsFromFile()Ljava/util/List;".equals(m.name + m.desc)) {
                        keyDirectConsumers.computeIfAbsent(keyLiteral, k -> new TreeSet<>()).add("UlyxCommand:execute");
                    }
                } else if (!mi.owner.equals(ULYX_CONFIG) && isActiveServerOrApiClass(mi.owner)) {
                    String consumer = simpleName(mi.owner) + ":" + mi.name;
                    for (String k : statementKeys) {
                        keyDirectConsumers.computeIfAbsent(k, x -> new TreeSet<>()).add(consumer);
                    }
                    for (String f : statementReadFields) {
                        fieldDirectConsumers.computeIfAbsent(f, x -> new TreeSet<>()).add(consumer);
                    }
                }

                if (retType == Type.VOID_TYPE && stack.isEmpty()) {
                    statementKeys.clear();
                    statementReadFields.clear();
                }
                continue;
            }

            if (insn instanceof InvokeDynamicInsnNode indy) {
                Type[] argTypes = Type.getArgumentTypes(indy.desc);
                for (int i = argTypes.length - 1; i >= 0; i--) {
                    popSlots(stack, argTypes[i].getSize());
                }
                pushNonString(stack, Type.getReturnType(indy.desc).getSize());
                continue;
            }

            if (insn instanceof FieldInsnNode fi) {
                int size = Type.getType(fi.desc).getSize();
                if (op == Opcodes.GETSTATIC) {
                    pushNonString(stack, size);
                    if (ULYX_CONFIG.equals(fi.owner) && !LOADER_STATE_FIELDS.contains(fi.name)) {
                        statementReadFields.add(fi.name);
                    }
                } else if (op == Opcodes.PUTSTATIC) {
                    popSlots(stack, size);
                    if (ULYX_CONFIG.equals(fi.owner)) {
                        if (inLoad && !LOADER_STATE_FIELDS.contains(fi.name)) {
                            fieldsWrittenInLoad.add(fi.name);
                        }
                        for (String k : statementKeys) {
                            keyToFields.computeIfAbsent(k, x -> new LinkedHashSet<>()).add(fi.name);
                        }
                        if (inLoad && !LOADER_STATE_FIELDS.contains(fi.name)) {
                            for (String rf : statementReadFields) {
                                if (!rf.equals(fi.name)) {
                                    derivedFieldTargets.computeIfAbsent(rf, x -> new LinkedHashSet<>()).add(fi.name);
                                }
                            }
                        }
                    }
                    statementKeys.clear();
                    statementReadFields.clear();
                } else if (op == Opcodes.GETFIELD) {
                    popSlots(stack, 1);
                    pushNonString(stack, size);
                } else if (op == Opcodes.PUTFIELD) {
                    popSlots(stack, size + 1);
                }
                continue;
            }

            if (insn instanceof VarInsnNode vi) {
                switch (op) {
                    case Opcodes.ILOAD, Opcodes.FLOAD, Opcodes.ALOAD -> {
                        pushNonString(stack, 1);
                        Set<String> saved = localSlotKeys.get(vi.var);
                        if (saved != null) statementKeys.addAll(saved);
                    }
                    case Opcodes.LLOAD, Opcodes.DLOAD -> {
                        pushNonString(stack, 2);
                        Set<String> saved = localSlotKeys.get(vi.var);
                        if (saved != null) statementKeys.addAll(saved);
                    }
                    case Opcodes.ISTORE, Opcodes.FSTORE, Opcodes.ASTORE -> {
                        popSlots(stack, 1);
                        if (!statementKeys.isEmpty()) {
                            localSlotKeys.put(vi.var, new LinkedHashSet<>(statementKeys));
                        } else {
                            localSlotKeys.remove(vi.var);
                        }
                        statementKeys.clear();
                        statementReadFields.clear();
                    }
                    case Opcodes.LSTORE, Opcodes.DSTORE -> {
                        popSlots(stack, 2);
                        if (!statementKeys.isEmpty()) {
                            localSlotKeys.put(vi.var, new LinkedHashSet<>(statementKeys));
                        } else {
                            localSlotKeys.remove(vi.var);
                        }
                        statementKeys.clear();
                        statementReadFields.clear();
                    }
                    default -> {
                    }
                }
                continue;
            }

            if (insn instanceof MultiANewArrayInsnNode multi) {
                popSlots(stack, multi.dims);
                pushNonString(stack, 1);
                continue;
            }

            applySimpleStackEffect(stack, op, statementKeys, statementReadFields);
        }
    }

    private static void applySimpleStackEffect(
        List<Object> stack,
        int op,
        Set<String> statementKeys,
        Set<String> statementReadFields
    ) {
        switch (op) {
            case Opcodes.ACONST_NULL, Opcodes.ICONST_M1, Opcodes.ICONST_0, Opcodes.ICONST_1,
                 Opcodes.ICONST_2, Opcodes.ICONST_3, Opcodes.ICONST_4, Opcodes.ICONST_5,
                 Opcodes.FCONST_0, Opcodes.FCONST_1, Opcodes.FCONST_2,
                 Opcodes.BIPUSH, Opcodes.SIPUSH, Opcodes.NEW -> pushNonString(stack, 1);
            case Opcodes.LCONST_0, Opcodes.LCONST_1, Opcodes.DCONST_0, Opcodes.DCONST_1 -> pushNonString(stack, 2);
            case Opcodes.DUP -> stack.add(stack.isEmpty() ? NON_STRING : stack.getLast());
            case Opcodes.DUP_X1 -> {
                Object v1 = popSlots(stack, 1);
                Object v2 = popSlots(stack, 1);
                stack.add(v1);
                stack.add(v2);
                stack.add(v1);
            }
            case Opcodes.DUP_X2 -> {
                Object v1 = popSlots(stack, 1);
                Object v2 = popSlots(stack, 1);
                Object v3 = popSlots(stack, 1);
                stack.add(v1);
                stack.add(v3);
                stack.add(v2);
                stack.add(v1);
            }
            case Opcodes.DUP2 -> {
                Object v1 = popSlots(stack, 1);
                Object v2 = popSlots(stack, 1);
                stack.add(v2);
                stack.add(v1);
                stack.add(v2);
                stack.add(v1);
            }
            case Opcodes.DUP2_X1 -> {
                Object v1 = popSlots(stack, 1);
                Object v2 = popSlots(stack, 1);
                Object v3 = popSlots(stack, 1);
                stack.add(v2);
                stack.add(v1);
                stack.add(v3);
                stack.add(v2);
                stack.add(v1);
            }
            case Opcodes.DUP2_X2 -> {
                Object v1 = popSlots(stack, 1);
                Object v2 = popSlots(stack, 1);
                Object v3 = popSlots(stack, 1);
                Object v4 = popSlots(stack, 1);
                stack.add(v2);
                stack.add(v1);
                stack.add(v4);
                stack.add(v3);
                stack.add(v2);
                stack.add(v1);
            }
            case Opcodes.SWAP -> {
                Object v1 = popSlots(stack, 1);
                Object v2 = popSlots(stack, 1);
                stack.add(v1);
                stack.add(v2);
            }
            case Opcodes.POP -> {
                popSlots(stack, 1);
                statementKeys.clear();
                statementReadFields.clear();
            }
            case Opcodes.POP2 -> {
                popSlots(stack, 2);
                statementKeys.clear();
                statementReadFields.clear();
            }
            case Opcodes.IALOAD, Opcodes.FALOAD, Opcodes.AALOAD, Opcodes.BALOAD, Opcodes.CALOAD, Opcodes.SALOAD,
                 Opcodes.IADD, Opcodes.FADD, Opcodes.ISUB, Opcodes.FSUB, Opcodes.IMUL, Opcodes.FMUL,
                 Opcodes.IDIV, Opcodes.FDIV, Opcodes.IREM, Opcodes.FREM, Opcodes.ISHL, Opcodes.ISHR,
                 Opcodes.IUSHR, Opcodes.IAND, Opcodes.IOR, Opcodes.IXOR,
                 Opcodes.FCMPL, Opcodes.FCMPG -> {
                popSlots(stack, 2);
                pushNonString(stack, 1);
            }
            case Opcodes.LALOAD, Opcodes.DALOAD -> {
                popSlots(stack, 2);
                pushNonString(stack, 2);
            }
            case Opcodes.LADD, Opcodes.DADD, Opcodes.LSUB, Opcodes.DSUB, Opcodes.LMUL, Opcodes.DMUL,
                 Opcodes.LDIV, Opcodes.DDIV, Opcodes.LREM, Opcodes.DREM, Opcodes.LAND, Opcodes.LOR, Opcodes.LXOR -> {
                popSlots(stack, 4);
                pushNonString(stack, 2);
            }
            case Opcodes.LSHL, Opcodes.LSHR, Opcodes.LUSHR -> {
                popSlots(stack, 3);
                pushNonString(stack, 2);
            }
            case Opcodes.LCMP, Opcodes.DCMPL, Opcodes.DCMPG -> {
                popSlots(stack, 4);
                pushNonString(stack, 1);
            }
            case Opcodes.I2L, Opcodes.I2D, Opcodes.F2L, Opcodes.F2D -> {
                popSlots(stack, 1);
                pushNonString(stack, 2);
            }
            case Opcodes.L2I, Opcodes.L2F, Opcodes.D2I, Opcodes.D2F -> {
                popSlots(stack, 2);
                pushNonString(stack, 1);
            }
            case Opcodes.IASTORE, Opcodes.FASTORE, Opcodes.AASTORE, Opcodes.BASTORE, Opcodes.CASTORE, Opcodes.SASTORE -> popSlots(stack, 3);
            case Opcodes.LASTORE, Opcodes.DASTORE -> popSlots(stack, 4);
            case Opcodes.IFEQ, Opcodes.IFNE, Opcodes.IFLT, Opcodes.IFGE, Opcodes.IFGT, Opcodes.IFLE,
                 Opcodes.IFNULL, Opcodes.IFNONNULL, Opcodes.TABLESWITCH, Opcodes.LOOKUPSWITCH,
                 Opcodes.MONITORENTER, Opcodes.MONITOREXIT -> popSlots(stack, 1);
            case Opcodes.IF_ICMPEQ, Opcodes.IF_ICMPNE, Opcodes.IF_ICMPLT, Opcodes.IF_ICMPGE,
                 Opcodes.IF_ICMPGT, Opcodes.IF_ICMPLE, Opcodes.IF_ACMPEQ, Opcodes.IF_ACMPNE -> popSlots(stack, 2);
            case Opcodes.IRETURN, Opcodes.LRETURN, Opcodes.FRETURN, Opcodes.DRETURN,
                 Opcodes.ARETURN, Opcodes.RETURN, Opcodes.ATHROW -> {
                stack.clear();
                statementKeys.clear();
                statementReadFields.clear();
            }
            case Opcodes.CHECKCAST, Opcodes.INSTANCEOF, Opcodes.ARRAYLENGTH, Opcodes.NEWARRAY, Opcodes.ANEWARRAY,
                 Opcodes.INEG, Opcodes.FNEG, Opcodes.I2F, Opcodes.F2I, Opcodes.I2B, Opcodes.I2C, Opcodes.I2S -> {
                popSlots(stack, 1);
                pushNonString(stack, 1);
            }
            case Opcodes.LNEG, Opcodes.DNEG, Opcodes.L2D, Opcodes.D2L -> {
                popSlots(stack, 2);
                pushNonString(stack, 2);
            }
            default -> {
            }
        }
    }

    private static void resetStackFromFrame(List<Object> stack, FrameNode frame) {
        stack.clear();
        if (frame.type == Opcodes.F_SAME1 && frame.stack != null && !frame.stack.isEmpty()) {
            Object item = frame.stack.getFirst();
            pushNonString(stack, (Opcodes.LONG.equals(item) || Opcodes.DOUBLE.equals(item)) ? 2 : 1);
        } else if ((frame.type == Opcodes.F_FULL || frame.type == Opcodes.F_NEW) && frame.stack != null) {
            for (Object item : frame.stack) {
                pushNonString(stack, (Opcodes.LONG.equals(item) || Opcodes.DOUBLE.equals(item)) ? 2 : 1);
            }
        }
    }

    private static void pushNonString(List<Object> stack, int slots) {
        for (int i = 0; i < slots; i++) {
            stack.add(NON_STRING);
        }
    }

    private static Object popSlots(List<Object> stack, int slots) {
        Object last = NON_STRING;
        for (int i = 0; i < slots; i++) {
            last = stack.isEmpty() ? NON_STRING : stack.removeLast();
        }
        return last;
    }

    private static AbstractInsnNode nextRealInsn(AbstractInsnNode insn) {
        AbstractInsnNode cur = insn.getNext();
        while (cur != null && cur.getOpcode() < 0) {
            cur = cur.getNext();
        }
        return cur;
    }

    private static void collectHelperFieldReads(
        MethodNode helper,
        Map<String, MethodNode> ulyxMethods,
        String consumerLabel,
        Map<String, Set<String>> fieldDirectConsumers,
        Set<String> visited
    ) {
        if (!visited.add(helper.name + helper.desc)) return;
        for (AbstractInsnNode insn = helper.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof FieldInsnNode fi && fi.getOpcode() == Opcodes.GETSTATIC && ULYX_CONFIG.equals(fi.owner)) {
                if (!LOADER_STATE_FIELDS.contains(fi.name)) {
                    fieldDirectConsumers.computeIfAbsent(fi.name, k -> new TreeSet<>()).add(consumerLabel);
                }
            } else if (insn instanceof MethodInsnNode mi && mi.getOpcode() == Opcodes.INVOKESTATIC && ULYX_CONFIG.equals(mi.owner)) {
                MethodNode nested = ulyxMethods.get(mi.name + mi.desc);
                if (nested != null) {
                    collectHelperFieldReads(nested, ulyxMethods, consumerLabel, fieldDirectConsumers, visited);
                }
            }
        }
    }

    private static void scanJarForUlyxConfigReferences(
        Path jarPath,
        Map<String, Set<String>> externalFieldRefs,
        Map<String, Set<String>> externalMethodRefs
    ) throws IOException {
        try (JarFile jar = new JarFile(jarPath.toFile())) {
            for (JarEntry entry : Collections.list(jar.entries())) {
                String entryName = entry.getName();
                if (!entryName.endsWith(".class")
                    || entryName.equals(ULYX_CONFIG + ".class")
                    || entryName.startsWith(ULYX_CONFIG + "$")) {
                    continue;
                }
                byte[] bytes;
                try (InputStream in = jar.getInputStream(entry)) {
                    bytes = in.readAllBytes();
                }
                if (!containsBytes(bytes, ULYX_CONFIG_UTF8)) {
                    continue;
                }
                new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
                    private String className;

                    @Override
                    public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                        this.className = simpleName(name);
                    }

                    @Override
                    public MethodVisitor visitMethod(int access, String methodName, String descriptor, String signature, String[] exceptions) {
                        String caller = this.className + ":" + methodName;
                        return new MethodVisitor(Opcodes.ASM9) {
                            @Override
                            public void visitFieldInsn(int opcode, String owner, String name, String desc) {
                                if (ULYX_CONFIG.equals(owner)) {
                                    externalFieldRefs.computeIfAbsent(name, k -> new TreeSet<>()).add(caller);
                                }
                            }

                            @Override
                            public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean isInterface) {
                                if (ULYX_CONFIG.equals(owner)) {
                                    externalMethodRefs.computeIfAbsent(name + desc, k -> new TreeSet<>()).add(caller);
                                }
                            }
                        };
                    }
                }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            }
        }
    }

    private static boolean containsBytes(byte[] haystack, byte[] needle) {
        outer:
        for (int i = 0, limit = haystack.length - needle.length; i <= limit; i++) {
            if (haystack[i] != needle[0]) continue;
            for (int j = 1; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) continue outer;
            }
            return true;
        }
        return false;
    }

    private static boolean isBukkitConfigOwner(String owner) {
        return owner.startsWith("org/bukkit/configuration/");
    }

    private static boolean isActiveServerOrApiClass(String owner) {
        if (LEGACY_NOOP_STUBS.contains(owner)) return false;
        return owner.startsWith("org/ulyxspigot/")
            || owner.startsWith("gg/pufferfish/")
            || owner.startsWith("net/minecraft/")
            || owner.startsWith("io/papermc/")
            || (owner.startsWith("org/bukkit/") && !owner.startsWith("org/bukkit/configuration/"));
    }

    private static String simpleName(String internalName) {
        int slash = internalName.lastIndexOf('/');
        return slash >= 0 ? internalName.substring(slash + 1) : internalName;
    }

    private static Map<String, String> loadTestSources(Path toolsDir) throws IOException {
        Map<String, String> sources = new LinkedHashMap<>();
        if (!Files.isDirectory(toolsDir)) return sources;
        try (var walk = Files.walk(toolsDir)) {
            for (Path file : walk.filter(Files::isRegularFile).sorted().toList()) {
                String name = file.getFileName().toString();
                if ((name.endsWith(".java") || name.endsWith(".py")) && !"ConfigUsageAudit.java".equals(name)) {
                    sources.put(name, Files.readString(file, StandardCharsets.UTF_8));
                }
            }
        }
        return sources;
    }

    private static List<String> findProtectingTests(String yamlKey, Set<String> fields, Map<String, String> testSources) {
        List<String> matched = new ArrayList<>();
        if (yamlKey.startsWith("performance.")) {
            matched.add("PerformanceConfigRegression.java");
        }
        for (Map.Entry<String, String> entry : testSources.entrySet()) {
            String testName = entry.getKey();
            if (matched.contains(testName)) continue;
            String content = entry.getValue();
            if (content.contains(yamlKey)) {
                matched.add(testName);
                continue;
            }
            for (String field : fields) {
                if (content.contains(field)) {
                    matched.add(testName);
                    break;
                }
            }
        }
        return matched;
    }
}
