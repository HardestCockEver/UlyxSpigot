import java.nio.file.*;
public class Verify {
    public static void main(String[] args) throws Exception {
        int count=0;
        for (String directory : args) {
            Path root = Path.of(directory);
            try (var paths = Files.walk(root)) {
                for (Path file : paths.filter(p -> p.toString().endsWith(".class")).toList()) {
                    String name = root.relativize(file).toString().replace('/', '.').replace('\\', '.').replace(".class", "");
                    Class.forName(name, false, Verify.class.getClassLoader()).getDeclaredMethods();
                    count++;
                }
            }
        }
        if (count < 140) throw new IllegalStateException("Missing compiled classes");
        System.out.println("Verified: "+count);
    }
}
