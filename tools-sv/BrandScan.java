import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.regex.Pattern;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Static ASM + META-INF brand scanner for UlyxSpigot bootstrap evidence (Phase 9-B).
 *
 * Scans:
 *   1. META-INF/MANIFEST.MF and text metadata under META-INF/ in outer Paperclip JAR,
 *      inner server JAR (META-INF/versions/.../*.jar), and inner API JAR (META-INF/libraries/.../paper-api-*.jar).
 *   2. Bytecode String constants (FieldVisitor ConstantValue, MethodVisitor.visitLdcInsn,
 *      and MethodVisitor.visitInvokeDynamicInsn StringConcatFactory bootstrap arguments) across:
 *        - io/papermc/paperclip/** in the outer Paperclip JAR
 *        - all .class entries in the inner server JAR
 *        - all .class entries in the inner API JAR
 *   3. Cross-references hits against the 20 server + 3 API classes rewritten by tools-sv/BrandOutput.java.
 *
 * Standalone evidence tool only — not packaged into the server or API JAR.
 */
public final class BrandScan {
    private static final Pattern PAPER_CI = Pattern.compile("paper", Pattern.CASE_INSENSITIVE);
    private static final Pattern EXACT_WORD_PAPER = Pattern.compile("\\bPaper\\b");
    private static final Pattern DOTTED_OR_NAMESPACED_KEY = Pattern.compile(
        "^(?:Paper|paper|paperclip|papermc|bukkit|spigot|minecraft|ulyxspigot)[.:/][A-Za-z0-9_./:-]+$"
    );
    private static final Pattern LOWER_IDENTIFIER_TOKEN = Pattern.compile("^[a-z0-9_./:-]+$");

    // Exact 3 API classes rewritten by tools-sv/BrandOutput.java (args.length == 2 branch).
    private static final Set<String> API_BRANDOUTPUT_CLASSES = Set.of(
        "co/aikar/timings/TimingHandler",
        "org/bukkit/plugin/EventExecutor",
        "org/bukkit/plugin/java/JavaPlugin"
    );

    // Exact 20 server classes rewritten by tools-sv/BrandOutput.java (args.length == 3 branch).
    private static final Set<String> SERVER_BRANDOUTPUT_CLASSES = Set.of(
        "ca/spottedleaf/moonrise/paper/PaperHooks",
        "net/minecraft/server/network/ServerConnectionListener",
        "net/minecraft/server/MinecraftServer",
        "net/minecraft/server/gui/MinecraftServerGui",
        "net/minecraft/commands/Commands",
        "io/papermc/paper/util/MCUtil",
        "io/papermc/paper/SparksFly",
        "org/spigotmc/WatchdogThread",
        "org/spigotmc/SpigotConfig",
        "org/bukkit/craftbukkit/Main$1",
        "org/bukkit/craftbukkit/scheduler/CraftScheduler",
        "net/minecraft/world/damagesource/DamageSource",
        "io/papermc/paper/command/PaperCommand",
        "io/papermc/paper/command/PaperPluginsCommand",
        "io/papermc/paper/command/subcommands/ReloadCommand",
        "io/papermc/paper/configuration/Configurations",
        "io/papermc/paper/configuration/PaperConfigurations",
        "io/papermc/paper/pluginremap/PluginRemapper",
        "io/papermc/paper/plugin/PluginInitializerManager",
        "io/papermc/paper/plugin/entrypoint/strategy/LegacyPluginLoadingStrategy"
    );

    private static final String CONTAINER_OUTER = "outer-paperclip";
    private static final String CONTAINER_SERVER = "inner-server";
    private static final String CONTAINER_API = "inner-api";

    private record HitRow(
        String container,
        String archiveEntry,
        String target,
        String member,
        String sourceKind,
        String lineNo,
        boolean exactWordPaper,
        boolean inBrandOutputList,
        String category,
        String sinkHint,
        String rawValue
    ) {}

    private static final class PendingHit {
        final String member;
        final String sourceKind;
        final String lineNo;
        final String rawValue;
        String sinkHint = "-";

        PendingHit(String member, String sourceKind, String lineNo, String rawValue) {
            this.member = member;
            this.sourceKind = sourceKind;
            this.lineNo = lineNo;
            this.rawValue = rawValue;
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException("Usage: BrandScan <UlyxSpigot-jar> <output-brand-scan.tsv>");
        }
        Path outerJarPath = Path.of(args[0]).toAbsolutePath();
        Path outTsvPath = Path.of(args[1]).toAbsolutePath();
        if (!Files.isRegularFile(outerJarPath)) {
            throw new IllegalArgumentException("JAR not found: " + outerJarPath);
        }

        List<HitRow> rows = new ArrayList<>();
        Map<String, Integer> scannedMetaCount = new LinkedHashMap<>();
        Map<String, Integer> scannedClassCount = new LinkedHashMap<>();

        Path tempServerJar = null;
        Path tempApiJar = null;
        try (JarFile outerJar = new JarFile(outerJarPath.toFile(), false)) {
            String outerLabel = outerJarPath.getFileName().toString();
            printManifestSummary(CONTAINER_OUTER, outerLabel, outerJar);

            // 1. Outer JAR: META-INF/* metadata + io/papermc/paperclip/**.class
            int outerMeta = scanJarMetadata(outerJar, CONTAINER_OUTER, outerLabel, true, rows);
            int outerClasses = scanJarClasses(
                outerJar,
                CONTAINER_OUTER,
                outerLabel,
                name -> name.startsWith("io/papermc/paperclip/") && name.endsWith(".class"),
                rows
            );
            scannedMetaCount.put(CONTAINER_OUTER, outerMeta);
            scannedClassCount.put(CONTAINER_OUTER, outerClasses);

            // 2. Inner server JAR: resolve via META-INF/versions.list or META-INF/versions/**/*.jar
            String serverEntryName = resolveInnerServerEntry(outerJar);
            JarEntry serverEntry = outerJar.getJarEntry(serverEntryName);
            if (serverEntry == null) {
                throw new IllegalStateException("Inner server JAR entry missing: " + serverEntryName);
            }
            tempServerJar = Files.createTempFile("ulyx-brandscan-server-", ".jar");
            try (InputStream in = outerJar.getInputStream(serverEntry)) {
                Files.copy(in, tempServerJar, StandardCopyOption.REPLACE_EXISTING);
            }
            try (JarFile serverJar = new JarFile(tempServerJar.toFile(), false)) {
                printManifestSummary(CONTAINER_SERVER, serverEntryName, serverJar);
                int serverMeta = scanJarMetadata(serverJar, CONTAINER_SERVER, serverEntryName, false, rows);
                int serverClasses = scanJarClasses(
                    serverJar,
                    CONTAINER_SERVER,
                    serverEntryName,
                    name -> name.endsWith(".class"),
                    rows
                );
                scannedMetaCount.put(CONTAINER_SERVER, serverMeta);
                scannedClassCount.put(CONTAINER_SERVER, serverClasses);
            }

            // 3. Inner API JAR: META-INF/libraries/.../paper-api-*.jar
            String apiEntryName = resolveInnerApiEntry(outerJar);
            JarEntry apiEntry = outerJar.getJarEntry(apiEntryName);
            if (apiEntry == null) {
                throw new IllegalStateException("Inner API JAR entry missing: " + apiEntryName);
            }
            tempApiJar = Files.createTempFile("ulyx-brandscan-api-", ".jar");
            try (InputStream in = outerJar.getInputStream(apiEntry)) {
                Files.copy(in, tempApiJar, StandardCopyOption.REPLACE_EXISTING);
            }
            try (JarFile apiJar = new JarFile(tempApiJar.toFile(), false)) {
                printManifestSummary(CONTAINER_API, apiEntryName, apiJar);
                int apiMeta = scanJarMetadata(apiJar, CONTAINER_API, apiEntryName, false, rows);
                int apiClasses = scanJarClasses(
                    apiJar,
                    CONTAINER_API,
                    apiEntryName,
                    name -> name.endsWith(".class"),
                    rows
                );
                scannedMetaCount.put(CONTAINER_API, apiMeta);
                scannedClassCount.put(CONTAINER_API, apiClasses);
            }
        } finally {
            if (tempServerJar != null) {
                Files.deleteIfExists(tempServerJar);
            }
            if (tempApiJar != null) {
                Files.deleteIfExists(tempApiJar);
            }
        }

        if (outTsvPath.getParent() != null) {
            Files.createDirectories(outTsvPath.getParent());
        }
        writeTsv(outTsvPath, rows);
        printScanSummary(outTsvPath, scannedMetaCount, scannedClassCount, rows);
    }

    private static String resolveInnerServerEntry(JarFile outerJar) throws IOException {
        JarEntry versionsList = outerJar.getJarEntry("META-INF/versions.list");
        if (versionsList != null) {
            try (InputStream in = outerJar.getInputStream(versionsList)) {
                String text = new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
                if (!text.isEmpty()) {
                    String firstLine = text.split("\\R", 2)[0];
                    String[] parts = firstLine.split("\t");
                    if (parts.length >= 3) {
                        return "META-INF/versions/" + parts[2].trim();
                    }
                }
            }
        }
        for (JarEntry entry : sortedEntries(outerJar)) {
            String name = entry.getName();
            if (!entry.isDirectory() && name.startsWith("META-INF/versions/") && name.endsWith(".jar")) {
                return name;
            }
        }
        throw new IllegalStateException("Could not locate inner server JAR in META-INF/versions/");
    }

    private static String resolveInnerApiEntry(JarFile outerJar) {
        for (JarEntry entry : sortedEntries(outerJar)) {
            String name = entry.getName();
            if (!entry.isDirectory()
                && name.startsWith("META-INF/libraries/")
                && (name.contains("/paper-api/") || name.contains("/purpur-api/") || name.matches("META-INF/libraries/.*/(?:paper|purpur)-api-[^/]+\\.jar"))
                && name.endsWith(".jar")) {
                return name;
            }
        }
        throw new IllegalStateException("Could not locate inner paper-api JAR in META-INF/libraries/");
    }

    private static List<JarEntry> sortedEntries(JarFile jar) {
        List<JarEntry> list = Collections.list(jar.entries());
        list.sort(Comparator.comparing(JarEntry::getName));
        return list;
    }

    private static void printManifestSummary(String container, String label, JarFile jar) throws IOException {
        Manifest mf = jar.getManifest();
        if (mf == null) {
            System.out.println("[BrandScan] " + container + " (" + label + ") MANIFEST.MF: <none>");
            return;
        }
        var attrs = mf.getMainAttributes();
        String[] keys = {
            "Main-Class",
            "Brand-Id",
            "Brand-Name",
            "Implementation-Title",
            "Implementation-Version",
            "Implementation-Vendor",
            "Specification-Title",
            "Specification-Version",
            "Specification-Vendor"
        };
        StringBuilder sb = new StringBuilder();
        for (String key : keys) {
            String val = attrs.getValue(key);
            if (val != null) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(key).append('=').append(val);
            }
        }
        System.out.println("[BrandScan] " + container + " (" + label + ") MANIFEST: " + sb);
    }

    private static int scanJarMetadata(
        JarFile jar,
        String container,
        String archiveEntry,
        boolean isOuter,
        List<HitRow> rows
    ) throws IOException {
        int scannedFiles = 0;
        for (JarEntry entry : sortedEntries(jar)) {
            if (entry.isDirectory()) continue;
            String name = entry.getName();
            if (!name.startsWith("META-INF/")) continue;
            if (isOuter) {
                if (name.startsWith("META-INF/libraries/") || name.startsWith("META-INF/patches/")) continue;
                if (name.startsWith("META-INF/versions/") && name.endsWith(".jar")) continue;
            }
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".jar")
                || lower.endsWith(".class")
                || lower.endsWith(".rsa")
                || lower.endsWith(".dsa")
                || lower.endsWith(".ec")
                || lower.endsWith(".dat")) {
                continue;
            }

            byte[] bytes;
            try (InputStream in = jar.getInputStream(entry)) {
                bytes = in.readAllBytes();
            }
            if (looksBinary(bytes)) continue;

            scannedFiles++;
            String content = new String(bytes, StandardCharsets.UTF_8);
            if ("META-INF/MANIFEST.MF".equals(name)) {
                scanManifestText(container, archiveEntry, name, content, rows);
            } else {
                scanPlainMetadataText(container, archiveEntry, name, content, rows);
            }
        }
        return scannedFiles;
    }

    private static boolean looksBinary(byte[] bytes) {
        int checkLen = Math.min(bytes.length, 4096);
        for (int i = 0; i < checkLen; i++) {
            if (bytes[i] == 0) return true;
        }
        return false;
    }

    private static void scanManifestText(
        String container,
        String archiveEntry,
        String entryName,
        String content,
        List<HitRow> rows
    ) {
        // Unfold RFC-822 / JAR manifest continuation lines (" " prefix) while preserving start line numbers.
        String[] rawLines = content.split("\\r\\n|\\n|\\r", -1);
        StringBuilder current = null;
        int startLine = 1;
        for (int idx = 0; idx < rawLines.length; idx++) {
            String line = rawLines[idx];
            int lineNo = idx + 1;
            if (line.startsWith(" ") && current != null) {
                current.append(line.substring(1));
            } else {
                if (current != null) {
                    emitManifestLineIfMatch(container, archiveEntry, entryName, startLine, current.toString(), rows);
                }
                current = new StringBuilder(line);
                startLine = lineNo;
            }
        }
        if (current != null) {
            emitManifestLineIfMatch(container, archiveEntry, entryName, startLine, current.toString(), rows);
        }
    }

    private static void emitManifestLineIfMatch(
        String container,
        String archiveEntry,
        String entryName,
        int lineNo,
        String logicalLine,
        List<HitRow> rows
    ) {
        if (logicalLine.isEmpty() || !PAPER_CI.matcher(logicalLine).find()) return;
        int colon = logicalLine.indexOf(':');
        String attrName = colon > 0 ? logicalLine.substring(0, colon).trim() : "line";
        boolean exactWord = EXACT_WORD_PAPER.matcher(logicalLine).find();
        String category = classify(container, entryName, attrName, "META_INF", exactWord, "-", logicalLine);
        rows.add(new HitRow(
            container,
            archiveEntry,
            entryName,
            attrName,
            "META_INF",
            Integer.toString(lineNo),
            exactWord,
            false,
            category,
            "-",
            logicalLine
        ));
    }

    private static void scanPlainMetadataText(
        String container,
        String archiveEntry,
        String entryName,
        String content,
        List<HitRow> rows
    ) {
        String[] rawLines = content.split("\\r\\n|\\n|\\r", -1);
        boolean anyLineMatched = false;
        for (int idx = 0; idx < rawLines.length; idx++) {
            String line = rawLines[idx];
            if (!line.isEmpty() && PAPER_CI.matcher(line).find()) {
                anyLineMatched = true;
                boolean exactWord = EXACT_WORD_PAPER.matcher(line).find();
                String category = classify(container, entryName, "line", "META_INF", exactWord, "-", line);
                rows.add(new HitRow(
                    container,
                    archiveEntry,
                    entryName,
                    "line",
                    "META_INF",
                    Integer.toString(idx + 1),
                    exactWord,
                    false,
                    category,
                    "-",
                    line
                ));
            }
        }
        if (!anyLineMatched && PAPER_CI.matcher(entryName).find()) {
            boolean exactWord = EXACT_WORD_PAPER.matcher(entryName).find();
            String category = classify(container, entryName, "entry-path", "META_INF", exactWord, "-", entryName);
            rows.add(new HitRow(
                container,
                archiveEntry,
                entryName,
                "entry-path",
                "META_INF",
                "0",
                exactWord,
                false,
                category,
                "-",
                entryName
            ));
        }
    }

    @FunctionalInterface
    private interface EntryFilter {
        boolean test(String entryName);
    }

    private static int scanJarClasses(
        JarFile jar,
        String container,
        String archiveEntry,
        EntryFilter filter,
        List<HitRow> rows
    ) throws IOException {
        int scanned = 0;
        for (JarEntry entry : sortedEntries(jar)) {
            if (entry.isDirectory()) continue;
            String entryName = entry.getName();
            if (!filter.test(entryName)) continue;

            byte[] classBytes;
            try (InputStream in = jar.getInputStream(entry)) {
                classBytes = in.readAllBytes();
            }
            scanned++;
            scanClassBytes(container, archiveEntry, entryName, classBytes, rows);
        }
        return scanned;
    }

    private static boolean isInBrandOutputList(String container, String internalClassName) {
        if (CONTAINER_SERVER.equals(container)) {
            return SERVER_BRANDOUTPUT_CLASSES.contains(internalClassName);
        }
        if (CONTAINER_API.equals(container)) {
            return API_BRANDOUTPUT_CLASSES.contains(internalClassName);
        }
        return false;
    }

    private static void scanClassBytes(
        String container,
        String archiveEntry,
        String entryName,
        byte[] classBytes,
        List<HitRow> rows
    ) {
        ClassReader reader = new ClassReader(classBytes);
        reader.accept(new ClassVisitor(Opcodes.ASM9) {
            private String className = entryName.endsWith(".class")
                ? entryName.substring(0, entryName.length() - 6)
                : entryName;
            private boolean inBrandOutput;

            @Override
            public void visit(
                int version,
                int access,
                String name,
                String signature,
                String superName,
                String[] interfaces
            ) {
                if (name != null && !name.isEmpty()) {
                    this.className = name;
                }
                this.inBrandOutput = isInBrandOutputList(container, this.className);
            }

            @Override
            public FieldVisitor visitField(
                int access,
                String fieldName,
                String descriptor,
                String signature,
                Object value
            ) {
                if (value instanceof String s && PAPER_CI.matcher(s).find()) {
                    boolean exactWord = EXACT_WORD_PAPER.matcher(s).find();
                    String member = fieldName + ":" + descriptor;
                    String category = classify(container, className, member, "FIELD_CONST", exactWord, "-", s);
                    rows.add(new HitRow(
                        container,
                        archiveEntry,
                        className,
                        member,
                        "FIELD_CONST",
                        "-",
                        exactWord,
                        inBrandOutput,
                        category,
                        "-",
                        s
                    ));
                }
                return null;
            }

            @Override
            public MethodVisitor visitMethod(
                int access,
                String methodName,
                String methodDesc,
                String signature,
                String[] exceptions
            ) {
                final String memberId = methodName + methodDesc;
                return new MethodVisitor(Opcodes.ASM9) {
                    private int currentLine = -1;
                    private final List<PendingHit> allMethodHits = new ArrayList<>();
                    private final List<PendingHit> pendingForSink = new ArrayList<>();

                    @Override
                    public void visitLineNumber(int line, Label start) {
                        this.currentLine = line;
                    }

                    @Override
                    public void visitLdcInsn(Object value) {
                        if (value instanceof String s && PAPER_CI.matcher(s).find()) {
                            PendingHit ph = new PendingHit(
                                memberId,
                                "LDC",
                                currentLine > 0 ? Integer.toString(currentLine) : "-",
                                s
                            );
                            allMethodHits.add(ph);
                            pendingForSink.add(ph);
                        }
                    }

                    @Override
                    public void visitInvokeDynamicInsn(
                        String indyName,
                        String indyDesc,
                        Handle bootstrapMethodHandle,
                        Object... bootstrapMethodArguments
                    ) {
                        if (bootstrapMethodHandle != null
                            && "java/lang/invoke/StringConcatFactory".equals(bootstrapMethodHandle.getOwner())
                            && bootstrapMethodArguments != null) {
                            for (int i = 0; i < bootstrapMethodArguments.length; i++) {
                                Object arg = bootstrapMethodArguments[i];
                                if (arg instanceof String s && PAPER_CI.matcher(s).find()) {
                                    PendingHit ph = new PendingHit(
                                        memberId,
                                        "INDY_CONCAT[" + i + "]",
                                        currentLine > 0 ? Integer.toString(currentLine) : "-",
                                        s
                                    );
                                    allMethodHits.add(ph);
                                    pendingForSink.add(ph);
                                }
                            }
                        }
                    }

                    @Override
                    public void visitMethodInsn(
                        int opcode,
                        String owner,
                        String mName,
                        String mDesc,
                        boolean isInterface
                    ) {
                        if (pendingForSink.isEmpty()) return;
                        boolean isStringOrListWrapper =
                            (("java/lang/String".equals(owner) || "java/lang/StringBuilder".equals(owner))
                                && mDesc.endsWith(")Ljava/lang/String;"))
                            || ("java/lang/StringBuilder".equals(owner)
                                && mDesc.endsWith(")Ljava/lang/StringBuilder;"))
                            || ("java/util/List".equals(owner) && "of".equals(mName))
                            || ("java/util/Arrays".equals(owner) && "asList".equals(mName));
                        boolean isZeroArgHelper = mDesc.startsWith("()")
                            && !"java/lang/String".equals(owner)
                            && !"java/lang/CharSequence".equals(owner);
                        if (!isStringOrListWrapper && !isZeroArgHelper) {
                            String sink = owner + "." + mName;
                            for (PendingHit ph : pendingForSink) {
                                ph.sinkHint = sink;
                            }
                            pendingForSink.clear();
                        }
                    }

                    @Override
                    public void visitFieldInsn(int opcode, String owner, String fName, String fDesc) {
                        if (!pendingForSink.isEmpty()
                            && (opcode == Opcodes.PUTSTATIC || opcode == Opcodes.PUTFIELD)) {
                            String sink = "put:" + owner + "." + fName;
                            for (PendingHit ph : pendingForSink) {
                                ph.sinkHint = sink;
                            }
                            pendingForSink.clear();
                        }
                    }

                    @Override
                    public void visitVarInsn(int opcode, int varIndex) {
                        if (!pendingForSink.isEmpty() && opcode == Opcodes.ASTORE) {
                            for (PendingHit ph : pendingForSink) {
                                ph.sinkHint = "astore";
                            }
                            pendingForSink.clear();
                        }
                    }

                    @Override
                    public void visitInsn(int opcode) {
                        if (!pendingForSink.isEmpty()
                            && (opcode == Opcodes.ARETURN || opcode == Opcodes.ATHROW)) {
                            String sink = (opcode == Opcodes.ARETURN) ? "return" : "athrow";
                            for (PendingHit ph : pendingForSink) {
                                ph.sinkHint = sink;
                            }
                            pendingForSink.clear();
                        }
                    }

                    @Override
                    public void visitEnd() {
                        for (PendingHit ph : allMethodHits) {
                            boolean exactWord = EXACT_WORD_PAPER.matcher(ph.rawValue).find();
                            String category = classify(
                                container,
                                className,
                                ph.member,
                                ph.sourceKind,
                                exactWord,
                                ph.sinkHint,
                                ph.rawValue
                            );
                            rows.add(new HitRow(
                                container,
                                archiveEntry,
                                className,
                                ph.member,
                                ph.sourceKind,
                                ph.lineNo,
                                exactWord,
                                inBrandOutput,
                                category,
                                ph.sinkHint,
                                ph.rawValue
                            ));
                        }
                    }
                };
            }
        }, ClassReader.SKIP_FRAMES);
    }

    private static String baseSimpleClassName(String internalClassName) {
        int slash = internalClassName.lastIndexOf('/');
        String simple = slash >= 0 ? internalClassName.substring(slash + 1) : internalClassName;
        int dollar = simple.indexOf('$');
        return dollar > 0 ? simple.substring(0, dollar) : simple;
    }

    private static boolean isSystemPropertySink(String sinkHint) {
        return sinkHint.startsWith("java/lang/Boolean.getBoolean")
            || sinkHint.startsWith("java/lang/System.getProperty")
            || sinkHint.startsWith("java/lang/Integer.getInteger")
            || sinkHint.startsWith("java/lang/Long.getLong");
    }

    private static boolean isLoggerOrExceptionOrDisplaySink(String sinkHint) {
        return sinkHint.contains("Logger.")
            || sinkHint.contains("LoggerFactory.getLogger")
            || sinkHint.contains("LogManager.getLogger")
            || sinkHint.contains("ComponentLogger.")
            || sinkHint.contains("PrintStream.print")
            || sinkHint.contains("Exception.<init>")
            || sinkHint.contains("Error.<init>")
            || sinkHint.contains("Throwable.<init>")
            || sinkHint.contains("Preconditions.check")
            || sinkHint.contains("Validate.")
            || sinkHint.contains("Objects.requireNonNull")
            || sinkHint.contains("Component.text")
            || sinkHint.contains("CommandSender.sendMessage")
            || sinkHint.contains("Player.sendMessage")
            || "athrow".equals(sinkHint);
    }

    private static boolean hasWhitespace(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ' || c == '\n' || c == '\r' || c == '\t') {
                return true;
            }
        }
        return false;
    }

    private static boolean isPackageOrClassOrFileToken(String rawValue) {
        if (hasWhitespace(rawValue)) return false;
        if (rawValue.contains("io.papermc.")
            || rawValue.contains("io/papermc/")
            || rawValue.contains("com.destroystokyo.paper")
            || rawValue.contains("com/destroystokyo/paper")
            || rawValue.contains("ca.spottedleaf.moonrise.paper")
            || rawValue.contains("ca/spottedleaf/moonrise/paper")
            || rawValue.contains("me.lucko.spark.paper")) {
            return true;
        }
        String lower = rawValue.toLowerCase(Locale.ROOT);
        return lower.endsWith(".yml")
            || lower.endsWith(".yaml")
            || lower.endsWith(".json")
            || lower.endsWith(".jar")
            || lower.endsWith(".properties")
            || lower.endsWith(".txt")
            || lower.endsWith(".png")
            || lower.endsWith(".nbt")
            || lower.endsWith(".dat")
            || lower.endsWith(".tiny")
            || lower.endsWith(".class");
    }

    /**
     * Classify hit into one of the 6 required Phase 9-B categories:
     *   1. Paperclip bootstrap
     *   2. Manifest
     *   3. Command
     *   4. CrashReport
     *   5. Logger-Exception
     *   6. Compatibility-Config-Key
     */
    private static String classify(
        String container,
        String target,
        String member,
        String sourceKind,
        boolean exactWordPaper,
        String sinkHint,
        String rawValue
    ) {
        // 1 & 2. Outer Paperclip container & META-INF files across all 3 containers
        if ("META_INF".equals(sourceKind)) {
            String lowerTarget = target.toLowerCase(Locale.ROOT);
            if ("META-INF/MANIFEST.MF".equals(target)
                || lowerTarget.contains("license")
                || lowerTarget.startsWith("META-INF/maven/".toLowerCase(Locale.ROOT))) {
                return "Manifest";
            }
            if (CONTAINER_OUTER.equals(container)) {
                return "Paperclip bootstrap";
            }
            return "Compatibility-Config-Key";
        }
        if (CONTAINER_OUTER.equals(container)) {
            return "Paperclip bootstrap";
        }

        // System property lookups (-DPaper.*, -Dpaper.*, etc.) are always compatibility/runtime flags.
        if (isSystemPropertySink(sinkHint)) {
            return "Compatibility-Config-Key";
        }

        // 3. CrashReport / Watchdog / SystemReport / Bug-report classes & sinks
        String baseSimple = baseSimpleClassName(target);
        if (target.contains("CrashReport")
            || target.contains("SystemReport")
            || target.contains("ReportCategory")
            || target.contains("Watchdog")
            || target.contains("StacktraceDeobfuscator")
            || sinkHint.contains("CrashReport")
            || sinkHint.contains("SystemReport")) {
            if (isPackageOrClassOrFileToken(rawValue) || DOTTED_OR_NAMESPACED_KEY.matcher(rawValue).matches()) {
                return "Compatibility-Config-Key";
            }
            return "CrashReport";
        }

        // 4. Command / CLI option parser / /version fetcher classes
        boolean isCommandTarget = "org/bukkit/craftbukkit/Main$1".equals(target)
            || target.contains("/command/")
            || target.contains("/commands/")
            || baseSimple.endsWith("Command")
            || baseSimple.endsWith("Commands")
            || target.endsWith("/PaperVersionFetcher")
            || target.endsWith("/VersionHistoryManager");
        if (isCommandTarget) {
            if (isPackageOrClassOrFileToken(rawValue) || DOTTED_OR_NAMESPACED_KEY.matcher(rawValue).matches()) {
                return "Compatibility-Config-Key";
            }
            return "Command";
        }

        // 5 & 6. Distinguish Compatibility-Config-Key vs Logger-Exception
        if (target.startsWith("ca/spottedleaf/dataconverter/") || target.contains("/datafix/")) {
            if (!hasWhitespace(rawValue)) {
                return "Compatibility-Config-Key";
            }
        }
        if (!hasWhitespace(rawValue)) {
            if (rawValue.contains("github.com/PaperMC/Paper")) {
                return "Logger-Exception";
            }
            if ((rawValue.startsWith("https://") || rawValue.startsWith("http://"))
                && !isLoggerOrExceptionOrDisplaySink(sinkHint)) {
                return "Compatibility-Config-Key";
            }
            if (isPackageOrClassOrFileToken(rawValue) || DOTTED_OR_NAMESPACED_KEY.matcher(rawValue).matches()) {
                return "Compatibility-Config-Key";
            }
            if ("PAPER".equals(rawValue)) {
                return "Compatibility-Config-Key";
            }
            if (LOWER_IDENTIFIER_TOKEN.matcher(rawValue).matches() && !isLoggerOrExceptionOrDisplaySink(sinkHint)) {
                return "Compatibility-Config-Key";
            }
        }

        if (isLoggerOrExceptionOrDisplaySink(sinkHint) || hasWhitespace(rawValue) || exactWordPaper) {
            return "Logger-Exception";
        }
        return "Compatibility-Config-Key";
    }

    private static String escapeTsvValue(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '\t' -> sb.append("\\t");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\u0001' -> sb.append("\\u0001");
                case '\u0002' -> sb.append("\\u0002");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    private static void writeTsv(Path outTsvPath, List<HitRow> rows) throws IOException {
        try (BufferedWriter w = Files.newBufferedWriter(outTsvPath, StandardCharsets.UTF_8)) {
            w.write(String.join(
                "\t",
                "container",
                "archive_entry",
                "target",
                "member",
                "source_kind",
                "line_no",
                "exact_word_Paper",
                "in_brandoutput_list",
                "category",
                "sink_hint",
                "literal"
            ));
            w.newLine();
            for (HitRow r : rows) {
                w.write(escapeTsvValue(r.container()));
                w.write('\t');
                w.write(escapeTsvValue(r.archiveEntry()));
                w.write('\t');
                w.write(escapeTsvValue(r.target()));
                w.write('\t');
                w.write(escapeTsvValue(r.member()));
                w.write('\t');
                w.write(escapeTsvValue(r.sourceKind()));
                w.write('\t');
                w.write(escapeTsvValue(r.lineNo()));
                w.write('\t');
                w.write(Boolean.toString(r.exactWordPaper()));
                w.write('\t');
                w.write(Boolean.toString(r.inBrandOutputList()));
                w.write('\t');
                w.write(escapeTsvValue(r.category()));
                w.write('\t');
                w.write(escapeTsvValue(r.sinkHint()));
                w.write('\t');
                w.write(escapeTsvValue(r.rawValue()));
                w.newLine();
            }
        }
    }

    private static void printScanSummary(
        Path outTsvPath,
        Map<String, Integer> scannedMetaCount,
        Map<String, Integer> scannedClassCount,
        List<HitRow> rows
    ) {
        long exactCount = rows.stream().filter(HitRow::exactWordPaper).count();
        long brandOutCount = rows.stream().filter(HitRow::inBrandOutputList).count();
        long brandOutExactCount = rows.stream().filter(r -> r.inBrandOutputList() && r.exactWordPaper()).count();

        System.out.println("[BrandScan] Scanned META-INF files: " + scannedMetaCount);
        System.out.println("[BrandScan] Scanned .class files:   " + scannedClassCount);
        System.out.println(
            "[BrandScan] Total hits (case-insensitive 'paper'): " + rows.size()
            + " | exact_word_Paper (\\bPaper\\b): " + exactCount
            + " | in_brandoutput_list: " + brandOutCount
            + " (exact_word_Paper=" + brandOutExactCount + ")"
        );

        Map<String, int[]> byCategory = new LinkedHashMap<>();
        for (String cat : List.of(
            "Paperclip bootstrap",
            "Manifest",
            "Command",
            "CrashReport",
            "Logger-Exception",
            "Compatibility-Config-Key"
        )) {
            byCategory.put(cat, new int[]{0, 0});
        }
        for (HitRow r : rows) {
            int[] counts = byCategory.computeIfAbsent(r.category(), k -> new int[]{0, 0});
            counts[0]++;
            if (r.exactWordPaper()) counts[1]++;
        }
        for (var e : byCategory.entrySet()) {
            System.out.println(
                "[BrandScan]   Category '" + e.getKey() + "': total=" + e.getValue()[0]
                + ", exact_word_Paper=" + e.getValue()[1]
            );
        }
        System.out.println("[BrandScan] Wrote TSV: " + outTsvPath);
    }
}
