package gg.pufferfish.pufferfish.simd;

import java.awt.Color;
import org.bukkit.map.MapPalette;

/** Small, per-conversion dictionary. No image, palette or plugin state survives this call. */
@SuppressWarnings({"removal", "deprecation"})
public final class ImagePalette {
    private static volatile boolean enabled;
    private static final int CAPACITY = 256;

    private ImagePalette() {}

    public static void setEnabled(boolean value) { enabled = value; }
    public static boolean isEnabled() { return enabled; }

    public static boolean tryConvert(int[] pixels, byte[] result) {
        if (!enabled || pixels.length < 1024) return false;
        // Reject noisy images before allocating a dictionary. This is just a cost hint;
        // exact lookup still compares the full key, so hash collisions cannot affect RGB.
        long buckets = 0;
        for (int i = 0; i < 64; i++) {
            int pixel = pixels[i];
            int key = pixel < 0 ? pixel | 0xff000000 : 0;
            buckets |= 1L << ((key * 0x9e3779b9) >>> 26);
        }
        if (Long.bitCount(buckets) >= 40) return false;
        int[] table = new int[CAPACITY * 2];
        int[] colors = new int[CAPACITY];
        int count = 0;
        for (int i = 0; i < pixels.length; i++) {
            int argb = pixels[i];
            // MapPalette treats alpha < 128 as transparent and ignores remaining alpha.
            int key = argb < 0 ? argb | 0xff000000 : 0;
            int slot = (key * 0x9e3779b9) >>> 23;
            int probes = 0;
            while (table[slot] != 0 && colors[table[slot] - 1] != key) {
                if (++probes > 16) return false;
                slot = (slot + 1) & (table.length - 1);
            }
            if (table[slot] == 0) {
                if (count == CAPACITY) return false;
                colors[count] = key;
                table[slot] = ++count;
            }
            result[i] = (byte) (table[slot] - 1);
        }
        byte[] matches = new byte[count];
        for (int i = 0; i < count; i++) {
            matches[i] = MapPalette.matchColor(new Color(colors[i], true));
        }
        for (int i = 0; i < result.length; i++) result[i] = matches[result[i] & 255];
        return true;
    }
}
