import java.io.*;
import java.util.*;
import java.util.jar.*;
import org.objectweb.asm.*;

// Ensure unmodified Paper callers can still link after recompiling recovered Java.
public final class ApiCheck {
    static Set<String> symbols(JarFile file, String name) throws IOException {
        Set<String> result = new TreeSet<>();
        try (var stream = file.getInputStream(file.getJarEntry(name))) {
            new ClassReader(stream).accept(new ClassVisitor(Opcodes.ASM9) {
                private void register(int access, String name, String desc) {
                    if ((access & Opcodes.ACC_PRIVATE) == 0 && !name.startsWith("lambda$"))
                        result.add(((access & Opcodes.ACC_STATIC) == 0 ? "" : "static ") + name + desc);
                }
                public MethodVisitor visitMethod(int a,String n,String d,String sig,String[] exceptions) {
                    register(a,n,d); return null;
                }
                public FieldVisitor visitField(int a,String n,String d,String sig,Object value) {
                    register(a,n,d); return null;
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        return result;
    }
    public static void main(String[] args) throws Exception {
        int missing=0;
        try (var paper = new JarFile(args[0]); var fork = new JarFile(args[1])) {
            for (var entry : Collections.list(paper.entries())) {
                String n=entry.getName();
                if(!n.endsWith(".class") || entry.getCrc()==fork.getJarEntry(n).getCrc()) continue;
                // javac numbers anonymous classes in source order, not by binary API.
                if (n.matches(".*\\$[0-9]+(?:\\$.*)?\\.class")) continue;
                var before=symbols(paper,n);
                before.removeAll(symbols(fork,n));
                for (String member:before) {
                    System.out.println(n+" missing "+member);
                    missing++;
                }
            }
        }
        System.out.println("Missing named-class symbols: "+missing);
        if (missing != 0) throw new IllegalStateException("Incompatible Paper API");
    }
}
