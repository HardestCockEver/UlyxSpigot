package gg.pufferfish.pufferfish.simd;

import java.awt.Color;
import jdk.incubator.vector.FloatVector;
import jdk.incubator.vector.IntVector;
import jdk.incubator.vector.VectorMask;
import jdk.incubator.vector.VectorSpecies;
import org.bukkit.map.MapPalette;

@Deprecated
public class VectorMapPalette {
    private static final VectorSpecies<Integer> I_SPEC = IntVector.SPECIES_PREFERRED;
    private static final VectorSpecies<Float> F_SPEC = FloatVector.SPECIES_PREFERRED;

    @Deprecated
    public static void matchColorVectorized(int[] in, byte[] out) {
        int speciesLength = I_SPEC.length();

        int i;
        for (i = 0; i < in.length - speciesLength; i += speciesLength) {
            float[] redsArr = new float[speciesLength];
            float[] bluesArr = new float[speciesLength];
            float[] greensArr = new float[speciesLength];
            int[] alphasArr = new int[speciesLength];

            for (int j = 0; j < speciesLength; j++) {
                alphasArr[j] = in[i + j] >> 24 & 0xFF;
                redsArr[j] = in[i + j] >> 16 & 0xFF;
                greensArr[j] = in[i + j] >> 8 & 0xFF;
                bluesArr[j] = in[i + j] >> 0 & 0xFF;
            }

            IntVector alphas = IntVector.fromArray(I_SPEC, alphasArr, 0);
            FloatVector reds = FloatVector.fromArray(F_SPEC, redsArr, 0);
            FloatVector greens = FloatVector.fromArray(F_SPEC, greensArr, 0);
            FloatVector blues = FloatVector.fromArray(F_SPEC, bluesArr, 0);
            IntVector resultIndex = IntVector.zero(I_SPEC);
            VectorMask<Integer> modificationMask = VectorMask.fromLong(I_SPEC, -1L);
            modificationMask = modificationMask.and(alphas.lt(128).not());
            FloatVector bestDistances = FloatVector.broadcast(F_SPEC, Float.MAX_VALUE);

            for (int c = 4; c < MapPalette.colors.length; c++) {
                FloatVector compReds = FloatVector.broadcast(F_SPEC, (long)MapPalette.colors[c].getRed());
                FloatVector compGreens = FloatVector.broadcast(F_SPEC, (long)MapPalette.colors[c].getGreen());
                FloatVector compBlues = FloatVector.broadcast(F_SPEC, (long)MapPalette.colors[c].getBlue());
                FloatVector rMean = reds.add(compReds).div(2.0F);
                FloatVector rDiff = reds.sub(compReds);
                FloatVector gDiff = greens.sub(compGreens);
                FloatVector bDiff = blues.sub(compBlues);
                FloatVector weightR = rMean.div(256.0F).add(2.0F);
                FloatVector weightG = FloatVector.broadcast(F_SPEC, 4.0F);
                FloatVector weightB = FloatVector.broadcast(F_SPEC, 255.0F).sub(rMean).div(256.0F).add(2.0F);
                FloatVector distance = weightR.mul(rDiff).mul(rDiff).add(weightG.mul(gDiff).mul(gDiff)).add(weightB.mul(bDiff).mul(bDiff));
                VectorMask<Float> bestDistanceMask = distance.lt(bestDistances);
                bestDistances = bestDistances.blend(distance, bestDistanceMask);
                resultIndex = resultIndex.blend(c, bestDistanceMask.cast(I_SPEC).and(modificationMask));
            }

            for (int j = 0; j < speciesLength; j++) {
                int index = resultIndex.lane(j);
                out[i + j] = (byte)(index < 128 ? index : -129 + (index - 127));
            }
        }

        while (i < in.length) {
            out[i] = MapPalette.matchColor(new Color(in[i], true));
            i++;
        }
    }
}
