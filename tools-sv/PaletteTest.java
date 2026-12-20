import gg.pufferfish.pufferfish.simd.ImagePalette;
import gg.pufferfish.pufferfish.simd.SIMDDetection;
import org.bukkit.map.MapPalette;
import java.awt.image.BufferedImage;
import java.util.*;

@SuppressWarnings({"deprecation", "removal"})
public class PaletteTest {
    static volatile int sink;
    static long measure(BufferedImage image, boolean enabled, byte[] expected) {
        ImagePalette.setEnabled(enabled);
        long start = System.nanoTime();
        byte[] actual = MapPalette.imageToBytes(image);
        long elapsed = System.nanoTime() - start;
        if (!Arrays.equals(expected, actual)) throw new AssertionError("Pixel mismatch at " + Arrays.mismatch(expected, actual));
        sink = Arrays.hashCode(actual);
        return elapsed;
    }
    public static void main(String[] args) {
        for (int colors : new int[]{16, 256, 16384}) {
            Random random = new Random(4913L);
            int[] palette = random.ints(colors).map(x -> x | 0xff000000).toArray();
            palette[0] = 0x7fabcdef;
            palette[1] = 0x80ff0000;
            BufferedImage image = new BufferedImage(128,128,BufferedImage.TYPE_INT_ARGB);
            for (int i=0; i<16384; i++) image.setRGB(i%128,i/128,palette[random.nextInt(colors)]);
            ImagePalette.setEnabled(false);
            SIMDDetection.isEnabled = false;
            byte[] expected = MapPalette.imageToBytes(image);
            for (boolean vector : new boolean[]{false,true}) {
                if (vector && !ModuleLayer.boot().findModule("jdk.incubator.vector").isPresent()) continue;
                SIMDDetection.isEnabled = vector;
                long[] on = new long[21], off = new long[21];
                for (int i=-10; i<21; i++) {
                    boolean first = (i & 1)==0;
                    long a=measure(image, first, expected), b=measure(image, !first, expected);
                    if (i>=0) {on[i]=first?a:b;off[i]=first?b:a;}
                }
                Arrays.sort(on); Arrays.sort(off);
                System.out.printf(Locale.ROOT,"colors=%d SIMD=%b median micros off=%.1f on=%.1f ratio=%.2f%n",colors,vector,off[10]/1e3,on[10]/1e3,off[10]/(double)on[10]);
            }
        }
        BufferedImage stripes = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 16384; i++) stripes.setRGB(i%128, i/128, i%128 < 64 ? 0xff0000ff : 0x7f00ff00);
        ImagePalette.setEnabled(false);
        byte[] reference = MapPalette.imageToBytes(stripes);
        class CountingCache implements MapPalette.MapColorCache {
            boolean ready;
            int calls;
            public boolean isCached() { return ready; }
            public byte matchColor(java.awt.Color color) { calls++; return 89; }
        }
        CountingCache cache = new CountingCache();
        MapPalette.setMapColorCache(cache);
        measure(stripes, true, reference);
        if (cache.calls != 0) throw new AssertionError("cache not ready");
        cache.ready = true;
        ImagePalette.setEnabled(false);
        byte[] cached = MapPalette.imageToBytes(stripes);
        if (cache.calls != 8192 || cached[0] != 89 || cached[64] != 0) throw new AssertionError("cache baseline");
        cache.calls = 0;
        measure(stripes, true, cached);
        if (cache.calls != 128) throw new AssertionError("expected one cache lookup per run: " + cache.calls);
        System.out.println("PASS: warming and ready map caches; 8192 to 128 lookups on stripes");
    }
}
