package gg.pufferfish.pufferfish.simd;

import java.util.logging.Level;
import java.util.logging.Logger;
import jdk.incubator.vector.FloatVector;
import jdk.incubator.vector.IntVector;
import jdk.incubator.vector.VectorSpecies;

@Deprecated
public class SIMDChecker {
    @Deprecated
    public static boolean canEnable(Logger logger) {
        try {
            if (SIMDDetection.getJavaVersion() >= 17 && SIMDDetection.getJavaVersion() <= 25) {
                SIMDDetection.testRun = true;
                VectorSpecies<Integer> ISPEC = IntVector.SPECIES_PREFERRED;
                VectorSpecies<Float> FSPEC = FloatVector.SPECIES_PREFERRED;
                logger.log(Level.INFO, "Max SIMD vector size on this system is " + ISPEC.vectorBitSize() + " bits (int)");
                logger.log(Level.INFO, "Max SIMD vector size on this system is " + FSPEC.vectorBitSize() + " bits (float)");
                if (ISPEC.elementSize() >= 2 && FSPEC.elementSize() >= 2) {
                    return true;
                } else {
                    logger.log(Level.WARNING, "SIMD is not properly supported on this system!");
                    return false;
                }
            } else {
                return false;
            }
        } catch (Exception | NoClassDefFoundError var3) {
            return false;
        }
    }
}
