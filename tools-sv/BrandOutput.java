import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarFile;
import org.objectweb.asm.*;

/** Patch display literals in the pinned server, including javac string-concat recipes.
 * Do not rename packages, API keys, commands, NBT, plugin formats or properties. */
public final class BrandOutput {
    private static final String PROJECT = "https://github.com/HardestCockEver/UlyxSpigot";
    private static String display(String name, String text) {
        if (name.equals("PaperHooks") && text.equals("Paper")) return "UlyxSpigot";
        if (name.equals("SparksFly")) return text.replace("https://docs.papermc.io/paper/profiling", "https://spark.lucko.me/docs");
        if (name.equals("MinecraftServer") || name.equals("MinecraftServerGui"))
            return text.replace("https://docs.papermc.io/paper/next-steps", PROJECT + "#run-and-tune");
        if (name.equals("PaperPluginsCommand")) return text.replace("Paper Plugins", "Modern Plugins")
            .replace("Paper's plugin repository, Hangar", "Hangar");
        if (name.equals("PluginInitializerManager") || name.equals("LegacyPluginLoadingStrategy") || name.equals("PluginRemapper") || name.equals("JavaPlugin"))
            return text.replace("Paper plugin", "modern plugin").replace("Paper Plugin Remapper", "UlyxSpigot Plugin Remapper");
        if (!text.contains("Paper") || !text.contains(" ")) return text;
        return text.replace("https://github.com/PaperMC/Paper/issues", PROJECT + "/issues")
            .replaceAll("\\bPaper\\b", "UlyxSpigot");
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[1]);
        try (JarFile jar = new JarFile(args[0])) {
            if (args.length == 2) {
                rewrite(jar, root, "co/aikar/timings/TimingHandler", "org/bukkit/plugin/EventExecutor", "org/bukkit/plugin/java/JavaPlugin");
                return;
            }
            var manifest = jar.getManifest();
            var main = manifest.getMainAttributes();
            main.putValue("Brand-Id", "ulyxspigot:ulyxspigot");
            main.putValue("Brand-Name", "UlyxSpigot");
            main.putValue("Implementation-Title", "UlyxSpigot");
            main.putValue("Implementation-Version", args[2]);
            main.putValue("Specification-Title", "UlyxSpigot");
            Path path = root.resolve("META-INF/MANIFEST.MF");
            Files.createDirectories(path.getParent());
            try (var out = Files.newOutputStream(path)) { manifest.write(out); }
            rewrite(jar, root,
                "ca/spottedleaf/moonrise/paper/PaperHooks", "net/minecraft/server/network/ServerConnectionListener",
                "net/minecraft/server/MinecraftServer", "net/minecraft/server/gui/MinecraftServerGui",
                "net/minecraft/commands/Commands", "io/papermc/paper/util/MCUtil", "io/papermc/paper/SparksFly",
                "org/spigotmc/WatchdogThread", "org/spigotmc/SpigotConfig", "org/bukkit/craftbukkit/Main$1",
                "org/bukkit/craftbukkit/scheduler/CraftScheduler", "net/minecraft/world/damagesource/DamageSource",
                "io/papermc/paper/command/PaperCommand", "io/papermc/paper/command/PaperPluginsCommand",
                "io/papermc/paper/command/subcommands/ReloadCommand", "io/papermc/paper/configuration/Configurations",
                "io/papermc/paper/configuration/PaperConfigurations", "io/papermc/paper/pluginremap/PluginRemapper",
                "io/papermc/paper/plugin/PluginInitializerManager", "io/papermc/paper/plugin/entrypoint/strategy/LegacyPluginLoadingStrategy"
            );
        }
    }

    private static void rewrite(JarFile jar, Path root, String... files) throws Exception {
            for (String file : files) {
                Path target = root.resolve(file + ".class");
                String name = target.getFileName().toString().replace(".class", "");
                var jarEntry = jar.getJarEntry(file + ".class");
                if (!Files.exists(target) && jarEntry == null) {
                    continue;
                }
                byte[] bytes;
                try (var in = Files.exists(target) ? Files.newInputStream(target) : jar.getInputStream(jarEntry)) {
                    bytes = in.readAllBytes();
                }
                ClassReader reader = new ClassReader(bytes);
                ClassWriter writer = new ClassWriter(reader, 0);
                reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
                    @Override public MethodVisitor visitMethod(int access, String method, String desc, String sig, String[] exceptions) {
                        return new MethodVisitor(Opcodes.ASM9, super.visitMethod(access, method, desc, sig, exceptions)) {
                            @Override public void visitLdcInsn(Object value) {
                                super.visitLdcInsn(value instanceof String s ? display(name, s) : value);
                            }
                            @Override public void visitInvokeDynamicInsn(String n, String d, Handle bootstrap, Object... values) {
                                if (bootstrap.getOwner().equals("java/lang/invoke/StringConcatFactory")) {
                                    for (int i = 0; i < values.length; i++)
                                        if (values[i] instanceof String s) values[i] = display(name, s);
                                }
                                super.visitInvokeDynamicInsn(n, d, bootstrap, values);
                            }
                        };
                    }
                }, 0);
                Files.createDirectories(target.getParent());
                Files.write(target, writer.toByteArray());
            }
    }
}
