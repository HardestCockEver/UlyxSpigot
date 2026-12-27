package gg.pufferfish.pufferfish.simd;

import java.awt.Color;
import jdk.incubator.vector.IntVector;
import jdk.incubator.vector.VectorMask;
import jdk.incubator.vector.VectorOperators;
import jdk.incubator.vector.VectorSpecies;
import org.bukkit.map.MapPalette;

@Deprecated
public class VectorMapPalette {
    private static final VectorSpecies<Integer> SPECIES = IntVector.SPECIES_PREFERRED;

    @Deprecated
    @SuppressWarnings("removal")
    public static void matchColorVectorized(int[] in, byte[] out) {
        int vectorLimit = SPECIES.loopBound(in.length);
        Color[] palette = MapPalette.colors;

        int i = 0;
        for (; i < vectorLimit; i += SPECIES.length()) {
            IntVector pixels = IntVector.fromArray(SPECIES, in, i);
            IntVector reds = pixels.lanewise(VectorOperators.LSHR, 16).and(0xFF);
            IntVector greens = pixels.lanewise(VectorOperators.LSHR, 8).and(0xFF);
            IntVector blues = pixels.and(0xFF);
            VectorMask<Integer> visible = pixels.lanewise(VectorOperators.LSHR, 24).compare(VectorOperators.GE, 128);
            IntVector resultIndex = IntVector.zero(SPECIES);
            IntVector bestDistances = IntVector.broadcast(SPECIES, Integer.MAX_VALUE);

            for (int index = 4; index < palette.length; index++) {
                Color color = palette[index];
                // Use the same integer weights as MapPalette's scalar matcher.
                IntVector redSum = reds.add(color.getRed());
                IntVector redDiff = reds.sub(color.getRed());
                IntVector greenDiff = greens.sub(color.getGreen());
                IntVector blueDiff = blues.sub(color.getBlue());
                IntVector redWeight = redSum.add(1024);
                IntVector blueWeight = redSum.neg().add(1534);
                IntVector distance = redDiff.mul(redDiff).mul(redWeight)
                    .add(greenDiff.mul(greenDiff).mul(2048))
                    .add(blueDiff.mul(blueDiff).mul(blueWeight));
                VectorMask<Integer> closer = distance.lt(bestDistances);
                bestDistances = bestDistances.blend(distance, closer);
                resultIndex = resultIndex.blend(index, closer.and(visible));
            }

            for (int lane = 0; lane < SPECIES.length(); lane++) {
                out[i + lane] = (byte) resultIndex.lane(lane);
            }
        }

        for (; i < in.length; i++) {
            out[i] = MapPalette.matchColor(new Color(in[i], true));
        }
    }
}
