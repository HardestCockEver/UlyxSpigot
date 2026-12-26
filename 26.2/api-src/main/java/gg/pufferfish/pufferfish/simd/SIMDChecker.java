package gg.pufferfish.pufferfish.simd;

import java.util.logging.Logger;
import jdk.incubator.vector.IntVector;
import jdk.incubator.vector.VectorSpecies;

@Deprecated
public class SIMDChecker {
    @Deprecated
    public static boolean canEnable(Logger logger) {
        int javaVersion = SIMDDetection.getJavaVersion();
        if (javaVersion < 17 || javaVersion > 25) {
            return false;
        }

        SIMDDetection.testRun = true;
        try {
            VectorSpecies<Integer> species = IntVector.SPECIES_PREFERRED;
            logger.info("Max SIMD vector size on this system is " + species.vectorBitSize() + " bits (int)");
            if (species.length() >= 2) {
                return true;
            }
            logger.warning("SIMD is not properly supported on this system!");
            return false;
        } catch (RuntimeException | LinkageError ignored) {
            return false;
        }
    }
}
